package com.example.data.model

import java.util.Calendar
import java.util.Locale

enum class WhatsAppMode(val auditCode: String) {
    ACCESSIBILITY("ACCESSIBILITY"),
    LOCAL_API("LOCAL_API"),
    DIRECT_INTENT("DIRECT_WA");

    companion object {
        fun fromStoredName(raw: String?): WhatsAppMode = when (raw) {
            ACCESSIBILITY.name -> ACCESSIBILITY
            LOCAL_API.name, "WEBHOOK_API" -> LOCAL_API
            DIRECT_INTENT.name -> DIRECT_INTENT
            else -> ACCESSIBILITY
        }
    }
}

enum class WhatsAppPackagePreference(val displayTitle: String, val packageName: String?) {
    AUTO_DETECT("Detectar automáticamente", null),
    WHATSAPP_MESSENGER("WhatsApp Messenger", "com.whatsapp"),
    WHATSAPP_BUSINESS("WhatsApp Business", "com.whatsapp.w4b")
}

enum class LocalApiAuthType(val label: String) {
    X_API_KEY("X-Api-Key"),
    BEARER_TOKEN("Authorization: Bearer")
}

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

enum class SoundScheduleMode(val displayTitle: String, val shortLabel: String) {
    ALWAYS_SOUND("Siempre con sonido", "Siempre"),
    AFTER_HOUR("Solo después de una hora", "Desde hora"),
    TIME_RANGE("Solo dentro de un rango horario", "Rango horario")
}

object LightingMode {
    const val MAX_SCREEN_LED_STROBE = "MAX_SCREEN_LED_STROBE"
    const val MAX_SCREEN_LED_TORCH_STROBE = "MAX_SCREEN_LED_TORCH_STROBE"
}

object AlertPolicyCode {
    const val ALWAYS_SOUND = "ALWAYS_SOUND"
    const val AFTER_HOUR = "AFTER_HOUR"
    const val IN_RANGE = "IN_RANGE"
    const val SILENT_FALLBACK = "SILENT_FALLBACK"
}

data class SensoryPolicyDecision(
    val soundEnabled: Boolean,
    val vibrationEnabled: Boolean,
    val lightingMode: String,
    val torchPulseEnabled: Boolean,
    val policyMatched: String
)

object SoundSchedulePolicyEvaluator {

    const val MIN_MINUTE_OF_DAY = 0
    const val MAX_MINUTE_OF_DAY = 23 * 60 + 59

    fun currentMinuteOfDay(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun snapMinuteOfDay(minuteOfDay: Int, stepMinutes: Int): Int {
        val safeStep = if (stepMinutes == 5) 5 else 15
        val clamped = minuteOfDay.coerceIn(MIN_MINUTE_OF_DAY, MAX_MINUTE_OF_DAY)
        val snapped = ((clamped + safeStep / 2) / safeStep) * safeStep
        return snapped.coerceIn(MIN_MINUTE_OF_DAY, 24 * 60 - safeStep)
    }

    fun formatMinute12h(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 24 * 60)
        if (clamped >= 24 * 60) return "11:59 PM"
        val hour24 = clamped / 60
        val minute = clamped % 60
        return DayOfWeekUtil.format12h(hour24, minute)
    }

