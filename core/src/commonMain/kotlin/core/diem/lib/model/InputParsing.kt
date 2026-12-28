package core.diem.lib.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus

/**
 * Forgiving, assistive parsers for user-entered dates, times, durations, scaled decimals, and URLs.
 * Designed to eliminate friction: common shorthand formats are normalized silently rather than rejected.
 */
object InputParsing {

    /**
     * Parses forgiving date strings into a [LocalDate], relative to [today].
     * Supports:
     * - Keywords: "today", "tod", "tomorrow", "tmr", "tom", "yesterday", "yest"
     * - Relative offsets: "+3d", "+2w", "-1d"
     * - Weekday names: "mon", "monday", "tue", ..., "sun" (next occurrence on or after tomorrow, or today if same)
     * - ISO & delimited: "2026-12-28", "2026/12/28", "2026.12.28", "2026-1-5"
     * - Compact 8-digit: "20261228"
     * - US/EU slash or dash: "12/28/2026", "28/12/2026", "12/28" (current year)
     */
    fun parseForgivingDate(raw: String, today: LocalDate): LocalDate? {
        val cleaned = raw.trim().lowercase()
        if (cleaned.isEmpty()) return null

        when (cleaned) {
            "today", "tod", "now" -> return today
            "tomorrow", "tmr", "tom" -> return today.plus(1, DateTimeUnit.DAY)
            "yesterday", "yest" -> return today.plus(-1, DateTimeUnit.DAY)
            "next week" -> return today.plus(7, DateTimeUnit.DAY)
        }

        // Relative offset: +3d, +2w, -1d
        Regex("^([+-]?\\d+)\\s*([dwm])$").matchEntire(cleaned)?.let { m ->
            val amount = m.groupValues[1].toIntOrNull() ?: return null
            return when (m.groupValues[2]) {
                "d" -> runCatching { today.plus(amount, DateTimeUnit.DAY) }.getOrNull()
                "w" -> runCatching { today.plus(amount, DateTimeUnit.WEEK) }.getOrNull()
                "m" -> runCatching { today.plus(amount, DateTimeUnit.MONTH) }.getOrNull()
                else -> null
            }
        }

        // Weekday names
        val targetDow = when (cleaned) {
            "mon", "monday" -> DayOfWeek.MONDAY
            "tue", "tues", "tuesday" -> DayOfWeek.TUESDAY
            "wed", "wednesday" -> DayOfWeek.WEDNESDAY
            "thu", "thur", "thurs", "thursday" -> DayOfWeek.THURSDAY
            "fri", "friday" -> DayOfWeek.FRIDAY
            "sat", "saturday" -> DayOfWeek.SATURDAY
            "sun", "sunday" -> DayOfWeek.SUNDAY
            else -> null
        }
        if (targetDow != null) {
            var delta = targetDow.ordinal - today.dayOfWeek.ordinal
            if (delta < 0) delta += 7
            return today.plus(delta, DateTimeUnit.DAY)
        }

        // Compact YYYYMMDD
        Regex("^(\\d{4})(\\d{2})(\\d{2})$").matchEntire(cleaned)?.let { m ->
            return safeLocalDate(
                m.groupValues[1].toInt(),
                m.groupValues[2].toInt(),
                m.groupValues[3].toInt(),
            )
        }

        // Delimited YYYY-M-D (with -, /, .)
        Regex("^(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})$").matchEntire(cleaned)?.let { m ->
            return safeLocalDate(
                m.groupValues[1].toInt(),
                m.groupValues[2].toInt(),
                m.groupValues[3].toInt(),
            )
        }

        // Delimited M/D/YYYY or D/M/YYYY (disambiguate when one side > 12; default to M/D/YYYY)
        Regex("^(\\d{1,2})[-/.](\\d{1,2})[-/.](\\d{4})$").matchEntire(cleaned)?.let { m ->
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            val y = m.groupValues[3].toInt()
            return if (a > 12 && b <= 12) safeLocalDate(y, b, a) else safeLocalDate(y, a, b)
        }

        // Short M/D (current year)
        Regex("^(\\d{1,2})[-/.](\\d{1,2})$").matchEntire(cleaned)?.let { m ->
            val a = m.groupValues[1].toInt()
            val b = m.groupValues[2].toInt()
            return if (a > 12 && b <= 12) {
                safeLocalDate(today.year, b, a)
            } else {
                safeLocalDate(today.year, a, b)
            }
        }

        return runCatching { LocalDate.parse(cleaned) }.getOrNull()
    }

