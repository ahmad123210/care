package com.example.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.CareDevice
import com.example.data.model.CareLogEntry
import com.example.data.model.CareMessage
import com.example.i18n.str
import com.example.notifications.NewDocsWatcher
import com.example.notifications.NotificationChannels
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

/**
 * Caregiver phone: keeps a light connection to the care panels and turns what happens there
 * (requests, SOS, falls, crying, loud sound, leaving the safe zone, low battery, missed
 * medicine, photos, voice clips, messages, "I'm OK") into notifications in the shade.
 *
 * It does not depend on Cloud Functions or FCM (which need the Blaze plan), so alerts work
 * on a free Firebase project. If Functions are deployed too, FCM keeps working alongside.
 */
class CaregiverAlertService : Service() {

    private var devicesReg: ListenerRegistration? = null
    private val watchers = mutableMapOf<String, List<NewDocsWatcher>>()
    private val lastRequestAt = mutableMapOf<String, Long>()
    private val names = mutableMapOf<String, String>()
    private var startedAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            return START_NOT_STICKY
        }
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null || user.isAnonymous) {
            stopEverything()
            return START_NOT_STICKY
        }
        try {
            val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildStatusNotification(), type)
        } catch (e: Exception) {
            Log.w(TAG, "Could not start caregiver alerts: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }
        if (devicesReg == null) {
            startedAt = System.currentTimeMillis()
            watchDevices(user.uid)
        }
        isRunning = true
        return START_STICKY
    }

    private fun watchDevices(uid: String) {
        devicesReg = FirebaseFirestore.getInstance().collection("devices")
            .whereArrayContains("pairedMonitorIds", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Devices listener: ${err.message}")
                    devicesReg?.remove()
                    devicesReg = null
                    android.os.Handler(mainLooper).postDelayed({
                        if (devicesReg == null && isRunning) watchDevices(uid)
                    }, 15_000L)
                    return@addSnapshotListener
                }
                val devices = snap?.documents?.map { CareDevice.fromMap(it.id, it.data ?: emptyMap()) } ?: return@addSnapshotListener
                val ids = devices.map { it.deviceId }.toSet()
                (watchers.keys - ids).forEach { id -> watchers.remove(id)?.forEach { it.stop() } }
                devices.forEach { dev ->
                    names[dev.deviceId] = dev.effectiveDisplayName
                    if (dev.deviceId !in watchers) watchers[dev.deviceId] = watchFeeds(dev.deviceId)
                    checkActiveRequest(dev)
                }
            }
    }

    /** Logs and messages of one care panel: only documents added from now on. */
    private fun watchFeeds(deviceId: String): List<NewDocsWatcher> {
        val doc = FirebaseFirestore.getInstance().collection("devices").document(deviceId)
        val logs = doc.collection("logs").orderBy("timestamp", Query.Direction.DESCENDING).limit(20)
        val messages = doc.collection("messages").orderBy("timestamp", Query.Direction.DESCENDING).limit(20)
        return listOf(
            NewDocsWatcher(logs) { d -> onLog(deviceId, CareLogEntry.fromMap(d.id, d.data ?: emptyMap())) }.start(),
            NewDocsWatcher(messages) { d -> onMessage(deviceId, CareMessage.fromMap(d.id, d.data ?: emptyMap())) }.start()
        )
    }

    /** Quick requests and SOS live on the device document. */
    private fun checkActiveRequest(dev: CareDevice) {
        val req = dev.activeRequest ?: return
        if (req.isResolved) return
        val seen = lastRequestAt[dev.deviceId]
        lastRequestAt[dev.deviceId] = req.timestamp
        // First sight after start: only alert if it is recent (it may be waiting for us).
        if (seen == null && System.currentTimeMillis() - req.timestamp > FRESH_MS) return
        if (seen != null && req.timestamp <= seen) return
        val urgent = req.type == "SOS"
        notify(
            channel = NotificationChannels.ALERTS,
            title = (if (urgent) "🚨 " else req.emoji + " ") + str(R.string.alert_request_title, dev.effectiveDisplayName),
            body = req.title.ifBlank { req.details },
            id = ("req" + dev.deviceId).hashCode(),
            urgent = urgent
        )
    }

    private fun onLog(deviceId: String, log: CareLogEntry) {
        val urgent = log.eventType in URGENT_LOGS
        if (!urgent && log.eventType !in INFO_LOGS) return
        notify(
            channel = if (urgent) NotificationChannels.ALERTS else NotificationChannels.MESSAGES,
            title = "${names[deviceId] ?: str(R.string.patient_device)}: ${log.title}",
            body = log.details,
            id = (deviceId + log.id).hashCode(),
            urgent = urgent
        )
    }

    private fun onMessage(deviceId: String, msg: CareMessage) {
        if (msg.senderRole != "PATIENT") return
        // Requests and check-ins already have their own alert.
        if (msg.id.startsWith("req_") || msg.id.startsWith("ok_")) return
        val body = when {
            msg.id.startsWith("listen_") -> str(R.string.listen_clip_ready)
            msg.hasAudio -> str(R.string.voice_message)
            !msg.imageBase64.isNullOrBlank() || !msg.imageUrl.isNullOrBlank() -> msg.text.ifBlank { str(R.string.photo_message) }
            else -> msg.text
        }
        notify(
            channel = NotificationChannels.MESSAGES,
            title = names[deviceId] ?: msg.senderName.ifBlank { str(R.string.patient_device) },
            body = body,
            id = (deviceId + msg.id).hashCode(),
            urgent = false
        )
    }

    private fun notify(channel: String, title: String, body: String, id: Int, urgent: Boolean) {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (urgent) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (urgent) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .apply { if (urgent) setFullScreenIntent(pi, true) }
            .build()
        try { NotificationManagerCompat.from(this).notify(id, n) } catch (_: SecurityException) {}
    }

    private fun buildStatusNotification() = NotificationCompat.Builder(this, NotificationChannels.MONITORING)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(str(R.string.caregiver_alerts_on))
        .setContentText(str(R.string.caregiver_alerts_on_desc))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 1, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        .build()

    private fun stopEverything() {
        devicesReg?.remove()
        devicesReg = null
        watchers.values.flatten().forEach { it.stop() }
        watchers.clear()
        isRunning = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        devicesReg?.remove()
        watchers.values.flatten().forEach { it.stop() }
        isRunning = false
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CaregiverAlerts"
        private const val NOTIFICATION_ID = 4201
        private const val FRESH_MS = 5 * 60 * 1000L
        private const val ACTION_STOP = "com.example.action.STOP_CAREGIVER_ALERTS"
        private val URGENT_LOGS = setOf("FALL", "CRY", "SOUND", "GEOFENCE", "MEDICINE_MISSED")
        private val INFO_LOGS = setOf("BATTERY", "SNAPSHOT", "CHECKIN", "LOCATION", "MONITORING")

        @Volatile var isRunning = false
            private set

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, CaregiverAlertService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "Could not start caregiver alerts: ${e.message}")
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CaregiverAlertService::class.java))
        }
    }
}
