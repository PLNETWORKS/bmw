package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.model.AuditLogEntity
import com.example.data.model.LotteryEntity
import com.example.data.model.LotteryRuleWithMeta
import com.example.data.model.LotteryScheduleRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LotteryDao {

    @Query("SELECT COUNT(*) FROM lotteries")
    suspend fun getLotteryCount(): Int

    @Query("SELECT * FROM lotteries ORDER BY name ASC")
    fun observeAllLotteries(): Flow<List<LotteryEntity>>

    @Query("SELECT * FROM lotteries WHERE id = :lotteryId LIMIT 1")
    suspend fun getLotteryById(lotteryId: Int): LotteryEntity?

    @Query("SELECT MAX(id) FROM lotteries")
    suspend fun getMaxLotteryId(): Int?

    @Query("SELECT * FROM lottery_schedule_rules WHERE lotteryId = :lotteryId ORDER BY dayOfWeek ASC")
    suspend fun getScheduleRulesForLottery(lotteryId: Int): List<LotteryScheduleRuleEntity>

    @Query(
        """
        SELECT 
            l.id AS lotteryId,
            l.name AS lotteryName,
            l.initials AS initials,
            l.category AS category,
            l.isEnabled AS isEnabled,
            r.dayOfWeek AS dayOfWeek,
            r.closeHour AS closeHour,
            r.closeMinute AS closeMinute,
            r.alertHour AS alertHour,
            r.alertMinute AS alertMinute,
            r.precierreMinutes AS precierreMinutes,
            l.consortium AS consortium,
            l.leadAlertMinutes AS leadAlertMinutes,
            l.soundPolicyOverride AS soundPolicyOverride,
            l.escalationOverrideSeconds AS escalationOverrideSeconds
        FROM lottery_schedule_rules r
        INNER JOIN lotteries l ON l.id = r.lotteryId
        WHERE r.dayOfWeek = :dayOfWeek AND l.isEnabled = 1
        ORDER BY r.alertHour ASC, r.alertMinute ASC, l.category ASC, l.name ASC
        """
    )
    fun observeRulesForDay(dayOfWeek: Int): Flow<List<LotteryRuleWithMeta>>

    @Query(
        """
        SELECT 
            l.id AS lotteryId,
            l.name AS lotteryName,
            l.initials AS initials,
            l.category AS category,
            l.isEnabled AS isEnabled,
            r.dayOfWeek AS dayOfWeek,
            r.closeHour AS closeHour,
            r.closeMinute AS closeMinute,
            r.alertHour AS alertHour,
            r.alertMinute AS alertMinute,
            r.precierreMinutes AS precierreMinutes,
            l.consortium AS consortium,
            l.leadAlertMinutes AS leadAlertMinutes,
            l.soundPolicyOverride AS soundPolicyOverride,
            l.escalationOverrideSeconds AS escalationOverrideSeconds
        FROM lottery_schedule_rules r
        INNER JOIN lotteries l ON l.id = r.lotteryId
        WHERE r.dayOfWeek = :dayOfWeek AND l.isEnabled = 1
        ORDER BY r.alertHour ASC, r.alertMinute ASC, l.category ASC, l.name ASC
        """
    )
    suspend fun getRulesForDayOnce(dayOfWeek: Int): List<LotteryRuleWithMeta>

    @Query("UPDATE lotteries SET isEnabled = :enabled WHERE id = :lotteryId")
    suspend fun setLotteryEnabled(lotteryId: Int, enabled: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLottery(lottery: LotteryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLotteries(lotteries: List<LotteryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScheduleRules(rules: List<LotteryScheduleRuleEntity>)

    @Query("DELETE FROM lottery_schedule_rules")
    suspend fun clearScheduleRules()

    @Query("DELETE FROM lottery_schedule_rules WHERE lotteryId = :lotteryId")
    suspend fun deleteScheduleRulesForLottery(lotteryId: Int)

    @Query("DELETE FROM lotteries WHERE id = :lotteryId")
    suspend fun deleteLotteryById(lotteryId: Int)

    @Query("DELETE FROM lotteries WHERE id NOT IN (:keepIds)")
    suspend fun deleteLotteriesNotIn(keepIds: List<Int>)

    @Transaction
    suspend fun seedCatalog(
        lotteries: List<LotteryEntity>,
        rules: List<LotteryScheduleRuleEntity>
    ) {
        insertLotteries(lotteries)
        clearScheduleRules()
        insertScheduleRules(rules)
    }

    @Transaction
    suspend fun replaceCatalogFromCloud(
        lotteries: List<LotteryEntity>,
        rules: List<LotteryScheduleRuleEntity>
    ) {
        if (lotteries.isEmpty()) return
        val ids = lotteries.map { it.id }
        deleteLotteriesNotIn(ids)
        insertLotteries(lotteries)
        clearScheduleRules()
        insertScheduleRules(rules)
    }

    @Transaction
    suspend fun upsertSingleLotteryWithRules(
        lottery: LotteryEntity,
        rules: List<LotteryScheduleRuleEntity>
    ) {
        insertLottery(lottery)
        deleteScheduleRulesForLottery(lottery.id)
        if (rules.isNotEmpty()) {
            insertScheduleRules(rules)
        }
    }

    // ==================== AUDIT LOGS ====================

    @Query("SELECT * FROM audit_logs ORDER BY triggeredAtMillis DESC")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity): Long

    @Query(
        """
        UPDATE audit_logs 
        SET confirmedAtMillis = :confirmedAtMillis,
            responseSeconds = :responseSeconds,
            confirmedByEmail = :confirmedByEmail,
            confirmedByRole = :confirmedByRole
        WHERE id = :auditId
        """
    )
    suspend fun markAuditConfirmed(
        auditId: Long,
        confirmedAtMillis: Long,
        responseSeconds: Long,
        confirmedByEmail: String,
        confirmedByRole: String
    )

    @Query(
        """
        UPDATE audit_logs 
        SET whatsappStatus = :status, whatsappDetail = :detail 
        WHERE id = :auditId
        """
    )
    suspend fun updateAuditWhatsAppStatus(auditId: Long, status: String, detail: String)

    @Query(
        """
        UPDATE audit_logs 
        SET whatsappStatus = :status, whatsappDetail = :detail, targetContact = :targetContact
        WHERE id = :auditId
        """
    )
    suspend fun updateAuditDispatchResult(
        auditId: Long,
        status: String,
        detail: String,
        targetContact: String
    )

    @Query("SELECT * FROM audit_logs WHERE id = :auditId LIMIT 1")
    suspend fun getAuditById(auditId: Long): AuditLogEntity?

    @Query("SELECT * FROM audit_logs WHERE cloudDocId = :cloudDocId LIMIT 1")
    suspend fun getAuditByCloudDocId(cloudDocId: String): AuditLogEntity?

    @Query(
        """
        UPDATE audit_logs
        SET confirmedAtMillis = CASE WHEN :confirmedAtMillis IS NOT NULL THEN :confirmedAtMillis ELSE confirmedAtMillis END,
            responseSeconds = CASE WHEN :responseSeconds IS NOT NULL THEN :responseSeconds ELSE responseSeconds END,
            confirmedByEmail = CASE WHEN :confirmedByEmail != '' THEN :confirmedByEmail ELSE confirmedByEmail END,
            confirmedByRole = CASE WHEN :confirmedByRole != '' THEN :confirmedByRole ELSE confirmedByRole END,
            whatsappStatus = CASE WHEN :whatsappStatus != '' THEN :whatsappStatus ELSE whatsappStatus END,
            whatsappDetail = CASE WHEN :whatsappDetail != '' THEN :whatsappDetail ELSE whatsappDetail END,
            targetContact = CASE WHEN :targetContact != '' THEN :targetContact ELSE targetContact END
        WHERE id = :localId
        """
    )
    suspend fun mergeAuditCloudFields(
        localId: Long,
        confirmedAtMillis: Long?,
        responseSeconds: Long?,
        confirmedByEmail: String,
        confirmedByRole: String,
        whatsappStatus: String,
        whatsappDetail: String,
        targetContact: String
    )

    // ==================== WHATSAPP CONTACTS ====================

    @Query("SELECT * FROM whatsapp_contacts ORDER BY role ASC, name ASC")
    fun observeWhatsAppContacts(): Flow<List<com.example.data.model.WhatsAppContactEntity>>

    @Query("SELECT * FROM whatsapp_contacts WHERE isActive = 1 ORDER BY role ASC, name ASC")
    suspend fun getActiveWhatsAppContactsOnce(): List<com.example.data.model.WhatsAppContactEntity>

    @Query("SELECT COUNT(*) FROM whatsapp_contacts")
    suspend fun getWhatsAppContactCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWhatsAppContact(contact: com.example.data.model.WhatsAppContactEntity): Long

    @Query("UPDATE whatsapp_contacts SET isActive = :isActive WHERE id = :contactId")
    suspend fun setWhatsAppContactActive(contactId: Long, isActive: Boolean)

    @Query("DELETE FROM whatsapp_contacts WHERE id = :contactId")
    suspend fun deleteWhatsAppContact(contactId: Long)
}
