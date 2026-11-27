package com.ayplus.stepcy.domain.model

const val SOURCE_PHONE_SENSOR = "phone_sensor"
const val FORMULA_VERSION = 1

/** One TYPE_STEP_COUNTER event plus the context needed to interpret it. */
data class CounterReading(
    val raw: Long,
    val eventElapsedNanos: Long,
    val nowElapsedNanos: Long,
    val nowWallMs: Long,
    /** Settings.Global.BOOT_COUNT, or -1 when unknown. */
    val bootId: Int,
    /** New value for every listener registration. */
    val sessionId: String,
)

/** The last point at which the cumulative counter value was known. */
data class Checkpoint(
    val bootId: Int,
    val sessionId: String,
    val lastRaw: Long,
    val lastElapsedNanos: Long,
    val lastWallMs: Long,
    val lastDateKey: String,
    val lastIngestWallMs: Long,
)

enum class GapReason { REBOOT, COUNTER_RESET, SPANS_DAYS }

/** An interval that could not be assigned to a day. steps == null means unknown. */
data class DataGap(
    val fromWallMs: Long,
    val toWallMs: Long,
    val steps: Long?,
    val reason: GapReason,
)

/** One local day. A missing record means "no data", which is not the same as zero. */
data class DayRecord(
    val dateKey: String,
    val steps: Long,
    val distanceMeters: Double,
    val goalSteps: Int,
    val source: String = SOURCE_PHONE_SENSOR,
    val formulaVersion: Int = FORMULA_VERSION,
    val updatedAtMs: Long = 0L,
)

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

data class UserSettings(
    val onboarded: Boolean = false,
    val trackingEnabled: Boolean = false,
    val dailyGoal: Int = DEFAULT_GOAL,
    val strideCm: Int = DEFAULT_STRIDE_CM,
    val useMiles: Boolean = false,
    val showCalories: Boolean = false,
    val weightKg: Int? = null,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
) {
    companion object {
        const val DEFAULT_GOAL = 8_000
        const val DEFAULT_STRIDE_CM = 70
        val GOAL_RANGE = 500..100_000
        val STRIDE_RANGE = 30..150
        val WEIGHT_RANGE = 25..300
    }
}
