package com.example.zenith.data.remote.account

import android.content.Context
import androidx.room.withTransaction
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.prefs.AchievementSeenStore
import com.example.zenith.data.remote.backup.RestoreMarker
import com.example.zenith.data.repository.CurrentOwner
import javax.inject.Inject
import javax.inject.Singleton

// Outcome of one step that talks to Firebase Authentication.
sealed class AuthStep {
    data object Ok : AuthStep()
    data object Cancelled : AuthStep()
    data object Offline : AuthStep()
    data class Failed(val code: String) : AuthStep()
}

sealed class CloudDeletion {
    data object Ok : CloudDeletion()
    data object Offline : CloudDeletion()
    data object Denied : CloudDeletion()
    data class Failed(val code: String) : CloudDeletion()
}

sealed class DeletionResult {
    data object Success : DeletionResult()
    data object NotSignedIn : DeletionResult()
    /** The person backed out of signing in again. Nothing was deleted. */
    data object Cancelled : DeletionResult()
    /** No network. Nothing was deleted (or only cloud data that a retry removes again). */
    data object Offline : DeletionResult()
    /** [step] is SIGN_IN, CLOUD or ACCOUNT; [code] is short and non-personal. */
    data class Failed(val step: String, val code: String) : DeletionResult()
}

interface AccountAuth {
    /** Asks the person to sign in with Google again and re-authenticates the SAME Firebase user. */
    suspend fun reauthenticate(activityContext: Context): AuthStep

    /** Deletes the signed-in Firebase user. */
    suspend fun deleteUser(): AuthStep
}

interface AccountCloudGateway {
    /** Deletes everything the account has in the cloud (sessions, settings, leaderboard entries). */
    suspend fun deleteAll(uid: String): CloudDeletion
}

// "Delete account and data" (a Google Play requirement). Order matters:
//  1. sign in again: proves it is the owner and guarantees the account delete below is accepted, so
//     nothing is ever half deleted because a recent login was missing;
//  2. the cloud data; 3. the Firebase account; 4. only then this phone's data for that account.
// Any step that fails stops here and leaves the rest as it was, so the person can simply try again.
@Singleton
class AccountDeleter @Inject constructor(
    private val db: AppDatabase,
    private val owner: CurrentOwner,
    private val auth: AccountAuth,
    private val cloud: AccountCloudGateway,
    private val seenStore: AchievementSeenStore,
    private val marker: RestoreMarker
) {

    suspend fun delete(activityContext: Context): DeletionResult {
        val uid = owner.currentUid() ?: return DeletionResult.NotSignedIn

        when (val step = auth.reauthenticate(activityContext)) {
            AuthStep.Ok -> Unit
            AuthStep.Cancelled -> return DeletionResult.Cancelled
            AuthStep.Offline -> return DeletionResult.Offline
            is AuthStep.Failed -> return DeletionResult.Failed("SIGN_IN", step.code)
        }

        when (val step = cloud.deleteAll(uid)) {
            CloudDeletion.Ok -> Unit
            CloudDeletion.Offline -> return DeletionResult.Offline
            CloudDeletion.Denied -> return DeletionResult.Failed("CLOUD", "PERMISSION_DENIED")
            is CloudDeletion.Failed -> return DeletionResult.Failed("CLOUD", step.code)
        }

        when (val step = auth.deleteUser()) {
            AuthStep.Ok -> Unit
            AuthStep.Cancelled -> return DeletionResult.Cancelled
            AuthStep.Offline -> return DeletionResult.Offline
            is AuthStep.Failed -> return DeletionResult.Failed("ACCOUNT", step.code)
        }

        wipeThisPhone(uid)
        return DeletionResult.Success
    }

    // Only this account's rows: another account on the same phone, and data from before accounts
    // existed (ownerUid = ''), are never touched.
    private suspend fun wipeThisPhone(uid: String) {
        db.withTransaction {
            db.sessionDao.deleteAllForOwner(uid)
            db.categoryDao.deleteAllForOwner(uid)
            db.dailyGoalDao.deleteForOwner(uid)
            db.syncStateDao.deleteForOwner(uid)
            val running = db.activeSessionDao.get()
            if (running?.ownerUid == uid) {
                db.activeSessionDao.deleteIntervals(running.clientSessionId)
                db.activeSessionDao.delete()
            }
        }
        seenStore.clear(uid)
        marker.clear(uid)
    }
}
