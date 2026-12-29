package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AlertaCierresApplication
import com.example.alarm.CriticalAlarmService
import com.example.alarm.CriticalPermissionsStatus
import com.example.alarm.PermissionStatusHelper
import com.example.data.firebase.AppUserRole
import com.example.data.firebase.AuthorizedUserRecord
import com.example.data.firebase.FirestoreCatalogAndAuditRepository
import com.example.data.firebase.LotteryCrudDraft
import com.example.data.model.AlarmBlock
import com.example.data.model.AuditLogEntity
import com.example.data.model.ContactRole
import com.example.data.model.ContactValidation
import com.example.data.model.DayOfWeekUtil
import com.example.data.model.LotteryEntity
import com.example.data.model.OperatorConfig
import com.example.data.model.ScheduledAlarmInstance
import com.example.data.model.ThemeMode
import com.example.data.model.WhatsAppContactEntity
import com.example.data.remote.WebhookClientFactory
import com.example.data.remote.WhatsAppDirectHelper
import com.example.data.remote.WhatsAppWebhookPayload
import com.example.data.remote.WhatsAppWebhookWorker
import com.example.whatsapp.AutoSendJob
import com.example.whatsapp.WhatsAppAutoSendOrchestrator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface WebhookTestState {
    data object Idle : WebhookTestState
    data object Sending : WebhookTestState
    data class Success(val message: String) : WebhookTestState
    data class Error(val message: String) : WebhookTestState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    application: Application,
    val currentUserUid: String,
    initialUserRecord: AuthorizedUserRecord
) : AndroidViewModel(application) {

    private val app = application as AlertaCierresApplication
    private val container = app.container
    private val repository = container.lotteryRepository
    private val preferences = container.preferencesRepository
    private val scheduler = container.alarmScheduler
    private val accessRepo = container.firestoreAccessRepository
    private val cloudRepo = container.firestoreCatalogAndAuditRepository
    private val networkObserver = container.networkObserver

    val currentRole: AppUserRole = initialUserRecord.roleEnum()
    val currentUserRecord: AuthorizedUserRecord = initialUserRecord

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private val _selectedScheduleDay = MutableStateFlow(DayOfWeekUtil.todayCalendarDay())
    val selectedScheduleDay: StateFlow<Int> = _selectedScheduleDay.asStateFlow()

    private val _permissionsStatus = MutableStateFlow(PermissionStatusHelper.checkAll(application))
    val permissionsStatus: StateFlow<CriticalPermissionsStatus> = _permissionsStatus.asStateFlow()

    private val _accessibilityEnabled = MutableStateFlow(
        PermissionStatusHelper.isAccessibilityServiceEnabled(application)
    )
    val accessibilityEnabled: StateFlow<Boolean> = _accessibilityEnabled.asStateFlow()

    private val _writeSettingsGranted = MutableStateFlow(
        PermissionStatusHelper.canWriteSettings(application)
    )
    val writeSettingsGranted: StateFlow<Boolean> = _writeSettingsGranted.asStateFlow()

    private val _nextAlarm = MutableStateFlow<ScheduledAlarmInstance?>(null)
    val nextAlarm: StateFlow<ScheduledAlarmInstance?> = _nextAlarm.asStateFlow()

    private val _upcomingAlarms = MutableStateFlow<List<ScheduledAlarmInstance>>(emptyList())
    val upcomingAlarms: StateFlow<List<ScheduledAlarmInstance>> = _upcomingAlarms.asStateFlow()

    private val _webhookTestState = MutableStateFlow<WebhookTestState>(WebhookTestState.Idle)
    val webhookTestState: StateFlow<WebhookTestState> = _webhookTestState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkObserver.observeIsOnline().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = networkObserver.isCurrentlyOnline()
    )

    val operatorConfig: StateFlow<OperatorConfig> = preferences.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OperatorConfig()
    )

    val allLotteries: StateFlow<List<LotteryEntity>> = repository.observeAllLotteries().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val whatsAppContacts: StateFlow<List<WhatsAppContactEntity>> = repository
        .observeWhatsAppContacts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val selectedDayBlocks: StateFlow<List<AlarmBlock>> = _selectedScheduleDay
        .flatMapLatest { day -> repository.observeAlarmBlocksForDay(day) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.observeAuditLogs().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val authorizedUsers: StateFlow<List<AuthorizedUserRecord>> =
        if (currentRole.canManageUsers) {
            accessRepo.observeAllAuthorizedUsers()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Authorized users listener error", error)
                    emit(emptyList())
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = emptyList()
                )
        } else {
            flowOf(emptyList<AuthorizedUserRecord>()).stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )
        }

    init {
        // 1. Offline-first local Room bootstrap & alarm scheduling (never depends on network)
        viewModelScope.launch(Dispatchers.IO) {
            refreshPermissions()
            repository.ensureSeeded()
            refreshAlarmSchedule()
        }

        // 2. Cloud Firestore catalog sync -> Room offline backup
        viewModelScope.launch(Dispatchers.IO) {
            if (currentRole.canManageLotteries) {
                cloudRepo.seedOfficialCatalogToCloudIfEmpty()
            }
            cloudRepo.observeCloudLotteries()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Cloud lotteries sync paused (offline/error)", error)
                }
                .collect { cloudLotteries ->
                    if (cloudLotteries.isNotEmpty()) {
                        val (entities, rules) = FirestoreCatalogAndAuditRepository
                            .mapCloudLotteriesToRoom(cloudLotteries)
                        if (entities.isNotEmpty()) {
                            repository.syncCatalogFromCloud(entities, rules)
                            refreshAlarmSchedule()
                        }
                    }
                }
        }

        // 3. Cloud Firestore audit logs sync -> Room (Superusuario & Supervisor)
        if (currentRole.canViewAudit) {
            viewModelScope.launch(Dispatchers.IO) {
                cloudRepo.observeCloudAuditLogs(currentRole)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Cloud audit sync paused (offline/error)", error)
                    }
                    .collect { cloudLogs ->
                        if (cloudLogs.isNotEmpty()) {
                            repository.mergeCloudAuditLogs(cloudLogs)
                        }
                    }
            }
        }

        // 4. 1-second live telemetry clock & automatic next-alarm refresh
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                _nowMillis.value = now
                val currentNext = _nextAlarm.value
                if (currentNext != null && now >= currentNext.alertTriggerMillis + 1_000L) {
                    withContext(Dispatchers.IO) {
                        refreshAlarmSchedule(now)
                    }
                }
                delay(1_000L)
            }
        }
    }

    fun selectScheduleDay(calendarDay: Int) {
        _selectedScheduleDay.value = calendarDay
    }

    fun refreshPermissions() {
        val ctx = getApplication<Application>()
        _permissionsStatus.value = PermissionStatusHelper.checkAll(ctx)
        _accessibilityEnabled.value = PermissionStatusHelper.isAccessibilityServiceEnabled(ctx)
        _writeSettingsGranted.value = PermissionStatusHelper.canWriteSettings(ctx)
    }

    fun setThemeMode(themeMode: ThemeMode) {
        if (!currentRole.canEditSettings) return
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setThemeMode(themeMode)
        }
    }

    private suspend fun refreshAlarmSchedule(
        nowMillis: Long = System.currentTimeMillis()
    ): ScheduledAlarmInstance? {
        val next = scheduler.scheduleNextAlarm(nowMillis)
        _nextAlarm.value = next
        _upcomingAlarms.value = if (next != null) {
            repository.findUpcomingScheduledAlarms(count = 3, nowMillis = nowMillis)
        } else {
            emptyList()
        }
        return next
    }

    fun toggleEngine(enabled: Boolean) {
        if (!currentRole.canEditSettings) {
            _statusBanner.value = "Solo Superusuario o Supervisor puede pausar el motor"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setEngineEnabled(enabled)
            refreshAlarmSchedule()
            _statusBanner.value = if (enabled) {
                "Motor de alarmas exactas activado y sincronizado"
            } else {
                "Alarmas pausadas manualmente"
            }
        }
    }

    fun reprogramAlarms() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSeeded()
            val next = refreshAlarmSchedule()
            _statusBanner.value = if (next != null) {
                "Próxima alerta exacta programada: ${next.block.alertTime12h} (${next.block.principalCount} principales)"
            } else {
                "Motor en pausa o sin sorteos activos"
            }
        }
    }

    // ==================== SUPERUSUARIO: LOTTERIES CRUD ====================

    suspend fun getLotteryDraftForEdit(lotteryId: Int): LotteryCrudDraft? =
        withContext(Dispatchers.IO) {
            repository.getLotteryDraftForEdit(lotteryId)
        }

    fun saveLotteryCrud(draft: LotteryCrudDraft, isEditing: Boolean) {
        if (!currentRole.canManageLotteries) {
            _statusBanner.value = "Solo el Superusuario puede modificar el catálogo de sorteos"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val existingId = if (isEditing && draft.id > 0) draft.id else null
            val nextId = existingId ?: repository.getNextAvailableLotteryId()
            // Update local Room backup immediately so alarms fire reliably even offline
            repository.upsertLotteryLocal(nextId, draft)
            refreshAlarmSchedule()

            val cloudResult = cloudRepo.saveLottery(
                draft = draft,
                existingNumericId = existingId,
                nextAvailableNumericId = nextId
            )
            _statusBanner.value = if (cloudResult.isSuccess) {
                if (isEditing) "Sorteo \"${draft.name}\" actualizado en la nube"
                else "Sorteo \"${draft.name}\" creado y sincronizado"
            } else {
                "Guardado localmente; se sincronizará al restablecer conexión"
            }
        }
    }

    fun toggleLotteryEnabled(lotteryId: Int, enabled: Boolean) {
        if (!currentRole.canManageLotteries) {
            _statusBanner.value = "Solo el Superusuario puede activar o desactivar sorteos"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.setLotteryEnabled(lotteryId, enabled)
            refreshAlarmSchedule()
            cloudRepo.setCloudLotteryEnabled(lotteryId, enabled)
        }
    }

    fun deleteLotteryCrud(lotteryId: Int) {
        if (!currentRole.canManageLotteries) {
            _statusBanner.value = "Solo el Superusuario puede eliminar sorteos"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteLotteryLocal(lotteryId)
            refreshAlarmSchedule()
            val cloudResult = cloudRepo.deleteCloudLottery(lotteryId)
            _statusBanner.value = if (cloudResult.isSuccess) {
                "Sorteo eliminado del catálogo y la nube"
            } else {
                "Sorteo eliminado localmente; pendiente sincronizar con Firestore"
            }
        }
    }

    // ==================== SUPERUSUARIO: AUTHORIZED USERS RBAC ====================

    fun saveAuthorizedUser(
        email: String,
        fullName: String,
        whatsappPhone: String,
        role: AppUserRole,
        active: Boolean,
        alsoAddWhatsAppContact: Boolean
    ) {
        if (!currentRole.canManageUsers) {
            _statusBanner.value = "Solo el Superusuario puede gestionar usuarios y roles"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val normalizedTarget = com.example.data.firebase.EmailValidation.normalize(email)
            val isEditingExisting = authorizedUsers.value.any { it.normalizedEmail() == normalizedTarget }
            val result = accessRepo.saveAuthorizedUser(
                rawEmail = email,
                fullName = fullName,
                whatsappPhone = whatsappPhone,
                role = role,
                active = active,
                isEditingExisting = isEditingExisting
            )
            result.onSuccess {
                if (alsoAddWhatsAppContact && whatsappPhone.isNotBlank()) {
                    val normalizedPhone = ContactValidation.normalizeInternationalPhone(whatsappPhone)
                    if (ContactValidation.isValidInternationalPhone(normalizedPhone)) {
                        val contactRole = if (role == AppUserRole.SUPERVISOR) {
                            ContactRole.SUPERVISOR
                        } else {
                            ContactRole.OPERADOR
                        }
                        repository.upsertWhatsAppContact(
                            WhatsAppContactEntity(
                                name = fullName.trim(),
                                phone = normalizedPhone,
                                role = contactRole.name,
                                isActive = active
                            )
                        )
                    }
                }
                _statusBanner.value = "Usuario \"$fullName\" guardado (${role.displayTitle})"
            }.onFailure { ex ->
                _statusBanner.value = ex.localizedMessage ?: "No se pudo guardar el usuario en Firestore"
            }
        }
    }

    fun toggleAuthorizedUserActive(email: String, active: Boolean) {
        if (!currentRole.canManageUsers) return
        viewModelScope.launch(Dispatchers.IO) {
            val result = accessRepo.setAuthorizedUserActive(email, active)
            result.onSuccess {
                _statusBanner.value = if (active) {
                    "Acceso activado para $email"
                } else {
                    "Acceso desactivado para $email"
                }
            }.onFailure { ex ->
                _statusBanner.value = ex.localizedMessage ?: "Error al actualizar estado del usuario"
            }
        }
    }

    fun deleteAuthorizedUser(email: String) {
        if (!currentRole.canManageUsers) return
        viewModelScope.launch(Dispatchers.IO) {
            val result = accessRepo.deleteAuthorizedUser(email)
            result.onSuccess {
                _statusBanner.value = "Usuario $email eliminado"
            }.onFailure { ex ->
                _statusBanner.value = ex.localizedMessage ?: "No se pudo eliminar el usuario"
            }
        }
    }

    // ==================== WHATSAPP CONTACTS CRUD ====================

    fun saveWhatsAppContact(
        existingId: Long = 0L,
        name: String,
        rawPhone: String,
        role: ContactRole,
        isActive: Boolean = true
    ) {
        if (!currentRole.canEditSettings) return
        val cleanName = name.trim()
        val normalizedPhone = ContactValidation.normalizeInternationalPhone(rawPhone)
        if (cleanName.isEmpty() || !ContactValidation.isValidInternationalPhone(normalizedPhone)) {
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.upsertWhatsAppContact(
                WhatsAppContactEntity(
                    id = existingId,
                    name = cleanName,
                    phone = normalizedPhone,
                    role = role.name,
                    isActive = isActive
                )
            )
            _statusBanner.value = if (existingId == 0L) {
                "Contacto \"$cleanName\" agregado"
            } else {
                "Contacto \"$cleanName\" actualizado"
            }
        }
    }

    fun toggleWhatsAppContactActive(contactId: Long, isActive: Boolean) {
        if (!currentRole.canEditSettings) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.setWhatsAppContactActive(contactId, isActive)
        }
    }

    fun deleteWhatsAppContact(contact: WhatsAppContactEntity) {
        if (!currentRole.canEditSettings) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteWhatsAppContact(contact.id)
            _statusBanner.value = "Contacto \"${contact.name}\" eliminado"
        }
    }

    fun simulateCriticalAlert() {
        viewModelScope.launch(Dispatchers.IO) {
            val nextBlock = _nextAlarm.value?.block
                ?: repository.getAlarmBlocksForDayOnce(DayOfWeekUtil.todayCalendarDay())
                    .firstOrNull { it.hasAlertableLotteries }

            val lotteries = nextBlock?.principalLotteries?.map { it.formattedWithInitials() }
                ?.ifEmpty { null }
                ?: listOf("GANAMAS (GM)", "NY MD (NYMD)")

            val now = System.currentTimeMillis()
            val closeMillis = now + 120_000L
            val alertTime24 = nextBlock?.alertTime24h ?: "14:36"
            val closeTime24 = nextBlock?.closeTime24h ?: "14:38"
            val alertTime12 = nextBlock?.alertTime12h ?: "2:36 PM"
            val closeTime12 = nextBlock?.closeTime12h ?: "2:38 PM"

            CriticalAlarmService.startCriticalAlert(
                context = getApplication(),
                blockKey = nextBlock?.blockKey ?: "SIM_BLOCK",
                alertTime24 = alertTime24,
                closeTime24 = closeTime24,
                alertTime12 = alertTime12,
                closeTime12 = closeTime12,
                closeTargetMillis = closeMillis,
                lotteries = lotteries,
                isSimulation = true,
                soundPolicyOverride = nextBlock?.soundPolicyOverride ?: "GLOBAL",
                escalationOverrideSeconds = nextBlock?.escalationOverrideSeconds ?: 0
            )
        }
    }

    fun saveOperatorConfig(config: OperatorConfig) {
        if (!currentRole.canEditSettings) return
        viewModelScope.launch(Dispatchers.IO) {
            preferences.saveConfig(config)
            refreshAlarmSchedule()
            _statusBanner.value = "Configuración guardada y alarmas sincronizadas"
        }
    }

    // ==================== LOCAL OPEN-SOURCE API TEST ====================

    fun testLocalApiConnection(config: OperatorConfig) {
        if (!WebhookClientFactory.isValidEndpointUrl(config.localApiUrl)) {
            _webhookTestState.value = WebhookTestState.Error(
                "Ingresa una URL válida comenzando con http:// o https://"
            )
            return
        }

        _webhookTestState.value = WebhookTestState.Sending
        viewModelScope.launch(Dispatchers.IO) {
            val activeContacts = repository.getActiveWhatsAppContactsOnce()
            val targetContact = activeContacts.firstOrNull { it.roleEnum() == ContactRole.OPERADOR }
                ?: activeContacts.firstOrNull()

            if (targetContact == null) {
                _webhookTestState.value = WebhookTestState.Error(
                    "Agrega y activa al menos un contacto Operador para enviar la prueba"
                )
                return@launch
            }

            val sampleLotteries = listOf("GANAMAS (GM)")
            val sampleMessage = WhatsAppWebhookPayload.buildAlertMessage(
                lotteries = sampleLotteries,
                closeTime12h = "2:38 PM"
            )
            val payload = WhatsAppWebhookPayload.forContact(
                session = config.localApiSession,
                contact = targetContact,
                horaAlerta = "14:36",
                horaCierre = "14:38",
                loterias = sampleLotteries,
                messageText = "[PRUEBA CONEXIÓN] $sampleMessage",
                isEscalation = false
            )
            val (xApiKey, bearerHeader) = WebhookClientFactory.resolveAuthHeaders(
                rawKey = config.localApiKey,
                authType = config.localApiAuthType
            )

            try {
                val response = WebhookClientFactory.apiService.sendLocalWhatsAppText(
                    fullUrl = config.localApiUrl.trim(),
                    xApiKey = xApiKey,
                    authorization = bearerHeader,
                    payload = payload
                )
                if (response.isSuccessful) {
                    _webhookTestState.value = WebhookTestState.Success(
                        "HTTP ${response.code()} OK → ${targetContact.name} (${targetContact.phone})"
                    )
                } else {
                    _webhookTestState.value = WebhookTestState.Error(
                        "API respondió HTTP ${response.code()}: ${response.message()}"
                    )
                }
            } catch (ex: Exception) {
                _webhookTestState.value = WebhookTestState.Error(
                    "Error de conexión: ${ex.localizedMessage ?: "No se pudo conectar con la API local"}"
                )
            }
        }
    }

    fun resetWebhookTestState() {
        _webhookTestState.value = WebhookTestState.Idle
    }

    // ==================== NATIVE ACCESSIBILITY AUTO-SEND TEST ====================

    fun testAccessibilityAutoSend(config: OperatorConfig) {
        val ctx = getApplication<Application>()
        val enabled = PermissionStatusHelper.isAccessibilityServiceEnabled(ctx)
        _accessibilityEnabled.value = enabled
        if (!enabled) {
            _statusBanner.value = "Activa primero el servicio Premiación La Primera en Ajustes de Accesibilidad"
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val activeContacts = repository.getActiveWhatsAppContactsOnce()
            val targetContact = activeContacts.firstOrNull { it.roleEnum() == ContactRole.OPERADOR }
                ?: activeContacts.firstOrNull()

            if (targetContact == null) {
                _statusBanner.value = "Agrega y activa un contacto Operador antes de probar el Auto-Envío"
                return@launch
            }

            val sampleMessage = "[PRUEBA AUTO-ENVÍO] " + WhatsAppWebhookPayload.buildAlertMessage(
                lotteries = listOf("GANAMAS (GM)"),
                closeTime12h = "2:38 PM"
            )
            val targetPkg = WhatsAppDirectHelper.resolveTargetPackage(
                context = ctx,
                preference = config.whatsappPackagePreference
            )
            val job = AutoSendJob(
                auditId = -1L,
                contactName = targetContact.name,
                phone = targetContact.phone,
                message = sampleMessage,
                targetPackage = targetPkg,
                returnDelayMs = config.accessibilityReturnDelayMs,
                returnToCriticalAlert = false,
                isEscalation = false
            )
            withContext(Dispatchers.Main) {
                WhatsAppAutoSendOrchestrator.enqueueJobs(ctx, listOf(job))
            }
            _statusBanner.value = "Auto-envío nativo iniciado hacia ${targetContact.name} (${targetContact.phone})"
        }
    }

    // ==================== DIRECT WHATSAPP FALLBACK TEST ====================

    fun sendDirectWhatsAppTest(phone: String, recipientName: String? = null) {
        val sampleMessage = WhatsAppWebhookPayload.buildAlertMessage(
            lotteries = listOf("GANAMAS (GM)"),
            closeTime12h = "2:38 PM"
        )
        val ok = WhatsAppDirectHelper.openWhatsAppMessage(
            context = getApplication(),
            phoneInternational = phone,
            message = sampleMessage,
            packagePreference = operatorConfig.value.whatsappPackagePreference
        )
        if (!ok) {
            _statusBanner.value = "No se encontró WhatsApp o navegador compatible en este dispositivo"
        } else if (!recipientName.isNullOrBlank()) {
            _statusBanner.value = "Abriendo WhatsApp hacia $recipientName ($phone)"
        }
    }

    fun retryAuditWebhook(audit: AuditLogEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val config = preferences.getConfigOnce()
            if (!WebhookClientFactory.isValidEndpointUrl(config.localApiUrl)) {
                _statusBanner.value = "Configura una URL de API Local válida primero"
                return@launch
            }
            val lotteries = audit.lotteriesSummary
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val closeTime12 = audit.closeTimeLabel.substringBefore(" (")
            val messageText = if (audit.isEscalation) {
                WhatsAppWebhookPayload.buildEscalationMessage(
                    lotteries = lotteries,
                    closeTime12h = closeTime12,
                    elapsedSeconds = config.escalationDelaySeconds
                )
            } else {
                WhatsAppWebhookPayload.buildAlertMessage(
                    lotteries = lotteries,
                    closeTime12h = closeTime12
                )
            }
            WhatsAppWebhookWorker.enqueue(
                context = getApplication(),
                auditId = audit.id,
                endpointUrl = config.localApiUrl,
                session = config.localApiSession,
                apiKey = config.localApiKey,
                authType = config.localApiAuthType,
                targetRole = if (audit.isEscalation) ContactRole.SUPERVISOR else ContactRole.OPERADOR,
                isEscalation = audit.isEscalation,
                alertTime24 = audit.alertTimeLabel.substringAfter("(").substringBefore(")"),
                closeTime24 = audit.closeTimeLabel.substringAfter("(").substringBefore(")"),
                messageText = messageText,
                lotteries = lotteries
            )
            _statusBanner.value = "Reintento de API Local encolado vía WorkManager"
        }
    }

    fun showStatusMessage(message: String) {
        _statusBanner.value = message
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    companion object {
        private const val TAG = "MainViewModel"
    }

    class Factory(
        private val application: Application,
        private val currentUserUid: String,
        private val initialUserRecord: AuthorizedUserRecord
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(application, currentUserUid, initialUserRecord) as T
        }
    }
}
