package com.example.zenith.data.remote.backup

import com.example.zenith.data.local.entity.StudySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// The pure rules of the cloud backup: document keys, the row <-> document mapping, which side wins
// when both have a row, and the settings fingerprint.
class BackupModelsTest {

    private fun session(
        clientId: String? = "abc",
        segment: Int = 0,
        start: Long = 1_000,
        updatedAt: Long = 5_000,
        syncedAt: Long = 0,
        note: String = "",
        deletedAt: Long? = null
    ) = StudySession(
        id = 42, category = "DSA", durationSeconds = 600, startTime = start, endTime = start + 600_000,
        note = note, date = "2026-10-01", ownerUid = "alice", clientSessionId = clientId, segmentIndex = segment,
        zoneId = "Asia/Kolkata", interrupted = true, deletedAt = deletedAt, updatedAt = updatedAt, syncedAt = syncedAt
    )

    // ── Keys ────────────────────────────────────────────────────────────────

    @Test
    fun keyUsesClientSessionIdAndSegment() {
        assertEquals("abc_0", SessionKeys.of("abc", 0, 1_000))
        assertEquals("abc_3", SessionKeys.of("abc", 3, 1_000))
    }

    @Test
    fun keyFallsBackToStartTimeForLegacyRows() {
        assertEquals("L1700000000000", SessionKeys.of(null, 0, 1_700_000_000_000))
    }

    // ── Mapping ─────────────────────────────────────────────────────────────

    @Test
    fun docRoundTripKeepsEveryField() {
        val original = session(note = "chapter 4", deletedAt = 9_000)
        val back = original.toDoc().toSession("alice")

        assertEquals(original.category, back.category)
        assertEquals(original.durationSeconds, back.durationSeconds)
        assertEquals(original.startTime, back.startTime)
        assertEquals(original.endTime, back.endTime)
        assertEquals("chapter 4", back.note)
        assertEquals(original.date, back.date)
        assertEquals("alice", back.ownerUid)
        assertEquals("abc", back.clientSessionId)
        assertEquals(0, back.segmentIndex)
        assertEquals("Asia/Kolkata", back.zoneId)
        assertTrue(back.interrupted)
        assertEquals(9_000L, back.deletedAt)
    }

    @Test
    fun aLiveRowHasNoDeletedAtInItsDocument() {
        assertNull(session(deletedAt = null).toDoc().deletedAt)
    }

    @Test
    fun docKeyMatchesTheRowKey() {
        assertEquals("abc_2", session(segment = 2).toDoc().key)
        assertEquals("L1000", session(clientId = null).toDoc().key)
    }

    @Test
    fun restoredSessionIsCleanNotDirty() {
        val restored = session(updatedAt = 7_000).toDoc().toSession("alice")
        assertEquals(7_000L, restored.updatedAt)
        assertEquals(7_000L, restored.syncedAt)
        assertEquals(0, restored.id)   // Room assigns a fresh id
    }

    // ── Merge ───────────────────────────────────────────────────────────────

    @Test
    fun missingLocalInserts() {
        assertEquals(MergeAction.Insert, BackupMerge.decide(null, session().toDoc()))
    }

    @Test
    fun newerRemoteWins() {
        val local = session(updatedAt = 5_000)
        val remote = session(updatedAt = 6_000, note = "from the other phone").toDoc()
        assertEquals(MergeAction.TakeRemote, BackupMerge.decide(local, remote))
    }

    @Test
    fun equalOrOlderRemoteKeepsLocal() {
        val local = session(updatedAt = 5_000)
        assertEquals(MergeAction.KeepLocal, BackupMerge.decide(local, session(updatedAt = 5_000).toDoc()))
        assertEquals(MergeAction.KeepLocal, BackupMerge.decide(local, session(updatedAt = 4_000).toDoc()))
    }

    // ── Fitting a row to the cloud rules before upload ─────────────────────────

    @Test
    fun aValidRowIsUnchanged() {
        val doc = session().toDoc()
        assertEquals(doc, BackupSanitizer.fit(doc))
    }

    @Test
    fun oversizedValuesAreClamped() {
        val doc = session(note = "n".repeat(600)).toDoc().copy(durationSeconds = 43_230, category = "c".repeat(30), zoneId = "z".repeat(80))
        val fitted = BackupSanitizer.fit(doc)!!
        assertEquals(43_200, fitted.durationSeconds)
        assertEquals(500, fitted.note.length)
        assertEquals(20, fitted.category.length)
        assertEquals("", fitted.zoneId)
    }

    @Test
    fun endBeforeStartIsRepaired() {
        val doc = session().toDoc().copy(startTime = 5_000, endTime = 4_000)
        assertEquals(5_000L, BackupSanitizer.fit(doc)!!.endTime)
    }

    @Test
    fun rowsThatCanNeverFitAreRejected() {
        val ok = session().toDoc()
        assertNull(BackupSanitizer.fit(ok.copy(category = "")))
        assertNull(BackupSanitizer.fit(ok.copy(category = "   ")))
        assertNull(BackupSanitizer.fit(ok.copy(date = "1.10.2026")))
        assertNull(BackupSanitizer.fit(ok.copy(segmentIndex = 401)))
        assertNull(BackupSanitizer.fit(ok.copy(startTime = 0)))
        assertNull(BackupSanitizer.fit(ok.copy(durationSeconds = -5)))
    }

    @Test
    fun subjectListIsTrimmedToTheRuleLimit() {
        val many = (1..60).map { "subject-number-$it".take(20) }
        val fitted = BackupSettings(many, 60).fitted()
        assertTrue(fitted.customCategories.joinToString("\n").length <= 1050)
        assertEquals("the oldest subjects are kept", many.first(), fitted.customCategories.first())
        assertEquals(60, fitted.goalMinutes)
    }

    @Test
    fun aShortSubjectListIsUntouched() {
        val s = BackupSettings(listOf("Art", "Maths"), null)
        assertEquals(s, s.fitted())
    }

    // ── Settings fingerprint ────────────────────────────────────────────────

    @Test
    fun settingsHashIgnoresCategoryOrder() {
        assertEquals(
            BackupSettings(listOf("Maths", "Art"), 90).hash(),
            BackupSettings(listOf("Art", "Maths"), 90).hash()
        )
    }

    @Test
    fun settingsHashChangesWithGoalOrCategories() {
        val base = BackupSettings(listOf("Art"), 60)
        assertNotEquals(base.hash(), BackupSettings(listOf("Art"), 90).hash())
        assertNotEquals(base.hash(), BackupSettings(listOf("Art", "Maths"), 60).hash())
        assertNotEquals(base.hash(), BackupSettings(listOf("Art"), null).hash())
    }
}
