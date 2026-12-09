package com.hamzacode.gigwake.alarm

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.hamzacode.gigwake.data.InstalledAppsLoader

object AlarmLauncher {

    fun triggerAlarm(
        context: Context,
        historyEntryId: String,
        sourcePackage: String,
        appName: String,
        title: String,
        text: String,
        isTest: Boolean = false
    ) {
        val intent = Intent(context, AlarmForegroundService::class.java).apply {
            action = AlarmForegroundService.ACTION_START_ALARM
            putExtra(AlarmForegroundService.EXTRA_HISTORY_ID, historyEntryId)
            putExtra(AlarmForegroundService.EXTRA_SOURCE_PACKAGE, sourcePackage)
            putExtra(AlarmForegroundService.EXTRA_APP_NAME, appName)
            putExtra(AlarmForegroundService.EXTRA_TITLE, title)
            putExtra(AlarmForegroundService.EXTRA_TEXT, text)
            putExtra(AlarmForegroundService.EXTRA_IS_TEST, isTest)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun triggerTestAlarm(context: Context, watchedPackages: Set<String>) {
        val samplePackage = watchedPackages.firstOrNull().orEmpty()
        val sampleAppName = if (samplePackage.isNotEmpty()) {
            InstalledAppsLoader.getAppLabel(context, samplePackage)
        } else {
            "Fiverr"
        }

        triggerAlarm(
            context = context,
            historyEntryId = "",
            sourcePackage = samplePackage,
            appName = sampleAppName,
            title = "New client message",
            text = "Hi, are you available to start this order right now?",
            isTest = true
        )
    }

    fun stopAlarm(context: Context, openSourceApp: Boolean) {
        val intent = Intent(context, AlarmForegroundService::class.java).apply {
            action = AlarmForegroundService.ACTION_STOP_ALARM
            putExtra(AlarmForegroundService.EXTRA_OPEN_SOURCE_APP, openSourceApp)
        }
        context.startService(intent)
    }
}
