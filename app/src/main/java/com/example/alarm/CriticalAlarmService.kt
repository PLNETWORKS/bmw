package com.example.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ServiceCompat
import com.example.AlertaCierresApplication
import com.example.R
import com.example.data.firebase.EmailValidation
import com.example.data.firebase.FirestoreCatalogAndAuditRepository
import com.example.data.firebase.LotterySoundOverride
import com.example.data.model.AlertPolicyCode
import com.example.data.model.AuditLogEntity
import com.example.data.model.ContactRole
import com.example.data.model.LightingMode
import com.example.data.model.OperatorConfig
import com.example.data.model.SensoryPolicyDecision
import com.example.data.model.SoundSchedulePolicyEvaluator
import com.example.data.model.WhatsAppContactEntity
import com.example.data.model.WhatsAppDispatchStatus
import com.example.data.model.WhatsAppMode
import com.example.data.model.WhatsAppPackagePreference
import com.example.data.remote.WebhookClientFactory
import com.example.data.remote.WhatsAppDirectHelper
import com.example.data.remote.WhatsAppWebhookPayload
import com.example.data.remote.WhatsAppWebhookWorker
import com.example.ui.alert.CriticalAlertActivity
import com.example.whatsapp.AutoSendJob
import com.example.whatsapp.WhatsAppAutoSendOrchestrator
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ActiveAlertState(
    val auditId: Long,
    val blockKey: String,
    val alertTime24: String,
    val closeTime24: String,
    val alertTime12: String,
    val closeTime12: String,
    val closeTargetMillis: Long,
    val triggeredAtMillis: Long,
    val lotteries: List<String>,
    val whatsappMode: WhatsAppMode,
    val whatsappPackagePreference: WhatsAppPackagePreference = WhatsAppPackagePreference.AUTO_DETECT,
    val operatorPhone: String,
    val supervisorPhone: String,
    val activeContacts: List<WhatsAppContactEntity> = emptyList(),
    val escalationDelaySeconds: Int = 90,
    val escalatedToSupervisor: Boolean = false,
    val isSimulation: Boolean,
    val soundEnabled: Boolean = true,
    val lightingMode: String = LightingMode.MAX_SCREEN_LED_STROBE,
    val vibrationEnabled: Boolean = true,
    val policyMatched: String = AlertPolicyCode.ALWAYS_SOUND
)

/**
 * ForegroundService responsible for:
 * 1) Launching the FullScreenIntent CriticalAlertActivity over lock screen.
 * 2) Evaluating the active Sound Schedule Policy (ALWAYS_SOUND / AFTER_HOUR / TIME_RANGE)
 *    to trigger looping emergency audio + optional vibration when in-range, or pure maximum
 *    lighting + LED/torch pulse when silent/out-of-range.
 * 3) Dispatching initial -2 min WhatsApp alerts via AccessibilityService or Local Open-Source HTTP API.
 * 4) Running an automatic Supervisor Escalation timer (default 90s) if the operator has not confirmed.
 */
