package com.example.tvlauncher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Build

class AppRepository(private val context: Context) {

    fun loadApps(includeNonTv: Boolean): List<AppItem> {
        val pm = context.packageManager
        val ownPackage = context.packageName
        val map = LinkedHashMap<String, AppItem>()

        val tvIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        }
        for (info in queryActivities(pm, tvIntent)) {
            val pkg = info.activityInfo.packageName
            if (pkg == ownPackage || map.containsKey(pkg)) continue
            map[pkg] = toAppItem(pm, info, isTvApp = true)
        }

        if (includeNonTv) {
            val mobileIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            for (info in queryActivities(pm, mobileIntent)) {
                val pkg = info.activityInfo.packageName
                if (pkg == ownPackage || map.containsKey(pkg)) continue
                map[pkg] = toAppItem(pm, info, isTvApp = false)
            }
        }

        return map.values.sortedBy { it.label.lowercase() }
    }

    private fun queryActivities(pm: PackageManager, intent: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
    }

    private fun toAppItem(pm: PackageManager, info: ResolveInfo, isTvApp: Boolean): AppItem {
        val activityInfo = info.activityInfo
        val label = info.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() }
            ?: activityInfo.packageName
        val icon: Drawable? = try { info.loadIcon(pm) } catch (_: Exception) { null }
        val banner: Drawable? = try {
            activityInfo.loadBanner(pm) ?: activityInfo.applicationInfo.loadBanner(pm)
        } catch (_: Exception) { null }
        return AppItem(
            packageName = activityInfo.packageName,
            activityName = activityInfo.name,
            label = label,
            icon = icon,
            banner = banner,
            isTvApp = isTvApp
        )
    }
}
