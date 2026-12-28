package core.diem.lib

import core.diem.lib.model.CustomFieldDefinition
import core.diem.lib.model.FieldType
import core.diem.lib.model.FieldValue
import core.diem.lib.model.InputParsing
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InputParsingTest {

    private val today = LocalDate(2026, 12, 28) // Monday

    @Test
    fun parsesForgivingDates() {
        assertEquals(today, InputParsing.parseForgivingDate("today", today))
        assertEquals(LocalDate(2026, 12, 29), InputParsing.parseForgivingDate("tmr", today))
        assertEquals(LocalDate(2026, 12, 27), InputParsing.parseForgivingDate("yesterday", today))
        assertEquals(LocalDate(2026, 12, 31), InputParsing.parseForgivingDate("+3d", today))
        assertEquals(LocalDate(2027, 1, 11), InputParsing.parseForgivingDate("+2w", today))
        assertEquals(LocalDate(2027, 1, 1), InputParsing.parseForgivingDate("fri", today))
        assertEquals(LocalDate(2026, 12, 28), InputParsing.parseForgivingDate("20261228", today))
        assertEquals(LocalDate(2026, 12, 28), InputParsing.parseForgivingDate("2026/12/28", today))
        assertEquals(LocalDate(2026, 12, 28), InputParsing.parseForgivingDate("12/28/2026", today))
        assertEquals(LocalDate(2026, 12, 28), InputParsing.parseForgivingDate("28/12/2026", today))
        assertEquals(LocalDate(2026, 12, 28), InputParsing.parseForgivingDate("12/28", today))
        assertNull(InputParsing.parseForgivingDate("not-a-date", today))
    }

    @Test
    fun parsesForgivingTimes() {
        assertEquals(LocalTime(9, 0), InputParsing.parseForgivingTime("9"))
        assertEquals(LocalTime(9, 30), InputParsing.parseForgivingTime("930"))
        assertEquals(LocalTime(14, 30), InputParsing.parseForgivingTime("1430"))
        assertEquals(LocalTime(14, 30), InputParsing.parseForgivingTime("2:30pm"))
        assertEquals(LocalTime(14, 0), InputParsing.parseForgivingTime("2 pm"))
        assertEquals(LocalTime(0, 0), InputParsing.parseForgivingTime("12am"))
        assertEquals(LocalTime(12, 0), InputParsing.parseForgivingTime("noon"))
        assertNull(InputParsing.parseForgivingTime("25:99"))
    }

    @Test
    fun parsesForgivingDurations() {
        assertEquals(90L, InputParsing.parseForgivingDurationMinutes("90"))
        assertEquals(45L, InputParsing.parseForgivingDurationMinutes("45 min"))
        assertEquals(90L, InputParsing.parseForgivingDurationMinutes("1.5h"))
        assertEquals(150L, InputParsing.parseForgivingDurationMinutes("2h30m"))
        assertEquals(75L, InputParsing.parseForgivingDurationMinutes("1h 15m"))
        assertEquals(90L, InputParsing.parseForgivingDurationMinutes("1:30"))
        assertNull(InputParsing.parseForgivingDurationMinutes("0m"))
    }

    @Test
    fun parsesScaledNumbersAndNormalizesUrls() {
        assertEquals(1250L, InputParsing.parseScaledNumber("$1,250", 0))
        assertEquals(1250L, InputParsing.parseScaledNumber("$12.50", 2))
        assertEquals(1250L, InputParsing.parseScaledNumber("12.5", 2))
        assertEquals("https://example.com", InputParsing.normalizeUrl("example.com"))
        assertEquals("http://localhost:8080", InputParsing.normalizeUrl("http://localhost:8080"))
        assertEquals("", InputParsing.normalizeUrl("   "))
    }

    @Test
    fun customFieldDefaultsOptionalAndDetectsMissingValues() {
        val field = CustomFieldDefinition(
            id = "f1",
            workspaceId = "ws1",
            name = "Client",
            type = FieldType.TEXT,
        )
        assertFalse(field.required)
        assertTrue(InputParsing.isFieldValueMissing(null))
        assertTrue(InputParsing.isFieldValueMissing(FieldValue.Text("   ")))
        assertFalse(InputParsing.isFieldValueMissing(FieldValue.Text("Acme")))
        assertTrue(InputParsing.isFieldValueMissing(FieldValue.SingleOption(null)))
        assertTrue(InputParsing.isFieldValueMissing(FieldValue.MultiOption(emptySet())))
        assertTrue(InputParsing.isFieldValueMissing(FieldValue.Files(emptyList())))
        assertFalse(InputParsing.isFieldValueMissing(FieldValue.Number(0L)))
        assertFalse(InputParsing.isFieldValueMissing(FieldValue.Bool(false)))
    }
}
