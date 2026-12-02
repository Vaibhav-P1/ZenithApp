package com.example.zenith.domain.achievements

// Achievements brought back by a restore must be recorded silently, not celebrated one by one.
// The "unlocked" check therefore waits until the account's backup has been merged into this phone
// (or the restore is refused, so a broken backup never silences celebrations for good).
object UnlockGate {
    /** @param backupRestored null while the account has no sync record yet. */
    fun isOpen(backupRestored: Boolean?, restoreBlocked: Boolean): Boolean =
        backupRestored == true || restoreBlocked
}
