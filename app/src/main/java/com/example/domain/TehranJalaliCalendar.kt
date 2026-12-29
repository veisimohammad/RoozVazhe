package com.example.domain

import java.util.Calendar
import java.util.TimeZone

/**
 * Primary calendar and timezone utility.
 * Always anchors learning days to Asia/Tehran regardless of device timezone settings.
 * Stores timestamps as UTC epoch milliseconds and formats dates in Jalali (Solar Hijri)
 * with week starting on Saturday (شنبه).
 */
object TehranJalaliCalendar {
    const val TEHRAN_TIMEZONE_ID = "Asia/Tehran"
    val TEHRAN_TZ: TimeZone = TimeZone.getTimeZone(TEHRAN_TIMEZONE_ID)
    private const val MILLIS_PER_DAY = 86_400_000L

    data class JalaliDate(val year: Int, val month: Int, val day: Int) {
        val monthNameFa: String get() = JALALI_MONTHS.getOrElse(month - 1) { "" }

        fun formatFa(includeYear: Boolean = true): String {
            val d = day.toString().toPersianDigits()
            val y = year.toString().toPersianDigits()
            return if (includeYear) "$d $monthNameFa $y" else "$d $monthNameFa"
        }

        fun formatNumericFa(): String {
            val y = year.toString().toPersianDigits()
            val m = month.toString().padStart(2, '0').toPersianDigits()
            val d = day.toString().padStart(2, '0').toPersianDigits()
            return "$y/$m/$d"
        }
    }

    val JALALI_MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    // Week starts on Saturday
    val WEEKDAYS_SATURDAY_FIRST = listOf(
        "شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه"
    )

    /**
     * Converts a UTC epoch millisecond timestamp into the Asia/Tehran local learning epoch day.
     * Changing the phone timezone never changes this result for a given UTC instant.
     */
    fun tehranEpochDay(utcMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance(TEHRAN_TZ).apply {
            timeInMillis = utcMillis
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val utcDayAnchor = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, day)
        }.timeInMillis
        return utcDayAnchor / MILLIS_PER_DAY
    }

    /**
     * Returns UTC epoch millis for a given Tehran minute-of-day on (today + dayOffset) in Asia/Tehran.
     */
    fun tehranUtcMillis(
        baseUtcMillis: Long,
        dayOffset: Int,
        hourOfDay: Int,
        minute: Int,
        second: Int = 0
    ): Long {
        return Calendar.getInstance(TEHRAN_TZ).apply {
            timeInMillis = baseUtcMillis
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, second.coerceIn(0, 59))
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun tehranMinuteOfDay(utcMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance(TEHRAN_TZ).apply { timeInMillis = utcMillis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /**
     * Returns Saturday=0 .. Friday=6 in Asia/Tehran.
     */
    fun tehranWeekdayIndexSaturdayFirst(utcMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance(TEHRAN_TZ).apply { timeInMillis = utcMillis }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> 0
            Calendar.SUNDAY -> 1
            Calendar.MONDAY -> 2
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 4
            Calendar.THURSDAY -> 5
            Calendar.FRIDAY -> 6
            else -> 0
        }
    }

    fun jalaliFromUtcMillis(utcMillis: Long = System.currentTimeMillis()): JalaliDate {
        val cal = Calendar.getInstance(TEHRAN_TZ).apply { timeInMillis = utcMillis }
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)
        return gregorianToJalali(gy, gm, gd)
    }

    fun jalaliFromTehranEpochDay(epochDay: Long): JalaliDate {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * MILLIS_PER_DAY
        }
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun fullPersianDate(utcMillis: Long = System.currentTimeMillis()): String {
        val dayName = WEEKDAYS_SATURDAY_FIRST[tehranWeekdayIndexSaturdayFirst(utcMillis)]
        return "$dayName ${jalaliFromUtcMillis(utcMillis).formatFa()}"
    }

    /**
     * Exact astronomical/arithmetic Gregorian -> Jalali conversion (Borkowski / Kazemi algorithm).
     */
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var gy2 = if (gm > 2) gy + 1 else gy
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
        val jm = if (days < 186) 1 + (days / 31) else 7 + ((days - 186) / 30)
        val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
        return JalaliDate(jy, jm, jd)
    }

    fun formatMinutesFa(totalMinutes: Int): String {
        val h = (totalMinutes / 60).coerceIn(0, 23)
        val m = (totalMinutes % 60).coerceIn(0, 59)
        return String.format(java.util.Locale.ROOT, "%02d:%02d", h, m).toPersianDigits()
    }

    fun formatRelativeTimeFa(epochMillis: Long): String {
        val cal = Calendar.getInstance(TEHRAN_TZ).apply { timeInMillis = epochMillis }
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        val dateStr = jalaliFromUtcMillis(epochMillis).formatFa(includeYear = false)
        val timeStr = String.format(java.util.Locale.ROOT, "%02d:%02d", h, m).toPersianDigits()
        return "$dateStr ساعت $timeStr"
    }
}

fun String.toPersianDigits(): String {
    val sb = StringBuilder(length)
    for (ch in this) {
        when (ch) {
            in '0'..'9' -> sb.append(('۰'.code + (ch - '0')).toChar())
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

fun Int.toFa(): String = this.toString().toPersianDigits()
fun Long.toFa(): String = this.toString().toPersianDigits()
