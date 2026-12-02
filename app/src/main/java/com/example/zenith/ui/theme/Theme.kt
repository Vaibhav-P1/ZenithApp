package com.example.zenith.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.core.view.WindowCompat

// ─────────────────────────────────────────────────────────────────────────────
// ZENITH THEME
//
// Zenith is dark-only. No light theme. This is intentional — the aura
// effects, glassmorphism, and platinum palette only make sense on dark.
// ─────────────────────────────────────────────────────────────────────────────

private val ZenithColorScheme = darkColorScheme(

    // Core surfaces
    background          = ZenithBlack,
    surface             = ZenithSurface,
    surfaceVariant      = ZenithSurfaceVar,

    // Primary = Platinum white (used by Material components automatically)
    primary             = ZenithPlatinum,
    onPrimary           = ZenithBlack,
    primaryContainer    = ZenithSurfaceVar,
    onPrimaryContainer  = ZenithPlatinum,

    // Secondary = Silver (inactive states)
    secondary           = ZenithSilver,
    onSecondary         = ZenithBlack,

    // Text
    onBackground        = ZenithPlatinum,
    onSurface           = ZenithPlatinum,
    onSurfaceVariant    = ZenithSilver,

    // Error = Rose
    error               = ZenithRose,
    onError             = ZenithBlack,

    // Accent = Amber (the timer, streaks and goals; nothing else)
    tertiary            = ZenithAmber,
    onTertiary          = ZenithBlack,

    // Tonal surface steps, so Material components stay on-palette
    surfaceContainerLowest  = ZenithBlack,
    surfaceContainerLow     = ZenithSurface,
    surfaceContainer        = ZenithSurfaceVar,
    surfaceContainerHigh    = ZenithContainerHigh,
    surfaceContainerHighest = ZenithContainerHigh,
    scrim                   = ZenithBlack,

    // Outlines (card borders, dividers)
    outline             = ZenithBorderMid,
    outlineVariant      = ZenithBorderSubtle,
)

@Composable
fun ZenithTheme(content: @Composable () -> Unit) {

    val view = LocalView.current

    // System bars are painted the app background colour so there is no seam with the content,
    // with light icons (the app is dark-only). MainActivity enables edge-to-edge.
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window

            window.statusBarColor  = ZenithBlack.toArgb()
            window.navigationBarColor = ZenithBlack.toArgb()

            // Tell the system our bars are dark so it uses light icons
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars     = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = ZenithColorScheme,
        typography  = ZenithTypography,
        shapes      = ZenithShapes
    ) {
        // Every Text inherits our body font, even where a screen only sets a size or weight.
        // Only the family is set here, so sizes and line heights stay under each Text's control.
        // Every screen reads LocalMotionPolicy to honour the "Remove animations" setting.
        CompositionLocalProvider(LocalMotionPolicy provides rememberMotionPolicy()) {
            ProvideTextStyle(TextStyle(fontFamily = ZenithBodyFontFamily), content)
        }
    }
}