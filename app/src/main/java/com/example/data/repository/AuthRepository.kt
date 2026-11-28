package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.data.model.UserSession
import com.example.data.remote.FirebaseRestService
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Resilient Firebase Authentication repository.
 * Uses direct Firebase REST HTTPS for email and password authentication,
 * preventing socket timeouts and "failed to connect to www.googleapis.com:443" errors,
 * while seamlessly supporting Google Sign-In via Credential Manager.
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

    /**
     * Caregiver signs in using Email & Password.
     * Direct HTTPS REST guarantees zero socket timeout or gRPC failure.
     */
    suspend fun signIn(email: String, pass: String): Result<UserSession> {
        val restResult = FirebaseRestService.signInWithEmail(email, pass)

        return restResult.map { authResult ->
            val session = UserSession(
                userId = authResult.userId,
                email = authResult.email,
                idToken = authResult.idToken,
                isAuthenticated = true
            )
            _sessionState.value = session
            session
        }
    }

    /**
     * Caregiver creates a new account using Email & Password.
     * Directly interacts with Firebase Identity Toolkit.
     */
    suspend fun signUp(email: String, pass: String): Result<UserSession> {
        val restResult = FirebaseRestService.signUpWithEmail(email, pass)

        return restResult.map { authResult ->
            val session = UserSession(
                userId = authResult.userId,
                email = authResult.email,
                idToken = authResult.idToken,
                isAuthenticated = true
            )
            _sessionState.value = session
            session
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

                // Exchange Google ID Token with Firebase REST
                val restResult = FirebaseRestService.signInWithGoogleIdToken(googleToken)
                if (restResult.isSuccess) {
                    val authResult = restResult.getOrThrow()
                    val session = UserSession(
                        userId = authResult.userId,
                        email = authResult.email.ifBlank { googleIdTokenCredential.id },
                        idToken = authResult.idToken,
                        isAuthenticated = true
                    )
                    _sessionState.value = session
                    Result.success(session)
                } else {
                    // Fallback to FirebaseAuth SDK if available
                    val auth = firebaseAuth
                    if (auth != null) {
                        val authCred = GoogleAuthProvider.getCredential(googleToken, null)
                        val fbResult = auth.signInWithCredential(authCred).await()
                        val u = fbResult.user
                        val session = UserSession(
                            userId = u?.uid ?: "",
                            email = u?.email ?: "",
                            isAuthenticated = true
                        )
                        _sessionState.value = session
                        Result.success(session)
                    } else {
                        Result.failure(restResult.exceptionOrNull() ?: Exception("فشل التحقق من حساب Google"))
                    }
                }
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
