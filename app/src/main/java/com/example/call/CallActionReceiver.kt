package com.example.call

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** "Hang up" on the live-audio notification. */
class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        LiveCallManager.hangUp()
    }
}