    /**
     * Parses forgiving time strings into a [LocalTime].
     * Supports: "9", "09", "930", "1430", "9:30", "09:30", "2pm", "2:30 pm", "12am", "12pm", "noon", "midnight".
     */
    fun parseForgivingTime(raw: String): LocalTime? {
        val cleaned = raw.trim().lowercase()
        if (cleaned.isEmpty()) return null
        if (cleaned == "noon") return LocalTime(12, 0)
        if (cleaned == "midnight") return LocalTime(0, 0)

        // With optional am/pm
        Regex("^(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?$").matchEntire(cleaned)?.let { m ->
            var hour = m.groupValues[1].toIntOrNull() ?: return null
            val min = m.groupValues[2].ifEmpty { "0" }.toIntOrNull() ?: return null
            val mer = m.groupValues[3]
            if (min !in 0..59) return null
            if (mer.isNotEmpty()) {
                if (hour !in 1..12) return null
                hour = when (mer) {
                    "am" -> if (hour == 12) 0 else hour
                    "pm" -> if (hour == 12) 12 else hour + 12
                    else -> hour
                }
            }
            return if (hour in 0..23) LocalTime(hour, min) else null
        }

        // Compact 3- or 4-digit HHmm / Hmm (e.g. "930" -> 09:30, "1430" -> 14:30)
        Regex("^(\\d{3,4})$").matchEntire(cleaned)?.let { m ->
            val digits = m.groupValues[1]
            val hour = digits.dropLast(2).toIntOrNull() ?: return null
            val min = digits.takeLast(2).toIntOrNull() ?: return null
            if (hour in 0..23 && min in 0..59) return LocalTime(hour, min)
        }

        return runCatching { LocalTime.parse(cleaned) }.getOrNull()
    }

    /**
     * Parses forgiving duration strings into total minutes.
     * Supports: "90", "90m", "45 min", "1.5h", "2h", "2h30m", "1h 15m", "1:30".
     */
    fun parseForgivingDurationMinutes(raw: String): Long? {
        val cleaned = raw.trim().lowercase()
        if (cleaned.isEmpty()) return null

        // Plain integer minutes
        cleaned.toLongOrNull()?.let { return it.takeIf { v -> v > 0 } }

        // H:MM format
        Regex("^(\\d+):(\\d{1,2})$").matchEntire(cleaned)?.let { m ->
            val h = m.groupValues[1].toLongOrNull() ?: return null
            val min = m.groupValues[2].toLongOrNull() ?: return null
            val total = h * 60 + min
            return total.takeIf { it > 0 }
        }

        // Combined Xh Ym (also decimal hours like 1.5h)
        Regex("^(?:(\\d+(?:\\.\\d+)?)\\s*h(?:ours?|rs?)?)?\\s*(?:(\\d+)\\s*m(?:in(?:utes?|s)?)?)?$")
            .matchEntire(cleaned)
            ?.let { m ->
                val hPart = m.groupValues[1]
                val mPart = m.groupValues[2]
                if (hPart.isEmpty() && mPart.isEmpty()) return null
                val hoursMins = if (hPart.isNotEmpty()) {
                    ((hPart.toDoubleOrNull() ?: return null) * 60.0).toLong()
                } else 0L
                val mins = if (mPart.isNotEmpty()) mPart.toLongOrNull() ?: return null else 0L
                val total = hoursMins + mins
                return total.takeIf { it > 0 }
            }

        return null
    }

    /**
     * Parses a decimal number into a scaled Long (e.g. "12.50" with decimals = 2 -> 1250).
     * Ignores common formatting characters like commas, spaces, and leading currency symbols.
     */
    fun parseScaledNumber(raw: String, decimals: Int): Long? {
        val cleaned = raw.trim()
            .replace(",", "")
            .replace(" ", "")
            .removePrefix("$")
            .removePrefix("€")
            .removePrefix("£")
        if (cleaned.isEmpty()) return null
        val d = cleaned.toDoubleOrNull() ?: return null
        if (decimals <= 0) return d.toLong()
        var factor = 1.0
        repeat(decimals) { factor *= 10.0 }
        return kotlin.math.round(d * factor).toLong()
    }

    /**
     * Normalizes a user-typed URL by trimming whitespace and prepending "https://" when no scheme is present.
     */
    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("mailto:", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun formatTime24(time: LocalTime): String =
        "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"

    fun formatDurationShort(totalMinutes: Long): String {
        if (totalMinutes <= 0) return "0m"
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun isFieldValueMissing(value: FieldValue?): Boolean = when (value) {
        null -> true
        is FieldValue.Text -> value.value.isBlank()
        is FieldValue.SingleOption -> value.optionId.isNullOrBlank()
        is FieldValue.MultiOption -> value.optionIds.isEmpty()
        is FieldValue.Files -> value.attachmentIds.isEmpty()
        is FieldValue.Number, is FieldValue.Bool, is FieldValue.Date -> false
    }

    private fun safeLocalDate(year: Int, month: Int, day: Int): LocalDate? =
        runCatching { LocalDate(year, month, day) }.getOrNull()
}
