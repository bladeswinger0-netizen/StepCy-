package com.ayplus.stepcy.tracking

import com.ayplus.stepcy.core.time.DatePolicy
import com.ayplus.stepcy.domain.model.Checkpoint
import com.ayplus.stepcy.domain.model.CounterReading
import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.model.GapReason
import java.time.ZoneId

sealed interface Decision {
    /** Invalid or stale reading: change nothing. */
    data object Ignore : Decision

    /** Start counting from here. No steps are credited. */
    data class Baseline(val checkpoint: Checkpoint, val dateKey: String, val gap: DataGap?) : Decision

    /** Counter unchanged: we only learn that no steps happened up to now. */
    data class Observe(val checkpoint: Checkpoint, val dateKey: String) : Decision

    /** Credit [steps] to [dateKey]. */
    data class Credit(val checkpoint: Checkpoint, val dateKey: String, val steps: Long) : Decision

    /** Steps exist but cannot honestly be assigned to one day. */
    data class Unresolved(val checkpoint: Checkpoint, val dateKey: String, val gap: DataGap) : Decision
}

/**
 * Pure state machine for the cumulative hardware step counter.
 *
 * "Continuous" means the reading comes from the same listener registration as the
 * checkpoint, so the delta is attributed to the event's local date. After a gap in
 * listening, a delta is credited only if the checkpoint and the new event fall on
 * the same local date; otherwise it is recorded as unresolved.
 */
object CounterReconciler {
    private const val UNSURE_STEPS = 500L
    private const val UNSURE_SILENCE_NANOS = 10L * 60 * 1_000_000_000

    fun reconcile(old: Checkpoint?, reading: CounterReading, zone: ZoneId): Decision {
        if (reading.raw < 0) return Decision.Ignore

        // SensorEvent.timestamp should be on the elapsedRealtime base. Fall back to
        // "now" when a device reports something impossible.
        val eventElapsed = reading.eventElapsedNanos
            .takeIf { it > 0 && it <= reading.nowElapsedNanos }
            ?: reading.nowElapsedNanos
        val eventWall = reading.nowWallMs - (reading.nowElapsedNanos - eventElapsed) / 1_000_000
        val eventDate = DatePolicy.dateKey(eventWall, zone)
        val today = DatePolicy.dateKey(reading.nowWallMs, zone)

        fun checkpointAt(elapsed: Long, wall: Long) = Checkpoint(
            bootId = reading.bootId,
            sessionId = reading.sessionId,
            lastRaw = reading.raw,
            lastElapsedNanos = elapsed,
            lastWallMs = wall,
            lastDateKey = DatePolicy.dateKey(wall, zone),
            lastIngestWallMs = reading.nowWallMs,
        )
        val checkpointNow = checkpointAt(reading.nowElapsedNanos, reading.nowWallMs)

        if (old == null) return Decision.Baseline(checkpointNow, today, gap = null)

        val rebooted = if (old.bootId >= 0 && reading.bootId >= 0) {
            old.bootId != reading.bootId
        } else {
            reading.nowElapsedNanos < old.lastElapsedNanos
        }
        if (rebooted) {
            val gap = DataGap(old.lastWallMs, reading.nowWallMs, null, GapReason.REBOOT)
            return Decision.Baseline(checkpointNow, today, gap)
        }

        val continuous = old.sessionId == reading.sessionId

        if (reading.raw < old.lastRaw) {
            // An out-of-order event is not a reset.
            if (continuous && eventElapsed <= old.lastElapsedNanos) return Decision.Ignore
            val gap = DataGap(old.lastWallMs, reading.nowWallMs, null, GapReason.COUNTER_RESET)
            return Decision.Baseline(checkpointNow, today, gap)
        }

        val delta = reading.raw - old.lastRaw
        val newer = eventElapsed >= old.lastElapsedNanos

        if (delta == 0L) {
            val checkpoint = when {
                !continuous -> checkpointNow
                newer -> checkpointAt(eventElapsed, eventWall)
                else -> old.copy(lastIngestWallMs = reading.nowWallMs)
            }
            return Decision.Observe(checkpoint, if (continuous) checkpoint.lastDateKey else today)
        }

        val advanced = if (newer) {
            checkpointAt(eventElapsed, eventWall)
        } else {
            old.copy(
                sessionId = reading.sessionId,
                lastRaw = reading.raw,
                lastIngestWallMs = reading.nowWallMs,
            )
        }

        // A live listener that heard nothing for a while and then jumps across midnight
        // (typically a sleeping phone) cannot say which day those steps belong to.
        val sleptAcrossMidnight = eventDate != old.lastDateKey && delta >= UNSURE_STEPS &&
            eventElapsed - old.lastElapsedNanos >= UNSURE_SILENCE_NANOS

        if ((continuous && !sleptAcrossMidnight) || eventDate == old.lastDateKey) {
            return Decision.Credit(advanced, eventDate, delta)
        }
        val gap = DataGap(old.lastWallMs, eventWall, delta, GapReason.SPANS_DAYS)
        return Decision.Unresolved(checkpointNow, today, gap)
    }
}
