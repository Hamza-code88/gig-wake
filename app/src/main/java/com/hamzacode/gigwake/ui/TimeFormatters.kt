package com.hamzacode.gigwake.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatters {

    fun formatMinutesOfDay(minutesOfDay: Int): String {
        val normalized = ((minutesOfDay % 1440) + 1440) % 1440
        val hour24 = normalized / 60
        val minute = normalized % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
    }

    fun formatTimestamp(millis: Long): String {
        val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatClockOnly(millis: Long): String {
        val sdf = SimpleDateFormat("h:mm", Locale.US)
        return sdf.format(Date(millis))
    }
}
