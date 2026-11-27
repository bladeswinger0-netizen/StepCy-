package com.ayplus.stepcy.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** Wall clock and zone, injectable so date rules are testable. */
interface ClockProvider {
    fun nowWallMs(): Long
    fun zone(): ZoneId
}

object SystemClockProvider : ClockProvider {
    override fun nowWallMs(): Long = System.currentTimeMillis()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}

/**
 * Local-day policy: a day key (yyyy-MM-dd) is decided when steps are ingested,
 * using the zone in effect at that moment. Saved history is never re-bucketed.
 */
object DatePolicy {
    fun dateKey(wallMs: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(wallMs).atZone(zone).toLocalDate().toString()

    fun today(clock: ClockProvider): String = dateKey(clock.nowWallMs(), clock.zone())

    fun daysBefore(dateKey: String, days: Int): String =
        LocalDate.parse(dateKey).minusDays(days.toLong()).toString()
}

/** Emits today's key and again whenever the local date changes. */
fun todayKeys(clock: ClockProvider, pollMs: Long = 30_000L): Flow<String> = flow {
    while (true) {
        emit(DatePolicy.today(clock))
        delay(pollMs)
    }
}.distinctUntilChanged()
