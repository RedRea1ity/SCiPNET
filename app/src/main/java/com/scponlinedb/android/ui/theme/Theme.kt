package com.scponlinedb.android.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.scponlinedb.android.data.model.ThemeMode

val LocalScpPalette = staticCompositionLocalOf { DarkScpPalette }

private val ScpShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp)
)

@Composable
fun isDarkThemeResolved(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun ScpDatabaseTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = isDarkThemeResolved(themeMode)
    val palette = if (isDark) DarkScpPalette else LightScpPalette

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.crimson,
            onPrimary = Color.White,
            primaryContainer = palette.crimsonSoft,
            onPrimaryContainer = palette.crimson,
            secondary = palette.inkSecondary,
            onSecondary = palette.bgApp,
            background = palette.bgApp,
            onBackground = palette.inkPrimary,
            surface = palette.bgSurface,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.bgElevated,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.border,
            outlineVariant = palette.borderStrong,
            error = palette.statusRed
        )
    } else {
        lightColorScheme(
            primary = palette.crimson,
            onPrimary = Color.White,
            primaryContainer = palette.crimsonSoft,
            onPrimaryContainer = palette.crimson,
            secondary = palette.inkSecondary,
            onSecondary = Color.White,
            background = palette.bgApp,
            onBackground = palette.inkPrimary,
            surface = palette.bgSurface,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.bgElevated,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.border,
            outlineVariant = palette.borderStrong,
            error = palette.statusRed
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalScpPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ScpTypography,
            shapes = ScpShapes,
            content = content
        )
    }
}
