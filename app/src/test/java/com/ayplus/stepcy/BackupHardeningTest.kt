package com.ayplus.stepcy

import com.ayplus.stepcy.domain.model.DataGap
import com.ayplus.stepcy.domain.model.DayRecord
import com.ayplus.stepcy.domain.model.GapReason
import com.ayplus.stepcy.domain.usecase.Backup
import com.ayplus.stepcy.domain.usecase.Export
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupHardeningTest {

    private fun validBackup(): String {
        val day = DayRecord(
            "2026-11-26", 1000, 700.0, 8000,
            "phone_sensor", 1
        )
        return Export.json(listOf(day), emptyList(), 0, "1.3.0")
    }

    private fun rejected(json: String): Boolean =
        runCatching { Backup.parse(json) }.isFailure

    @Test
    fun rejectsDuplicateJsonKeys() {
        val valid = validBackup()
        val duplicate = valid.replace(
            "\"schemaVersion\":1",
            "\"schemaVersion\":1,\"schemaVersion\":1"
        )

        assertTrue(rejected(duplicate))
    }

    @Test
    fun rejectsMalformedJsonNumbers() {
        val valid = validBackup()

        assertTrue(rejected(valid.replace("\"steps\":1000", "\"steps\":01")))
        assertTrue(rejected(valid.replace("\"steps\":1000", "\"steps\":1.")))
        assertTrue(rejected(valid.replace("\"distanceMetersEstimate\":700.0", "\"distanceMetersEstimate\":NaN")))
    }

    @Test
    fun rejectsInvalidEscapesAndUnescapedControlCharacters() {
        val valid = validBackup()

        val invalidEscape = valid.replace(
            "\"appVersion\":\"1.3.0\"",
            "\"appVersion\":\"\\q\""
        )
        val controlCharacter = valid.replace(
            "\"appVersion\":\"1.3.0\"",
            "\"appVersion\":\"bad\nvalue\""
        )

        assertTrue(rejected(invalidEscape))
        assertTrue(rejected(controlCharacter))
    }

    @Test
    fun rejectsOverflowingFormulaVersions() {
        val invalid = validBackup().replace(
            "\"formulaVersion\":1",
            "\"formulaVersion\":2147483648"
        )

        assertTrue(rejected(invalid))
    }

    @Test
    fun rejectsInvalidDataGapIntervalsAndSteps() {
        val invalidInterval = Export.json(
            emptyList(),
            listOf(DataGap(2000, 1000, null, GapReason.REBOOT)),
            0,
            "1.3.0"
        )

        val negativeSteps = Export.json(
            emptyList(),
            listOf(DataGap(1000, 2000, -1, GapReason.REBOOT)),
            0,
            "1.3.0"
        )

        assertTrue(rejected(invalidInterval))
        assertTrue(rejected(negativeSteps))
    }

    @Test
    fun csvEscapesCommasQuotesAndNewlines() {
        val day = DayRecord(
            dateKey = "2026-11-26",
            steps = 1000,
            distanceMeters = 700.0,
            goalSteps = 8000,
            source = "phone, \"sensor\"\nbackup",
            formulaVersion = 1
        )

        val csv = Export.csv(listOf(day))

        assertTrue(csv.contains("\"phone, \"\"sensor\"\"\nbackup\""))
    }
}
