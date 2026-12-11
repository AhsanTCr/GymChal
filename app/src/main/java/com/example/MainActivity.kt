package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.hooks.rememberThemeController
import com.example.navigation.ApexPulseAppNavHost
import com.example.ui.theme.ApexPulseTheme
import com.example.ui.theme.AppThemeMode
import com.example.utils.NotificationHelper

class MainActivity : ComponentActivity() {

    private var openAppUpdatesRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            val (themeMode, setThemeMode) = rememberThemeController(AppThemeMode.LIGHT)
            ApexPulseTheme(themeMode = themeMode) {
                ApexPulseAppNavHost(
                    currentThemeMode = themeMode,
                    onChangeThemeMode = setThemeMode,
                    openAppUpdatesRequested = openAppUpdatesRequested,
                    onConsumedOpenAppUpdates = { openAppUpdatesRequested = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_APP_UPDATES, false) == true) {
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_APP_UPDATES)
            openAppUpdatesRequested = true
        }
    }
}
