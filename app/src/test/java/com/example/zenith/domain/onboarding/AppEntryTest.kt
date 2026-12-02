package com.example.zenith.domain.onboarding

import org.junit.Assert.assertEquals
import org.junit.Test

// Which screen the app opens on. Signed-in people (including everyone upgrading from an older
// version) always land on Home; only signed-out people who never finished onboarding see it.
class AppEntryTest {

    @Test
    fun splashUntilDone() {
        assertEquals(Entry.Splash, AppEntry.decide(false, true, AuthPhase.SignedOut))
    }

    @Test
    fun waitsOnSplashWhileAuthLoading() {
        assertEquals(Entry.Splash, AppEntry.decide(true, false, AuthPhase.Loading))
    }

    @Test
    fun waitsOnSplashUntilFlagLoaded() {
        assertEquals(Entry.Splash, AppEntry.decide(true, null, AuthPhase.SignedOut))
    }

    @Test
    fun newUserSeesOnboarding() {
        assertEquals(Entry.Onboarding, AppEntry.decide(true, false, AuthPhase.SignedOut))
    }

    @Test
    fun returningSignedOutUserSeesLogin() {
        assertEquals(Entry.Login, AppEntry.decide(true, true, AuthPhase.SignedOut))
    }

    @Test
    fun signedInUserSkipsOnboardingEvenIfNeverSeen() {
        assertEquals(Entry.Home, AppEntry.decide(true, false, AuthPhase.SignedIn))
    }

    @Test
    fun signedInDoesNotWaitForTheFlag() {
        assertEquals(Entry.Home, AppEntry.decide(true, null, AuthPhase.SignedIn))
    }
}
