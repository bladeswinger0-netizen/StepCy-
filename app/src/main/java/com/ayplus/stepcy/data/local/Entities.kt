package com.ayplus.stepcy.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ayplus.stepcy.domain.model.Checkpoint
import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.model.DayRecord
import com.ayplus.stepcy.domain.model.GapReason

@Entity(tableName = "daily_activity")
data class DailyActivityEntity(
    @PrimaryKey val dateKey: String,
    val steps: Long,
    val distanceMeters: Double,
    val goalSteps: Int,
    val source: String,
    val formulaVersion: Int,
    val updatedAtEpochMs: Long,
) {
    fun toDomain() = DayRecord(dateKey, steps, distanceMeters, goalSteps, source, formulaVersion, updatedAtEpochMs)

    companion object {
        fun from(d: DayRecord) = DailyActivityEntity(
            d.dateKey, d.steps, d.distanceMeters, d.goalSteps, d.source, d.formulaVersion, d.updatedAtMs,
        )
    }
}

/** Single row (id = 0). */
@Entity(tableName = "sensor_checkpoint")
data class CheckpointEntity(
    @PrimaryKey val id: Int,
    val bootId: Int,
    val sessionId: String,
    val lastRaw: Long,
    val lastElapsedNanos: Long,
    val lastWallMs: Long,
    val lastDateKey: String,
    val lastIngestWallMs: Long,
) {
    fun toDomain() = Checkpoint(bootId, sessionId, lastRaw, lastElapsedNanos, lastWallMs, lastDateKey, lastIngestWallMs)

    companion object {
        fun from(c: Checkpoint) = CheckpointEntity(
            0, c.bootId, c.sessionId, c.lastRaw, c.lastElapsedNanos, c.lastWallMs, c.lastDateKey, c.lastIngestWallMs,
        )
    }
}

@Entity(tableName = "data_gap")
data class DataGapEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromWallMs: Long,
    val toWallMs: Long,
    val steps: Long?,
    val reason: String,
) {
    fun toDomain() = DataGap(fromWallMs, toWallMs, steps, GapReason.valueOf(reason))

    companion object {
        fun from(g: DataGap) = DataGapEntity(0, g.fromWallMs, g.toWallMs, g.steps, g.reason.name)
    }
}
