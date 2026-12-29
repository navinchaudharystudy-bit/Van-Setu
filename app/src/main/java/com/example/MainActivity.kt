package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.CrashFallbackScreen
import com.example.core.CrashStateHolder
import com.example.core.StartupCrashInfo
import com.example.core.configureAppCheck
import com.example.core.toCrashInfo
import com.example.ui.VanSetuApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Ensure global uncaught exception handler is installed even if launched directly.
        CrashStateHolder.installGlobalExceptionHandler(this)

        var initialStartupError: StartupCrashInfo? = null

        try {
            // STEP 1: Safely configure Firebase App Check with launch intent before UI or ViewModels
            configureAppCheck(this, intent)
        } catch (t: Throwable) {
            Log.e("MainActivity", "Startup App Check error caught safely", t)
        }

        // STEP 2: Enable Edge-to-Edge and render Van Setu with crash fallback guard
        try {
            enableEdgeToEdge()
        } catch (t: Throwable) {
            Log.e("MainActivity", "enableEdgeToEdge failed safely", t)
            initialStartupError = t.toCrashInfo(title = "Display Initialization Error")
        }

        setContent {
            val runtimeCrash by CrashStateHolder.crashInfo.collectAsStateWithLifecycle()
            val activeCrash = runtimeCrash ?: initialStartupError
            if (activeCrash != null) {
                MaterialTheme {
                    CrashFallbackScreen(
                        crashInfo = activeCrash,
                        onRetry = {
                            CrashStateHolder.clear()
                            initialStartupError = null
                            recreate()
                        }
                    )
                }
            } else {
                VanSetuApp()
            }
        }
    }
}
