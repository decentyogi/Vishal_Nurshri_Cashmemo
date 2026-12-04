package com.vishalnursery.cashmemo.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class DateUtilsTest {

    @Test
    fun parseRejectsInvalidCalendarDatesAndBadFormats() {
        assertNull(DateUtils.parseDdMmYyyyEpochDay(""))
        assertNull(DateUtils.parseDdMmYyyyEpochDay("30/02/2026"))
        assertNull(DateUtils.parseDdMmYyyyEpochDay("31/04/2026"))
        assertNull(DateUtils.parseDdMmYyyyEpochDay("15/13/2026"))
        assertNull(DateUtils.parseDdMmYyyyEpochDay("2026-11-26"))
        assertNull(DateUtils.parseDdMmYyyyEpochDay("15/11/26"))
    }

    @Test
    fun sortKeyOrdersChronologicallyAcrossMonthsAndYears() {
        val dates = listOf("05/01/2027", "28/11/2026", "01/12/2026", "", "15/11/2026")
        val sorted = dates.sortedBy { DateUtils.dateSortKey(it) }
        assertEquals(
            listOf("15/11/2026", "28/11/2026", "01/12/2026", "05/01/2027", ""),
            sorted
        )
    }

    @Test
    fun overdueTodayAndTomorrowClassificationAreExact() {
        val today = DateUtils.parseDdMmYyyyEpochDay("26/11/2026")!!
        assertTrue(DateUtils.isOverdue("25/11/2026", today))
        assertTrue(DateUtils.isOverdue("31/12/2025", today))
        assertFalse(DateUtils.isOverdue("26/11/2026", today))
        assertFalse(DateUtils.isOverdue("27/11/2026", today))
        assertFalse(DateUtils.isOverdue("invalid", today))

        assertTrue(DateUtils.isToday("26/11/2026", today))
        assertFalse(DateUtils.isToday("27/11/2026", today))

        assertTrue(DateUtils.isTomorrow("27/11/2026", today))
        assertFalse(DateUtils.isTomorrow("26/11/2026", today))
    }

    @Test
    fun roundTripUtcMillisPreservesDdMmYyyy() {
        val millis = DateUtils.parseDdMmYyyyUtcMillis("09/03/2026")!!
        assertEquals("09/03/2026", DateUtils.formatUtcMillisDdMmYyyy(millis))
    }

    @Test
    fun fastParserAndFormatterMatchLegacySimpleDateFormatExhaustively() {
        fun legacyParse(text: String): Long? {
            val clean = text.trim()
            if (clean.isEmpty()) return null
            val parts = clean.split('/')
            if (parts.size != 3) return null
            val year = parts[2].toIntOrNull() ?: return null
            if (parts[2].length != 4 || year !in 1970..2100) return null
            return runCatching {
                SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(clean)?.time
            }.getOrNull()
        }

        fun legacyFormat(millis: Long): String =
            SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date(millis))

        val candidates = mutableListOf(
            "",
            "   ",
            "01/01/1970",
            "31/12/1969",
            "31/12/2100",
            "01/01/2101",
            "29/02/2000",
            "29/02/2024",
            "29/02/2026",
            "28/02/2100",
            "29/02/2100",
            "9/3/2026",
            " 09/03/2026 ",
            "009/03/2026",
            "00/03/2026",
            "32/01/2026",
            "01/00/2026",
            "01/13/2026",
            "09 /03/2026",
            "-1/03/2026",
            "+1/03/2026",
            "01/03/2026/1",
            "01/03/26",
            "09/03/२०२६",
            "invalid"
        )
        for (year in listOf(1970, 2000, 2024, 2026, 2100)) {
            for (month in 1..12) {
                for (day in listOf(1, 15, 28, 29, 30, 31)) {
                    candidates += String.format(Locale.US, "%02d/%02d/%04d", day, month, year)
                }
            }
        }

        for (input in candidates) {
            val expected = legacyParse(input)
            val actual = DateUtils.parseDdMmYyyyUtcMillis(input)
            assertEquals("Mismatch parsing '$input'", expected, actual)
            if (actual != null) {
                assertEquals("Mismatch formatting '$input'", legacyFormat(actual), DateUtils.formatUtcMillisDdMmYyyy(actual))
                assertEquals(Math.floorDiv(actual, 86_400_000L), DateUtils.parseDdMmYyyyEpochDay(input))
            } else {
                assertNull(DateUtils.parseDdMmYyyyEpochDay(input))
            }
        }

        // Negative & boundary millis formatting
        for (ms in listOf(-86_400_000L, -1000L, 0L, 43_200_000L, 1_773_014_400_000L, 4_133_894_400_000L)) {
            assertEquals("Format mismatch at ms=$ms", legacyFormat(ms), DateUtils.formatUtcMillisDdMmYyyy(ms))
        }
    }
}
