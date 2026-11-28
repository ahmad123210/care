package com.example.sos

import android.service.quicksettings.TileService
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Quick Settings tile that sends an SOS from the notification shade. */
class SosTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val ctx = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val ok = SosSender.send(ctx)
            withContext(Dispatchers.Main) {
                Toast.makeText(ctx, if (ok) "تم إرسال نداء الطوارئ" else "تعذر الإرسال", Toast.LENGTH_LONG).show()
            }
        }
    }
}
