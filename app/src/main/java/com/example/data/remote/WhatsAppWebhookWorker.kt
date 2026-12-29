package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AlertaCierresDatabase
import com.example.data.model.ContactRole
import com.example.data.model.LocalApiAuthType
import com.example.data.model.WhatsAppDispatchStatus
import java.util.concurrent.TimeUnit

/**
 * WorkManager CoroutineWorker dispatching messages to a local open-source WhatsApp HTTP API
 * (WAHA, Evolution API, Baileys) for every active contact matching the target role
 * (OPERADOR for initial -2 min alerts, SUPERVISOR for unconfirmed escalations).
 */
class WhatsAppWebhookWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val auditId = inputData.getLong(KEY_AUDIT_ID, -1L)
        val endpointUrl = inputData.getString(KEY_API_URL).orEmpty().trim()
        val session = inputData.getString(KEY_API_SESSION).orEmpty().ifBlank { "default" }
        val apiKey = inputData.getString(KEY_API_KEY).orEmpty().trim()
        val authType = runCatching {
            LocalApiAuthType.valueOf(
                inputData.getString(KEY_API_AUTH_TYPE) ?: LocalApiAuthType.X_API_KEY.name
            )
        }.getOrDefault(LocalApiAuthType.X_API_KEY)
        val targetRoleName = inputData.getString(KEY_TARGET_ROLE) ?: ContactRole.OPERADOR.name
        val targetRole = runCatching { ContactRole.valueOf(targetRoleName) }
            .getOrDefault(ContactRole.OPERADOR)
        val isEscalation = inputData.getBoolean(KEY_IS_ESCALATION, false)
        val alertTime24 = inputData.getString(KEY_ALERT_TIME_24).orEmpty()
        val closeTime24 = inputData.getString(KEY_CLOSE_TIME_24).orEmpty()
        val messageText = inputData.getString(KEY_MESSAGE_TEXT).orEmpty()
        val lotteries = inputData.getStringArray(KEY_LOTTERIES)?.toList().orEmpty()

        val dao = AlertaCierresDatabase.getInstance(applicationContext).lotteryDao()

        if (!WebhookClientFactory.isValidEndpointUrl(endpointUrl)) {
            if (auditId > 0L) {
                dao.updateAuditWhatsAppStatus(
                    auditId,
                    WhatsAppDispatchStatus.NOT_CONFIGURED,
                    "URL de API local no configurada o inválida"
                )
            }
            return Result.failure()
        }

        val allActive = dao.getActiveWhatsAppContactsOnce()
        val recipients = allActive.filter { it.roleEnum() == targetRole }.ifEmpty {
            if (!isEscalation) allActive else emptyList()
        }

        if (recipients.isEmpty()) {
            if (auditId > 0L) {
                dao.updateAuditWhatsAppStatus(
                    auditId,
                    WhatsAppDispatchStatus.NOT_CONFIGURED,
                    "Sin contactos activos con rol ${targetRole.displayTitle}"
                )
            }
            return Result.failure()
        }

        val (xApiKey, bearerHeader) = WebhookClientFactory.resolveAuthHeaders(apiKey, authType)
        val targetSummary = recipients.joinToString(", ") { "${it.name} (${it.phone})" }

        var lastSuccessCode = 200
        var deliveredCount = 0
        var lastError = ""

        for (contact in recipients) {
            val payload = WhatsAppWebhookPayload.forContact(
                session = session,
                contact = contact,
                horaAlerta = alertTime24,
                horaCierre = closeTime24,
                loterias = lotteries,
                messageText = messageText,
                isEscalation = isEscalation
            )
            try {
                val response = WebhookClientFactory.apiService.sendLocalWhatsAppText(
                    fullUrl = endpointUrl,
                    xApiKey = xApiKey,
                    authorization = bearerHeader,
                    payload = payload
                )
                if (response.isSuccessful) {
                    deliveredCount++
                    lastSuccessCode = response.code()
                } else {
                    lastError = "HTTP ${response.code()}: ${response.message()}"
                    Log.w(TAG, "Local API error for ${contact.phone}: $lastError")
                }
            } catch (ex: Exception) {
                lastError = ex.localizedMessage ?: "Error de red local"
                Log.e(TAG, "Local API exception for ${contact.phone}", ex)
            }
        }

        return if (deliveredCount == recipients.size) {
            if (auditId > 0L) {
                dao.updateAuditDispatchResult(
                    auditId = auditId,
                    status = "HTTP_$lastSuccessCode",
                    detail = "API Local ($session): $deliveredCount/${recipients.size} enviado(s)",
                    targetContact = targetSummary
                )
            }
            Result.success()
        } else if (deliveredCount > 0) {
            if (auditId > 0L) {
                dao.updateAuditDispatchResult(
                    auditId = auditId,
                    status = "HTTP_$lastSuccessCode",
                    detail = "Parcial ($deliveredCount/${recipients.size}): $lastError",
                    targetContact = targetSummary
                )
            }
            Result.success()
        } else if (runAttemptCount < 2) {
            Result.retry()
        } else {
            if (auditId > 0L) {
                dao.updateAuditDispatchResult(
                    auditId = auditId,
                    status = WhatsAppDispatchStatus.FAILED,
                    detail = lastError.ifBlank { "Error al conectar con API local" },
                    targetContact = targetSummary
                )
            }
            Result.failure()
        }
    }

    companion object {
        private const val TAG = "LocalWhatsAppWorker"
        const val KEY_AUDIT_ID = "audit_id"
        const val KEY_API_URL = "api_url"
        const val KEY_API_SESSION = "api_session"
        const val KEY_API_KEY = "api_key"
        const val KEY_API_AUTH_TYPE = "api_auth_type"
        const val KEY_TARGET_ROLE = "target_role"
        const val KEY_IS_ESCALATION = "is_escalation"
        const val KEY_ALERT_TIME_24 = "alert_time_24"
        const val KEY_CLOSE_TIME_24 = "close_time_24"
        const val KEY_MESSAGE_TEXT = "message_text"
        const val KEY_LOTTERIES = "lotteries"

        fun enqueue(
            context: Context,
            auditId: Long,
            endpointUrl: String,
            session: String,
            apiKey: String,
            authType: LocalApiAuthType,
            targetRole: ContactRole,
            isEscalation: Boolean,
            alertTime24: String,
            closeTime24: String,
            messageText: String,
            lotteries: List<String>
        ) {
            val data = Data.Builder()
                .putLong(KEY_AUDIT_ID, auditId)
                .putString(KEY_API_URL, endpointUrl)
                .putString(KEY_API_SESSION, session)
                .putString(KEY_API_KEY, apiKey)
                .putString(KEY_API_AUTH_TYPE, authType.name)
                .putString(KEY_TARGET_ROLE, targetRole.name)
                .putBoolean(KEY_IS_ESCALATION, isEscalation)
                .putString(KEY_ALERT_TIME_24, alertTime24)
                .putString(KEY_CLOSE_TIME_24, closeTime24)
                .putString(KEY_MESSAGE_TEXT, messageText)
                .putStringArray(KEY_LOTTERIES, lotteries.toTypedArray())
                .build()

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<WhatsAppWebhookWorker>()
                .setInputData(data)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueue(request)
        }
    }
}
