package com.ayplus.stepcy.tracking

import com.ayplus.stepcy.domain.model.Checkpoint
import com.ayplus.stepcy.domain.model.CounterReading
import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.usecase.Estimates
import java.time.ZoneId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Persistence needed by the counter. Everything inside [inTransaction] is atomic. */
interface CounterStore {
    suspend fun <T> inTransaction(block: suspend () -> T): T
    suspend fun checkpoint(): Checkpoint?
    suspend fun saveCheckpoint(checkpoint: Checkpoint)
    suspend fun addSteps(dateKey: String, steps: Long, distanceMeters: Double, goalSteps: Int, updatedAtMs: Long)
    suspend fun addGap(gap: DataGap)
}

/** Serialises readings and commits the daily delta and checkpoint together. */
class CounterPipeline(
    private val store: CounterStore,
    private val zone: () -> ZoneId,
) {
    private val mutex = Mutex()

    /** Runs [block] with no reading being applied at the same time (reset, delete). */
    suspend fun <T> exclusive(block: suspend () -> T): T = mutex.withLock { block() }

    suspend fun apply(
        reading: CounterReading,
        strideCm: Int,
        goalSteps: Int,
        isEnabled: suspend () -> Boolean = { true },
    ): Decision = mutex.withLock {
        // Checked inside the lock so a late reading cannot undo a pause or a delete.
        if (!isEnabled()) return@withLock Decision.Ignore
        store.inTransaction {
            val decision = CounterReconciler.reconcile(store.checkpoint(), reading, zone())
            suspend fun add(dateKey: String, steps: Long) = store.addSteps(
                dateKey, steps, Estimates.distanceMeters(steps, strideCm), goalSteps, reading.nowWallMs,
            )
            when (decision) {
                Decision.Ignore -> Unit
                is Decision.Baseline -> {
                    add(decision.dateKey, 0)
                    decision.gap?.let { store.addGap(it) }
                    store.saveCheckpoint(decision.checkpoint)
                }
                is Decision.Observe -> {
                    add(decision.dateKey, 0)
                    store.saveCheckpoint(decision.checkpoint)
                }
                is Decision.Credit -> {
                    add(decision.dateKey, decision.steps)
                    store.saveCheckpoint(decision.checkpoint)
                }
                is Decision.Unresolved -> {
                    add(decision.dateKey, 0)
                    store.addGap(decision.gap)
                    store.saveCheckpoint(decision.checkpoint)
                }
            }
            decision
        }
    }
}
