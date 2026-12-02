package com.example.zenith.domain.onboarding

// What the app shows at the top level. Pure, so the routing rules are unit-tested.
enum class Entry { Splash, Onboarding, Login, Home }

// The sign-in state reduced to what routing needs (AuthState.LoggedIn wraps a FirebaseUser,
// which plain JVM tests cannot build).
enum class AuthPhase { Loading, SignedOut, SignedIn }

object AppEntry {
    /**
     * @param onboardingSeen null while the stored flag has not loaded yet.
     * Signed-in people always go Home, so anyone upgrading from an older version never sees
     * onboarding. Waiting states keep the splash wordmark on screen instead of a bare spinner.
     */
    fun decide(splashDone: Boolean, onboardingSeen: Boolean?, auth: AuthPhase): Entry = when {
        !splashDone -> Entry.Splash
        auth == AuthPhase.SignedIn -> Entry.Home
        auth == AuthPhase.Loading || onboardingSeen == null -> Entry.Splash
        !onboardingSeen -> Entry.Onboarding
        else -> Entry.Login
    }
}
