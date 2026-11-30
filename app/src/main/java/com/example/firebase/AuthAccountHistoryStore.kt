package com.example.firebase

import android.content.Context
import com.google.firebase.auth.FirebaseUser
import org.json.JSONArray
import org.json.JSONObject

data class KnownGoogleAccount(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
    val lastSignInMs: Long
)

/**
 * Lightweight device-local registry of Google accounts that have previously authenticated
 * with Firebase Auth on this device. Stores non-sensitive display metadata only so the
 * Navigation Drawer can show quick-switch account history alongside the live session.
 */
object AuthAccountHistoryStore {
    private const val PREFS_NAME = "gemini_pulse_auth_history"
    private const val KEY_ACCOUNTS_JSON = "known_google_accounts_v1"
    private const val MAX_RECENT_ACCOUNTS = 6

    fun recordSignedInUser(context: Context, user: FirebaseUser) {
        val uid = user.uid.trim()
        if (uid.isBlank()) return

        val entry = KnownGoogleAccount(
            uid = uid,
            displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Google User",
            email = user.email?.takeIf { it.isNotBlank() } ?: "user@google.com",
            photoUrl = user.photoUrl?.toString()?.takeIf { it.isNotBlank() },
            lastSignInMs = user.metadata?.lastSignInTimestamp ?: System.currentTimeMillis()
        )

        val updated = buildList {
            add(entry)
            getRecentAccounts(context)
                .filterNot { it.uid == uid }
                .take(MAX_RECENT_ACCOUNTS - 1)
                .forEach { add(it) }
        }
        saveAccounts(context, updated)
    }

    fun getRecentAccounts(context: Context): List<KnownGoogleAccount> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ACCOUNTS_JSON, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val uid = obj.optString("uid", "").trim()
                    if (uid.isBlank()) continue
                    add(
                        KnownGoogleAccount(
                            uid = uid,
                            displayName = obj.optString("displayName", "Google User"),
                            email = obj.optString("email", "user@google.com"),
                            photoUrl = obj.optString("photoUrl", "").takeIf { it.isNotBlank() },
                            lastSignInMs = obj.optLong("lastSignInMs", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.lastSignInMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun removeAccount(context: Context, uid: String) {
        val remaining = getRecentAccounts(context).filterNot { it.uid == uid }
        saveAccounts(context, remaining)
    }

    private fun saveAccounts(context: Context, accounts: List<KnownGoogleAccount>) {
        val array = JSONArray()
        accounts.forEach { account ->
            val obj = JSONObject()
                .put("uid", account.uid)
                .put("displayName", account.displayName)
                .put("email", account.email)
                .put("photoUrl", account.photoUrl.orEmpty())
                .put("lastSignInMs", account.lastSignInMs)
            array.put(obj)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCOUNTS_JSON, array.toString())
            .apply()
    }
}
