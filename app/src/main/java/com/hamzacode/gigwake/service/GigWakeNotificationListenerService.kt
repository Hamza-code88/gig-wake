package com.hamzacode.gigwake.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.hamzacode.gigwake.alarm.AlarmLauncher
import com.hamzacode.gigwake.data.FilterDecision
import com.hamzacode.gigwake.data.HistoryEntry
import com.hamzacode.gigwake.data.InstalledAppsLoader
import com.hamzacode.gigwake.data.SettingsRepository
import com.hamzacode.gigwake.logic.NotificationFilterEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class GigWakeNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var repository: SettingsRepository
    private val recentFingerprints = ConcurrentHashMap<String, Long>()

    override fun onCreate() {
        super.onCreate()
        repository = SettingsRepository(applicationContext)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val pkg = posted.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val notification = posted.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val text = bigText.ifEmpty {
            extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        }
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        if (title.isEmpty() && text.isEmpty() && subText.isEmpty()) return

        val nowMillis = System.currentTimeMillis()
        val fingerprint = "$pkg|$title|$text"
        val previousTime = recentFingerprints[fingerprint]
        if (previousTime != null && (nowMillis - previousTime) < DEDUPE_WINDOW_MS) {
            return
        }
        recentFingerprints[fingerprint] = nowMillis
        pruneOldFingerprints(nowMillis)

        serviceScope.launch {
            val settings = repository.getCurrentSettings()
            val cal = Calendar.getInstance()
            val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

            val result = NotificationFilterEngine.evaluate(
                packageName = pkg,
                title = title,
                text = text,
                subText = subText,
                nowMinutes = nowMinutes,
                settings = settings
            )

            if (result.decision == FilterDecision.NOT_WATCHED) return@launch

            val appName = InstalledAppsLoader.getAppLabel(applicationContext, pkg)
            val entryId = UUID.randomUUID().toString()
            val entry = HistoryEntry(
                id = entryId,
                timestampMillis = nowMillis,
                packageName = pkg,
                appName = appName,
                title = title.ifEmpty { "(No title)" },
                textPreview = text.take(160),
                decision = result.decision,
                reason = result.reason
            )
            repository.appendHistory(entry)

            if (result.decision == FilterDecision.ALARM_RANG) {
                AlarmLauncher.triggerAlarm(
                    context = applicationContext,
                    historyEntryId = entryId,
                    sourcePackage = pkg,
                    appName = appName,
                    title = title,
                    text = text
                )
            }
        }
    }

    private fun pruneOldFingerprints(nowMillis: Long) {
        if (recentFingerprints.size < 40) return
        val iterator = recentFingerprints.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowMillis - entry.value > DEDUPE_WINDOW_MS) {
                iterator.remove()
            }
        }
    }

    private companion object {
        const val DEDUPE_WINDOW_MS = 10_000L
    }
}
