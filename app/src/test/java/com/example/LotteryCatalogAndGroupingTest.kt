package com.example

import com.example.data.model.DayOfWeekUtil
import com.example.data.model.LotteryRuleWithMeta
import com.example.data.repository.LotteryRepository
import com.example.data.seed.OfficialLotteryCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LotteryCatalogAndGroupingTest {

    @Test
    fun catalogHasExactly86ActiveAndZeroInactiveLotteries() {
        val active = OfficialLotteryCatalog.ACTIVE_LOTTERIES
        assertEquals(86, active.size)
        assertEquals(86, active.map { it.id }.distinct().size)
        assertEquals(5, OfficialLotteryCatalog.EXCLUDED_INACTIVE_LOTTERIES.size)

        val forbiddenNames = setOf(
            "LOTEDOM",
            "SP LOTEDOM-GM",
            "SP PRIMERA PM-LOTEDOM",
            "SP PRIMERAMD-LOTEDOM",
            "SP REAL-LOTEDOM"
        )
        assertTrue(active.none { it.name in forbiddenNames })
    }

    @Test
    fun verifyDayOfWeekExceptionsAndTwoMinuteLeadCalculation() {
        val entities = OfficialLotteryCatalog.toLotteryEntities().associateBy { it.id }
        val rules = OfficialLotteryCatalog.toScheduleRuleEntities()

        fun findRule(name: String, day: Int) = rules.firstOrNull { rule ->
            entities[rule.lotteryId]?.name == name && rule.dayOfWeek == day
        }

        // LEIDSA: Dom 3:55 PM (alert 3:53 PM), Lun-Sab 8:55 PM (alert 8:53 PM)
        val leidsaSun = findRule("LEIDSA", Calendar.SUNDAY)
        assertNotNull(leidsaSun)
        assertEquals(15 to 55, leidsaSun!!.closeHour to leidsaSun.closeMinute)
        assertEquals(15 to 53, leidsaSun.alertHour to leidsaSun.alertMinute)

        val leidsaMon = findRule("LEIDSA", Calendar.MONDAY)
        assertNotNull(leidsaMon)
        assertEquals(20 to 55, leidsaMon!!.closeHour to leidsaMon.closeMinute)
        assertEquals(20 to 53, leidsaMon.alertHour to leidsaMon.alertMinute)

        // NACIONAL: Dom 6:00 PM (alert 5:58 PM), Lun-Sab 8:54 PM (alert 8:52 PM)
        val nacSun = findRule("NACIONAL", Calendar.SUNDAY)
        assertNotNull(nacSun)
        assertEquals(18 to 0, nacSun!!.closeHour to nacSun.closeMinute)
        assertEquals(17 to 58, nacSun.alertHour to nacSun.alertMinute)

        val nacMon = findRule("NACIONAL", Calendar.MONDAY)
        assertNotNull(nacMon)
        assertEquals(20 to 54, nacMon!!.closeHour to nacMon.closeMinute)
        assertEquals(20 to 52, nacMon.alertHour to nacMon.alertMinute)

        // PRIMERA MD: Martes 12:00 PM (alert 11:58 AM), Resto 11:55 AM (alert 11:53 AM)
        val pmdTue = findRule("PRIMERA MD", Calendar.TUESDAY)
        assertNotNull(pmdTue)
        assertEquals(12 to 0, pmdTue!!.closeHour to pmdTue.closeMinute)
        assertEquals(11 to 58, pmdTue.alertHour to pmdTue.alertMinute)

        val pmdWed = findRule("PRIMERA MD", Calendar.WEDNESDAY)
        assertNotNull(pmdWed)
        assertEquals(11 to 55, pmdWed!!.closeHour to pmdWed.closeMinute)
        assertEquals(11 to 53, pmdWed.alertHour to pmdWed.alertMinute)

        // Friday-only vs non-Friday Super Pales
        assertNotNull(findRule("SP SUERTE PM-NEW YORK PM", Calendar.FRIDAY))
        assertNull(findRule("SP SUERTE PM-NEW YORK PM", Calendar.MONDAY))
        assertNull(findRule("SP LA SUERTE PM-NEW YORK PM", Calendar.FRIDAY))
        assertNotNull(findRule("SP LA SUERTE PM-NEW YORK PM", Calendar.MONDAY))

        // Monday-only vs non-Monday SP REAL-PRIMERA MD
        assertNotNull(findRule("SP REAL-PRIMERA MD", Calendar.MONDAY))
        assertNull(findRule("SP REAL-PRIMERA MD", Calendar.TUESDAY))
        assertNull(findRule("SP REAL-PRIMERAMD", Calendar.MONDAY))
        assertNotNull(findRule("SP REAL-PRIMERAMD", Calendar.TUESDAY))
    }

    @Test
    fun groupingCombines12PmClosingsIntoSingle1158AmBlock() {
        val entities = OfficialLotteryCatalog.toLotteryEntities().associateBy { it.id }
        val tuesdayRules = OfficialLotteryCatalog.toScheduleRuleEntities()
            .filter { it.dayOfWeek == Calendar.TUESDAY }
            .map { r ->
                val e = entities.getValue(r.lotteryId)
                LotteryRuleWithMeta(
                    lotteryId = e.id,
                    lotteryName = e.name,
                    initials = e.initials,
                    category = e.category,
                    isEnabled = e.isEnabled,
                    dayOfWeek = r.dayOfWeek,
                    closeHour = r.closeHour,
                    closeMinute = r.closeMinute,
                    alertHour = r.alertHour,
                    alertMinute = r.alertMinute,
                    precierreMinutes = r.precierreMinutes
                )
            }

        val blocks = LotteryRepository.groupRulesIntoBlocks(Calendar.TUESDAY, tuesdayRules)
        val noonBlock = blocks.firstOrNull { it.closeHour == 12 && it.closeMinute == 0 }
        assertNotNull(noonBlock)
        assertEquals("11:58 AM", noonBlock!!.alertTime12h)
        assertEquals("12:00 PM", noonBlock.closeTime12h)
        // Tuesday 12:00 PM has 4 alertable Principals + 9 reference Super Pales = 13 total
        assertTrue(noonBlock.hasAlertableLotteries)
        assertEquals(4, noonBlock.principalLotteries.size)
        assertEquals(9, noonBlock.superPaleLotteries.size)
        assertEquals(13, noonBlock.lotteries.size)
        assertTrue(noonBlock.principalLotteries.any { it.name == "PRIMERA MD" })
        assertTrue(noonBlock.principalLotteries.none { it.name.startsWith("SP ") })
        assertFalse(noonBlock.lotteries.any { it.name == "SP PRIMERAMD-LOTEDOM" })

        // Verify a Super-Pale-only block is marked non-alertable (reference only)
        val spOnlyBlocks = blocks.filter { !it.hasAlertableLotteries }
        assertTrue(spOnlyBlocks.all { it.principalLotteries.isEmpty() && it.superPaleLotteries.isNotEmpty() })

        // Verify next 3 alertable Principal closing blocks are strictly ordered chronologically for the 3-face prism
        val nextThreePrincipalBlocks = blocks.filter { it.hasAlertableLotteries }.take(3)
        assertEquals(3, nextThreePrincipalBlocks.size)
        assertTrue(nextThreePrincipalBlocks[0].sortMinutesOfDay < nextThreePrincipalBlocks[1].sortMinutesOfDay)
        assertTrue(nextThreePrincipalBlocks[1].sortMinutesOfDay < nextThreePrincipalBlocks[2].sortMinutesOfDay)
    }

    @Test
    fun alertTimeRolloverWorksProperly() {
        assertEquals(11 to 58, DayOfWeekUtil.computeAlertTime(12, 0))
        assertEquals(14 to 36, DayOfWeekUtil.computeAlertTime(14, 38))
        assertEquals(21 to 59, DayOfWeekUtil.computeAlertTime(22, 1))
        assertEquals(23 to 58, DayOfWeekUtil.computeAlertTime(0, 0))
    }

    @Test
    fun internationalPhoneValidationEnforcesE164() {
        assertTrue(com.example.data.model.ContactValidation.isValidInternationalPhone("+18095550101"))
        assertTrue(com.example.data.model.ContactValidation.isValidInternationalPhone("+1 809-555-0101"))
        assertEquals(
            "+18095550101",
            com.example.data.model.ContactValidation.normalizeInternationalPhone("+1 (809) 555-0101")
        )
        assertFalse(com.example.data.model.ContactValidation.isValidInternationalPhone("8095550101"))
        assertFalse(com.example.data.model.ContactValidation.isValidInternationalPhone("+1234"))
        assertNotNull(com.example.data.model.ContactValidation.phoneValidationError("8095550101"))
        assertNull(com.example.data.model.ContactValidation.phoneValidationError("+18095550101"))
    }

    @Test
    fun localApiPayloadFormatsWahaChatIdAndSupervisorEscalation() {
        val operator = com.example.data.model.WhatsAppContactEntity(
            id = 1,
            name = "Juan Pérez",
            phone = "+18095550101",
            role = com.example.data.model.ContactRole.OPERADOR.name,
            isActive = true
        )
        val supervisor = com.example.data.model.WhatsAppContactEntity(
            id = 2,
            name = "María Gómez",
            phone = "+18095550102",
            role = com.example.data.model.ContactRole.SUPERVISOR.name,
            isActive = true
        )

        val operatorPayload = com.example.data.remote.WhatsAppWebhookPayload.forContact(
            session = "turno_mañana",
            contact = operator,
            horaAlerta = "14:36",
            horaCierre = "14:38",
            loterias = listOf("GANAMAS (GM)"),
            messageText = com.example.data.remote.WhatsAppWebhookPayload.buildAlertMessage(
                lotteries = listOf("GANAMAS (GM)"),
                closeTime12h = "2:38 PM"
            ),
            isEscalation = false
        )
        assertEquals("turno_mañana", operatorPayload.session)
        assertEquals("18095550101@c.us", operatorPayload.chatId)
        assertEquals("+18095550101", operatorPayload.number)
        assertEquals("ALERTA_CIERRE_SORTEO", operatorPayload.evento)
        assertEquals("OPERADOR", operatorPayload.rolDestino)
        assertEquals("Juan Pérez", operatorPayload.nombreDestino)

        val escalationPayload = com.example.data.remote.WhatsAppWebhookPayload.forContact(
            session = "",
            contact = supervisor,
            horaAlerta = "14:36",
            horaCierre = "14:38",
            loterias = listOf("GANAMAS (GM)"),
            messageText = com.example.data.remote.WhatsAppWebhookPayload.buildEscalationMessage(
                lotteries = listOf("GANAMAS (GM)"),
                closeTime12h = "2:38 PM",
                elapsedSeconds = 90
            ),
            isEscalation = true
        )
        assertEquals("default", escalationPayload.session)
        assertEquals("18095550102@c.us", escalationPayload.chatId)
        assertEquals("ESCALADO_SUPERVISOR_CIERRE", escalationPayload.evento)
        assertEquals("SUPERVISOR", escalationPayload.rolDestino)
        assertTrue(escalationPayload.text.contains("90s"))
    }

    @Test
    fun authHeadersAndAccessibilityLabelsAndModeMigrationWork() {
        val (xKey, bearer1) = com.example.data.remote.WebhookClientFactory.resolveAuthHeaders(
            rawKey = "secret-123",
            authType = com.example.data.model.LocalApiAuthType.X_API_KEY
        )
        assertEquals("secret-123", xKey)
        assertNull(bearer1)

        val (xKey2, bearer2) = com.example.data.remote.WebhookClientFactory.resolveAuthHeaders(
            rawKey = "tok-xyz",
            authType = com.example.data.model.LocalApiAuthType.BEARER_TOKEN
        )
        assertNull(xKey2)
        assertEquals("Bearer tok-xyz", bearer2)

        assertTrue(com.example.whatsapp.WhatsAppAutoSendService.isSendDescription("Enviar"))
        assertTrue(com.example.whatsapp.WhatsAppAutoSendService.isSendDescription("Send"))
        assertTrue(com.example.whatsapp.WhatsAppAutoSendService.isSendDescription("  Enviar mensaje "))
        assertFalse(com.example.whatsapp.WhatsAppAutoSendService.isSendDescription("Adjuntar"))

        assertEquals(
            com.example.data.model.WhatsAppMode.LOCAL_API,
            com.example.data.model.WhatsAppMode.fromStoredName("WEBHOOK_API")
        )
        assertEquals(
            com.example.data.model.WhatsAppMode.ACCESSIBILITY,
            com.example.data.model.WhatsAppMode.fromStoredName(null)
        )
    }

    @Test
    fun soundSchedulePolicyAndSensoryProfilesWorkAcrossAllModes() {
        val base = com.example.data.model.OperatorConfig(
            vibrateOnAlert = true,
            torchPulseOnAlert = true,
            soundAfterMinuteOfDay = 18 * 60, // 18:00
            soundRangeStartMinuteOfDay = 12 * 60, // 12:00
            soundRangeEndMinuteOfDay = 22 * 60 // 22:00
        )

        // 1. ALWAYS_SOUND with optional vibration ON vs OFF
        val alwaysOn = com.example.data.model.SoundSchedulePolicyEvaluator.evaluate(
            base.copy(soundScheduleMode = com.example.data.model.SoundScheduleMode.ALWAYS_SOUND, vibrateOnAlert = true),
            minuteOfDay = 9 * 60
        )
        assertTrue(alwaysOn.soundEnabled)
        assertTrue(alwaysOn.vibrationEnabled)
        assertEquals(com.example.data.model.AlertPolicyCode.ALWAYS_SOUND, alwaysOn.policyMatched)
        assertEquals(com.example.data.model.LightingMode.MAX_SCREEN_LED_TORCH_STROBE, alwaysOn.lightingMode)

        val alwaysNoVib = com.example.data.model.SoundSchedulePolicyEvaluator.evaluate(
            base.copy(
                soundScheduleMode = com.example.data.model.SoundScheduleMode.ALWAYS_SOUND,
                vibrateOnAlert = false,
                torchPulseOnAlert = false
            ),
            minuteOfDay = 9 * 60
        )
        assertTrue(alwaysNoVib.soundEnabled)
        assertFalse(alwaysNoVib.vibrationEnabled)
        assertEquals(com.example.data.model.LightingMode.MAX_SCREEN_LED_STROBE, alwaysNoVib.lightingMode)

        // 2. AFTER_HOUR (18:00)
        val beforeSixPm = com.example.data.model.SoundSchedulePolicyEvaluator.evaluate(
            base.copy(soundScheduleMode = com.example.data.model.SoundScheduleMode.AFTER_HOUR),
            minuteOfDay = 17 * 60 + 55
        )
        assertFalse(beforeSixPm.soundEnabled)
        assertFalse(beforeSixPm.vibrationEnabled)
        assertEquals(com.example.data.model.AlertPolicyCode.SILENT_FALLBACK, beforeSixPm.policyMatched)

        val afterSixPm = com.example.data.model.SoundSchedulePolicyEvaluator.evaluate(
            base.copy(soundScheduleMode = com.example.data.model.SoundScheduleMode.AFTER_HOUR),
            minuteOfDay = 18 * 60
        )
        assertTrue(afterSixPm.soundEnabled)
        assertTrue(afterSixPm.vibrationEnabled)
        assertEquals(com.example.data.model.AlertPolicyCode.AFTER_HOUR, afterSixPm.policyMatched)

        // 3. TIME_RANGE (12:00 - 22:00)
        val inRange = com.example.data.model.SoundSchedulePolicyEvaluator.evaluate(
            base.copy(soundScheduleMode = com.example.data.model.SoundScheduleMode.TIME_RANGE),
            minuteOfDay = 14 * 60 + 36
        )
        assertTrue(inRange.soundEnabled)
        assertEquals(com.example.data.model.AlertPolicyCode.IN_RANGE, inRange.policyMatched)

        val outOfRange = com.example.data.model.SoundSchedulePolicyEvaluator.evaluate(
            base.copy(soundScheduleMode = com.example.data.model.SoundScheduleMode.TIME_RANGE),
            minuteOfDay = 10 * 60 + 30
        )
        assertFalse(outOfRange.soundEnabled)
        assertFalse(outOfRange.vibrationEnabled)
        assertEquals(com.example.data.model.AlertPolicyCode.SILENT_FALLBACK, outOfRange.policyMatched)

        // Precision snapping (5m & 15m)
        assertEquals(18 * 60 + 15, com.example.data.model.SoundSchedulePolicyEvaluator.snapMinuteOfDay(18 * 60 + 12, 15))
        assertEquals(18 * 60 + 10, com.example.data.model.SoundSchedulePolicyEvaluator.snapMinuteOfDay(18 * 60 + 12, 5))
    }

    @Test
    fun auditCsvExportIncludesSensoryAndPolicyColumns() {
        val sampleLog = com.example.data.model.AuditLogEntity(
            id = 42,
            blockKey = "2_12:00",
            alertTimeLabel = "11:58 AM (11:58)",
            closeTimeLabel = "12:00 PM (12:00)",
            lotteriesSummary = "PRIMERA MD (PMD), AG 12PM (AG)",
            lotteryCount = 2,
            triggeredAtMillis = 1_766_940_000_000L,
            confirmedAtMillis = 1_766_940_014_000L,
            responseSeconds = 14L,
            whatsappMode = "LOCAL_API",
            whatsappStatus = "HTTP_200",
            whatsappDetail = "API Local (default): 1/1 enviado(s)",
            targetContact = "Juan Pérez (+18095550101)",
            isEscalation = false,
            isSimulation = false,
            soundEnabled = false,
            lightingMode = com.example.data.model.LightingMode.MAX_SCREEN_LED_TORCH_STROBE,
            vibrationEnabled = false,
            policyMatched = com.example.data.model.AlertPolicyCode.SILENT_FALLBACK
        )

        val csv = com.example.data.export.AuditCsvExporter.buildCsv(listOf(sampleLog))
        assertTrue(csv.contains("soundEnabled,lightingMode,vibrationEnabled,policyMatched"))
        assertTrue(csv.contains("\"PRIMERA MD (PMD), AG 12PM (AG)\""))
        assertTrue(csv.contains("false,MAX_SCREEN_LED_TORCH_STROBE,false,SILENT_FALLBACK"))
    }
}
