package com.example.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessAlarm
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.alarm.CriticalPermissionsStatus
import com.example.data.firebase.AppUserRole
import com.example.data.firebase.AuthorizedUserRecord
import com.example.data.model.AlarmBlock
import com.example.data.model.DayOfWeekUtil
import com.example.data.model.OperatorConfig
import com.example.data.model.ScheduledAlarmInstance
import com.example.ui.components.TripleBrandLogoStrip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAlertaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ultra-minimalist real-time operations Monitor:
 * - Clean Header (Title, live date & clock, ACTIVO / PAUSADO toggle)
 * - Discreet missing-permissions banner ONLY when critical permissions are missing
 * - Monumental Hero Next-Closing Block Card with live countdown, alert/close times & full lottery list
 */
@Composable
fun DashboardScreen(
    nowMillis: Long,
    config: OperatorConfig,
    permissionsStatus: CriticalPermissionsStatus,
    nextAlarm: ScheduledAlarmInstance?,
    upcomingAlarms: List<ScheduledAlarmInstance> = listOfNotNull(nextAlarm),
    userRecord: AuthorizedUserRecord? = null,
    isOnline: Boolean = true,
    canToggleEngine: Boolean = true,
    showSignOutAction: Boolean = false,
    onToggleEngine: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
    onSignOut: () -> Unit = {}
) {
    val palette = LocalAlertaColors.current
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("es-DO")) }
    val clockFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val todayDay = DayOfWeekUtil.todayCalendarDay(nowMillis)
    val nowDate = remember(nowMillis) { Date(nowMillis) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Official 3-Logo Portada Header (La Primera · UD Group · GSTAR Services)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TripleBrandLogoStrip(
                    height = 44.dp,
                    cornerRadius = 10.dp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${DayOfWeekUtil.fullName(todayDay)}, ${dateFormatter.format(nowDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(text = "·", color = palette.textMuted)
                            Text(
                                text = clockFormatter.format(nowDate),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = palette.cyan,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Engine Active / Paused Status Pill (48.dp touch target)
                        Surface(
                            onClick = { if (canToggleEngine) onToggleEngine(!config.engineEnabled) },
                            enabled = canToggleEngine,
                            shape = RoundedCornerShape(50),
                            color = if (config.engineEnabled) palette.emeraldContainer else palette.amberContainer,
                            border = BorderStroke(
                                1.dp,
                                if (config.engineEnabled) palette.emerald else palette.amber
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("engine_toggle_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (config.engineEnabled) {
                                        Icons.Filled.PlayCircle
                                    } else {
                                        Icons.Filled.PauseCircle
                                    },
                                    contentDescription = "Estado del motor de alarmas",
                                    tint = if (config.engineEnabled) palette.emerald else palette.amber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (config.engineEnabled) "ACTIVO" else "PAUSADO",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (config.engineEnabled) palette.emerald else palette.amber,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        if (showSignOutAction) {
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("dashboard_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Cerrar sesión",
                                    tint = palette.crimson
                                )
                            }
                        }
                    }
                }

                // Compact Authorized User Role + Offline Resilience Strip
                if (userRecord != null) {
                    val role = userRecord.roleEnum()
                    val roleColor = when (role) {
                        AppUserRole.SUPERUSER -> palette.crimson
                        AppUserRole.SUPERVISOR -> palette.amber
                        AppUserRole.OPERADOR -> palette.cyan
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = roleColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${role.displayTitle} · ${userRecord.fullName.ifBlank { userRecord.normalizedEmail() }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!isOnline) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.amberContainer,
                                modifier = Modifier.testTag("offline_mode_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudOff,
                                        contentDescription = "Sin conexión",
                                        tint = palette.amber,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "OFFLINE · RESPALDO LOCAL",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.amber,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Discreet Permission Warning Banner (ONLY shown if critical permissions are missing)
            AnimatedVisibility(visible = !permissionsStatus.allGranted) {
                Surface(
                    onClick = onOpenPermissions,
                    shape = RoundedCornerShape(14.dp),
                    color = palette.crimsonContainer,
                    border = BorderStroke(1.dp, palette.crimson.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("missing_permissions_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = palette.crimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Faltan ${permissionsStatus.missingCount} permisos críticos · Toca para activar",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Verificar permisos",
                            tint = palette.crimson,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // 3. Interactive 3-Face 3D Rotating Prism Countdown Card (La Primera Corporate Red)
            val resolvedUpcoming = remember(upcomingAlarms, nextAlarm) {
                if (upcomingAlarms.isNotEmpty()) upcomingAlarms else listOfNotNull(nextAlarm)
            }
            NextAlarmPrismCarousel(
                nowMillis = nowMillis,
                upcomingAlarms = resolvedUpcoming,
                engineEnabled = config.engineEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

/**
 * Reusable expandable block card used in the Horarios (Schedule) screen.
 */
@Composable
fun AlarmBlockTimelineCard(
    block: AlarmBlock,
    isNext: Boolean,
    isPast: Boolean
) {
    val palette = LocalAlertaColors.current
    var expanded by remember(block.blockKey) { mutableStateOf(isNext) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            isNext -> palette.cardElevated
            isPast -> palette.card.copy(alpha = 0.65f)
            else -> palette.card
        },
        border = BorderStroke(
            width = if (isNext) 1.5.dp else 1.dp,
            color = when {
                isNext -> palette.crimson
                isPast -> palette.outline.copy(alpha = 0.55f)
                else -> palette.outline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val hasAlert = block.hasAlertableLotteries
                Surface(
                    color = when {
                        isNext -> palette.crimson
                        !hasAlert -> palette.cardMuted
                        isPast -> palette.cardElevated
                        else -> palette.amberContainer
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (hasAlert) "ALERTA" else "SIN ALERTA",
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isNext -> Color.White
                                !hasAlert -> palette.amber
                                isPast -> palette.textMuted
                                else -> palette.amber
                            },
                            fontSize = 9.sp
                        )
                        Text(
                            text = if (hasAlert) block.alertTime12h else block.closeTime12h,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isNext -> Color.White
                                !hasAlert -> palette.textSecondary
                                isPast -> palette.textMuted
                                else -> palette.textPrimary
                            }
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccessAlarm,
                            contentDescription = null,
                            tint = when {
                                isNext -> palette.amber
                                !hasAlert -> palette.textMuted
                                else -> palette.textSecondary
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Cierre ${block.closeTime12h}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isPast || !hasAlert) palette.textMuted else palette.textPrimary
                        )
                        if (isNext) {
                            Surface(
                                color = palette.crimsonContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "PRÓXIMO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.crimson,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else if (!hasAlert) {
                            Surface(
                                color = palette.amberContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "REF.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.amber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = when {
                            block.principalCount > 0 && block.superPaleCount > 0 ->
                                "${block.principalCount} Princ. con alerta · ${block.superPaleCount} SP ref."
                            block.principalCount > 0 ->
                                "${block.principalCount} ${if (block.principalCount == 1) "principal con alerta" else "principales con alerta"}"
                            else ->
                                "${block.superPaleCount} Super Palé (solo referencia · sin alerta)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Contraer bloque" else "Expandir bloque",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    block.principalLotteries.forEach { lottery ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.cardMuted, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = lottery.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isPast) palette.textMuted else palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = palette.cyanContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = lottery.initials,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.cyan,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (block.superPaleLotteries.isNotEmpty()) {
                        Text(
                            text = "Super Palé · Solo referencia (sin alerta)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.amber,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(
                                top = if (block.principalLotteries.isNotEmpty()) 4.dp else 0.dp,
                                start = 2.dp
                            )
                        )
                        block.superPaleLotteries.forEach { lottery ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.cardMuted.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = lottery.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = palette.amberContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = lottery.initials,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.amber,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
