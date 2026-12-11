package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

data class GymSemanticColors(
    val activeGreen: Color,
    val activeGreenContainer: Color,
    val warningAmber: Color,
    val warningAmberContainer: Color,
    val alertCoral: Color,
    val alertCoralContainer: Color,
    val infoCyan: Color,
    val infoCyanContainer: Color,
    val accentVolt: Color,
    val onAccentVolt: Color,
    val isDark: Boolean
)

val LocalGymSemanticColors = staticCompositionLocalOf {
    GymSemanticColors(
        activeGreen = EmeraldActive,
        activeGreenContainer = EmeraldContainerLight,
        warningAmber = AmberWarning,
        warningAmberContainer = AmberContainerLight,
        alertCoral = CoralAlert,
        alertCoralContainer = CoralContainerLight,
        infoCyan = CyanInfo,
        infoCyanContainer = CyanContainerLight,
        accentVolt = RoyalSkyBlue,
        onAccentVolt = PureIceWhite,
        isDark = false
    )
}

private val SkyLuxuryLightColorScheme = lightColorScheme(
    primary = RoyalSkyBlue,
    onPrimary = PureIceWhite,
    primaryContainer = PastelSkyCard,
    onPrimaryContainer = DeepRoyalInk,
    secondary = CyanAzure,
    onSecondary = PureIceWhite,
    secondaryContainer = CyanContainerLight,
    onSecondaryContainer = DeepRoyalInk,
    tertiary = OrchidLavender,
    onTertiary = PureIceWhite,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = DeepRoyalInk,
    background = SkyAzureCanvas,
    onBackground = DeepRoyalInk,
    surface = PastelSkySurface,
    onSurface = DeepRoyalInk,
    surfaceVariant = PastelSkyCard,
    onSurfaceVariant = RichSapphireInk,
    outline = OutlinePastelBlue,
    outlineVariant = OutlinePastelBlue,
    error = CoralAlert,
    onError = PureIceWhite,
    errorContainer = CoralContainerLight,
    onErrorContainer = CoralAlert
)

private val MidnightDarkColorScheme = darkColorScheme(
    primary = DarkPrimaryBlue,
    onPrimary = PureIceWhite,
    primaryContainer = Color(0xFF1D3261),
    onPrimaryContainer = Color(0xFFDCEBFF),
    secondary = DarkCyanAzure,
    onSecondary = MidnightCanvas,
    secondaryContainer = Color(0xFF12304A),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = DarkOrchidLavender,
    onTertiary = MidnightCanvas,
    tertiaryContainer = Color(0xFF2B204D),
    onTertiaryContainer = Color(0xFFEDE9FE),
    background = MidnightCanvas,
    onBackground = DarkInkPrimary,
    surface = MidnightSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = MidnightCard,
    onSurfaceVariant = DarkInkSecondary,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineSubtle,
    error = CoralAlertDark,
    onError = MidnightCanvas,
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralAlertDark
)

@Composable
fun ApexPulseTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDarkTheme
                controller.isAppearanceLightNavigationBars = !useDarkTheme
            }
        }
    }

    val colorScheme = if (useDarkTheme) MidnightDarkColorScheme else SkyLuxuryLightColorScheme
    val semanticColors = if (useDarkTheme) {
        GymSemanticColors(
            activeGreen = EmeraldActiveDark,
            activeGreenContainer = EmeraldContainerDark,
            warningAmber = AmberWarningDark,
            warningAmberContainer = AmberContainerDark,
            alertCoral = CoralAlertDark,
            alertCoralContainer = CoralContainerDark,
            infoCyan = CyanInfoDark,
            infoCyanContainer = CyanContainerDark,
            accentVolt = DarkPrimaryBlue,
            onAccentVolt = PureIceWhite,
            isDark = true
        )
    } else {
        GymSemanticColors(
            activeGreen = EmeraldActive,
            activeGreenContainer = EmeraldContainerLight,
            warningAmber = AmberWarning,
            warningAmberContainer = AmberContainerLight,
            alertCoral = CoralAlert,
            alertCoralContainer = CoralContainerLight,
            infoCyan = CyanInfo,
            infoCyanContainer = CyanContainerLight,
            accentVolt = RoyalSkyBlue,
            onAccentVolt = PureIceWhite,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalGymSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ApexPulseTypography,
            shapes = ApexPulseShapes,
            content = content
        )
    }
}
