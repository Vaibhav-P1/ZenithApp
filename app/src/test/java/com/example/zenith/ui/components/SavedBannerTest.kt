package com.example.zenith.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// The saved banner leaves after 4 s only while the user can actually see it.
class SavedBannerTest {

    @Test
    fun countsDownWhileVisible() {
        assertTrue(bannerCountdownRuns(hasPending = true, noteSheetOpen = false, coveredByModal = false))
    }

    @Test
    fun pausesWhileTheNoteSheetIsOpen() {
        assertFalse(bannerCountdownRuns(hasPending = true, noteSheetOpen = true, coveredByModal = false))
    }

    // Review finding: a Stop that unlocks an achievement covered the banner with the unlock
    // dialog while the countdown kept running, so the note option was gone when it closed.
    @Test
    fun pausesWhileAnotherDialogCoversIt() {
        assertFalse(bannerCountdownRuns(hasPending = true, noteSheetOpen = false, coveredByModal = true))
    }

    @Test
    fun nothingToCountWithoutASavedSession() {
        assertFalse(bannerCountdownRuns(hasPending = false, noteSheetOpen = false, coveredByModal = false))
    }
}