class CriticalAlarmService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var escalationJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var previousAlarmVolume: Int? = null
    private lateinit var sensoryHardware: SensoryHardwareController

    override fun onCreate() {
        super.onCreate()
        sensoryHardware = SensoryHardwareController(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_ALERT -> handleStartAlert(intent)
            ACTION_CONFIRM_ALERT -> handleConfirmAlert(intent)
        }
        return START_NOT_STICKY
    }

    private fun handleStartAlert(intent: Intent) {
        escalationJob?.cancel()

        val blockKey = intent.getStringExtra(AlarmScheduler.EXTRA_BLOCK_KEY) ?: "SIM"
        val alertTime24 = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_TIME_24) ?: "--:--"
        val closeTime24 = intent.getStringExtra(AlarmScheduler.EXTRA_CLOSE_TIME_24) ?: "--:--"
        val alertTime12 = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_TIME_12) ?: "--:--"
        val closeTime12 = intent.getStringExtra(AlarmScheduler.EXTRA_CLOSE_TIME_12) ?: "--:--"
        val closeTargetMillis = intent.getLongExtra(
            AlarmScheduler.EXTRA_CLOSE_TARGET_MILLIS,
            System.currentTimeMillis() + 120_000L
        )
        val lotteries = intent.getStringArrayExtra(AlarmScheduler.EXTRA_LOTTERIES)?.toList()
            ?: listOf("GANAMAS (GM)")
        val isSimulation = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SIMULATION, false)
        val soundPolicyOverride = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_POLICY_OVERRIDE)
            ?: LotterySoundOverride.GLOBAL.name
        val escalationOverrideSeconds = intent.getIntExtra(
            AlarmScheduler.EXTRA_ESCALATION_OVERRIDE_SECONDS,
            0
        )
        val triggeredAtMillis = System.currentTimeMillis()

        val activityIntent = Intent(this, CriticalAlertActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(AlarmScheduler.EXTRA_BLOCK_KEY, blockKey)
            putExtra(AlarmScheduler.EXTRA_ALERT_TIME_24, alertTime24)
            putExtra(AlarmScheduler.EXTRA_CLOSE_TIME_24, closeTime24)
            putExtra(AlarmScheduler.EXTRA_ALERT_TIME_12, alertTime12)
            putExtra(AlarmScheduler.EXTRA_CLOSE_TIME_12, closeTime12)
            putExtra(AlarmScheduler.EXTRA_CLOSE_TARGET_MILLIS, closeTargetMillis)
            putExtra(AlarmScheduler.EXTRA_LOTTERIES, lotteries.toTypedArray())
            putExtra(AlarmScheduler.EXTRA_IS_SIMULATION, isSimulation)
        }

        val notifTitle = "⚠️ CIERRE PRÓXIMO ($closeTime12)"
        val notifBody = lotteries.take(4).joinToString(" · ") +
            if (lotteries.size > 4) " (+${lotteries.size - 4} más)" else ""

        val notification = AlarmNotificationHelper.buildCriticalFullScreenNotification(
            context = this,
            alertTitle = notifTitle,
            lotteriesText = notifBody,
            fullScreenActivityIntent = activityIntent
        )

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            AlarmNotificationHelper.NOTIFICATION_ID_CRITICAL,
            notification,
            fgsType
        )

        val container = (application as AlertaCierresApplication).container
        serviceScope.launch {
            val config = container.preferencesRepository.getConfigOnce()
            val currentMinute = SoundSchedulePolicyEvaluator.currentMinuteOfDay(triggeredAtMillis)
            val baseDecision = SoundSchedulePolicyEvaluator.evaluate(config, currentMinute)
            val sensoryDecision = applyLotterySoundOverride(
                base = baseDecision,
                config = config,
                overrideRaw = soundPolicyOverride
            )
            val effectiveEscalationSec = if (escalationOverrideSeconds in 30..300) {
                escalationOverrideSeconds
            } else {
                config.escalationDelaySeconds.coerceIn(30, 300)
            }

            val activeContacts = container.lotteryRepository.getActiveWhatsAppContactsOnce()
            val operatorRecipients = activeContacts
                .filter { it.roleEnum() == ContactRole.OPERADOR }
                .ifEmpty { activeContacts }

            val targetContactLabel = operatorRecipients
                .joinToString(", ") { "${it.name} (${it.phone})" }
                .ifBlank { "Sin contacto Operador activo" }

            val (initialStatus, initialDetail) = evaluateInitialDispatchStatus(
                config = config,
                recipients = operatorRecipients
            )

            val cloudDocId = FirestoreCatalogAndAuditRepository.buildAuditDocId(
                triggeredAtMillis = triggeredAtMillis,
                blockKey = blockKey
            )

            val auditId = container.lotteryRepository.recordAlertTriggered(
                blockKey = blockKey,
                alertTimeLabel = "$alertTime12 ($alertTime24)",
                closeTimeLabel = "$closeTime12 ($closeTime24)",
                lotteriesSummary = lotteries.joinToString(", "),
                lotteryCount = lotteries.size,
                triggeredAtMillis = triggeredAtMillis,
                whatsappMode = config.whatsappMode.auditCode,
                whatsappStatus = initialStatus,
                whatsappDetail = initialDetail,
                targetContact = targetContactLabel,
                isEscalation = false,
                isSimulation = isSimulation,
                soundEnabled = sensoryDecision.soundEnabled,
                lightingMode = sensoryDecision.lightingMode,
                vibrationEnabled = sensoryDecision.vibrationEnabled,
                policyMatched = sensoryDecision.policyMatched,
                cloudDocId = cloudDocId
            )

            // Non-blocking Firestore audit upload (never delays or blocks offline alarms)
            serviceScope.launch {
                runCatching {
                    container.firestoreCatalogAndAuditRepository.uploadAuditTriggered(
                        auditDocId = cloudDocId,
                        log = AuditLogEntity(
                            id = auditId,
                            blockKey = blockKey,
                            alertTimeLabel = "$alertTime12 ($alertTime24)",
                            closeTimeLabel = "$closeTime12 ($closeTime24)",
                            lotteriesSummary = lotteries.joinToString(", "),
                            lotteryCount = lotteries.size,
                            triggeredAtMillis = triggeredAtMillis,
                            whatsappMode = config.whatsappMode.auditCode,
                            whatsappStatus = initialStatus,
                            whatsappDetail = initialDetail,
                            targetContact = targetContactLabel,
                            isEscalation = false,
                            isSimulation = isSimulation,
                            soundEnabled = sensoryDecision.soundEnabled,
                            lightingMode = sensoryDecision.lightingMode,
                            vibrationEnabled = sensoryDecision.vibrationEnabled,
                            policyMatched = sensoryDecision.policyMatched,
                            cloudDocId = cloudDocId
                        )
                    )
                }
            }

            val alertState = ActiveAlertState(
                auditId = auditId,
                blockKey = blockKey,
                alertTime24 = alertTime24,
                closeTime24 = closeTime24,
                alertTime12 = alertTime12,
                closeTime12 = closeTime12,
                closeTargetMillis = closeTargetMillis,
                triggeredAtMillis = triggeredAtMillis,
                lotteries = lotteries,
                whatsappMode = config.whatsappMode,
                whatsappPackagePreference = config.whatsappPackagePreference,
                operatorPhone = config.operatorPhone,
                supervisorPhone = config.supervisorPhone,
                activeContacts = activeContacts,
                escalationDelaySeconds = effectiveEscalationSec,
                escalatedToSupervisor = false,
                isSimulation = isSimulation,
                soundEnabled = sensoryDecision.soundEnabled,
                lightingMode = sensoryDecision.lightingMode,
                vibrationEnabled = sensoryDecision.vibrationEnabled,
                policyMatched = sensoryDecision.policyMatched
            )
            _activeAlert.value = alertState

            // Always engage mandatory max lighting (system brightness if permitted + LED/torch pulse)
            sensoryHardware.activateMaximumLighting(
                scope = serviceScope,
                torchPulseEnabled = sensoryDecision.torchPulseEnabled
            )

            // Apply sound & optional vibration strictly according to active schedule policy
            if (sensoryDecision.soundEnabled) {
                startAlarmAudio(forceMaxVolume = config.forceMaxVolume)
            } else {
                stopAlarmAudioOnly()
            }
            if (sensoryDecision.vibrationEnabled) {
                startContinuousVibration()
            } else {
                runCatching { vibrator?.cancel() }
                vibrator = null
            }

            // Launch full-screen red alert activity immediately
            try {
                activityIntent.putExtra(AlarmScheduler.EXTRA_AUDIT_ID, auditId)
                startActivity(activityIntent)
            } catch (ex: Exception) {
                Log.w(TAG, "Direct startActivity blocked by background rules; relying on FullScreenIntent", ex)
            }

            // Dispatch initial -2 min notification to active Operador contact(s)
            val initialMessage = WhatsAppWebhookPayload.buildAlertMessage(lotteries, closeTime12)
            dispatchNotificationsForMode(
                config = config,
                auditId = auditId,
                recipients = operatorRecipients,
                targetRole = ContactRole.OPERADOR,
                alertTime24 = alertTime24,
                closeTime24 = closeTime24,
                messageText = initialMessage,
                lotteries = lotteries,
                isEscalation = false
            )

            // Start automatic Supervisor escalation countdown (per-lottery override or global default)
            scheduleSupervisorEscalation(
                config = config,
                sensoryDecision = sensoryDecision,
                escalationDelaySeconds = effectiveEscalationSec,
                blockKey = blockKey,
                alertTime12 = alertTime12,
                alertTime24 = alertTime24,
                closeTime12 = closeTime12,
                closeTime24 = closeTime24,
                lotteries = lotteries,
                isSimulation = isSimulation
            )

            // Immediately schedule the subsequent block if this was a real scheduled alarm
            if (!isSimulation) {
                container.alarmScheduler.scheduleNextAlarm(triggeredAtMillis + 2_000L)
            }
        }
    }

    private fun evaluateInitialDispatchStatus(
        config: OperatorConfig,
        recipients: List<WhatsAppContactEntity>
    ): Pair<String, String> {
        return when (config.whatsappMode) {
            WhatsAppMode.ACCESSIBILITY -> {
                when {
                    recipients.isEmpty() ->
                        WhatsAppDispatchStatus.NOT_CONFIGURED to "Sin contactos activos registrados"
                    !PermissionStatusHelper.isAccessibilityServiceEnabled(applicationContext) ->
                        WhatsAppDispatchStatus.NODE_ERROR to "Servicio de Accesibilidad inactivo en Ajustes"
                    else ->
                        WhatsAppDispatchStatus.PENDING to "Auto-envío nativo en progreso"
                }
            }
            WhatsAppMode.LOCAL_API -> {
                when {
                    !WebhookClientFactory.isValidEndpointUrl(config.localApiUrl) ->
                        WhatsAppDispatchStatus.NOT_CONFIGURED to "URL de API local pendiente en Configuración"
                    recipients.isEmpty() ->
                        WhatsAppDispatchStatus.NOT_CONFIGURED to "Sin contactos activos registrados"
                    else ->
                        WhatsAppDispatchStatus.PENDING to "Encolado en WorkManager (${config.localApiSession})"
                }
            }
            WhatsAppMode.DIRECT_INTENT ->
                WhatsAppDispatchStatus.PENDING to "Modo respaldo manual (wa.me)"
        }
    }

    private fun dispatchNotificationsForMode(
        config: OperatorConfig,
        auditId: Long,
        recipients: List<WhatsAppContactEntity>,
        targetRole: ContactRole,
        alertTime24: String,
        closeTime24: String,
        messageText: String,
        lotteries: List<String>,
        isEscalation: Boolean
    ) {
        if (recipients.isEmpty()) return

        when (config.whatsappMode) {
            WhatsAppMode.ACCESSIBILITY -> {
                if (!PermissionStatusHelper.isAccessibilityServiceEnabled(applicationContext)) {
                    return
                }
                val resolvedPkg = WhatsAppDirectHelper.resolveTargetPackage(
                    applicationContext,
                    config.whatsappPackagePreference
                )
                val jobs = recipients.map { contact ->
                    AutoSendJob(
                        auditId = auditId,
                        contactName = contact.name,
                        phone = contact.phone,
                        message = messageText,
                        targetPackage = resolvedPkg,
                        returnDelayMs = config.accessibilityReturnDelayMs,
                        returnToCriticalAlert = true,
                        isEscalation = isEscalation
                    )
                }
                // Brief delay so CriticalAlertActivity mounts cleanly on lockscreen before Accessibility jump
                serviceScope.launch {
                    delay(600L)
                    WhatsAppAutoSendOrchestrator.enqueueJobs(applicationContext, jobs)
                }
            }

            WhatsAppMode.LOCAL_API -> {
                if (!WebhookClientFactory.isValidEndpointUrl(config.localApiUrl)) return
                WhatsAppWebhookWorker.enqueue(
                    context = applicationContext,
                    auditId = auditId,
                    endpointUrl = config.localApiUrl,
                    session = config.localApiSession,
                    apiKey = config.localApiKey,
                    authType = config.localApiAuthType,
                    targetRole = targetRole,
                    isEscalation = isEscalation,
                    alertTime24 = alertTime24,
                    closeTime24 = closeTime24,
                    messageText = messageText,
                    lotteries = lotteries
                )
            }

            WhatsAppMode.DIRECT_INTENT -> {
                // Manual fallback triggered by operator from CriticalAlertActivity
            }
        }
    }

    private fun applyLotterySoundOverride(
        base: SensoryPolicyDecision,
        config: OperatorConfig,
        overrideRaw: String
    ): SensoryPolicyDecision {
        return when (LotterySoundOverride.fromRaw(overrideRaw)) {
            LotterySoundOverride.GLOBAL -> base
            LotterySoundOverride.ALWAYS_SOUND -> base.copy(
                soundEnabled = true,
                vibrationEnabled = config.vibrateOnAlert,
                policyMatched = "LOTTERY_ALWAYS_SOUND"
            )
            LotterySoundOverride.SILENT_LIGHT_ONLY -> base.copy(
                soundEnabled = false,
                vibrationEnabled = false,
                policyMatched = "LOTTERY_SILENT_ONLY"
            )
        }
    }

    private fun scheduleSupervisorEscalation(
        config: OperatorConfig,
        sensoryDecision: SensoryPolicyDecision,
        escalationDelaySeconds: Int,
        blockKey: String,
        alertTime12: String,
        alertTime24: String,
        closeTime12: String,
        closeTime24: String,
        lotteries: List<String>,
        isSimulation: Boolean
    ) {
        val delaySec = escalationDelaySeconds.coerceIn(30, 300)
        val container = (application as AlertaCierresApplication).container

        escalationJob = serviceScope.launch {
            delay(delaySec * 1000L)
            val current = _activeAlert.value ?: return@launch

            val supervisors = container.lotteryRepository.getActiveWhatsAppContactsOnce()
                .filter { it.roleEnum() == ContactRole.SUPERVISOR }

            if (supervisors.isEmpty()) {
                Log.i(TAG, "Escalation window reached (${delaySec}s) with no active Supervisor contacts")
                return@launch
            }

            val supervisorSummary = supervisors.joinToString(", ") { "${it.name} (${it.phone})" }
            val escalationMsg = WhatsAppWebhookPayload.buildEscalationMessage(
                lotteries = lotteries,
                closeTime12h = closeTime12,
                elapsedSeconds = delaySec
            )

            val escTriggeredMillis = System.currentTimeMillis()
            val escCloudDocId = FirestoreCatalogAndAuditRepository.buildAuditDocId(
                triggeredAtMillis = escTriggeredMillis,
                blockKey = "${blockKey}_ESC"
            )
            val (status, detail) = evaluateInitialDispatchStatus(config, supervisors)
            val escalationAuditId = container.lotteryRepository.recordAlertTriggered(
                blockKey = "${blockKey}_ESC",
                alertTimeLabel = "$alertTime12 ($alertTime24)",
                closeTimeLabel = "$closeTime12 ($closeTime24)",
                lotteriesSummary = lotteries.joinToString(", "),
                lotteryCount = lotteries.size,
                triggeredAtMillis = escTriggeredMillis,
                whatsappMode = config.whatsappMode.auditCode,
                whatsappStatus = status,
                whatsappDetail = "Escalado automático tras ${delaySec}s sin confirmar · $detail",
                targetContact = supervisorSummary,
                isEscalation = true,
                isSimulation = isSimulation,
                soundEnabled = sensoryDecision.soundEnabled,
                lightingMode = sensoryDecision.lightingMode,
                vibrationEnabled = sensoryDecision.vibrationEnabled,
                policyMatched = sensoryDecision.policyMatched,
                cloudDocId = escCloudDocId
            )

            serviceScope.launch {
                runCatching {
                    container.firestoreCatalogAndAuditRepository.uploadAuditTriggered(
                        auditDocId = escCloudDocId,
                        log = AuditLogEntity(
                            id = escalationAuditId,
                            blockKey = "${blockKey}_ESC",
                            alertTimeLabel = "$alertTime12 ($alertTime24)",
                            closeTimeLabel = "$closeTime12 ($closeTime24)",
                            lotteriesSummary = lotteries.joinToString(", "),
                            lotteryCount = lotteries.size,
                            triggeredAtMillis = escTriggeredMillis,
                            whatsappMode = config.whatsappMode.auditCode,
                            whatsappStatus = status,
                            whatsappDetail = "Escalado automático tras ${delaySec}s sin confirmar · $detail",
                            targetContact = supervisorSummary,
                            isEscalation = true,
                            isSimulation = isSimulation,
                            soundEnabled = sensoryDecision.soundEnabled,
                            lightingMode = sensoryDecision.lightingMode,
                            vibrationEnabled = sensoryDecision.vibrationEnabled,
                            policyMatched = sensoryDecision.policyMatched,
                            cloudDocId = escCloudDocId
                        )
                    )
                }
            }

            _activeAlert.value = current.copy(escalatedToSupervisor = true)

            dispatchNotificationsForMode(
                config = config,
                auditId = escalationAuditId,
                recipients = supervisors,
                targetRole = ContactRole.SUPERVISOR,
                alertTime24 = alertTime24,
                closeTime24 = closeTime24,
                messageText = escalationMsg,
                lotteries = lotteries,
                isEscalation = true
            )
        }
    }

    private fun handleConfirmAlert(intent: Intent) {
        escalationJob?.cancel()
        escalationJob = null

        val current = _activeAlert.value
        val auditId = intent.getLongExtra(AlarmScheduler.EXTRA_AUDIT_ID, current?.auditId ?: -1L)
        stopAlarmAudioAndVibration()
        _activeAlert.value = null

        val container = (application as AlertaCierresApplication).container
        serviceScope.launch {
            if (auditId > 0L) {
                val confirmedAtMillis = System.currentTimeMillis()
                val cachedSession = container.preferencesRepository.getCachedSessionOnce()
                val authEmail = EmailValidation.normalize(
                    Firebase.auth.currentUser?.email ?: cachedSession.email
                )
                val confirmerRole = cachedSession.role.name

                val result = container.lotteryRepository.recordAlertConfirmed(
                    auditId = auditId,
                    confirmedAtMillis = confirmedAtMillis,
                    confirmedByEmail = authEmail,
                    confirmedByRole = confirmerRole
                )
                val cloudDocId = result?.first?.cloudDocId.orEmpty()
                val responseSeconds = result?.second ?: 0L
                if (cloudDocId.isNotBlank() && authEmail.isNotBlank()) {
                    runCatching {
                        container.firestoreCatalogAndAuditRepository.uploadAuditConfirmed(
                            auditDocId = cloudDocId,
                            confirmedAtMillis = confirmedAtMillis,
                            responseSeconds = responseSeconds,
                            confirmedByEmail = authEmail,
                            confirmedByRole = confirmerRole
                        )
                    }
                }
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startAlarmAudio(forceMaxVolume: Boolean) {
        stopAlarmAudioOnly()

        val audioManager = getSystemService(AudioManager::class.java)
        if (audioManager != null && forceMaxVolume) {
            try {
                previousAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVol, 0)
            } catch (ex: Exception) {
                Log.w(TAG, "Unable to force STREAM_ALARM max volume", ex)
            }
        }

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val player = MediaPlayer()
        try {
            player.setAudioAttributes(audioAttrs)
            val afd = resources.openRawResourceFd(R.raw.siren_alert)
            if (afd != null) {
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
            } else {
                val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                player.setDataSource(applicationContext, fallbackUri)
            }
            player.isLooping = true
            player.setVolume(1.0f, 1.0f)
            player.prepare()
            player.start()
            mediaPlayer = player
        } catch (ex: Exception) {
            Log.e(TAG, "Failed to start MediaPlayer alarm audio", ex)
            runCatching { player.release() }
        }
    }

    private fun startContinuousVibration() {
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator = vib ?: return

        val pattern = longArrayOf(0, 500, 180, 500, 180, 900, 260)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = VibrationEffect.createWaveform(pattern, 0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = android.os.VibrationAttributes.Builder()
                        .setUsage(android.os.VibrationAttributes.USAGE_ALARM)
                        .build()
                    vib.vibrate(effect, attrs)
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(
                        effect,
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .build()
                    )
                }
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(pattern, 0)
            }
        } catch (ex: Exception) {
            Log.w(TAG, "Failed to start vibration", ex)
        }
    }

    private fun stopAlarmAudioOnly() {
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    private fun stopAlarmAudioAndVibration() {
        stopAlarmAudioOnly()
        runCatching { vibrator?.cancel() }
        vibrator = null
        if (::sensoryHardware.isInitialized) {
            sensoryHardware.deactivateAndRestore()
        }

        val prevVol = previousAlarmVolume
        if (prevVol != null) {
            runCatching {
                getSystemService(AudioManager::class.java)
                    ?.setStreamVolume(AudioManager.STREAM_ALARM, prevVol, 0)
            }
            previousAlarmVolume = null
        }
    }

    override fun onDestroy() {
        escalationJob?.cancel()
        stopAlarmAudioAndVibration()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CriticalAlarmService"
        const val ACTION_START_ALERT = "com.example.action.START_CRITICAL_ALERT"
        const val ACTION_CONFIRM_ALERT = "com.example.action.CONFIRM_CRITICAL_ALERT"

        private val _activeAlert = MutableStateFlow<ActiveAlertState?>(null)
        val activeAlert: StateFlow<ActiveAlertState?> = _activeAlert.asStateFlow()

        fun startCriticalAlert(
            context: Context,
            blockKey: String,
            alertTime24: String,
            closeTime24: String,
            alertTime12: String,
            closeTime12: String,
            closeTargetMillis: Long,
            lotteries: List<String>,
            isSimulation: Boolean,
            soundPolicyOverride: String = LotterySoundOverride.GLOBAL.name,
            escalationOverrideSeconds: Int = 0
        ) {
            val intent = Intent(context, CriticalAlarmService::class.java).apply {
                action = ACTION_START_ALERT
                putExtra(AlarmScheduler.EXTRA_BLOCK_KEY, blockKey)
                putExtra(AlarmScheduler.EXTRA_ALERT_TIME_24, alertTime24)
                putExtra(AlarmScheduler.EXTRA_CLOSE_TIME_24, closeTime24)
                putExtra(AlarmScheduler.EXTRA_ALERT_TIME_12, alertTime12)
                putExtra(AlarmScheduler.EXTRA_CLOSE_TIME_12, closeTime12)
                putExtra(AlarmScheduler.EXTRA_CLOSE_TARGET_MILLIS, closeTargetMillis)
                putExtra(AlarmScheduler.EXTRA_LOTTERIES, lotteries.toTypedArray())
                putExtra(AlarmScheduler.EXTRA_IS_SIMULATION, isSimulation)
                putExtra(AlarmScheduler.EXTRA_SOUND_POLICY_OVERRIDE, soundPolicyOverride)
                putExtra(AlarmScheduler.EXTRA_ESCALATION_OVERRIDE_SECONDS, escalationOverrideSeconds)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun confirmActiveAlert(context: Context, auditId: Long) {
            val intent = Intent(context, CriticalAlarmService::class.java).apply {
                action = ACTION_CONFIRM_ALERT
                putExtra(AlarmScheduler.EXTRA_AUDIT_ID, auditId)
            }
            context.startService(intent)
        }
    }
}
