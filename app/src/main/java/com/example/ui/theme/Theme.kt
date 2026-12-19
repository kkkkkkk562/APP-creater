package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF242742),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = StudioGreen,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF0B3828),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = StudioPurple,
    onTertiary = Color.White,
    background = StudioDarkBg,
    onBackground = Color(0xFFE2E8F0),
    surface = StudioDarkSurface,
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = StudioDarkPanelBg,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = StudioDarkBorder,
    outlineVariant = Color(0xFF333A4D),
    error = StudioRed,
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Android Studio defaults to dark theme
    content: @Composable () -> Unit
) {
    val colorScheme = StudioDarkColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            var ctx = view.context
            while (ctx is android.content.ContextWrapper) {
                if (ctx is Activity) break
                ctx = ctx.baseContext
            }
            val activity = ctx as? Activity
            activity?.window?.let { window ->
                window.statusBarColor = StudioDarkHeader.toArgb()
                window.navigationBarColor = StudioDarkHeader.toArgb()
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
