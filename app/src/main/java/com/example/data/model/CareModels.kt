package com.example.data.model

import java.util.Locale
import com.example.i18n.str
import com.example.R
import androidx.annotation.StringRes

/**
 * Operating mode for the care receiver device.
 */
enum class CareMode {
    CHILD,  // Baby / Child monitoring (crying, sleep, soothing)
    ELDER   // Patient / Senior / Special needs (mobility, visual, hearing, routine, assistance)
}

/**
 * Device role within the Care Monitor ecosystem.
 */
enum class AppRole {
    TARGET,  // Device placed with child or patient
    MONITOR  // Device carried by caregiver, parent, nurse, or doctor
}

/**
 * Multi-caregiver delegated role.
 */
enum class CaregiverRole(@StringRes val labelRes: Int) {
    OWNER(R.string.role_owner),
    NURSE(R.string.role_nurse),
    NANNY(R.string.role_nanny),
    DOCTOR(R.string.role_doctor),
    VISITOR(R.string.role_visitor);

    val label: String get() = str(labelRes)
}

/**
 * Supported UI languages.
 */
enum class AppLanguage(val code: String, val displayName: String) {
    ARABIC("ar", "العربية"),
    ENGLISH("en", "English")
}

/**
 * Standard quick accessibility request cards for patients/elders.
 */
enum class QuickRequestType(
    @StringRes val titleRes: Int,
    val iconEmoji: String,
    @StringRes val spokenPhraseRes: Int
) {
    WATER(R.string.req_water, "💧", R.string.req_water_phrase),
    BATHROOM(R.string.req_bathroom, "🚻", R.string.req_bathroom_phrase),
    SOS(R.string.req_sos, "🚨", R.string.req_sos_phrase),
    SIT_UP(R.string.req_sit_up, "🪑", R.string.req_sit_up_phrase),
    LIE_DOWN(R.string.req_lie_down, "🛏️", R.string.req_lie_down_phrase),
    TV(R.string.req_tv, "📺", R.string.req_tv_phrase),
    MEDICINE(R.string.req_medicine, "💊", R.string.req_medicine_phrase),
    FAMILY(R.string.req_family, "📞", R.string.req_family_phrase),
    FOOD(R.string.req_food, "🍲", R.string.req_food_phrase),
    COMFORT(R.string.req_comfort, "🌡️", R.string.req_comfort_phrase),
    PAIN(R.string.req_pain, "🤕", R.string.req_pain_phrase),
    CALL_ME(R.string.req_call_me, "☎️", R.string.req_call_me_phrase),
    DOCTOR(R.string.req_doctor, "🩺", R.string.req_doctor_phrase),
    WALK(R.string.req_walk, "🦯", R.string.req_walk_phrase),
    CLOTHES(R.string.req_clothes, "👕", R.string.req_clothes_phrase),
    BLANKET(R.string.req_blanket, "🛌", R.string.req_blanket_phrase),
    LIGHT(R.string.req_light, "💡", R.string.req_light_phrase),
    GLASSES(R.string.req_glasses, "👓", R.string.req_glasses_phrase),
    PRAYER(R.string.req_prayer, "🕌", R.string.req_prayer_phrase),
    COMPANY(R.string.req_company, "🤝", R.string.req_company_phrase),
    PHONE_CHARGE(R.string.req_phone_charge, "🔌", R.string.req_phone_charge_phrase);

    /** Title in the app language (also what is written to Firestore for the caregiver). */
    val title: String get() = str(titleRes)
    val spokenPhrase: String get() = str(spokenPhraseRes)
}

/**
 * Movement status codes stored in Firestore. Older app versions stored Arabic text,
 * so [label] shows unknown values as they are.
 */
object MovementStatus {
    const val STILL = "STILL"
    const val LIGHT = "LIGHT"
    const val ACTIVE = "ACTIVE"
    const val SUDDEN = "SUDDEN"
    const val FALL = "FALL"