    fun formatMinute24h(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 24 * 60)
        if (clamped >= 24 * 60) return "23:59"
        val hour24 = clamped / 60
        val minute = clamped % 60
        return String.format(Locale.US, "%02d:%02d", hour24, minute)
    }

    /**
     * Evaluates whether an alert triggered at [minuteOfDay] should play audio + optional vibration,
     * or run in silent high-visibility lighting mode (max screen brightness + strobe + LED/torch).
     */
    fun evaluate(config: OperatorConfig, minuteOfDay: Int): SensoryPolicyDecision {
        val current = minuteOfDay.coerceIn(MIN_MINUTE_OF_DAY, MAX_MINUTE_OF_DAY)

        val (soundEnabled, policyCode) = when (config.soundScheduleMode) {
            SoundScheduleMode.ALWAYS_SOUND -> true to AlertPolicyCode.ALWAYS_SOUND

            SoundScheduleMode.AFTER_HOUR -> {
                val threshold = config.soundAfterMinuteOfDay.coerceIn(MIN_MINUTE_OF_DAY, MAX_MINUTE_OF_DAY)
                if (current >= threshold) {
                    true to AlertPolicyCode.AFTER_HOUR
                } else {
                    false to AlertPolicyCode.SILENT_FALLBACK
                }
            }

            SoundScheduleMode.TIME_RANGE -> {
                val start = config.soundRangeStartMinuteOfDay.coerceIn(MIN_MINUTE_OF_DAY, MAX_MINUTE_OF_DAY)
                val end = config.soundRangeEndMinuteOfDay.coerceIn(MIN_MINUTE_OF_DAY, MAX_MINUTE_OF_DAY)
                val inRange = if (start <= end) {
                    current in start..end
                } else {
                    // Overnight wrap-around (e.g. 20:00 -> 06:00)
                    current >= start || current <= end
                }
                if (inRange) {
                    true to AlertPolicyCode.IN_RANGE
                } else {
                    false to AlertPolicyCode.SILENT_FALLBACK
                }
            }
        }

        val lightingMode = if (config.torchPulseOnAlert) {
            LightingMode.MAX_SCREEN_LED_TORCH_STROBE
        } else {
            LightingMode.MAX_SCREEN_LED_STROBE
        }

        // Sound alerts apply mandatory max lighting + optional vibration toggle.
        // Silent/out-of-range alerts stay completely silent (no audio/buzz) with mandatory max light + LED/torch.
        val vibrationEnabled = soundEnabled && config.vibrateOnAlert

        return SensoryPolicyDecision(
            soundEnabled = soundEnabled,
            vibrationEnabled = vibrationEnabled,
            lightingMode = lightingMode,
            torchPulseEnabled = config.torchPulseOnAlert,
            policyMatched = policyCode
        )
    }
}

enum class ContactRole(val displayTitle: String, val alertDescription: String) {
    OPERADOR(
        displayTitle = "Operador",
        alertDescription = "Recibe alerta inicial -2 min"
    ),
    SUPERVISOR(
        displayTitle = "Supervisor",
        alertDescription = "Recibe escalado si no se confirma a tiempo"
    )
}

object ContactValidation {
    private val INTERNATIONAL_E164_REGEX = Regex("^\\+[1-9]\\d{7,14}$")

    fun normalizeInternationalPhone(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        return if (hasPlus) "+$digits" else digits
    }

    fun isValidInternationalPhone(raw: String): Boolean {
        val normalized = normalizeInternationalPhone(raw)
        return INTERNATIONAL_E164_REGEX.matches(normalized)
    }

    fun phoneValidationError(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Ingresa el número con código de país (ej. +18095550101)"
        if (!trimmed.startsWith("+")) return "Debe iniciar con '+' seguido del código de país (ej. +1809...)"
        val normalized = normalizeInternationalPhone(trimmed)
        if (!INTERNATIONAL_E164_REGEX.matches(normalized)) {
            return "Formato inválido: usa '+' y entre 8 y 15 dígitos"
        }
        return null
    }
}

data class OperatorConfig(
    val operatorPhone: String = "",
    val supervisorPhone: String = "",
    val whatsappMode: WhatsAppMode = WhatsAppMode.ACCESSIBILITY,
    val whatsappPackagePreference: WhatsAppPackagePreference = WhatsAppPackagePreference.AUTO_DETECT,
    val localApiUrl: String = "",
    val localApiSession: String = "default",
    val localApiKey: String = "",
    val localApiAuthType: LocalApiAuthType = LocalApiAuthType.X_API_KEY,
    val escalationDelaySeconds: Int = 90,
    val accessibilityReturnDelayMs: Long = 1200L,
    val engineEnabled: Boolean = true,
    val forceMaxVolume: Boolean = true,
    val vibrateOnAlert: Boolean = true,
    val torchPulseOnAlert: Boolean = true,
    val soundScheduleMode: SoundScheduleMode = SoundScheduleMode.ALWAYS_SOUND,
    val soundAfterMinuteOfDay: Int = 18 * 60, // 6:00 PM
    val soundRangeStartMinuteOfDay: Int = 12 * 60, // 12:00 PM
    val soundRangeEndMinuteOfDay: Int = 22 * 60, // 10:00 PM
    val timelineStepMinutes: Int = 15,
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.LIGHT
)
