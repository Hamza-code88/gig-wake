package com.hamzacode.gigwake.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hamzacode.gigwake.MainActivity
import com.hamzacode.gigwake.R
import com.hamzacode.gigwake.data.SettingsRepository
import com.hamzacode.gigwake.permissions.PermissionHelper
import com.hamzacode.gigwake.ui.TimeFormatters
import java.util.Calendar
import java.util.concurrent.TimeUnit

object NightlyCheckScheduler {

    private const val UNIQUE_WORK_NAME = "gigwake_nightly_armed_check"

    fun scheduleNext(context: Context, startMinutes: Int, forceTomorrow: Boolean = false) {
        val delayMillis = computeDelayUntilNextRun(startMinutes, forceTomorrow)
        val request = OneTimeWorkRequestBuilder<NightlyCheckWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    internal fun computeDelayUntilNextRun(startMinutes: Int, forceTomorrow: Boolean): Long {
        val now = Calendar.getInstance()
        val normalized = ((startMinutes % 1440) + 1440) % 1440
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, normalized / 60)
            set(Calendar.MINUTE, normalized % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (forceTomorrow || !target.after(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }
}

class NightlyCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = SettingsRepository(applicationContext)
        val settings = repository.getCurrentSettings()
        val permissions = PermissionHelper.getAllStatuses(applicationContext)
        val missingRequired = permissions.filter { it.isRequired && !it.isGranted }

        val title: String
        val body: String

        when {
            !settings.isArmed -> {
                title = "GigWake is paused tonight"
                body = "Open GigWake and turn it on if you want night client alarms."
            }
            missingRequired.isNotEmpty() -> {
                title = "GigWake is NOT ready for tonight"
                body = "Fix: ${missingRequired.joinToString(", ") { it.title }}. Tap to open Setup."
            }
            settings.watchedPackages.isEmpty() -> {
                title = "GigWake needs an app to watch"
                body = "Open Apps and select Fiverr, Upwork, or Gmail."
            }
            else -> {
                val endLabel = if (settings.alwaysArmed) {
                    "all day and night"
                } else {
                    "until ${TimeFormatters.formatMinutesOfDay(settings.scheduleEndMinutes)}"
                }
                val count = settings.watchedPackages.size
                title = "GigWake armed for tonight"
                body = "Watching $count app${if (count == 1) "" else "s"} $endLabel."
            }
        }

        postStatusNotification(applicationContext, title, body)
        NightlyCheckScheduler.scheduleNext(
            context = applicationContext,
            startMinutes = settings.scheduleStartMinutes,
            forceTomorrow = true
        )
        return Result.success()
    }

    companion object {
        private const val CHANNEL_ID = "gigwake_nightly_status"
        private const val NOTIFICATION_ID = 7001

        fun postStatusNotification(context: Context, title: String, body: String) {
            if (!PermissionHelper.isPostNotificationsGranted(context)) return

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Nightly Status Check",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Confirms each night that GigWake is ready to wake you up."
                }
                nm.createNotificationChannel(channel)
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            nm.notify(NOTIFICATION_ID, notification)
        }
    }
}
