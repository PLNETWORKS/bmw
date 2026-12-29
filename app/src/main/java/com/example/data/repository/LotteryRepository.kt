package com.example.data.repository

import com.example.data.firebase.FirestoreAuditRecord
import com.example.data.firebase.FirestoreCatalogAndAuditRepository
import com.example.data.firebase.LotteryCrudDraft
import com.example.data.firebase.LotterySoundOverride
import com.example.data.local.LotteryDao
import com.example.data.model.AlarmBlock
import com.example.data.model.AuditLogEntity
import com.example.data.model.DayOfWeekUtil
import com.example.data.model.LotteryCategory
import com.example.data.model.LotteryEntity
import com.example.data.model.LotteryRuleWithMeta
import com.example.data.model.LotteryScheduleRuleEntity
import com.example.data.model.LotterySummary
import com.example.data.model.ScheduledAlarmInstance
import com.example.data.seed.OfficialLotteryCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

class LotteryRepository(private val dao: LotteryDao) {

    suspend fun ensureSeeded() {
        if (dao.getLotteryCount() == 0) {
            dao.seedCatalog(
                lotteries = OfficialLotteryCatalog.toLotteryEntities().map { entity ->
                    entity.copy(consortium = FirestoreCatalogAndAuditRepository.inferConsortium(entity.name))
                },
                rules = OfficialLotteryCatalog.toScheduleRuleEntities()
            )
        }
    }

    fun observeAllLotteries(): Flow<List<LotteryEntity>> = dao.observeAllLotteries()

    fun observeAlarmBlocksForDay(dayOfWeek: Int): Flow<List<AlarmBlock>> {
        return dao.observeRulesForDay(dayOfWeek).map { rules ->
            groupRulesIntoBlocks(dayOfWeek, rules)
        }
    }

    suspend fun getAlarmBlocksForDayOnce(dayOfWeek: Int): List<AlarmBlock> {
        ensureSeeded()
        val rules = dao.getRulesForDayOnce(dayOfWeek)
        return groupRulesIntoBlocks(dayOfWeek, rules)
    }

    suspend fun setLotteryEnabled(lotteryId: Int, enabled: Boolean) {
        dao.setLotteryEnabled(lotteryId, enabled)
    }

    suspend fun syncCatalogFromCloud(
        lotteries: List<LotteryEntity>,
        rules: List<LotteryScheduleRuleEntity>
    ) {
        if (lotteries.isEmpty()) return
        dao.replaceCatalogFromCloud(lotteries, rules)
    }

    suspend fun getNextAvailableLotteryId(): Int {
        val currentMax = dao.getMaxLotteryId() ?: OfficialLotteryCatalog.ACTIVE_LOTTERIES.size
        return (currentMax + 1).coerceAtLeast(1)
    }

    suspend fun getLotteryDraftForEdit(lotteryId: Int): LotteryCrudDraft? {
        val entity = dao.getLotteryById(lotteryId) ?: return null
        val rules = dao.getScheduleRulesForLottery(lotteryId)
        val firstRule = rules.firstOrNull()
        val activeDays = rules.map { it.dayOfWeek }.distinct().sorted().ifEmpty { DayOfWeekUtil.ALL_DAYS }
        return LotteryCrudDraft(
            id = entity.id,
            name = entity.name,
            initials = entity.initials,
            consortium = entity.consortium.ifBlank {
                FirestoreCatalogAndAuditRepository.inferConsortium(entity.name)
            },
            category = runCatching { LotteryCategory.valueOf(entity.category) }
                .getOrDefault(LotteryCategory.PRINCIPAL),
            closeHour = firstRule?.closeHour ?: 12,
            closeMinute = firstRule?.closeMinute ?: 0,
            leadAlertMinutes = entity.leadAlertMinutes.coerceIn(1, 30),
            precierreMinutes = firstRule?.precierreMinutes ?: 2.0,
            activeDays = activeDays,
            enabled = entity.isEnabled,
            soundPolicyOverride = LotterySoundOverride.fromRaw(entity.soundPolicyOverride),
            escalationOverrideSeconds = entity.escalationOverrideSeconds.coerceIn(0, 300)
        )
    }

