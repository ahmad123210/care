package com.example.service

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.CareDevice
import com.example.data.model.CareLogEntry
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.DeviceRepository
import com.example.detection.FallAlertCoordinator
import com.example.notifications.NotificationChannels
import com.example.reminders.MedicineAlarmScheduler
import com.example.util.SensorMonitorManager
import com.example.util.TelemetryUploadPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.example.i18n.str

/**
 * Foreground service that keeps monitoring running on the target phone while the
 * screen is off or the app is in the background. It always shows an ongoing
 * notification so the person using the phone knows monitoring is active.
 */
@dagger.hilt.android.AndroidEntryPoint
class MonitoringService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var sensors: SensorMonitorManager
    @javax.inject.Inject lateinit var deviceRepo: DeviceRepository
    @javax.inject.Inject lateinit var prefs: UserPreferencesRepository
    private val policy = TelemetryUploadPolicy()
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile private var latestDevice: CareDevice? = null
    private var cryDetector: com.example.detection.CryDetector? = null
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        sensors = SensorMonitorManager(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopMonitoring(userRequested = true)
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP_RING) {
            com.example.tools.RingAlarm.stop()
            cancelNotification(RING_ID)
            return if (started) START_STICKY else START_NOT_STICKY
        }

        val deviceId = prefs.targetDeviceId.value
        if (deviceId.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!startForegroundWithFallback()) {
            // E.g. started from the background on Android 12+ with no type allowed.
            stopSelf()
            return START_NOT_STICKY
        }

        if (!started) {
            started = true
            isRunning = true
            acquireWakeLock()
            startPipelines(deviceId)
        }
        return START_STICKY
    }

    private var sensorsRunning = false
    private var messageWatcher: com.example.notifications.NewDocsWatcher? = null
    private var handledListenAt = 0L
    private var handledOpenAt = 0L
    private var handledSnapshotAt = 0L
    private var handledReminderAt = 0L
    private var handledRingAt = 0L
    private var handledLocateAt = 0L

    private fun startPipelines(deviceId: String) {
        sensors.shareLocation = latestDevice?.shareLocation ?: true
        sensors.startMonitoring()
        sensorsRunning = true
        // Requests from before this start are old news.
        handledRingAt = System.currentTimeMillis() - 60_000L
        handledLocateAt = handledRingAt
        handledListenAt = handledRingAt
        handledOpenAt = handledRingAt
        handledSnapshotAt = handledRingAt
        handledReminderAt = handledRingAt

        // Pairing requests are approved here too, so linking works with the app closed.
        deviceRepo.startAutoApprovingPairRequests(deviceId)

        // Caregiver messages reach the notification shade even with the app closed.
        try {
            val messages = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("devices").document(deviceId).collection("messages")
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(20)
            messageWatcher = com.example.notifications.NewDocsWatcher(messages) { doc ->
                val msg = com.example.data.model.CareMessage.fromMap(doc.id, doc.data ?: emptyMap())
                if (msg.senderRole == "CAREGIVER") showCaregiverMessage(msg)
            }.start()
        } catch (e: Exception) {
            Log.w(TAG, "Message watcher unavailable: ${e.message}")
        }

        // Child mode: on-device cry detection (the model is downloaded once).
        scope.launch(Dispatchers.IO) {
            val mode = prefs.currentMode.value
            if (mode == com.example.data.model.CareMode.CHILD) {
                val detector = com.example.detection.CryDetector(applicationContext)
                if (detector.prepare()) {
                    cryDetector = detector
                    sensors.cryDetector = detector
                }
            }
        }

        // Settings chosen by the caregiver (mode, pause, location sharing) and remote tools.
        scope.launch {
            deviceRepo.observeTargetDevice(deviceId).collectLatest { dev ->
                latestDevice = dev
                if (dev == null) return@collectLatest
                applyCaregiverSettings(dev)
                handleRemoteTools(deviceId, dev)
            }
        }

        // Vital signs from Health Connect, if the person turned it on (elder mode).
        scope.launch(Dispatchers.IO) {
            val reader = com.example.health.HealthConnectReader(applicationContext)
            while (true) {
                val elder = (latestDevice?.mode ?: prefs.currentMode.value) == com.example.data.model.CareMode.ELDER
                if (elder && prefs.isHealthSharingEnabled()) {
                    try {
                        reader.readSnapshot()?.takeIf { it.hasAnyReading }?.let { snap ->
                            deviceRepo.updateTargetFields(deviceId, mapOf("health" to snap.toMap()))
                        }
                    } catch (e: Exception) {
                        // A revoked permission or a Health Connect update must not stop monitoring.
                        Log.w(TAG, "Health Connect read failed: ${e.message}")
                    }
                }
                kotlinx.coroutines.delay(HEALTH_SYNC_MS)
            }
        }

        // Live audio: ring (or auto-answer in child mode, if allowed) and lend the microphone to the call.
        scope.launch {
            com.example.call.CallSignaling().observeRinging(deviceId).collect { call ->
                if (call != null && !com.example.call.LiveCallManager.isBusy) {
                    com.example.call.LiveCallManager.onIncoming(deviceId, call)
                    val child = (latestDevice?.mode ?: prefs.currentMode.value) == com.example.data.model.CareMode.CHILD
                    if (child && prefs.isLiveAutoAnswerEnabled()) {
                        com.example.call.LiveCallManager.answer(applicationContext)
                    } else {
                        showIncomingCall(call.callerName)
                    }
                }
            }
        }
        scope.launch {
            com.example.call.LiveCallManager.state.collect { st ->
                val inCall = st is com.example.call.LiveCallManager.State.Connecting ||
                    st is com.example.call.LiveCallManager.State.Connected
                sensors.micPaused = inCall
                if (st !is com.example.call.LiveCallManager.State.Incoming) cancelNotification(INCOMING_CALL_ID)
                if (st is com.example.call.LiveCallManager.State.Connected) showLiveCallActive() else cancelNotification(LIVE_CALL_ID)
            }
        }

        // Medicine alarms follow the schedule the caregivers manage.
        scope.launch {
            deviceRepo.observeMedicines(deviceId).collectLatest { meds ->
                MedicineAlarmScheduler.scheduleAll(applicationContext, deviceId, meds)
            }
        }

        // Suspected falls: ask "are you OK?" before alerting caregivers.
        scope.launch {
            sensors.fallCandidates.collect {
                showFallCheck()
                com.example.reminders.SpokenReminder.speak(applicationContext, str(R.string.fall_spoken))
                FallAlertCoordinator.onSuspectedFall(scope) {
                    cancelFallCheck()
                    scope.launch {
                        deviceRepo.updateTargetFields(deviceId, mapOf("isFallDetected" to true, "movementStatus" to com.example.data.model.MovementStatus.FALL))
                    }
                }
            }
        }
        scope.launch {
            FallAlertCoordinator.state.collect { st ->
                if (st is FallAlertCoordinator.State.Idle) {
                    cancelFallCheck()
                    if (latestDevice?.isFallDetected == true) {
                        deviceRepo.updateTargetFields(deviceId, mapOf("isFallDetected" to false))
                    }
                }
            }
        }

        // Throttled telemetry upload.
        scope.launch {
            var wasFall = false
            sensors.telemetry.collectLatest { raw ->
                val tel = if (FallAlertCoordinator.isConfirmed) {
                    raw.copy(isFallDetected = true, movementStatus = com.example.data.model.MovementStatus.FALL)
                } else raw
                val now = System.currentTimeMillis()
                val threshold = latestDevice?.soundThresholdDb ?: 65

                if (policy.shouldUpload(tel, threshold, now)) {
                    deviceRepo.updateDeviceTelemetry(
                        deviceId = deviceId,
                        currentDb = tel.currentDb,
                        movementStatus = tel.movementStatus,
                        isFallDetected = tel.isFallDetected,
                        batteryPct = tel.batteryPct,
                        isCharging = tel.isCharging,
                        latitude = tel.latitude,
                        longitude = tel.longitude,
                        isCrying = tel.isCrying
                    )
                }

                if (tel.isFallDetected && !wasFall) {
                    deviceRepo.publishLogEntry(
                        CareLogEntry(
                            deviceId = deviceId,
                            eventType = "FALL",
                            title = str(R.string.log_fall),
                            details = str(R.string.log_fall_details)
                        )
                    )
                }
                wasFall = tel.isFallDetected

                checkGeofence(deviceId, tel.latitude, tel.longitude)

                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                val quiet = latestDevice?.isQuietHour(hour) == true
                val loudOrCrying = if (tel.isCrying) tel.copy(currentDb = maxOf(tel.currentDb, threshold + 1)) else tel
                if (!tel.isFallDetected && !quiet && policy.shouldLogSound(loudOrCrying, threshold, now)) {
                    deviceRepo.publishLogEntry(
                        if (tel.isCrying) CareLogEntry(
                            deviceId = deviceId,
                            eventType = "CRY",
                            title = str(R.string.log_cry),
                            details = str(R.string.log_cry_details, (tel.cryScore * 100).toInt())
                        ) else CareLogEntry(
                            deviceId = deviceId,
                            eventType = "SOUND",
                            title = str(R.string.log_loud),
                            details = str(R.string.log_loud_details, tel.currentDb)
                        )
                    )
                }

                if (policy.shouldReportLowBattery(tel, CareDevice.LOW_BATTERY_PCT)) {
                    deviceRepo.publishLogEntry(
                        CareLogEntry(
                            deviceId = deviceId,
                            eventType = "BATTERY",
                            title = str(R.string.log_low_battery),
                            details = str(R.string.log_battery_pct, tel.batteryPct)
                        )
                    )
                }
            }
        }
    }

    /**
     * The care panel follows what the caregiver set: a pause only stops the sensors, so the
     * panel still receives messages, calls and "ring" requests and can be resumed remotely.
     */
    private fun applyCaregiverSettings(dev: CareDevice) {
        if (dev.mode != prefs.currentMode.value) prefs.setCareMode(dev.mode)
        sensors.shareLocation = dev.shareLocation
        if (!dev.isMonitoringActive && sensorsRunning) {
            sensors.stopMonitoring()
            sensorsRunning = false
        } else if (dev.isMonitoringActive && !sensorsRunning) {
            sensors.startMonitoring()
            sensorsRunning = true
        }
    }

    private fun handleRemoteTools(deviceId: String, dev: CareDevice) {
        val now = System.currentTimeMillis()
        if (dev.ringRequestAt > handledRingAt && now - dev.ringRequestAt < REMOTE_TOOL_MAX_AGE_MS) {
            handledRingAt = dev.ringRequestAt
            com.example.tools.RingAlarm.start(applicationContext)
            showRinging(dev.ringRequestedBy)
            scope.launch {
                deviceRepo.publishLogEntry(
                    CareLogEntry(deviceId = deviceId, eventType = "TOOL", title = str(R.string.log_ring), details = dev.ringRequestedBy)
                )
            }
        }
        if (dev.listenRequestAt > handledListenAt && now - dev.listenRequestAt < REMOTE_TOOL_MAX_AGE_MS) {
            handledListenAt = dev.listenRequestAt
            recordListenClip(deviceId, dev)
        }
        if (dev.openAppRequestAt > handledOpenAt && now - dev.openAppRequestAt < REMOTE_TOOL_MAX_AGE_MS) {
            handledOpenAt = dev.openAppRequestAt
            bringAppToFront(str(R.string.open_app_notif_title), str(R.string.open_app_notif_body))
        }
        if (dev.snapshotRequestAt > handledSnapshotAt && now - dev.snapshotRequestAt < REMOTE_TOOL_MAX_AGE_MS) {
            handledSnapshotAt = dev.snapshotRequestAt
            // The photo needs the person's approval on screen, so open the app for it.
            bringAppToFront(str(R.string.snapshot_request_title), str(R.string.snapshot_notif_body))
        }
        dev.activeReminderCard?.let { card ->
            if (card.timestamp > handledReminderAt) {
                handledReminderAt = card.timestamp
                if (now - card.timestamp < REMOTE_TOOL_MAX_AGE_MS) {
                    notifyMessage(card.emoji + " " + str(R.string.reminder_from_caregiver, card.title), card.message, REMINDER_ID)
                }
            }
        }
        if (dev.locationRequestAt > handledLocateAt && now - dev.locationRequestAt < REMOTE_TOOL_MAX_AGE_MS) {
            handledLocateAt = dev.locationRequestAt
            if (dev.shareLocation) {
                scope.launch(Dispatchers.IO) {
                    com.example.tools.LocationNow.fetch(applicationContext)?.let { (lat, lng) ->
                        deviceRepo.updateTargetFields(deviceId, mapOf("latitude" to lat, "longitude" to lng, "lastHeartbeat" to System.currentTimeMillis()))
                    }
                }
            }
        }
    }

    /**
     * "Listen for 15 seconds": records a short clip and sends it to the chat. A notification
     * tells the person on this phone while it records.
     */
    private fun recordListenClip(deviceId: String, dev: CareDevice) {
        if (!granted(Manifest.permission.RECORD_AUDIO) || com.example.call.LiveCallManager.isBusy) return
        val n = NotificationCompat.Builder(this, NotificationChannels.MONITORING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(str(R.string.listen_notif_title))
            .setContentText(str(R.string.listen_notif_body, dev.listenRequestedBy.ifBlank { str(R.string.a_caregiver) }))
            .setOngoing(true)
            .build()
        try { androidx.core.app.NotificationManagerCompat.from(this).notify(LISTEN_ID, n) } catch (_: SecurityException) {}
        scope.launch(Dispatchers.IO) {
            sensors.micPaused = true
            kotlinx.coroutines.delay(800L) // let the sound meter release the microphone
            val clip = try {
                com.example.tools.ClipRecorder.record(applicationContext, LISTEN_SECONDS)
            } finally {
                sensors.micPaused = com.example.call.LiveCallManager.isBusy
                cancelNotification(LISTEN_ID)
            }
            if (clip != null) {
                val now = System.currentTimeMillis()
                deviceRepo.sendMessage(
                    com.example.data.model.CareMessage(
                        id = "listen_$now",
                        deviceId = deviceId,
                        senderId = deviceId,
                        senderName = dev.effectiveDisplayName,
                        senderRole = "PATIENT",
                        text = str(R.string.listen_clip_message, LISTEN_SECONDS),
                        audioBase64 = clip,
                        audioDurationSeconds = LISTEN_SECONDS,
                        timestamp = now
                    )
                )
            }
        }
    }

    /**
     * Brings the app to the front. Android allows this from the background only with
     * "Display over other apps"; otherwise a full-screen notification opens it (directly
     * when the screen is off, with one tap when it is on).
     */
    private fun bringAppToFront(title: String, body: String) {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val canDrawOverlays = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || android.provider.Settings.canDrawOverlays(this)
        if (canDrawOverlays) {
            try { startActivity(intent) } catch (e: Exception) { Log.w(TAG, "Could not open app: ${e.message}") }
        }
        val openPi = PendingIntent.getActivity(this, 41, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(this, NotificationChannels.ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setFullScreenIntent(openPi, true)
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .setTimeoutAfter(REMOTE_TOOL_MAX_AGE_MS)
            .build()
        try { androidx.core.app.NotificationManagerCompat.from(this).notify(OPEN_APP_ID, n) } catch (_: SecurityException) {}
    }

    private fun showCaregiverMessage(msg: com.example.data.model.CareMessage) {
        val body = when {
            msg.text.isNotBlank() -> msg.text
            msg.hasAudio -> str(R.string.voice_message)
            else -> str(R.string.photo_message)
        }
        notifyMessage(str(R.string.message_from_caregiver, msg.senderName.ifBlank { str(R.string.the_caregiver) }), body, msg.id.hashCode())
    }

    private fun notifyMessage(title: String, body: String, id: Int) {
        val openPi = PendingIntent.getActivity(
            this, 42, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, NotificationChannels.MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .build()
        try { androidx.core.app.NotificationManagerCompat.from(this).notify(id, n) } catch (_: SecurityException) {}
    }

    private fun showRinging(requestedBy: String) {
        val stopPi = PendingIntent.getService(
            this, 31, Intent(this, MonitoringService::class.java).setAction(ACTION_STOP_RING),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 32, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, NotificationChannels.ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(str(R.string.ring_notif_title))
            .setContentText(str(R.string.ring_notif_body, requestedBy.ifBlank { str(R.string.a_caregiver) }))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(openPi, true)
            .setContentIntent(openPi)
            .setDeleteIntent(stopPi)
            .addAction(0, str(R.string.stop_ringing), stopPi)
            .setTimeoutAfter(com.example.tools.RingAlarm.DURATION_MS)
            .build()
        try {
            androidx.core.app.NotificationManagerCompat.from(this).notify(RING_ID, n)
        } catch (_: SecurityException) {}
    }

    private fun showFallCheck() {
        val okPi = PendingIntent.getBroadcast(
            this, 11, Intent(this, FallOkReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 12, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, NotificationChannels.ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(str(R.string.are_you_ok))
            .setContentText(str(R.string.fall_notif_text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(openPi, true)
            .setContentIntent(openPi)
            .addAction(0, str(R.string.im_ok), okPi)
            .setTimeoutAfter(35_000L)
            .build()
        try {
            androidx.core.app.NotificationManagerCompat.from(this).notify(FALL_CHECK_ID, n)
        } catch (_: SecurityException) {}
    }

    private fun showIncomingCall(callerName: String) {
        val openPi = PendingIntent.getActivity(
            this, 21, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, NotificationChannels.ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(str(R.string.call_incoming_title))
            .setContentText(str(R.string.call_incoming_body, callerName.ifBlank { str(R.string.a_caregiver) }))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setFullScreenIntent(openPi, true)
            .setContentIntent(openPi)
            .setTimeoutAfter(com.example.call.CallSignaling.RING_TIMEOUT_MS)
            .build()
        try {
            androidx.core.app.NotificationManagerCompat.from(this).notify(INCOMING_CALL_ID, n)
        } catch (_: SecurityException) {}
    }

    /** Stays while live audio runs, so the person always knows and can hang up. */
    private fun showLiveCallActive() {
        val hangUpPi = PendingIntent.getBroadcast(
            this, 22, Intent(this, com.example.call.CallActionReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            this, 23, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, NotificationChannels.MONITORING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(str(R.string.call_live_title))
            .setContentText(str(R.string.call_live_body))
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(openPi)
            .addAction(0, str(R.string.call_hang_up), hangUpPi)
            .build()
        try {
            androidx.core.app.NotificationManagerCompat.from(this).notify(LIVE_CALL_ID, n)
        } catch (_: SecurityException) {}
    }

    private fun cancelNotification(id: Int) {
        androidx.core.app.NotificationManagerCompat.from(this).cancel(id)
    }

    private fun cancelFallCheck() {
        androidx.core.app.NotificationManagerCompat.from(this).cancel(FALL_CHECK_ID)
    }

    private var outsideReported: Boolean? = null

    /** Elder mode safe zone: flags the device when it leaves the configured radius. */
    private fun checkGeofence(deviceId: String, lat: Double, lng: Double) {
        val dev = latestDevice ?: return
        if (dev.geofenceRadiusM <= 0 || lat == 0.0 || lng == 0.0 || dev.geofenceLat == 0.0) return
        val dist = FloatArray(1)
        android.location.Location.distanceBetween(dev.geofenceLat, dev.geofenceLng, lat, lng, dist)
        // 20 m hysteresis so GPS jitter at the edge does not flap.
        val outside = if (dev.isOutsideGeofence) dist[0] > dev.geofenceRadiusM - 20 else dist[0] > dev.geofenceRadiusM + 20
        if (outside == (outsideReported ?: dev.isOutsideGeofence)) return
        outsideReported = outside
        scope.launch {
            deviceRepo.updateTargetFields(deviceId, mapOf("isOutsideGeofence" to outside))
            deviceRepo.publishLogEntry(
                CareLogEntry(
                    deviceId = deviceId,
                    eventType = "GEOFENCE",
                    title = if (outside) str(R.string.log_left_zone) else str(R.string.log_back_zone),
                    details = str(R.string.log_distance, dist[0].toInt())
                )
            )
        }
    }

    /**
     * Android 14+ refuses some foreground types when the service starts while the app is not
     * visible (after a reboot, or when the system restarts the service). Instead of giving up,
     * which used to stop all background work, retry with fewer types: the panel then still
     * receives messages, calls and remote tools, and the microphone comes back on next open.
     */
    private fun startForegroundWithFallback(): Boolean {
        val full = foregroundTypes()
        val attempts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            listOf(
                full,
                full and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE.inv(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            ).distinct()
        } else listOf(0)
        for (types in attempts) {
            try {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), types)
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Foreground start refused for types $types: ${e.message}")
            }
        }
        return false
    }

    private fun foregroundTypes(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0
        // "health" covers the motion sensor (fall detection) and needs only a normal permission.
        var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        if (granted(Manifest.permission.RECORD_AUDIO)) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        if (granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        return types
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun buildNotification() = NotificationCompat.Builder(this, NotificationChannels.MONITORING)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(str(R.string.monitoring_active))
        .setContentText(describeSharing())
        .setStyle(NotificationCompat.BigTextStyle().bigText(describeSharing()))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        .addAction(
            0, str(R.string.stop_monitoring),
            PendingIntent.getService(
                this, 1, Intent(this, MonitoringService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        .build()

    private fun describeSharing(): String {
        val parts = mutableListOf(str(R.string.share_motion), str(R.string.share_battery))
        if (granted(Manifest.permission.RECORD_AUDIO)) parts.add(0, str(R.string.share_sound))
        if (granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            parts.add(str(R.string.share_location_part))
        }
        return str(R.string.sharing_with, parts.joinToString(if (com.example.i18n.AppLocale.isArabic) "، " else ", "))
    }

    private fun acquireWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            // Keeps sensor sampling alive with the screen off; released when monitoring stops.
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CareMonitor:monitoring").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Wake lock unavailable: ${e.message}")
        }
    }

    private fun stopMonitoring(userRequested: Boolean) {
        val deviceId = prefs.targetDeviceId.value
        if (userRequested && deviceId.isNotBlank()) {
            scope.launch {
                deviceRepo.publishLogEntry(
                    CareLogEntry(
                        deviceId = deviceId,
                        eventType = "MONITORING",
                        title = str(R.string.log_owner_stopped),
                        details = str(R.string.from_notification)
                    )
                )
            }
        }
        sensors.stopMonitoring()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        // Monitoring stopped: never leave a live call running without it.
        com.example.call.LiveCallManager.hangUp()
        com.example.tools.RingAlarm.stop()
        messageWatcher?.stop()
        isRunning = false
        cancelNotification(INCOMING_CALL_ID)
        cancelNotification(LIVE_CALL_ID)
        sensors.stopMonitoring()
        cryDetector?.close()
        try { wakeLock?.takeIf { it.isHeld }?.release() } catch (_: Exception) {}
        (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(NOTIFICATION_ID)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val HEALTH_SYNC_MS = 15 * 60 * 1000L
        private const val INCOMING_CALL_ID = 4110
        private const val LIVE_CALL_ID = 4111
        private const val RING_ID = 4112
        private const val LISTEN_ID = 4113
        private const val OPEN_APP_ID = 4114
        private const val REMINDER_ID = 4115
        private const val LISTEN_SECONDS = 15
        /** Ring / locate requests older than this are ignored (the phone was offline). */
        private const val REMOTE_TOOL_MAX_AGE_MS = 2 * 60 * 1000L
        private const val TAG = "MonitoringService"
        const val NOTIFICATION_ID = 4101
        const val FALL_CHECK_ID = 4103
        const val ACTION_STOP = "com.example.action.STOP_MONITORING"
        const val ACTION_STOP_RING = "com.example.action.STOP_RING"

        /** True while the monitoring service is up in this process. */
        @Volatile var isRunning = false
            private set

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, MonitoringService::class.java))
            } catch (e: Exception) {
                Log.e(TAG, "Could not start monitoring service", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitoringService::class.java))
        }
    }
}
