package com.ayplus.stepcy.domain.usecase

import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.model.DayRecord
import com.ayplus.stepcy.domain.model.GapReason
import com.ayplus.stepcy.domain.model.SOURCE_PHONE_SENSOR
import com.ayplus.stepcy.domain.model.UserSettings
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs

/**
 * Reads the JSON written by [Export]. A file is accepted whole or rejected whole,
 * and daily totals are never added together.
 */
object Backup {
    const val MAX_BYTES = 5 * 1024 * 1024

    data class Contents(val days: List<DayRecord>, val gaps: List<DataGap>)

    data class Plan(
        val newDays: List<DayRecord>,
        val differing: List<DayRecord>,
        val identical: Int,
        val keptToday: Boolean,
    )

    /** Throws IllegalArgumentException (or a java.time parse error) on a bad file. */
    fun parse(text: String): Contents {
        val root = JsonReader(text).document() as? Map<*, *> ?: bad()
        require(root["schemaVersion"] == Export.SCHEMA_VERSION.toLong()) { "Unsupported backup version." }
        val days = (root["days"] as? List<*> ?: bad()).map { item ->
            val d = item as? Map<*, *> ?: bad()
            val date = LocalDate.parse(d["date"] as? String ?: bad()).toString()
            val steps = d["steps"] as? Long ?: bad()
            val distance = (d["distanceMetersEstimate"] as? Number ?: bad()).toDouble()
            val goal = d["goalSteps"] as? Long ?: bad()
            val formula = d["formulaVersion"] as? Long ?: bad()
            require(steps in 0..1_000_000L && distance in 0.0..2_000_000.0) { "A value is out of range." }
            require(goal in UserSettings.GOAL_RANGE.first..UserSettings.GOAL_RANGE.last) { "A goal is out of range." }
            require(d["source"] == SOURCE_PHONE_SENSOR) { "Unknown data source." }
            DayRecord(date, steps, distance, goal.toInt(), SOURCE_PHONE_SENSOR, formula.toInt())
        }
        require(days.map { it.dateKey }.toSet().size == days.size) { "A date appears twice." }
        val gaps = (root["gaps"] as? List<*> ?: bad()).map { item ->
            val g = item as? Map<*, *> ?: bad()
            DataGap(
                Instant.parse(g["from"] as? String ?: bad()).toEpochMilli(),
                Instant.parse(g["to"] as? String ?: bad()).toEpochMilli(),
                g["steps"]?.let { it as? Long ?: bad() },
                GapReason.valueOf(g["reason"] as? String ?: bad()),
            )
        }
        return Contents(days, gaps)
    }

    /** Today's saved total is live, so a backup never replaces it. Future days are skipped. */
    fun plan(backup: Contents, existing: List<DayRecord>, today: String): Plan {
        val have = existing.associateBy { it.dateKey }
        val fresh = mutableListOf<DayRecord>()
        val differing = mutableListOf<DayRecord>()
        var identical = 0
        var keptToday = false
        backup.days.filter { it.dateKey <= today }.forEach { day ->
            val old = have[day.dateKey]
            when {
                old == null -> fresh.add(day)
                old.steps == day.steps && old.goalSteps == day.goalSteps &&
                    abs(old.distanceMeters - day.distanceMeters) < 0.1 -> identical++
                day.dateKey == today -> keptToday = true
                else -> differing.add(day)
            }
        }
        return Plan(fresh, differing, identical, keptToday)
    }

    private fun bad(): Nothing = throw IllegalArgumentException("This is not a StepCy backup file.")

    /** Minimal strict JSON reader, so the logic stays testable off-device. */
    private class JsonReader(private val text: String) {
        private var at = 0

        fun document(): Any? {
            val value = value(0)
            space()
            if (at != text.length) bad()
            return value
        }

        private fun space() {
            while (at < text.length && text[at].isWhitespace()) at++
        }

        private fun peek(): Char {
            space()
            return if (at < text.length) text[at] else bad()
        }

        private fun eat(c: Char) {
            if (peek() != c) bad()
            at++
        }

        private fun value(depth: Int): Any? {
            if (depth > 8) bad()
            return when (peek()) {
                '{' -> {
                    at++
                    val map = LinkedHashMap<String, Any?>()
                    if (peek() != '}') {
                        while (true) {
                            if (peek() != '"') bad()
                            val key = string()
                            eat(':')
                            map[key] = value(depth + 1)
                            if (peek() != ',') break
                            at++
                        }
                    }
                    eat('}')
                    map
                }
                '[' -> {
                    at++
                    val list = ArrayList<Any?>()
                    if (peek() != ']') {
                        while (true) {
                            list.add(value(depth + 1))
                            if (peek() != ',') break
                            at++
                        }
                    }
                    eat(']')
                    list
                }
                '"' -> string()
                else -> literal()
            }
        }

        private fun string(): String {
            at++
            val out = StringBuilder()
            while (at < text.length) {
                val c = text[at++]
                when (c) {
                    '"' -> return out.toString()
                    '\\' -> {
                        if (at >= text.length) bad()
                        when (val e = text[at++]) {
                            '"', '\\', '/' -> out.append(e)
                            'n' -> out.append('\n')
                            't' -> out.append('\t')
                            'r' -> out.append('\r')
                            'u' -> {
                                if (at + 4 > text.length) bad()
                                out.append(text.substring(at, at + 4).toInt(16).toChar())
                                at += 4
                            }
                            else -> bad()
                        }
                    }
                    else -> out.append(c)
                }
            }
            bad()
        }

        private fun literal(): Any? {
            val start = at
            while (at < text.length && text[at] !in ",]}" && !text[at].isWhitespace()) at++
            return when (val token = text.substring(start, at)) {
                "null" -> null
                "true" -> true
                "false" -> false
                else -> token.toLongOrNull() ?: token.toDoubleOrNull()?.takeIf { it.isFinite() } ?: bad()
            }
        }
    }
}
