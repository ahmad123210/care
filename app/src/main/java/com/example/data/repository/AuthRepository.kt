package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.data.model.UserSession
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Firebase Authentication repository (Firebase Auth SDK).
 * Caregivers sign in with email/password or Google; target phones use anonymous auth.
 */
class AuthRepository {

    private val firebaseAuth: FirebaseAuth?
        get() = try {
            FirebaseAuth.getInstance()
        } catch (_: Exception) {
            null
        }

    private val _sessionState = MutableStateFlow(resolveInitialSession())
    val sessionState: StateFlow<UserSession> = _sessionState.asStateFlow()

    private fun resolveInitialSession(): UserSession {
        return try {
            val user = firebaseAuth?.currentUser
            if (user != null && !user.isAnonymous) {
                UserSession(
                    userId = user.uid,
                    email = user.email ?: "",
                    isAuthenticated = true
                )
            } else {
                UserSession(isAuthenticated = false)
            }
        } catch (_: Exception) {
            UserSession(isAuthenticated = false)
        }
    }

    private fun sessionFrom(user: com.google.firebase.auth.FirebaseUser?, fallbackEmail: String = ""): UserSession =
        UserSession(
            userId = user?.uid ?: "",
            email = user?.email ?: fallbackEmail,
            isAuthenticated = user != null && !user.isAnonymous
        )

    private fun mapAuthError(e: Exception): Exception {
        val code = (e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode ?: ""
        val msg = when (code) {
            "ERROR_INVALID_EMAIL" -> "صيغة البريد الإلكتروني غير صحيحة"
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" ->
                "البريد الإلكتروني أو كلمة المرور غير صحيحة"
            "ERROR_EMAIL_ALREADY_IN_USE" -> "هذا البريد مسجل مسبقاً، جرّب تسجيل الدخول"
            "ERROR_WEAK_PASSWORD" -> "كلمة المرور ضعيفة"
            "ERROR_TOO_MANY_REQUESTS" -> "محاولات كثيرة، حاول لاحقاً"
            else -> e.localizedMessage ?: "تعذر تسجيل الدخول"
        }
        return Exception(msg, e)
    }

    /**
     * Caregiver signs in using Email & Password through the Firebase Auth SDK,
     * so that Firestore requests carry the user's credentials.
     */
    suspend fun signIn(email: String, pass: String): Result<UserSession> {
        val auth = firebaseAuth ?: return Result.failure(Exception("Firebase غير مهيأ"))
        return try {
            val res = auth.signInWithEmailAndPassword(email.trim(), pass).await()
            val session = sessionFrom(res.user, email)
            _sessionState.value = session
            Result.success(session)
        } catch (e: Exception) {
            Result.failure(mapAuthError(e))
        }
    }

    /**
     * Caregiver creates a new account using Email & Password.
     */
    suspend fun signUp(email: String, pass: String): Result<UserSession> {
        val auth = firebaseAuth ?: return Result.failure(Exception("Firebase غير مهيأ"))
        return try {
            val res = auth.createUserWithEmailAndPassword(email.trim(), pass).await()
            val session = sessionFrom(res.user, email)
            _sessionState.value = session
            Result.success(session)
        } catch (e: Exception) {
            Result.failure(mapAuthError(e))
        }
    }

    /**
     * Gives the target (child / patient) phone a stable identity through anonymous
     * sign-in. The returned uid is used as the device id, which lets the security
     * rules restrict each device document to that phone and its paired caregivers.
     */
    suspend fun ensureDeviceIdentity(): Result<String> {
        val auth = firebaseAuth ?: return Result.failure(Exception("Firebase غير مهيأ"))
        return try {
            val current = auth.currentUser
            if (current != null && current.isAnonymous) {
                Result.success(current.uid)
            } else {
                if (current != null) auth.signOut()
                val res = auth.signInAnonymously().await()
                val id = res.user?.uid ?: return Result.failure(Exception("تعذر إنشاء هوية للجهاز"))
                Result.success(id)
            }
        } catch (e: Exception) {
            Result.failure(Exception("تعذر إنشاء هوية للجهاز: ${e.localizedMessage}", e))
        }
    }

    /**
     * Caregiver signs in using Google Account via Credential Manager.
     */
    suspend fun signInWithGoogle(context: Context): Result<UserSession> {
        return try {
            val webClientIdResId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )

            val serverClientId = if (webClientIdResId != 0) {
                context.getString(webClientIdResId)
            } else {
                GOOGLE_WEB_CLIENT_ID
            }

            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                context = context,
                request = request
            )

            val credential = result.credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val googleToken = googleIdTokenCredential.idToken

                val auth = firebaseAuth ?: return Result.failure(Exception("Firebase غير مهيأ"))
                val authCred = GoogleAuthProvider.getCredential(googleToken, null)
                val fbResult = auth.signInWithCredential(authCred).await()
                val session = sessionFrom(fbResult.user, googleIdTokenCredential.id)
                _sessionState.value = session
                Result.success(session)
            } else {
                Result.failure(Exception("نوع الاعتماد المسترجع من Google غير متوقع"))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.failure(Exception("تم إلغاء تسجيل الدخول بحساب Google"))
        } catch (e: Exception) {
            Log.e("CareMonitorAuth", "Google sign in error", e)
            Result.failure(Exception("خطأ في تسجيل الدخول بحساب Google: ${e.localizedMessage}"))
        }
    }

    fun signOut() {
        try {
            firebaseAuth?.signOut()
        } catch (_: Exception) {}
        _sessionState.value = UserSession(isAuthenticated = false)
    }

    companion object {
        const val GOOGLE_WEB_CLIENT_ID = "214664036599-qds671uhmcstb2s0055gmh6j7o7so1j2.apps.googleusercontent.com"
    }
}
