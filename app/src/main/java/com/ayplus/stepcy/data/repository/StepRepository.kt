package com.ayplus.stepcy.data.repository

import androidx.room.withTransaction
import com.ayplus.stepcy.core.time.ClockProvider
import com.ayplus.stepcy.core.time.DatePolicy
import com.ayplus.stepcy.data.local.CheckpointEntity
import com.ayplus.stepcy.data.local.DailyActivityEntity
import com.ayplus.stepcy.data.local.DataGapEntity
import com.ayplus.stepcy.data.local.StepCyDatabase
import com.ayplus.stepcy.domain.model.Checkpoint
import com.ayplus.stepcy.domain.model.CounterReading
import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.model.DayRecord
import com.ayplus.stepcy.domain.model.FORMULA_VERSION
import com.ayplus.stepcy.domain.model.SOURCE_PHONE_SENSOR
import com.ayplus.stepcy.domain.model.UserSettings
import com.ayplus.stepcy.domain.usecase.Backup
import com.ayplus.stepcy.tracking.CounterPipeline
import com.ayplus.stepcy.tracking.CounterStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Single source of truth for activity data. */
class StepRepository(
    private val db: StepCyDatabase,
    private val clock: ClockProvider,
) : CounterStore {
    private val dao = db.activityDao()
    private val pipeline = CounterPipeline(this) { clock.zone() }

    suspend fun record(reading: CounterReading, settings: UserSettings, isEnabled: suspend () -> Boolean) {
        pipeline.apply(reading, settings.strideCm, settings.dailyGoal, isEnabled)
    }

    fun observeDay(dateKey: String): Flow<DayRecord?> = dao.observeDay(dateKey).map { it?.toDomain() }

    fun observeSince(fromKey: String): Flow<List<DayRecord>> =
        dao.observeSince(fromKey).map { rows -> rows.map { it.toDomain() } }

    fun observeAll(): Flow<List<DayRecord>> = dao.observeAllDays().map { rows -> rows.map { it.toDomain() } }

    /** All or nothing. Days are added or replaced, never summed. */
    suspend fun restore(plan: Backup.Plan, gaps: List<DataGap>, replaceDiffering: Boolean) = pipeline.exclusive {
        db.withTransaction {
            plan.newDays.forEach { dao.insertDayIfAbsent(DailyActivityEntity.from(it)) }
            if (replaceDiffering) plan.differing.forEach { dao.replaceDay(DailyActivityEntity.from(it)) }
            val have = dao.allGaps().map { it.toDomain() }.toSet()
            gaps.distinct().filter { it !in have }.forEach { dao.insertGap(DataGapEntity.from(it)) }
        }
    }

    fun observeGaps(limit: Int = 20): Flow<List<DataGap>> =
        dao.observeGaps(limit).map { rows -> rows.map { it.toDomain() } }

    fun observeLastReadingAt(): Flow<Long?> = dao.observeCheckpoint().map { it?.lastIngestWallMs }

    suspend fun allDays(): List<DayRecord> = dao.allDays().map { it.toDomain() }

    suspend fun allGaps(): List<DataGap> = dao.allGaps().map { it.toDomain() }

    suspend fun updateTodayGoal(goal: Int) = dao.setDayGoal(DatePolicy.today(clock), goal)

    /** After this the next reading becomes a fresh baseline and credits nothing. */
    suspend fun resetBaseline() = pipeline.exclusive { dao.clearCheckpoint() }

    suspend fun deleteAll() = pipeline.exclusive {
        db.withTransaction {
            dao.clearDays()
            dao.clearGaps()
            dao.clearCheckpoint()
        }
    }

    override suspend fun <T> inTransaction(block: suspend () -> T): T = db.withTransaction { block() }

    override suspend fun checkpoint(): Checkpoint? = dao.checkpoint()?.toDomain()

    override suspend fun saveCheckpoint(checkpoint: Checkpoint) =
        dao.saveCheckpoint(CheckpointEntity.from(checkpoint))

    override suspend fun addSteps(
        dateKey: String,
        steps: Long,
        distanceMeters: Double,
        goalSteps: Int,
        updatedAtMs: Long,
    ) {
        dao.insertDayIfAbsent(
            DailyActivityEntity(dateKey, 0, 0.0, goalSteps, SOURCE_PHONE_SENSOR, FORMULA_VERSION, updatedAtMs),
        )
        dao.incrementDay(dateKey, steps, distanceMeters, goalSteps, updatedAtMs)
    }

    override suspend fun addGap(gap: DataGap) = dao.insertGap(DataGapEntity.from(gap))
}
