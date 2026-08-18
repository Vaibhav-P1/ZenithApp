package com.example.zenith

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.zenith.ui.components.ZenithBottomNav
import com.example.zenith.ui.navigation.ZenithNavGraph
import com.example.zenith.ui.screens.auth.LoginScreen
import com.example.zenith.ui.screens.home.FocusScreen
import com.example.zenith.ui.screens.splash.SplashScreen
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithTheme
import com.example.zenith.viewmodel.AuthState
import com.example.zenith.viewmodel.AuthViewModel
import com.example.zenith.viewmodel.HomeViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val authViewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ZenithTheme {
                var showSplash by remember { mutableStateOf(true) }
                val authState by authViewModel.authState.collectAsStateWithLifecycle()
                val navController = rememberNavController()
                val currentBackStack by navController.currentBackStackEntryAsState()
                val currentRoute = currentBackStack?.destination?.route

                var isFocusModeActive by remember { mutableStateOf(false) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ZenithBlack)
                ) {
                    if (showSplash) {
                        SplashScreen(onSplashComplete = { showSplash = false })
                    } else {
                        when (authState) {
                            is AuthState.Loading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(ZenithBlack)
                                )
                            }
                            is AuthState.LoggedOut,
                            is AuthState.Error -> {
                                LoginScreen(
                                    authViewModel = authViewModel,
                                    isLoading = authState is AuthState.Loading,
                                    error = (authState as? AuthState.Error)?.message
                                )
                            }
                            is AuthState.LoggedIn -> {
                                val homeViewModel: HomeViewModel = hiltViewModel()
                                val liveTotalSeconds by homeViewModel.totalSeconds
                                    .collectAsStateWithLifecycle()
                                val liveTimerState by homeViewModel.timerState
                                    .collectAsStateWithLifecycle()

                                if (!isFocusModeActive) {
                                    Scaffold(
                                        modifier = Modifier.fillMaxSize(),
                                        containerColor = ZenithBlack,
                                        bottomBar = {
                                            ZenithBottomNav(
                                                currentRoute = currentRoute,
                                                onNavigate = { route ->
                                                    navController.navigate(route) {
                                                        popUpTo(
                                                            navController.graph.startDestinationId
                                                        ) { saveState = true }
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
                                            onEnterFocusMode = { _, _ ->
                                                isFocusModeActive = true
                                            }
                                        )
                                    }
                                }
                                if (isFocusModeActive) {
                                    FocusScreen(
                                        totalSeconds = liveTotalSeconds,
                                        timerState   = liveTimerState,
                                        onExit       = { isFocusModeActive = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}