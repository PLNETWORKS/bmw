package com.example.data.firebase

import android.content.Context
import com.example.data.model.AuditLogEntity
import com.example.data.model.DayOfWeekUtil
import com.example.data.model.LotteryEntity
import com.example.data.model.LotteryScheduleRuleEntity
import com.example.data.seed.OfficialLotteryCatalog
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class FirestoreCatalogAndAuditRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(NamedFirestoreProvider.getInstance(context))

    private fun requireSignedInUser(): Pair<String, String> {
        val user = auth.currentUser
            ?: throw IllegalStateException("Usuario no autenticado con Google.")
        val email = EmailValidation.normalize(user.email ?: "")
        return user.uid to email
    }

    // ==================== LOTTERIES SYNC & CRUD ====================

    /**
     * Uploads the 86 official lotteries to Firestore `lotteries` if the collection is empty.
     * Safe to invoke by Superusuario on first startup.
     */
    suspend fun seedOfficialCatalogToCloudIfEmpty(): Result<Int> {
        val path = "lotteries"
        return try {
            val (_, actorEmail) = requireSignedInUser()
            val existing = db.collection("lotteries").limit(1).get().await()
            if (!existing.isEmpty) {
                return Result.success(0)
            }

            val specs = OfficialLotteryCatalog.ACTIVE_LOTTERIES
            var uploaded = 0
            // Commit in chunks of 40 (well under Firestore 500-op batch limit)
            specs.chunked(40).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { spec ->
                    val primarySchedule = spec.schedules.first()
                    val allDays = spec.schedules.flatMap { it.days }.distinct().sorted()
                    val dayScheduleMaps = spec.schedules.flatMap { s ->
                        s.days.map { day ->
                            mapOf(
                                "dayOfWeek" to day,
                                "closeHour" to s.closeHour,
                                "closeMinute" to s.closeMinute,
                                "leadAlertMinutes" to 2,
                                "precierreMinutes" to s.precierreMinutes
                            )
                        }
                    }
                    val docRef = db.collection("lotteries").document(spec.id.toString())
                    batch.set(
                        docRef,
                        mapOf(
                            "numericId" to spec.id,
                            "name" to spec.name.take(120),
                            "initials" to spec.initials.take(40),
                            "consortium" to inferConsortium(spec.name),
                            "category" to spec.category.name,
                            "operatingDaysLabel" to spec.operatingDaysLabel.take(160),
                            "activeDays" to allDays,
                            "closeHour" to primarySchedule.closeHour,
                            "closeMinute" to primarySchedule.closeMinute,
                            "leadAlertMinutes" to 2,
                            "precierreMinutes" to primarySchedule.precierreMinutes,
                            "enabled" to true,
                            "soundPolicyOverride" to LotterySoundOverride.GLOBAL.name,
                            "escalationOverrideSeconds" to 0,
                            "daySchedules" to dayScheduleMaps,
                            "updatedByEmail" to actorEmail,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    uploaded++
                }
                batch.commit().await()
            }
            Result.success(uploaded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeCloudLotteries(): Flow<List<FirestoreLotteryRecord>> = flow {
        val (uid, _) = requireSignedInUser()
        val path = "lotteries"
        emitAll(
            db.collection("lotteries")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreLotteryRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveLottery(
        draft: LotteryCrudDraft,
        existingNumericId: Int?,
        nextAvailableNumericId: Int
    ): Result<Int> {
        val targetId = existingNumericId ?: nextAvailableNumericId.coerceAtLeast(1)
        val path = "lotteries/$targetId"
        return try {
            val (_, actorEmail) = requireSignedInUser()
            val cleanName = draft.name.trim().take(120)
            val cleanInitials = draft.initials.trim().take(40)
            val cleanConsortium = draft.consortium.trim().ifEmpty { "República Dominicana" }.take(80)
            val cleanDays = draft.activeDays.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }
                .distinct()
                .sorted()
            require(cleanName.isNotEmpty()) { "El nombre del sorteo es obligatorio." }
            require(cleanInitials.isNotEmpty()) { "El código/abreviatura es obligatorio." }
            require(cleanDays.isNotEmpty()) { "Selecciona al menos un día de operación." }

            val closeHour = draft.closeHour.coerceIn(0, 23)
            val closeMinute = draft.closeMinute.coerceIn(0, 59)
            val leadMin = draft.leadAlertMinutes.coerceIn(1, 30)
            val precierre = draft.precierreMinutes.coerceIn(0.0, 120.0)
            val escalationSec = if (draft.escalationOverrideSeconds <= 0) {
                0
            } else {
                draft.escalationOverrideSeconds.coerceIn(30, 300)
            }
            val daysLabel = buildOperatingDaysLabel(cleanDays, closeHour, closeMinute)
            val dayScheduleMaps = cleanDays.map { day ->
                mapOf(
                    "dayOfWeek" to day,
                    "closeHour" to closeHour,
                    "closeMinute" to closeMinute,
                    "leadAlertMinutes" to leadMin,
                    "precierreMinutes" to precierre
                )
            }

            val docRef = db.collection("lotteries").document(targetId.toString())
            val exists = if (existingNumericId != null) docRef.get().await().exists() else false
            if (exists) {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "initials" to cleanInitials,
                        "consortium" to cleanConsortium,
                        "category" to draft.category.name,
                        "operatingDaysLabel" to daysLabel,
                        "activeDays" to cleanDays,
                        "closeHour" to closeHour,
                        "closeMinute" to closeMinute,
                        "leadAlertMinutes" to leadMin,
                        "precierreMinutes" to precierre,
                        "enabled" to draft.enabled,
                        "soundPolicyOverride" to draft.soundPolicyOverride.name,
                        "escalationOverrideSeconds" to escalationSec,
                        "daySchedules" to dayScheduleMaps,
                        "updatedByEmail" to actorEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "numericId" to targetId,
                        "name" to cleanName,
                        "initials" to cleanInitials,
                        "consortium" to cleanConsortium,
                        "category" to draft.category.name,
                        "operatingDaysLabel" to daysLabel,
                        "activeDays" to cleanDays,
                        "closeHour" to closeHour,
                        "closeMinute" to closeMinute,
                        "leadAlertMinutes" to leadMin,
                        "precierreMinutes" to precierre,
                        "enabled" to draft.enabled,
                        "soundPolicyOverride" to draft.soundPolicyOverride.name,
                        "escalationOverrideSeconds" to escalationSec,
                        "daySchedules" to dayScheduleMaps,
                        "updatedByEmail" to actorEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingNumericId != null) OperationType.UPDATE else OperationType.CREATE,
                path
            )
            Result.failure(e)
        }
    }

    suspend fun setCloudLotteryEnabled(numericId: Int, enabled: Boolean): Result<Unit> {
        val path = "lotteries/$numericId"
        return try {
            val (_, actorEmail) = requireSignedInUser()
            db.collection("lotteries").document(numericId.toString())
                .update(
                    mapOf(
                        "enabled" to enabled,
                        "updatedByEmail" to actorEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudLottery(numericId: Int): Result<Unit> {
        val path = "lotteries/$numericId"
        return try {
            requireSignedInUser()
            db.collection("lotteries").document(numericId.toString()).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== CLOUD AUDIT LOGS ====================

    fun observeCloudAuditLogs(role: AppUserRole): Flow<List<FirestoreAuditRecord>> = flow {
        val (uid, _) = requireSignedInUser()
        val path = "audit_logs"
        val query: Query = if (role == AppUserRole.SUPERUSER || role == AppUserRole.SUPERVISOR) {
            db.collection("audit_logs")
                .orderBy("triggeredAtMillis", Query.Direction.DESCENDING)
                .limit(200)
        } else {
            db.collection("audit_logs")
                .whereEqualTo("userId", uid)
                .limit(100)
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreAuditRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.triggeredAtMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun uploadAuditTriggered(auditDocId: String, log: AuditLogEntity): Result<Unit> {
        val path = "audit_logs/$auditDocId"
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sin sesión"))
            val docRef = db.collection("audit_logs").document(auditDocId)
            docRef.set(
                mapOf(
                    "userId" to user.uid,
                    "blockKey" to log.blockKey.take(80),
                    "alertTimeLabel" to log.alertTimeLabel.take(40),
                    "closeTimeLabel" to log.closeTimeLabel.take(40),
                    "lotteriesSummary" to log.lotteriesSummary.take(2000).ifBlank { "Bloque" },
                    "lotteryCount" to log.lotteryCount.coerceIn(1, 200),
                    "triggeredAtMillis" to log.triggeredAtMillis.coerceAtLeast(1L),
                    "confirmedAtMillis" to (log.confirmedAtMillis ?: 0L),
                    "responseSeconds" to (log.responseSeconds ?: -1L),
                    "confirmedByEmail" to log.confirmedByEmail.take(128),
                    "confirmedByRole" to log.confirmedByRole.take(32),
                    "whatsappMode" to log.whatsappMode.take(40).ifBlank { "ACCESSIBILITY" },
                    "whatsappStatus" to log.whatsappStatus.take(40).ifBlank { "PENDIENTE" },
                    "whatsappDetail" to log.whatsappDetail.take(500),
                    "targetContact" to log.targetContact.take(300),
                    "escalation" to log.isEscalation,
                    "simulation" to log.isSimulation,
                    "soundEnabled" to log.soundEnabled,
                    "lightingMode" to log.lightingMode.take(60).ifBlank { "MAX_SCREEN_LED_STROBE" },
                    "vibrationEnabled" to log.vibrationEnabled,
                    "policyMatched" to log.policyMatched.take(60).ifBlank { "ALWAYS_SOUND" },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadAuditConfirmed(
        auditDocId: String,
        confirmedAtMillis: Long,
        responseSeconds: Long,
        confirmedByEmail: String,
        confirmedByRole: String
    ): Result<Unit> {
        val path = "audit_logs/$auditDocId"
        return try {
            requireSignedInUser()
            val cleanRole = AppUserRole.entries.firstOrNull {
                it.name.equals(confirmedByRole, ignoreCase = true)
            }?.name ?: AppUserRole.OPERADOR.name
            db.collection("audit_logs").document(auditDocId)
                .update(
                    mapOf(
                        "confirmedAtMillis" to confirmedAtMillis.coerceAtLeast(1L),
                        "responseSeconds" to responseSeconds.coerceAtLeast(0L),
                        "confirmedByEmail" to EmailValidation.normalize(confirmedByEmail).take(128),
                        "confirmedByRole" to cleanRole,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadAuditDispatchResult(
        auditDocId: String,
        status: String,
        detail: String,
        targetContact: String
    ): Result<Unit> {
        val path = "audit_logs/$auditDocId"
        return try {
            requireSignedInUser()
            db.collection("audit_logs").document(auditDocId)
                .update(
                    mapOf(
                        "whatsappStatus" to status.take(40).ifBlank { "PENDIENTE" },
                        "whatsappDetail" to detail.take(500),
                        "targetContact" to targetContact.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun buildAuditDocId(triggeredAtMillis: Long, blockKey: String): String {
            val safeKey = blockKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
            return "audit_${triggeredAtMillis}_$safeKey"
        }

        fun inferConsortium(name: String): String {
            val upper = name.uppercase()
            return when {
                upper.startsWith("AG ") -> "Anguila"
                upper.contains("HAITI") || upper.startsWith("HT") -> "Haití"
                upper.startsWith("FL ") || upper.startsWith("NY ") || upper.startsWith("GA ") -> "Estados Unidos"
                upper.contains("PRIMERA") -> "La Primera (RD)"
                upper.contains("LEIDSA") -> "LEIDSA (RD)"
                upper.contains("NACIONAL") || upper.contains("GANAMAS") -> "Lotería Nacional (RD)"
                upper.contains("REAL") -> "Lotería Real (RD)"
                upper.contains("LOTEKA") -> "Loteka (RD)"
                upper.contains("SUERTE") -> "La Suerte (RD)"
                upper.startsWith("KL ") -> "King Lottery"
                else -> "República Dominicana"
            }
        }

        fun buildOperatingDaysLabel(days: List<Int>, closeHour: Int, closeMinute: Int): String {
            val timeStr = DayOfWeekUtil.format12h(closeHour, closeMinute)
            val sorted = days.distinct().sorted()
            val prefix = when {
                sorted.size == 7 -> "Todos los días"
                sorted == DayOfWeekUtil.MON_TO_SAT -> "Lun–Sáb"
                else -> sorted.joinToString(", ") { DayOfWeekUtil.shortName(it) }
            }
            return "$prefix · $timeStr"
        }

        fun mapCloudLotteriesToRoom(
            cloudRecords: List<FirestoreLotteryRecord>
        ): Pair<List<LotteryEntity>, List<LotteryScheduleRuleEntity>> {
            val entities = mutableListOf<LotteryEntity>()
            val rules = mutableListOf<LotteryScheduleRuleEntity>()

            for (rec in cloudRecords) {
                val id = rec.numericId.toInt().takeIf { it > 0 }
                    ?: rec.docId.toIntOrNull()
                    ?: continue
                val leadMin = rec.leadAlertMinutes.toInt().coerceIn(1, 30)
                entities += LotteryEntity(
                    id = id,
                    name = rec.name,
                    initials = rec.initials,
                    category = rec.category,
                    operatingDaysLabel = rec.operatingDaysLabel,
                    isEnabled = rec.enabled,
                    consortium = rec.consortium.ifBlank { inferConsortium(rec.name) },
                    leadAlertMinutes = leadMin,
                    soundPolicyOverride = LotterySoundOverride.fromRaw(rec.soundPolicyOverride).name,
                    escalationOverrideSeconds = rec.escalationOverrideSeconds.toInt().coerceIn(0, 300)
                )

                if (rec.daySchedules.isNotEmpty()) {
                    for (entry in rec.daySchedules) {
                        val day = (entry["dayOfWeek"] as? Number)?.toInt() ?: continue
                        if (day !in Calendar.SUNDAY..Calendar.SATURDAY) continue
                        val cHour = ((entry["closeHour"] as? Number)?.toInt() ?: rec.closeHour.toInt()).coerceIn(0, 23)
                        val cMin = ((entry["closeMinute"] as? Number)?.toInt() ?: rec.closeMinute.toInt()).coerceIn(0, 59)
                        val entryLead = ((entry["leadAlertMinutes"] as? Number)?.toInt() ?: leadMin).coerceIn(1, 30)
                        val prec = (entry["precierreMinutes"] as? Number)?.toDouble() ?: rec.precierreMinutes
                        val (aHour, aMin) = DayOfWeekUtil.computeAlertTime(cHour, cMin, entryLead)
                        rules += LotteryScheduleRuleEntity(
                            lotteryId = id,
                            dayOfWeek = day,
                            closeHour = cHour,
                            closeMinute = cMin,
                            alertHour = aHour,
                            alertMinute = aMin,
                            precierreMinutes = prec
                        )
                    }
                } else {
                    val cHour = rec.closeHour.toInt().coerceIn(0, 23)
                    val cMin = rec.closeMinute.toInt().coerceIn(0, 59)
                    val (aHour, aMin) = DayOfWeekUtil.computeAlertTime(cHour, cMin, leadMin)
                    val days = rec.activeDays.map { it.toInt() }.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }
                        .ifEmpty { DayOfWeekUtil.ALL_DAYS }
                    for (day in days) {
                        rules += LotteryScheduleRuleEntity(
                            lotteryId = id,
                            dayOfWeek = day,
                            closeHour = cHour,
                            closeMinute = cMin,
                            alertHour = aHour,
                            alertMinute = aMin,
                            precierreMinutes = rec.precierreMinutes
                        )
                    }
                }
            }
            return entities to rules
        }
    }
}
