package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.DeviceRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.example.i18n.str

/**
 * Receives push alerts sent by the Cloud Functions in /functions (fall, SOS,
 * offline device, low battery, missed medicine, new messages).
 */
@dagger.hilt.android.AndroidEntryPoint
class CareMessagingService : FirebaseMessagingService() {

    @javax.inject.Inject lateinit var deviceRepo: DeviceRepository

    override fun onNewToken(token: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        if (user.isAnonymous) return
        CoroutineScope(Dispatchers.IO).launch { deviceRepo.saveMessagingToken(user.uid, token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val title = data["title"] ?: message.notification?.title ?: str(R.string.notif_default_title)
        val body = data["body"] ?: message.notification?.body ?: ""
        val urgent = data["priority"] == "urgent"
        show(title, body, urgent, data["deviceId"].orEmpty())
    }

    private fun show(title: String, body: String, urgent: Boolean, deviceId: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val pi = PendingIntent.getActivity(
            this, deviceId.hashCode(),
            Intent(this, MainActivity::class.java).putExtra("deviceId", deviceId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, if (urgent) NotificationChannels.ALERTS else NotificationChannels.MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (urgent) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(if (urgent) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(this).notify((title + System.currentTimeMillis()).hashCode(), n)
        } catch (_: SecurityException) {}
    }
}
