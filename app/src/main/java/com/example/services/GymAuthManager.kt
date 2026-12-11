package com.example.services

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.database.safeFirebaseAuth
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Manages Firebase Authentication exclusively via Google Sign-In + Jetpack Credential Manager.
 * Never uses anonymous auth or email/password auth in application code.
 */
object GymAuthManager {

    private const val TAG = "GymAuthManager"

    private tailrec fun Context?.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun resolveDefaultWebClientId(context: Context): String? {
        return runCatching { context.getString(R.string.default_web_client_id) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    private fun isDeveloperOrConfigError(rawMessage: String?): Boolean {
        val msg = rawMessage.orEmpty().lowercase()
        return msg.contains("10:") ||
            msg.contains("developer") ||
            msg.contains("whitelist") ||
            msg.contains("28444") ||
            msg.contains("sha") ||
            msg.contains("configuration") ||
            msg.contains("client id") ||
            msg.contains("16:")
    }

    fun authStateFlow(
        context: Context? = null,
        auth: FirebaseAuth? = null
    ): Flow<FirebaseUser?> = callbackFlow {
        val resolvedAuth = auth ?: safeFirebaseAuth(context)
        if (resolvedAuth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        trySend(resolvedAuth.currentUser)
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        resolvedAuth.addAuthStateListener(listener)
        awaitClose { resolvedAuth.removeAuthStateListener(listener) }
    }

    /**
     * Silent auto sign-in using GetGoogleIdOption in its own single-option GetCredentialRequest.
     */
    suspend fun attemptSilentSignIn(
        context: Context,
        auth: FirebaseAuth? = null
    ): Boolean {
        val resolvedAuth = auth ?: safeFirebaseAuth(context) ?: return false
        if (resolvedAuth.currentUser != null) return true
        val clientId = resolveDefaultWebClientId(context) ?: return false
        val activityOrContext = context.findActivity() ?: context

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val credentialManager = CredentialManager.create(activityOrContext)
            val result = credentialManager.getCredential(activityOrContext, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(idToken, null)
                resolvedAuth.signInWithCredential(authCredential).await()
                true
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Silent Google Sign-In unavailable: ${e.message}")
            false
        }
    }

    /**
     * Interactive Google Sign-In using GetSignInWithGoogleOption in its own single-option GetCredentialRequest.
     */
    suspend fun signInWithGoogleInteractive(
        context: Context,
        auth: FirebaseAuth? = null
    ): GoogleSignInOutcome {
        val resolvedAuth = auth ?: safeFirebaseAuth(context)
            ?: return GoogleSignInOutcome.Error(
                "Firebase is not configured for this build."
            )

        val clientId = resolveDefaultWebClientId(context)
            ?: return GoogleSignInOutcome.Error(
                "Google Sign-In configuration missing."
            )

        val activityContext = context.findActivity()
            ?: return GoogleSignInOutcome.Error(
                "Unable to launch Google Sign-In from this screen."
            )

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = resolvedAuth.signInWithCredential(authCredential).await()
                val user = authResult.user
                    ?: return GoogleSignInOutcome.Error("Sign-in did not return a user.")
                GoogleSignInOutcome.Success(user)
            } else {
                GoogleSignInOutcome.Error("Unexpected credential type returned.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val raw = e.errorMessage?.toString() ?: e.message
            Log.w(TAG, "Credential cancellation exception: $raw", e)
            if (isDeveloperOrConfigError(raw)) {
                GoogleSignInOutcome.Error(
                    "Google Sign-In blocked (SHA-1/OAuth config). Add this APK's SHA-1 in Firebase Console."
                )
            } else {
                GoogleSignInOutcome.Cancelled
            }
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials found on device: ${e.message}", e)
            GoogleSignInOutcome.Error("No Google account found on this device.")
        } catch (e: GetCredentialException) {
            val raw = e.errorMessage?.toString() ?: e.message
            Log.e(TAG, "GetCredentialException (${e.type}): $raw", e)
            if (isDeveloperOrConfigError(raw)) {
                GoogleSignInOutcome.Error(
                    "Google Sign-In blocked (SHA-1/OAuth config). Add this APK's SHA-1 in Firebase Console."
                )
            } else {
                GoogleSignInOutcome.Error(raw ?: "Google Sign-In failed.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            val raw = e.localizedMessage
            if (isDeveloperOrConfigError(raw)) {
                GoogleSignInOutcome.Error(
                    "Google Sign-In blocked (SHA-1/OAuth config). Add this APK's SHA-1 in Firebase Console."
                )
            } else {
                GoogleSignInOutcome.Error(raw ?: "Google Sign-In failed.")
            }
        }
    }

    suspend fun signOut(
        context: Context,
        auth: FirebaseAuth? = null
    ) {
        val resolvedAuth = auth ?: safeFirebaseAuth(context)
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                resolvedAuth?.signOut()
            }
        }
    }
}

sealed interface GoogleSignInOutcome {
    data class Success(val user: FirebaseUser) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Error(val message: String) : GoogleSignInOutcome
}
