package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AuditLogEntity
import com.example.data.model.LotteryEntity
import com.example.data.model.LotteryScheduleRuleEntity
import com.example.data.model.WhatsAppContactEntity

@Database(
    entities = [
        LotteryEntity::class,
        LotteryScheduleRuleEntity::class,
        AuditLogEntity::class,
        WhatsAppContactEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AlertaCierresDatabase : RoomDatabase() {
    abstract fun lotteryDao(): LotteryDao

    companion object {
        @Volatile
        private var INSTANCE: AlertaCierresDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `whatsapp_contacts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `audit_logs` ADD COLUMN `targetContact` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `audit_logs` ADD COLUMN `isEscalation` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `audit_logs` ADD COLUMN `soundEnabled` INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE `audit_logs` ADD COLUMN `lightingMode` TEXT NOT NULL DEFAULT 'MAX_SCREEN_LED_STROBE'"
                )
                db.execSQL(
                    "ALTER TABLE `audit_logs` ADD COLUMN `vibrationEnabled` INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE `audit_logs` ADD COLUMN `policyMatched` TEXT NOT NULL DEFAULT 'ALWAYS_SOUND'"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `lotteries` ADD COLUMN `consortium` TEXT NOT NULL DEFAULT 'República Dominicana'"
                )
                db.execSQL(
                    "ALTER TABLE `lotteries` ADD COLUMN `leadAlertMinutes` INTEGER NOT NULL DEFAULT 2"
                )
                db.execSQL(
                    "ALTER TABLE `lotteries` ADD COLUMN `soundPolicyOverride` TEXT NOT NULL DEFAULT 'GLOBAL'"
                )
                db.execSQL(
                    "ALTER TABLE `lotteries` ADD COLUMN `escalationOverrideSeconds` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `audit_logs` ADD COLUMN `cloudDocId` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `audit_logs` ADD COLUMN `confirmedByEmail` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `audit_logs` ADD COLUMN `confirmedByRole` TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        fun getInstance(context: Context): AlertaCierresDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlertaCierresDatabase::class.java,
                    "alerta_cierres_enterprise.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
