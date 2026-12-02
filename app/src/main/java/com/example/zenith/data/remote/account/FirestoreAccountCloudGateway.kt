package com.example.zenith.data.remote.account

import com.example.zenith.domain.sync.LeaderboardKeys
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

// Removes everything an account has in Firestore: its private sessions and settings (under
// users/{uid}), the old users/{uid} document if one exists, and its entry in every leaderboard
// document. Every delete is idempotent, so a half-finished run is simply repeated. Nothing here logs
// names, notes or UIDs.
@Singleton
class FirestoreAccountCloudGateway @Inject constructor(
    private val firestore: FirebaseFirestore
) : AccountCloudGateway {

    override suspend fun deleteAll(uid: String): CloudDeletion = try {
        val user = firestore.collection("users").document(uid)

        // Sessions: page through and delete until none are left.
        while (true) {
            val page = user.collection("sessions").limit(BATCH.toLong()).get(Source.SERVER).await()
            if (page.isEmpty) break
            val batch = firestore.batch()
            page.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        user.collection("settings").document("main").delete().await()

        // The leaderboard cannot be searched by user, so every possible document is addressed.
        val keys = LeaderboardKeys.forDeletion(from = FIRST_DAY, to = LocalDate.now().plusDays(1))
        keys.chunked(BATCH).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { key -> batch.delete(firestore.collection("leaderboard").document(key).collection("entries").document(uid)) }
            batch.commit().await()
        }

        user.delete().await()   // an old document from earlier versions, if any
        CloudDeletion.Ok
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val code = (e as? FirebaseFirestoreException)?.code
        when (code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> CloudDeletion.Offline
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> CloudDeletion.Denied
            else -> CloudDeletion.Failed(code?.name ?: e.javaClass.simpleName)
        }
    }

    private companion object {
        const val BATCH = 400
        // Before the app existed; earlier days cannot hold an entry.
        val FIRST_DAY: LocalDate = LocalDate.of(2025, 1, 1)
    }
}
