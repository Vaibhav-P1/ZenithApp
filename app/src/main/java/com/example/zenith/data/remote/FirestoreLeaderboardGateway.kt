package com.example.zenith.data.remote

import com.example.zenith.domain.model.LeaderboardEntry
import com.example.zenith.domain.model.LeaderboardPeriod
import com.example.zenith.domain.time.CurrentDate
import com.example.zenith.domain.time.PeriodKeys
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

// What the leaderboard screen shows: a list, or a short non-personal error code.
sealed class LeaderboardResult {
    data class Data(val entries: List<LeaderboardEntry>) : LeaderboardResult()
    data class Error(val code: String) : LeaderboardResult()
}

/** The leaderboard screen's live board for a period (Firestore, or invented rows in the demo build). */
interface LeaderboardReader {
    fun observe(period: LeaderboardPeriod): Flow<LeaderboardResult>
}

// Firestore side of the leaderboard: leaderboard/{periodKey}/entries/{uid}.
// Nothing here logs names, UIDs or e-mail addresses, and nothing writes users/{uid}.
@Singleton
class FirestoreLeaderboardGateway @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val currentDate: CurrentDate
) : LeaderboardGateway, LeaderboardReader {

    private val leaderboard = firestore.collection("leaderboard")

    private fun entryRef(periodKey: String, userId: String) =
        leaderboard.document(periodKey).collection("entries").document(userId)

    // ── Sync (write path) ─────────────────────────────────────────────────

    override suspend fun read(userId: String, periodKeys: List<String>): GatewayRead = try {
        val totals = coroutineScope {
            periodKeys.map { key ->
                async { key to entryRef(key, userId).get(Source.SERVER).await().getLong("totalSeconds") }
            }.awaitAll()
        }.mapNotNull { (key, total) -> total?.let { key to it } }.toMap()
        GatewayRead.Ok(totals)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        when (val code = errorCode(e)) {
            OFFLINE -> GatewayRead.Offline
            DENIED -> GatewayRead.Denied
            else -> GatewayRead.Failed(code)
        }
    }

    override suspend fun write(entries: List<EntryWrite>): GatewayWrite = try {
        val batch = firestore.batch()
        entries.forEach { e ->
            val data = hashMapOf<String, Any>(
                "userId" to e.userId,
                "displayName" to e.displayName,
                "photoInitial" to (e.displayName.firstOrNull()?.toString() ?: "Z"),
                "totalSeconds" to e.totalSeconds,
                "periodType" to e.period.name,
                "periodKey" to e.periodKey,
                "schemaVersion" to SCHEMA_VERSION,
                "allowDecrease" to e.allowDecrease,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            e.expireAt?.let { data["expireAt"] = Timestamp(Date.from(it)) }
            batch.set(entryRef(e.periodKey, e.userId), data)   // the whole document, not a merge
        }
        batch.commit().await()
        GatewayWrite.Ok
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        when (val code = errorCode(e)) {
            OFFLINE -> GatewayWrite.Offline
            DENIED -> GatewayWrite.Denied
            else -> GatewayWrite.Failed(code)
        }
    }

    // ── Read path for the leaderboard screen ──────────────────────────────

    // Re-subscribes when the calendar day changes, so a screen left open past midnight moves to
    // the next day, week or month board.
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(period: LeaderboardPeriod): Flow<LeaderboardResult> =
        currentDate.today
            .map { date -> PeriodKeys.leaderboardKey(period, date) }
            .distinctUntilChanged()
            .flatMapLatest { key -> observeKey(key) }

    private fun observeKey(key: String): Flow<LeaderboardResult> = callbackFlow {
        val myUserId = auth.currentUser?.uid
        val registration = leaderboard.document(key).collection("entries")
            .orderBy("totalSeconds", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(LeaderboardResult.Error(error?.let { errorCode(it) } ?: "UNKNOWN"))
                    return@addSnapshotListener
                }
                val entries = snapshot.documents.mapIndexedNotNull { index, doc ->
                    val userId = doc.getString("userId") ?: return@mapIndexedNotNull null
                    val isMe = userId == myUserId
                    LeaderboardEntry(
                        rank = index + 1,
                        userId = userId,
                        displayName = doc.getString("displayName") ?: "Unknown",
                        totalSeconds = doc.getLong("totalSeconds")?.toInt() ?: 0,
                        isCurrentUser = isMe
                    )
                }
                trySend(LeaderboardResult.Data(entries))
            }
        awaitClose { registration.remove() }
    }

    private fun errorCode(e: Exception): String {
        val code = (e as? FirebaseFirestoreException)?.code ?: return e.javaClass.simpleName
        return when (code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> OFFLINE
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> DENIED
            else -> code.name
        }
    }

    private companion object {
        const val SCHEMA_VERSION = 2
        const val OFFLINE = "OFFLINE"
        const val DENIED = "PERMISSION_DENIED"
    }
}
