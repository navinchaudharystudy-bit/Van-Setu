package com.example

import android.app.Application
import android.util.Log
import com.example.core.CrashStateHolder
import com.google.firebase.FirebaseApp

private const val TAG = "VanSetuApplication"

class VanSetuApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Install global uncaught exception handler before any SDK initialization.
        CrashStateHolder.installGlobalExceptionHandler(this)

        // Safely initialize Firebase so missing/invalid config never crashes app launch.
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val initialized = FirebaseApp.initializeApp(this)
                if (initialized == null) {
                    Log.w(TAG, "FirebaseApp.initializeApp returned null; continuing in offline-safe mode.")
                } else {
                    Log.d(TAG, "FirebaseApp initialized safely: ${initialized.name}")
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Firebase initialization failed safely; continuing without crash.", t)
        }
    }
}
