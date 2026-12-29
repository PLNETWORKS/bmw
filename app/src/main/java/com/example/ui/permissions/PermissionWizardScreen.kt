package com.example.ui.permissions

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.alarm.CriticalPermissionsStatus
import com.example.alarm.PermissionStatusHelper
import com.example.ui.components.TripleCorporateBrandCard
import com.example.ui.theme.LocalAlertaColors
import kotlinx.coroutines.delay

private enum class AutoPermissionStep {
    NOTIFICATIONS,
    EXACT_ALARM,
    FULL_SCREEN_INTENT,
    OVERLAY,
    BATTERY,
    WRITE_SETTINGS,
    ACCESSIBILITY
}

@Composable
fun PermissionWizardScreen(
    status: CriticalPermissionsStatus,
    accessibilityEnabled: Boolean,
    writeSettingsGranted: Boolean,
    isInitialOnboarding: Boolean,
    autoStartSequence: Boolean = isInitialOnboarding,
    onRefreshPermissions: () -> Unit,
    onComplete: () -> Unit,
    onNavigateBack: (() -> Unit)? = null
) {
    val palette = LocalAlertaColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Tracks which steps were already prompted in the current automatic pass to prevent loops
    var promptedSteps by remember { mutableStateOf(setOf<AutoPermissionStep>()) }
    var autoSequenceActive by remember(autoStartSequence) { mutableStateOf(autoStartSequence) }
    var resumeTrigger by remember { mutableIntStateOf(0) }
    var manualNotifTap by remember { mutableStateOf(false) }

    fun launchSafely(intent: Intent, toastHint: String? = null) {
        if (!toastHint.isNullOrBlank()) {
            runCatching {
                android.widget.Toast.makeText(context, toastHint, android.widget.Toast.LENGTH_LONG).show()
            }
        }
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                context.startActivity(
                    PermissionStatusHelper.appDetailsIntent(context)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (!granted && manualNotifTap) {
            launchSafely(
                PermissionStatusHelper.notificationSettingsIntent(context),
                "Activa las notificaciones de Premiación La Primera y regresa"
            )
        }
        manualNotifTap = false
        resumeTrigger++
    }

    fun nextMissingUnpromptedStep(): AutoPermissionStep? {
        val livePerms = PermissionStatusHelper.checkAll(context)
        val liveWriteSettings = PermissionStatusHelper.canWriteSettings(context)
        val liveAccessibility = PermissionStatusHelper.isAccessibilityServiceEnabled(context)
        val ordered = listOf(
            AutoPermissionStep.NOTIFICATIONS to livePerms.postNotificationsGranted,
            AutoPermissionStep.EXACT_ALARM to livePerms.exactAlarmGranted,
            AutoPermissionStep.FULL_SCREEN_INTENT to livePerms.fullScreenIntentGranted,
            AutoPermissionStep.OVERLAY to livePerms.overlayGranted,
            AutoPermissionStep.BATTERY to livePerms.batteryOptimizationIgnored,
            AutoPermissionStep.WRITE_SETTINGS to liveWriteSettings,
            AutoPermissionStep.ACCESSIBILITY to liveAccessibility
        )
        return ordered.firstOrNull { (step, granted) ->
            !granted && step !in promptedSteps
        }?.first
    }

    fun launchStep(step: AutoPermissionStep, isManual: Boolean = false) {
        promptedSteps = promptedSteps + step
        when (step) {
            AutoPermissionStep.NOTIFICATIONS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    manualNotifTap = isManual
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    onRefreshPermissions()
                    resumeTrigger++
                }
            }
            AutoPermissionStep.EXACT_ALARM -> launchSafely(
                PermissionStatusHelper.exactAlarmSettingsIntent(context),
                "Activa 'Alarmas y recordatorios' y regresa a Premiación La Primera"
            )
            AutoPermissionStep.FULL_SCREEN_INTENT -> launchSafely(
                PermissionStatusHelper.fullScreenIntentSettingsIntent(context),
                "Activa 'Notificaciones en pantalla completa' y regresa"
            )
            AutoPermissionStep.OVERLAY -> launchSafely(
                PermissionStatusHelper.overlaySettingsIntent(context),
                "Activa 'Mostrar sobre otras apps' para Premiación La Primera y regresa"
            )
            AutoPermissionStep.BATTERY -> launchSafely(
                PermissionStatusHelper.batteryOptimizationIntent(context),
                "Permite ejecutar en segundo plano sin restricción de batería"
            )
            AutoPermissionStep.WRITE_SETTINGS -> launchSafely(
                PermissionStatusHelper.writeSettingsIntent(context),
                "Activa 'Modificar ajustes del sistema' (brillo 100%) y regresa"
            )
            AutoPermissionStep.ACCESSIBILITY -> launchSafely(
                PermissionStatusHelper.accessibilitySettingsIntent(),
                "En Apps descargadas, activa 'Premiación La Primera' para auto-envío WhatsApp"
            )
        }
    }

    // Trigger next step automatically whenever user returns from a system permission screen
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
                resumeTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(autoSequenceActive, resumeTrigger) {
        if (!autoSequenceActive) return@LaunchedEffect
        delay(450L)
        onRefreshPermissions()
        val nextStep = nextMissingUnpromptedStep()
        if (nextStep != null) {
            launchStep(nextStep)
        } else {
            autoSequenceActive = false
        }
    }

    val totalGrantedAll = status.grantedCount +
        (if (writeSettingsGranted) 1 else 0) +
        (if (accessibilityEnabled) 1 else 0)
    val totalAll = status.totalCount + 2
    val allRequiredReady = status.allGranted && accessibilityEnabled

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onNavigateBack != null && !isInitialOnboarding) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.testTag("permissions_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Volver",
                                    tint = palette.textPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = stringResource(R.string.perm_wizard_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TripleCorporateBrandCard(
                        subtitle = stringResource(R.string.perm_wizard_subtitle)
                    )
                }
            }

            // Summary + Automatic Sequential Wizard Control
            item {
                val allOk = status.allGranted && writeSettingsGranted && accessibilityEnabled
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (allOk) palette.emeraldContainer else palette.crimsonContainer,
                    border = BorderStroke(
                        1.dp,
                        if (allOk) palette.emerald.copy(alpha = 0.6f) else palette.crimson.copy(alpha = 0.6f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = if (allOk) {
                                        listOf(palette.emeraldContainer, palette.card)
                                    } else {
                                        listOf(palette.crimsonContainer, palette.card)
                                    }
                                )
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(
                                        if (allOk) palette.emerald.copy(alpha = 0.2f) else palette.crimson.copy(alpha = 0.2f),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (allOk) Icons.Filled.Shield else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = if (allOk) palette.emerald else palette.amber,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$totalGrantedAll de $totalAll permisos operativos activos",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (allOk) {
                                        stringResource(R.string.perm_all_ready)
                                    } else if (autoSequenceActive) {
                                        "Asistente automático activo: solicitando cada permiso paso a paso..."
                                    } else {
                                        "Faltan ${totalAll - totalGrantedAll} permiso(s) para máxima fiabilidad y auto-envío"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }

                        if (!allOk) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        promptedSteps = emptySet()
                                        autoSequenceActive = true
                                        resumeTrigger++
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("start_auto_permissions_wizard_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.crimson,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoFixHigh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (autoSequenceActive) "Solicitando permisos..." else "Solicitar Todos Automáticamente",
                                        maxLines = 1
                                    )
                                }

                                if (autoSequenceActive) {
                                    OutlinedButton(
                                        onClick = { autoSequenceActive = false },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("pause_auto_permissions_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Pausar Asistente Automático")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.NotificationsActive,
                    title = "Notificaciones de Emergencia",
                    permissionKey = "POST_NOTIFICATIONS",
                    description = "Necesario para mostrar alertas de máxima prioridad y mantener activo el servicio en primer plano.",
                    isGranted = status.postNotificationsGranted,
                    testTag = "perm_notifications_btn",
                    onRequest = { launchStep(AutoPermissionStep.NOTIFICATIONS, isManual = true) }
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.AlarmOn,
                    title = "Alarmas Exactas al Segundo :00",
                    permissionKey = "SCHEDULE_EXACT_ALARM",
                    description = "Garantiza disparo exacto 2 minutos antes del cierre usando setExactAndAllowWhileIdle incluso en Doze Mode.",
                    isGranted = status.exactAlarmGranted,
                    testTag = "perm_exact_alarm_btn",
                    onRequest = { launchStep(AutoPermissionStep.EXACT_ALARM) }
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.Fullscreen,
                    title = "Alerta Pantalla Completa (Bloqueo)",
                    permissionKey = "USE_FULL_SCREEN_INTENT",
                    description = "Enciende la pantalla y despliega la alarma roja ineludible encima del bloqueo del teléfono.",
                    isGranted = status.fullScreenIntentGranted,
                    testTag = "perm_fullscreen_btn",
                    onRequest = { launchStep(AutoPermissionStep.FULL_SCREEN_INTENT) }
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.Layers,
                    title = "Mostrar sobre otras aplicaciones",
                    permissionKey = "SYSTEM_ALERT_WINDOW",
                    description = "Permite interrumpir cualquier aplicación abierta cuando falten 2 minutos para el cierre del sorteo.",
                    isGranted = status.overlayGranted,
                    testTag = "perm_overlay_btn",
                    onRequest = { launchStep(AutoPermissionStep.OVERLAY) }
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.BatteryChargingFull,
                    title = "Inmunidad de Ahorro de Batería",
                    permissionKey = "IGNORE_BATTERY_OPTIMIZATIONS",
                    description = "Evita que Android suspenda el motor de alarmas o retrase el envío automático a WhatsApp.",
                    isGranted = status.batteryOptimizationIgnored,
                    testTag = "perm_battery_btn",
                    onRequest = { launchStep(AutoPermissionStep.BATTERY) }
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.BrightnessHigh,
                    title = "Control de Brillo al 100% y Restauración",
                    permissionKey = "WRITE_SETTINGS",
                    description = "Permite subir el brillo del sistema al máximo durante alertas silenciosas o sonoras y restaurar el nivel original al confirmar.",
                    isGranted = writeSettingsGranted,
                    testTag = "perm_write_settings_btn",
                    onRequest = { launchStep(AutoPermissionStep.WRITE_SETTINGS) }
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.AccessibilityNew,
                    title = "Auto-Envío Nativo WhatsApp (Accesibilidad)",
                    permissionKey = "BIND_ACCESSIBILITY_SERVICE",
                    description = "Pulsa automáticamente Enviar en WhatsApp al dispararse el cierre (-2 min). Si Android muestra \"Ajuste restringido\", abre primero Info de la App → menú ⋮ → Permitir ajustes restringidos.",
                    isGranted = accessibilityEnabled,
                    testTag = "perm_accessibility_btn",
                    secondaryActionLabel = if (!accessibilityEnabled) "Info de la App (Ajustes restringidos)" else null,
                    onSecondaryAction = { launchSafely(PermissionStatusHelper.appDetailsIntent(context)) },
                    onRequest = { launchStep(AutoPermissionStep.ACCESSIBILITY) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = {
                        autoSequenceActive = false
                        onComplete()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("permissions_continue_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (allRequiredReady) palette.emerald else palette.crimson,
                        contentColor = if (allRequiredReady) palette.onAccentButton else Color.White
                    )
                ) {
                    Text(
                        text = if (isInitialOnboarding) {
                            stringResource(R.string.perm_continue)
                        } else {
                            "Volver al Monitor"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    permissionKey: String,
    description: String,
    isGranted: Boolean,
    testTag: String,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    onRequest: () -> Unit
) {
    val palette = LocalAlertaColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.card,
        border = BorderStroke(
            1.dp,
            if (isGranted) palette.emerald.copy(alpha = 0.45f) else palette.outline
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            if (isGranted) palette.emeraldContainer else palette.amberContainer,
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isGranted) palette.emerald else palette.amber,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = permissionKey,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isGranted) palette.emerald else palette.amber
                    )
                }
                if (isGranted) {
                    Surface(
                        color = palette.emeraldContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Activo",
                                tint = palette.emerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "ACTIVO",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.emerald
                            )
                        }
                    }
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            if (!isGranted) {
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("${testTag}_secondary"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.amber),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.amber)
                    ) {
                        Text(secondaryActionLabel, style = MaterialTheme.typography.labelLarge)
                    }
                }
                FilledTonalButton(
                    onClick = onRequest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag(testTag),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.cardElevated,
                        contentColor = palette.textPrimary
                    )
                ) {
                    Text(
                        text = "Activar Permiso",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
