package com.ayplus.stepcy

import com.ayplus.stepcy.domain.model.Checkpoint
import com.ayplus.stepcy.domain.model.CounterReading
import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.tracking.CounterPipeline
import com.ayplus.stepcy.tracking.CounterStore
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-memory store with real rollback, so atomicity can be tested. */
private class FakeStore : CounterStore {
    var saved: Checkpoint? = null
    val days = mutableMapOf<String, Long>()
    val gaps = mutableListOf<DataGap>()
    var failCheckpointWrite = false

    override suspend fun <T> inTransaction(block: suspend () -> T): T {
        val checkpointBefore = saved
        val daysBefore = days.toMap()
        val gapsBefore = gaps.toList()
        return try {
            block()
        } catch (e: Exception) {
            saved = checkpointBefore
            days.clear(); days.putAll(daysBefore)
            gaps.clear(); gaps.addAll(gapsBefore)
            throw e
        }
    }

    override suspend fun checkpoint() = saved
    override suspend fun saveCheckpoint(checkpoint: Checkpoint) {
        if (failCheckpointWrite) error("disk full")
        saved = checkpoint
    }
    override suspend fun addSteps(dateKey: String, steps: Long, distanceMeters: Double, goalSteps: Int, updatedAtMs: Long) {
        days[dateKey] = (days[dateKey] ?: 0) + steps
    }
    override suspend fun addGap(gap: DataGap) { gaps.add(gap) }
}

class CounterPipelineTest {
    private fun r(raw: Long, seconds: Long) = CounterReading(
        raw = raw,
        eventElapsedNanos = seconds * 1_000_000_000,
        nowElapsedNanos = seconds * 1_000_000_000,
        nowWallMs = 1_795_000_000_000 + seconds * 1000,
        bootId = 1,
        sessionId = "a",
    )

    @Test fun totalsAccumulateWithoutDoubleCounting() = runBlocking {
        val store = FakeStore()
        val pipeline = CounterPipeline(store) { ZoneOffset.UTC }
        listOf(r(1000, 1), r(1010, 2), r(1010, 2), r(1030, 3)).forEach { pipeline.apply(it, 70, 8000) }
        assertEquals(30L, store.days.values.sum())
    }

    @Test fun failedWriteDoesNotAdvanceCheckpointAndNextReadingRecovers() = runBlocking {
        val store = FakeStore()
        val pipeline = CounterPipeline(store) { ZoneOffset.UTC }
        pipeline.apply(r(1000, 1), 70, 8000)

        store.failCheckpointWrite = true
        assertTrue(runCatching { pipeline.apply(r(1040, 2), 70, 8000) }.isFailure)
        assertEquals(0L, store.days.values.sum())
        assertEquals(1000L, store.saved?.lastRaw)

        store.failCheckpointWrite = false
        pipeline.apply(r(1050, 3), 70, 8000)
        assertEquals(50L, store.days.values.sum())
    }

    @Test fun readingArrivingAfterPauseOrDeleteWritesNothing() = runBlocking {
        val store = FakeStore()
        val pipeline = CounterPipeline(store) { ZoneOffset.UTC }
        pipeline.apply(r(1000, 1), 70, 8000) { false }
        assertEquals(null, store.saved)
        assertTrue(store.days.isEmpty())
    }
}
