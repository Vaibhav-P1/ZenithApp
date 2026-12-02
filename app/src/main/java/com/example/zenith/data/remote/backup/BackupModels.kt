package com.example.zenith.data.remote.backup

import com.example.zenith.data.local.entity.StudySession
import java.security.MessageDigest

// The cloud backup's plain data and its pure rules (no Firebase, no Room access), so they are
// unit-tested. One SessionDoc is one Room row (one day-segment of a session).

data class SessionDoc(
    val key: String,
    val category: String,
    val durationSeconds: Int,
    val startTime: Long,
    val endTime: Long,
    val note: String,
    val date: String,
    val zoneId: String,
    val interrupted: Boolean,
    val clientSessionId: String?,
    val segmentIndex: Int,
    val deletedAt: Long?,
    val updatedAt: Long
)

/** Custom subjects and the daily goal, kept in one small document per account. */
data class BackupSettings(val customCategories: List<String>, val goalMinutes: Int?) {
    /** Order-insensitive fingerprint: a different value means the settings document must be rewritten. */
    fun hash(): String {
        val text = customCategories.sorted().joinToString("\u0001") + "\u0002" + (goalMinutes?.toString() ?: "-")
        return MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}

object SessionKeys {
    /** "{clientSessionId}_{segment}", or "L{startTime}" for rows recorded before schema v4. */
    fun of(clientSessionId: String?, segmentIndex: Int, startTime: Long): String =
        if (clientSessionId != null) "${clientSessionId}_$segmentIndex" else "L$startTime"
}

fun StudySession.toDoc(): SessionDoc = SessionDoc(
    key = SessionKeys.of(clientSessionId, segmentIndex, startTime),
    category = category,
    durationSeconds = durationSeconds,
    startTime = startTime,
    endTime = endTime,
    note = note,
    date = date,
    zoneId = zoneId,
    interrupted = interrupted,
    clientSessionId = clientSessionId,
    segmentIndex = segmentIndex,
    deletedAt = deletedAt,
    updatedAt = updatedAt
)

/** A row restored from the cloud is clean: syncedAt equals updatedAt, and Room assigns a new id. */
fun SessionDoc.toSession(ownerUid: String): StudySession = StudySession(
    category = category,
    durationSeconds = durationSeconds,
    startTime = startTime,
    endTime = endTime,
    note = note,
    date = date,
    ownerUid = ownerUid,
    clientSessionId = clientSessionId,
    segmentIndex = segmentIndex,
    zoneId = zoneId,
    interrupted = interrupted,
    deletedAt = deletedAt,
    updatedAt = updatedAt,
    syncedAt = updatedAt
)

enum class MergeAction { Insert, TakeRemote, KeepLocal }

// Last write wins per row. Never overwrites newer (or equal) local work, so a restore cannot lose edits.
object BackupMerge {
    fun decide(local: StudySession?, remote: SessionDoc): MergeAction = when {
        local == null -> MergeAction.Insert
        remote.updatedAt > local.updatedAt -> MergeAction.TakeRemote
        else -> MergeAction.KeepLocal
    }
}