    fun label(code: String?): String = when (code) {
        null, "", STILL -> str(R.string.move_still)
        LIGHT -> str(R.string.move_light)
        ACTIVE -> str(R.string.move_active)
        SUDDEN -> str(R.string.move_sudden)
        FALL -> str(R.string.move_fall)
        else -> code
    }
}


/**
 * Reminder card sent by Caregiver to Target phone (e.g. Water, Walk, Medicine, Blood Pressure).
 */
data class CareReminderCard(
    val id: String = "",
    val title: String = "",
    val emoji: String = "🔔",
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "title" to title,
        "emoji" to emoji,
        "message" to message,
        "timestamp" to timestamp
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): CareReminderCard? {
            if (map == null) return null
            val title = map["title"] as? String ?: return null
            return CareReminderCard(
                id = map["id"] as? String ?: "",
                title = title,
                emoji = map["emoji"] as? String ?: "🔔",
                message = map["message"] as? String ?: "",
                timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        }
    }
}

/**
 * Active urgent request displayed as a floating widget on the Caregiver device.
 */
data class CareActiveRequest(
    val type: String = "",
    val title: String = "",
    val emoji: String = "",
    val details: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isResolved: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "type" to type,
        "title" to title,
        "emoji" to emoji,
        "details" to details,
        "timestamp" to timestamp,
        "isResolved" to isResolved
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): CareActiveRequest? {
            if (map == null) return null
            val title = map["title"] as? String ?: return null
            return CareActiveRequest(
                type = map["type"] as? String ?: "",
                title = title,
                emoji = map["emoji"] as? String ?: "✋",
                details = map["details"] as? String ?: "",
                timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                isResolved = map["isResolved"] as? Boolean ?: false
            )
        }
    }
}

/**
 * Real-time Care Device state representation.
 */
