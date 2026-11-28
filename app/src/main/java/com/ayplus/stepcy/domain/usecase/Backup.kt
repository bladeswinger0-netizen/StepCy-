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
 * Reads the JSON written by Export. A backup is accepted whole or rejected whole.
 * Daily totals are never added together.
 */
object Backup {
    const val MAX_BYTES = 5 * 1024 * 1024
    private const val MAX_STEPS = 1_000_000L

    data class Contents(val days: List<DayRecord>, val gaps: List<DataGap>)

    data class Plan(
        val newDays: List<DayRecord>,
        val differing: List<DayRecord>,
        val identical: Int,
        val keptToday: Boolean,
    )

    fun parse(text: String): Contents {
        require(text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) {
            "The file is too large."
        }

        val root = JsonReader(text).document() as? Map<*, *> ?: bad()

        require(root["schemaVersion"] == Export.SCHEMA_VERSION.toLong()) {
            "Unsupported backup version."
        }

        val days = (root["days"] as? List<*> ?: bad()).map { item ->
            val d = item as? Map<*, *> ?: bad()

            val date = LocalDate.parse(d["date"] as? String ?: bad()).toString()
            val steps = d["steps"] as? Long ?: bad()
            val distance = (d["distanceMetersEstimate"] as? Number ?: bad()).toDouble()
            val goal = d["goalSteps"] as? Long ?: bad()
            val formula = d["formulaVersion"] as? Long ?: bad()

            require(steps in 0..MAX_STEPS && distance.isFinite() &&
                distance in 0.0..2_000_000.0) {
                "A value is out of range."
            }
            require(goal in UserSettings.GOAL_RANGE.first..UserSettings.GOAL_RANGE.last) {
                "A goal is out of range."
            }
            require(formula in 1..Int.MAX_VALUE.toLong()) {
                "Invalid formula version."
            }
            require(d["source"] == SOURCE_PHONE_SENSOR) {
                "Unknown data source."
            }

            DayRecord(
                date, steps, distance, goal.toInt(),
                SOURCE_PHONE_SENSOR, formula.toInt()
            )
        }

        require(days.map { it.dateKey }.toSet().size == days.size) {
            "A date appears twice."
        }

        val gaps = (root["gaps"] as? List<*> ?: bad()).map { item ->
            val g = item as? Map<*, *> ?: bad()
            val from = Instant.parse(g["from"] as? String ?: bad()).toEpochMilli()
            val to = Instant.parse(g["to"] as? String ?: bad()).toEpochMilli()
            val steps = g["steps"]?.let { it as? Long ?: bad() }

            require(from < to) { "Invalid data-gap interval." }
            require(steps == null || steps in 0..MAX_STEPS) {
                "Data-gap steps are out of range."
            }

            DataGap(
                from,
                to,
                steps,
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

    private fun bad(): Nothing =
        throw IllegalArgumentException("This is not a StepCy backup file.")

    /** Small strict JSON reader, independent of Android APIs. */
    private class JsonReader(private val text: String) {
        private var at = 0

        fun document(): Any? {
            val result = value(0)
            space()
            if (at != text.length) bad()
            return result
        }

        // JSON permits only space, tab, line feed and carriage return.
        private fun space() {
            while (at < text.length &&
                text[at] in charArrayOf(' ', '\t', '\n', '\r')) {
                at++
            }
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
                            if (map.containsKey(key)) {
                                throw IllegalArgumentException("Duplicate JSON key.")
                            }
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
            eat('"')
            val out = StringBuilder()

            while (at < text.length) {
                val c = text[at++]

                when {
                    c == '"' -> {
                        validateSurrogates(out)
                        return out.toString()
                    }

                    c == '\\' -> {
                        if (at >= text.length) bad()

                        when (val escaped = text[at++]) {
                            '"', '\\', '/' -> out.append(escaped)
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000c')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')

                            'u' -> {
                                if (at + 4 > text.length) bad()
                                val hex = text.substring(at, at + 4)
                                if (!hex.all { it in "0123456789abcdefABCDEF" }) bad()
                                out.append(hex.toInt(16).toChar())
                                at += 4
                            }

                            else -> bad()
                        }
                    }

                    c.code < 0x20 -> bad()
                    else -> out.append(c)
                }
            }

            bad()
        }

        private fun validateSurrogates(value: StringBuilder) {
            var i = 0
            while (i < value.length) {
                val c = value[i]
                when {
                    Character.isHighSurrogate(c) -> {
                        if (i + 1 >= value.length ||
                            !Character.isLowSurrogate(value[i + 1])) bad()
                        i += 2
                    }

                    Character.isLowSurrogate(c) -> bad()
                    else -> i++
                }
            }
        }

        private fun literal(): Any? {
            val start = at
            while (at < text.length &&
                text[at] !in charArrayOf(',', ']', '}', ' ', '\t', '\n', '\r')) {
                at++
            }

            if (start == at) bad()
            val token = text.substring(start, at)

            return when (token) {
                "null" -> null
                "true" -> true
                "false" -> false
                else -> parseNumber(token)
            }
        }

        private fun parseNumber(token: String): Number {
            val validNumber = Regex(
                """-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?"""
            )

            if (!validNumber.matches(token)) bad()

            return token.toLongOrNull()
                ?: token.toDoubleOrNull()?.takeIf { it.isFinite() }
                ?: bad()
        }
    }
}
