package com.example.ui.settings

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.PermissionStatusHelper
import com.example.data.model.ContactRole
import com.example.data.model.LocalApiAuthType
import com.example.data.model.WhatsAppContactEntity
import com.example.data.model.WhatsAppMode
import com.example.data.model.WhatsAppPackagePreference
import com.example.data.remote.WebhookClientFactory
import com.example.data.remote.WhatsAppWebhookPayload
import com.example.ui.WebhookTestState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAlertaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WhatsAppDispatchSection(
    context: Context,
    whatsappMode: WhatsAppMode,
    onSelectMode: (WhatsAppMode) -> Unit,
    accessibilityEnabled: Boolean,
    accessibilityReturnDelayMs: Long,
    onSelectReturnDelay: (Long) -> Unit,
    whatsappPackagePreference: WhatsAppPackagePreference,
    onSelectPackagePreference: (WhatsAppPackagePreference) -> Unit,
    escalationDelaySeconds: Int,
    onSelectEscalationDelay: (Int) -> Unit,
    localApiUrl: String,
    onLocalApiUrlChange: (String) -> Unit,
    localApiSession: String,
    onLocalApiSessionChange: (String) -> Unit,
    localApiKey: String,
    onLocalApiKeyChange: (String) -> Unit,
    localApiAuthType: LocalApiAuthType,
    onLocalApiAuthTypeChange: (LocalApiAuthType) -> Unit,
    showJsonPreview: Boolean,
    onToggleJsonPreview: () -> Unit,
    activeContacts: List<WhatsAppContactEntity>,
    webhookTestState: WebhookTestState,
    onTestLocalApi: () -> Unit,
    onTestAccessibility: () -> Unit,
    onTestDirectClick: () -> Unit
) {
    val palette = LocalAlertaColors.current
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.bg,
        unfocusedContainerColor = palette.bg,
        focusedBorderColor = palette.crimson,
        unfocusedBorderColor = palette.outline,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedLabelColor = palette.crimson,
        unfocusedLabelColor = palette.textSecondary
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.card,
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Modo de Envío a WhatsApp",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )

            // MODE 1: Native Android AccessibilityService (Zero Server)
            ModeOptionCard(
                selected = whatsappMode == WhatsAppMode.ACCESSIBILITY,
                title = stringResource(R.string.settings_mode_accessibility),
                subtitle = "Sin servidor externo: usa AccessibilityService nativo para pulsar Enviar en WhatsApp y regresar automáticamente a la alerta crítica.",
                badgeText = if (accessibilityEnabled) "Activo" else "Pendiente",
                badgeColor = if (accessibilityEnabled) palette.emerald else palette.amber,
                badgeContainer = if (accessibilityEnabled) palette.emeraldContainer else palette.amberContainer,
                testTag = "mode_accessibility_option",
                onClick = { onSelectMode(WhatsAppMode.ACCESSIBILITY) }
            )

            AnimatedVisibility(visible = whatsappMode == WhatsAppMode.ACCESSIBILITY) {
                Column(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!accessibilityEnabled) {
                        Surface(
                            color = palette.amberContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.amber.copy(alpha = 0.6f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Cómo activar en Android 13–16 (si aparece \"Ajuste restringido\"):",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "1. Toca \"Info de la App\" → menú ⋮ (arriba derecha) → \"Permitir ajustes restringidos\".\n2. Toca \"Abrir Ajustes de Accesibilidad\" → Apps descargadas → activa \"Premiación La Primera\".",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                PermissionStatusHelper.appDetailsIntent(context).apply {
                                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_app_info_restricted_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, palette.amber),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.amber)
                                ) {
                                    Text("Paso 1: Abrir Info de la App (Ajustes restringidos)")
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(PermissionStatusHelper.accessibilitySettingsIntent())
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_accessibility_settings_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (accessibilityEnabled) palette.emeraldContainer else palette.amberContainer,
                                contentColor = if (accessibilityEnabled) palette.emerald else palette.amber
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccessibilityNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.settings_open_accessibility),
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = "Espera antes de regresar a Premiación La Primera:",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(800L to "800 ms", 1200L to "1200 ms", 2000L to "2000 ms").forEach { (ms, label) ->
                            FilterChip(
                                selected = accessibilityReturnDelayMs == ms,
                                onClick = { onSelectReturnDelay(ms) },
                                label = { Text(label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.crimsonContainer,
                                    selectedLabelColor = palette.crimson
                                ),
                                modifier = Modifier.testTag("return_delay_${ms}")
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onTestAccessibility,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_accessibility_send_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.emerald),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.emerald)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Probar Auto-Envío al Operador")
                    }
                }
            }

            // MODE 2: Local Open-Source HTTP API (WAHA / Evolution API / Baileys)
            ModeOptionCard(
                selected = whatsappMode == WhatsAppMode.LOCAL_API,
                title = stringResource(R.string.settings_mode_local_api),
                subtitle = "Envío HTTP POST 100% en segundo plano vía WorkManager hacia tu instancia local (WAHA, Evolution API o Baileys) sin depender de n8n.",
                testTag = "mode_local_api_option",
                onClick = { onSelectMode(WhatsAppMode.LOCAL_API) }
            )

            AnimatedVisibility(visible = whatsappMode == WhatsAppMode.LOCAL_API) {
                Column(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = localApiUrl,
                        onValueChange = onLocalApiUrlChange,
                        label = { Text("URL Base / Endpoint") },
                        placeholder = {
                            Text(
                                "http://192.168.1.50:3000/api/sendText",
                                color = palette.textMuted
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_api_url_input")
                    )

                    OutlinedTextField(
                        value = localApiSession,
                        onValueChange = onLocalApiSessionChange,
                        label = { Text(stringResource(R.string.settings_local_api_session)) },
                        placeholder = { Text("default", color = palette.textMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_api_session_input")
                    )

                    OutlinedTextField(
                        value = localApiKey,
                        onValueChange = onLocalApiKeyChange,
                        label = { Text(stringResource(R.string.settings_local_api_key)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_api_key_input")
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LocalApiAuthType.entries.forEach { auth ->
                            FilterChip(
                                selected = localApiAuthType == auth,
                                onClick = { onLocalApiAuthTypeChange(auth) },
                                label = { Text(auth.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.cyanContainer,
                                    selectedLabelColor = palette.cyan
                                ),
                                modifier = Modifier.testTag("auth_type_${auth.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTestLocalApi,
                            enabled = webhookTestState !is WebhookTestState.Sending,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_local_api_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.cyan),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.cyan)
                        ) {
                            if (webhookTestState is WebhookTestState.Sending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.cyan
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.CloudUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_test_connection))
                        }

                        OutlinedButton(
                            onClick = onToggleJsonPreview,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("toggle_json_preview_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.outline),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Code,
                                contentDescription = "Ver JSON",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("JSON")
                        }
                    }

                    when (webhookTestState) {
                        is WebhookTestState.Success -> {
                            Surface(
                                color = palette.emeraldContainer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.emerald)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, null, tint = palette.emerald)
                                    Text(
                                        text = webhookTestState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.emerald
                                    )
                                }
                            }
                        }
                        is WebhookTestState.Error -> {
                            Surface(
                                color = palette.crimsonContainer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.crimson)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Error, null, tint = palette.crimson)
                                    Text(
                                        text = webhookTestState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }
                        else -> Unit
                    }

                    AnimatedVisibility(visible = showJsonPreview) {
                        val sampleContact = remember(activeContacts) {
                            activeContacts.firstOrNull { it.roleEnum() == ContactRole.OPERADOR }
                                ?: activeContacts.firstOrNull()
                                ?: WhatsAppContactEntity(
                                    id = 0,
                                    name = "Operador Turno",
                                    phone = "+18095550101",
                                    role = ContactRole.OPERADOR.name,
                                    isActive = true
                                )
                        }
                        val previewJson = remember(sampleContact, localApiSession) {
                            WebhookClientFactory.toPrettyJson(
                                WhatsAppWebhookPayload.forContact(
                                    session = localApiSession,
                                    contact = sampleContact,
                                    horaAlerta = "14:36",
                                    horaCierre = "14:38",
                                    loterias = listOf("GANAMAS (GM)"),
                                    messageText = WhatsAppWebhookPayload.buildAlertMessage(
                                        lotteries = listOf("GANAMAS (GM)"),
                                        closeTime12h = "2:38 PM"
                                    )
                                )
                            )
                        }
                        Surface(
                            color = palette.bg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.outline)
                        ) {
                            Text(
                                text = previewJson,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.cyan,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }

            // MODE 3: Direct WhatsApp Intent (Manual Backup)
            ModeOptionCard(
                selected = whatsappMode == WhatsAppMode.DIRECT_INTENT,
                title = stringResource(R.string.settings_mode_direct),
                subtitle = "Respaldo manual: abre WhatsApp con el mensaje prellenado para el contacto configurado que elijas.",
                testTag = "mode_direct_option",
                onClick = { onSelectMode(WhatsAppMode.DIRECT_INTENT) }
            )

            AnimatedVisibility(visible = whatsappMode == WhatsAppMode.DIRECT_INTENT) {
                OutlinedButton(
                    onClick = onTestDirectClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("test_direct_whatsapp_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.emerald),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.emerald)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (activeContacts.size > 1) {
                            "Elegir Contacto y Probar WhatsApp (${activeContacts.size})"
                        } else {
                            "Probar Apertura Directa WhatsApp"
                        }
                    )
                }
            }

            // WhatsApp Target Package Selector
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Aplicación Destino de WhatsApp",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WhatsAppPackagePreference.entries.forEach { pkgPref ->
                    val selected = whatsappPackagePreference == pkgPref
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) palette.cardElevated else palette.bg,
                        border = BorderStroke(
                            1.dp,
                            if (selected) palette.cyan else palette.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPackagePreference(pkgPref) }
                            .testTag("whatsapp_pkg_${pkgPref.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectPackagePreference(pkgPref) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = palette.cyan,
                                    unselectedColor = palette.textSecondary
                                )
                            )
                            Column {
                                Text(
                                    text = pkgPref.displayTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary
                                )
                                if (pkgPref.packageName != null) {
                                    Text(
                                        text = pkgPref.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Automatic Supervisor Escalation Delay Selector
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Escalado Automático al Supervisor",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = "Si el operador no confirma la alerta -2 min antes de este límite, se notificará automáticamente a los contactos con rol Supervisor.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(60, 90, 120).forEach { secs ->
                    FilterChip(
                        selected = escalationDelaySeconds == secs,
                        onClick = { onSelectEscalationDelay(secs) },
                        label = { Text(if (secs == 90) "90 s (Rec.)" else "$secs s", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.amberContainer,
                            selectedLabelColor = palette.amber
                        ),
                        modifier = Modifier.testTag("escalation_delay_$secs")
                    )
                }
            }
        }
    }
}

@Composable
internal fun ModeOptionCard(
    selected: Boolean,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    badgeColor: Color = Color.Transparent,
    badgeContainer: Color = Color.Transparent,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalAlertaColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.cardElevated else palette.bg,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.crimson else palette.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = palette.crimson,
                    unselectedColor = palette.textSecondary
                )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (badgeText != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = badgeContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}
