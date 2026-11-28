package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.detection.FallAlertCoordinator

/** "I'm OK" from the fall-check notification. */
class FallOkReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        FallAlertCoordinator.cancel()
    }
}
