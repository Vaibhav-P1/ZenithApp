package com.example.zenith.data.remote

import com.example.zenith.domain.model.LeaderboardEntry
import com.example.zenith.domain.model.LeaderboardPeriod
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

// ─────────────────────────────────────────────────────────────────────────────
// FirestoreRepository — syncs study data to Firestore + reads leaderboard
//
// Firestore structure:
//
//   users/
//     {userId}/
//       displayName: String
//       email: String
//       photoUrl: String
//       stats/
//         daily/
//           {date}/               ← "2024-01-15"
//             totalSeconds: Int
//         weekly/
//           {weekKey}/            ← "2024-W03"
//             totalSeconds: Int
//         allTime/
//           totalSeconds: Int
//
// What you'll learn:
//   • Firestore structure design
//   • set() with SetOptions.merge() — upsert without overwriting
//   • collection().orderBy().limit() — querying leaderboard
//   • tasks.await() — coroutine-friendly Firebase calls
// ─────────────────────────────────────────────────────────────────────────────

@Singleton
class FirestoreRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val weekFormatter = DateTimeFormatter.ofPattern("yyyy-'W'ww")

    private val usersCollection = firestore.collection("users")

    // ── Upload local stats to Firestore ───────────────────────────────────
    // Called every time a session is saved locally

    suspend fun syncStudyStats(
        todaySeconds: Int,
        weekSeconds: Int,
        allTimeSeconds: Int
    ) {
        val userId = auth.currentUser?.uid ?: return
        val today  = LocalDate.now()

        try {
            val userDoc = usersCollection.document(userId)

            // Daily
            userDoc.collection("stats")
                .document("daily_${today.format(dateFormatter)}")
                .set(mapOf("totalSeconds" to todaySeconds, "date" to today.format(dateFormatter)),
                    SetOptions.merge())
                .await()

            // Weekly
            userDoc.collection("stats")
                .document("weekly_${today.format(weekFormatter)}")
                .set(mapOf("totalSeconds" to weekSeconds, "week" to today.format(weekFormatter)),
                    SetOptions.merge())
                .await()

            // All time
            userDoc.collection("stats")
                .document("allTime")
                .set(mapOf("totalSeconds" to allTimeSeconds),
                    SetOptions.merge())
                .await()

        } catch (e: Exception) {
            // Silent fail — local data is source of truth, sync is best effort
        }
    }

    // ── Save user profile to Firestore ────────────────────────────────────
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

    // ── Fetch leaderboard from Firestore ──────────────────────────────────
    fun getLeaderboard(period: LeaderboardPeriod): Flow<List<LeaderboardEntry>> = flow {
        try {
            val myUserId = auth.currentUser?.uid

            // Query the right stats document based on period
            val statDoc = when (period) {
                LeaderboardPeriod.DAILY    ->
                    "daily_${LocalDate.now().format(dateFormatter)}"
                LeaderboardPeriod.WEEKLY   ->
                    "weekly_${LocalDate.now().format(weekFormatter)}"
                LeaderboardPeriod.MONTHLY,
                LeaderboardPeriod.ALL_TIME -> "allTime"
            }

            // Get all users
            val usersSnapshot = usersCollection.get().await()

            // For each user get their stat for this period
            val entries = mutableListOf<LeaderboardEntry>()

            usersSnapshot.documents.forEachIndexed { index, userDoc ->
                val userId      = userDoc.id
                val displayName = userDoc.getString("displayName") ?: "Unknown"

                val statSnapshot = usersCollection
                    .document(userId)
                    .collection("stats")
                    .document(statDoc)
                    .get()
                    .await()

                val seconds = statSnapshot.getLong("totalSeconds")?.toInt() ?: 0

                if (seconds > 0) {
                    entries.add(
                        LeaderboardEntry(
                            rank          = 0,          // assigned after sorting
                            userId        = userId,
                            displayName   = if (userId == myUserId) "You" else displayName,
                            totalSeconds  = seconds,
                            isCurrentUser = userId == myUserId
                        )
                    )
                }
            }

            // Sort by seconds and assign ranks
            val ranked = entries
                .sortedByDescending { it.totalSeconds }
                .mapIndexed { index, entry ->
                    entry.copy(rank = index + 1)
                }

            emit(ranked)

        } catch (e: Exception) {
            emit(emptyList())
        }
    }
}