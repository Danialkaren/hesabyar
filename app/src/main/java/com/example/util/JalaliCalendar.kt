package com.example.util

import java.util.Calendar
import java.util.Locale

/**
 * Pure, dependency-free Gregorian <-> Jalali (Shamsi / Iranian) calendar utility.
 * Uses the standard Borkowski / jalaali-js arithmetic algorithm valid across centuries.
 */
data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year - other.year
        if (month != other.month) return month - other.month
        return day - other.day
    }

    /** ASCII key matching Firestore rules regex `^[0-9]{4}/[0-9]{2}/[0-9]{2}$`. */
    fun toAsciiSlash(): String =
        String.format(Locale.US, "%04d/%02d/%02d", year, month, day)

    /** ASCII month key matching Firestore rules regex `^[0-9]{4}-[0-9]{2}$`. */
    fun toAsciiMonthKey(): String =
        String.format(Locale.US, "%04d-%02d", year, month)

    /** Human-readable Persian date, e.g. `۱۵ آذر ۱۴۰۵`. */
    fun toPersianFull(): String =
        "${PersianFormat.toPersianDigits(day)} ${JalaliCalendar.monthName(month)} ${PersianFormat.toPersianDigits(year)}"

    /** Compact Persian date, e.g. `۱۴۰۵/۰۹/۱۵`. */
    fun toPersianSlash(): String =
        PersianFormat.toPersianDigits(toAsciiSlash())

    /** Month & year title, e.g. `آذر ۱۴۰۵`. */
    fun toPersianMonthYear(): String =
        "${JalaliCalendar.monthName(month)} ${PersianFormat.toPersianDigits(year)}"

    /** Day & month title, e.g. `۲۰ آذر`. */
    fun toPersianDayMonth(): String =
        "${PersianFormat.toPersianDigits(day)} ${JalaliCalendar.monthName(month)}"

    fun toGregorianDateKey(): String {
        val (gy, gm, gd) = JalaliCalendar.jalaliToGregorian(year, month, day)
        return String.format(Locale.US, "%04d-%02d-%02d", gy, gm, gd)
    }

    fun daysInThisMonth(): Int = JalaliCalendar.daysInJalaliMonth(year, month)
}

object JalaliCalendar {
    private val MONTH_NAMES = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    fun monthName(month: Int): String = MONTH_NAMES.getOrElse(month - 1) { "فروردین" }

    fun allMonthNames(): List<String> = MONTH_NAMES