data class CareDevice(
    val deviceId: String = "",
    val name: String = "",
    val patientDisplayName: String = "",
    val mode: CareMode = CareMode.CHILD,
    val ownerUserId: String = "",
    val pairedMonitorIds: List<String> = emptyList(),
    val pairingCode: String = "",
    val pairingCodeExpiresAt: Long = 0L,
    val isMonitoringActive: Boolean = true,
    val currentDb: Int = 30,
    val movementStatus: String = MovementStatus.STILL,
    val isFallDetected: Boolean = false,
    val isCrying: Boolean = false,
    val soundThresholdDb: Int = 65,
    val batteryLevel: Int = 100,
    val isCharging: Boolean = false,
    val isOnline: Boolean = true,
    val lastHeartbeat: Long = System.currentTimeMillis(),
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val latestSnapshotUrl: String? = null,
    val activeRequest: CareActiveRequest? = null,
    val activeReminderCard: CareReminderCard? = null,
    val latestCompletionAlert: String? = null,
    val liveIntercomAudio: String? = null,
    val liveIntercomSender: String? = null,
    val liveIntercomTimestamp: Long = 0L,
    val liveIntercomUrl: String? = null,
    /** A caregiver asked for a photo; the target phone asks its user before taking it. */
    val snapshotRequestAt: Long = 0L,
    val snapshotRequestedBy: String = "",
    /** Optional safe zone (elder mode): alert when the phone leaves it. */
    val geofenceLat: Double = 0.0,
    val geofenceLng: Double = 0.0,
    val geofenceRadiusM: Int = 0,
    val isOutsideGeofence: Boolean = false,
    /** Hours (0-23) during which loud-sound alerts are muted; -1 = disabled. */
    val quietHoursStart: Int = -1,
    val quietHoursEnd: Int = -1,
    /** uid -> email of every paired caregiver (written by the target when it approves a request). */
    val memberEmails: Map<String, String> = emptyMap(),
    /** uid -> access expiry in millis, 0 = never (written by the owner). */
    val memberExpiry: Map<String, Long> = emptyMap(),
    /** Latest missed-dose alert written by the target's medicine alarm. */
    val missedMedicineAlert: String? = null,
    val missedMedicineAt: Long = 0L,
    /** Latest readings from Health Connect (elder mode, only if the person allowed it). */
    val health: HealthSnapshot? = null,
    /** A caregiver asked the phone to ring loudly (to find it, or to get attention). */
    val ringRequestAt: Long = 0L,
    val ringRequestedBy: String = "",
    /** A caregiver asked for a fresh location fix. */
    val locationRequestAt: Long = 0L,
    /** Number the "Call my caregiver" button dials on the monitored phone (set by the caregiver). */
    val emergencyPhone: String = "",
    val emergencyName: String = "",
    /** Location sharing, chosen by the caregiver (the monitored phone is not an admin). */
    val shareLocation: Boolean = true,
    /** Last time the person tapped "I'm OK". */
    val lastCheckInAt: Long = 0L,
    /** A caregiver asked to hear the room for a few seconds (recorded clip, any network). */
    val listenRequestAt: Long = 0L,
    val listenRequestedBy: String = "",
    /** A caregiver asked the care panel to bring the app to the front. */
    val openAppRequestAt: Long = 0L,
    /** Keep the care panel inside the app (Android screen pinning), set by the caregiver. */
    val lockToApp: Boolean = false
) {
    /** A device that has not sent a heartbeat for 2 minutes is treated as offline. */
    fun isStale(now: Long = System.currentTimeMillis()): Boolean = now - lastHeartbeat > OFFLINE_AFTER_MS

    /** True if [hour] (0-23) falls in the quiet window, which may wrap past midnight. */
    fun isQuietHour(hour: Int): Boolean {
        if (quietHoursStart !in 0..23 || quietHoursEnd !in 0..23 || quietHoursStart == quietHoursEnd) return false
        return if (quietHoursStart < quietHoursEnd) hour in quietHoursStart until quietHoursEnd
        else hour >= quietHoursStart || hour < quietHoursEnd
    }

    val effectiveDisplayName: String
        get() = patientDisplayName.ifBlank { name.ifBlank { if (mode == CareMode.CHILD) str(R.string.the_child) else str(R.string.the_patient) } }

    fun toMap(): Map<String, Any?> = mapOf(
        "deviceId" to deviceId,
        "name" to name,
        "patientDisplayName" to patientDisplayName,
        "mode" to mode.name,
        "ownerUserId" to ownerUserId,
        "pairedMonitorIds" to pairedMonitorIds,
        "pairingCode" to pairingCode,
        "pairingCodeExpiresAt" to pairingCodeExpiresAt,
        "isMonitoringActive" to isMonitoringActive,
        "currentDb" to currentDb,
        "movementStatus" to movementStatus,
        "isFallDetected" to isFallDetected,
        "soundThresholdDb" to soundThresholdDb,
        "batteryLevel" to batteryLevel,
        "isCharging" to isCharging,
        "isOnline" to isOnline,
        "lastHeartbeat" to lastHeartbeat,
        "latitude" to latitude,
        "longitude" to longitude,
        "latestSnapshotUrl" to latestSnapshotUrl,
        "activeRequest" to activeRequest?.toMap(),
        "activeReminderCard" to activeReminderCard?.toMap(),
        "latestCompletionAlert" to latestCompletionAlert,
        "liveIntercomAudio" to liveIntercomAudio,
        "liveIntercomSender" to liveIntercomSender,
        "liveIntercomTimestamp" to liveIntercomTimestamp,
        "memberEmails" to memberEmails,
        "memberExpiry" to memberExpiry,
        "missedMedicineAlert" to missedMedicineAlert,
        "missedMedicineAt" to missedMedicineAt,
        "health" to health?.toMap(),
        "emergencyPhone" to emergencyPhone,
        "emergencyName" to emergencyName,
        "shareLocation" to shareLocation,
        "lastCheckInAt" to lastCheckInAt
    )

    companion object {
        const val OFFLINE_AFTER_MS = 2 * 60 * 1000L
        const val LOW_BATTERY_PCT = 15

        @Suppress("UNCHECKED_CAST")
        fun fromMap(id: String, map: Map<String, Any?>): CareDevice {
            val modeStr = map["mode"] as? String ?: CareMode.CHILD.name
            val mode = try { CareMode.valueOf(modeStr) } catch (_: Exception) { CareMode.CHILD }
            val monitors = (map["pairedMonitorIds"] as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val reqMap = map["activeRequest"] as? Map<String, Any?>
            val cardMap = map["activeReminderCard"] as? Map<String, Any?>

            return CareDevice(
                deviceId = id,
                name = map["name"] as? String ?: "",
                patientDisplayName = map["patientDisplayName"] as? String ?: "",
                mode = mode,
                ownerUserId = map["ownerUserId"] as? String ?: "",
                pairedMonitorIds = monitors,
                pairingCode = map["pairingCode"] as? String ?: "",
                pairingCodeExpiresAt = (map["pairingCodeExpiresAt"] as? Number)?.toLong() ?: 0L,
                isMonitoringActive = map["isMonitoringActive"] as? Boolean ?: true,
                currentDb = (map["currentDb"] as? Number)?.toInt() ?: 30,
                movementStatus = map["movementStatus"] as? String ?: MovementStatus.STILL,
                isFallDetected = map["isFallDetected"] as? Boolean ?: false,
                isCrying = map["isCrying"] as? Boolean ?: false,
                soundThresholdDb = (map["soundThresholdDb"] as? Number)?.toInt() ?: 65,
                batteryLevel = (map["batteryLevel"] as? Number)?.toInt() ?: 100,
                isCharging = map["isCharging"] as? Boolean ?: false,
                isOnline = map["isOnline"] as? Boolean ?: true,
                lastHeartbeat = (map["lastHeartbeat"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                latitude = (map["latitude"] as? Number)?.toDouble() ?: 0.0,
                longitude = (map["longitude"] as? Number)?.toDouble() ?: 0.0,
                latestSnapshotUrl = map["latestSnapshotUrl"] as? String,
                activeRequest = CareActiveRequest.fromMap(reqMap),
                activeReminderCard = CareReminderCard.fromMap(cardMap),
                latestCompletionAlert = map["latestCompletionAlert"] as? String,
                liveIntercomAudio = map["liveIntercomAudio"] as? String,
                liveIntercomSender = map["liveIntercomSender"] as? String,
                liveIntercomTimestamp = (map["liveIntercomTimestamp"] as? Number)?.toLong() ?: 0L,
                liveIntercomUrl = map["liveIntercomUrl"] as? String,
                snapshotRequestAt = (map["snapshotRequestAt"] as? Number)?.toLong() ?: 0L,
                snapshotRequestedBy = map["snapshotRequestedBy"] as? String ?: "",
                health = HealthSnapshot.fromMap(map["health"] as? Map<String, Any?>),
                geofenceLat = (map["geofenceLat"] as? Number)?.toDouble() ?: 0.0,
                geofenceLng = (map["geofenceLng"] as? Number)?.toDouble() ?: 0.0,
                geofenceRadiusM = (map["geofenceRadiusM"] as? Number)?.toInt() ?: 0,
                isOutsideGeofence = map["isOutsideGeofence"] as? Boolean ?: false,
                quietHoursStart = (map["quietHoursStart"] as? Number)?.toInt() ?: -1,
                quietHoursEnd = (map["quietHoursEnd"] as? Number)?.toInt() ?: -1,
                memberEmails = (map["memberEmails"] as? Map<*, *>)
                    ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                    ?.toMap() ?: emptyMap(),
                memberExpiry = (map["memberExpiry"] as? Map<*, *>)
                    ?.mapNotNull { (k, v) -> if (k is String && v is Number) k to v.toLong() else null }
                    ?.toMap() ?: emptyMap(),
                missedMedicineAlert = map["missedMedicineAlert"] as? String,
                missedMedicineAt = (map["missedMedicineAt"] as? Number)?.toLong() ?: 0L,
                ringRequestAt = (map["ringRequestAt"] as? Number)?.toLong() ?: 0L,
                ringRequestedBy = map["ringRequestedBy"] as? String ?: "",
                locationRequestAt = (map["locationRequestAt"] as? Number)?.toLong() ?: 0L,
                emergencyPhone = map["emergencyPhone"] as? String ?: "",
                emergencyName = map["emergencyName"] as? String ?: "",
                shareLocation = map["shareLocation"] as? Boolean ?: true,
                lastCheckInAt = (map["lastCheckInAt"] as? Number)?.toLong() ?: 0L,
                listenRequestAt = (map["listenRequestAt"] as? Number)?.toLong() ?: 0L,
                listenRequestedBy = map["listenRequestedBy"] as? String ?: "",
                openAppRequestAt = (map["openAppRequestAt"] as? Number)?.toLong() ?: 0L,
                lockToApp = map["lockToApp"] as? Boolean ?: false
            )
        }
    }
}

/**
 * A caregiver's request to pair with a target device. The target phone approves it by
 * itself when the code is the one it is showing.
 */
data class PairRequest(
    val monitorUid: String = "",
    val email: String = "",
    val code: String = "",
    val nickname: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "monitorUid" to monitorUid,
        "email" to email,
        "code" to code,
        "nickname" to nickname,
        "createdAt" to createdAt
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): PairRequest = PairRequest(
            monitorUid = map["monitorUid"] as? String ?: "",
            email = map["email"] as? String ?: "",
            code = map["code"] as? String ?: "",
            nickname = map["nickname"] as? String ?: "",
            createdAt = (map["createdAt"] as? Number)?.toLong() ?: 0L
        )
    }
}

/**
 * Quick voice, text, or photo message exchanged between patient/child and monitor.
 */
data class CareMessage(
    val id: String = "",
    val deviceId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "PATIENT", // PATIENT, CAREGIVER
    val text: String = "",
    val audioBase64: String? = null,
    val audioDurationSeconds: Int = 0,
    val imageBase64: String? = null,
    val isAutoPlay: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    /** Media stored in Firebase Storage (new messages); base64 fields remain for old ones. */
    val audioUrl: String? = null,
    val imageUrl: String? = null
) {
    val hasAudio: Boolean get() = !audioUrl.isNullOrBlank() || !audioBase64.isNullOrBlank()
    val hasImage: Boolean get() = !imageUrl.isNullOrBlank() || !imageBase64.isNullOrBlank()

    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "deviceId" to deviceId,
        "senderId" to senderId,
        "senderName" to senderName,
        "senderRole" to senderRole,
        "text" to text,
        "audioBase64" to audioBase64,
        "audioDurationSeconds" to audioDurationSeconds,
        "imageBase64" to imageBase64,
        "isAutoPlay" to isAutoPlay,
        "timestamp" to timestamp,
        "isRead" to isRead,
        "audioUrl" to audioUrl,
        "imageUrl" to imageUrl
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): CareMessage = CareMessage(
            id = id,
            deviceId = map["deviceId"] as? String ?: "",
            senderId = map["senderId"] as? String ?: "",
            senderName = map["senderName"] as? String ?: "",
            senderRole = map["senderRole"] as? String ?: "PATIENT",
            text = map["text"] as? String ?: "",
            audioBase64 = map["audioBase64"] as? String,
            audioDurationSeconds = (map["audioDurationSeconds"] as? Number)?.toInt() ?: 0,
            imageBase64 = map["imageBase64"] as? String,
            isAutoPlay = map["isAutoPlay"] as? Boolean ?: false,
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            isRead = map["isRead"] as? Boolean ?: false,
            audioUrl = map["audioUrl"] as? String,
            imageUrl = map["imageUrl"] as? String
        )
    }
}

