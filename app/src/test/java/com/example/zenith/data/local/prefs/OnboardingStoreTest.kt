package com.example.zenith.data.local.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

// The install-wide onboarding flags, on a real DataStore file in a temp folder.
@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = TestScope(UnconfinedTestDispatcher())

    private fun store() = DataStoreOnboardingStore(
        PreferenceDataStoreFactory.create(scope = scope.backgroundScope) {
            folder.newFile("prefs.preferences_pb")
        }
    )

    @Test
    fun defaultsAreFalse() = scope.runTest {
        val store = store()
        assertFalse(store.onboardingSeen.first())
        assertFalse(store.notificationAsked.first())
    }

    @Test
    fun onboardingSeenPersists() = scope.runTest {
        val store = store()
        store.markOnboardingSeen()
        assertTrue(store.onboardingSeen.first())
        assertFalse(store.notificationAsked.first())
    }

    // Review finding: a corrupt preferences file must not crash every launch; it starts over.
    @Test
    fun aCorruptFileIsReplacedNotFatal() = scope.runTest {
        val file = folder.newFile("corrupt.preferences_pb")
        file.writeBytes(byteArrayOf(0x0A, 0x7F, 0x01, 0x02, 0x03))
        val store = DataStoreOnboardingStore(zenithPreferences(scope.backgroundScope) { file })
        assertFalse(store.onboardingSeen.first())
        store.markOnboardingSeen()
        assertTrue(store.onboardingSeen.first())
    }

    // The guided tour is owed only to installs that went through onboarding after this update.
    @Test
    fun tourIsNotPendingByDefault() = scope.runTest {
        assertFalse(store().tourPending.first())
    }

    @Test
    fun finishingOnboardingWithTheTourMakesItPendingUntilDone() = scope.runTest {
        val store = store()
        store.markTourPending()
        assertTrue(store.tourPending.first())
        store.markTourDone()
        assertFalse(store.tourPending.first())
    }

    // Upgraders are marked "onboarding seen" automatically; that must not owe them the tour.
    @Test
    fun markingOnboardingSeenDoesNotOweTheTour() = scope.runTest {
        val store = store()
        store.markOnboardingSeen()
        assertFalse(store.tourPending.first())
    }

    @Test
    fun notificationAskedPersists() = scope.runTest {
        val store = store()
        store.markNotificationAsked()
        assertTrue(store.notificationAsked.first())
    }
}
