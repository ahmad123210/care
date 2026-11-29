package com.example.wear

import android.content.Context
import android.util.Log
import com.example.data.model.CareDevice
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import org.json.JSONArray
import org.json.JSONObject

/**
 * Sends a small status summary to a paired Wear OS watch (caregiver phones only).
 * Must match WearPaths in the :wear module.
 */
object WearBridge {
    const val PATH_STATUS = "/care/status"
    const val PATH_SOS = "/care/sos"
    const val PATH_SOS_RESULT = "/care/sos/result"
    private const val KEY_JSON = "json"

    @Volatile private var lastPayload: String? = null

    fun payload(devices: List<CareDevice>, alertText: String?): String {
        val arr = JSONArray()
        devices.forEach { d ->
            arr.put(
                JSONObject()
                    .put("name", d.effectiveDisplayName)
                    .put("online", d.isOnline)
                    .put("battery", d.batteryLevel)
                    .put("hr", d.health?.heartRateBpm ?: 0)
                    .put(
                        "alert",
                        d.isFallDetected || d.isOutsideGeofence ||
                            (d.activeRequest?.type == "SOS" && d.activeRequest.isResolved == false) ||
                            d.health?.needsAttention == true
                    )
            )
        }
        return JSONObject().put("alert", alertText.orEmpty()).put("devices", arr).toString()
    }

    /** Only sends when something changed; the Data Layer syncs it to the watch. */
    fun publishStatus(context: Context, devices: List<CareDevice>, alertText: String?) {
        val json = payload(devices, alertText)
        if (json == lastPayload) return
        lastPayload = json
        try {
            val request = PutDataMapRequest.create(PATH_STATUS).apply {
                dataMap.putString(KEY_JSON, json)
            }.asPutDataRequest()
            if (!alertText.isNullOrBlank()) request.setUrgent()
            Wearable.getDataClient(context.applicationContext).putDataItem(request)
                .addOnFailureListener { Log.d(TAG, "No watch: ${it.message}") }
        } catch (e: Exception) {
            // Phones without Wear OS support: nothing to do.
            Log.d(TAG, "Wear API unavailable: ${e.message}")
        }
    }

    private const val TAG = "WearBridge"
}
