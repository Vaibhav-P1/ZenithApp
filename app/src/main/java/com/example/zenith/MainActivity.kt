package com.example.zenith

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.zenith.ui.components.TimerState
import com.example.zenith.ui.components.ZenithBottomNav
import com.example.zenith.ui.navigation.ZenithNavGraph
import com.example.zenith.ui.screens.home.FocusScreen
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ZenithTheme {

                val navController = rememberNavController()
                val currentBackStack by navController.currentBackStackEntryAsState()
                val currentRoute = currentBackStack?.destination?.route

                // ── Focus mode state lives HERE — above the Scaffold ──────
                // This is the key fix. When isFocusModeActive = true,
                // we render FocusScreen instead of the entire Scaffold.
                // The bottom nav, scaffold, everything disappears cleanly.
                var isFocusModeActive by remember { mutableStateOf(false) }
                var focusTimerSeconds by remember { mutableStateOf(0) }
                var focusTimerState by remember { mutableStateOf(TimerState.IDLE) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ZenithBlack)
                ) {
                    // Only render Scaffold when NOT in focus mode
                    if (!isFocusModeActive) {
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = ZenithBlack,
                            bottomBar = {
                                ZenithBottomNav(
                                    currentRoute = currentRoute,
                                    onNavigate = { route ->
                                        navController.navigate(route) {
                                            popUpTo(navController.graph.startDestinationId) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                            }
                        ) { innerPadding ->
                            ZenithNavGraph(
                                navController = navController,
                                modifier = Modifier.padding(innerPadding),
                                onEnterFocusMode = { seconds, state ->
                                    focusTimerSeconds = seconds
                                    focusTimerState = state
                                    isFocusModeActive = true
                                }
                            )
                        }
                    }

                    // Focus Mode — renders above, no Scaffold at all
                    if (isFocusModeActive) {
                        FocusScreen(
                            totalSeconds = focusTimerSeconds,
                            timerState = focusTimerState,
                            onExit = { isFocusModeActive = false }
                        )
                    }
                }
            }
        }
    }
}