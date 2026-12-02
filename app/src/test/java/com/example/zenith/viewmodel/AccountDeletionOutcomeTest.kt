package com.example.zenith.viewmodel

import com.example.zenith.data.remote.account.DeletionResult
import org.junit.Assert.assertEquals
import org.junit.Test

// What the person is told after a deletion attempt, in plain terms.
class AccountDeletionOutcomeTest {

    @Test
    fun successAndCancelNeedNoMessage() {
        assertEquals(DeletionOutcome.Done, DeletionOutcome.of(DeletionResult.Success))
        assertEquals(DeletionOutcome.Done, DeletionOutcome.of(DeletionResult.Cancelled))
    }

    @Test
    fun offlineAsksToTryAgainOnline() {
        assertEquals(DeletionOutcome.Offline, DeletionOutcome.of(DeletionResult.Offline))
    }

    @Test
    fun aDifferentGoogleAccountIsExplained() {
        assertEquals(DeletionOutcome.WrongAccount, DeletionOutcome.of(DeletionResult.Failed("SIGN_IN", "ACCOUNT_MISMATCH")))
    }

    @Test
    fun aFailureAfterTheDataWasRemovedSaysSo() {
        assertEquals(DeletionOutcome.DataRemovedAccountRemains, DeletionOutcome.of(DeletionResult.Failed("ACCOUNT", "NETWORK")))
    }

    @Test
    fun anythingElseIsAGenericRetry() {
        assertEquals(DeletionOutcome.Other, DeletionOutcome.of(DeletionResult.Failed("CLOUD", "PERMISSION_DENIED")))
        assertEquals(DeletionOutcome.Other, DeletionOutcome.of(DeletionResult.Failed("SIGN_IN", "INVALID_CREDENTIAL")))
        assertEquals(DeletionOutcome.Other, DeletionOutcome.of(DeletionResult.NotSignedIn))
    }
}
