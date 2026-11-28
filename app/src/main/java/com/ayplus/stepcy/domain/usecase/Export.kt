package com.ayplus.stepcy.domain.usecase

import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.model.DayRecord
import java.time.Instant
import java.util.Locale

object Export {
    const val SCHEMA_VERSION = 1

    fun csv(days: List<DayRecord>): String = buildString {
        appendLine("date,steps,distance_m_estimate,goal_steps,source,formula_version")

        days.sortedBy { it.dateKey }.forEach { day ->
            val fields = listOf(
                day.dateKey,
                day.steps.toString(),
                num(day.distanceMeters),
                day.goalSteps.toString(),
                day.source,
                day.formulaVersion.toString(),
            )

            appendLine(fields.joinToString(",") { csvField(it) })
        }
    }

    fun json(
        days: List<DayRecord>,
        gaps: List<DataGap>,
        exportedAtMs: Long,
        appVersion: String,
    ): String {
        val dayRows = days.sortedBy { it.dateKey }.joinToString(",") {
            """{"date":"${esc(it.dateKey)}","steps":${it.steps},"distanceMetersEstimate":${num(it.distanceMeters)},""" +
                """"goalSteps":${it.goalSteps},"source":"${esc(it.source)}","formulaVersion":${it.formulaVersion}}"""
        }

        val gapRows = gaps.sortedBy { it.fromWallMs }.joinToString(",") {
            """{"from":"${Instant.ofEpochMilli(it.fromWallMs)}","to":"${Instant.ofEpochMilli(it.toWallMs)}",""" +
                """"steps":${it.steps ?: "null"},"reason":"${it.reason.name}"}"""
        }

        return """{"schemaVersion":$SCHEMA_VERSION,"appVersion":"${esc(appVersion)}",""" +
            """"exportedAt":"${Instant.ofEpochMilli(exportedAtMs)}","days":[$dayRows],"gaps":[$gapRows]}"""
    }

    private fun num(value: Double) = String.format(Locale.US, "%.1f", value)

    private fun csvField(value: String): String {
        return if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun esc(text: String) = buildString {
        text.forEach { c ->
            when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c < ' ' -> append(String.format(Locale.US, "\\u%04x", c.code))
                else -> append(c)
            }
        }
    }
}
