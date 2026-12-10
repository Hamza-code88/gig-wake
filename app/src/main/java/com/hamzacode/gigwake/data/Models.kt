package com.hamzacode.gigwake.data

import android.graphics.Bitmap

object DefaultKeywords {
    val ALARM = listOf(
        "message",
        "order",
        "inbox",
        "client",
        "proposal",
        "offer received"
    )

    val IGNORE = listOf(
        "discount",
        "% off",
        "sale",
        "promo",
        "views",
        "impressions",
        "tips",
        "webinar"
    )
}

enum class FilterDecision(val label: String) {
    ALARM_RANG("Alarm rang"),
    IGNORED_FILTER("Skipped (promo or filter)"),
    OUTSIDE_HOURS("Skipped (outside hours)"),
    NOT_WATCHED("Ignored app")
}

data class HistoryEntry(
    val id: String,
    val timestampMillis: Long,
    val packageName: String,
    val appName: String,
    val title: String,
    val textPreview: String,
    val decision: FilterDecision,
    val reason: String,
    val acknowledgedAtMillis: Long? = null
)

data class GigWakeSettings(
    val isArmed: Boolean = true,
    val alwaysArmed: Boolean = false,
    val scheduleStartMinutes: Int = 23 * 60,
    val scheduleEndMinutes: Int = 7 * 60,
    val watchedPackages: Set<String> = emptySet(),
    val alarmKeywords: List<String> = DefaultKeywords.ALARM,
    val ignoreKeywords: List<String> = DefaultKeywords.IGNORE,
    val alarmSoundUri: String = "",
    val ttsEnabled: Boolean = true,
    val readNotificationText: Boolean = false,
    val flashlightEnabled: Boolean = true,
    val holdToStopSeconds: Int = 3,
    val isLifetimeUnlocked: Boolean = false,
    val localTrialAlarmsUsed: Int = 0
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Bitmap?,
    val isSuggested: Boolean
)

enum class PermissionKind {
    NOTIFICATION_ACCESS,
    POST_NOTIFICATIONS,
    FULL_SCREEN_INTENT,
    BATTERY_OPTIMIZATION,
    DO_NOT_DISTURB
}

data class PermissionStatus(
    val kind: PermissionKind,
    val title: String,
    val description: String,
    val isRequired: Boolean,
    val isGranted: Boolean
)
