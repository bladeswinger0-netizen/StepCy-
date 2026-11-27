package com.ayplus.stepcy.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {
    @Query("SELECT * FROM daily_activity WHERE dateKey = :date")
    fun observeDay(date: String): Flow<DailyActivityEntity?>

    @Query("SELECT * FROM daily_activity WHERE dateKey >= :from ORDER BY dateKey")
    fun observeSince(from: String): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activity ORDER BY dateKey")
    suspend fun allDays(): List<DailyActivityEntity>

    @Query("SELECT * FROM daily_activity ORDER BY dateKey")
    fun observeAllDays(): Flow<List<DailyActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceDay(row: DailyActivityEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDayIfAbsent(row: DailyActivityEntity)

    @Query(
        "UPDATE daily_activity SET steps = steps + :steps, distanceMeters = distanceMeters + :distance, " +
            "goalSteps = :goal, updatedAtEpochMs = :updatedAt WHERE dateKey = :date",
    )
    suspend fun incrementDay(date: String, steps: Long, distance: Double, goal: Int, updatedAt: Long)

    @Query("UPDATE daily_activity SET goalSteps = :goal WHERE dateKey = :date")
    suspend fun setDayGoal(date: String, goal: Int)

    @Query("SELECT * FROM sensor_checkpoint WHERE id = 0")
    suspend fun checkpoint(): CheckpointEntity?

    @Query("SELECT * FROM sensor_checkpoint WHERE id = 0")
    fun observeCheckpoint(): Flow<CheckpointEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCheckpoint(row: CheckpointEntity)

    @Query("DELETE FROM sensor_checkpoint")
    suspend fun clearCheckpoint()

    @Insert
    suspend fun insertGap(row: DataGapEntity)

    @Query("SELECT * FROM data_gap ORDER BY toWallMs DESC LIMIT :limit")
    fun observeGaps(limit: Int): Flow<List<DataGapEntity>>

    @Query("SELECT * FROM data_gap ORDER BY fromWallMs")
    suspend fun allGaps(): List<DataGapEntity>

    @Query("DELETE FROM daily_activity")
    suspend fun clearDays()

    @Query("DELETE FROM data_gap")
    suspend fun clearGaps()
}
