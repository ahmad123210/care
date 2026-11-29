package com.example.wear

import com.example.sos.SosSender
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** The SOS button on the watch: this phone (the care phone) sends the urgent call. */
class WearSosListenerService : WearableListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != WearBridge.PATH_SOS) return
        scope.launch {
            val ok = try { SosSender.send(applicationContext) } catch (_: Exception) { false }
            try {
                Wearable.getMessageClient(applicationContext)
                    .sendMessage(event.sourceNodeId, WearBridge.PATH_SOS_RESULT, (if (ok) "1" else "0").toByteArray())
                    .await()
            } catch (_: Exception) {
                // The watch falls back to a timeout.
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
