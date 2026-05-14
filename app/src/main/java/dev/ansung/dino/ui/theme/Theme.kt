package dev.ansung.dino.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = SageGreen,
    secondary = SlateGrey,
    tertiary = EarthBrown,
    background = DarkSlate,
    surface = DarkSlate,
    onPrimary = DinoOnPrimary,
    onSecondary = DinoOnSecondary,
    onBackground = DinoSurface,
    onSurface = DinoSurface
)

private val LightColorScheme = lightColorScheme(
    primary = DinoPrimary,
    secondary = DinoSecondary,
    tertiary = DinoTertiary,
    background = DinoBackground,
    surface = DinoSurface,
    onPrimary = DinoOnPrimary,
    onSecondary = DinoOnSecondary,
    onBackground = DinoOnBackground,
    onSurface = DinoOnSurface
)

@Composable
fun DinoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.primary.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
