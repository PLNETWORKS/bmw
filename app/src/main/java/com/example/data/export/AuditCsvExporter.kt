package com.example.data.export

import com.example.data.model.AuditLogEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates RFC-4180 compliant UTF-8 CSV exports (with Excel BOM) of Alerta Cierres
 * audit records, explicitly including sound, lighting, vibration, and schedule policy fields.
 */
object AuditCsvExporter {

    private const val UTF8_BOM = "\uFEFF"

    private val HEADERS = listOf(
        "id",
        "fecha_disparo",
        "hora_alerta",
        "hora_cierre",
        "loterias",
        "cantidad_loterias",
        "confirmado_en",
        "reaccion_segundos",
        "confirmado_por_correo",
        "confirmado_por_rol",
        "modo_whatsapp",
        "estado_whatsapp",
        "destinatario",
        "es_escalado",
        "es_simulacion",
        "soundEnabled",
        "lightingMode",
        "vibrationEnabled",
        "policyMatched",
        "detalle"
    )

    fun defaultFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
        return "premiacion_la_primera_auditoria_${fmt.format(Date(nowMillis))}.csv"
    }

    fun buildCsv(logs: List<AuditLogEntity>): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append(HEADERS.joinToString(",")).append("\r\n")

        for (log in logs) {
            val row = listOf(
                log.id.toString(),
                dateFmt.format(Date(log.triggeredAtMillis)),
                log.alertTimeLabel,
                log.closeTimeLabel,
                log.lotteriesSummary,
                log.lotteryCount.toString(),
                log.confirmedAtMillis?.let { dateFmt.format(Date(it)) } ?: "",
                log.responseSeconds?.toString() ?: "",
                log.confirmedByEmail,
                log.confirmedByRole,
                log.whatsappMode,
                log.whatsappStatus,
                log.targetContact,
                log.isEscalation.toString(),
                log.isSimulation.toString(),
                log.soundEnabled.toString(),
                log.lightingMode,
                log.vibrationEnabled.toString(),
                log.policyMatched,
                log.whatsappDetail
            )
            sb.append(row.joinToString(",") { escapeCsvField(it) }).append("\r\n")
        }
        return sb.toString()
    }

    private fun escapeCsvField(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        if (!needsQuotes) return raw
        return "\"" + raw.replace("\"", "\"\"") + "\""
    }
}