/**
 * Scheduled medicine or daily routine reminder.
 */
data class MedicineSchedule(
    val id: String = "",
    val deviceId: String = "",
    val name: String = "",
    val dosage: String = "",
    val timeHour: Int = 8,
    val timeMinute: Int = 0,
    val isAutoSpeech: Boolean = true,
    val isTakenToday: Boolean = false,
    val notes: String = "",
    /** When the dose was last confirmed; "taken today" is derived from it, so it resets daily. */
    val lastTakenAt: Long = 0L
) {
    val formattedTime: String
        get() = String.format(Locale.US, "%02d:%02d", timeHour, timeMinute)

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "deviceId" to deviceId,
        "name" to name,
        "dosage" to dosage,
        "timeHour" to timeHour,
        "timeMinute" to timeMinute,
        "isAutoSpeech" to isAutoSpeech,
        "isTakenToday" to isTakenToday,
        "notes" to notes,
        "lastTakenAt" to lastTakenAt
    )

    companion object {
        fun isSameDay(a: Long, b: Long): Boolean {
            if (a <= 0L || b <= 0L) return false
            val ca = java.util.Calendar.getInstance().apply { timeInMillis = a }
            val cb = java.util.Calendar.getInstance().apply { timeInMillis = b }
            return ca.get(java.util.Calendar.YEAR) == cb.get(java.util.Calendar.YEAR) &&
                ca.get(java.util.Calendar.DAY_OF_YEAR) == cb.get(java.util.Calendar.DAY_OF_YEAR)
        }

        fun fromMap(id: String, map: Map<String, Any?>): MedicineSchedule {
            val lastTaken = (map["lastTakenAt"] as? Number)?.toLong() ?: 0L
            return MedicineSchedule(
                id = id,
                deviceId = map["deviceId"] as? String ?: "",
                name = map["name"] as? String ?: "",
                dosage = map["dosage"] as? String ?: "",
                timeHour = (map["timeHour"] as? Number)?.toInt() ?: 8,
                timeMinute = (map["timeMinute"] as? Number)?.toInt() ?: 0,
                isAutoSpeech = map["isAutoSpeech"] as? Boolean ?: true,
                isTakenToday = isSameDay(lastTaken, System.currentTimeMillis()),
                notes = map["notes"] as? String ?: "",
                lastTakenAt = lastTaken
            )
        }
    }
}

