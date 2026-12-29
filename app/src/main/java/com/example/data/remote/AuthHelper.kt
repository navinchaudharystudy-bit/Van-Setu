package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "AuthHelper"
const val PLACEHOLDER_WEB_CLIENT_ID = "YOUR_WEB_CLIENT_ID"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun safeEnsureFirebaseInitialized(context: Context): Boolean = try {
    if (FirebaseApp.getApps(context).isNotEmpty()) {
        true
    } else {
        FirebaseApp.initializeApp(context) != null
    }
} catch (t: Throwable) {
    Log.e(AUTH_TAG, "FirebaseApp initialization unavailable", t)
    false
}

fun safeFirebaseAuth(context: Context? = null): FirebaseAuth? = try {
    if (context != null && !safeEnsureFirebaseInitialized(context)) {
        null
    } else {
        Firebase.auth
    }
} catch (t: Throwable) {
    Log.e(AUTH_TAG, "FirebaseAuth unavailable; running without Auth", t)
    null
}

fun safeCurrentUser(context: Context? = null): FirebaseUser? = try {
    safeFirebaseAuth(context)?.currentUser
} catch (t: Throwable) {
    Log.e(AUTH_TAG, "Unable to read FirebaseAuth currentUser", t)
    null
}

fun safeCredentialManager(context: Context): CredentialManager? = try {
    CredentialManager.create(context)
} catch (t: Throwable) {
    Log.e(AUTH_TAG, "CredentialManager unavailable on this device", t)
    null
}

fun getValidWebClientId(context: Context): String? = try {
    val raw = context.getString(R.string.default_web_client_id).trim()
    if (raw.isBlank() || raw == PLACEHOLDER_WEB_CLIENT_ID || raw.startsWith("YOUR_")) {
        null
    } else {
        raw
    }
} catch (t: Throwable) {
    Log.w(AUTH_TAG, "default_web_client_id missing or unreadable", t)
    null
}

fun isGoogleSignInConfigured(context: Context): Boolean {
    return getValidWebClientId(context) != null && safeFirebaseAuth(context) != null
}

fun googleSignInSetupMessage(context: Context): String {
    val hasFirebase = safeFirebaseAuth(context) != null
    val hasClientId = getValidWebClientId(context) != null
    return when {
        !hasFirebase ->
            "Firebase is not configured yet (missing or invalid google-services.json). You can continue in Offline Mode until configured."
        !hasClientId ->
            "Google Sign-In is not configured yet (default_web_client_id is blank or placeholder). Add a Web OAuth client in Firebase Console and update google-services.json, or continue in Offline Mode."
        else ->
            "Google Sign-In is ready."
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    try {
        val auth = safeFirebaseAuth(context) ?: run {
            Log.w(AUTH_TAG, "Skipping auto sign-in: FirebaseAuth unavailable.")
            onUnauthenticated()
            return
        }
        if (auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = getValidWebClientId(context) ?: run {
            Log.w(AUTH_TAG, "Skipping auto sign-in: default_web_client_id is blank or placeholder.")
            onUnauthenticated()
            return
        }
        val cm = credentialManager ?: safeCredentialManager(context) ?: run {
            Log.w(AUTH_TAG, "Skipping auto sign-in: CredentialManager unavailable.")
            onUnauthenticated()
            return
        }
        val activity = context.findActivity() ?: run {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = cm.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(AUTH_TAG, "Auto sign-in skipped: ${t.message}")
                onUnauthenticated()
            }
        }
    } catch (t: Throwable) {
        Log.e(AUTH_TAG, "Unexpected error during attemptAutoSignIn", t)
        onUnauthenticated()
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    try {
        val auth = safeFirebaseAuth(context) ?: run {
            onAuthError(googleSignInSetupMessage(context))
            return
        }
        val clientId = getValidWebClientId(context) ?: run {
            onAuthError(googleSignInSetupMessage(context))
            return
        }
        val cm = credentialManager ?: safeCredentialManager(context) ?: run {
            onAuthError("Google Sign-In is unavailable on this device. You can continue in Offline Mode.")
            return
        }
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Google Sign-In without an Activity context.")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val cred = cm.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type received.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(AUTH_TAG, "Google Sign-In failed", t)
                onAuthError(t.localizedMessage ?: "Google Sign-In failed.")
            }
        }
    } catch (t: Throwable) {
        Log.e(AUTH_TAG, "Google Sign-In setup error", t)
        onAuthError(t.localizedMessage ?: googleSignInSetupMessage(context))
    }
}

fun signOutUser(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (t: Throwable) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${t.message}")
            } finally {
                try {
                    safeFirebaseAuth()?.signOut()
                } catch (t: Throwable) {
                    Log.w(AUTH_TAG, "Firebase signOut skipped: ${t.message}")
                }
                onSignOutComplete()
            }
        }
    }
}
