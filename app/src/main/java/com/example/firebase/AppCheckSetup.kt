package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// App Check contract keys. Do not rename.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RUNTIME_META_PREFS = "app_check_runtime_meta"
private const val KEY_INJECTED_DEBUG_TOKEN = "has_injected_debug_token"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val firebaseAppCheck = FirebaseAppCheck.getInstance()

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugPrefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val metaPrefs = context.getSharedPreferences(
                RUNTIME_META_PREFS,
                Context.MODE_PRIVATE
            )

            val injectedToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            if (!injectedToken.isNullOrEmpty()) {
                // CRITICAL: MUST use synchronous commit() before DebugAppCheckProviderFactory reads it.
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, injectedToken)
                    .commit()
                metaPrefs.edit()
                    .putBoolean(KEY_INJECTED_DEBUG_TOKEN, true)
                    .commit()
                firebaseAppCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "App Check debug secret configured from Intent extra; DebugAppCheckProviderFactory installed.")
                return
            }

            // Only reuse DebugAppCheckProviderFactory without an Intent extra if this install
            // previously received a registered debug token via Intent extra (e.g. AI Studio emulator).
            val hasVerifiedInjectedSecret = metaPrefs.getBoolean(KEY_INJECTED_DEBUG_TOKEN, false) &&
                !debugPrefs.getString(DEBUG_SECRET_KEY, null).isNullOrBlank()

            if (hasVerifiedInjectedSecret) {
                firebaseAppCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "Reusing previously injected App Check debug secret; DebugAppCheckProviderFactory installed.")
                return
            }

            // Standalone / sideloaded debug APK on a real device (no injected debug token):
            // Use the provisioned reCAPTCHA Enterprise Android site key instead of generating an
            // unregistered random debug UUID (which causes "Firebase App Check token is invalid").
            if (installRecaptchaProviderIfConfigured(context, firebaseAppCheck)) {
                Log.d(TAG, "No injected debug token present; using RecaptchaAppCheckProviderFactory.")
                return
            }

            Log.w(TAG, "No debug token in Intent extra and no recaptcha_site_key found; falling back to DebugAppCheckProviderFactory.")
            firebaseAppCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        } else {
            installRecaptchaProviderIfConfigured(context, firebaseAppCheck)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun installRecaptchaProviderIfConfigured(
    context: Context,
    firebaseAppCheck: FirebaseAppCheck
): Boolean {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return false
    }
    val siteKey = context.getString(resId).trim()
    if (siteKey.isBlank()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return false
    }
    firebaseAppCheck.installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
    return true
}
