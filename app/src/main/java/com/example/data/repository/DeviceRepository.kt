package com.example.data.repository

import android.util.Log
import com.example.data.model.CareActiveRequest
import com.example.data.model.CareDevice
import com.example.data.model.CareLogEntry
import com.example.data.model.CareMessage
import com.example.data.model.CareMode
import com.example.data.model.CareReminderCard
import com.example.data.remote.FirebaseRestService
import com.example.util.NumberUtils
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.Locale

/**
 * Resilient Cloud Firestore Device Repository.
 * Synchronizes devices, real-time messages, urgent active requests, and event logs.
 */
class DeviceRepository {

    private val firestore: FirebaseFirestore? by lazy {
        try {
            val db = FirebaseFirestore.getInstance()
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setPersistenceEnabled(true)
                    .build()
                db.firestoreSettings = settings
            } catch (_: Exception) {}
            db
        } catch (e: Exception) {
            Log.e("CareMonitorDevice", "Could not get FirebaseFirestore instance", e)
            null
        }
    }

    private val ioScope = CoroutineScope(Dispatchers.IO)

    companion object {
        const val COLLECTION_DEVICES = "devices"
        const val COLLECTION_CODES = "pairing_codes"
        const val COLLECTION_MESSAGES = "care_messages"
        const val COLLECTION_LOGS = "care_logs"

        // In-memory cache for fast, reactive UI updates
        val sharedDeviceRegistry = MutableStateFlow<Map<String, CareDevice>>(emptyMap())
        val sharedMessagesRegistry = MutableStateFlow<Map<String, List<CareMessage>>>(emptyMap())
        val sharedLogsRegistry = MutableStateFlow<Map<String, List<CareLogEntry>>>(emptyMap())
    }

    /**
     * Target device generates a 6-digit code and registers itself in Cloud Firestore.
     */
    suspend fun registerTargetDevice(deviceId: String, initialMode: CareMode): Result<CareDevice> = withContext(Dispatchers.IO) {
        val random = SecureRandom()
        val codeNumber = 100000 + random.nextInt(900000)
        val code = String.format(Locale.US, "%06d", codeNumber)
        val expiresAt = System.currentTimeMillis() + (60 * 60 * 1000L) // 1 hour

        val existing = sharedDeviceRegistry.value[deviceId]
        val device = (existing ?: CareDevice(deviceId = deviceId)).copy(
            deviceId = deviceId,
            name = if (existing?.name.isNullOrBlank()) "جهاز الهدف" else existing.name,
            mode = initialMode,
            pairingCode = code,
            pairingCodeExpiresAt = expiresAt,
            lastHeartbeat = System.currentTimeMillis(),
            isMonitoringActive = true
        )

        // Cache locally immediately
        val map = sharedDeviceRegistry.value.toMutableMap()
        map[deviceId] = device
        sharedDeviceRegistry.value = map

        // 1. Write via direct HTTPS REST to avoid gRPC connection drop
        val restResult = FirebaseRestService.publishPairingCode(
            deviceId = deviceId,
            code = code,
            mode = initialMode,
            name = device.name,
            idToken = null
        )

        // 2. Also try Firestore SDK in parallel
        try {
            firestore?.collection(COLLECTION_DEVICES)?.document(deviceId)?.set(device.toMap())
            firestore?.collection(COLLECTION_CODES)?.document(code)?.set(
                mapOf(
                    "deviceId" to deviceId,
                    "pairingCode" to code,
                    "pairingCodeExpiresAt" to expiresAt,
                    "createdAt" to System.currentTimeMillis()
                )
            )
        } catch (_: Exception) {}

        if (restResult.isFailure) {
            val err = restResult.exceptionOrNull()
            Log.w("CareMonitorDevice", "REST publish warning: ${err?.message}")
            if (err?.message?.contains("PERMISSION_DENIED") == true) {
                return@withContext Result.failure(err)
            }
        }

        Result.success(device)
    }

    /**
     * Caregiver phone pairs with Target phone via 6-digit code in Cloud Firestore.
     */
    suspend fun pairWithCode(
        monitorUserId: String,
        inputCode: String,
        customName: String
    ): Result<CareDevice> = withContext(Dispatchers.IO) {
        val cleanCode = NumberUtils.normalizeDigits(inputCode.trim())
        if (cleanCode.length != 6) {
            return@withContext Result.failure(Exception("يجب أن يتكون رمز الاقتران من 6 أرقام"))
        }

        // 1. Try direct HTTPS REST lookup and patch
        val restResult = FirebaseRestService.pairDeviceWithCode(
            caregiverUserId = monitorUserId,
            code = cleanCode,
            customName = customName,
            idToken = null
        )

        if (restResult.isSuccess) {
            val dev = restResult.getOrThrow()
            val m = sharedDeviceRegistry.value.toMutableMap()
            m[dev.deviceId] = dev
            sharedDeviceRegistry.value = m
            return@withContext Result.success(dev)
        }

        val restErr = restResult.exceptionOrNull()
        if (restErr?.message?.contains("PERMISSION_DENIED") == true) {
            return@withContext Result.failure(restErr)
        }

        // 2. Fallback to Firestore SDK
        val db = firestore
        if (db != null) {
            try {
                val codeDoc = db.collection(COLLECTION_CODES).document(cleanCode).get().await()
                var targetId: String? = null
                if (codeDoc.exists()) {
                    targetId = codeDoc.getString("deviceId")
                }
                if (targetId == null) {
                    val q = db.collection(COLLECTION_DEVICES).whereEqualTo("pairingCode", cleanCode).get().await()
                    targetId = q.documents.firstOrNull()?.id
                }

                if (targetId != null) {
                    db.collection(COLLECTION_DEVICES).document(targetId).update(
                        "pairedMonitorIds", FieldValue.arrayUnion(monitorUserId),
                        "name", customName.ifBlank { "جهاز الرعاية" },
                        "ownerUserId", monitorUserId
                    ).await()

                    val updatedDoc = db.collection(COLLECTION_DEVICES).document(targetId).get().await()
                    val dev = CareDevice.fromMap(targetId, updatedDoc.data ?: emptyMap())
                    val m = sharedDeviceRegistry.value.toMutableMap()
                    m[targetId] = dev
                    sharedDeviceRegistry.value = m
                    return@withContext Result.success(dev)
                }
            } catch (e: Exception) {
                Log.e("CareMonitorDevice", "SDK pairing error", e)
            }
        }

        Result.failure(restErr ?: Exception("رمز الاقتران ($cleanCode) غير موجود في السحابة. تأكد من الرمز الظاهر على هاتف الهدف."))
    }

    /**
     * Sends a text or voice message to Cloud Firestore using both REST and SDK.
     */
    suspend fun sendMessage(message: CareMessage): Result<Unit> = withContext(Dispatchers.IO) {
        // Cache locally in memory
        val list = sharedMessagesRegistry.value[message.deviceId]?.toMutableList() ?: mutableListOf()
        if (list.none { it.id == message.id }) {
            list.add(0, message)
            val m = sharedMessagesRegistry.value.toMutableMap()
            m[message.deviceId] = list
            sharedMessagesRegistry.value = m
        }

        // 1. Direct HTTPS REST write to ensure instant cloud delivery
        FirebaseRestService.postCareMessage(message)

        // 2. Also write via Firestore SDK in parallel
        try {
            firestore?.collection(COLLECTION_MESSAGES)
                ?.document(message.id)
                ?.set(message.toMap())
        } catch (_: Exception) {}

        Result.success(Unit)
    }

    /**
     * Sends immediate Walkie-Talkie / Live Intercom audio stream.
     */
    suspend fun sendLiveIntercomAudio(deviceId: String, senderRole: String, base64Audio: String): Result<Unit> = withContext(Dispatchers.IO) {
        FirebaseRestService.sendLiveIntercomAudio(deviceId, senderRole, base64Audio)
        try {
            firestore?.collection(COLLECTION_DEVICES)?.document(deviceId)?.update(
                "liveIntercomAudio", base64Audio,
                "liveIntercomSender", senderRole,
                "liveIntercomTimestamp", System.currentTimeMillis()
            )
        } catch (_: Exception) {}
        Result.success(Unit)
    }

    /**
     * Real-time listener for messages between caregiver and patient.
     * Orders client-side to prevent Firestore composite index errors.
     */
    fun observeMessages(deviceId: String): Flow<List<CareMessage>> = callbackFlow {
        trySend(sharedMessagesRegistry.value[deviceId] ?: emptyList())

        val db = firestore
        var reg: ListenerRegistration? = null

        if (db != null && deviceId.isNotBlank()) {
            try {
                reg = db.collection(COLLECTION_MESSAGES)
                    .whereEqualTo("deviceId", deviceId)
                    .addSnapshotListener { snap, err ->
                        if (err != null) {
                            Log.w("CareMonitorDevice", "Messages listener warning: ${err.message}")
                            return@addSnapshotListener
                        }
                        if (snap != null) {
                            val items = snap.documents.map { doc ->
                                CareMessage.fromMap(doc.id, doc.data ?: emptyMap())
                            }.sortedByDescending { it.timestamp }
                            val m = sharedMessagesRegistry.value.toMutableMap()
                            m[deviceId] = items
                            sharedMessagesRegistry.value = m
                            trySend(items)
                        }
                    }
            } catch (e: Exception) {
                Log.e("CareMonitorDevice", "Could not attach message listener", e)
            }
        }

        val localJob = CoroutineScope(Dispatchers.Default).launch {
            sharedMessagesRegistry.collect { regMap ->
                regMap[deviceId]?.let { trySend(it) }
            }
        }

        awaitClose {
            reg?.remove()
            localJob.cancel()
        }
    }

    /**
     * Real-time listener for event logs for a specific target device.
     */
    fun observeLogs(deviceId: String): Flow<List<CareLogEntry>> = callbackFlow {
        trySend(sharedLogsRegistry.value[deviceId] ?: emptyList())

        val db = firestore
        var reg: ListenerRegistration? = null

        if (db != null && deviceId.isNotBlank()) {
            try {
                reg = db.collection(COLLECTION_LOGS)
                    .whereEqualTo("deviceId", deviceId)
                    .addSnapshotListener { snap, err ->
                        if (err != null) {
                            Log.w("CareMonitorDevice", "Logs listener warning: ${err.message}")
                            return@addSnapshotListener
                        }
                        if (snap != null) {
                            val items = snap.documents.map { doc ->
                                CareLogEntry.fromMap(doc.id, doc.data ?: emptyMap())
                            }.sortedByDescending { it.timestamp }
                            val m = sharedLogsRegistry.value.toMutableMap()
                            m[deviceId] = items
                            sharedLogsRegistry.value = m
                            trySend(items)
                        }
                    }
            } catch (e: Exception) {
                Log.e("CareMonitorDevice", "Could not attach logs listener", e)
            }
        }

        val localJob = CoroutineScope(Dispatchers.Default).launch {
            sharedLogsRegistry.collect { regMap ->
                regMap[deviceId]?.let { trySend(it) }
            }
        }

        awaitClose {
            reg?.remove()
            localJob.cancel()
        }
    }

    /**
     * Publishes a log entry to Cloud Firestore and in-memory registry.
     */
    suspend fun publishLogEntry(log: CareLogEntry): Result<Unit> = withContext(Dispatchers.IO) {
        val currentList = sharedLogsRegistry.value[log.deviceId]?.toMutableList() ?: mutableListOf()
        if (currentList.none { it.id == log.id }) {
            currentList.add(0, log)
            val m = sharedLogsRegistry.value.toMutableMap()
            m[log.deviceId] = currentList
            sharedLogsRegistry.value = m
        }

        try {
            firestore?.collection(COLLECTION_LOGS)?.document(log.id)?.set(log.toMap())
        } catch (_: Exception) {}

        Result.success(Unit)
    }

    /**
     * Patient presses a quick request card (e.g. Water, Bathroom, SOS).
     * Publishes activeRequest to Firestore so a floating badge appears on Caregiver device.
     */
    suspend fun publishActiveRequest(deviceId: String, request: CareActiveRequest): Result<Unit> = withContext(Dispatchers.IO) {
        val current = sharedDeviceRegistry.value[deviceId]
        if (current != null) {
            val updated = current.copy(activeRequest = request)
            val m = sharedDeviceRegistry.value.toMutableMap()
            m[deviceId] = updated
            sharedDeviceRegistry.value = m
        }

        try {
            firestore?.collection(COLLECTION_DEVICES)
                ?.document(deviceId)
                ?.update("activeRequest", request.toMap())
                ?.await()

            // Also record in logs
            val logEntry = CareLogEntry(
                id = "log_${System.currentTimeMillis()}",
                deviceId = deviceId,
                eventType = "REQUEST",
                title = "طلب مساعدة: ${request.title}",
                details = request.details,
                timestamp = System.currentTimeMillis()
            )
            firestore?.collection(COLLECTION_LOGS)?.document(logEntry.id)?.set(logEntry.toMap())
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("CareMonitorDevice", "Error publishing active request", e)
            Result.success(Unit)
        }
    }

    /**
     * Caregiver taps "تم التلبية" on the floating badge.
     */
    suspend fun resolveActiveRequest(deviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val current = sharedDeviceRegistry.value[deviceId]
        if (current != null) {
            val updated = current.copy(activeRequest = null)
            val m = sharedDeviceRegistry.value.toMutableMap()
            m[deviceId] = updated
            sharedDeviceRegistry.value = m
        }

        try {
            firestore?.collection(COLLECTION_DEVICES)
                ?.document(deviceId)
                ?.update("activeRequest", null)
                ?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("CareMonitorDevice", "Error resolving active request", e)
            Result.success(Unit)
        }
    }

    /**
     * Target finishes routine or takes medicine -> sends completion alert to Caregiver.
     */
    suspend fun notifyCompletion(deviceId: String, taskTitle: String): Result<Unit> = withContext(Dispatchers.IO) {
        val alert = "تم الإنجاز: $taskTitle"
        val current = sharedDeviceRegistry.value[deviceId]
        if (current != null) {
            val updated = current.copy(latestCompletionAlert = alert)
            val m = sharedDeviceRegistry.value.toMutableMap()
            m[deviceId] = updated
            sharedDeviceRegistry.value = m
        }

        try {
            firestore?.collection(COLLECTION_DEVICES)
                ?.document(deviceId)
                ?.update("latestCompletionAlert", alert)
                ?.await()

            val log = CareLogEntry(
                id = "log_${System.currentTimeMillis()}",
                deviceId = deviceId,
                eventType = "MEDICINE",
                title = "تم تأكيد الإنجاز",
                details = taskTitle,
                timestamp = System.currentTimeMillis()
            )
            firestore?.collection(COLLECTION_LOGS)?.document(log.id)?.set(log.toMap())
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("CareMonitorDevice", "Error notifying completion", e)
            Result.success(Unit)
        }
    }

    /**
     * Target device listens in real-time to its own document in Firestore.
     */
    fun observeTargetDevice(deviceId: String): Flow<CareDevice?> = callbackFlow {
        trySend(sharedDeviceRegistry.value[deviceId])

        val db = firestore
        var registration: ListenerRegistration? = null

        if (db != null && deviceId.isNotBlank()) {
            try {
                registration = db.collection(COLLECTION_DEVICES)
                    .document(deviceId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w("CareMonitorDevice", "Snapshot error on target device: ${error.message}")
                            return@addSnapshotListener
                        }

                        if (snapshot != null && snapshot.exists()) {
                            val data = snapshot.data ?: emptyMap()
                            val dev = CareDevice.fromMap(snapshot.id, data)
                            val m = sharedDeviceRegistry.value.toMutableMap()
                            m[deviceId] = dev
                            sharedDeviceRegistry.value = m
                            trySend(dev)
                        }
                    }
            } catch (e: Exception) {
                Log.e("CareMonitorDevice", "Could not attach target snapshot listener", e)
            }
        }

        val localJob = CoroutineScope(Dispatchers.Default).launch {
            sharedDeviceRegistry.collect { reg ->
                reg[deviceId]?.let { trySend(it) }
            }
        }

        awaitClose {
            registration?.remove()
            localJob.cancel()
        }
    }

    /**
     * Caregiver observes all devices paired with their account in real-time.
     */
    fun observeMonitoredDevices(monitorUserId: String): Flow<List<CareDevice>> = callbackFlow {
        val db = firestore
        var registration: ListenerRegistration? = null

        val filterLocal = {
            sharedDeviceRegistry.value.values.filter {
                it.pairedMonitorIds.contains(monitorUserId) || (it.ownerUserId == monitorUserId && monitorUserId.isNotBlank())
            }.toList()
        }

        trySend(filterLocal())

        if (db != null && monitorUserId.isNotBlank()) {
            try {
                registration = db.collection(COLLECTION_DEVICES)
                    .whereArrayContains("pairedMonitorIds", monitorUserId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            Log.w("CareMonitorDevice", "Monitored devices snapshot note: ${error.message}")
                            trySend(filterLocal())
                            return@addSnapshotListener
                        }

                        if (snapshot != null) {
                            val devices = snapshot.documents.map { doc ->
                                CareDevice.fromMap(doc.id, doc.data ?: emptyMap())
                            }
                            val m = sharedDeviceRegistry.value.toMutableMap()
                            devices.forEach { m[it.deviceId] = it }
                            sharedDeviceRegistry.value = m
                            trySend(devices)
                        }
                    }
            } catch (e: Exception) {
                Log.e("CareMonitorDevice", "Could not observe monitored devices", e)
            }
        }

        val localJob = CoroutineScope(Dispatchers.Default).launch {
            sharedDeviceRegistry.collect {
                trySend(filterLocal())
            }
        }

        awaitClose {
            registration?.remove()
            localJob.cancel()
        }
    }

    /**
     * Real-time telemetry sync from Target sensors to Firestore, including GPS location.
     */
    fun updateDeviceTelemetry(
        deviceId: String,
        currentDb: Int,
        movementStatus: String,
        isFallDetected: Boolean,
        batteryPct: Int,
        isCharging: Boolean,
        latitude: Double = 0.0,
        longitude: Double = 0.0
    ) {
        val current = sharedDeviceRegistry.value[deviceId] ?: return
        val updated = current.copy(
            currentDb = currentDb,
            movementStatus = movementStatus,
            isFallDetected = isFallDetected,
            batteryLevel = batteryPct,
            isCharging = isCharging,
            latitude = if (latitude != 0.0) latitude else current.latitude,
            longitude = if (longitude != 0.0) longitude else current.longitude,
            lastHeartbeat = System.currentTimeMillis()
        )

        val map = sharedDeviceRegistry.value.toMutableMap()
        map[deviceId] = updated
        sharedDeviceRegistry.value = map

        val db = firestore ?: return
        ioScope.launch {
            try {
                val updateFields = mutableMapOf<String, Any>(
                    "currentDb" to currentDb,
                    "movementStatus" to movementStatus,
                    "isFallDetected" to isFallDetected,
                    "batteryLevel" to batteryPct,
                    "isCharging" to isCharging,
                    "lastHeartbeat" to System.currentTimeMillis()
                )
                if (latitude != 0.0 && longitude != 0.0) {
                    updateFields["latitude"] = latitude
                    updateFields["longitude"] = longitude
                }
                db.collection(COLLECTION_DEVICES)
                    .document(deviceId)
                    .update(updateFields)
            } catch (_: Exception) {}
        }
    }

    /**
     * Updates patient/child display name from Caregiver dashboard.
     */
    suspend fun updatePatientDisplayName(deviceId: String, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val current = sharedDeviceRegistry.value[deviceId]
        if (current != null) {
            val updated = current.copy(patientDisplayName = newName)
            val m = sharedDeviceRegistry.value.toMutableMap()
            m[deviceId] = updated
            sharedDeviceRegistry.value = m
        }

        // 1. Direct REST update
        FirebaseRestService.updatePatientDisplayName(deviceId, newName)

        // 2. Also try Firestore SDK
        try {
            firestore?.collection(COLLECTION_DEVICES)
                ?.document(deviceId)
                ?.update("patientDisplayName", newName)
                ?.await()
        } catch (_: Exception) {}

        // Add to logs
        val log = CareLogEntry(
            id = "log_${System.currentTimeMillis()}",
            deviceId = deviceId,
            eventType = "SETTINGS",
            title = "تحديث اسم الرعاية",
            details = "تم تحديد الاسم إلى: $newName",
            timestamp = System.currentTimeMillis()
        )
        publishLogEntry(log)

        Result.success(Unit)
    }

    /**
     * Sends a reminder card (e.g. Water, Medicine, Walk) to target device.
     */
    suspend fun sendReminderCard(deviceId: String, card: CareReminderCard): Result<Unit> = withContext(Dispatchers.IO) {
        val current = sharedDeviceRegistry.value[deviceId]
        if (current != null) {
            val updated = current.copy(activeReminderCard = card)
            val m = sharedDeviceRegistry.value.toMutableMap()
            m[deviceId] = updated
            sharedDeviceRegistry.value = m
        }

        // 1. Direct REST update
        FirebaseRestService.sendReminderCard(deviceId, card.title, card.message, card.emoji)

        // 2. Firestore SDK
        try {
            firestore?.collection(COLLECTION_DEVICES)
                ?.document(deviceId)
                ?.update("activeReminderCard", card.toMap())
                ?.await()
        } catch (_: Exception) {}

        // Add to logs
        val log = CareLogEntry(
            id = "log_${System.currentTimeMillis()}",
            deviceId = deviceId,
            eventType = "REMINDER",
            title = "إرسال بطاقة تذكير: ${card.title}",
            details = card.message,
            timestamp = System.currentTimeMillis()
        )
        publishLogEntry(log)

        Result.success(Unit)
    }

    /**
     * Dismisses reminder card once acknowledged on target device.
     */
    suspend fun dismissReminderCard(deviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val current = sharedDeviceRegistry.value[deviceId]
        if (current != null) {
            val updated = current.copy(activeReminderCard = null)
            val m = sharedDeviceRegistry.value.toMutableMap()
            m[deviceId] = updated
            sharedDeviceRegistry.value = m
        }

        try {
            firestore?.collection(COLLECTION_DEVICES)
                ?.document(deviceId)
                ?.update("activeReminderCard", null)
                ?.await()
        } catch (_: Exception) {}

        Result.success(Unit)
    }

    /**
     * Switch device mode remotely (CHILD <-> ELDER).
     */
    suspend fun switchCareMode(deviceId: String, newMode: CareMode): Result<Unit> = withContext(Dispatchers.IO) {
        val m = sharedDeviceRegistry.value.toMutableMap()
        m[deviceId]?.let {
            m[deviceId] = it.copy(mode = newMode)
            sharedDeviceRegistry.value = m
        }

        val db = firestore
        if (db != null) {
            try {
                db.collection(COLLECTION_DEVICES)
                    .document(deviceId)
                    .update("mode", newMode.name)
                    .await()
            } catch (e: Exception) {
                Log.e("CareMonitorDevice", "Failed to switch mode in cloud", e)
            }
        }
        Result.success(Unit)
    }

    /**
     * Unlink a target device from this caregiver.
     */
    suspend fun unlinkDevice(deviceId: String, monitorUserId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val m = sharedDeviceRegistry.value.toMutableMap()
        m[deviceId]?.let {
            m[deviceId] = it.copy(pairedMonitorIds = it.pairedMonitorIds - monitorUserId)
            sharedDeviceRegistry.value = m
        }

        val db = firestore
        if (db != null) {
            try {
                db.collection(COLLECTION_DEVICES)
                    .document(deviceId)
                    .update("pairedMonitorIds", FieldValue.arrayRemove(monitorUserId))
                    .await()
            } catch (e: Exception) {
                Log.e("CareMonitorDevice", "Failed to unlink device in cloud", e)
            }
        }
        Result.success(Unit)
    }

    /**
     * Erases all user records and devices in Firestore (Google Play & Privacy compliance).
     */
    suspend fun deleteAllUserData(monitorUserId: String): Result<Unit> = withContext(Dispatchers.IO) {
        sharedDeviceRegistry.value = emptyMap()
        val db = firestore
        if (db != null && monitorUserId.isNotBlank()) {
            try {
                val snap = db.collection(COLLECTION_DEVICES)
                    .whereArrayContains("pairedMonitorIds", monitorUserId)
                    .get()
                    .await()

                for (doc in snap.documents) {
                    val dev = CareDevice.fromMap(doc.id, doc.data ?: emptyMap())
                    if (dev.ownerUserId == monitorUserId || dev.pairedMonitorIds.size <= 1) {
                        doc.reference.delete().await()
                    } else {
                        doc.reference.update("pairedMonitorIds", FieldValue.arrayRemove(monitorUserId)).await()
                    }
                }
            } catch (e: Exception) {
                Log.e("CareMonitorDevice", "Error during deleteAllUserData", e)
            }
        }
        Result.success(Unit)
    }
}
