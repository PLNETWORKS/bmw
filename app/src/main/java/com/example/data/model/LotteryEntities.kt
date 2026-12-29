package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class LotteryCategory {
    PRINCIPAL,
    SUPER_PALE
}

@Entity(tableName = "lotteries")
data class LotteryEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val initials: String,
    val category: String, // "PRINCIPAL" or "SUPER_PALE"
    val operatingDaysLabel: String,
    val isEnabled: Boolean = true,
    val consortium: String = "República Dominicana",
    val leadAlertMinutes: Int = 2,
    val soundPolicyOverride: String = "GLOBAL",
    val escalationOverrideSeconds: Int = 0
)

@Entity(
    tableName = "lottery_schedule_rules",
    foreignKeys = [
        ForeignKey(
            entity = LotteryEntity::class,
            parentColumns = ["id"],
            childColumns = ["lotteryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["lotteryId"]),
        Index(value = ["dayOfWeek", "alertHour", "alertMinute"])
    ]
)
data class LotteryScheduleRuleEntity(
    @PrimaryKey(autoGenerate = true) val ruleId: Long = 0,
    val lotteryId: Int,
    val dayOfWeek: Int, // Calendar.SUNDAY (1) .. Calendar.SATURDAY (7)
    val closeHour: Int,
    val closeMinute: Int,
    val alertHour: Int,
    val alertMinute: Int,
    val precierreMinutes: Double
)

data class LotteryRuleWithMeta(
    val lotteryId: Int,
    val lotteryName: String,
    val initials: String,
    val category: String,
    val isEnabled: Boolean,
    val dayOfWeek: Int,
    val closeHour: Int,
    val closeMinute: Int,
    val alertHour: Int,
    val alertMinute: Int,
    val precierreMinutes: Double,
    val consortium: String = "República Dominicana",
    val leadAlertMinutes: Int = 2,
    val soundPolicyOverride: String = "GLOBAL",
    val escalationOverrideSeconds: Int = 0
)

data class LotterySummary(
    val lotteryId: Int,
    val name: String,
    val initials: String,
    val category: LotteryCategory
) {
    fun formattedWithInitials(): String = "$name ($initials)"
}

/**
 * Grouped alarm block combining all active lotteries closing at the exact same
 * hour and minute (and alert lead time) on a given day of week.
 */
data class AlarmBlock(
    val dayOfWeek: Int,
    val closeHour: Int,
    val closeMinute: Int,
    val alertHour: Int,
    val alertMinute: Int,
    val lotteries: List<LotterySummary>,
    val leadAlertMinutes: Int = 2,
    val soundPolicyOverride: String = "GLOBAL",
    val escalationOverrideSeconds: Int = 0
) {
    val blockKey: String
        get() = if (leadAlertMinutes == 2) {
            "${dayOfWeek}_${DayOfWeekUtil.format24h(closeHour, closeMinute)}"
        } else {
            "${dayOfWeek}_${DayOfWeekUtil.format24h(closeHour, closeMinute)}_L${leadAlertMinutes}"
        }

    val alertTime24h: String
        get() = DayOfWeekUtil.format24h(alertHour, alertMinute)

    val closeTime24h: String
        get() = DayOfWeekUtil.format24h(closeHour, closeMinute)

    val alertTime12h: String
        get() = DayOfWeekUtil.format12h(alertHour, alertMinute)

    val closeTime12h: String
        get() = DayOfWeekUtil.format12h(closeHour, closeMinute)

    val principalLotteries: List<LotterySummary>
        get() = lotteries.filter { it.category == LotteryCategory.PRINCIPAL }

    val superPaleLotteries: List<LotterySummary>
        get() = lotteries.filter { it.category == LotteryCategory.SUPER_PALE }

    val hasAlertableLotteries: Boolean
        get() = principalLotteries.isNotEmpty()

    val principalCount: Int
        get() = principalLotteries.size

    val superPaleCount: Int
        get() = superPaleLotteries.size

    val sortMinutesOfDay: Int
        get() = alertHour * 60 + alertMinute
}

data class ScheduledAlarmInstance(
    val block: AlarmBlock,
    val alertTriggerMillis: Long,
    val closeTargetMillis: Long,
    val isTomorrow: Boolean
)

object WhatsAppDispatchStatus {
    const val PENDING = "PENDIENTE"
    const val SENT_AUTO = "ENVIADO_AUTO"
    const val MANUAL_RETURN = "REGRESO_MANUAL"
    const val NODE_ERROR = "ERROR_NODO"
    const val HTTP_200 = "HTTP_200"
    const val SENT = "ENVIADO"
    const val FAILED = "ERROR"
    const val DIRECT_OPENED = "WHATSAPP_DIRECTO"
    const val NOT_CONFIGURED = "NO_CONFIGURADO"
}

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val blockKey: String,
    val alertTimeLabel: String,
    val closeTimeLabel: String,
    val lotteriesSummary: String,
    val lotteryCount: Int,
    val triggeredAtMillis: Long,
    val confirmedAtMillis: Long? = null,
    val responseSeconds: Long? = null,
    val whatsappMode: String, // "ACCESSIBILITY", "LOCAL_API", "DIRECT_WA"
    val whatsappStatus: String, // "ENVIADO_AUTO", "REGRESO_MANUAL", "ERROR_NODO", "HTTP_200", etc.
    val whatsappDetail: String = "",
    val targetContact: String = "",
    val isEscalation: Boolean = false,
    val isSimulation: Boolean = false,
    val soundEnabled: Boolean = true,
    val lightingMode: String = LightingMode.MAX_SCREEN_LED_STROBE,
    val vibrationEnabled: Boolean = true,
    val policyMatched: String = AlertPolicyCode.ALWAYS_SOUND,
    val cloudDocId: String = "",
    val confirmedByEmail: String = "",
    val confirmedByRole: String = ""
)

@Entity(tableName = "whatsapp_contacts")
data class WhatsAppContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
    val role: String, // ContactRole.OPERADOR.name or ContactRole.SUPERVISOR.name
    val isActive: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun roleEnum(): ContactRole = runCatching {
        ContactRole.valueOf(role)
    }.getOrDefault(ContactRole.OPERADOR)
}
