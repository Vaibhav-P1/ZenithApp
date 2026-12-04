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
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.example.zenith.data.local.prefs.OnboardingStore
import com.example.zenith.domain.onboarding.AppEntry
import com.example.zenith.domain.onboarding.AuthPhase
import com.example.zenith.domain.onboarding.Entry
import com.example.zenith.ui.components.ZenithBottomNav
import com.example.zenith.ui.navigation.ZenithNavGraph
import com.example.zenith.ui.screens.auth.LoginScreen
import com.example.zenith.ui.screens.home.FocusScreen
import com.example.zenith.ui.screens.onboarding.OnboardingScreen
import com.example.zenith.ui.screens.splash.SplashScreen
import com.example.zenith.ui.theme.LocalMotionPolicy
import com.example.zenith.ui.theme.MotionPolicy
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithMotion
import com.example.zenith.ui.theme.ZenithTheme
import com.example.zenith.viewmodel.AuthState
import com.example.zenith.viewmodel.AuthViewModel
import com.example.zenith.viewmodel.HomeViewModel
import com.example.zenith.viewmodel.TourViewModel
import com.example.zenith.domain.onboarding.TourFlow
import com.example.zenith.domain.onboarding.TourScreen
import com.example.zenith.ui.components.tour.LocalTour
import com.example.zenith.ui.components.tour.TourController
import com.example.zenith.ui.components.tour.TourOverlay
import com.example.zenith.ui.navigation.Screen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val authViewModel: AuthViewModel by viewModels()

    @Inject lateinit var onboardingStore: OnboardingStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ZenithTheme {
                var showSplash by remember { mutableStateOf(true) }
                val authState by authViewModel.authState.collectAsStateWithLifecycle()
                // Created once for the activity (outside the entry cross-fade): a NavController
                // dropped on sign-out would keep its screens' ViewModels alive until the activity ends.
                val navController = rememberNavController()
                // null until the stored flag has loaded
                val onboardingSeen by remember { onboardingStore.onboardingSeen }
                    .collectAsStateWithLifecycle(initialValue = null)

                val authPhase = when (authState) {
                    is AuthState.Loading -> AuthPhase.Loading
                    is AuthState.LoggedIn -> AuthPhase.SignedIn
                    is AuthState.LoggedOut, is AuthState.Error -> AuthPhase.SignedOut
                }
                val entry = AppEntry.decide(!showSplash, onboardingSeen, authPhase)

                // Anyone signed in (including people upgrading from an older version) has no use
                // for onboarding, so it is marked seen and never shown after they sign out.
                LaunchedEffect(authPhase, onboardingSeen) {
                    if (authPhase == AuthPhase.SignedIn && onboardingSeen == false) {
                        onboardingStore.markOnboardingSeen()
                    }
                }

                val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
                AnimatedContent(
                    targetState = entry,
                    transitionSpec = {
                        if (reduced) EnterTransition.None togetherWith ExitTransition.None
                        else fadeIn(tween(ZenithMotion.EMPHASIZED)) togetherWith
                            fadeOut(tween(ZenithMotion.EMPHASIZED))
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ZenithBlack),
                    label = "appEntry"
                ) { target ->
                    when (target) {
                        // The wordmark also covers the wait for the account and the stored flag.
                        Entry.Splash -> SplashScreen(onSplashComplete = { showSplash = false })
                        Entry.Onboarding -> OnboardingScreen(onFinished = {})
                        Entry.Login -> LoginScreen(
                            authViewModel = authViewModel,
                            isLoading = authViewModel.isSigningIn.collectAsStateWithLifecycle().value,
                            error = (authState as? AuthState.Error)?.message
                        )
                        Entry.Home -> SignedInApp(navController)
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedInApp(navController: NavHostController) {
    val currentBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStack?.destination?.route

    var isFocusModeActive by rememberSaveable { mutableStateOf(false) }

    // Back leaves Focus mode instead of closing the app
    BackHandler(enabled = isFocusModeActive) { isFocusModeActive = false }

    val homeViewModel: HomeViewModel = hiltViewModel()
    val liveTotalSeconds by homeViewModel.totalSeconds.collectAsStateWithLifecycle()
    val liveTimerState by homeViewModel.timerState.collectAsStateWithLifecycle()

    val onNavigate: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // ── Guided tour: owed once to a new install, replayable from Profile ──
    val tourViewModel: TourViewModel = hiltViewModel()
    val tourStep by tourViewModel.step.collectAsStateWithLifecycle()
    val readiness by tourViewModel.readiness.collectAsStateWithLifecycle()
    val unlock by homeViewModel.unlockToShow.collectAsStateWithLifecycle()
    val tour = remember { TourController(replay = tourViewModel::start) }
    val mayAutoStart = TourFlow.shouldAutoStart(
        pending = readiness.pending,
        signedIn = readiness.signedIn,
        goalChosen = readiness.goalChosen,
        restoreSettled = readiness.restoreSettled,
        unlockOpen = unlock != null,
        focusOpen = isFocusModeActive,
        onHome = currentRoute == Screen.Home.route
    )
    LaunchedEffect(mayAutoStart) { if (mayAutoStart) tourViewModel.autoStart() }
    // Each step opens the tab its control lives on.
    LaunchedEffect(tourStep) {
        val step = tourStep?.let(tourViewModel::stepAt) ?: return@LaunchedEffect
        val route = when (step.screen) {
            TourScreen.HOME -> Screen.Home.route
            TourScreen.PROFILE -> Screen.Profile.route
        }
        if (currentRoute != route) onNavigate(route)
    }
    val endTour = {
        tourViewModel.finish()
        if (currentRoute != Screen.Home.route) onNavigate(Screen.Home.route)
    }
    BackHandler(enabled = tourStep != null && !isFocusModeActive) { endTour() }

    CompositionLocalProvider(LocalTour provides tour) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenithBlack)
    ) {
        if (!isFocusModeActive) {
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
        // Focus mode grows out of Home and shrinks back; a plain fade with "Remove animations" on.
        val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
        AnimatedVisibility(
            visible = isFocusModeActive,
            enter = if (reduced) fadeIn(tween(ZenithMotion.QUICK))
                    else fadeIn(tween(400)) + scaleIn(tween(400, easing = ZenithMotion.Emphasized), initialScale = 0.92f),
            exit = if (reduced) fadeOut(tween(ZenithMotion.QUICK))
                   else fadeOut(tween(400)) + scaleOut(tween(400, easing = ZenithMotion.Emphasized), targetScale = 0.92f)
        ) {
            FocusScreen(
                totalSeconds = liveTotalSeconds,
                timerState   = liveTimerState,
                onExit       = { isFocusModeActive = false }
            )
        }
        val step = tourStep
        if (step != null && !isFocusModeActive) {
            TourOverlay(controller = tour, stepIndex = step, onNext = {
                if (TourFlow.next(step) == null) endTour() else tourViewModel.next()
            }, onSkip = endTour)
        }
    }
    }
}
