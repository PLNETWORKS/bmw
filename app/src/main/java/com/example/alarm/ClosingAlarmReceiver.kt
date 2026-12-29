package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log

/**
 * BroadcastReceiver invoked by AlarmManager at exact second :00 of (Hora_Cierre - 2 min).
 * Acquires a brief CPU WakeLock and hands off immediately to CriticalAlarmService.
 */
class ClosingAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TRIGGER_CLOSING_ALARM) return

        val powerManager = context.getSystemService(PowerManager::class.java)
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "AlertaCierres::ClosingAlarmWakeLock"
        )
        runCatching { wakeLock?.acquire(15_000L) }

        try {
            val blockKey = intent.getStringExtra(AlarmScheduler.EXTRA_BLOCK_KEY) ?: "ALARM"
            val alertTime24 = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_TIME_24) ?: "--:--"
            val closeTime24 = intent.getStringExtra(AlarmScheduler.EXTRA_CLOSE_TIME_24) ?: "--:--"
            val alertTime12 = intent.getStringExtra(AlarmScheduler.EXTRA_ALERT_TIME_12) ?: "--:--"
            val closeTime12 = intent.getStringExtra(AlarmScheduler.EXTRA_CLOSE_TIME_12) ?: "--:--"
            val closeTargetMillis = intent.getLongExtra(
                AlarmScheduler.EXTRA_CLOSE_TARGET_MILLIS,
                System.currentTimeMillis() + 120_000L
            )
            val lotteries = intent.getStringArrayExtra(AlarmScheduler.EXTRA_LOTTERIES)?.toList()
                ?: emptyList()
            val isSimulation = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SIMULATION, false)
            val soundPolicyOverride = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_POLICY_OVERRIDE) ?: "GLOBAL"
            val escalationOverrideSeconds = intent.getIntExtra(AlarmScheduler.EXTRA_ESCALATION_OVERRIDE_SECONDS, 0)

            Log.i(TAG, "Alarm triggered for block $blockKey (${lotteries.size} lotteries)")

            CriticalAlarmService.startCriticalAlert(
                context = context.applicationContext,
                blockKey = blockKey,
                alertTime24 = alertTime24,
                closeTime24 = closeTime24,
                alertTime12 = alertTime12,
                closeTime12 = closeTime12,
                closeTargetMillis = closeTargetMillis,
                lotteries = lotteries,
                isSimulation = isSimulation,
                soundPolicyOverride = soundPolicyOverride,
                escalationOverrideSeconds = escalationOverrideSeconds
            )
        } finally {
            runCatching {
                if (wakeLock?.isHeld == true) wakeLock.release()
            }
        }
    }

    companion object {
        private const val TAG = "ClosingAlarmReceiver"
        const val ACTION_TRIGGER_CLOSING_ALARM = "com.example.action.TRIGGER_CLOSING_ALARM"
    }
}
