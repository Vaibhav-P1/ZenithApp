package com.example.zenith.domain.achievements

// Achievements brought back by a restore must be recorded silently, not celebrated one by one.
// The "unlocked" check therefore waits until the account's backup has been merged into this phone.
object UnlockGate {
    /**
     * @param backupRestored null while the account has no sync record yet.
     * @param restoreBlocked the cloud refused the restore (for example rules not deployed yet).
     * @param hasSeenSet this account already has its "celebrated" record on this phone.
     *
     * A refused restore only opens the gate for an account that already has its record: a wiped phone
     * must not seed that record from empty history, or the history that comes back later would be
     * celebrated one achievement at a time.
     */
    fun isOpen(backupRestored: Boolean?, restoreBlocked: Boolean, hasSeenSet: Boolean): Boolean =
        backupRestored == true || (restoreBlocked && hasSeenSet)

    /** The first-sign-in goal sheet waits too, so a wiped phone cannot overwrite the backed-up goal. */
    fun goalSheetMayShow(backupRestored: Boolean?, restoreBlocked: Boolean): Boolean =
        backupRestored == true || restoreBlocked
}
