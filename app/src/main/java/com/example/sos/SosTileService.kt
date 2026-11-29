package com.example.sos

import android.service.quicksettings.TileService
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.i18n.str
import com.example.R

/** Quick Settings tile that sends an SOS from the notification shade. */
class SosTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val ctx = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val ok = SosSender.send(ctx)
            withContext(Dispatchers.Main) {
                Toast.makeText(ctx, if (ok) str(R.string.sos_sent) else str(R.string.send_failed), Toast.LENGTH_LONG).show()
            }
        }
    }
}
