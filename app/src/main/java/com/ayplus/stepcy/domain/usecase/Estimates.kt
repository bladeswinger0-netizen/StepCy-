package com.ayplus.stepcy.domain.usecase

import java.util.Locale
import kotlin.math.roundToInt

/** All values here are estimates. Distances are stored in metres. */
object Estimates {
    private const val METERS_PER_MILE = 1609.344

    /** Net walking cost from the ACSM walking equation: about 0.5 kcal per kg per km. */
    private const val KCAL_PER_KG_KM = 0.5

    fun distanceMeters(steps: Long, strideCm: Int): Double = steps * (strideCm / 100.0)

    fun calories(distanceMeters: Double, weightKg: Int): Int =
        (distanceMeters / 1000.0 * weightKg * KCAL_PER_KG_KM).roundToInt()

    fun formatDistance(meters: Double, useMiles: Boolean, locale: Locale = Locale.getDefault()): String {
        val value = if (useMiles) meters / METERS_PER_MILE else meters / 1000.0
        return String.format(locale, "%.2f %s", value, if (useMiles) "mi" else "km")
    }

    /** 0f..1f, for drawing. */
    fun progress(steps: Long, goal: Int): Float =
        if (goal <= 0) 0f else (steps.toFloat() / goal).coerceIn(0f, 1f)

    /** Uncapped whole percent, rounded down so 100% means the goal is really met. */
    fun percent(steps: Long, goal: Int): Long = if (goal <= 0) 0 else steps * 100 / goal

    fun remaining(steps: Long, goal: Int): Long = (goal - steps).coerceAtLeast(0)
}
