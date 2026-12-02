package com.example.zenith.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import com.example.zenith.ui.theme.ZenithMotion

// How a screen change moves (Part 5 motion spec): tabs fade through, History and Achievements
// push in from the right and pop back out.
enum class TransitionKind { FadeThrough, Push, Pop }

object NavMotion {
    private val details = setOf(HistoryRoute.ROUTE, AchievementsRoute.ROUTE)

    fun kind(fromRoute: String?, toRoute: String): TransitionKind = when {
        toRoute in details && fromRoute !in details -> TransitionKind.Push
        fromRoute in details && toRoute !in details -> TransitionKind.Pop
        else -> TransitionKind.FadeThrough
    }

    // ── Transition specs for NavHost; `reduced` turns every move into a plain fade ──

    fun enter(scope: AnimatedContentTransitionScope<NavBackStackEntry>, reduced: Boolean): EnterTransition {
        if (reduced) return fadeIn(tween(ZenithMotion.QUICK))
        return when (kind(scope.initialState.destination.route, scope.targetState.destination.route.orEmpty())) {
            TransitionKind.Push -> slideInHorizontally(tween(ZenithMotion.STANDARD, easing = ZenithMotion.Emphasized)) { it * 3 / 10 } +
                fadeIn(tween(ZenithMotion.STANDARD))
            TransitionKind.Pop -> slideInHorizontally(tween(ZenithMotion.STANDARD, easing = ZenithMotion.Emphasized)) { -it * 3 / 10 } +
                fadeIn(tween(ZenithMotion.STANDARD))
            TransitionKind.FadeThrough -> fadeIn(tween(210, delayMillis = 90)) +
                scaleIn(tween(210, delayMillis = 90), initialScale = 0.96f)
        }
    }

    fun exit(scope: AnimatedContentTransitionScope<NavBackStackEntry>, reduced: Boolean): ExitTransition {
        if (reduced) return fadeOut(tween(ZenithMotion.QUICK))
        return when (kind(scope.initialState.destination.route, scope.targetState.destination.route.orEmpty())) {
            TransitionKind.Push -> slideOutHorizontally(tween(ZenithMotion.STANDARD, easing = ZenithMotion.Emphasized)) { -it * 3 / 10 } +
                fadeOut(tween(ZenithMotion.STANDARD))
            TransitionKind.Pop -> slideOutHorizontally(tween(ZenithMotion.STANDARD, easing = ZenithMotion.Emphasized)) { it * 3 / 10 } +
                fadeOut(tween(ZenithMotion.STANDARD))
            TransitionKind.FadeThrough -> fadeOut(tween(90))
        }
    }
}
