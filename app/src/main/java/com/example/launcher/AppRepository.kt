package com.example.launcher

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import java.util.Locale

data class LoadedAppsBundle(
  val pinnedApps: List<AppItem>,
  val regularApps: List<AppItem>,
  val hiddenApps: List<AppItem>,
  val vpnApps: List<AppItem>,
  val quickSettings: List<QuickSettingAction>,
)

class AppRepository(
  context: Context,
  private val prefs: PreferencesStore,
) {
  private val appContext = context.applicationContext
  private val pm: PackageManager = appContext.packageManager

  fun loadAll(): LoadedAppsBundle {
    val customNames = prefs.getCustomNames()
    val hiddenPackages = prefs.getHiddenPackages()
    val pinnedOrder = prefs.getPinnedOrder()
    val customOrder = prefs.getCustomOrder()

    val detected = queryAllLaunchableApps(customNames, hiddenPackages, pinnedOrder)
    val byPackage = detected.associateBy { it.packageName }

    val pinnedApps =
      pinnedOrder
        .mapNotNull { pkg -> byPackage[pkg]?.takeIf { !it.isHidden } }
        .plus(
          detected.filter { it.isPinned && !it.isHidden && it.packageName !in pinnedOrder }
        )

    val unpinnedVisible = detected.filter { !it.isPinned && !it.isHidden }
    val orderIndex = customOrder.withIndex().associate { it.value to it.index }
    val regularApps =
      unpinnedVisible.sortedWith(
        compareBy<AppItem> { orderIndex[it.packageName] ?: Int.MAX_VALUE }
          .thenBy { it.displayLabel.lowercase(Locale.getDefault()) }
      )

    val hiddenApps =
      detected
        .filter { it.isHidden }
        .sortedBy { it.displayLabel.lowercase(Locale.getDefault()) }

    val vpnApps = findVpnApps(byPackage)
    val quickSettings = buildSupportedQuickSettings(vpnApps)

    return LoadedAppsBundle(
      pinnedApps = pinnedApps,
      regularApps = regularApps,
      hiddenApps = hiddenApps,
      vpnApps = vpnApps,
      quickSettings = quickSettings,
    )
  }

  private fun queryAllLaunchableApps(
    customNames: Map<String, String>,
    hiddenPackages: Set<String>,
    pinnedOrder: List<String>,
  ): List<AppItem> {
    val selfPackage = appContext.packageName
    val pinnedSet = pinnedOrder.toSet()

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

    return merged.values.mapNotNull { (resolveInfo, isLeanback) ->
      val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
      val pkg = activityInfo.packageName
      val originalLabel =
        resolveInfo.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
      val customLabel = customNames[pkg]?.trim().takeUnless { it.isNullOrEmpty() }
      val appFlags = activityInfo.applicationInfo?.flags ?: 0
      val isSystem = (appFlags and ApplicationInfo.FLAG_SYSTEM) != 0
      val isSideloaded = !isSystem && !isLeanback

      AppItem(
        packageName = pkg,
        activityName = activityInfo.name,
        originalLabel = originalLabel,
        displayLabel = customLabel ?: originalLabel,
        isPinned = pkg in pinnedSet,
        isHidden = pkg in hiddenPackages,
        isLeanback = isLeanback,
        isSideloaded = isSideloaded,
      )
    }
  }

  private fun findVpnApps(allAppsByPackage: Map<String, AppItem>): List<AppItem> {
    val vpnIntent = Intent("android.net.VpnService")
    val services =
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentServices(vpnIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.queryIntentServices(vpnIntent, 0)
        }
      } catch (_: Exception) {
        emptyList()
      }

    val vpnPackages = services.mapNotNull { it.serviceInfo?.packageName }.toSet()
    return vpnPackages
      .mapNotNull { allAppsByPackage[it] }
      .sortedBy { it.displayLabel.lowercase(Locale.getDefault()) }
  }

  private fun buildSupportedQuickSettings(vpnApps: List<AppItem>): List<QuickSettingAction> {
    val actions = mutableListOf<QuickSettingAction>()

    resolveFirstIntent(
        Intent(Settings.ACTION_WIFI_SETTINGS),
        componentIntent("com.amazon.tv.settings.v2", "com.amazon.tv.settings.v2.tv.network.NetworkActivity"),
      )
      ?.let { intent ->
        actions +=
          QuickSettingAction(
            id = "wifi",
            title = "Wi-Fi",
            subtitle = "Network & wireless",
            icon = QuickSettingIcon.WIFI,
            kind = QuickSettingKind.SYSTEM_INTENT,
            intent = intent,
          )
      }

    resolveFirstIntent(
        Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
        componentIntent(
          "com.amazon.tv.settings.v2",
          "com.amazon.tv.settings.v2.tv.controllers_bluetooth_devices.ControllersAndBluetoothActivity",
        ),
      )
      ?.let { intent ->
        actions +=
          QuickSettingAction(
            id = "bluetooth",
            title = "Bluetooth",
            subtitle = "Remotes & audio devices",
            icon = QuickSettingIcon.BLUETOOTH,
            kind = QuickSettingKind.SYSTEM_INTENT,
            intent = intent,
          )
      }

    resolveFirstIntent(
        Intent(Settings.ACTION_DISPLAY_SETTINGS),
        componentIntent(
          "com.amazon.tv.settings.v2",
          "com.amazon.tv.settings.v2.tv.display_sounds.DisplayAndSoundsActivity",
        ),
      )
      ?.let { intent ->
        actions +=
          QuickSettingAction(
            id = "display",
            title = "Display",
            subtitle = "Resolution, HDR & screen",
            icon = QuickSettingIcon.DISPLAY,
            kind = QuickSettingKind.SYSTEM_INTENT,
            intent = intent,
          )
      }

    resolveFirstIntent(
        Intent(Settings.ACTION_SOUND_SETTINGS),
        componentIntent(
          "com.amazon.tv.settings.v2",
          "com.amazon.tv.settings.v2.tv.display_sounds.DisplayAndSoundsActivity",
        ),
      )
      ?.let { intent ->
        actions +=
          QuickSettingAction(
            id = "audio",
            title = "Audio",
            subtitle = "Sound output & volume",
            icon = QuickSettingIcon.AUDIO,
            kind = QuickSettingKind.SYSTEM_INTENT,
            intent = intent,
          )
      }

    resolveFirstIntent(
        Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS),
        Intent(Settings.ACTION_APPLICATION_SETTINGS),
        componentIntent(
          "com.amazon.tv.settings.v2",
          "com.amazon.tv.settings.v2.tv.applications.ApplicationsActivity",
        ),
      )
      ?.let { intent ->
        actions +=
          QuickSettingAction(
            id = "installed_apps",
            title = "Installed Apps",
            subtitle = "Manage applications",
            icon = QuickSettingIcon.APPS,
            kind = QuickSettingKind.SYSTEM_INTENT,
            intent = intent,
          )
      }

    val vpnSettingsIntent = resolveFirstIntent(Intent(Settings.ACTION_VPN_SETTINGS))
    if (vpnApps.isNotEmpty() || vpnSettingsIntent != null) {
      val subtitle =
        when {
          vpnApps.size == 1 -> vpnApps.first().displayLabel
          vpnApps.size > 1 -> "${vpnApps.size} VPN apps installed"
          else -> "System VPN settings"
        }
      actions +=
        QuickSettingAction(
          id = "vpn",
          title = "VPN",
          subtitle = subtitle,
          icon = QuickSettingIcon.VPN,
          kind = QuickSettingKind.VPN_SHORTCUT,
          intent = vpnSettingsIntent,
        )
    }

    resolveFirstIntent(
        Intent(Settings.ACTION_SETTINGS),
        pm.getLaunchIntentForPackage("com.amazon.tv.settings.v2"),
        pm.getLeanbackLaunchIntentForPackage("com.amazon.tv.settings.v2"),
      )
      ?.let { intent ->
        actions +=
          QuickSettingAction(
            id = "system_settings",
            title = "System Settings",
            subtitle = "Device & Fire TV preferences",
            icon = QuickSettingIcon.SYSTEM,
            kind = QuickSettingKind.SYSTEM_INTENT,
            intent = intent,
          )
      }

    val amazonHomeIntent = findOriginalHomeIntent()
    if (amazonHomeIntent != null) {
      actions +=
        QuickSettingAction(
          id = "amazon_home",
          title = "Fire TV Home",
          subtitle = "Return to original interface",
          icon = QuickSettingIcon.HOME,
          kind = QuickSettingKind.AMAZON_HOME,
          intent = amazonHomeIntent,
        )
    }

    if (hasRebootPermission()) {
      actions +=
        QuickSettingAction(
          id = "restart",
          title = "Restart Device",
          subtitle = "Reboot system",
          icon = QuickSettingIcon.RESTART,
          kind = QuickSettingKind.RESTART_DEVICE,
        )
    }

    return actions
  }

  private fun findOriginalHomeIntent(): Intent? {
    val amazonIntent =
      pm.getLeanbackLaunchIntentForPackage("com.amazon.tv.launcher")
        ?: pm.getLaunchIntentForPackage("com.amazon.tv.launcher")
    if (amazonIntent != null) {
      return amazonIntent
    }

    val homeQuery = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val homeApps = queryIntentActivitiesCompat(homeQuery)
    val otherHome =
      homeApps.firstOrNull { it.activityInfo?.packageName != appContext.packageName }
    if (otherHome?.activityInfo != null) {
      return Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
        component =
          ComponentName(otherHome.activityInfo.packageName, otherHome.activityInfo.name)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    }

    return resolveFirstIntent(Intent(Settings.ACTION_HOME_SETTINGS))
  }

  private fun hasRebootPermission(): Boolean {
    return appContext.checkCallingOrSelfPermission("android.permission.REBOOT") ==
      PackageManager.PERMISSION_GRANTED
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

  fun openAppInfo(packageName: String): Boolean {
    val intent =
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return tryStartActivity(intent)
  }

  fun tryStartActivity(intent: Intent): Boolean {
    return try {
      val launchIntent = Intent(intent).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
      appContext.startActivity(launchIntent)
      true
    } catch (_: Exception) {
      false
    }
  }

  @SuppressLint("MissingPermission")
  fun rebootDevice(): Boolean {
    if (!hasRebootPermission()) return false
    return try {
      val pmService = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
      pmService?.reboot(null)
      true
    } catch (_: Exception) {
      false
    }
  }

  private fun resolveFirstIntent(vararg candidates: Intent?): Intent? {
    for (candidate in candidates) {
      if (candidate == null) continue
      val resolved =
        try {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(
              candidate,
              PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
          } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(candidate, PackageManager.MATCH_DEFAULT_ONLY)
          }
        } catch (_: Exception) {
          null
        }
      if (resolved != null) {
        return candidate
      }
    }
    return null
  }

  private fun componentIntent(packageName: String, className: String): Intent {
    return Intent().apply { component = ComponentName(packageName, className) }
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
