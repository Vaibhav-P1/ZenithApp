package com.example.zenith

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.example.zenith.ui.screens.home.HomeScreen
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithTheme

// ─────────────────────────────────────────────────────────────────────────────
// MainActivity — Entry point of Zenith
//
// Responsibilities (deliberately minimal):
//   1. Enable edge-to-edge so our UI draws behind status + nav bars
//   2. Set the Compose content tree
//   3. Apply ZenithTheme as the root wrapper
//   4. Hand off immediately to HomeScreen
//
// MainActivity should never contain business logic or UI layout.
// It is just the Android entry point that bootstraps Compose.
//
// What you'll learn here:
//   • ComponentActivity — the modern Activity base class for Compose
//   • enableEdgeToEdge() — makes content draw behind system bars
//   • setContent { } — replaces XML layouts, sets the Compose root
//   • Theme wrapping — why ZenithTheme wraps everything at the top level
// ─────────────────────────────────────────────────────────────────────────────

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // enableEdgeToEdge() tells Android our app will handle its own
        // insets — so the UI draws behind the status bar and nav bar.
        // This is what gives Zenith that full-bleed premium look.
        enableEdgeToEdge()

        setContent {

            // ZenithTheme wraps everything — this is how Material 3 theming
            // works in Compose. Any composable inside this tree can access
            // MaterialTheme.colorScheme, MaterialTheme.typography etc.
            ZenithTheme {

                // Box fills the entire screen with our background color
                // This prevents any white flash during startup
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ZenithBlack)
                ) {
                    HomeScreen()
                }
            }
        }
    }
}