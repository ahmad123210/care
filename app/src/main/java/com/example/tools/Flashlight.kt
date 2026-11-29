package com.example.tools

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager

/** Torch on / off for the care panel (no camera permission is needed for the torch). */
object Flashlight {
    private var on = false

    fun isAvailable(context: Context): Boolean = cameraId(context) != null

    /** Toggles the torch and returns the new state, or null if the phone has no flash. */
    fun toggle(context: Context): Boolean? {
        val id = cameraId(context) ?: return null
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            on = !on
            cm.setTorchMode(id, on)
            on
        } catch (_: Exception) {
            on = false
            null
        }
    }

    private fun cameraId(context: Context): String? = try {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (_: Exception) {
        null
    }
}