/**
 * Delegated caregiver team member with fine-grained access and duration.
 */
data class CaregiverMember(
    val userId: String = "",
    val email: String = "",
    val role: CaregiverRole = CaregiverRole.NURSE,
    val durationHours: Int = 24, // 0 = permanent
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = 0L,
    val canEditMedicine: Boolean = true,
    val canTakeSnapshot: Boolean = true,
    val canChangeSettings: Boolean = false
) {
    val isExpired: Boolean
        get() = expiresAt in 1 until System.currentTimeMillis()

    fun toMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "email" to email,
        "role" to role.name,
        "durationHours" to durationHours,
        "createdAt" to createdAt,
        "expiresAt" to expiresAt,
        "canEditMedicine" to canEditMedicine,
        "canTakeSnapshot" to canTakeSnapshot,
        "canChangeSettings" to canChangeSettings
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): CaregiverMember = CaregiverMember(
            userId = map["userId"] as? String ?: id,
            email = map["email"] as? String ?: "",
            role = try {
                CaregiverRole.valueOf(map["role"] as? String ?: CaregiverRole.NURSE.name)
            } catch (_: Exception) {
                CaregiverRole.NURSE
            },
            durationHours = (map["durationHours"] as? Number)?.toInt() ?: 0,
            createdAt = (map["createdAt"] as? Number)?.toLong() ?: 0L,
            expiresAt = (map["expiresAt"] as? Number)?.toLong() ?: 0L,
            canEditMedicine = map["canEditMedicine"] as? Boolean ?: true,
            canTakeSnapshot = map["canTakeSnapshot"] as? Boolean ?: true,
            canChangeSettings = map["canChangeSettings"] as? Boolean ?: false
        )
    }
}

