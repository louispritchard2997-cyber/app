package com.example.launcher

import android.content.Intent
import androidx.compose.runtime.Immutable

@Immutable
data class AppItem(
  val packageName: String,
  val activityName: String,
  val originalLabel: String,
  val displayLabel: String,
  val isPinned: Boolean,
  val isHidden: Boolean,
  val isLeanback: Boolean,
  val isSideloaded: Boolean,
)

enum class WallpaperOption(val id: String, val label: String) {
  NAVY_GRADIENT("navy_gradient", "Navy Gradient"),
  AURORA_NAVY("aurora_navy", "Aurora Navy"),
  MIDNIGHT_HORIZON("midnight_horizon", "Midnight Horizon"),
  OBSIDIAN_WAVES("obsidian_waves", "Obsidian Waves"),
  CUSTOM_IMAGE("custom_image", "Custom Image");

  companion object {
    fun fromId(id: String?): WallpaperOption {
      return entries.firstOrNull { it.id == id } ?: NAVY_GRADIENT
    }
  }
}

enum class QuickSettingKind {
  SYSTEM_INTENT,
  VPN_SHORTCUT,
  AMAZON_HOME,
  RESTART_DEVICE,
}

enum class QuickSettingIcon {
  WIFI,
  BLUETOOTH,
  DISPLAY,
  AUDIO,
  APPS,
  VPN,
  SYSTEM,
  HOME,
  RESTART,
}

@Immutable
data class QuickSettingAction(
  val id: String,
  val title: String,
  val subtitle: String,
  val icon: QuickSettingIcon,
  val kind: QuickSettingKind,
  val intent: Intent? = null,
)

@Immutable
data class LauncherUiState(
  val isLoading: Boolean = true,
  val pinnedApps: List<AppItem> = emptyList(),
  val regularApps: List<AppItem> = emptyList(),
  val hiddenApps: List<AppItem> = emptyList(),
  val vpnApps: List<AppItem> = emptyList(),
  val quickSettings: List<QuickSettingAction> = emptyList(),
  val wallpaperOption: WallpaperOption = WallpaperOption.NAVY_GRADIENT,
  val wallpaperDimAlpha: Float = 0.25f,
  val hasCustomWallpaperFile: Boolean = false,
  val customWallpaperVersion: Long = 0L,
  val launchOnBoot: Boolean = true,
  val use24HourClock: Boolean = false,
  val isReorderMode: Boolean = false,
  val reorderingPackage: String? = null,
  val selectedAppForOptions: AppItem? = null,
  val renamingApp: AppItem? = null,
  val showQuickSettings: Boolean = false,
  val showHiddenAppsDialog: Boolean = false,
  val showWallpaperDialog: Boolean = false,
  val showVpnChooserDialog: Boolean = false,
  val statusMessage: String? = null,
)
