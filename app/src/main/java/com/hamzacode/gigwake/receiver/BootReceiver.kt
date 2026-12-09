package com.hamzacode.gigwake.receiver

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import com.hamzacode.gigwake.data.SettingsRepository
import com.hamzacode.gigwake.permissions.PermissionHelper
import com.hamzacode.gigwake.service.GigWakeNotificationListenerService
import com.hamzacode.gigwake.worker.NightlyCheckScheduler
import com.hamzacode.gigwake.worker.NightlyCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(appContext).getCurrentSettings()
                NightlyCheckScheduler.scheduleNext(appContext, settings.scheduleStartMinutes)

                if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                    PermissionHelper.isNotificationAccessGranted(appContext)
                ) {
                    runCatching {
                        NotificationListenerService.requestRebind(
                            ComponentName(appContext, GigWakeNotificationListenerService::class.java)
                        )
                    }
                }

                val missing = PermissionHelper.getAllStatuses(appContext)
                    .filter { it.isRequired && !it.isGranted }
                if (settings.isArmed && missing.isNotEmpty()) {
                    NightlyCheckWorker.postStatusNotification(
                        context = appContext,
                        title = "GigWake needs attention after restart",
                        body = "Fix: ${missing.first().title} so night alarms keep working."
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
