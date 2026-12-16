package com.jarves.mh.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Built-in palettes. Each carries its own dark and light scheme. */
enum class ThemePalette(val storageId: String) {
    ANVIL("anvil"),
    SUNSET("sunset"),
    OCEAN("ocean"),
    TERMINAL("terminal"),
    SAKURA("sakura"),
    ;

    /** Read before the first composition (MainViewModel init) and on Settings changes. */
    object Registry {
        var current: ThemePalette by mutableStateOf(ANVIL)
    }
}

private data class PaletteBase(
    val primary: Color, val secondary: Color, val tertiary: Color,
    val background: Color, val surface: Color, val surfaceVariant: Color, val outline: Color,
)

/** Stable access point for screens reading the active palette's base colors. */
object ActiveThemePalette {
    val current: ThemePalette
        get() = ThemePalette.Registry.current

    fun set(palette: ThemePalette) {
        ThemePalette.Registry.current = palette
    }
}

// Historical val names kept: they are internal identifiers referenced from
// several screens. They resolve against the active palette at read time; the
// palette is snapshot state, so composition updates immediately on change.
val PocketOrange: Color get() = ActiveThemePalette.current.base.primary
val PocketBlue: Color get() = ActiveThemePalette.current.base.secondary
val PocketGreen: Color get() = ActiveThemePalette.current.base.tertiary
val PocketBackground: Color get() = ActiveThemePalette.current.base.background
val PocketSurface: Color get() = ActiveThemePalette.current.base.surface
val PocketSurfaceVariant: Color get() = ActiveThemePalette.current.base.surfaceVariant
val PocketOutline: Color get() = ActiveThemePalette.current.base.outline

private fun darkScheme(
    primary: Color, onPrimary: Color, primaryContainer: Color, onPrimaryContainer: Color,
    secondary: Color, onSecondary: Color, tertiary: Color, onTertiary: Color,
    background: Color, onBackground: Color, surface: Color,
    surfaceVariant: Color, onSurfaceVariant: Color, outline: Color, outlineVariant: Color,
): ColorScheme = darkColorScheme(
    primary = primary, onPrimary = onPrimary,
    primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
    secondary = secondary, onSecondary = onSecondary,
    tertiary = tertiary, onTertiary = onTertiary,
    background = background, onBackground = onBackground,
    surface = surface, onSurface = onBackground,
    surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant,
    outline = outline, outlineVariant = outlineVariant,
)

private fun lightScheme(
    primary: Color, primaryContainer: Color, onPrimaryContainer: Color,
    secondary: Color, tertiary: Color,
    background: Color, onBackground: Color,
    surfaceVariant: Color, onSurfaceVariant: Color,
    outline: Color, outlineVariant: Color,
): ColorScheme = lightColorScheme(
    primary = primary, onPrimary = Color(0xFFFFFFFF),
    primaryContainer = primaryContainer, onPrimaryContainer = onPrimaryContainer,
    secondary = secondary, onSecondary = Color(0xFFFFFFFF),
    tertiary = tertiary, onTertiary = Color(0xFFFFFFFF),
    background = background, onBackground = onBackground,
    surface = Color(0xFFFFFFFF), onSurface = onBackground,
    surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant,
    outline = outline, outlineVariant = outlineVariant,
)

private val ThemePalette.base: PaletteBase
    get() = when (this) {
        ThemePalette.ANVIL -> PaletteBase(
            Color(0xFFFFB224), Color(0xFF8AA0B5), Color(0xFF3DD68C),
            Color(0xFF0B0E12), Color(0xFF11151C), Color(0xFF1A2029), Color(0xFF2A333F),
        )
        ThemePalette.SUNSET -> PaletteBase(
            Color(0xFFFF8A5B), Color(0xFFF27DA8), Color(0xFFB98BFF),
            Color(0xFF120D14), Color(0xFF1A121C), Color(0xFF251A29), Color(0xFF3B2B3F),
        )
        ThemePalette.OCEAN -> PaletteBase(
            Color(0xFF38BDF8), Color(0xFF7DA7FF), Color(0xFF818CF8),
            Color(0xFF0B1220), Color(0xFF111B2E), Color(0xFF17233A), Color(0xFF24324D),
        )
        ThemePalette.TERMINAL -> PaletteBase(
            Color(0xFF22C55E), Color(0xFFA3E635), Color(0xFF2DD4BF),
            Color(0xFF0A0F0A), Color(0xFF101810), Color(0xFF162116), Color(0xFF233326),
        )
        ThemePalette.SAKURA -> PaletteBase(
            Color(0xFFF9A8D4), Color(0xFFF472B6), Color(0xFFC4B5FD),
            Color(0xFF140E12), Color(0xFF1C1218), Color(0xFF261A22), Color(0xFF3B2A35),
        )
    }

