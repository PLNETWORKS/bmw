package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.local.PreferencesRepository
import com.example.data.model.ScheduledAlarmInstance
import com.example.data.repository.LotteryRepository

/**
 * Schedules exact Doze-immune alarms using AlarmManager.setExactAndAllowWhileIdle()
 * firing at exact second :00 of (Hora_Cierre - 2 minutes).
 */
class AlarmScheduler(
    private val context: Context,
    private val repository: LotteryRepository,
    private val preferencesRepository: PreferencesRepository
) {
    private val alarmManager: AlarmManager? =
        context.getSystemService(AlarmManager::class.java)

    suspend fun scheduleNextAlarm(nowMillis: Long = System.currentTimeMillis()): ScheduledAlarmInstance? {
        val config = preferencesRepository.getConfigOnce()
        if (!config.engineEnabled) {
            cancelScheduledAlarm()
            return null
        }

        val nextInstance = repository.findNextScheduledAlarm(nowMillis)
        if (nextInstance == null) {
            cancelScheduledAlarm()
            return null
        }

        val block = nextInstance.block
        val alertableLotteries = block.principalLotteries
        val intent = Intent(context, ClosingAlarmReceiver::class.java).apply {
            action = ClosingAlarmReceiver.ACTION_TRIGGER_CLOSING_ALARM
            putExtra(EXTRA_BLOCK_KEY, block.blockKey)
            putExtra(EXTRA_ALERT_TIME_24, block.alertTime24h)
            putExtra(EXTRA_CLOSE_TIME_24, block.closeTime24h)
            putExtra(EXTRA_ALERT_TIME_12, block.alertTime12h)
            putExtra(EXTRA_CLOSE_TIME_12, block.closeTime12h)
            putExtra(EXTRA_CLOSE_TARGET_MILLIS, nextInstance.closeTargetMillis)
            putExtra(
                EXTRA_LOTTERIES,
                alertableLotteries.map { it.formattedWithInitials() }.toTypedArray()
            )
            putExtra(EXTRA_IS_SIMULATION, false)
            putExtra(EXTRA_SOUND_POLICY_OVERRIDE, block.soundPolicyOverride)
            putExtra(EXTRA_ESCALATION_OVERRIDE_SECONDS, block.escalationOverrideSeconds)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_NEXT_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val am = alarmManager ?: return nextInstance

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                am.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextInstance.alertTriggerMillis,
                    pendingIntent
                )
                Log.i(
                    TAG,
                    "Scheduled exact alarm for ${block.alertTime12h} (closes ${block.closeTime12h}) with ${alertableLotteries.size} principal lotteries"
                )
            } else {
                // Graceful fallback if user hasn't granted exact alarm permission yet
                am.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextInstance.alertTriggerMillis,
                    pendingIntent
                )
                Log.w(TAG, "Exact alarm permission missing; fell back to setAndAllowWhileIdle")
            }
        } catch (se: SecurityException) {
            Log.e(TAG, "SecurityException scheduling exact alarm", se)
        }

        return nextInstance
    }

    fun cancelScheduledAlarm() {
        val intent = Intent(context, ClosingAlarmReceiver::class.java).apply {
            action = ClosingAlarmReceiver.ACTION_TRIGGER_CLOSING_ALARM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_NEXT_ALARM,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager?.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    companion object {
        private const val TAG = "AlarmScheduler"
        private const val REQUEST_CODE_NEXT_ALARM = 4201

        const val EXTRA_BLOCK_KEY = "extra_block_key"
        const val EXTRA_ALERT_TIME_24 = "extra_alert_time_24"
        const val EXTRA_CLOSE_TIME_24 = "extra_close_time_24"
        const val EXTRA_ALERT_TIME_12 = "extra_alert_time_12"
        const val EXTRA_CLOSE_TIME_12 = "extra_close_time_12"
        const val EXTRA_CLOSE_TARGET_MILLIS = "extra_close_target_millis"
        const val EXTRA_LOTTERIES = "extra_lotteries"
        const val EXTRA_IS_SIMULATION = "extra_is_simulation"
        const val EXTRA_AUDIT_ID = "extra_audit_id"
        const val EXTRA_SOUND_POLICY_OVERRIDE = "extra_sound_policy_override"
        const val EXTRA_ESCALATION_OVERRIDE_SECONDS = "extra_escalation_override_seconds"
    }
}
