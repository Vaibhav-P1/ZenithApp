package com.example.zenith.domain.achievements

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Achievements brought back by a restore must be recorded silently, not celebrated one by one,
// so the "unlocked" check waits until the account's backup has been merged.
class UnlockGateTest {

    @Test
    fun closedWhileNoSyncStateExistsYet() {
        assertFalse(UnlockGate.isOpen(backupRestored = null, restoreBlocked = false))
    }

    @Test
    fun closedWhileTheRestoreIsPending() {
        assertFalse(UnlockGate.isOpen(backupRestored = false, restoreBlocked = false))
    }

    @Test
    fun openOnceRestored() {
        assertTrue(UnlockGate.isOpen(backupRestored = true, restoreBlocked = false))
    }

    // A backup the cloud refuses (rules not deployed) must not silence celebrations forever.
    @Test
    fun openWhenTheRestoreIsBlocked() {
        assertTrue(UnlockGate.isOpen(backupRestored = false, restoreBlocked = true))
    }
}
