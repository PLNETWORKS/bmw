package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.example.data.model.WhatsAppPackagePreference
import java.net.URLEncoder

/**
 * Resolves installed WhatsApp packages (Messenger vs Business) and opens
 * direct pre-filled chat Intents (Mode 3 fallback: wa.me / api.whatsapp.com).
 */
object WhatsAppDirectHelper {

    fun sanitizePhoneDigits(rawPhone: String): String {
        return rawPhone.filter { it.isDigit() }
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun resolveTargetPackage(
        context: Context,
        preference: WhatsAppPackagePreference
    ): String? {
        return when (preference) {
            WhatsAppPackagePreference.WHATSAPP_MESSENGER -> "com.whatsapp"
            WhatsAppPackagePreference.WHATSAPP_BUSINESS -> "com.whatsapp.w4b"
            WhatsAppPackagePreference.AUTO_DETECT -> {
                when {
                    isPackageInstalled(context, "com.whatsapp") -> "com.whatsapp"
                    isPackageInstalled(context, "com.whatsapp.w4b") -> "com.whatsapp.w4b"
                    else -> null
                }
            }
        }
    }

    fun openWhatsAppMessage(
        context: Context,
        phoneInternational: String,
        message: String,
        packagePreference: WhatsAppPackagePreference = WhatsAppPackagePreference.AUTO_DETECT
    ): Boolean {
        val digits = sanitizePhoneDigits(phoneInternational)
        val encodedText = URLEncoder.encode(message, "UTF-8")
        val uriString = if (digits.isNotEmpty()) {
            "https://api.whatsapp.com/send?phone=$digits&text=$encodedText"
        } else {
            "https://wa.me/?text=$encodedText"
        }

        val resolvedPkg = resolveTargetPackage(context, packagePreference)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!resolvedPkg.isNullOrBlank()) {
                setPackage(resolvedPkg)
            }
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            // Fallback without forced package if chosen package is absent
            try {
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
