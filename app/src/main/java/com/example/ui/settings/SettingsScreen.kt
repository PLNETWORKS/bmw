package com.example.ui.settings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.CriticalPermissionsStatus
import com.example.data.firebase.AppUserRole
import com.example.data.firebase.AuthorizedUserRecord
import com.example.data.model.ContactRole
import com.example.data.model.OperatorConfig
import com.example.data.model.ThemeMode
import com.example.data.model.WhatsAppContactEntity
import com.example.data.model.WhatsAppMode
import com.example.ui.WebhookTestState
import com.example.ui.components.TripleCorporateBrandCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAlertaColors

@Composable
fun SettingsScreen(
    nowMillis: Long,
    config: OperatorConfig,
    contacts: List<WhatsAppContactEntity>,
    permissionsStatus: CriticalPermissionsStatus,
    accessibilityEnabled: Boolean,
    webhookTestState: WebhookTestState,
    userRecord: AuthorizedUserRecord? = null,
    authorizedUsers: List<AuthorizedUserRecord> = emptyList(),
    totalLotteriesCount: Int = 86,
    isOnline: Boolean = true,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSaveContact: (id: Long, name: String, phone: String, role: ContactRole, isActive: Boolean) -> Unit,
    onToggleContactActive: (Long, Boolean) -> Unit,
    onDeleteContact: (WhatsAppContactEntity) -> Unit,
    onSaveConfig: (OperatorConfig) -> Unit,
    onTestLocalApi: (OperatorConfig) -> Unit,
    onTestAccessibility: (OperatorConfig) -> Unit,
    onTestDirectWhatsApp: (phone: String, name: String?) -> Unit,
    onSimulateAlert: () -> Unit,
    onReprogramAlarms: () -> Unit,
    onOpenPermissions: () -> Unit,
    onResetWebhookTest: () -> Unit,
    onSaveAuthorizedUser: (email: String, fullName: String, phone: String, role: AppUserRole, active: Boolean, alsoAddWhatsApp: Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onToggleAuthorizedUserActive: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteAuthorizedUser: (String) -> Unit = {},
    onOpenLotteryCatalogCrud: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val palette = LocalAlertaColors.current
    val context = LocalContext.current

    var whatsappMode by remember { mutableStateOf(config.whatsappMode) }
    var whatsappPackagePreference by remember { mutableStateOf(config.whatsappPackagePreference) }
    var localApiUrl by remember { mutableStateOf(config.localApiUrl) }
    var localApiSession by remember { mutableStateOf(config.localApiSession) }
    var localApiKey by remember { mutableStateOf(config.localApiKey) }
    var localApiAuthType by remember { mutableStateOf(config.localApiAuthType) }
    var escalationDelaySeconds by remember { mutableIntStateOf(config.escalationDelaySeconds) }
    var accessibilityReturnDelayMs by remember { mutableLongStateOf(config.accessibilityReturnDelayMs) }
    var forceMaxVolume by remember { mutableStateOf(config.forceMaxVolume) }
    var vibrateOnAlert by remember { mutableStateOf(config.vibrateOnAlert) }
    var torchPulseOnAlert by remember { mutableStateOf(config.torchPulseOnAlert) }
    var soundScheduleMode by remember { mutableStateOf(config.soundScheduleMode) }
    var soundAfterMinuteOfDay by remember { mutableIntStateOf(config.soundAfterMinuteOfDay) }
    var soundRangeStartMinuteOfDay by remember { mutableIntStateOf(config.soundRangeStartMinuteOfDay) }
    var soundRangeEndMinuteOfDay by remember { mutableIntStateOf(config.soundRangeEndMinuteOfDay) }
    var timelineStepMinutes by remember { mutableIntStateOf(config.timelineStepMinutes) }
    var showJsonPreview by remember { mutableStateOf(false) }

    var editingContact by remember { mutableStateOf<WhatsAppContactEntity?>(null) }
    var showContactDialog by remember { mutableStateOf(false) }
    var showDirectPickerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(config) {
        whatsappMode = config.whatsappMode
        whatsappPackagePreference = config.whatsappPackagePreference
        localApiUrl = config.localApiUrl
        localApiSession = config.localApiSession
        localApiKey = config.localApiKey
        localApiAuthType = config.localApiAuthType
        escalationDelaySeconds = config.escalationDelaySeconds
        accessibilityReturnDelayMs = config.accessibilityReturnDelayMs
        forceMaxVolume = config.forceMaxVolume
        vibrateOnAlert = config.vibrateOnAlert
        torchPulseOnAlert = config.torchPulseOnAlert
        soundScheduleMode = config.soundScheduleMode
        soundAfterMinuteOfDay = config.soundAfterMinuteOfDay
        soundRangeStartMinuteOfDay = config.soundRangeStartMinuteOfDay
        soundRangeEndMinuteOfDay = config.soundRangeEndMinuteOfDay
        timelineStepMinutes = config.timelineStepMinutes
    }

    val activeContacts = remember(contacts) { contacts.filter { it.isActive } }

    fun currentDraft(): OperatorConfig = config.copy(
        whatsappMode = whatsappMode,
        whatsappPackagePreference = whatsappPackagePreference,
        localApiUrl = localApiUrl.trim(),
        localApiSession = localApiSession.trim().ifEmpty { "default" },
        localApiKey = localApiKey.trim(),
        localApiAuthType = localApiAuthType,
        escalationDelaySeconds = escalationDelaySeconds,
        accessibilityReturnDelayMs = accessibilityReturnDelayMs,
        forceMaxVolume = forceMaxVolume,
        vibrateOnAlert = vibrateOnAlert,
        torchPulseOnAlert = torchPulseOnAlert,
        soundScheduleMode = soundScheduleMode,
        soundAfterMinuteOfDay = soundAfterMinuteOfDay,
        soundRangeStartMinuteOfDay = soundRangeStartMinuteOfDay,
        soundRangeEndMinuteOfDay = soundRangeEndMinuteOfDay,
        timelineStepMinutes = timelineStepMinutes
    )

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                    TripleCorporateBrandCard(
                        subtitle = "Control de acceso RBAC, catálogo de sorteos, política de sonido, WhatsApp y diagnóstico del motor"
                    )
                }
            }

            // 0. Active Corporate Account, Role & Sign Out Card
            if (userRecord != null) {
                item {
                    val role = userRecord.roleEnum()
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_account_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = if (role == AppUserRole.SUPERUSER) palette.crimson else palette.amber,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = userRecord.fullName.ifBlank { userRecord.normalizedEmail() },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = userRecord.normalizedEmail(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isOnline) palette.emeraldContainer else palette.amberContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                            contentDescription = null,
                                            tint = if (isOnline) palette.emerald else palette.amber,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (isOnline) "En línea" else "Offline",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isOnline) palette.emerald else palette.amber
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (role == AppUserRole.SUPERUSER) palette.crimsonContainer else palette.amberContainer
                                ) {
                                    Text(
                                        text = if (role == AppUserRole.SUPERUSER) {
                                            "Rol: Superusuario (Único)"
                                        } else {
                                            "Rol: ${role.displayTitle}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (role == AppUserRole.SUPERUSER) palette.crimson else palette.amber,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }

                                OutlinedButton(
                                    onClick = onSignOut,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, palette.crimson),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = palette.crimson
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("settings_sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cerrar sesión")
                                }
                            }
                        }
                    }
                }
            }

            // 0B. Superusuario-Only: Users & Roles Management + Lottery CRUD Shortcut
            if (userRecord?.roleEnum()?.canManageUsers == true) {
                item {
                    AuthorizedUsersSection(
                        users = authorizedUsers,
                        isOnline = isOnline,
                        onSaveUser = onSaveAuthorizedUser,
                        onToggleActive = onToggleAuthorizedUserActive,
                        onDeleteUser = onDeleteAuthorizedUser
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.card,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_lottery_crud_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = palette.crimson
                                )
                                Column {
                                    Text(
                                        text = "Gestión de Sorteos (CRUD)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "$totalLotteriesCount sorteos sincronizados con Firestore y respaldo local Room",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = onOpenLotteryCatalogCrud,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = palette.crimsonContainer,
                                    contentColor = palette.crimson
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_lottery_crud_button")
                            ) {
                                Text(
                                    text = "Administrar Sorteos (Crear / Editar / Eliminar)",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 1. Visual Theme Mode Selector (Claro / Oscuro / Automático)
            item {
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Palette, contentDescription = null, tint = palette.cyan)
                            Column {
                                Text(
                                    text = "Tema Visual de la Interfaz",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "La pantalla de Alerta Crítica conserva siempre su rojo de emergencia",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }

                        val themeOptions = listOf(
                            Triple(ThemeMode.LIGHT, "Claro", Icons.Filled.LightMode),
                            Triple(ThemeMode.DARK, "Oscuro", Icons.Filled.DarkMode),
                            Triple(ThemeMode.SYSTEM, "Sistema", Icons.Filled.BrightnessAuto)
                        )

                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("theme_mode_selector")
                        ) {
                            themeOptions.forEachIndexed { index, (mode, label, icon) ->
                                val selected = config.themeMode == mode
                                SegmentedButton(
                                    selected = selected,
                                    onClick = { onSelectThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = themeOptions.size
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = palette.crimson,
                                        activeContentColor = Color.White,
                                        inactiveContainerColor = palette.bg,
                                        inactiveContentColor = palette.textSecondary
                                    ),
                                    modifier = Modifier.testTag("theme_option_${mode.name.lowercase()}")
                                ) {
                                    Text(label, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // 1B. Sound Schedule Policy & Interactive Timeline
            item {
                SoundScheduleSection(
                    nowMillis = nowMillis,
                    draftConfig = currentDraft(),
                    onSelectMode = { soundScheduleMode = it },
                    onAfterMinuteChange = { soundAfterMinuteOfDay = it },
                    onRangeChange = { startMin, endMin ->
                        soundRangeStartMinuteOfDay = startMin
                        soundRangeEndMinuteOfDay = endMin
                    },
                    onStepChange = { timelineStepMinutes = it }
                )
            }

            // 2. Dynamic WhatsApp Contacts Manager
            item {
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
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Contactos de Notificación WhatsApp",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${activeContacts.size} activo(s) de ${contacts.size} registrado(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    editingContact = null
                                    showContactDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("add_contact_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = palette.emeraldContainer,
                                    contentColor = palette.emerald
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Agregar Contacto", maxLines = 1)
                            }
                        }

                        if (contacts.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.bg,
                                border = BorderStroke(1.dp, palette.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PersonAdd,
                                        contentDescription = null,
                                        tint = palette.textMuted,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Sin contactos registrados",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = "Agrega operadores (-2 min) y supervisores (escalado) para enviar avisos automáticos o directos.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                contacts.forEach { contact ->
                                    WhatsAppContactCard(
                                        contact = contact,
                                        showDirectSendAction = whatsappMode == WhatsAppMode.DIRECT_INTENT && contact.isActive,
                                        onToggleActive = { active ->
                                            onToggleContactActive(contact.id, active)
                                        },
                                        onEdit = {
                                            editingContact = contact
                                            showContactDialog = true
                                        },
                                        onDelete = { onDeleteContact(contact) },
                                        onSendDirect = {
                                            onTestDirectWhatsApp(contact.phone, contact.name)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. 3-Mode WhatsApp Dispatch, Package Preference & Supervisor Escalation
            item {
                WhatsAppDispatchSection(
                    context = context,
                    whatsappMode = whatsappMode,
                    onSelectMode = { mode ->
                        whatsappMode = mode
                        onResetWebhookTest()
                    },
                    accessibilityEnabled = accessibilityEnabled,
                    accessibilityReturnDelayMs = accessibilityReturnDelayMs,
                    onSelectReturnDelay = { accessibilityReturnDelayMs = it },
                    whatsappPackagePreference = whatsappPackagePreference,
                    onSelectPackagePreference = { whatsappPackagePreference = it },
                    escalationDelaySeconds = escalationDelaySeconds,
                    onSelectEscalationDelay = { escalationDelaySeconds = it },
                    localApiUrl = localApiUrl,
                    onLocalApiUrlChange = {
                        localApiUrl = it
                        onResetWebhookTest()
                    },
                    localApiSession = localApiSession,
                    onLocalApiSessionChange = { localApiSession = it },
                    localApiKey = localApiKey,
                    onLocalApiKeyChange = { localApiKey = it },
                    localApiAuthType = localApiAuthType,
                    onLocalApiAuthTypeChange = { localApiAuthType = it },
                    showJsonPreview = showJsonPreview,
                    onToggleJsonPreview = { showJsonPreview = !showJsonPreview },
                    activeContacts = activeContacts,
                    webhookTestState = webhookTestState,
                    onTestLocalApi = { onTestLocalApi(currentDraft()) },
                    onTestAccessibility = { onTestAccessibility(currentDraft()) },
                    onTestDirectClick = {
                        when {
                            activeContacts.size > 1 -> showDirectPickerDialog = true
                            activeContacts.size == 1 -> {
                                val c = activeContacts.first()
                                onTestDirectWhatsApp(c.phone, c.name)
                            }
                            else -> onTestDirectWhatsApp("", null)
                        }
                    }
                )
            }

            // 4. Audio & Vibration Engine
            item {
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = palette.amber)
                            Text(
                                text = "Motor de Alerta Crítica",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                        }

                        SettingSwitchRow(
                            title = "Forzar Volumen de Alarma al 100%",
                            subtitle = "En alertas con sonido, ignora silencio/vibración usando STREAM_ALARM",
                            checked = forceMaxVolume,
                            onCheckedChange = { forceMaxVolume = it }
                        )

                        SettingSwitchRow(
                            title = "Vibración Opcional (Alertas con Sonido)",
                            subtitle = "Activa vibración continua junto al sonido y luz máxima; las alertas silenciosas usan solo luz/LED",
                            checked = vibrateOnAlert,
                            onCheckedChange = { vibrateOnAlert = it }
                        )

                        SettingSwitchRow(
                            title = "Pulso de Linterna / Flash LED de Respaldo",
                            subtitle = "Parpadeo continuo con flash de cámara hasta confirmar (ideal en equipos sin LED RGB dedicado)",
                            checked = torchPulseOnAlert,
                            onCheckedChange = { torchPulseOnAlert = it }
                        )
                    }
                }
            }

            // 5. Tools, Diagnostics & Security / Deployment Advisory
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.card,
                    border = BorderStroke(1.dp, palette.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Build, contentDescription = null, tint = palette.cyan)
                            Column {
                                Text(
                                    text = "Herramientas y Diagnóstico",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Pruebas de alerta en vivo, sincronización del motor y estado de permisos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }

                        Button(
                            onClick = onSimulateAlert,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("simulate_critical_alert_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.crimson,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_test_alert),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onReprogramAlarms,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("reprogram_alarms_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, palette.outline),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = palette.bg,
                                    contentColor = palette.textPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.action_reprogram_alarms), maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = onOpenPermissions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_open_permissions_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (permissionsStatus.allGranted) palette.emerald else palette.amber
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = palette.bg,
                                    contentColor = if (permissionsStatus.allGranted) palette.emerald else palette.amber
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Permisos Críticos (${permissionsStatus.grantedCount}/5)",
                                    maxLines = 1
                                )
                            }
                        }

                        // Security & Enterprise Deployment Advisory
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.amberContainer,
                            border = BorderStroke(1.dp, palette.amber.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("accessibility_advisory_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = palette.amber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Nota Operativa y Seguridad de Envío",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "El modo Auto-Envío Nativo (AccessibilityService) está diseñado para distribución directa / APK empresarial en dispositivos operativos dedicados. Si el equipo permanece bloqueado con PIN o huella biométrica, recomendamos usar el modo API HTTP Local Open-Source (WAHA / Evolution API / Baileys) para garantizar entregas 100% en segundo plano.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Save Primary Button
            item {
                Button(
                    onClick = { onSaveConfig(currentDraft()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("save_settings_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.emerald,
                        contentColor = palette.onAccentButton
                    )
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.settings_save),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showContactDialog) {
        ContactEditorDialog(
            initialContact = editingContact,
            onDismiss = { showContactDialog = false },
            onSave = { id, name, phone, role, active ->
                onSaveContact(id, name, phone, role, active)
                showContactDialog = false
            }
        )
    }

    if (showDirectPickerDialog) {
        DirectWhatsAppContactPickerDialog(
            contacts = activeContacts,
            onDismiss = { showDirectPickerDialog = false },
            onSelectContact = { selected ->
                showDirectPickerDialog = false
                onTestDirectWhatsApp(selected.phone, selected.name)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhatsAppContactCard(
    contact: WhatsAppContactEntity,
    showDirectSendAction: Boolean,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSendDirect: () -> Unit
) {
    val palette = LocalAlertaColors.current
    val role = contact.roleEnum()
    val isSupervisor = role == ContactRole.SUPERVISOR
    val roleColor = if (isSupervisor) palette.amber else palette.emerald
    val roleBg = if (isSupervisor) palette.amberContainer else palette.emeraldContainer

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (contact.isActive) palette.cardElevated else palette.bg,
        border = BorderStroke(
            1.dp,
            if (contact.isActive) roleColor.copy(alpha = 0.45f) else palette.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("contact_card_${contact.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (contact.isActive) palette.textPrimary else palette.textMuted
                        )
                        Surface(color = roleBg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = role.displayTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = roleColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = contact.phone,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = if (contact.isActive) palette.cyan else palette.textMuted
                    )
                    Text(
                        text = role.alertDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Switch(
                    checked = contact.isActive,
                    onCheckedChange = onToggleActive,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccentButton,
                        checkedTrackColor = palette.emerald,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.card
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showDirectSendAction) {
                    IconButton(
                        onClick = onSendDirect,
                        modifier = Modifier.testTag("contact_direct_send_${contact.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Enviar prueba directa a ${contact.name}",
                            tint = palette.emerald,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("contact_edit_${contact.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Editar ${contact.name}",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("contact_delete_${contact.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Eliminar ${contact.name}",
                        tint = palette.crimson,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAlertaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccentButton,
                checkedTrackColor = palette.emerald,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.bg
            )
        )
    }
}
