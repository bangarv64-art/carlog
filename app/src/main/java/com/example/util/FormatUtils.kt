package com.example.util

import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

object FormatUtils {
    private val indianLocale = Locale("en", "IN")
    private val monthNames = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    private val shortMonthNames = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return formatIsoDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun defaultDateForMonth(year: Int, month: Int): String {
        val cal = Calendar.getInstance()
        val curY = cal.get(Calendar.YEAR)
        val curM = cal.get(Calendar.MONTH) + 1
        return if (curY == year && curM == month) {
            todayIso()
        } else {
            formatIsoDate(year, month, 1)
        }
    }

    fun formatIsoDate(year: Int, month: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun isoDateToMillis(dateIso: String): Long {
        val parts = dateIso.split("-")
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.clear()
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull() ?: 2026
            val m = (parts[1].toIntOrNull() ?: 1) - 1
            val d = parts[2].toIntOrNull() ?: 1
            cal.set(y, m, d, 0, 0, 0)
        }
        return cal.timeInMillis
    }

    fun millisToIsoDate(millis: Long): String {
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = millis
        return formatIsoDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatMonthYear(year: Int, month: Int): String {
        val idx = (month - 1).coerceIn(0, 11)
        return "${monthNames[idx]} $year"
    }

    fun monthName(month: Int): String = monthNames[(month - 1).coerceIn(0, 11)]

    fun shortMonthName(month: Int): String = shortMonthNames[(month - 1).coerceIn(0, 11)]

    fun formatDateCorporate(dateIso: String): String {
        val parts = dateIso.split("-")
        if (parts.size != 3) return dateIso
        return "${parts[2]}/${parts[1]}/${parts[0].takeLast(2)}"
    }

    const val STANDARD_DUTY_HOURS = 12.0

    fun formatDateFull(dateIso: String): String {
        val parts = dateIso.split("-")
        if (parts.size != 3) return dateIso
        val m = (parts[1].toIntOrNull() ?: 1).coerceIn(1, 12)
        return "${parts[2]} ${shortMonthNames[m - 1]} ${parts[0]}"
    }

    fun formatDayShortMonth(dateIso: String): String {
        val parts = dateIso.split("-")
        if (parts.size != 3) return dateIso
        val m = (parts[1].toIntOrNull() ?: 1).coerceIn(1, 12)
        val d = parts[2].toIntOrNull() ?: return dateIso
        return "$d ${shortMonthNames[m - 1]}"
    }

    fun formatPageDateRange(dateIsos: List<String>, fallback: String = "-"): String {
        val distinctSorted = dateIsos.filter { it.isNotBlank() }.distinct().sorted()
        if (distinctSorted.isEmpty()) return fallback
        val first = formatDayShortMonth(distinctSorted.first())
        val last = formatDayShortMonth(distinctSorted.last())
        return if (distinctSorted.size == 1 || first == last) first else "$first to $last"
    }

    fun isSunday(dateIso: String): Boolean {
        val parts = dateIso.split("-")
        if (parts.size != 3) return false
        val y = parts[0].toIntOrNull() ?: return false
        val m = (parts[1].toIntOrNull() ?: return false) - 1
        val d = parts[2].toIntOrNull() ?: return false
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(y, m, d)
        return cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    }

    fun countWorkingAndSundayDays(dateIsos: List<String>): Pair<Int, Int> {
        val distinct = dateIsos.filter { it.isNotBlank() }.distinct()
        val sundays = distinct.count { isSunday(it) }
        val regular = distinct.size - sundays
        return regular to sundays
    }

    fun parseTimeMinutes(time24: String): Int? {
        val parts = time24.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatTime12Hr(time24: String): String {
        val mins = parseTimeMinutes(time24) ?: return time24
        val h24 = mins / 60
        val m = mins % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
    }

    fun calculateDutyAndExtra(
        startingTime: String,
        closingTime: String,
        standardDutyHours: Double = 12.0
    ): Pair<Int, Double> {
        val start = parseTimeMinutes(startingTime) ?: return 0 to 0.0
        val end = parseTimeMinutes(closingTime) ?: return 0 to 0.0
        val durationMinutes = if (end >= start) {
            end - start
        } else {
            (24 * 60 - start) + end
        }
        val stdMinutes = (standardDutyHours * 60.0).roundToInt()
        val extraMinutes = max(0, durationMinutes - stdMinutes)
        val extraHrs = ((extraMinutes / 60.0) * 100.0).roundToInt() / 100.0
        return durationMinutes to extraHrs
    }

    fun formatDuration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (m == 0) "${h}h" else "${h}h ${m}m"
    }

    fun formatExtraHours(hours: Double): String {
        if (hours <= 0.0) return "0"
        return "${formatExtraHoursDecimal(hours)}h"
    }

    fun formatExtraHoursDecimal(hours: Double): String {
        val df = DecimalFormat("0.##")
        return df.format(hours)
    }

    fun formatKm(km: Double): String {
        val isWhole = abs(km - km.roundToInt()) < 0.001
        return if (isWhole) {
            NumberFormat.getIntegerInstance(indianLocale).format(km.roundToInt())
        } else {
            val nf = NumberFormat.getNumberInstance(indianLocale)
            nf.minimumFractionDigits = 0
            nf.maximumFractionDigits = 1
            nf.format(km)
        }
    }

    fun formatKmPlain(km: Double): String {
        val isWhole = abs(km - km.roundToInt()) < 0.001
        return if (isWhole) km.roundToInt().toString() else DecimalFormat("0.#").format(km)
    }

    fun formatRupees(amount: Double, includeSymbol: Boolean = true): String {
        val absVal = abs(amount)
        val isWhole = abs(absVal - absVal.roundToInt()) < 0.005
        val nf = NumberFormat.getNumberInstance(indianLocale).apply {
            minimumFractionDigits = if (isWhole) 0 else 2
            maximumFractionDigits = 2
        }
        val sign = if (amount < -0.004) "-" else ""
        val symbol = if (includeSymbol) "₹" else ""
        return "$sign$symbol${nf.format(absVal)}"
    }

    fun safeFileSlug(raw: String): String {
        return raw.trim()
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "Vehicle" }
    }
}
