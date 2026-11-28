package com.example.data.remote

import android.util.Log
import com.example.data.model.CareDevice
import com.example.data.model.CareMessage
import com.example.data.model.CareMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class FirebaseAuthResult(
    val userId: String,
    val email: String,
    val idToken: String,
    val refreshToken: String
)

/**
 * Direct HTTPS REST service for Firebase Authentication and Cloud Firestore.
 * Bypasses problematic gRPC / raw-socket connections that cause
 * "failed to connect to www.googleapis.com:443" on certain networks, proxies, and emulators.
 */
object FirebaseRestService {

    val API_KEY: String = com.example.BuildConfig.FIREBASE_API_KEY
    val PROJECT_ID: String = com.example.BuildConfig.FIREBASE_PROJECT_ID

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    // --- Firebase Authentication (Direct REST) ---

    suspend fun signInWithEmail(email: String, pass: String): Result<FirebaseAuthResult> = withContext(Dispatchers.IO) {
        val url = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$API_KEY"
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", pass)
            put("returnSecureToken", true)
        }

        try {
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                val json = JSONObject(body)

                if (response.isSuccessful) {
                    val authResult = FirebaseAuthResult(
                        userId = json.getString("localId"),
                        email = json.optString("email", email),
                        idToken = json.getString("idToken"),
                        refreshToken = json.optString("refreshToken", "")
                    )
                    Result.success(authResult)
                } else {
                    val err = json.optJSONObject("error")
                    val msg = err?.optString("message", "فشل تسجيل الدخول") ?: "فشل تسجيل الدخول"
                    val arabicMsg = when {
                        msg.contains("EMAIL_NOT_FOUND") -> "البريد الإلكتروني غير مسجل. يرجى إنشاء حساب جديد."
                        msg.contains("INVALID_PASSWORD") || msg.contains("INVALID_LOGIN_CREDENTIALS") -> "كلمة المرور أو البريد الإلكتروني غير صحيح."
                        msg.contains("USER_DISABLED") -> "هذا الحساب تم تعطيله."
                        msg.contains("TOO_MANY_ATTEMPTS_TRY_LATER") -> "تم حظر المحاولات مؤقتاً بسبب كثرة الأخطاء. حاول لاحقاً."
                        else -> "خطأ في تسجيل الدخول: $msg"
                    }
                    Result.failure(Exception(arabicMsg))
                }
            }
        } catch (e: Exception) {
            Log.e("FirebaseRestService", "Network error on signInWithEmail", e)
            Result.failure(Exception("تعذر الاتصال بخادم Firebase. تحقق من اتصال الإنترنت: ${e.localizedMessage}"))
        }
    }

    suspend fun signUpWithEmail(email: String, pass: String): Result<FirebaseAuthResult> = withContext(Dispatchers.IO) {
        val url = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$API_KEY"
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", pass)
            put("returnSecureToken", true)
        }

        try {
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                val json = JSONObject(body)

                if (response.isSuccessful) {
                    val authResult = FirebaseAuthResult(
                        userId = json.getString("localId"),
                        email = json.optString("email", email),
                        idToken = json.getString("idToken"),
                        refreshToken = json.optString("refreshToken", "")
                    )
                    Result.success(authResult)
                } else {
                    val err = json.optJSONObject("error")
                    val msg = err?.optString("message", "فشل إنشاء الحساب") ?: "فشل إنشاء الحساب"
                    val arabicMsg = when {
                        msg.contains("EMAIL_EXISTS") -> "هذا البريد مسجل مسبقاً. انتقل لتسجيل الدخول."
                        msg.contains("OPERATION_NOT_ALLOWED") -> "تسجيل الدخول بالبريد غير مفعل في Firebase Console."
                        msg.contains("WEAK_PASSWORD") -> "كلمة المرور ضعيفة جداً (يجب أن تتكون من 6 أحرف على الأقل)."
                        else -> "خطأ في إنشاء الحساب: $msg"
                    }
                    Result.failure(Exception(arabicMsg))
                }
            }
        } catch (e: Exception) {
            Log.e("FirebaseRestService", "Network error on signUpWithEmail", e)
            Result.failure(Exception("تعذر الاتصال بخادم Firebase: ${e.localizedMessage}"))
        }
    }

    suspend fun signInWithGoogleIdToken(googleIdToken: String): Result<FirebaseAuthResult> = withContext(Dispatchers.IO) {
        val url = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=$API_KEY"
        val payload = JSONObject().apply {
            put("postBody", "id_token=$googleIdToken&providerId=google.com")
            put("requestUri", "http://localhost")
            put("returnSecureToken", true)
        }

        try {
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                val json = JSONObject(body)

                if (response.isSuccessful) {
                    val authResult = FirebaseAuthResult(
                        userId = json.getString("localId"),
                        email = json.optString("email", ""),
                        idToken = json.getString("idToken"),
                        refreshToken = json.optString("refreshToken", "")
                    )
                    Result.success(authResult)
                } else {
                    val err = json.optJSONObject("error")
                    val msg = err?.optString("message", "فشل تسجيل الدخول بحساب Google") ?: "فشل تسجيل الدخول"
                    Result.failure(Exception("خطأ تسجيل الدخول بـ Google: $msg"))
                }
            }
        } catch (e: Exception) {
            Log.e("FirebaseRestService", "Network error on signInWithGoogle", e)
            Result.failure(Exception("تعذر تسجيل الدخول بحساب Google: ${e.localizedMessage}"))
        }
    }

    // --- Cloud Firestore (Direct REST) ---

    private fun firestoreUrl(path: String): String {
        return "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents/$path?key=$API_KEY"
    }

    suspend fun publishPairingCode(
        deviceId: String,
        code: String,
        mode: CareMode,
        name: String,
        idToken: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val expiresAt = now + (60 * 60 * 1000L) // 1 hour

        // 1. Write to 'pairing_codes/{code}'
        val codeUrl = firestoreUrl("pairing_codes/$code")
        val codePayload = JSONObject().apply {
            val fields = JSONObject().apply {
                put("deviceId", JSONObject().put("stringValue", deviceId))
                put("pairingCode", JSONObject().put("stringValue", code))
                put("pairingCodeExpiresAt", JSONObject().put("integerValue", expiresAt.toString()))
                put("createdAt", JSONObject().put("integerValue", now.toString()))
            }
            put("fields", fields)
        }

        // 2. Write to 'devices/{deviceId}'
        val deviceUrl = firestoreUrl("devices/$deviceId")
        val devicePayload = JSONObject().apply {
            val fields = JSONObject().apply {
                put("deviceId", JSONObject().put("stringValue", deviceId))
                put("name", JSONObject().put("stringValue", name.ifBlank { "جهاز الهدف" }))
                put("mode", JSONObject().put("stringValue", mode.name))
                put("pairingCode", JSONObject().put("stringValue", code))
                put("pairingCodeExpiresAt", JSONObject().put("integerValue", expiresAt.toString()))
                put("lastHeartbeat", JSONObject().put("integerValue", now.toString()))
                put("pairedMonitorIds", JSONObject().put("arrayValue", JSONObject().put("values", JSONArray())))
            }
            put("fields", fields)
        }

        try {
            val req1 = Request.Builder()
                .url(codeUrl)
                .patch(codePayload.toString().toRequestBody(jsonMediaType)).apply {
                    if (!idToken.isNullOrBlank()) addHeader("Authorization", "Bearer $idToken")
                }
                .build()

            val req2 = Request.Builder()
                .url(deviceUrl)
                .patch(devicePayload.toString().toRequestBody(jsonMediaType)).apply {
                    if (!idToken.isNullOrBlank()) addHeader("Authorization", "Bearer $idToken")
                }
                .build()

            client.newCall(req1).execute().use { resp1 ->
                if (!resp1.isSuccessful) {
                    val err = resp1.body?.string() ?: ""
                    Log.w("FirebaseRestService", "Publish code note: $err")
                    if (resp1.code == 403 || err.contains("PERMISSION_DENIED")) {
                        return@withContext Result.failure(
                            Exception("قواعد Firestore في منصة Firebase مغلقة (PERMISSION_DENIED). يرجى فتح قواعد Rules ونشرها في Firebase Console.")
                        )
                    } else {
                        return@withContext Result.failure(
                            Exception("فشل نشر الرمز في السحابة (${resp1.code}): $err")
                        )
                    }
                }
            }

            client.newCall(req2).execute().use { resp2 ->
                if (!resp2.isSuccessful) {
                    val err = resp2.body?.string() ?: ""
                    Log.w("FirebaseRestService", "Publish device note: $err")
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseRestService", "Failed to publish pairing code", e)
            Result.failure(e)
        }
    }

    suspend fun pairDeviceWithCode(
        caregiverUserId: String,
        code: String,
        customName: String,
        idToken: String?
    ): Result<CareDevice> = withContext(Dispatchers.IO) {
        // 1. Fetch 'pairing_codes/{code}'
        val codeUrl = firestoreUrl("pairing_codes/$code")

        try {
            val req1 = Request.Builder()
                .url(codeUrl)
                .get().apply {
                    if (!idToken.isNullOrBlank()) addHeader("Authorization", "Bearer $idToken")
                }
                .build()

            var targetDeviceId: String? = null

            client.newCall(req1).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: ""
                    val json = JSONObject(body)
                    val fields = json.optJSONObject("fields")
                    val devIdObj = fields?.optJSONObject("deviceId")
                    targetDeviceId = devIdObj?.optString("stringValue")
                } else if (resp.code == 403) {
                    return@withContext Result.failure(Exception("قواعد Firestore في Firebase Console مغلقة (PERMISSION_DENIED). يرجى نسخ وتطبيق قواعد Rules الموضحة."))
                }
            }

            // Fallback query devices collection if codeDoc not found directly
            if (targetDeviceId == null) {
                val queryUrl = "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents:runQuery?key=$API_KEY"
                val queryPayload = JSONObject().apply {
                    val structuredQuery = JSONObject().apply {
                        put("from", JSONArray().put(JSONObject().put("collectionId", "devices")))
                        val filter = JSONObject().apply {
                            val fieldFilter = JSONObject().apply {
                                put("field", JSONObject().put("fieldPath", "pairingCode"))
                                put("op", "EQUAL")
                                put("value", JSONObject().put("stringValue", code))
                            }
                            put("fieldFilter", fieldFilter)
                        }
                        put("where", filter)
                    }
                    put("structuredQuery", structuredQuery)
                }

                val queryReq = Request.Builder()
                    .url(queryUrl)
                    .post(queryPayload.toString().toRequestBody(jsonMediaType)).apply {
                        if (!idToken.isNullOrBlank()) addHeader("Authorization", "Bearer $idToken")
                    }
                    .build()

                client.newCall(queryReq).execute().use { qResp ->
                    if (qResp.isSuccessful) {
                        val qBody = qResp.body?.string() ?: "[]"
                        val arr = JSONArray(qBody)
                        if (arr.length() > 0) {
                            val firstDoc = arr.getJSONObject(0).optJSONObject("document")
                            val nameStr = firstDoc?.optString("name", "") ?: ""
                            targetDeviceId = nameStr.substringAfterLast("/")
                        }
                    }
                }
            }

            if (targetDeviceId.isNullOrBlank()) {
                return@withContext Result.failure(Exception("رمز الاقتران ($code) غير موجود في السحابة أو انتهت صلاحيته. يرجى توليد رمز جديد من هاتف الهدف."))
            }

            // 2. Fetch existing device details
            val devUrl = firestoreUrl("devices/$targetDeviceId")
            val getDevReq = Request.Builder()
                .url(devUrl)
                .get().apply {
                    if (!idToken.isNullOrBlank()) addHeader("Authorization", "Bearer $idToken")
                }
                .build()

            var mode = CareMode.CHILD
            var deviceName = customName.ifBlank { "جهاز الرعاية" }
            val pairedMonitors = mutableListOf(caregiverUserId)

            client.newCall(getDevReq).execute().use { devResp ->
                if (devResp.isSuccessful) {
                    val devBody = devResp.body?.string() ?: ""
                    val devJson = JSONObject(devBody)
                    val fields = devJson.optJSONObject("fields")
                    val modeStr = fields?.optJSONObject("mode")?.optString("stringValue")
                    if (modeStr != null) {
                        try { mode = CareMode.valueOf(modeStr) } catch (_: Exception) {}
                    }
                    val existingName = fields?.optJSONObject("name")?.optString("stringValue")
                    if (customName.isBlank() && !existingName.isNullOrBlank()) {
                        deviceName = existingName
                    }
                    val monitorsArr = fields?.optJSONObject("pairedMonitorIds")?.optJSONObject("arrayValue")?.optJSONArray("values")
                    if (monitorsArr != null) {
                        for (i in 0 until monitorsArr.length()) {
                            val uidVal = monitorsArr.getJSONObject(i).optString("stringValue")
                            if (uidVal.isNotBlank() && !pairedMonitors.contains(uidVal)) {
                                pairedMonitors.add(uidVal)
                            }
                        }
                    }
                }
            }

            // 3. Patch device to add caregiver
            val patchUrl = "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents/devices/$targetDeviceId?updateMask.fieldPaths=pairedMonitorIds&updateMask.fieldPaths=name&updateMask.fieldPaths=ownerUserId&key=$API_KEY"
            val monitorsJsonArr = JSONArray()
            pairedMonitors.forEach { monitorsJsonArr.put(JSONObject().put("stringValue", it)) }

            val patchPayload = JSONObject().apply {
                val fields = JSONObject().apply {
                    put("name", JSONObject().put("stringValue", deviceName))
                    put("ownerUserId", JSONObject().put("stringValue", caregiverUserId))
                    put("pairedMonitorIds", JSONObject().put("arrayValue", JSONObject().put("values", monitorsJsonArr)))
                }
                put("fields", fields)
            }

            val patchReq = Request.Builder()
                .url(patchUrl)
                .patch(patchPayload.toString().toRequestBody(jsonMediaType)).apply {
                    if (!idToken.isNullOrBlank()) addHeader("Authorization", "Bearer $idToken")
                }
                .build()

            client.newCall(patchReq).execute().use { patchResp ->
                if (!patchResp.isSuccessful) {
                    val err = patchResp.body?.string() ?: ""
                    Log.w("FirebaseRestService", "Patch device error: $err")
                }
            }

            val resultDevice = CareDevice(
                deviceId = targetDeviceId!!,
                name = deviceName,
                mode = mode,
                pairingCode = code,
                ownerUserId = caregiverUserId,
                pairedMonitorIds = pairedMonitors,
                isMonitoringActive = true
            )

            Result.success(resultDevice)
        } catch (e: Exception) {
            Log.e("FirebaseRestService", "Pairing error in REST", e)
            Result.failure(Exception("فشل إتمام الاقتران: ${e.localizedMessage}"))
        }
    }

    /**
     * Publishes a text or voice message to Cloud Firestore via direct HTTPS REST.
     */
    suspend fun postCareMessage(message: CareMessage): Result<Unit> = withContext(Dispatchers.IO) {
        val url = firestoreUrl("care_messages/${message.id}")
        val payload = JSONObject().apply {
            val fields = JSONObject().apply {
                put("id", JSONObject().put("stringValue", message.id))
                put("deviceId", JSONObject().put("stringValue", message.deviceId))
                put("senderId", JSONObject().put("stringValue", message.senderId))
                put("senderName", JSONObject().put("stringValue", message.senderName))
                put("senderRole", JSONObject().put("stringValue", message.senderRole))
                put("text", JSONObject().put("stringValue", message.text))
                if (!message.audioBase64.isNullOrBlank()) {
                    put("audioBase64", JSONObject().put("stringValue", message.audioBase64))
                    put("audioDurationSeconds", JSONObject().put("integerValue", message.audioDurationSeconds.toString()))
                }
                if (!message.imageBase64.isNullOrBlank()) {
                    put("imageBase64", JSONObject().put("stringValue", message.imageBase64))
                }
                put("timestamp", JSONObject().put("integerValue", message.timestamp.toString()))
                put("isRead", JSONObject().put("booleanValue", message.isRead))
            }
            put("fields", fields)
        }

        try {
            val req = Request.Builder()
                .url(url)
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string() ?: ""
                    Log.w("FirebaseRestService", "Post message error: $err")
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("FirebaseRestService", "Error posting message", e)
            Result.failure(e)
        }
    }

    /**
     * Updates patient/child display name remotely.
     */
    suspend fun updatePatientDisplayName(deviceId: String, displayName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val url = "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents/devices/$deviceId?updateMask.fieldPaths=patientDisplayName&key=$API_KEY"
        val payload = JSONObject().apply {
            val fields = JSONObject().apply {
                put("patientDisplayName", JSONObject().put("stringValue", displayName))
            }
            put("fields", fields)
        }

        try {
            val req = Request.Builder()
                .url(url)
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w("FirebaseRestService", "Update patient name code: ${resp.code}")
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Sends reminder card (water, medicine, walk, etc.) to target device.
     */
    suspend fun sendReminderCard(deviceId: String, title: String, message: String, emoji: String): Result<Unit> = withContext(Dispatchers.IO) {
        val url = "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents/devices/$deviceId?updateMask.fieldPaths=activeReminderCard&key=$API_KEY"
        val cardMap = JSONObject().apply {
            val f = JSONObject().apply {
                put("id", JSONObject().put("stringValue", "card_${System.currentTimeMillis()}"))
                put("title", JSONObject().put("stringValue", title))
                put("emoji", JSONObject().put("stringValue", emoji))
                put("message", JSONObject().put("stringValue", message))
                put("timestamp", JSONObject().put("integerValue", System.currentTimeMillis().toString()))
            }
            put("fields", f)
        }
        val payload = JSONObject().apply {
            val fields = JSONObject().apply {
                put("activeReminderCard", JSONObject().put("mapValue", cardMap))
            }
            put("fields", fields)
        }

        try {
            val req = Request.Builder()
                .url(url)
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w("FirebaseRestService", "Send reminder note: ${resp.code}")
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Sends immediate Walkie-Talkie / Live Intercom audio stream to target or monitor device.
     */
    suspend fun sendLiveIntercomAudio(deviceId: String, senderRole: String, base64Audio: String): Result<Unit> = withContext(Dispatchers.IO) {
        val url = "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents/devices/$deviceId?updateMask.fieldPaths=liveIntercomAudio&updateMask.fieldPaths=liveIntercomSender&updateMask.fieldPaths=liveIntercomTimestamp&key=$API_KEY"
        val payload = JSONObject().apply {
            val fields = JSONObject().apply {
                put("liveIntercomAudio", JSONObject().put("stringValue", base64Audio))
                put("liveIntercomSender", JSONObject().put("stringValue", senderRole))
                put("liveIntercomTimestamp", JSONObject().put("integerValue", System.currentTimeMillis().toString()))
            }
            put("fields", fields)
        }

        try {
            val req = Request.Builder()
                .url(url)
                .patch(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w("FirebaseRestService", "Live intercom note: ${resp.code}")
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
