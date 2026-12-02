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

    /**
     * The security rules cap the joined subject list (50 names of 20 characters plus separators),
     * but the app does not cap the number of subjects. Keeps the oldest subjects that fit.
     */
    fun fitted(): BackupSettings {
        var length = 0
        val kept = customCategories.takeWhile { name ->
            val next = length + name.length + if (length == 0) 0 else 1
            (next <= BackupSanitizer.MAX_SUBJECT_LIST).also { fits -> if (fits) length = next }
        }
        return if (kept.size == customCategories.size) this else copy(customCategories = kept)
    }
}

// Brings a row inside the limits of the cloud rules before it is uploaded, so one odd row (an
// old version's data, a Stop just past the 12 h cap) can never make the cloud refuse a whole batch.
object BackupSanitizer {
    const val MAX_NOTE = 500
    const val MAX_CATEGORY = 20
    const val MAX_SECONDS = 43_200
    const val MAX_ZONE = 64
    const val MAX_SEGMENT = 400
    const val MAX_SUBJECT_LIST = 1_050

    private val DATE = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    private val KEY = Regex("^[A-Za-z0-9_-]{1,100}$")
    private val LEGACY_KEY = Regex("^L[0-9]{1,16}$")

    /** The row clamped to the limits, or null when it can never be accepted (it is then skipped, not retried). */
    fun fit(doc: SessionDoc): SessionDoc? {
        if (doc.category.isBlank()) return null
        if (!DATE.matches(doc.date)) return null
        if (doc.segmentIndex !in 0..MAX_SEGMENT) return null
        if (doc.startTime <= 0 || doc.durationSeconds < 0) return null
        if (!KEY.matches(doc.key)) return null
        if (doc.clientSessionId != null && doc.clientSessionId.length > 64) return null
        if (doc.clientSessionId == null && !LEGACY_KEY.matches(doc.key)) return null
        return doc.copy(
            category = doc.category.safeTake(MAX_CATEGORY),
            note = doc.note.safeTake(MAX_NOTE),
            durationSeconds = doc.durationSeconds.coerceAtMost(MAX_SECONDS),
            zoneId = if (doc.zoneId.length > MAX_ZONE) "" else doc.zoneId,
            endTime = maxOf(doc.endTime, doc.startTime)
        )
    }

    // Never cut an emoji (a surrogate pair) in half.
    private fun String.safeTake(max: Int): String {
        if (length <= max) return this
        val cut = if (this[max - 1].isHighSurrogate()) max - 1 else max
        return substring(0, cut)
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
