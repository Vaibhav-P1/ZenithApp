package com.example.zenith.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.zenith.data.local.entity.DailyGoal
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyGoalDao {

    // Null while the account has never set a goal.
    @Query("SELECT minutes FROM daily_goals WHERE ownerUid = :ownerUid")
    fun observeMinutes(ownerUid: String): Flow<Int?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: DailyGoal)

    @Query("DELETE FROM daily_goals WHERE ownerUid = :ownerUid")
    suspend fun deleteForOwner(ownerUid: String)
}
