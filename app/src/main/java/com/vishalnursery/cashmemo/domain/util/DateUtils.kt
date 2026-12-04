package com.vishalnursery.cashmemo.domain.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure JVM date helpers for strict dd/MM/yyyy parsing, chronological sorting,
 * and timezone-safe DatePicker conversion.
 */
object DateUtils {
    private const val MILLIS_PER_DAY = 86_400_000L
    private const val GREGORIAN_CUTOVER_EPOCH_DAY = -141_427L // 1582-10-15 UTC
    private const val MAX_FAST_FORMAT_EPOCH_DAY = 2_932_897L // 10000-01-01 UTC exclusive

    private fun strictDdMmYyyyFormat(): SimpleDateFormat =
        SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }

    private fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    private fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> 0
    }

    private fun floorDiv(a: Long, b: Long): Long {
        val q = a / b
        return if ((a xor b) < 0L && q * b != a) q - 1L else q
    }

    /**
     * Proleptic Gregorian civil date to epoch day (days since 1970-01-01 UTC),
     * matching java.util.GregorianCalendar(UTC) identically for years >= 1583.
     */
    private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        val y = year - if (month <= 2) 1 else 0
        val era = if (y >= 0) y / 400 else (y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (month + if (month > 2) -3 else 9) + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146_097L + doe - 719_468L
    }

    private fun buildDdMmYyyy(day: Int, month: Int, year: Int): String {
        val chars = CharArray(10)
        chars[0] = ('0'.code + day / 10).toChar()
        chars[1] = ('0'.code + day % 10).toChar()
        chars[2] = '/'
        chars[3] = ('0'.code + month / 10).toChar()
        chars[4] = ('0'.code + month % 10).toChar()
        chars[5] = '/'
        chars[6] = ('0'.code + (year / 1000) % 10).toChar()
        chars[7] = ('0'.code + (year / 100) % 10).toChar()
        chars[8] = ('0'.code + (year / 10) % 10).toChar()
        chars[9] = ('0'.code + year % 10).toChar()
        return String(chars)
    }

    private fun formatEpochDayDdMmYyyy(epochDay: Long): String {
        val z = epochDay + 719_468L
        val era = floorDiv(z, 146_097L)
        val doe = z - era * 146_097L
        val yoe = (doe - doe / 1460L + doe / 36_524L - doe / 146_096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = (doy - (153L * mp + 2L) / 5L + 1L).toInt()
        val m = (mp + if (mp < 10L) 3L else -9L).toInt()
        val year = (y + if (m <= 2) 1 else 0).toInt()
        return buildDdMmYyyy(d, m, year)
    }

    private fun parseAsciiInt(text: String, start: Int, endExclusive: Int): Int {
        if (start >= endExclusive) return -1
        var value = 0
        for (i in start until endExclusive) {
            val ch = text[i]
            if (ch.code > 127) return -2 // Delegate non-ASCII strings to fallback parser
            if (ch < '0' || ch > '9') return -1
            val digit = ch.code - '0'.code
            if (value > (Int.MAX_VALUE - digit) / 10) return -3
            value = value * 10 + digit
        }
        return value
    }

    fun todayDdMmYyyy(): String {
        val local = Calendar.getInstance()
        val y = local.get(Calendar.YEAR)
        val m = local.get(Calendar.MONTH) + 1
        val d = local.get(Calendar.DAY_OF_MONTH)
        return if (y in 0..9999 && m in 1..12 && d in 1..31) {
            buildDdMmYyyy(d, m, y)
        } else {
            String.format(Locale.US, "%02d/%02d/%04d", d, m, y)
        }
    }

    fun todayEpochDay(): Long {
        val local = Calendar.getInstance()
        val y = local.get(Calendar.YEAR)
        val m = local.get(Calendar.MONTH) + 1
        val d = local.get(Calendar.DAY_OF_MONTH)
        return if (y >= 1583) {
            daysFromCivil(y, m, d)
        } else {
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(y, m - 1, d, 0, 0, 0)
            }
            floorDiv(utc.timeInMillis, MILLIS_PER_DAY)
        }
    }

    fun parseDdMmYyyyUtcMillis(text: String): Long? {
        return parseDdMmYyyyEpochDay(text)?.times(MILLIS_PER_DAY)
    }

    fun formatUtcMillisDdMmYyyy(millis: Long): String {
        val epochDay = floorDiv(millis, MILLIS_PER_DAY)
        if (epochDay in GREGORIAN_CUTOVER_EPOCH_DAY until MAX_FAST_FORMAT_EPOCH_DAY) {
            return formatEpochDayDdMmYyyy(epochDay)
        }
        return strictDdMmYyyyFormat().format(Date(millis))
    }

    fun parseDdMmYyyyEpochDay(text: String): Long? {
        var start = 0
        var end = text.length
        while (start < end && text[start] <= ' ') start++
        while (end > start && text[end - 1] <= ' ') end--
        if (start >= end) return null

        val slash1 = text.indexOf('/', startIndex = start)
        if (slash1 <= start || slash1 >= end) return null
        val slash2 = text.indexOf('/', startIndex = slash1 + 1)
        if (slash2 <= slash1 + 1 || slash2 >= end - 1) return null
        if (text.indexOf('/', startIndex = slash2 + 1) in 0 until end) return null

        if (end - (slash2 + 1) != 4) return null

        val year = parseAsciiInt(text, slash2 + 1, end)
        val day = parseAsciiInt(text, start, slash1)
        val month = parseAsciiInt(text, slash1 + 1, slash2)

        if (year == -2 || day == -2 || month == -2) {
            // Rare non-ASCII digit fallback matching legacy SimpleDateFormat behavior exactly
            val clean = text.substring(start, end)
            val yearFallback = text.substring(slash2 + 1, end).toIntOrNull() ?: return null
            if (yearFallback !in 1970..2100) return null
            val millis = runCatching { strictDdMmYyyyFormat().parse(clean)?.time }.getOrNull() ?: return null
            return floorDiv(millis, MILLIS_PER_DAY)
        }

        if (year !in 1970..2100) return null
        if (month !in 1..12) return null
        val maxDay = daysInMonth(year, month)
        if (day !in 1..maxDay) return null
        return daysFromCivil(year, month, day)
    }

    fun dateSortKey(ddMmYyyy: String): Long {
        return parseDdMmYyyyEpochDay(ddMmYyyy) ?: Long.MAX_VALUE
    }

    fun isOverdue(ddMmYyyy: String, referenceEpochDay: Long = todayEpochDay()): Boolean {
        val day = parseDdMmYyyyEpochDay(ddMmYyyy) ?: return false
        return day < referenceEpochDay
    }

    fun isToday(ddMmYyyy: String, referenceEpochDay: Long = todayEpochDay()): Boolean {
        val day = parseDdMmYyyyEpochDay(ddMmYyyy) ?: return false
        return day == referenceEpochDay
    }

    fun isTomorrow(ddMmYyyy: String, referenceEpochDay: Long = todayEpochDay()): Boolean {
        val day = parseDdMmYyyyEpochDay(ddMmYyyy) ?: return false
        return day == referenceEpochDay + 1L
    }
}
