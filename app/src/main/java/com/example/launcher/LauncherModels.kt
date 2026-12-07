package com.example.launcher

import android.content.Intent
import androidx.compose.runtime.Immutable
import com.example.ai.AdaptiveUiConfig
import com.example.ai.AiChangeHistoryEntry
import com.example.ai.AiConfigSettings
import com.example.ai.AiConversationEntry
import com.example.ai.AiMemoryData
import com.example.ai.AiSuggestion
import com.example.ai.AiUsageStats
import com.example.ai.ContinueWatchingItem
import com.example.ai.DashboardProfile
import com.example.ai.DeviceMetricsSnapshot
import com.example.ai.PluginConfig
import com.example.ai.WeatherSnapshot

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

enum class AiHubTab(val label: String) {
  AI_CONFIG("AI Config"),
  ADAPTIVE_PERF("Adaptive & Perf"),
  DASHBOARDS("Dashboards"),
  MEMORY_SAFETY("Memory & History"),
  PLUGINS("Plugins"),
  COMPANION("Companion"),
}

@Immutable
data class LauncherUiState(
  val isLoading: Boolean = true,
  val pinnedApps: List<AppItem> = emptyList(),
  val regularApps: List<AppItem> = emptyList(),
  val recentApps: List<AppItem> = emptyList(),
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

  // Louis TV Intelligence state
  val adaptiveConfig: AdaptiveUiConfig = AdaptiveUiConfig(),
  val previewConfig: AdaptiveUiConfig? = null,
  val previewSourcePrompt: String = "",
  val canUndoConfig: Boolean = false,
  val canRedoConfig: Boolean = false,
  val aiSettings: AiConfigSettings = AiConfigSettings(),
  val aiUsage: AiUsageStats = AiUsageStats(),
  val conversations: List<AiConversationEntry> = emptyList(),
  val changeHistory: List<AiChangeHistoryEntry> = emptyList(),
  val pendingSuggestion: AiSuggestion? = null,
  val dashboards: List<DashboardProfile> = emptyList(),
  val activeDashboardId: String = "default",
  val continueWatching: List<ContinueWatchingItem> = emptyList(),
  val mediaQaAnswer: String? = null,
  val deviceMetrics: DeviceMetricsSnapshot? = null,
  val aiMemory: AiMemoryData = AiMemoryData(),
  val plugins: List<PluginConfig> = emptyList(),
  val weather: WeatherSnapshot? = null,
  val showAskLouisAi: Boolean = false,
  val showAiHub: Boolean = false,
  val activeAiHubTab: AiHubTab = AiHubTab.AI_CONFIG,
  val aiBusy: Boolean = false,
  val connectionTestResult: String? = null,
  val companionRunning: Boolean = false,
  val companionUrl: String = "",
  val companionPin: String = "",
)
