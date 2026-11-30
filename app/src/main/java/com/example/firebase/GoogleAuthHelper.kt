package com.example.firebase

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

enum class GoogleAccountFlowMode {
    SWITCH_ACCOUNT,
    ADD_ACCOUNT
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val existing = Firebase.auth.currentUser
    if (existing != null) {
        AuthAccountHistoryStore.recordSignedInUser(context, existing)
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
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
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                result.user?.let { AuthAccountHistoryStore.recordSignedInUser(context, it) }
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("ไม่พบการตั้งค่า Google Sign-In (default_web_client_id)")
        return
    }
    val activity = context as? Activity
    if (activity == null) {
        onAuthError("ไม่สามารถเปิดหน้าต่างเลือกบัญชี Google ได้")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                result.user?.let { AuthAccountHistoryStore.recordSignedInUser(context, it) }
                onAuthSuccess()
            } else {
                onAuthError("รูปแบบข้อมูลรับรองไม่รองรับ")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "เข้าสู่ระบบด้วย Google ไม่สำเร็จ")
        }
    }
}

/**
 * Interactive Switch Account / Add Account flow using Jetpack Credential Manager
 * (`GetSignInWithGoogleOption`, single credential option per request for API 36 safety)
 * and Firebase Auth (`signInWithCredential`).
 *
 * Clears the cached Credential Manager selection before launching the Google picker so
 * the user can choose another Google account or add a new account without forcibly
 * signing out their current Firebase Auth session if they dismiss the picker.
 */
fun switchOrAddGoogleAccount(
    context: Context,
    credentialManager: CredentialManager,
    mode: GoogleAccountFlowMode,
    scope: CoroutineScope,
    onAccountSwitched: (previousUid: String?, newUser: FirebaseUser) -> Unit,
    onSameAccountSelected: (user: FirebaseUser) -> Unit,
    onError: (String) -> Unit,
    onCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError("ไม่พบการตั้งค่า Google Sign-In (default_web_client_id)")
        return
    }
    val activity = context as? Activity
    if (activity == null) {
        onError("ไม่สามารถเปิดหน้าต่างเลือกบัญชี Google ได้")
        return
    }

    val previousUid = Firebase.auth.currentUser?.uid
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            // Clear prior Credential Manager selection so OS shows the Google account chooser
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (clearError: Exception) {
                Log.w(AUTH_TAG, "Unable to clear prior credential state before switch/add: ${clearError.message}")
            }

            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = Firebase.auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val newUser = authResult.user
                if (newUser != null) {
                    AuthAccountHistoryStore.recordSignedInUser(context, newUser)
                    if (previousUid != null && newUser.uid == previousUid) {
                        onSameAccountSelected(newUser)
                    } else {
                        onAccountSwitched(previousUid, newUser)
                    }
                } else {
                    onError("ไม่สามารถยืนยันบัญชี Google กับ Firebase Auth ได้")
                }
            } else {
                onError("รูปแบบข้อมูลรับรองไม่รองรับ")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google ${mode.name} cancelled or dismissed: ${e.message}", e)
            onCancelled()
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google credentials available for ${mode.name}: ${e.message}", e)
            onError(
                if (mode == GoogleAccountFlowMode.ADD_ACCOUNT) {
                    "ไม่พบบัญชี Google อื่นบนอุปกรณ์ สามารถเพิ่มบัญชี Google ใหม่ได้จากการตั้งค่าอุปกรณ์"
                } else {
                    "ไม่พบบัญชี Google สำหรับสลับ กรุณาเพิ่มบัญชี Google บนอุปกรณ์ก่อน"
                }
            )
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google ${mode.name} failed", e)
            onError(e.localizedMessage ?: "ไม่สามารถสลับหรือเพิ่มบัญชี Google ได้")
        }
    }
}

/**
 * Opens Android's system "Add Google Account" settings screen so the user can add
 * another Google account to the device and then authenticate with it via Firebase Auth.
 */
fun openDeviceAddGoogleAccountSettings(context: Context): Boolean {
    return try {
        val intent = Intent(Settings.ACTION_ADD_ACCOUNT).apply {
            putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Unable to launch system Add Google Account settings: ${e.message}", e)
        false
    }
}

fun signOutFromGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
