package com.example.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Watch screen: status of the phones a caregiver follows (relayed by their phone),
 * and an SOS button that asks the paired care phone to send an urgent call.
 */
class WearMainActivity : ComponentActivity(), DataClient.OnDataChangedListener, MessageClient.OnMessageReceivedListener {

    private var status by mutableStateOf<WatchStatus?>(null)
    private var sosState by mutableStateOf(SosState.IDLE)

    enum class SosState { IDLE, CONFIRM, SENDING, SENT, FAILED, NO_PHONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WatchApp() }
        lifecycleScope.launch { loadStatus() }
    }

    override fun onResume() {
        super.onResume()
        Wearable.getDataClient(this).addListener(this)
        Wearable.getMessageClient(this).addListener(this)
    }

    override fun onPause() {
        super.onPause()
        Wearable.getDataClient(this).removeListener(this)
        Wearable.getMessageClient(this).removeListener(this)
    }

    private suspend fun loadStatus() {
        try {
            val items = Wearable.getDataClient(this).dataItems.await()
            items.firstOrNull { it.uri.path == WearPaths.STATUS }?.let {
                status = WatchStatus.parse(DataMapItem.fromDataItem(it).dataMap.getString(WearPaths.KEY_JSON))
            }
            items.release()
        } catch (_: Exception) {
            // No phone connection yet; the listener fills the screen when data arrives.
        }
    }

    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { e ->
            if (e.type == DataEvent.TYPE_CHANGED && e.dataItem.uri.path == WearPaths.STATUS) {
                status = WatchStatus.parse(DataMapItem.fromDataItem(e.dataItem).dataMap.getString(WearPaths.KEY_JSON))
            }
        }
    }

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path == WearPaths.SOS_RESULT) {
            sosState = if (event.data.decodeToString() == "1") SosState.SENT else SosState.FAILED
            resetSosLater()
        }
    }

    private fun onSosTap() {
        when (sosState) {
            SosState.IDLE, SosState.SENT, SosState.FAILED, SosState.NO_PHONE -> {
                sosState = SosState.CONFIRM
                lifecycleScope.launch {
                    delay(4_000)
                    if (sosState == SosState.CONFIRM) sosState = SosState.IDLE
                }
            }
            SosState.CONFIRM -> sendSos()
            SosState.SENDING -> Unit
        }
    }

    private fun sendSos() {
        sosState = SosState.SENDING
        lifecycleScope.launch {
            try {
                val nodes = Wearable.getNodeClient(this@WearMainActivity).connectedNodes.await()
                if (nodes.isEmpty()) {
                    sosState = SosState.NO_PHONE
                } else {
                    val client = Wearable.getMessageClient(this@WearMainActivity)
                    nodes.forEach { client.sendMessage(it.id, WearPaths.SOS, ByteArray(0)).await() }
                    // The phone answers on SOS_RESULT; fall back if it never does.
                    delay(15_000)
                    if (sosState == SosState.SENDING) sosState = SosState.FAILED
                }
            } catch (_: Exception) {
                sosState = SosState.FAILED
            }
            resetSosLater()
        }
    }

    private fun resetSosLater() {
        lifecycleScope.launch {
            delay(6_000)
            if (sosState != SosState.SENDING && sosState != SosState.CONFIRM) sosState = SosState.IDLE
        }
    }

    @Composable
    private fun WatchApp() {
        MaterialTheme {
            Scaffold(timeText = { TimeText() }) {
                ScalingLazyColumn(modifier = Modifier.fillMaxWidth()) {
                    item {
                        Button(
                            onClick = ::onSosTap,
                            colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFFDC2626)),
                            modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
                        ) {
                            Text(
                                when (sosState) {
                                    SosState.IDLE -> stringResource(R.string.wear_sos)
                                    SosState.CONFIRM -> stringResource(R.string.wear_sos_confirm)
                                    SosState.SENDING -> stringResource(R.string.wear_sos_sending)
                                    SosState.SENT -> stringResource(R.string.wear_sos_sent)
                                    SosState.FAILED -> stringResource(R.string.wear_sos_failed)
                                    SosState.NO_PHONE -> stringResource(R.string.wear_no_phone)
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                    val s = status
                    if (s == null) {
                        item {
                            Text(
                                stringResource(R.string.wear_no_data),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        if (s.alert.isNotBlank()) {
                            item {
                                Text(
                                    s.alert,
                                    color = Color(0xFFF87171),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        items(s.devices) { d -> DeviceChip(d) }
                    }
                }
            }
        }
    }

    @Composable
    private fun DeviceChip(d: WatchDevice) {
        val online = stringResource(if (d.online) R.string.wear_online else R.string.wear_offline)
        val battery = stringResource(R.string.wear_battery, d.battery)
        val heart = if (d.heartRate > 0) stringResource(R.string.wear_heart_rate, d.heartRate) else null
        val details = listOfNotNull(online, battery, heart).joinToString(" • ")
        Chip(
            onClick = {},
            label = { Text(d.name) },
            secondaryLabel = { Text(details) },
            colors = if (d.alert) ChipDefaults.primaryChipColors(backgroundColor = Color(0xFF7F1D1D))
            else ChipDefaults.secondaryChipColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
