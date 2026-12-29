package com.example.ui.alert

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AlertaCierresApplication
import com.example.R
import com.example.alarm.ActiveAlertState
import com.example.alarm.AlarmScheduler
import com.example.alarm.CriticalAlarmService
import com.example.data.model.ContactRole
import com.example.data.model.DayOfWeekUtil
import com.example.data.model.ThemeMode
import com.example.data.model.WhatsAppContactEntity
import com.example.data.model.WhatsAppDispatchStatus
import com.example.data.model.WhatsAppMode
import com.example.data.remote.WhatsAppDirectHelper
import com.example.data.remote.WhatsAppWebhookPayload
import com.example.ui.components.TripleBrandLogoStrip
import com.example.ui.theme.AlertaCierresTheme
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.ConsoleOutline
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceElevated
import com.example.ui.theme.CoolSlate
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.IceWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Unavoidable full-screen lockscreen takeover Activity launched 2 minutes before closing.
 * ALWAYS retains its emergency flashing crimson aesthetic (#B71C1C <-> #D32F2F) regardless
 * of the operator's Light/Dark/System theme preference, and preserves countdown & locked
 * BackHandler seamlessly when returning from AccessibilityService WhatsApp dispatch.
 */
class CriticalAlertActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenTakeover()
        enableEdgeToEdge()

        val fallbackState = buildFallbackState(intent)

        setContent {
            AlertaCierresTheme(themeMode = ThemeMode.DARK) {
                val liveState by CriticalAlarmService.activeAlert.collectAsStateWithLifecycle()
                val alertState = liveState ?: fallbackState

                CriticalAlertScreen(
                    alertState = alertState,
                    onConfirmAndFinish = { auditId ->
                        restoreWindowBrightness()
                        CriticalAlarmService.confirmActiveAlert(applicationContext, auditId)
                        finishAndRemoveTask()
                    },
                    onSendWhatsAppToContact = { state, contact ->
                        val message = WhatsAppWebhookPayload.buildAlertMessage(
                            lotteries = state.lotteries,
                            closeTime12h = state.closeTime12
                        )
                        val targetPhone = contact?.phone
                            ?: state.operatorPhone.ifBlank { state.supervisorPhone }
                        val targetLabel = if (contact != null) {
                            "${contact.name} (${contact.phone})"
                        } else {
                            targetPhone.ifBlank { "sin número" }
                        }
                        val opened = WhatsAppDirectHelper.openWhatsAppMessage(
                            context = this@CriticalAlertActivity,
                            phoneInternational = targetPhone,
                            message = message,
                            packagePreference = state.whatsappPackagePreference
                        )
                        if (opened && state.auditId > 0L) {
                            val app = application as AlertaCierresApplication
                            val detailMsg = "Chat directo abierto (${state.whatsappPackagePreference.displayTitle})"
                            CoroutineScope(Dispatchers.IO).launch {
                                app.container.lotteryRepository.updateAuditDispatchResult(
                                    auditId = state.auditId,
                                    status = WhatsAppDispatchStatus.DIRECT_OPENED,
                                    detail = detailMsg,
                                    targetContact = targetLabel
                                )
                                val cloudDocId = app.container.lotteryRepository
                                    .getAuditById(state.auditId)?.cloudDocId.orEmpty()
                                if (cloudDocId.isNotBlank()) {
                                    runCatching {
                                        app.container.firestoreCatalogAndAuditRepository.uploadAuditDispatchResult(
                                            auditDocId = cloudDocId,
                                            status = WhatsAppDispatchStatus.DIRECT_OPENED,
                                            detail = detailMsg,
                                            targetContact = targetLabel
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureLockScreenTakeover()
    }

    private fun buildFallbackState(srcIntent: Intent): ActiveAlertState {
        return ActiveAlertState(
            auditId = srcIntent.getLongExtra(AlarmScheduler.EXTRA_AUDIT_ID, -1L),
            blockKey = srcIntent.getStringExtra(AlarmScheduler.EXTRA_BLOCK_KEY) ?: "ALERT",
            alertTime24 = srcIntent.getStringExtra(AlarmScheduler.EXTRA_ALERT_TIME_24) ?: "--:--",
            closeTime24 = srcIntent.getStringExtra(AlarmScheduler.EXTRA_CLOSE_TIME_24) ?: "--:--",
            alertTime12 = srcIntent.getStringExtra(AlarmScheduler.EXTRA_ALERT_TIME_12) ?: "--:--",
            closeTime12 = srcIntent.getStringExtra(AlarmScheduler.EXTRA_CLOSE_TIME_12) ?: "--:--",
            closeTargetMillis = srcIntent.getLongExtra(
                AlarmScheduler.EXTRA_CLOSE_TARGET_MILLIS,
                System.currentTimeMillis() + 120_000L
            ),
            triggeredAtMillis = System.currentTimeMillis(),
            lotteries = srcIntent.getStringArrayExtra(AlarmScheduler.EXTRA_LOTTERIES)?.toList()
                ?: listOf("GANAMAS (GM)"),
            whatsappMode = WhatsAppMode.ACCESSIBILITY,
            operatorPhone = "",
            supervisorPhone = "",
            activeContacts = emptyList(),
            isSimulation = srcIntent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SIMULATION, false)
        )
    }

    override fun onDestroy() {
        restoreWindowBrightness()
        super.onDestroy()
    }

    private fun configureLockScreenTakeover() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(KeyguardManager::class.java)
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Mandatory maximum screen brightness (100%) during active critical alert
        runCatching {
            val lp = window.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            window.attributes = lp
        }
    }

    private fun restoreWindowBrightness() {
        runCatching {
            val lp = window.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = lp
        }
    }
}

@Composable
private fun CriticalAlertScreen(
    alertState: ActiveAlertState,
    onConfirmAndFinish: (Long) -> Unit,
    onSendWhatsAppToContact: (ActiveAlertState, WhatsAppContactEntity?) -> Unit
) {
    // Strictly block Back navigation — No Snooze, No Escape until operator confirms!
    BackHandler(enabled = true) {
        // Intentionally blocked until operator taps "CONFIRMAR Y DIGITAR PREMIOS"
    }

    var showRecipientPicker by remember { mutableStateOf(false) }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(alertState.closeTargetMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(200L)
        }
    }

    val remainingMillis = alertState.closeTargetMillis - nowMillis
    val isClosingReached = remainingMillis <= 0L
    val countdownText = if (!isClosingReached) {
        DayOfWeekUtil.formatTwoMinuteCountdown(remainingMillis + 999L)
    } else {
        "00:00"
    }

    val infiniteTransition = rememberInfiniteTransition(label = "critical_flash")
    val strobePeriodMs = if (alertState.soundEnabled) 460 else 280
    val pulsingBg by infiniteTransition.animateColor(
        initialValue = CrimsonDeep,
        targetValue = if (alertState.soundEnabled) CrimsonPrimary else Color(0xFFFF1744),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = strobePeriodMs),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bg_pulse"
    )

    val badgePulse by infiniteTransition.animateColor(
        initialValue = AmberBright,
        targetValue = IceWhite,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = strobePeriodMs),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badge_pulse"
    )

    val context = LocalContext.current

    val modeBadgeLabel = when (alertState.whatsappMode) {
        WhatsAppMode.ACCESSIBILITY -> "AUTO ACCESIBILIDAD"
        WhatsAppMode.LOCAL_API -> "API LOCAL"
        WhatsAppMode.DIRECT_INTENT -> "WHATSAPP DIRECTO"
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(pulsingBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("critical_alert_root"),
        contentAlignment = Alignment.TopCenter
    ) {
        val isCompactHeight = maxHeight < 700.dp
        val verticalGap = if (isCompactHeight) 8.dp else 12.dp
        val countdownSize = if (isCompactHeight) 54.sp else 68.sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Official 3-Logo Brand Strip (La Primera · UD Group · GSTAR Services)
            TripleBrandLogoStrip(
                height = if (isCompactHeight) 28.dp else 32.dp,
                cornerRadius = 8.dp,
                onEmergencyBackground = true
            )
            Spacer(modifier = Modifier.height(6.dp))

            // Top Status Strip
            Surface(
                color = Color.Black.copy(alpha = 0.35f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, IceWhite.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = badgePulse,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (alertState.isSimulation) {
                            "SIMULACIÓN DE ALERTA CRÍTICA"
                        } else {
                            "ALERTA OFICIAL · CIERRE ${alertState.closeTime12}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = IceWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Sensory Profile Indicator Pill (Con Sonido vs Solo Luz / LED Máximo)
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = if (alertState.soundEnabled) {
                    Color.Black.copy(alpha = 0.35f)
                } else {
                    IceWhite.copy(alpha = 0.94f)
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, badgePulse),
                modifier = Modifier.testTag("critical_sensory_profile_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (alertState.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = null,
                        tint = if (alertState.soundEnabled) badgePulse else CrimsonDeep,
                        modifier = Modifier.size(15.dp)
                    )
                    Icon(
                        imageVector = Icons.Filled.BrightnessHigh,
                        contentDescription = null,
                        tint = if (alertState.soundEnabled) badgePulse else CrimsonDeep,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (alertState.soundEnabled) {
                            val vibText = if (alertState.vibrationEnabled) "VIBRACIÓN ON" else "VIBRACIÓN OFF"
                            "SONIDO + LUZ 100% · $vibText"
                        } else {
                            "MODO SILENCIOSO · SOLO LUZ 100% / LED"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (alertState.soundEnabled) IceWhite else CrimsonDeep,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (alertState.escalatedToSupervisor) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = AmberBright,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PriorityHigh,
                            contentDescription = null,
                            tint = ObsidianBg,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "ESCALADO ENVIADO AL SUPERVISOR (${alertState.escalationDelaySeconds}s)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = ObsidianBg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(verticalGap))

            Text(
                text = stringResource(R.string.critical_banner_title),
                style = if (isCompactHeight) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                color = IceWhite,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = stringResource(R.string.critical_banner_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = IceWhite.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(verticalGap))

            // Giant Monospace Countdown Panel
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.Black.copy(alpha = 0.42f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(2.dp, badgePulse.copy(alpha = 0.85f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = if (isCompactHeight) 10.dp else 14.dp, horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isClosingReached) {
                            stringResource(R.string.critical_closing_reached)
                        } else {
                            stringResource(R.string.critical_countdown_label)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = countdownText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = countdownSize,
                        lineHeight = countdownSize * 1.06f,
                        letterSpacing = (-2).sp,
                        maxLines = 1,
                        softWrap = false,
                        color = IceWhite,
                        modifier = Modifier.testTag("critical_countdown_text")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Alerta: ${alertState.alertTime12}",
                            style = MaterialTheme.typography.labelMedium,
                            color = IceWhite.copy(alpha = 0.85f),
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(text = "•", color = AmberBright)
                        Text(
                            text = "Cierre: ${alertState.closeTime12}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberBright,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(verticalGap))

            // Lotteries List Card (Scrollable, guaranteed min height in portrait)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 120.dp),
                color = Color(0xFF1A070A).copy(alpha = 0.82f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, IceWhite.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.35f))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = AmberBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(
                                    R.string.critical_lotteries_header,
                                    alertState.lotteries.size
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = IceWhite
                            )
                        }
                        Text(
                            text = modeBadgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberBright
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("critical_lotteries_list"),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(alertState.lotteries) { index, item ->
                            val isSuperPale = item.startsWith("SP ", ignoreCase = true)
                            Surface(
                                color = if (isSuperPale) {
                                    Color.White.copy(alpha = 0.10f)
                                } else {
                                    Color.White.copy(alpha = 0.18f)
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSuperPale) AmberBright.copy(alpha = 0.4f) else IceWhite.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(
                                                if (isSuperPale) AmberBright else IceWhite,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ObsidianBg,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = item,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = IceWhite,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Direct WhatsApp Dispatch Button (Mode 3 fallback)
            if (alertState.whatsappMode == WhatsAppMode.DIRECT_INTENT) {
                OutlinedButton(
                    onClick = {
                        when {
                            alertState.activeContacts.size > 1 -> showRecipientPicker = true
                            alertState.activeContacts.size == 1 ->
                                onSendWhatsAppToContact(alertState, alertState.activeContacts.first())
                            else -> onSendWhatsAppToContact(alertState, null)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("critical_whatsapp_direct_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, IceWhite),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.28f),
                        contentColor = IceWhite
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (alertState.activeContacts.size > 1) {
                            "ELEGIR CONTACTO WHATSAPP (${alertState.activeContacts.size})"
                        } else {
                            context.getString(R.string.action_send_whatsapp_direct)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Giant Unmistakable Operator Confirmation CTA (Stops Siren, Vibration & Escalation)
            Button(
                onClick = { onConfirmAndFinish(alertState.auditId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .testTag("confirm_prizes_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldActive,
                    contentColor = ObsidianBg
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.action_confirm_prizes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = IceWhite.copy(alpha = 0.75f),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(R.string.critical_no_snooze_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = IceWhite.copy(alpha = 0.8f)
                )
            }
        }
    }

    if (showRecipientPicker) {
        AlertDialog(
            onDismissRequest = { showRecipientPicker = false },
            containerColor = ConsoleSurface,
            titleContentColor = IceWhite,
            textContentColor = CoolSlate,
            title = {
                Text(
                    text = "Enviar Aviso por WhatsApp",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Selecciona el destinatario activo:",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoolSlate
                    )
                    alertState.activeContacts.forEach { contact ->
                        val isSupervisor = contact.roleEnum() == ContactRole.SUPERVISOR
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ConsoleSurfaceElevated,
                            border = BorderStroke(1.dp, ConsoleOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showRecipientPicker = false
                                    onSendWhatsAppToContact(alertState, contact)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = if (isSupervisor) AmberBright else EmeraldBright
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = IceWhite
                                    )
                                    Text(
                                        text = contact.phone,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CoolSlate
                                    )
                                }
                                Surface(
                                    color = if (isSupervisor) AmberContainer else EmeraldContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = contact.roleEnum().displayTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSupervisor) AmberBright else EmeraldBright,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRecipientPicker = false }) {
                    Text("Cerrar", color = IceWhite)
                }
            }
        )
    }
}
