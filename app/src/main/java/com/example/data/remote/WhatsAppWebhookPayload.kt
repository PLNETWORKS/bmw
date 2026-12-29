package com.example.data.remote

import com.example.data.model.ContactRole
import com.example.data.model.WhatsAppContactEntity
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Open-source Local HTTP API payload compatible with WAHA (/api/sendText),
 * Evolution API, and Baileys relays without requiring n8n or Make.
 */
@JsonClass(generateAdapter = true)
data class WhatsAppWebhookPayload(
    @param:Json(name = "session") val session: String = "default",
    @param:Json(name = "chatId") val chatId: String,
    @param:Json(name = "number") val number: String,
    @param:Json(name = "text") val text: String,
    @param:Json(name = "evento") val evento: String = "ALERTA_CIERRE_SORTEO",
    @param:Json(name = "rol_destino") val rolDestino: String = ContactRole.OPERADOR.name,
    @param:Json(name = "nombre_destino") val nombreDestino: String = "",
    @param:Json(name = "hora_alerta") val horaAlerta: String,
    @param:Json(name = "hora_cierre") val horaCierre: String,
    @param:Json(name = "loterias") val loterias: List<String>
) {
    companion object {
        fun toWahaChatId(phone: String): String {
            val digits = WhatsAppDirectHelper.sanitizePhoneDigits(phone)
            return if (digits.isNotEmpty()) "$digits@c.us" else ""
        }

        fun forContact(
            session: String,
            contact: WhatsAppContactEntity,
            horaAlerta: String,
            horaCierre: String,
            loterias: List<String>,
            messageText: String,
            isEscalation: Boolean = false
        ): WhatsAppWebhookPayload {
            return WhatsAppWebhookPayload(
                session = session.trim().ifEmpty { "default" },
                chatId = toWahaChatId(contact.phone),
                number = contact.phone,
                text = messageText,
                evento = if (isEscalation) "ESCALADO_SUPERVISOR_CIERRE" else "ALERTA_CIERRE_SORTEO",
                rolDestino = contact.roleEnum().name,
                nombreDestino = contact.name,
                horaAlerta = horaAlerta,
                horaCierre = horaCierre,
                loterias = loterias
            )
        }

        fun buildAlertMessage(lotteries: List<String>, closeTime12h: String): String {
            val formattedList = if (lotteries.size <= 3) {
                lotteries.joinToString(", ")
            } else {
                lotteries.take(3).joinToString(", ") + " (+${lotteries.size - 3} más)"
            }
            return "⚠️ ALERTA DE SORTEO (2 MIN): En breve cierra $formattedList ($closeTime12h). Prepárate para digitar los premios."
        }

        fun buildEscalationMessage(
            lotteries: List<String>,
            closeTime12h: String,
            elapsedSeconds: Int
        ): String {
            val formattedList = if (lotteries.size <= 3) {
                lotteries.joinToString(", ")
            } else {
                lotteries.take(3).joinToString(", ") + " (+${lotteries.size - 3} más)"
            }
            return "🚨 ESCALADO SUPERVISOR (${elapsedSeconds}s SIN CONFIRMAR): El cierre de $formattedList ($closeTime12h) NO ha sido confirmado por el operador. Requiere atención inmediata."
        }
    }
}
