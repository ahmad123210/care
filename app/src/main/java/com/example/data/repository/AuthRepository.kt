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
import com.example.i18n.str
import com.example.R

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
            "ERROR_INVALID_EMAIL" -> str(R.string.err_invalid_email)
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" ->
                str(R.string.err_wrong_credentials)
            "ERROR_EMAIL_ALREADY_IN_USE" -> str(R.string.err_email_in_use)
            "ERROR_WEAK_PASSWORD" -> str(R.string.err_weak_password)
            "ERROR_TOO_MANY_REQUESTS" -> str(R.string.err_too_many)
            else -> e.localizedMessage ?: str(R.string.err_sign_in)
        }
        return Exception(msg, e)
    }

    /**
     * Caregiver signs in using Email & Password through the Firebase Auth SDK,
     * so that Firestore requests carry the user's credentials.
     */
    suspend fun signIn(email: String, pass: String): Result<UserSession> {
        val auth = firebaseAuth ?: return Result.failure(Exception(str(R.string.firebase_not_ready)))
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
        val auth = firebaseAuth ?: return Result.failure(Exception(str(R.string.firebase_not_ready)))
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
        val auth = firebaseAuth ?: return Result.failure(Exception(str(R.string.firebase_not_ready)))
        return try {
            val current = auth.currentUser
            if (current != null && current.isAnonymous) {
                Result.success(current.uid)
            } else {
                if (current != null) auth.signOut()
                val res = auth.signInAnonymously().await()
                val id = res.user?.uid ?: return Result.failure(Exception(str(R.string.device_identity_failed)))
                Result.success(id)
            }
        } catch (e: Exception) {
            Result.failure(Exception(str(R.string.device_identity_failed_reason, e.localizedMessage.orEmpty()), e))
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

            // The web client id comes from google-services.json. It only exists there once
            // Google sign-in is enabled in Firebase and the file was downloaded again.
            val serverClientId = if (webClientIdResId != 0) context.getString(webClientIdResId) else ""
            if (serverClientId.isBlank()) {
                return Result.failure(Exception(str(R.string.err_google_not_configured)))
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

                val auth = firebaseAuth ?: return Result.failure(Exception(str(R.string.firebase_not_ready)))
                val authCred = GoogleAuthProvider.getCredential(googleToken, null)
                val fbResult = auth.signInWithCredential(authCred).await()
                val session = sessionFrom(fbResult.user, googleIdTokenCredential.id)
                _sessionState.value = session
                Result.success(session)
            } else {
                Result.failure(Exception(str(R.string.err_google_credential)))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.failure(Exception(str(R.string.err_google_cancelled)))
        } catch (e: Exception) {
            Log.e("CareMonitorAuth", "Google sign in error", e)
            val raw = e.localizedMessage.orEmpty()
            if (isDeveloperConsoleError(raw)) {
                Result.failure(Exception(str(R.string.err_google_developer_console)))
            } else {
                Result.failure(Exception(str(R.string.err_google, raw)))
            }
        }
    }

    fun signOut() {
        try {
            firebaseAuth?.signOut()
        } catch (_: Exception) {}
        _sessionState.value = UserSession(isAuthenticated = false)
    }

    companion object {
        /**
         * Google returns status 10 / 28444 ("Developer console is not set up correctly") when
         * the APK's signing SHA-1 is not registered for this package in Firebase.
         */
        fun isDeveloperConsoleError(message: String): Boolean =
            message.contains("28444") ||
                message.contains("Developer console", ignoreCase = true) ||
                Regex("(^|\\D)10:\\s").containsMatchIn(message)
    }
}
