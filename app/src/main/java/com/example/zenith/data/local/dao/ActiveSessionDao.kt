package com.example.zenith.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.zenith.data.local.entity.ActiveInterval
import com.example.zenith.data.local.entity.ActiveSession
import kotlinx.coroutines.flow.Flow

@Dao
interface ActiveSessionDao {

    @Query("SELECT * FROM active_session WHERE id = 1")
    suspend fun get(): ActiveSession?

    @Query("SELECT * FROM active_session WHERE id = 1")
    fun observe(): Flow<ActiveSession?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: ActiveSession)

    @Query("DELETE FROM active_session")
    suspend fun delete()

    @Insert
    suspend fun insertInterval(interval: ActiveInterval)

    @Query("SELECT * FROM active_interval WHERE clientSessionId = :clientSessionId ORDER BY startWallMs")
    suspend fun getIntervals(clientSessionId: String): List<ActiveInterval>

    @Query("DELETE FROM active_interval WHERE clientSessionId = :clientSessionId")
    suspend fun deleteIntervals(clientSessionId: String)
}
