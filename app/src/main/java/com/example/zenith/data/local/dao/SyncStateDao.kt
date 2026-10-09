package com.example.zenith.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.zenith.data.local.entity.SyncState

@Dao
interface SyncStateDao {

    @Query("SELECT * FROM sync_state WHERE ownerUid = :ownerUid")
    suspend fun get(ownerUid: String): SyncState?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(state: SyncState)

    @Query("UPDATE sync_state SET dirty = 1 WHERE ownerUid = :ownerUid")
    suspend fun markDirty(ownerUid: String)

    // A fully successful push: nothing pending, the one-shot decrease permission is used up.
    @Query("""
        UPDATE sync_state
        SET dirty = 0, lastSyncedAt = :nowMs, lastError = NULL, allowDecrease = 0
        WHERE ownerUid = :ownerUid
    """)
    suspend fun markSynced(ownerUid: String, nowMs: Long)

    // Stays dirty; keeps allowDecrease so the next attempt still carries it.
    @Query("UPDATE sync_state SET lastError = :code WHERE ownerUid = :ownerUid")
    suspend fun markFailed(ownerUid: String, code: String)

    @Query("UPDATE sync_state SET cloudOffsetSeconds = :offsetSeconds, baselineKnown = 1 WHERE ownerUid = :ownerUid")
    suspend fun setBaseline(ownerUid: String, offsetSeconds: Long)

    // Called by edit / delete / recalculate: the next push may lower cloud values once.
    @Query("UPDATE sync_state SET allowDecrease = 1, dirty = 1 WHERE ownerUid = :ownerUid")
    suspend fun requestDecrease(ownerUid: String)
}
