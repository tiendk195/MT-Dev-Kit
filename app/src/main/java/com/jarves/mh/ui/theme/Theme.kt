package com.jarves.mh.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Dark Sunset palette. The historical val names are kept: they are internal
// identifiers referenced from several screens, and only the hues changed.
val PocketOrange = Color(0xFFFF8A5B) // sunset coral-orange (primary)
val PocketBlue = Color(0xFFF27DA8)   // dusk rose (secondary)
val PocketGreen = Color(0xFFB98BFF)  // evening violet (tertiary)
val PocketBackground = Color(0xFF120D14)
val PocketSurface = Color(0xFF1A121C)
val PocketSurfaceVariant = Color(0xFF251A29)
val PocketOutline = Color(0xFF3B2B3F)

private val DarkColors = darkColorScheme(
    primary = PocketOrange,
    onPrimary = Color(0xFF2B1207),
    primaryContainer = Color(0xFF4A2012),
    onPrimaryContainer = Color(0xFFFFD9C7),
    secondary = PocketBlue,
    onSecondary = Color(0xFF3A0A20),
    tertiary = PocketGreen,
    onTertiary = Color(0xFF2A1058),
    background = PocketBackground,
    onBackground = Color(0xFFF4EAE6),
    surface = PocketSurface,
    onSurface = Color(0xFFF4EAE6),
    surfaceVariant = PocketSurfaceVariant,
    onSurfaceVariant = Color(0xFFB5A6AE),
    outline = PocketOutline,
    outlineVariant = Color(0xFF4A374E),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFD9603A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCCB),
    onPrimaryContainer = Color(0xFF4A1508),
    secondary = Color(0xFFC2457E),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF7C4DC4),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFBF4F0),
    onBackground = Color(0xFF241A20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF241A20),
    surfaceVariant = Color(0xFFF1E4E7),
    onSurfaceVariant = Color(0xFF6B5560),
    outline = Color(0xFFE2CFD6),
    outlineVariant = Color(0xFFEAD9DE),
)

enum class AppThemeMode { SYSTEM, DARK, LIGHT }

@Composable
fun PocketTheme(themeMode: AppThemeMode = AppThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    MaterialTheme(
        colorScheme = if (isDark) DarkColors else LightColors,
        content = content,
    )
}
