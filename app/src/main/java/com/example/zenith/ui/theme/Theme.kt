package com.example.zenith.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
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

    // Outlines (card borders, dividers)
    outline             = ZenithBorderSubtle,
    outlineVariant      = ZenithBorderMid,
)

@Composable
fun ZenithTheme(content: @Composable () -> Unit) {

    val view = LocalView.current

    // Make status bar and nav bar fully transparent so our UI bleeds edge-to-edge
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window

            // Transparent bars — our content draws behind them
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
        content     = content
    )
}