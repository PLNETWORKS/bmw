package com.example.data.firebase

import androidx.annotation.Keep
import com.example.data.model.LotteryCategory
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppUserRole(
    val displayTitle: String,
    val description: String
) {
    SUPERUSER(
        displayTitle = "Superusuario",
        description = "Control total: usuarios, roles, catálogo de sorteos, auditoría y configuración"
    ),
    SUPERVISOR(
        displayTitle = "Supervisor",
        description = "Monitor, confirmación de alertas, auditoría y configuración de WhatsApp/sonido"
    ),
    OPERADOR(
        displayTitle = "Operador",
        description = "Solo Monitor en tiempo real y confirmación de premios en Alerta Crítica"
    );

    val canManageUsers: Boolean get() = this == SUPERUSER
    val canManageLotteries: Boolean get() = this == SUPERUSER
    val canEditSettings: Boolean get() = this == SUPERUSER || this == SUPERVISOR
    val canViewAudit: Boolean get() = this == SUPERUSER || this == SUPERVISOR
    val canViewSchedule: Boolean get() = this == SUPERUSER || this == SUPERVISOR

    companion object {
        fun fromRaw(raw: String?): AppUserRole {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPERADOR
        }
    }
}

enum class LotterySoundOverride(val displayTitle: String, val shortLabel: String) {
    GLOBAL("Usar política global", "Global"),
    ALWAYS_SOUND("Siempre con sonido", "Siempre sonido"),
    SILENT_LIGHT_ONLY("Solo luz / silencioso", "Solo luz");

    companion object {
        fun fromRaw(raw: String?): LotterySoundOverride {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GLOBAL
        }
    }
}

@Keep
@IgnoreExtraProperties
data class AuthorizedUserRecord(
    @DocumentId val emailId: String = "",
    val email: String = "",
    val fullName: String = "",
    val whatsappPhone: String = "",
    val role: String = AppUserRole.OPERADOR.name,
    val active: Boolean = true,
    val createdByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): AppUserRole = AppUserRole.fromRaw(role)

    fun normalizedEmail(): String = (email.ifBlank { emailId }).trim().lowercase()
}

@Keep
@IgnoreExtraProperties
data class FirestoreLotteryRecord(
    @DocumentId val docId: String = "",
    val numericId: Long = 0L,
    val name: String = "",
    val initials: String = "",
    val consortium: String = "República Dominicana",
    val category: String = LotteryCategory.PRINCIPAL.name,
    val operatingDaysLabel: String = "Todos los días",
    val activeDays: List<Long> = emptyList(),
    val closeHour: Long = 12L,
    val closeMinute: Long = 0L,
    val leadAlertMinutes: Long = 2L,
    val precierreMinutes: Double = 2.0,
    val enabled: Boolean = true,
    val soundPolicyOverride: String = LotterySoundOverride.GLOBAL.name,
    val escalationOverrideSeconds: Long = 0L,
    val daySchedules: List<Map<String, Any>> = emptyList(),
    val updatedByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreAuditRecord(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val blockKey: String = "",
    val alertTimeLabel: String = "",
    val closeTimeLabel: String = "",
    val lotteriesSummary: String = "",
    val lotteryCount: Long = 1L,
    val triggeredAtMillis: Long = 0L,
    val confirmedAtMillis: Long = 0L,
    val responseSeconds: Long = -1L,
    val confirmedByEmail: String = "",
    val confirmedByRole: String = "",
    val whatsappMode: String = "",
    val whatsappStatus: String = "",
    val whatsappDetail: String = "",
    val targetContact: String = "",
    val escalation: Boolean = false,
    val simulation: Boolean = false,
    val soundEnabled: Boolean = true,
    val lightingMode: String = "",
    val vibrationEnabled: Boolean = true,
    val policyMatched: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CachedSessionInfo(
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val role: AppUserRole = AppUserRole.OPERADOR,
    val active: Boolean = false
)

data class LotteryCrudDraft(
    val id: Int = 0,
    val name: String = "",
    val initials: String = "",
    val consortium: String = "República Dominicana",
    val category: LotteryCategory = LotteryCategory.PRINCIPAL,
    val closeHour: Int = 12,
    val closeMinute: Int = 0,
    val leadAlertMinutes: Int = 2,
    val precierreMinutes: Double = 2.0,
    val activeDays: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7),
    val enabled: Boolean = true,
    val soundPolicyOverride: LotterySoundOverride = LotterySoundOverride.GLOBAL,
    val escalationOverrideSeconds: Int = 0
)

object EmailValidation {
    private val EMAIL_REGEX = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")

    fun normalize(raw: String): String = raw.trim().lowercase()

    fun isValid(raw: String): Boolean {
        val norm = normalize(raw)
        return norm.length in 5..128 && EMAIL_REGEX.matches(norm)
    }
}
