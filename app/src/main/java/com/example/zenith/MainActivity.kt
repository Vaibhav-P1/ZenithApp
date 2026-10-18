package com.example.zenith

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import com.example.zenith.ui.components.ZenithNavRail
import com.example.zenith.ui.navigation.navSelection
import com.example.zenith.ui.util.isExpandedWidth
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
import com.example.zenith.ui.theme.ZenithPlatinum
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

                var isFocusModeActive by rememberSaveable { mutableStateOf(false) }
                val isSigningIn by authViewModel.isSigningIn.collectAsStateWithLifecycle()

                // Back leaves Focus mode instead of closing the app
                BackHandler(enabled = isFocusModeActive) { isFocusModeActive = false }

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
                                // Waiting to learn whether someone is signed in (app start only)
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(ZenithBlack),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color       = ZenithPlatinum,
                                        strokeWidth = 1.5.dp,
                                        modifier    = Modifier.size(32.dp)
                                    )
                                }
                            }
                            is AuthState.LoggedOut,
                            is AuthState.Error -> {
                                LoginScreen(
                                    authViewModel = authViewModel,
                                    isLoading = isSigningIn,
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
                                    val onNavigate: (String) -> Unit = { route ->
                                        navController.navigate(route) {
                                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                    val selectedRoute = navSelection(currentRoute)
                                    if (isExpandedWidth()) {
                                        Row(modifier = Modifier.fillMaxSize()) {
                                            ZenithNavRail(currentRoute = selectedRoute, onNavigate = onNavigate)
                                            ZenithNavGraph(
                                                navController = navController,
                                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                                onEnterFocusMode = { _, _ -> isFocusModeActive = true }
                                            )
                                        }
                                    } else {
                                        Scaffold(
                                            modifier = Modifier.fillMaxSize(),
                                            containerColor = ZenithBlack,
                                            bottomBar = {
                                                ZenithBottomNav(currentRoute = selectedRoute, onNavigate = onNavigate)
                                            }
                                        ) { innerPadding ->
                                            ZenithNavGraph(
                                                navController = navController,
                                                modifier = Modifier.padding(innerPadding),
                                                onEnterFocusMode = { _, _ -> isFocusModeActive = true }
                                            )
                                        }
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