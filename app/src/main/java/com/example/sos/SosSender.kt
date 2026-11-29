package com.example.sos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.example.data.model.AppRole
import com.example.data.model.CareActiveRequest
import com.example.data.model.CareMessage
import com.example.data.model.QuickRequestType
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.DeviceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.i18n.str
import com.example.R

/** Sends an SOS from the home-screen widget or the Quick Settings tile, without opening the app. */
object SosSender {
    suspend fun send(context: Context): Boolean {
        val prefs = UserPreferencesRepository(context.applicationContext)
        if (prefs.getStoredRole() != AppRole.TARGET) return false
        val deviceId = prefs.targetDeviceId.value
        if (deviceId.isBlank()) return false
        val repo = DeviceRepository()
        val sos = QuickRequestType.SOS
        val req = CareActiveRequest(
            type = sos.name, title = sos.title, emoji = sos.iconEmoji,
            details = sos.spokenPhrase, timestamp = System.currentTimeMillis()
        )
        val ok = repo.publishActiveRequest(deviceId, req).isSuccess
        repo.sendMessage(
            CareMessage(
                deviceId = deviceId, senderName = str(R.string.sos_button), senderRole = "PATIENT",
                text = "${sos.iconEmoji} ${sos.title}", timestamp = System.currentTimeMillis()
            )
        )
        return ok
    }
}

class SosReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val ok = SosSender.send(context)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        if (ok) str(R.string.sos_sent) else str(R.string.sos_failed_open_app),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SOS = "com.example.action.SEND_SOS"
    }
}