    fun weekdayNamePersian(dateKey: String): String {
        val cal = parseDateKeyToCalendar(dateKey) ?: return ""
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> "شنبه"
            Calendar.SUNDAY -> "یک‌شنبه"
            Calendar.MONDAY -> "دوشنبه"
            Calendar.TUESDAY -> "سه‌شنبه"
            Calendar.WEDNESDAY -> "چهارشنبه"
            Calendar.THURSDAY -> "پنج‌شنبه"
            Calendar.FRIDAY -> "جمعه"
            else -> ""
        }
    }

    fun isJalaliLeapYear(jy: Int): Boolean {
        val (gy, gm, gd) = jalaliToGregorian(jy, 12, 30)
        val back = gregorianToJalali(gy, gm, gd)
        return back.year == jy && back.month == 12 && back.day == 30
    }

    fun daysInJalaliMonth(jy: Int, jm: Int): Int = when {
        jm <= 6 -> 31
        jm <= 11 -> 30
        isJalaliLeapYear(jy) -> 30
        else -> 29
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jyAdj = jy + 1595
        var days = -355668 + (365 * jyAdj) + ((jyAdj / 33) * 8) + (((jyAdj % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val isLeapG = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
        val salA = intArrayOf(0, 31, if (isLeapG) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 1
        while (gm <= 12 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    fun todayGregorianKey(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun todayJalali(): JalaliDate {
        val cal = Calendar.getInstance()
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentTimeText(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
    }

    fun dateKeyToJalali(dateKey: String): JalaliDate {
        val parts = dateKey.split("-")
        if (parts.size != 3) return todayJalali()
        val gy = parts[0].toIntOrNull() ?: return todayJalali()
        val gm = parts[1].toIntOrNull() ?: return todayJalali()
        val gd = parts[2].toIntOrNull() ?: return todayJalali()
        return gregorianToJalali(gy, gm, gd)
    }

    fun parseJalaliSlash(raw: String): JalaliDate? {
        val ascii = PersianFormat.toAsciiDigits(raw)
        val parts = ascii.split("/")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull()?.coerceIn(1, 12) ?: return null
        val maxD = daysInJalaliMonth(y, m)
        val d = parts[2].toIntOrNull()?.coerceIn(1, maxD) ?: return null
        return JalaliDate(y, m, d)
    }

    fun addDaysToDateKey(dateKey: String, deltaDays: Int): String {
        val cal = parseDateKeyToCalendar(dateKey) ?: Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun jalaliMonthRangeKeys(year: Int, month: Int): Pair<String, String> {
        val start = JalaliDate(year, month, 1).toGregorianDateKey()
        val end = JalaliDate(year, month, daysInJalaliMonth(year, month)).toGregorianDateKey()
        return start to end
    }

    /** Converts a JalaliDate to a continuous monotonic day index (zero timezone/DST drift). */
    fun toEpochDay(date: JalaliDate): Long {
        val jyAdj = date.year.toLong() + 1595L
        return -355668L + (365L * jyAdj) + ((jyAdj / 33L) * 8L) + (((jyAdj % 33L) + 3L) / 4L) +
            date.day.toLong() +
            if (date.month < 7) (date.month - 1L) * 31L else ((date.month - 7L) * 30L) + 186L
    }

    /** Exact signed number of days from [start] to [end] (0 when same day). */
    fun daysBetween(start: JalaliDate, end: JalaliDate): Int =
        (toEpochDay(end) - toEpochDay(start)).toInt()

    /** Inclusive day count from [start] through [end] (1 when same day). */
    fun daysBetweenInclusive(start: JalaliDate, end: JalaliDate): Int =
        daysBetween(start, end) + 1

    fun addDaysToJalali(date: JalaliDate, deltaDays: Int): JalaliDate {
        val nextKey = addDaysToDateKey(date.toGregorianDateKey(), deltaDays)
        return dateKeyToJalali(nextKey)
    }

    fun epochMillisToJalali(epochMillis: Long): JalaliDate {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun previousJalaliMonth(year: Int, month: Int): Pair<Int, Int> =
        if (month == 1) (year - 1) to 12 else year to (month - 1)

    fun nextJalaliMonth(year: Int, month: Int): Pair<Int, Int> =
        if (month == 12) (year + 1) to 1 else year to (month + 1)

    fun parseDateKeyToCalendar(dateKey: String): Calendar? {
        val parts = dateKey.split("-")
        if (parts.size != 3) return null
        val gy = parts[0].toIntOrNull() ?: return null
        val gm = parts[1].toIntOrNull() ?: return null
        val gd = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, gy)
            set(Calendar.MONTH, gm - 1)
            set(Calendar.DAY_OF_MONTH, gd)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    /** Formats a Jalali month key `1405-09` into `آذر ۱۴۰۵`. */
    fun formatMonthKeyPersian(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return PersianFormat.toPersianDigits(monthKey)
        val y = parts[0].toIntOrNull() ?: return PersianFormat.toPersianDigits(monthKey)
        val m = parts[1].toIntOrNull() ?: return PersianFormat.toPersianDigits(monthKey)
        return "${monthName(m)} ${PersianFormat.toPersianDigits(y)}"
    }

    fun epochMillisFor(dateKey: String, timeText: String): Long {
        val cal = parseDateKeyToCalendar(dateKey) ?: Calendar.getInstance()
        val tParts = timeText.split(":")
        val hour = tParts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: cal.get(Calendar.HOUR_OF_DAY)
        val minute = tParts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: cal.get(Calendar.MINUTE)
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, Calendar.getInstance().get(Calendar.SECOND))
        return cal.timeInMillis.coerceAtLeast(0L)
    }
}
