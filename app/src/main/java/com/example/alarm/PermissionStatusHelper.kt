package com.example.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

data class CriticalPermissionsStatus(
    val postNotificationsGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val fullScreenIntentGranted: Boolean,
    val overlayGranted: Boolean,
    val batteryOptimizationIgnored: Boolean
) {
    val totalCount: Int = 5
    val grantedCount: Int
        get() = listOf(
            postNotificationsGranted,
            exactAlarmGranted,
            fullScreenIntentGranted,
            overlayGranted,
            batteryOptimizationIgnored
        ).count { it }

    val missingCount: Int
        get() = totalCount - grantedCount

    val allGranted: Boolean
        get() = missingCount == 0
}

object PermissionStatusHelper {

    fun checkAll(context: Context): CriticalPermissionsStatus {
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val exactAlarmGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() == true
        } else {
            true
        }

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val fullScreenGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notificationManager?.canUseFullScreenIntent() == true
        } else {
            true
        }

        val overlayGranted = Settings.canDrawOverlays(context)

        val powerManager = context.getSystemService(PowerManager::class.java)
        val batteryIgnored = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true

        return CriticalPermissionsStatus(
            postNotificationsGranted = notifGranted,
            exactAlarmGranted = exactAlarmGranted,
            fullScreenIntentGranted = fullScreenGranted,
            overlayGranted = overlayGranted,
            batteryOptimizationIgnored = batteryIgnored
        )
    }

    fun exactAlarmSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            appDetailsIntent(context)
        }
    }

    fun fullScreenIntentSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            appDetailsIntent(context)
        }
    }

    fun overlaySettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun batteryOptimizationIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun appDetailsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        if (com.example.whatsapp.WhatsAppAutoSendService.isConnected) return true

        val expectedClassSimple = "WhatsAppAutoSendService"
        val appPkg = context.packageName

        // 1. Official Android AccessibilityManager check (reliable across Xiaomi/HyperOS, Samsung, Pixel)
        val am = context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        val enabledList = runCatching {
            am?.getEnabledAccessibilityServiceList(
                android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK
            )
        }.getOrNull()
        if (enabledList != null && enabledList.any { info ->
                val svcInfo = info.resolveInfo?.serviceInfo
                val id = info.id.orEmpty()
                (svcInfo != null &&
                    svcInfo.packageName.equals(appPkg, ignoreCase = true) &&
                    svcInfo.name.endsWith(expectedClassSimple)) ||
                    (id.contains(appPkg, ignoreCase = true) && id.contains(expectedClassSimple))
            }
        ) {
            return true
        }

        // 2. Fallback check against Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES using ComponentName
        val enabledServices = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull() ?: return false

        val fullClassName = com.example.whatsapp.WhatsAppAutoSendService::class.java.name
        return enabledServices.split(':').any { rawEntry ->
            val entry = rawEntry.trim()
            if (entry.isEmpty()) return@any false
            val component = android.content.ComponentName.unflattenFromString(entry)
            if (component != null) {
                component.packageName.equals(appPkg, ignoreCase = true) &&
                    (component.className.equals(fullClassName, ignoreCase = true) ||
                        component.className.endsWith(".$expectedClassSimple") ||
                        component.className.endsWith(expectedClassSimple))
            } else {
                entry.contains(appPkg, ignoreCase = true) && entry.contains(expectedClassSimple)
            }
        }
    }

    fun accessibilitySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun canWriteSettings(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
        } else {
            true
        }
    }

    fun writeSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            appDetailsIntent(context)
        }
    }

    fun notificationSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            appDetailsIntent(context)
        }
    }
}
