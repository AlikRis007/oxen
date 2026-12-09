package com.nexo.app

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColors = darkColorScheme(
    primary = Color(0xFF2DD4BF), onPrimary = Color(0xFF042F2A),
    secondary = Color(0xFF8B5CF6),
    background = Color(0xFF14161B), onBackground = Color(0xFFF2F4F8),
    surface = Color(0xFF1E2128), onSurface = Color(0xFFF2F4F8),
    surfaceVariant = Color(0xFF272B34), onSurfaceVariant = Color(0xFF9AA1AE),
    primaryContainer = Color(0xFF134E4A), onPrimaryContainer = Color(0xFFCCFBF1),
    secondaryContainer = Color(0xFF134E4A), onSecondaryContainer = Color(0xFFCCFBF1),
    outline = Color(0xFF3A3F4B), error = Color(0xFFFF6B6B)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0D9488), onPrimary = Color.White,
    secondary = Color(0xFF7C3AED),
    background = Color(0xFFF4F5F7), onBackground = Color(0xFF14161B),
    surface = Color.White, onSurface = Color(0xFF14161B),
    surfaceVariant = Color(0xFFE9EBEF), onSurfaceVariant = Color(0xFF5B6270),
    primaryContainer = Color(0xFFCCFBF1), onPrimaryContainer = Color(0xFF042F2A),
    secondaryContainer = Color(0xFFCCFBF1), onSecondaryContainer = Color(0xFF042F2A),
    outline = Color(0xFFCBD0D8), error = Color(0xFFDC2626)
)

@Composable
fun NexoTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.surface.toArgb()
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !dark
            ctrl.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = colors, content = content)
}
