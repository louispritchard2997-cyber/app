package com.example.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.util.Locale

class AppRepository(context: Context) {
  private val appContext = context.applicationContext
  private val pm: PackageManager = appContext.packageManager

  fun loadAllApps(): List<AppItem> {
    val selfPackage = appContext.packageName

    val leanbackIntent =
      Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER) }
    val standardIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
    val infoIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_INFO) }

    val leanbackResults = queryIntentActivitiesCompat(leanbackIntent)
    val standardResults = queryIntentActivitiesCompat(standardIntent)
    val infoResults = queryIntentActivitiesCompat(infoIntent)

    val merged = LinkedHashMap<String, Pair<ResolveInfo, Boolean>>()

    for (info in leanbackResults) {
      val pkg = info.activityInfo?.packageName ?: continue
      if (pkg == selfPackage) continue
      if (!merged.containsKey(pkg)) {
        merged[pkg] = info to true
      }
    }

    for (info in standardResults) {
      val pkg = info.activityInfo?.packageName ?: continue
      if (pkg == selfPackage) continue
      if (!merged.containsKey(pkg)) {
        merged[pkg] = info to false
      }
    }

    for (info in infoResults) {
      val pkg = info.activityInfo?.packageName ?: continue
      if (pkg == selfPackage) continue
      if (!merged.containsKey(pkg)) {
        merged[pkg] = info to false
      }
    }

    return merged.values
      .mapNotNull { (resolveInfo, isLeanback) ->
        val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
        val pkg = activityInfo.packageName
        val label =
          resolveInfo.loadLabel(pm).toString().trim().ifEmpty { pkg }
        val appFlags = activityInfo.applicationInfo?.flags ?: 0
        val isSystem = (appFlags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSystem = (appFlags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        val isSideloaded = !isSystem && !isLeanback
        val pkgInfo = getPackageInfoCompat(pkg)

        AppItem(
          packageName = pkg,
          activityName = activityInfo.name,
          displayLabel = label,
          isLeanback = isLeanback,
          isSystem = isSystem,
          isUpdatedSystemApp = isUpdatedSystem,
          isSideloaded = isSideloaded,
          firstInstallTime = pkgInfo?.firstInstallTime ?: 0L,
          lastUpdateTime = pkgInfo?.lastUpdateTime ?: 0L,
        )
      }
      .sortedBy { it.displayLabel.lowercase(Locale.getDefault()) }
  }

  fun launchApp(app: AppItem): Boolean {
    val exactIntent =
      Intent(Intent.ACTION_MAIN).apply {
        addCategory(
          if (app.isLeanback) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER
        )
        component = ComponentName(app.packageName, app.activityName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
      }
    if (tryStartActivity(exactIntent)) {
      return true
    }

    val leanbackFallback = pm.getLeanbackLaunchIntentForPackage(app.packageName)
    if (leanbackFallback != null && tryStartActivity(leanbackFallback)) {
      return true
    }

    val standardFallback = pm.getLaunchIntentForPackage(app.packageName)
    if (standardFallback != null && tryStartActivity(standardFallback)) {
      return true
    }

    return false
  }

  fun uninstallApp(app: AppItem): Boolean {
    val packageUri = Uri.fromParts("package", app.packageName, null)
    val deleteIntent =
      Intent(Intent.ACTION_DELETE, packageUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    if (tryStartActivity(deleteIntent)) {
      return true
    }

    @Suppress("DEPRECATION")
    val legacyUninstallIntent =
      Intent(Intent.ACTION_UNINSTALL_PACKAGE, packageUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    if (tryStartActivity(legacyUninstallIntent)) {
      return true
    }

    return openAppInfo(app.packageName)
  }

  fun openAppInfo(packageName: String): Boolean {
    val intent =
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return tryStartActivity(intent)
  }

  private fun getPackageInfoCompat(packageName: String): PackageInfo? {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(packageName, 0)
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun tryStartActivity(intent: Intent): Boolean {
    return try {
      val launchIntent = Intent(intent).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
      appContext.startActivity(launchIntent)
      true
    } catch (_: Exception) {
      false
    }
  }

  private fun queryIntentActivitiesCompat(intent: Intent): List<ResolveInfo> {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(
          intent,
          PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()),
        )
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, 0)
      }
    } catch (_: Exception) {
      emptyList()
    }
  }
}
