package com.sleepguard.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LaunchableAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable
)

object InstalledAppsLoader {

    suspend fun loadLaunchableApps(context: Context): List<LaunchableAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            val ownPkg = context.packageName
            val seen = HashSet<String>()
            val result = ArrayList<LaunchableAppInfo>(resolveInfos.size)

            for (info in resolveInfos) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == ownPkg || !seen.add(pkg)) continue
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                val icon = runCatching { info.loadIcon(pm) }.getOrNull() ?: continue
                result.add(LaunchableAppInfo(pkg, label, icon))
            }

            result.sortBy { it.label.lowercase() }
            result
        }
}
