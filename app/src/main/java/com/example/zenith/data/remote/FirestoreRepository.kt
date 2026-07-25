package com.example.zenith.data.remote

import android.util.Log
import com.example.zenith.domain.model.LeaderboardEntry
import com.example.zenith.domain.model.LeaderboardPeriod
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

// ─────────────────────────────────────────────────────────────────────────────
// FirestoreRepository — single source of truth for all remote data
//
// Key design decisions:
//   • Leaderboard uses a flat structure — one collection per period
//     Each document = one user. One query = full leaderboard.
//   • callbackFlow — converts Firestore's real-time listener to a Flow
//     This means leaderboard updates live without manual refresh.
//   • Silent fail on writes — local Room is source of truth for own data
//
// What you'll learn:
//   • callbackFlow — bridges callback APIs (Firestore listeners) to Flow
//   • addSnapshotListener — Firestore real-time updates
//   • awaitClose — cleans up listener when Flow is cancelled
// ─────────────────────────────────────────────────────────────────────────────

@Singleton
class FirestoreRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private val dateFormatter  = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val weekFormatter  = DateTimeFormatter.ofPattern("yyyy-'W'ww")
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    // ── Collection references ─────────────────────────────────────────────
    private val leaderboardCollection = firestore.collection("leaderboard")
    private val usersCollection       = firestore.collection("users")

    // ── Period key helpers ────────────────────────────────────────────────
    private fun dailyKey()   = LocalDate.now().format(dateFormatter)
    private fun weeklyKey()  = LocalDate.now().format(weekFormatter)
    private fun monthlyKey() = LocalDate.now().format(monthFormatter)

    private fun periodKey(period: LeaderboardPeriod) = when (period) {
        LeaderboardPeriod.DAILY    -> dailyKey()
        LeaderboardPeriod.WEEKLY   -> weeklyKey()
        LeaderboardPeriod.MONTHLY  -> monthlyKey()
        LeaderboardPeriod.ALL_TIME -> "allTime"
    }

    // ─────────────────────────────────────────────────────────────────────
    // WRITE — called every time a session is stopped locally
    // Pushes updated stats to leaderboard collection
    // ─────────────────────────────────────────────────────────────────────

    suspend fun syncUserToLeaderboard(
        todaySeconds: Int,
        weekSeconds: Int,
        monthSeconds: Int,
        allTimeSeconds: Int
    ) {
        val user = auth.currentUser
        Log.d("Zenith", "syncUserToLeaderboard — user: ${user?.uid}")

        if (user == null) {
            Log.e("Zenith", "No authenticated user — skipping Firestore sync")
            return
        }

        val displayName  = user.displayName ?: "Anonymous"
        val photoInitial = displayName.firstOrNull()?.toString() ?: "Z"

        Log.d("Zenith", "Writing to Firestore as: $displayName")

        val periods = mapOf(
            LeaderboardPeriod.DAILY    to todaySeconds,
            LeaderboardPeriod.WEEKLY   to weekSeconds,
            LeaderboardPeriod.MONTHLY  to monthSeconds,
            LeaderboardPeriod.ALL_TIME to allTimeSeconds
        )

        periods.forEach { (period, seconds) ->
            try {
                val path = "${periodKey(period)}/entries/${user.uid}"
                Log.d("Zenith", "Writing $seconds seconds to leaderboard/$path")

                leaderboardCollection
                    .document(periodKey(period))
                    .collection("entries")
                    .document(user.uid)
                    .set(
                        mapOf(
                            "displayName"  to displayName,
                            "photoInitial" to photoInitial,
                            "totalSeconds" to seconds,
                            "userId"       to user.uid,
                            "updatedAt"    to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                    .await()

                Log.d("Zenith", "✓ Written to period: $period")

            } catch (e: Exception) {
                Log.e("Zenith", "✗ Failed to write period $period: ${e.message}", e)
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    // READ — real-time leaderboard listener via callbackFlow
    //
    // callbackFlow bridges Firestore's callback-based API to Kotlin Flow.
    // When Firestore data changes, the Flow emits a new list automatically.
    // This makes the leaderboard update live without polling.
    // ─────────────────────────────────────────────────────────────────────

    fun getLeaderboard(period: LeaderboardPeriod): Flow<List<LeaderboardEntry>> =
        callbackFlow {
            val myUserId = auth.currentUser?.uid

            val listener = leaderboardCollection
                .document(periodKey(period))
                .collection("entries")
                .orderBy("totalSeconds",
                    com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(50)          // top 50 users
                .addSnapshotListener { snapshot, error ->

                    if (error != null) {
                        // Don't close the flow on error — just emit empty
                        trySend(emptyList())
                        return@addSnapshotListener
                    }

                    if (snapshot == null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }

                    // Map Firestore documents to LeaderboardEntry
                    val entries = snapshot.documents.mapIndexedNotNull { index, doc ->
                        val userId      = doc.getString("userId") ?: return@mapIndexedNotNull null
                        val displayName = doc.getString("displayName") ?: "Unknown"
                        val seconds     = doc.getLong("totalSeconds")?.toInt() ?: 0
                        val isMe        = userId == myUserId

                        LeaderboardEntry(
                            rank          = index + 1,
                            userId        = userId,
                            displayName   = if (isMe) "You" else displayName,
                            totalSeconds  = seconds,
                            isCurrentUser = isMe
                        )
                    }

                    trySend(entries)
                }

            // awaitClose — when the Flow collector cancels (e.g. screen leaves),
            // remove the Firestore listener to prevent memory leaks
            awaitClose { listener.remove() }
        }

    // ── Save user profile ─────────────────────────────────────────────────

    suspend fun saveUserProfile(
        userId: String,
        displayName: String,
        email: String,
        photoUrl: String?
    ) {
        try {
            usersCollection.document(userId)
                .set(
                    mapOf(
                        "displayName" to displayName,
                        "email"       to email,
                        "photoUrl"    to (photoUrl ?: ""),
                        "updatedAt"   to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                )
                .await()
        } catch (e: Exception) {
            // Silent fail
        }
    }
}