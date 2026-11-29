package com.example.data.repository

import android.util.Log
import com.example.data.model.CareActiveRequest
import com.example.data.model.CareDevice
import com.example.data.model.CareLogEntry
import com.example.data.model.CareMessage
import com.example.data.model.CareMode
import com.example.data.model.CareReminderCard
import com.example.data.model.CaregiverMember
import com.example.data.model.MedicineSchedule
import com.example.data.model.PairRequest
import com.example.util.NumberUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.Locale
import com.example.i18n.str
import com.example.R

/**
 * Cloud Firestore device repository.
 *
 * Every request goes through the Firestore SDK, so it carries the signed-in user's
 * credentials and is checked by `firestore.rules`:
 *
 *   devices/{deviceId}                      deviceId == anonymous uid of the target phone
 *   devices/{deviceId}/pairRequests/{uid}   caregiver asks to pair; the target phone checks
 *                                           the code and approves it by itself
 *   devices/{deviceId}/messages|logs|medicines|team
 *   pairing_codes/{code}                    short-lived code -> deviceId
 */
class DeviceRepository {

    private val firestore: FirebaseFirestore? by lazy {
        try {
            FirebaseFirestore.getInstance()
        } catch (e: Exception) {
            Log.e(TAG, "Could not get FirebaseFirestore instance", e)
            null
        }
    }

    private val currentUid: String?
        get() = try { FirebaseAuth.getInstance().currentUser?.uid } catch (_: Exception) { null }

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val TAG = "CareMonitorDevice"
        const val COLLECTION_DEVICES = "devices"
        const val COLLECTION_CODES = "pairing_codes"
        const val SUB_MESSAGES = "messages"
        const val SUB_LOGS = "logs"
        const val SUB_REQUESTS = "pairRequests"
        const val SUB_TEAM = "team"
        const val SUB_MEDICINES = "medicines"

        /** Pairing codes are valid for 10 minutes. */
        const val PAIRING_CODE_TTL_MS = 10 * 60 * 1000L

        /** A code with less time than this left is replaced instead of being shown again. */
        private const val MIN_CODE_LIFETIME_MS = 3 * 60 * 1000L

        private const val MESSAGE_LIMIT = 200L
        private const val INLINE_IMAGE_MAX_CHARS = 400_000
        private const val LOG_LIMIT = 300L

