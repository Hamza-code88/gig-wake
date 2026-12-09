package com.hamzacode.gigwake.logic

import com.hamzacode.gigwake.data.FilterDecision
import com.hamzacode.gigwake.data.GigWakeSettings

data class FilterResult(
    val decision: FilterDecision,
    val reason: String
)

object NotificationFilterEngine {

    fun isWithinArmedHours(
        nowMinutes: Int,
        alwaysArmed: Boolean,
        startMinutes: Int,
        endMinutes: Int
    ): Boolean {
        if (alwaysArmed) return true
        val current = ((nowMinutes % 1440) + 1440) % 1440
        val start = ((startMinutes % 1440) + 1440) % 1440
        val end = ((endMinutes % 1440) + 1440) % 1440

        if (start == end) return true
        return if (start < end) {
            current in start until end
        } else {
            current >= start || current < end
        }
    }

    fun evaluate(
        packageName: String,
        title: String,
        text: String,
        subText: String,
        nowMinutes: Int,
        settings: GigWakeSettings,
        bypassPackageCheck: Boolean = false
    ): FilterResult {
        if (!bypassPackageCheck && packageName !in settings.watchedPackages) {
            return FilterResult(
                decision = FilterDecision.NOT_WATCHED,
                reason = "App is not selected"
            )
        }

        val combined = listOf(title, text, subText)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .lowercase()

        // Ignore keywords always take priority so promotions never ring at night.
        val matchedIgnore = settings.ignoreKeywords
            .map { it.trim().lowercase() }
            .firstOrNull { it.isNotEmpty() && combined.contains(it) }

        if (matchedIgnore != null) {
            return FilterResult(
                decision = FilterDecision.IGNORED_FILTER,
                reason = "Matched skip word: $matchedIgnore"
            )
        }

        if (!settings.isArmed) {
            return FilterResult(
                decision = FilterDecision.OUTSIDE_HOURS,
                reason = "GigWake is paused"
            )
        }

        if (!isWithinArmedHours(
                nowMinutes = nowMinutes,
                alwaysArmed = settings.alwaysArmed,
                startMinutes = settings.scheduleStartMinutes,
                endMinutes = settings.scheduleEndMinutes
            )
        ) {
            return FilterResult(
                decision = FilterDecision.OUTSIDE_HOURS,
                reason = "Outside armed hours"
            )
        }

        val activeWakeWords = settings.alarmKeywords
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        if (activeWakeWords.isEmpty()) {
            return FilterResult(
                decision = FilterDecision.ALARM_RANG,
                reason = "Watched app message (no word filter set)"
            )
        }

        val matchedAlarm = activeWakeWords.firstOrNull { combined.contains(it) }
        return if (matchedAlarm != null) {
            FilterResult(
                decision = FilterDecision.ALARM_RANG,
                reason = "Matched wake word: $matchedAlarm"
            )
        } else {
            FilterResult(
                decision = FilterDecision.IGNORED_FILTER,
                reason = "No wake word matched"
            )
        }
    }
}
