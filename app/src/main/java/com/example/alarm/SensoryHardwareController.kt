package com.example.alarm

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Safely manages sensory hardware outputs during a critical alert:
 * 1) System-level max screen brightness when Settings.System.canWrite() is granted,
 *    storing and restoring the exact original brightness & mode upon confirmation.
 * 2) Continuous camera flash/torch LED pulse backup via CameraManager (wrapped in try/catch
 *    so emulators and devices without physical flash/RGB LED never crash).
 */
class SensoryHardwareController(private val context: Context) {

    private var savedBrightnessMode: Int? = null
    private var savedBrightnessValue: Int? = null
    private var systemBrightnessModified: Boolean = false

    private var torchJob: Job? = null
    private var activeTorchCameraId: String? = null

    fun activateMaximumLighting(
        scope: CoroutineScope,
        torchPulseEnabled: Boolean
    ) {
        applyMaxSystemBrightnessIfPermitted()
        if (torchPulseEnabled) {
            startTorchPulse(scope)
        } else {
            stopTorchPulse()
        }
    }

    fun deactivateAndRestore() {
        stopTorchPulse()
        restoreSystemBrightnessIfModified()
    }

    private fun applyMaxSystemBrightnessIfPermitted() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val canWrite = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
            if (!canWrite) return
        }
        try {
            val resolver = context.contentResolver
            if (!systemBrightnessModified) {
                savedBrightnessMode = runCatching {
                    Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
                }.getOrNull()
                savedBrightnessValue = runCatching {
                    Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS)
                }.getOrNull()
            }
            Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 255)
            systemBrightnessModified = true
        } catch (ex: Throwable) {
            Log.w(TAG, "Unable to set system brightness (falling back to Window brightness)", ex)
        }
    }

    private fun restoreSystemBrightnessIfModified() {
        if (!systemBrightnessModified) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val canWrite = runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
            if (!canWrite) {
                systemBrightnessModified = false
                return
            }
        }
        try {
            val resolver = context.contentResolver
            savedBrightnessValue?.let { prevVal ->
                Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, prevVal)
            }
            savedBrightnessMode?.let { prevMode ->
                Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, prevMode)
            }
        } catch (ex: Throwable) {
            Log.w(TAG, "Unable to restore original system brightness", ex)
        } finally {
            systemBrightnessModified = false
            savedBrightnessMode = null
            savedBrightnessValue = null
        }
    }

    private fun startTorchPulse(scope: CoroutineScope) {
        stopTorchPulse()
        val cameraManager = runCatching {
            context.getSystemService(CameraManager::class.java)
        }.getOrNull() ?: return

        val cameraId = findFlashCapableCameraId(cameraManager) ?: return
        activeTorchCameraId = cameraId

        torchJob = scope.launch {
            var torchOn = false
            try {
                while (isActive) {
                    torchOn = !torchOn
                    val ok = runCatching {
                        cameraManager.setTorchMode(cameraId, torchOn)
                        true
                    }.getOrElse { ex ->
                        Log.w(TAG, "Torch pulse unavailable on device: ${ex.message}")
                        false
                    }
                    if (!ok) break
                    delay(if (torchOn) 340L else 280L)
                }
            } finally {
                runCatching { cameraManager.setTorchMode(cameraId, false) }
            }
        }
    }

    private fun stopTorchPulse() {
        torchJob?.cancel()
        torchJob = null
        val camId = activeTorchCameraId
        activeTorchCameraId = null
        if (camId != null) {
            runCatching {
                context.getSystemService(CameraManager::class.java)?.setTorchMode(camId, false)
            }
        }
    }

    private fun findFlashCapableCameraId(cameraManager: CameraManager): String? {
        return try {
            val ids = cameraManager.cameraIdList
            // Prefer back-facing camera with flash, fallback to any flash-capable camera
            ids.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: ids.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (ex: Throwable) {
            Log.w(TAG, "Unable to inspect camera flash hardware", ex)
            null
        }
    }

    companion object {
        private const val TAG = "SensoryHardwareCtrl"
    }
}
