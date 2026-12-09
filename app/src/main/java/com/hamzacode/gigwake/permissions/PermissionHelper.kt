package com.hamzacode.gigwake.permissions

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hamzacode.gigwake.data.PermissionKind
import com.hamzacode.gigwake.data.PermissionStatus

object PermissionHelper {

    fun getAllStatuses(context: Context): List<PermissionStatus> {
        return listOf(
            PermissionStatus(
                kind = PermissionKind.NOTIFICATION_ACCESS,
                title = "Read app notifications",
                description = "Lets GigWake check alerts from apps you pick. Everything stays on your phone.",
                isRequired = true,
                isGranted = isNotificationAccessGranted(context)
            ),
            PermissionStatus(
                kind = PermissionKind.POST_NOTIFICATIONS,
                title = "Show GigWake alerts",
                description = "Lets GigWake show your nightly check and active alarm notice.",
                isRequired = true,
                isGranted = isPostNotificationsGranted(context)
            ),
            PermissionStatus(
                kind = PermissionKind.FULL_SCREEN_INTENT,
                title = "Wake your lock screen",
                description = "Lets the full-screen alarm appear while your phone is locked.",
                isRequired = true,
                isGranted = isFullScreenIntentGranted(context)
            ),
            PermissionStatus(
                kind = PermissionKind.BATTERY_OPTIMIZATION,
                title = "Run all night",
                description = "Stops Android from closing GigWake to save battery while you sleep.",
                isRequired = true,
                isGranted = isBatteryOptimizationExempt(context)
            ),
            PermissionStatus(
                kind = PermissionKind.DO_NOT_DISTURB,
                title = "Ring during Do Not Disturb",
                description = "Optional. Lets client alarms ring even when Do Not Disturb is turned on.",
                isRequired = false,
                isGranted = isDndAccessGranted(context)
            )
        )
    }

    fun areAllRequiredGranted(context: Context): Boolean {
        return getAllStatuses(context).filter { it.isRequired }.all { it.isGranted }
    }

    fun isNotificationAccessGranted(context: Context): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun isPostNotificationsGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isFullScreenIntentGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.canUseFullScreenIntent()
        } else {
            true
        }
    }

    fun isBatteryOptimizationExempt(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isDndAccessGranted(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.isNotificationPolicyAccessGranted
    }

    @SuppressLint("BatteryLife")
    fun openSettingsFor(context: Context, kind: PermissionKind) {
        val primaryIntent = when (kind) {
            PermissionKind.NOTIFICATION_ACCESS -> {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            }
            PermissionKind.POST_NOTIFICATIONS -> {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            }
            PermissionKind.FULL_SCREEN_INTENT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:${context.packageName}")
                    )
                } else {
                    appDetailsIntent(context)
                }
            }
            PermissionKind.BATTERY_OPTIMIZATION -> {
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:${context.packageName}")
                )
            }
            PermissionKind.DO_NOT_DISTURB -> {
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            }
        }

        try {
            primaryIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(primaryIntent)
        } catch (_: Exception) {
            val fallback = when (kind) {
                PermissionKind.BATTERY_OPTIMIZATION -> {
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                }
                else -> appDetailsIntent(context)
            }
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(fallback) }
        }
    }

    private fun appDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
    }
}
