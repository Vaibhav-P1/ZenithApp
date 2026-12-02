package com.example.zenith.domain.achievements

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Achievements brought back by a restore must be recorded silently, not celebrated one by one,
// so the "unlocked" check waits until the account's backup has been merged.
class UnlockGateTest {

    @Test
    fun closedWhileNoSyncStateExistsYet() {
        assertFalse(UnlockGate.isOpen(backupRestored = null, restoreBlocked = false, hasSeenSet = true))
    }

    @Test
    fun closedWhileTheRestoreIsPending() {
        assertFalse(UnlockGate.isOpen(backupRestored = false, restoreBlocked = false, hasSeenSet = true))
    }

    @Test
    fun openOnceRestored() {
        assertTrue(UnlockGate.isOpen(backupRestored = true, restoreBlocked = false, hasSeenSet = false))
    }

    // A backup the cloud refuses (rules not deployed) must not silence celebrations of an account
    // that already has its "seen" record ...
    @Test
    fun openWhenTheRestoreIsBlockedAndTheAccountAlreadyHasASeenSet() {
        assertTrue(UnlockGate.isOpen(backupRestored = false, restoreBlocked = true, hasSeenSet = true))
    }

    // ... but a wiped phone must NOT seed its "seen" record from empty history while the restore is
    // refused, or the history that comes back later would be celebrated one achievement at a time.
    @Test
    fun closedWhenBlockedOnAWipedPhone() {
        assertFalse(UnlockGate.isOpen(backupRestored = false, restoreBlocked = true, hasSeenSet = false))
    }

    // The first-sign-in goal sheet waits too, so a wiped phone cannot overwrite the backed-up goal.
    @Test
    fun goalSheetWaitsForTheRestore() {
        assertFalse(UnlockGate.goalSheetMayShow(backupRestored = null, restoreBlocked = false))
        assertFalse(UnlockGate.goalSheetMayShow(backupRestored = false, restoreBlocked = false))
        assertTrue(UnlockGate.goalSheetMayShow(backupRestored = true, restoreBlocked = false))
        assertTrue(UnlockGate.goalSheetMayShow(backupRestored = false, restoreBlocked = true))
    }
}
