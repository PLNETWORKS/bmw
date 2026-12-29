package com.example.ui.audit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.NotificationImportant
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.export.AuditCsvExporter
import com.example.data.model.AuditLogEntity
import com.example.data.model.WhatsAppDispatchStatus
import com.example.data.model.WhatsAppMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAlertaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AuditScreen(
    auditLogs: List<AuditLogEntity>,
    onRetryWebhook: (AuditLogEntity) -> Unit,
    onExportFeedback: (String) -> Unit
) {
    val palette = LocalAlertaColors.current
    val context = LocalContext.current
    val dateTimeFmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US) }
    val primaryAlerts = remember(auditLogs) { auditLogs.filter { !it.isEscalation } }
    val confirmedLogs = remember(primaryAlerts) { primaryAlerts.filter { it.confirmedAtMillis != null } }
    val avgResponseSec = remember(confirmedLogs) {
        if (confirmedLogs.isEmpty()) 0L
        else confirmedLogs.mapNotNull { it.responseSeconds }.average().toLong()
    }
    val sentWhatsApp = remember(auditLogs) {
        auditLogs.count { isSuccessfulDispatchStatus(it.whatsappStatus) }
    }

    val csvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val result = runCatching {
                val csvText = AuditCsvExporter.buildCsv(auditLogs)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csvText.toByteArray(Charsets.UTF_8))
                } ?: error("No se pudo abrir el archivo destino")
            }
            if (result.isSuccess) {
                onExportFeedback("Auditoría exportada en CSV (${auditLogs.size} registro(s))")
            } else {
                onExportFeedback("Error al exportar CSV: ${result.exceptionOrNull()?.localizedMessage ?: "desconocido"}")
            }
        }
    }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.audit_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Trazabilidad de sonido/luz, vibración, política horaria y entregas WhatsApp",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    FilledTonalButton(
                        onClick = {
                            csvCreateLauncher.launch(AuditCsvExporter.defaultFileName())
                        },
                        enabled = auditLogs.isNotEmpty(),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("export_audit_csv_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.cyanContainer,
                            contentColor = palette.cyan
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CSV", maxLines = 1)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AuditKpiBox(
                        title = "CONFIRM.",
                        value = "${confirmedLogs.size}/${primaryAlerts.size}",
                        color = palette.emerald,
                        modifier = Modifier.weight(1f)
                    )
                    AuditKpiBox(
                        title = "RESP. PROM.",
                        value = "${avgResponseSec}s",
                        color = palette.amber,
                        modifier = Modifier.weight(1f)
                    )
                    AuditKpiBox(
                        title = "ENVIADOS WA",
                        value = "$sentWhatsApp",
                        color = palette.cyan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (auditLogs.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = palette.textMuted,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = stringResource(R.string.audit_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.audit_empty_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(auditLogs, key = { it.id }) { log ->
                    AuditLogCard(
                        log = log,
                        dateTimeFmt = dateTimeFmt,
                        onRetryWebhook = { onRetryWebhook(log) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

private fun isSuccessfulDispatchStatus(status: String): Boolean {
    return status == WhatsAppDispatchStatus.SENT_AUTO ||
        status == WhatsAppDispatchStatus.MANUAL_RETURN ||
        status == WhatsAppDispatchStatus.SENT ||
        status == WhatsAppDispatchStatus.DIRECT_OPENED ||
        status.startsWith("HTTP_2")
}

@Composable
private fun AuditKpiBox(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalAlertaColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.card,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuditLogCard(
    log: AuditLogEntity,
    dateTimeFmt: SimpleDateFormat,
    onRetryWebhook: () -> Unit
) {
    val palette = LocalAlertaColors.current
    val confirmed = log.confirmedAtMillis != null

    val waColor = when {
        log.whatsappStatus == WhatsAppDispatchStatus.SENT_AUTO ||
            log.whatsappStatus == WhatsAppDispatchStatus.SENT ||
            log.whatsappStatus == WhatsAppDispatchStatus.DIRECT_OPENED ||
            log.whatsappStatus.startsWith("HTTP_2") -> palette.emerald
        log.whatsappStatus == WhatsAppDispatchStatus.MANUAL_RETURN ||
            log.whatsappStatus == WhatsAppDispatchStatus.PENDING -> palette.amber
        log.whatsappStatus == WhatsAppDispatchStatus.NODE_ERROR ||
            log.whatsappStatus == WhatsAppDispatchStatus.FAILED -> palette.crimson
        else -> palette.textSecondary
    }
    val waBg = when {
        log.whatsappStatus == WhatsAppDispatchStatus.SENT_AUTO ||
            log.whatsappStatus == WhatsAppDispatchStatus.SENT ||
            log.whatsappStatus == WhatsAppDispatchStatus.DIRECT_OPENED ||
            log.whatsappStatus.startsWith("HTTP_2") -> palette.emeraldContainer
        log.whatsappStatus == WhatsAppDispatchStatus.MANUAL_RETURN ||
            log.whatsappStatus == WhatsAppDispatchStatus.PENDING -> palette.amberContainer
        log.whatsappStatus == WhatsAppDispatchStatus.NODE_ERROR ||
            log.whatsappStatus == WhatsAppDispatchStatus.FAILED -> palette.crimsonContainer
        else -> palette.cyanContainer
    }

    val borderColor = when {
        log.isEscalation -> palette.amber.copy(alpha = 0.75f)
        confirmed -> palette.emerald.copy(alpha = 0.45f)
        else -> palette.amber.copy(alpha = 0.55f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.card,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audit_log_card_${log.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            log.isEscalation -> Icons.Filled.NotificationImportant
                            confirmed -> Icons.Filled.CheckCircle
                            else -> Icons.Filled.HourglassTop
                        },
                        contentDescription = null,
                        tint = when {
                            log.isEscalation -> palette.amber
                            confirmed -> palette.emerald
                            else -> palette.amber
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            log.isEscalation -> "ESCALADO · ${log.closeTimeLabel}"
                            log.isSimulation -> "SIMULACIÓN · ${log.closeTimeLabel}"
                            else -> "CIERRE ${log.closeTimeLabel}"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                }

                Surface(color = waBg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = log.whatsappStatus,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = waColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Sensory Profile + Policy + Mode Badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Sound vs Silent Light-Only Badge
                Surface(
                    color = if (log.soundEnabled) palette.crimsonContainer else palette.amberContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (log.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = null,
                            tint = if (log.soundEnabled) palette.crimson else palette.amber,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (log.soundEnabled) "Con sonido" else "Solo luz (sin sonido)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (log.soundEnabled) palette.crimson else palette.amber
                        )
                    }
                }

                // Vibration Badge
                Surface(
                    color = if (log.vibrationEnabled) palette.emeraldContainer else palette.cardMuted,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Vibration,
                            contentDescription = null,
                            tint = if (log.vibrationEnabled) palette.emerald else palette.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (log.vibrationEnabled) "Vibración: ON" else "Vibración: OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (log.vibrationEnabled) palette.emerald else palette.textSecondary
                        )
                    }
                }

                // Policy Badge
                Surface(
                    color = palette.cardMuted,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = log.policyMatched,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                // WhatsApp Dispatch Mode Badge
                Surface(
                    color = palette.cyanContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "WA: ${log.whatsappMode}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = palette.cyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (log.isEscalation) {
                    Surface(
                        color = palette.amberContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "ESCALADO SUPERVISOR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.amber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = log.lotteriesSummary,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary.copy(alpha = 0.9f)
            )

            Surface(
                color = palette.cardMuted,
                shape = RoundedCornerShape(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Disparo: ${dateTimeFmt.format(Date(log.triggeredAtMillis))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    if (!log.isEscalation) {
                        Text(
                            text = if (log.confirmedAtMillis != null) {
                                "Confirmado: ${dateTimeFmt.format(Date(log.confirmedAtMillis))} (reacción ${log.responseSeconds ?: 0}s)"
                            } else {
                                "Pendiente de confirmación del operador"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (confirmed) palette.emerald else palette.amber
                        )
                    }
                    if (log.confirmedByEmail.isNotBlank()) {
                        val roleLabel = com.example.data.firebase.AppUserRole.fromRaw(log.confirmedByRole).displayTitle
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = palette.emerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Confirmado por: ${log.confirmedByEmail} ($roleLabel)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BrightnessHigh,
                            contentDescription = null,
                            tint = palette.amber,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Iluminación: ${log.lightingMode}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = palette.textSecondary
                        )
                    }
                    if (log.targetContact.isNotBlank()) {
                        Text(
                            text = "Destinatario: ${log.targetContact}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = palette.textPrimary
                        )
                    }
                    if (log.whatsappDetail.isNotBlank()) {
                        Text(
                            text = "Resultado: ${log.whatsappDetail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            if (log.whatsappMode == WhatsAppMode.LOCAL_API.auditCode &&
                log.whatsappStatus == WhatsAppDispatchStatus.FAILED
            ) {
                OutlinedButton(
                    onClick = onRetryWebhook,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("retry_local_api_${log.id}"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.crimson),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.crimson)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Reintentar Envío API Local")
                }
            } else if (log.whatsappMode == WhatsAppMode.ACCESSIBILITY.auditCode &&
                log.whatsappStatus == WhatsAppDispatchStatus.NODE_ERROR
            ) {
                val ctx = LocalContext.current
                OutlinedButton(
                    onClick = {
                        runCatching {
                            ctx.startActivity(
                                com.example.alarm.PermissionStatusHelper.accessibilitySettingsIntent()
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("audit_open_accessibility_${log.id}"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.amber),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.amber)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccessibilityNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Abrir Ajustes de Accesibilidad")
                }
            }
        }
    }
}
