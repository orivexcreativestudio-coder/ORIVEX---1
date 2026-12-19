package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp

private const val TAG = "AppCheckInit"

/**
 * Configures Firebase App Check before any UI, ViewModel, or Firebase call.
 *
 * The concrete provider is supplied via build-variant source sets so release APKs
 * never bundle or reference `DebugAppCheckProviderFactory`:
 * - `src/debug`: `DebugAppCheckProviderFactory` (reads `FIREBASE_APPCHECK_DEBUG_TOKEN` Intent extra)
 * - `src/release`: `RecaptchaAppCheckProviderFactory` (uses `recaptcha_site_key` for direct APK distribution)
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        installAppCheckProvider(context, intent)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
