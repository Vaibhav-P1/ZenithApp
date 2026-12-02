package com.example.zenith.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

// Tabs fade through; History and Achievements push in from Profile and pop back out.
class NavMotionTest {

    @Test
    fun tabToTabFadesThrough() {
        assertEquals(TransitionKind.FadeThrough, NavMotion.kind(Screen.Home.route, Screen.Analytics.route))
    }

    @Test
    fun profileToHistoryPushes() {
        assertEquals(TransitionKind.Push, NavMotion.kind(Screen.Profile.route, HistoryRoute.ROUTE))
    }

    @Test
    fun historyBackToProfilePops() {
        assertEquals(TransitionKind.Pop, NavMotion.kind(HistoryRoute.ROUTE, Screen.Profile.route))
    }

    @Test
    fun profileToAchievementsPushes() {
        assertEquals(TransitionKind.Push, NavMotion.kind(Screen.Profile.route, AchievementsRoute.ROUTE))
    }

    @Test
    fun firstScreenFadesThrough() {
        assertEquals(TransitionKind.FadeThrough, NavMotion.kind(null, Screen.Home.route))
    }
}
