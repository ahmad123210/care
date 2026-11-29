package com.example.wear

import org.json.JSONObject

/** Must match WearBridge in the phone app. */
object WearPaths {
    const val STATUS = "/care/status"
    const val SOS = "/care/sos"
    const val SOS_RESULT = "/care/sos/result"
    const val KEY_JSON = "json"
}

data class WatchDevice(
    val name: String,
    val online: Boolean,
    val battery: Int,
    val heartRate: Int,
    val alert: Boolean
)

data class WatchStatus(val alert: String, val devices: List<WatchDevice>) {
    companion object {
        fun parse(json: String?): WatchStatus? {
            if (json.isNullOrBlank()) return null
            return try {
                val o = JSONObject(json)
                val arr = o.optJSONArray("devices")
                val devices = (0 until (arr?.length() ?: 0)).map { i ->
                    val d = arr!!.getJSONObject(i)
                    WatchDevice(
                        name = d.optString("name"),
                        online = d.optBoolean("online"),
                        battery = d.optInt("battery"),
                        heartRate = d.optInt("hr"),
                        alert = d.optBoolean("alert")
                    )
                }
                WatchStatus(o.optString("alert"), devices)
            } catch (_: Exception) {
                null
            }
        }
    }
}
