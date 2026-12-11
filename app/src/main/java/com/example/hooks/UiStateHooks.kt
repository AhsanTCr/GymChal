package com.example.hooks

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.ui.theme.AppThemeMode

private const val THEME_PREFS_NAME = "gymimpulse_ui_prefs"
private const val KEY_THEME_MODE = "app_theme_mode"

/**
 * Standard UI state wrapper for asynchronous operations.
 */
sealed class UiState<out T> {
    data object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
}

@Composable
fun rememberThemeController(
    initialMode: AppThemeMode = AppThemeMode.LIGHT
): Pair<AppThemeMode, (AppThemeMode) -> Unit> {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.applicationContext.getSharedPreferences(THEME_PREFS_NAME, Context.MODE_PRIVATE)
    }
    var mode by remember(prefs) {
        val savedName = prefs.getString(KEY_THEME_MODE, null)
        val parsed = AppThemeMode.entries.firstOrNull { it.name == savedName } ?: initialMode
        mutableStateOf(parsed)
    }
    return mode to { updated ->
        mode = updated
        prefs.edit().putString(KEY_THEME_MODE, updated.name).apply()
    }
}

@Composable
fun rememberDebouncedAction(
    debounceMs: Long = 400L,
    onAction: () -> Unit
): () -> Unit {
    var lastClickTime by remember { mutableLongStateOf(0L) }
    return remember(debounceMs, onAction) {
        {
            val now = System.currentTimeMillis()
            if (now - lastClickTime >= debounceMs) {
                lastClickTime = now
                onAction()
            }
        }
    }
}
