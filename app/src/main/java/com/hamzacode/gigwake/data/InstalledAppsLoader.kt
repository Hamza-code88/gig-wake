package com.hamzacode.gigwake.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object InstalledAppsLoader {

    suspend fun loadLaunchableApps(context: Context): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val seenPackages = HashSet<String>()
        val items = mutableListOf<InstalledAppInfo>()

        for (resolveInfo in resolved) {
            val pkg = resolveInfo.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val label = resolveInfo.loadLabel(pm)?.toString()?.trim().orEmpty()
            if (label.isEmpty()) continue

            val iconBitmap = runCatching {
                resolveInfo.loadIcon(pm).toBitmap(width = 96, height = 96)
            }.getOrNull()

            items.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    icon = iconBitmap,
                    isSuggested = matchesSuggestedApp(label, pkg)
                )
            )
        }

        items.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isSuggested }
                .thenBy { it.label.lowercase() }
        )
    }

    fun getAppLabel(context: Context, packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString()
        }.getOrElse { packageName }
    }

    private fun matchesSuggestedApp(label: String, packageName: String): Boolean {
        val hay = "${label.lowercase()} ${packageName.lowercase()}"
        return hay.contains("fiverr") ||
            hay.contains("upwork") ||
            hay.contains("gmail") ||
            hay.contains("whatsapp business") ||
            hay.contains("whatsapp.w4b")
    }
}
