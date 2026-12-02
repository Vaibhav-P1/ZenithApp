package com.example.zenith.data.remote.backup

import com.example.zenith.data.remote.GatewayWrite
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

// Firestore side of the private cloud copy: users/{uid}/sessions/{key} and users/{uid}/settings/main.
// Nothing here logs notes, names or UIDs; error codes are short and non-personal.
@Singleton
class FirestoreSessionBackupGateway @Inject constructor(
    private val firestore: FirebaseFirestore
) : SessionBackupGateway {

    private fun sessions(uid: String) = firestore.collection("users").document(uid).collection("sessions")
    private fun settingsDoc(uid: String) = firestore.collection("users").document(uid).collection("settings").document("main")

    override suspend fun fetchAll(uid: String): BackupRead = try {
        val docs = mutableListOf<SessionDoc>()
        var last: DocumentSnapshot? = null
        while (true) {
            var query = sessions(uid).orderBy(FieldPath.documentId()).limit(PAGE)
            last?.let { query = query.startAfter(it) }
            val page = query.get(Source.SERVER).await()
            page.documents.mapNotNullTo(docs) { it.toSessionDoc() }
            if (page.size() < PAGE) break
            last = page.documents.last()
        }
        val settings = settingsDoc(uid).get(Source.SERVER).await().takeIf { it.exists() }?.let { s ->
            BackupSettings(
                customCategories = (s.getString("categories") ?: "").split('\n').filter { it.isNotBlank() },
                goalMinutes = s.getLong("goalMinutes")?.toInt()
            )
        }
        BackupRead.Ok(docs, settings)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        when (val code = errorCode(e)) {
            OFFLINE -> BackupRead.Offline
            DENIED -> BackupRead.Denied
            else -> BackupRead.Failed(code)
        }
    }

    override suspend fun writeSessions(uid: String, docs: List<SessionDoc>): GatewayWrite = try {
        val batch = firestore.batch()
        docs.forEach { batch.set(sessions(uid).document(it.key), it.toMap()) }   // the whole document, not a merge
        batch.commit().await()
        GatewayWrite.Ok
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        writeFailure(e)
    }

    override suspend fun writeSettings(uid: String, settings: BackupSettings, updatedAt: Long): GatewayWrite = try {
        val data = hashMapOf<String, Any>(
            "categories" to settings.customCategories.joinToString("\n"),
            "updatedAt" to updatedAt,
            "schemaVersion" to SCHEMA_VERSION
        )
        settings.goalMinutes?.let { data["goalMinutes"] = it }
        settingsDoc(uid).set(data).await()
        GatewayWrite.Ok
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        writeFailure(e)
    }

    private fun writeFailure(e: Exception): GatewayWrite = when (val code = errorCode(e)) {
        OFFLINE -> GatewayWrite.Offline
        DENIED -> GatewayWrite.Denied
        else -> GatewayWrite.Failed(code)
    }

    private fun SessionDoc.toMap(): Map<String, Any> {
        val map = hashMapOf<String, Any>(
            "category" to category,
            "durationSeconds" to durationSeconds,
            "startTime" to startTime,
            "endTime" to endTime,
            "note" to note,
            "date" to date,
            "zoneId" to zoneId,
            "interrupted" to interrupted,
            "segmentIndex" to segmentIndex,
            "updatedAt" to updatedAt,
            "schemaVersion" to SCHEMA_VERSION
        )
        clientSessionId?.let { map["clientSessionId"] = it }
        deletedAt?.let { map["deletedAt"] = it }
        return map
    }

    // A malformed document (edited by hand, or from a future version) is skipped, never crashes a restore.
    private fun DocumentSnapshot.toSessionDoc(): SessionDoc? {
        val category = getString("category") ?: return null
        val date = getString("date") ?: return null
        return SessionDoc(
            key = id,
            category = category,
            durationSeconds = getLong("durationSeconds")?.toInt() ?: return null,
            startTime = getLong("startTime") ?: return null,
            endTime = getLong("endTime") ?: return null,
            note = getString("note") ?: "",
            date = date,
            zoneId = getString("zoneId") ?: "",
            interrupted = getBoolean("interrupted") ?: false,
            clientSessionId = getString("clientSessionId"),
            segmentIndex = getLong("segmentIndex")?.toInt() ?: 0,
            deletedAt = getLong("deletedAt"),
            updatedAt = getLong("updatedAt") ?: return null
        )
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
        const val PAGE = 300L
        const val SCHEMA_VERSION = 1
        const val OFFLINE = "OFFLINE"
        const val DENIED = "PERMISSION_DENIED"
    }
}