/**
 * Event log entry for timeline and analytics.
 */
data class CareLogEntry(
    val id: String = "",
    val deviceId: String = "",
    val eventType: String = "", // SOUND, FALL, BATTERY, DISCONNECT, REQUEST, MEDICINE, VOICE, REMINDER
    val title: String = "",
    val details: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isSynced: Boolean = true
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "deviceId" to deviceId,
        "eventType" to eventType,
        "title" to title,
        "details" to details,
        "timestamp" to timestamp,
        "isSynced" to isSynced
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): CareLogEntry = CareLogEntry(
            id = id,
            deviceId = map["deviceId"] as? String ?: "",
            eventType = map["eventType"] as? String ?: "",
            title = map["title"] as? String ?: "",
            details = map["details"] as? String ?: "",
            timestamp = (map["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            isSynced = map["isSynced"] as? Boolean ?: true
        )
    }
}

/**
 * Current user authentication session representation.
 */
data class UserSession(
    val userId: String = "",
    val email: String = "",
    val idToken: String = "",
    val isAuthenticated: Boolean = false,
    val isDemoMode: Boolean = false
)

/**
 * Vital signs read from Health Connect on the target phone. A value of 0 means
 * "no reading"; each reading keeps the time it was measured.
 */
data class HealthSnapshot(
    val heartRateBpm: Int = 0,
    val heartRateAt: Long = 0L,
    val stepsToday: Long = 0L,
    val spo2Pct: Double = 0.0,
    val spo2At: Long = 0L,
    val systolic: Int = 0,
    val diastolic: Int = 0,
    val bloodPressureAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val hasAnyReading: Boolean
        get() = heartRateBpm > 0 || stepsToday > 0 || spo2Pct > 0 || systolic > 0

    /** Readings outside common safe ranges. Not a diagnosis; it only prompts a check-in. */
    val isHeartRateAbnormal: Boolean get() = heartRateBpm > 0 && (heartRateBpm < LOW_HR || heartRateBpm > HIGH_HR)
    val isSpo2Low: Boolean get() = spo2Pct > 0 && spo2Pct < LOW_SPO2
    val isBloodPressureHigh: Boolean get() = systolic >= HIGH_SYSTOLIC || diastolic >= HIGH_DIASTOLIC
    val needsAttention: Boolean get() = isHeartRateAbnormal || isSpo2Low || isBloodPressureHigh

    fun toMap(): Map<String, Any> = mapOf(
        "heartRateBpm" to heartRateBpm,
        "heartRateAt" to heartRateAt,
        "stepsToday" to stepsToday,
        "spo2Pct" to spo2Pct,
        "spo2At" to spo2At,
        "systolic" to systolic,
        "diastolic" to diastolic,
        "bloodPressureAt" to bloodPressureAt,
        "updatedAt" to updatedAt
    )

    companion object {
        const val LOW_HR = 45
        const val HIGH_HR = 120
        const val LOW_SPO2 = 92.0
        const val HIGH_SYSTOLIC = 160
        const val HIGH_DIASTOLIC = 100

        fun fromMap(map: Map<String, Any?>?): HealthSnapshot? {
            if (map == null) return null
            fun long(k: String) = (map[k] as? Number)?.toLong() ?: 0L
            fun int(k: String) = (map[k] as? Number)?.toInt() ?: 0
            return HealthSnapshot(
                heartRateBpm = int("heartRateBpm"),
                heartRateAt = long("heartRateAt"),
                stepsToday = long("stepsToday"),
                spo2Pct = (map["spo2Pct"] as? Number)?.toDouble() ?: 0.0,
                spo2At = long("spo2At"),
                systolic = int("systolic"),
                diastolic = int("diastolic"),
                bloodPressureAt = long("bloodPressureAt"),
                updatedAt = long("updatedAt")
            )
        }
    }
}
