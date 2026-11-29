package com.example

import com.example.data.model.CareActiveRequest
import com.example.data.model.CareDevice
import com.example.wear.WearBridge
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WearBridgeTest {

    @Test
    fun `payload lists devices and flags urgent ones`() {
        val calm = CareDevice(deviceId = "a", name = "Grandpa", batteryLevel = 80, isOnline = true)
        val sos = CareDevice(
            deviceId = "b", name = "Baby", batteryLevel = 40, isOnline = false,
            activeRequest = CareActiveRequest(type = "SOS", isResolved = false)
        )
        val json = JSONObject(WearBridge.payload(listOf(calm, sos), "SOS!"))
        assertEquals("SOS!", json.getString("alert"))
        val devices = json.getJSONArray("devices")
        assertEquals(2, devices.length())
        assertEquals("Grandpa", devices.getJSONObject(0).getString("name"))
        assertEquals(80, devices.getJSONObject(0).getInt("battery"))
        assertFalse(devices.getJSONObject(0).getBoolean("alert"))
        assertTrue(devices.getJSONObject(1).getBoolean("alert"))
        assertFalse(devices.getJSONObject(1).getBoolean("online"))
    }
}