private val ThemePalette.schemes: Pair<ColorScheme, ColorScheme>
    get() = when (this) {
        ThemePalette.ANVIL -> darkScheme(
            Color(0xFFFFB224), Color(0xFF201300), Color(0xFF4D3800), Color(0xFFFFD889),
            Color(0xFF8AA0B5), Color(0xFF0B141D), Color(0xFF3DD68C), Color(0xFF042015),
            Color(0xFF0B0E12), Color(0xFFE8EDF2), Color(0xFF11151C),
            Color(0xFF1A2029), Color(0xFF9AA7B4), Color(0xFF2A333F), Color(0xFF232C38),
        ) to lightScheme(
            Color(0xFFA66A00), Color(0xFFFFE3B3), Color(0xFF3A2400),
            Color(0xFF51606E), Color(0xFF15803D),
            Color(0xFFF6F7F9), Color(0xFF14181D),
            Color(0xFFE6E9EE), Color(0xFF55606B),
            Color(0xFFC3CBD4), Color(0xFFD8DEE5),
        )
        ThemePalette.SUNSET -> darkScheme(
            Color(0xFFFF8A5B), Color(0xFF2B1207), Color(0xFF4A2012), Color(0xFFFFD9C7),
            Color(0xFFF27DA8), Color(0xFF3A0A20), Color(0xFFB98BFF), Color(0xFF2A1058),
            Color(0xFF120D14), Color(0xFFF4EAE6), Color(0xFF1A121C),
            Color(0xFF251A29), Color(0xFFB5A6AE), Color(0xFF3B2B3F), Color(0xFF4A374E),
        ) to lightScheme(
            Color(0xFFD9603A), Color(0xFFFFDCCB), Color(0xFF4A1508),
            Color(0xFFC2457E), Color(0xFF7C4DC4),
            Color(0xFFFBF4F0), Color(0xFF241A20),
            Color(0xFFF1E4E7), Color(0xFF6B5560),
            Color(0xFFE2CFD6), Color(0xFFEAD9DE),
        )
        ThemePalette.OCEAN -> darkScheme(
            Color(0xFF38BDF8), Color(0xFF04202F), Color(0xFF0C3B57), Color(0xFFCFEFFF),
            Color(0xFF7DA7FF), Color(0xFF0D1F55), Color(0xFF818CF8), Color(0xFF1D2659),
            Color(0xFF0B1220), Color(0xFFE3EBF5), Color(0xFF111B2E),
            Color(0xFF17233A), Color(0xFF9FAEC6), Color(0xFF24324D), Color(0xFF2C3D5C),
        ) to lightScheme(
            Color(0xFF0E7CB8), Color(0xFFD3EDFF), Color(0xFF00344D),
            Color(0xFF3F63D9), Color(0xFF4F63C8),
            Color(0xFFF4F8FC), Color(0xFF17202B),
            Color(0xFFE2EAF4), Color(0xFF51617A),
            Color(0xFFD0DCE8), Color(0xFFDCE5EF),
        )
        ThemePalette.TERMINAL -> darkScheme(
            Color(0xFF22C55E), Color(0xFF04180A), Color(0xFF0D3D1E), Color(0xFFC8F7D8),
            Color(0xFFA3E635), Color(0xFF1B2606), Color(0xFF2DD4BF), Color(0xFF04322B),
            Color(0xFF0A0F0A), Color(0xFFE4F0E6), Color(0xFF101810),
            Color(0xFF162116), Color(0xFF9DB2A2), Color(0xFF233326), Color(0xFF2C4030),
        ) to lightScheme(
            Color(0xFF15803D), Color(0xFFD3F5DF), Color(0xFF04330F),
            Color(0xFF4D7C0F), Color(0xFF0D9488),
            Color(0xFFF4FAF5), Color(0xFF14201A),
            Color(0xFFE0EBE3), Color(0xFF4E6055),
            Color(0xFFCFE0D4), Color(0xFFDCE9DF),
        )
        ThemePalette.SAKURA -> darkScheme(
            Color(0xFFF9A8D4), Color(0xFF2E0A1E), Color(0xFF4D1330), Color(0xFFFFD9EC),
            Color(0xFFF472B6), Color(0xFF39091F), Color(0xFFC4B5FD), Color(0xFF2C1E52),
            Color(0xFF140E12), Color(0xFFF5EAF0), Color(0xFF1C1218),
            Color(0xFF261A22), Color(0xFFBCA5B2), Color(0xFF3B2A35), Color(0xFF4C3743),
        ) to lightScheme(
            Color(0xFFC22577), Color(0xFFFFD9EC), Color(0xFF4A0C2B),
            Color(0xFFB93B8A), Color(0xFF7C5CD6),
            Color(0xFFFDF5F8), Color(0xFF241A20),
            Color(0xFFF4E4EC), Color(0xFF6B5560),
            Color(0xFFE4D0DA), Color(0xFFEDDDE5),
        )
    }

private val ThemePalette.darkColors: ColorScheme
    get() = schemes.first

private val ThemePalette.lightColors: ColorScheme
    get() = schemes.second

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

    val palette = ActiveThemePalette.current
    MaterialTheme(
        colorScheme = if (isDark) palette.darkColors else palette.lightColors,
        typography = mtTypography(),
        shapes = MTShapes,
        content = content,
    )
}