        // In-memory cache for fast, reactive UI updates
        val sharedDeviceRegistry = MutableStateFlow<Map<String, CareDevice>>(emptyMap())
        val sharedMessagesRegistry = MutableStateFlow<Map<String, List<CareMessage>>>(emptyMap())
        val sharedLogsRegistry = MutableStateFlow<Map<String, List<CareLogEntry>>>(emptyMap())
    }

    private fun deviceDoc(deviceId: String): DocumentReference? =
        firestore?.collection(COLLECTION_DEVICES)?.document(deviceId)

    private fun sub(deviceId: String, name: String): CollectionReference? =
        deviceDoc(deviceId)?.collection(name)

    private fun cacheDevice(deviceId: String, transform: (CareDevice) -> CareDevice) {
        val current = sharedDeviceRegistry.value[deviceId] ?: return
        val m = sharedDeviceRegistry.value.toMutableMap()
        m[deviceId] = transform(current)
        sharedDeviceRegistry.value = m
    }

    // ------------------------------------------------------------------ target

    /**
     * Target device registers itself and publishes a fresh, short-lived pairing code.
     * [deviceId] must be the target's own Firebase Auth uid.
     */
    suspend fun registerTargetDevice(
        deviceId: String,
        initialMode: CareMode,
        forceNewCode: Boolean = false
    ): Result<CareDevice> = withContext(Dispatchers.IO) {
        val db = firestore ?: return@withContext Result.failure(Exception(str(R.string.firebase_not_ready)))
        if (deviceId.isBlank()) return@withContext Result.failure(Exception(str(R.string.no_device_identity)))

        val random = SecureRandom()
        val expiresAt = System.currentTimeMillis() + PAIRING_CODE_TTL_MS

        try {
            val ref = db.collection(COLLECTION_DEVICES).document(deviceId)
            val existingSnap = try { ref.get().await() } catch (_: Exception) { null }
            val existing = existingSnap?.takeIf { it.exists() }?.let { CareDevice.fromMap(it.id, it.data ?: emptyMap()) }

            // Keep the code on screen while it is still valid. Replacing it every time the
            // screen reloads (after a permission prompt, for example) used to invalidate the
            // code the caregiver was typing, so the pairing request never arrived.
            val now = System.currentTimeMillis()
            val reusable = !forceNewCode && existing != null &&
                existing.pairingCode.isNotBlank() &&
                existing.pairingCodeExpiresAt - now > MIN_CODE_LIFETIME_MS &&
                codeStillPublished(existing.pairingCode, deviceId)
            if (reusable && existing != null) {
                val fields = mutableMapOf<String, Any>(
                    "deviceId" to deviceId,
                    "lastHeartbeat" to now,
                    "isOnline" to true
                )
                if (existing.pairedMonitorIds.isEmpty()) fields["mode"] = initialMode.name
                ref.set(fields, SetOptions.merge()).await()
                val device = existing.copy(lastHeartbeat = now, isOnline = true)
                val map = sharedDeviceRegistry.value.toMutableMap()
                map[deviceId] = device
                sharedDeviceRegistry.value = map
                return@withContext Result.success(device)
            }

            // Remove the previous code so it cannot be reused.
            existing?.pairingCode?.takeIf { it.isNotBlank() }?.let { old ->
                try { db.collection(COLLECTION_CODES).document(old).delete().await() } catch (_: Exception) {}
            }

            // Publish a new code (retry on the rare collision with another device's code).
            var code = ""
            for (attempt in 0 until 5) {
                val candidate = String.format(Locale.US, "%06d", 100000 + random.nextInt(900000))
                try {
                    db.collection(COLLECTION_CODES).document(candidate).set(
                        mapOf(
                            "deviceId" to deviceId,
                            "expiresAt" to expiresAt,
                            "createdAt" to System.currentTimeMillis()
                        )
                    ).await()
                    code = candidate
                    break
                } catch (e: Exception) {
                    Log.w(TAG, "Pairing code collision or error, retrying: ${e.message}")
                }
            }
            if (code.isBlank()) return@withContext Result.failure(Exception(str(R.string.pair_code_create_failed)))

            // Only target-owned fields are written; caregivers are never overwritten.
            // Mode (child / elder) and pause are chosen by the caregiver once paired, so they
            // are only written for a phone that nobody has paired with yet.
            val fields = mutableMapOf<String, Any>(
                "deviceId" to deviceId,
                "pairingCode" to code,
                "pairingCodeExpiresAt" to expiresAt,
                "lastHeartbeat" to System.currentTimeMillis(),
                "isOnline" to true
            )
            if (existing == null || existing.pairedMonitorIds.isEmpty()) {
                fields["mode"] = initialMode.name
                fields["isMonitoringActive"] = true
            }
            if (existing == null) {
                fields["name"] = str(R.string.target_device_default_name)
                fields["pairedMonitorIds"] = emptyList<String>()
            }
            ref.set(fields, SetOptions.merge()).await()

            val base = existing ?: CareDevice(deviceId = deviceId, name = str(R.string.target_device_default_name))
            val device = base.copy(
                mode = if (base.pairedMonitorIds.isEmpty()) initialMode else base.mode,
                pairingCode = code,
                pairingCodeExpiresAt = expiresAt,
                lastHeartbeat = System.currentTimeMillis(),
                isMonitoringActive = if (base.pairedMonitorIds.isEmpty()) true else base.isMonitoringActive
            )
            val map = sharedDeviceRegistry.value.toMutableMap()
            map[deviceId] = device
            sharedDeviceRegistry.value = map
            Result.success(device)
        } catch (e: Exception) {
            Log.e(TAG, "registerTargetDevice failed", e)
            Result.failure(Exception(str(R.string.register_failed_reason, e.localizedMessage.orEmpty()), e))
        }
    }

    /**
     * Target observes caregivers' pairing requests. A listener error (no network yet, token
     * not refreshed) used to end the listener for good; now it reconnects. Timestamps come
     * from the caregiver's clock, so they are not compared with this phone's clock.
     */
    fun observePairRequests(deviceId: String): Flow<List<PairRequest>> = callbackFlow {
        val col = sub(deviceId, SUB_REQUESTS)
        var reg: ListenerRegistration? = null
        if (col != null && deviceId.isNotBlank()) {
            reg = col.addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Pair requests listener: ${err.message}")
                    close(err)
                    return@addSnapshotListener
                }
                val items = snap?.documents
                    ?.map { PairRequest.fromMap(it.data ?: emptyMap()) }
                    ?.filter { it.monitorUid.isNotBlank() }
                    ?.sortedBy { it.createdAt }
                    ?: emptyList()
                trySend(items)
            }
        } else {
            trySend(emptyList())
        }
        awaitClose { reg?.remove() }
    }.retryWhen { cause, attempt ->
        Log.w(TAG, "Pair requests listener restarting (${attempt + 1}): ${cause.message}")
        delay(minOf(30_000L, 2_000L * (attempt + 1)))
        true
    }

    private val autoApproveJobs = mutableMapOf<String, Job>()
    private val _pairingApproved = MutableSharedFlow<PairRequest>(extraBufferCapacity = 4)

    /** Emits each caregiver that this phone has just linked with. */
    val pairingApproved: SharedFlow<PairRequest> = _pairingApproved.asSharedFlow()

    /**
     * The target phone is a communication panel, not an admin: a request that carries this
     * phone's valid code is approved automatically, with no dialog to miss. Called from the
     * screen and from the background service, so it works with the app closed. Idempotent.
     */
    @Synchronized
    fun startAutoApprovingPairRequests(deviceId: String) {
        if (deviceId.isBlank() || autoApproveJobs[deviceId]?.isActive == true) return
        autoApproveJobs.keys.filter { it != deviceId }.forEach { autoApproveJobs.remove(it)?.cancel() }
        autoApproveJobs[deviceId] = ioScope.launch {
            observePairRequests(deviceId).collect { requests ->
                for (req in requests) {
                    val valid = isRequestCodeValid(deviceId, req) ?: continue // offline: retry on next snapshot
                    if (valid) {
                        approvePairRequest(deviceId, req).onSuccess { _pairingApproved.tryEmit(req) }
                    } else {
                        // Wrong or replaced code: drop it so the caregiver can try again.
                        Log.w(TAG, "Ignoring pairing request with a code this phone did not issue")
                        rejectPairRequest(deviceId, req)
                    }
                }
            }
        }
    }

    /** null when it could not be checked (offline). */
    private suspend fun isRequestCodeValid(deviceId: String, req: PairRequest): Boolean? {
        val db = firestore ?: return null
        if (req.code.isBlank()) return false
        return try {
            val dev = db.collection(COLLECTION_DEVICES).document(deviceId).get().await()
            if (req.monitorUid in (dev.get("pairedMonitorIds") as? List<*>).orEmpty()) return true
            dev.getString("pairingCode") == req.code || codeStillPublished(req.code, deviceId)
        } catch (e: Exception) {
            Log.w(TAG, "Could not check pairing code: ${e.message}")
            null
        }
    }

    /** True while pairing_codes/{code} still points at this device. */
    private suspend fun codeStillPublished(code: String, deviceId: String): Boolean = try {
        val snap = firestore?.collection(COLLECTION_CODES)?.document(code)?.get()?.await()
        snap != null && snap.exists() && snap.getString("deviceId") == deviceId
    } catch (_: Exception) {
        false
    }

    /** Target approves a caregiver: adds it to pairedMonitorIds and retires the code. */
    suspend fun approvePairRequest(deviceId: String, request: PairRequest): Result<Unit> = withContext(Dispatchers.IO) {
        val db = firestore ?: return@withContext Result.failure(Exception(str(R.string.firebase_not_ready)))
        try {
            val ref = db.collection(COLLECTION_DEVICES).document(deviceId)
            val snap = ref.get().await()
            val dev = CareDevice.fromMap(deviceId, snap.data ?: emptyMap())
            val updates = mutableMapOf<String, Any>(
                "pairedMonitorIds" to FieldValue.arrayUnion(request.monitorUid),
                "memberEmails.${request.monitorUid}" to request.email
            )
            if (dev.ownerUserId.isBlank()) {
                updates["ownerUserId"] = request.monitorUid
                if (request.nickname.isNotBlank()) updates["name"] = request.nickname
            }
            ref.update(updates).await()
            ref.collection(SUB_REQUESTS).document(request.monitorUid).delete().await()
            if (dev.pairingCode.isNotBlank()) {
                try { db.collection(COLLECTION_CODES).document(dev.pairingCode).delete().await() } catch (_: Exception) {}
            }
            publishLogEntry(
                CareLogEntry(
                    deviceId = deviceId,
                    eventType = "PAIRING",
                    title = str(R.string.log_caregiver_approved),
                    details = request.email
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "approvePairRequest failed", e)
            Result.failure(e)
        }
    }

    suspend fun rejectPairRequest(deviceId: String, request: PairRequest): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            sub(deviceId, SUB_REQUESTS)?.document(request.monitorUid)?.delete()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------------- monitor

    /**
     * Caregiver asks to pair with a target via its 6-digit code. The target phone has to
     * approve the request before the caregiver can see any of its data.
     */
    suspend fun pairWithCode(
        monitorUserId: String,
        inputCode: String,
        customName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val db = firestore ?: return@withContext Result.failure(Exception(str(R.string.firebase_not_ready)))
        val cleanCode = NumberUtils.normalizeDigits(inputCode.trim())
        if (cleanCode.length != 6) {
            return@withContext Result.failure(Exception(str(R.string.code_must_be_6)))
        }
        try {
            val codeDoc = db.collection(COLLECTION_CODES).document(cleanCode).get().await()
            val targetId = codeDoc.getString("deviceId")
            val expiresAt = codeDoc.getLong("expiresAt") ?: 0L
            if (!codeDoc.exists() || targetId.isNullOrBlank()) {
                return@withContext Result.failure(Exception(str(R.string.pair_code_invalid)))
            }
            if (expiresAt < System.currentTimeMillis()) {
                return@withContext Result.failure(Exception(str(R.string.pair_code_expired)))
            }
            val email = try { FirebaseAuth.getInstance().currentUser?.email } catch (_: Exception) { null } ?: ""
            val request = PairRequest(
                monitorUid = monitorUserId,
                email = email,
                code = cleanCode,
                nickname = customName,
                createdAt = System.currentTimeMillis()
            )
            db.collection(COLLECTION_DEVICES).document(targetId)
                .collection(SUB_REQUESTS).document(monitorUserId)
                .set(request.toMap()).await()
            Result.success(targetId)
        } catch (e: Exception) {
            Log.e(TAG, "pairWithCode failed", e)
            Result.failure(Exception(str(R.string.pair_request_failed, e.localizedMessage.orEmpty()), e))
        }
    }

    // --------------------------------------------------------------- messages

    private val storage: com.google.firebase.storage.FirebaseStorage? by lazy {
        try { com.google.firebase.storage.FirebaseStorage.getInstance() } catch (_: Exception) { null }
    }

    /**
     * Uploads a voice note or photo to Firebase Storage under devices/{deviceId}/media/
     * and returns its download URL. Returns null if Storage is unavailable.
     */
    private suspend fun uploadMedia(deviceId: String, name: String, base64: String, contentType: String): String? {
        val st = storage ?: return null
        return try {
            val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
            val ref = st.reference.child("devices/$deviceId/media/$name")
            val meta = com.google.firebase.storage.StorageMetadata.Builder().setContentType(contentType).build()
            // Without a Storage bucket (it needs the Blaze plan) the upload can hang: give up
            // after 25 seconds and keep the inline copy instead.
            kotlinx.coroutines.withTimeoutOrNull(25_000L) {
                ref.putBytes(bytes, meta).await()
                ref.downloadUrl.await().toString()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Media upload failed, keeping inline copy: ${e.message}")
            null
        }
    }

    suspend fun sendMessage(message: CareMessage): Result<Unit> = withContext(Dispatchers.IO) {
        val col = sub(message.deviceId, SUB_MESSAGES) ?: return@withContext Result.failure(Exception(str(R.string.firebase_not_ready)))
        val uid = currentUid ?: return@withContext Result.failure(Exception(str(R.string.not_signed_in)))
        val id = message.id.ifBlank { col.document().id }

        // Firestore documents are limited to 1 MB, so media goes to Storage.
        var msg = message.copy(id = id, senderId = uid) // rules require senderId == signed-in user
        msg.audioBase64?.takeIf { it.isNotBlank() }?.let { b64 ->
            uploadMedia(msg.deviceId, "$id.m4a", b64, "audio/mp4")?.let { url ->
                msg = msg.copy(audioUrl = url, audioBase64 = null)
            }
        }
        msg.imageBase64?.takeIf { it.isNotBlank() }?.let { b64 ->
            val url = uploadMedia(msg.deviceId, "$id.jpg", b64, "image/jpeg")
            msg = if (url != null) msg.copy(imageUrl = url, imageBase64 = null)
            // Inline fallback must stay under Firestore's 1 MB document limit.
            else if (b64.length > INLINE_IMAGE_MAX_CHARS) msg.copy(imageBase64 = com.example.tools.ImageShrink.base64Jpeg(b64))
            else msg
        }

        val list = sharedMessagesRegistry.value[msg.deviceId]?.toMutableList() ?: mutableListOf()
        if (list.none { it.id == msg.id }) {
            list.add(0, msg)
            val m = sharedMessagesRegistry.value.toMutableMap()
            m[msg.deviceId] = list
            sharedMessagesRegistry.value = m
        }

        try {
            col.document(msg.id).set(msg.toMap()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "sendMessage failed", e)
            Result.failure(e)
        }
    }

    /** Push-to-talk clip delivered through the device document. */
    suspend fun sendLiveIntercomAudio(deviceId: String, senderRole: String, base64Audio: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val url = uploadMedia(deviceId, "intercom_$now.m4a", base64Audio, "audio/mp4")
            val fields = if (url != null) {
                mapOf<String, Any?>("liveIntercomUrl" to url, "liveIntercomAudio" to null,
                    "liveIntercomSender" to senderRole, "liveIntercomTimestamp" to now)
            } else {
                mapOf<String, Any?>("liveIntercomAudio" to base64Audio, "liveIntercomUrl" to null,
                    "liveIntercomSender" to senderRole, "liveIntercomTimestamp" to now)
            }
            deviceDoc(deviceId)?.update(fields)?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "sendLiveIntercomAudio failed", e)
            Result.failure(e)
        }
    }

    fun observeMessages(deviceId: String): Flow<List<CareMessage>> = callbackFlow {
        trySend(sharedMessagesRegistry.value[deviceId] ?: emptyList())
        var reg: ListenerRegistration? = null
        val col = sub(deviceId, SUB_MESSAGES)
        if (col != null && deviceId.isNotBlank()) {
            reg = col.orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(MESSAGE_LIMIT)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "Messages listener warning: ${err.message}")
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val items = snap.documents.map { CareMessage.fromMap(it.id, it.data ?: emptyMap()) }
                        val m = sharedMessagesRegistry.value.toMutableMap()
                        m[deviceId] = items
                        sharedMessagesRegistry.value = m
                        trySend(items)
                    }
                }
        }
        awaitClose { reg?.remove() }
    }

    // ------------------------------------------------------------------- logs

    fun observeLogs(deviceId: String): Flow<List<CareLogEntry>> = callbackFlow {
        trySend(sharedLogsRegistry.value[deviceId] ?: emptyList())
        var reg: ListenerRegistration? = null
        val col = sub(deviceId, SUB_LOGS)
        if (col != null && deviceId.isNotBlank()) {
            reg = col.orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(LOG_LIMIT)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w(TAG, "Logs listener warning: ${err.message}")
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        val items = snap.documents.map { CareLogEntry.fromMap(it.id, it.data ?: emptyMap()) }
                        val m = sharedLogsRegistry.value.toMutableMap()
                        m[deviceId] = items
                        sharedLogsRegistry.value = m
                        trySend(items)
                    }
                }
        }
        awaitClose { reg?.remove() }
    }

    suspend fun publishLogEntry(log: CareLogEntry): Result<Unit> = withContext(Dispatchers.IO) {
        val col = sub(log.deviceId, SUB_LOGS) ?: return@withContext Result.failure(Exception(str(R.string.firebase_not_ready)))
        val entry = log.copy(id = log.id.ifBlank { col.document().id })
        val currentList = sharedLogsRegistry.value[entry.deviceId]?.toMutableList() ?: mutableListOf()
        if (currentList.none { it.id == entry.id }) {
            currentList.add(0, entry)
            val m = sharedLogsRegistry.value.toMutableMap()
            m[entry.deviceId] = currentList
            sharedLogsRegistry.value = m
        }
        try {
            col.document(entry.id).set(entry.toMap()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "publishLogEntry failed: ${e.message}")
            Result.failure(e)
        }
    }

    // ------------------------------------------------------- requests / alerts

    suspend fun publishActiveRequest(deviceId: String, request: CareActiveRequest): Result<Unit> = withContext(Dispatchers.IO) {
        cacheDevice(deviceId) { it.copy(activeRequest = request) }
        try {
            deviceDoc(deviceId)?.update("activeRequest", request.toMap())?.await()
            publishLogEntry(
                CareLogEntry(
                    deviceId = deviceId,
                    eventType = "REQUEST",
                    title = str(R.string.help_request, request.title),
                    details = request.details
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error publishing active request", e)
            Result.failure(e)
        }
    }

    suspend fun resolveActiveRequest(deviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        cacheDevice(deviceId) { it.copy(activeRequest = null) }
        try {
            deviceDoc(deviceId)?.update("activeRequest", null)?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error resolving active request", e)
            Result.failure(e)
        }
    }

    suspend fun notifyCompletion(deviceId: String, taskTitle: String): Result<Unit> = withContext(Dispatchers.IO) {
        val alert = str(R.string.task_done, taskTitle)
        cacheDevice(deviceId) { it.copy(latestCompletionAlert = alert) }
        try {
            deviceDoc(deviceId)?.update("latestCompletionAlert", alert)?.await()
            publishLogEntry(
                CareLogEntry(
                    deviceId = deviceId,
                    eventType = "MEDICINE",
                    title = str(R.string.log_task_confirmed),
                    details = taskTitle
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error notifying completion", e)
            Result.failure(e)
        }
    }

    suspend fun clearCompletionAlert(deviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        cacheDevice(deviceId) { it.copy(latestCompletionAlert = null) }
        try {
            deviceDoc(deviceId)?.update("latestCompletionAlert", null)?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------------- devices

    fun observeTargetDevice(deviceId: String): Flow<CareDevice?> = callbackFlow {
        trySend(sharedDeviceRegistry.value[deviceId])
        var registration: ListenerRegistration? = null
        val ref = deviceDoc(deviceId)
        if (ref != null && deviceId.isNotBlank()) {
            registration = ref.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Snapshot error on target device: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    val dev = CareDevice.fromMap(snapshot.id, snapshot.data ?: emptyMap())
                    val m = sharedDeviceRegistry.value.toMutableMap()
                    m[deviceId] = dev
                    sharedDeviceRegistry.value = m
                    trySend(dev)
                }
            }
        }
        awaitClose { registration?.remove() }
    }

    fun observeMonitoredDevices(monitorUserId: String): Flow<List<CareDevice>> = callbackFlow {
        val db = firestore
        var registration: ListenerRegistration? = null

        if (db != null && monitorUserId.isNotBlank()) {
            registration = db.collection(COLLECTION_DEVICES)
                .whereArrayContains("pairedMonitorIds", monitorUserId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w(TAG, "Monitored devices snapshot note: ${error.message}")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val devices = snapshot.documents.map { CareDevice.fromMap(it.id, it.data ?: emptyMap()) }
                        val m = sharedDeviceRegistry.value.toMutableMap()
                        devices.forEach { m[it.deviceId] = it }
                        sharedDeviceRegistry.value = m
                        trySend(devices)
                    }
                }
        } else {
            trySend(emptyList())
        }
        awaitClose { registration?.remove() }
    }

    /** Telemetry from the target's sensors. */
    fun updateDeviceTelemetry(
        deviceId: String,
        currentDb: Int,
        movementStatus: String,
        isFallDetected: Boolean,
        batteryPct: Int,
        isCharging: Boolean,
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        isCrying: Boolean = false
    ) {
        cacheDevice(deviceId) { current ->
            current.copy(
                currentDb = currentDb,
                movementStatus = movementStatus,
                isFallDetected = isFallDetected,
                batteryLevel = batteryPct,
                isCharging = isCharging,
                isCrying = isCrying,
                latitude = if (latitude != 0.0) latitude else current.latitude,
                longitude = if (longitude != 0.0) longitude else current.longitude,
                lastHeartbeat = System.currentTimeMillis()
            )
        }
        val ref = deviceDoc(deviceId) ?: return
        ioScope.launch {
            try {
                val updateFields = mutableMapOf<String, Any>(
                    "currentDb" to currentDb,
                    "movementStatus" to movementStatus,
                    "isFallDetected" to isFallDetected,
                    "batteryLevel" to batteryPct,
                    "isCharging" to isCharging,
                    "isCrying" to isCrying,
                    "isOnline" to true,
                    "lastHeartbeat" to System.currentTimeMillis()
                )
                if (latitude != 0.0 && longitude != 0.0) {
                    updateFields["latitude"] = latitude
                    updateFields["longitude"] = longitude
                }
                ref.update(updateFields).await()
            } catch (e: Exception) {
                Log.w(TAG, "Telemetry update failed: ${e.message}")
            }
        }
    }

    /** Writes settings/state fields on a device document (target, or caregivers with settings permission). */
    suspend fun updateTargetFields(deviceId: String, fields: Map<String, Any?>): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            deviceDoc(deviceId)?.update(fields)?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "updateTargetFields failed: ${e.message}")
            Result.failure(e)
        }
    }

    /** Target uploads an approved photo and publishes its URL. */
    suspend fun uploadSnapshot(deviceId: String, base64Jpeg: String): Result<String> = withContext(Dispatchers.IO) {
        val url = uploadMedia(deviceId, "snapshot_${System.currentTimeMillis()}.jpg", base64Jpeg, "image/jpeg")
            ?: return@withContext Result.failure(Exception(str(R.string.photo_upload_failed)))
        try {
            deviceDoc(deviceId)?.update("latestSnapshotUrl", url)?.await()
            publishLogEntry(CareLogEntry(deviceId = deviceId, eventType = "SNAPSHOT", title = str(R.string.log_snapshot), details = str(R.string.log_snapshot_details)))
            Result.success(url)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePatientDisplayName(deviceId: String, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        cacheDevice(deviceId) { it.copy(patientDisplayName = newName) }
        try {
            deviceDoc(deviceId)?.update("patientDisplayName", newName)?.await()
            publishLogEntry(
                CareLogEntry(
                    deviceId = deviceId,
                    eventType = "SETTINGS",
                    title = str(R.string.log_name_updated),
                    details = str(R.string.log_name_set_to, newName)
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "updatePatientDisplayName failed", e)
            Result.failure(e)
        }
    }

    suspend fun sendReminderCard(deviceId: String, card: CareReminderCard): Result<Unit> = withContext(Dispatchers.IO) {
        cacheDevice(deviceId) { it.copy(activeReminderCard = card) }
        try {
            deviceDoc(deviceId)?.update("activeReminderCard", card.toMap())?.await()
            publishLogEntry(
                CareLogEntry(
                    deviceId = deviceId,
                    eventType = "REMINDER",
                    title = str(R.string.log_reminder_sent, card.title),
                    details = card.message
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "sendReminderCard failed", e)
            Result.failure(e)
        }
    }

    suspend fun dismissReminderCard(deviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        cacheDevice(deviceId) { it.copy(activeReminderCard = null) }
        try {
            deviceDoc(deviceId)?.update("activeReminderCard", null)?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun switchCareMode(deviceId: String, newMode: CareMode): Result<Unit> = withContext(Dispatchers.IO) {
        cacheDevice(deviceId) { it.copy(mode = newMode) }
        try {
            deviceDoc(deviceId)?.update("mode", newMode.name)?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to switch mode in cloud", e)
            Result.failure(e)
        }
    }

    /** Caregiver removes only itself from a device. */
    suspend fun unlinkDevice(deviceId: String, monitorUserId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val m = sharedDeviceRegistry.value.toMutableMap()
        m.remove(deviceId)
        sharedDeviceRegistry.value = m
        try {
            val ref = deviceDoc(deviceId) ?: return@withContext Result.failure(Exception(str(R.string.firebase_not_ready)))
            val snap = ref.get().await()
            val dev = CareDevice.fromMap(deviceId, snap.data ?: emptyMap())
            val updates = mutableMapOf<String, Any>(
                "pairedMonitorIds" to FieldValue.arrayRemove(monitorUserId),
                "memberEmails.$monitorUserId" to FieldValue.delete()
            )
            if (dev.ownerUserId == monitorUserId) {
                // Hand ownership to the next caregiver, if any.
                updates["ownerUserId"] = dev.pairedMonitorIds.firstOrNull { it != monitorUserId } ?: ""
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unlink device in cloud", e)
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------- team

    fun observeTeam(deviceId: String): Flow<List<CaregiverMember>> = callbackFlow {
        var reg: ListenerRegistration? = null
        val col = sub(deviceId, SUB_TEAM)
        if (col != null && deviceId.isNotBlank()) {
            reg = col.addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Team listener warning: ${err.message}")
                    return@addSnapshotListener
                }
                trySend(snap?.documents?.map { CaregiverMember.fromMap(it.id, it.data ?: emptyMap()) } ?: emptyList())
            }
        } else {
            trySend(emptyList())
        }
        awaitClose { reg?.remove() }
    }

    /**
     * Owner assigns a role, permissions, and access duration to a caregiver who has
     * already paired with the device.
     */
    suspend fun saveTeamMember(deviceId: String, member: CaregiverMember): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val ref = deviceDoc(deviceId) ?: return@withContext Result.failure(Exception(str(R.string.firebase_not_ready)))
            ref.collection(SUB_TEAM).document(member.userId).set(member.toMap()).await()
            ref.update("memberExpiry.${member.userId}", member.expiresAt).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "saveTeamMember failed", e)
            Result.failure(e)
        }
    }

    /** Owner removes a caregiver's role and access. */
    suspend fun removeTeamMember(deviceId: String, memberUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val ref = deviceDoc(deviceId) ?: return@withContext Result.failure(Exception(str(R.string.firebase_not_ready)))
            ref.collection(SUB_TEAM).document(memberUid).delete().await()
            ref.update(
                mapOf(
                    "pairedMonitorIds" to FieldValue.arrayRemove(memberUid),
                    "memberEmails.$memberUid" to FieldValue.delete(),
                    "memberExpiry.$memberUid" to FieldValue.delete()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "removeTeamMember failed", e)
            Result.failure(e)
        }
    }

    /**
     * Run by the owner's app: removes caregivers whose access duration has passed.
     * The security rules already block their reads; this also hides the device from them.
     */
    suspend fun removeExpiredMembers(device: CareDevice): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val expired = device.memberExpiry.filter { (uid, exp) ->
            exp in 1 until now && uid != device.ownerUserId && uid in device.pairedMonitorIds
        }.keys
        if (expired.isEmpty()) return@withContext Result.success(Unit)
        for (uid in expired) {
            removeTeamMember(device.deviceId, uid)
        }
        Result.success(Unit)
    }

    // -------------------------------------------------------------- medicines

    fun observeMedicines(deviceId: String): Flow<List<MedicineSchedule>> = callbackFlow {
        var reg: ListenerRegistration? = null
        val col = sub(deviceId, SUB_MEDICINES)
        if (col != null && deviceId.isNotBlank()) {
            reg = col.addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Medicines listener warning: ${err.message}")
                    return@addSnapshotListener
                }
                val items = snap?.documents
                    ?.map { MedicineSchedule.fromMap(it.id, it.data ?: emptyMap()) }
                    ?.sortedWith(compareBy({ it.timeHour }, { it.timeMinute }))
                    ?: emptyList()
                trySend(items)
            }
        } else {
            trySend(emptyList())
        }
        awaitClose { reg?.remove() }
    }

    suspend fun getMedicine(deviceId: String, medicineId: String): MedicineSchedule? = withContext(Dispatchers.IO) {
        try {
            val snap = sub(deviceId, SUB_MEDICINES)?.document(medicineId)?.get()?.await()
            if (snap != null && snap.exists()) MedicineSchedule.fromMap(snap.id, snap.data ?: emptyMap()) else null
        } catch (e: Exception) {
            Log.w(TAG, "getMedicine failed: ${e.message}")
            null
        }
    }

    suspend fun saveMedicine(medicine: MedicineSchedule): Result<MedicineSchedule> = withContext(Dispatchers.IO) {
        val col = sub(medicine.deviceId, SUB_MEDICINES) ?: return@withContext Result.failure(Exception(str(R.string.firebase_not_ready)))
        val med = medicine.copy(id = medicine.id.ifBlank { col.document().id })
        try {
            col.document(med.id).set(med.toMap()).await()
            Result.success(med)
        } catch (e: Exception) {
            Log.e(TAG, "saveMedicine failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteMedicine(deviceId: String, medicineId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            sub(deviceId, SUB_MEDICINES)?.document(medicineId)?.delete()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Target confirms a dose. */
    suspend fun markMedicineTaken(deviceId: String, medicineId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            sub(deviceId, SUB_MEDICINES)?.document(medicineId)?.update(
                mapOf("isTakenToday" to true, "lastTakenAt" to System.currentTimeMillis())
            )?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "markMedicineTaken failed", e)
            Result.failure(e)
        }
    }

    /** Target reports a dose that was not confirmed in time (caregivers get a push). */
    suspend fun reportMissedMedicine(deviceId: String, medicine: MedicineSchedule): Result<Unit> = withContext(Dispatchers.IO) {
        val text = str(R.string.medicine_not_confirmed, medicine.name, medicine.formattedTime)
        try {
            deviceDoc(deviceId)?.update(
                mapOf("missedMedicineAlert" to text, "missedMedicineAt" to System.currentTimeMillis())
            )?.await()
            publishLogEntry(
                CareLogEntry(deviceId = deviceId, eventType = "MEDICINE_MISSED", title = str(R.string.log_medicine_missed), details = text)
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------- push

    /** Stores this phone's FCM token so Cloud Functions can notify the user. */
    suspend fun saveMessagingToken(userId: String, token: String): Result<Unit> = withContext(Dispatchers.IO) {
        val db = firestore ?: return@withContext Result.failure(Exception(str(R.string.firebase_not_ready)))
        if (userId.isBlank() || token.isBlank()) return@withContext Result.failure(Exception("missing user or token"))
        try {
            db.collection("users").document(userId).collection("tokens").document(token)
                .set(mapOf("token" to token, "platform" to "android", "lang" to com.example.i18n.AppLocale.locale().language, "updatedAt" to System.currentTimeMillis()))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "saveMessagingToken failed: ${e.message}")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------------- privacy

    /** Erases the caregiver's devices (as owner) or unlinks from shared ones. */
    suspend fun deleteAllUserData(monitorUserId: String): Result<Unit> = withContext(Dispatchers.IO) {
        sharedDeviceRegistry.value = emptyMap()
        sharedMessagesRegistry.value = emptyMap()
        sharedLogsRegistry.value = emptyMap()
        val db = firestore ?: return@withContext Result.success(Unit)
        if (monitorUserId.isBlank()) return@withContext Result.success(Unit)
        try {
            val snap = db.collection(COLLECTION_DEVICES)
                .whereArrayContains("pairedMonitorIds", monitorUserId)
                .get()
                .await()
            for (doc in snap.documents) {
                val dev = CareDevice.fromMap(doc.id, doc.data ?: emptyMap())
                if (dev.ownerUserId == monitorUserId) {
                    for (subName in listOf(SUB_MESSAGES, SUB_LOGS, SUB_MEDICINES, SUB_TEAM, SUB_REQUESTS)) {
                        try {
                            val items = doc.reference.collection(subName).get().await()
                            items.documents.forEach { it.reference.delete().await() }
                        } catch (e: Exception) {
                            Log.w(TAG, "Could not clear $subName: ${e.message}")
                        }
                    }
                    doc.reference.delete().await()
                } else {
                    unlinkDevice(doc.id, monitorUserId)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error during deleteAllUserData", e)
            Result.failure(e)
        }
    }
}
