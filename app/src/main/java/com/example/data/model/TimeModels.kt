package com.example.data.model

import java.util.Calendar
import java.util.Locale

/**
 * Utility for day-of-week handling compatible with minSdk 24 using java.util.Calendar constants:
 * SUNDAY = 1, MONDAY = 2, TUESDAY = 3, WEDNESDAY = 4, THURSDAY = 5, FRIDAY = 6, SATURDAY = 7.
 */
object DayOfWeekUtil {
    val ALL_DAYS: List<Int> = listOf(
        Calendar.SUNDAY,
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
        Calendar.SATURDAY
    )

    val MON_TO_SAT: List<Int> = listOf(
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
        Calendar.SATURDAY
    )

    val EXCEPT_TUESDAY: List<Int> = listOf(
        Calendar.SUNDAY,
        Calendar.MONDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
        Calendar.SATURDAY
    )

    val EXCEPT_FRIDAY: List<Int> = listOf(
        Calendar.SUNDAY,
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.SATURDAY
    )

    val EXCEPT_MONDAY: List<Int> = listOf(
        Calendar.SUNDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
        Calendar.SATURDAY
    )

    fun shortName(calendarDay: Int): String = when (calendarDay) {
        Calendar.SUNDAY -> "Dom"
        Calendar.MONDAY -> "Lun"
        Calendar.TUESDAY -> "Mar"
        Calendar.WEDNESDAY -> "Mié"
        Calendar.THURSDAY -> "Jue"
        Calendar.FRIDAY -> "Vie"
        Calendar.SATURDAY -> "Sáb"
        else -> "?"
    }

    fun fullName(calendarDay: Int): String = when (calendarDay) {
        Calendar.SUNDAY -> "Domingo"
        Calendar.MONDAY -> "Lunes"
        Calendar.TUESDAY -> "Martes"
        Calendar.WEDNESDAY -> "Miércoles"
        Calendar.THURSDAY -> "Jueves"
        Calendar.FRIDAY -> "Viernes"
        Calendar.SATURDAY -> "Sábado"
        else -> "Día"
    }

    fun todayCalendarDay(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        return cal.get(Calendar.DAY_OF_WEEK)
    }

    fun nextCalendarDay(calendarDay: Int): Int {
        return if (calendarDay == Calendar.SATURDAY) Calendar.SUNDAY else calendarDay + 1
    }

    /**
     * Computes Hora_Alerta = Hora_Cierre - 2 minutes.
     */
    fun computeAlertTime(closeHour: Int, closeMinute: Int, leadMinutes: Int = 2): Pair<Int, Int> {
        val totalCloseMinutes = closeHour * 60 + closeMinute
        val totalAlertMinutes = ((totalCloseMinutes - leadMinutes) + 24 * 60) % (24 * 60)
        return (totalAlertMinutes / 60) to (totalAlertMinutes % 60)
    }

    fun format24h(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour, minute)

    fun format12h(hour: Int, minute: Int): String {
        val suffix = if (hour >= 12) "PM" else "AM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format(Locale.US, "%d:%02d %s", displayHour, minute, suffix)
    }

    fun formatCountdown(remainingMillis: Long): String {
        val clamped = remainingMillis.coerceAtLeast(0L)
        val totalSeconds = (clamped + 999L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatTwoMinuteCountdown(remainingMillis: Long): String {
        val clamped = remainingMillis.coerceAtLeast(0L)
        val totalSeconds = clamped / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