    suspend fun upsertLotteryLocal(targetId: Int, draft: LotteryCrudDraft) {
        val cleanDays = draft.activeDays.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }
            .distinct()
            .sorted()
            .ifEmpty { DayOfWeekUtil.ALL_DAYS }
        val closeHour = draft.closeHour.coerceIn(0, 23)
        val closeMinute = draft.closeMinute.coerceIn(0, 59)
        val leadMin = draft.leadAlertMinutes.coerceIn(1, 30)
        val (alertHour, alertMinute) = DayOfWeekUtil.computeAlertTime(closeHour, closeMinute, leadMin)
        val label = FirestoreCatalogAndAuditRepository.buildOperatingDaysLabel(
            cleanDays,
            closeHour,
            closeMinute
        )

        val entity = LotteryEntity(
            id = targetId,
            name = draft.name.trim(),
            initials = draft.initials.trim(),
            category = draft.category.name,
            operatingDaysLabel = label,
            isEnabled = draft.enabled,
            consortium = draft.consortium.trim().ifEmpty { "República Dominicana" },
            leadAlertMinutes = leadMin,
            soundPolicyOverride = draft.soundPolicyOverride.name,
            escalationOverrideSeconds = if (draft.escalationOverrideSeconds <= 0) 0 else draft.escalationOverrideSeconds.coerceIn(30, 300)
        )
        val rules = cleanDays.map { day ->
            LotteryScheduleRuleEntity(
                lotteryId = targetId,
                dayOfWeek = day,
                closeHour = closeHour,
                closeMinute = closeMinute,
                alertHour = alertHour,
                alertMinute = alertMinute,
                precierreMinutes = draft.precierreMinutes.coerceIn(0.0, 120.0)
            )
        }
        dao.upsertSingleLotteryWithRules(entity, rules)
    }

    suspend fun deleteLotteryLocal(lotteryId: Int) {
        dao.deleteLotteryById(lotteryId)
    }

    /**
     * Finds the next [count] chronological AlarmBlocks containing at least one active PRINCIPAL
     * lottery whose exact trigger time (alertHour:alertMinute:00) is strictly after [nowMillis].
     * Looks across today and up to 7 days ahead so late-night wrap-around always resolves accurately.
     */
    suspend fun findUpcomingScheduledAlarms(
        count: Int = 3,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScheduledAlarmInstance> {
        if (count <= 0) return emptyList()
        ensureSeeded()
        val results = mutableListOf<ScheduledAlarmInstance>()
        val baseCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
        }

        for (dayOffset in 0..7) {
            val dayCal = (baseCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val dayOfWeek = dayCal.get(Calendar.DAY_OF_WEEK)
            // Alerts apply strictly to blocks containing at least one active PRINCIPAL lottery
            val blocks = getAlarmBlocksForDayOnce(dayOfWeek)
                .filter { it.hasAlertableLotteries }

            for (block in blocks) {
                val alertCal = (dayCal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, block.alertHour)
                    set(Calendar.MINUTE, block.alertMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val triggerMillis = alertCal.timeInMillis
                if (triggerMillis > nowMillis) {
                    val closeMillis = triggerMillis + block.leadAlertMinutes.coerceIn(1, 30) * 60_000L
                    results += ScheduledAlarmInstance(
                        block = block,
                        alertTriggerMillis = triggerMillis,
                        closeTargetMillis = closeMillis,
                        isTomorrow = dayOffset > 0
                    )
                    if (results.size >= count) {
                        return results
                    }
                }
            }
        }
        return results
    }

    /**
     * Finds the very next AlarmBlock whose exact trigger time (alertHour:alertMinute:00)
     * is strictly after [nowMillis].
     */
    suspend fun findNextScheduledAlarm(nowMillis: Long = System.currentTimeMillis()): ScheduledAlarmInstance? {
        return findUpcomingScheduledAlarms(count = 1, nowMillis = nowMillis).firstOrNull()
    }

    // ==================== AUDIT LOGS ====================

    fun observeAuditLogs(): Flow<List<AuditLogEntity>> = dao.observeAuditLogs()

    suspend fun getAuditById(auditId: Long): AuditLogEntity? = dao.getAuditById(auditId)

    suspend fun recordAlertTriggered(
        blockKey: String,
        alertTimeLabel: String,
        closeTimeLabel: String,
        lotteriesSummary: String,
        lotteryCount: Int,
        triggeredAtMillis: Long,
        whatsappMode: String,
        whatsappStatus: String,
        whatsappDetail: String = "",
        targetContact: String = "",
        isEscalation: Boolean = false,
        isSimulation: Boolean = false,
        soundEnabled: Boolean = true,
        lightingMode: String = com.example.data.model.LightingMode.MAX_SCREEN_LED_STROBE,
        vibrationEnabled: Boolean = true,
        policyMatched: String = com.example.data.model.AlertPolicyCode.ALWAYS_SOUND,
        cloudDocId: String = ""
    ): Long {
        return dao.insertAuditLog(
            AuditLogEntity(
                blockKey = blockKey,
                alertTimeLabel = alertTimeLabel,
                closeTimeLabel = closeTimeLabel,
                lotteriesSummary = lotteriesSummary,
                lotteryCount = lotteryCount,
                triggeredAtMillis = triggeredAtMillis,
                whatsappMode = whatsappMode,
                whatsappStatus = whatsappStatus,
                whatsappDetail = whatsappDetail,
                targetContact = targetContact,
                isEscalation = isEscalation,
                isSimulation = isSimulation,
                soundEnabled = soundEnabled,
                lightingMode = lightingMode,
                vibrationEnabled = vibrationEnabled,
                policyMatched = policyMatched,
                cloudDocId = cloudDocId
            )
        )
    }

    suspend fun recordAlertConfirmed(
        auditId: Long,
        confirmedAtMillis: Long = System.currentTimeMillis(),
        confirmedByEmail: String = "",
        confirmedByRole: String = ""
    ): Pair<AuditLogEntity, Long>? {
        val existing = dao.getAuditById(auditId) ?: return null
        val responseSeconds = ((confirmedAtMillis - existing.triggeredAtMillis).coerceAtLeast(0L)) / 1000L
        dao.markAuditConfirmed(
            auditId = auditId,
            confirmedAtMillis = confirmedAtMillis,
            responseSeconds = responseSeconds,
            confirmedByEmail = confirmedByEmail.trim().lowercase(),
            confirmedByRole = confirmedByRole.trim().uppercase()
        )
        return existing to responseSeconds
    }

    suspend fun updateAuditWhatsAppStatus(auditId: Long, status: String, detail: String) {
        dao.updateAuditWhatsAppStatus(auditId, status, detail)
    }

    suspend fun updateAuditDispatchResult(
        auditId: Long,
        status: String,
        detail: String,
        targetContact: String
    ) {
        dao.updateAuditDispatchResult(auditId, status, detail, targetContact)
    }

    suspend fun mergeCloudAuditLogs(cloudLogs: List<FirestoreAuditRecord>) {
        for (rec in cloudLogs) {
            if (rec.docId.isBlank() || rec.triggeredAtMillis <= 0L) continue
            val existing = dao.getAuditByCloudDocId(rec.docId)
            val confirmedMillis = rec.confirmedAtMillis.takeIf { it > 0L }
            val respSec = rec.responseSeconds.takeIf { it >= 0L }
            if (existing != null) {
                dao.mergeAuditCloudFields(
                    localId = existing.id,
                    confirmedAtMillis = confirmedMillis,
                    responseSeconds = respSec,
                    confirmedByEmail = rec.confirmedByEmail,
                    confirmedByRole = rec.confirmedByRole,
                    whatsappStatus = rec.whatsappStatus,
                    whatsappDetail = rec.whatsappDetail,
                    targetContact = rec.targetContact
                )
            } else {
                dao.insertAuditLog(
                    AuditLogEntity(
                        blockKey = rec.blockKey,
                        alertTimeLabel = rec.alertTimeLabel,
                        closeTimeLabel = rec.closeTimeLabel,
                        lotteriesSummary = rec.lotteriesSummary,
                        lotteryCount = rec.lotteryCount.toInt().coerceAtLeast(1),
                        triggeredAtMillis = rec.triggeredAtMillis,
                        confirmedAtMillis = confirmedMillis,
                        responseSeconds = respSec,
                        whatsappMode = rec.whatsappMode,
                        whatsappStatus = rec.whatsappStatus,
                        whatsappDetail = rec.whatsappDetail,
                        targetContact = rec.targetContact,
                        isEscalation = rec.escalation,
                        isSimulation = rec.simulation,
                        soundEnabled = rec.soundEnabled,
                        lightingMode = rec.lightingMode,
                        vibrationEnabled = rec.vibrationEnabled,
                        policyMatched = rec.policyMatched,
                        cloudDocId = rec.docId,
                        confirmedByEmail = rec.confirmedByEmail,
                        confirmedByRole = rec.confirmedByRole
                    )
                )
            }
        }
    }

    // ==================== WHATSAPP CONTACTS ====================

    fun observeWhatsAppContacts(): Flow<List<com.example.data.model.WhatsAppContactEntity>> =
        dao.observeWhatsAppContacts()

    suspend fun getActiveWhatsAppContactsOnce(): List<com.example.data.model.WhatsAppContactEntity> =
        dao.getActiveWhatsAppContactsOnce()

    suspend fun upsertWhatsAppContact(contact: com.example.data.model.WhatsAppContactEntity): Long =
        dao.upsertWhatsAppContact(contact)

    suspend fun setWhatsAppContactActive(contactId: Long, isActive: Boolean) {
        dao.setWhatsAppContactActive(contactId, isActive)
    }

    suspend fun deleteWhatsAppContact(contactId: Long) {
        dao.deleteWhatsAppContact(contactId)
    }

    companion object {
        fun groupRulesIntoBlocks(
            dayOfWeek: Int,
            rules: List<LotteryRuleWithMeta>
        ): List<AlarmBlock> {
            return rules
                .groupBy { rule ->
                    val lead = rule.leadAlertMinutes.coerceIn(1, 30)
                    val (aH, aM) = DayOfWeekUtil.computeAlertTime(rule.closeHour, rule.closeMinute, lead)
                    Triple(rule.closeHour, rule.closeMinute, aH * 60 + aM)
                }
                .entries
                .map { (groupKey, groupRules) ->
                    val (closeH, closeM, alertTotalMin) = groupKey
                    val alertH = (alertTotalMin / 60).coerceIn(0, 23)
                    val alertM = (alertTotalMin % 60).coerceIn(0, 59)
                    val principalRules = groupRules.filter { it.category == LotteryCategory.PRINCIPAL.name }
                    val policySourceRules = principalRules.ifEmpty { groupRules }
                    val leadMinutes = policySourceRules.first().leadAlertMinutes.coerceIn(1, 30)
                    val lotteries = groupRules
                        .distinctBy { it.lotteryId }
                        .sortedWith(
                            compareBy<LotteryRuleWithMeta> {
                                if (it.category == LotteryCategory.PRINCIPAL.name) 0 else 1
                            }.thenBy { it.lotteryName }
                        )
                        .map { rule ->
                            LotterySummary(
                                lotteryId = rule.lotteryId,
                                name = rule.lotteryName,
                                initials = rule.initials,
                                category = runCatching {
                                    LotteryCategory.valueOf(rule.category)
                                }.getOrDefault(LotteryCategory.PRINCIPAL)
                            )
                        }

                    val soundOverride = when {
                        policySourceRules.any { it.soundPolicyOverride == LotterySoundOverride.ALWAYS_SOUND.name } ->
                            LotterySoundOverride.ALWAYS_SOUND.name
                        policySourceRules.all { it.soundPolicyOverride == LotterySoundOverride.SILENT_LIGHT_ONLY.name } ->
                            LotterySoundOverride.SILENT_LIGHT_ONLY.name
                        else -> LotterySoundOverride.GLOBAL.name
                    }
                    val escalationOverride = policySourceRules
                        .map { it.escalationOverrideSeconds }
                        .filter { it in 30..300 }
                        .minOrNull() ?: 0

                    AlarmBlock(
                        dayOfWeek = dayOfWeek,
                        closeHour = closeH,
                        closeMinute = closeM,
                        alertHour = alertH,
                        alertMinute = alertM,
                        lotteries = lotteries,
                        leadAlertMinutes = leadMinutes,
                        soundPolicyOverride = soundOverride,
                        escalationOverrideSeconds = escalationOverride
                    )
                }
                .sortedBy { it.sortMinutesOfDay }
        }
    }
}
