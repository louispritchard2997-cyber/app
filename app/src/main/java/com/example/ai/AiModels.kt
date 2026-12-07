package com.example.ai

import androidx.compose.runtime.Immutable

enum class AiProviderType(
  val id: String,
  val displayName: String,
  val defaultEndpoint: String,
  val defaultModel: String,
  val routineModel: String,
  val requiresApiKey: Boolean,
  val supportsOpenAiResponses: Boolean,
) {
  OPENAI(
    id = "openai",
    displayName = "OpenAI / ChatGPT",
    defaultEndpoint = "https://api.openai.com/v1/responses",
    defaultModel = "gpt-4.1",
    routineModel = "gpt-4.1-mini",
    requiresApiKey = true,
    supportsOpenAiResponses = true,
  ),
  GEMINI(
    id = "gemini",
    displayName = "Google Gemini",
    defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta",
    defaultModel = "gemini-2.5-pro",
    routineModel = "gemini-2.5-flash",
    requiresApiKey = true,
    supportsOpenAiResponses = false,
  ),
  CLAUDE(
    id = "claude",
    displayName = "Anthropic Claude",
    defaultEndpoint = "https://api.anthropic.com/v1/messages",
    defaultModel = "claude-sonnet-4-20250514",
    routineModel = "claude-3-5-haiku-latest",
    requiresApiKey = true,
    supportsOpenAiResponses = false,
  ),
  OPENROUTER(
    id = "openrouter",
    displayName = "OpenRouter",
    defaultEndpoint = "https://openrouter.ai/api/v1/chat/completions",
    defaultModel = "openai/gpt-4.1",
    routineModel = "openai/gpt-4.1-mini",
    requiresApiKey = true,
    supportsOpenAiResponses = false,
  ),
  OLLAMA(
    id = "ollama",
    displayName = "Local Ollama",
    defaultEndpoint = "http://localhost:11434",
    defaultModel = "llama3.2",
    routineModel = "llama3.2",
    requiresApiKey = false,
    supportsOpenAiResponses = false,
  ),
  CUSTOM_OPENAI(
    id = "custom_openai",
    displayName = "Custom OpenAI-Compatible",
    defaultEndpoint = "https://api.example.com/v1/chat/completions",
    defaultModel = "gpt-4.1-mini",
    routineModel = "gpt-4.1-mini",
    requiresApiKey = true,
    supportsOpenAiResponses = false,
  ),
  SECURE_BACKEND(
    id = "secure_backend",
    displayName = "Secure Backend Proxy",
    defaultEndpoint = "https://your-backend.example.com/api/louis-ai",
    defaultModel = "auto",
    routineModel = "auto-fast",
    requiresApiKey = false,
    supportsOpenAiResponses = false,
  );

  companion object {
    fun fromId(id: String?): AiProviderType = entries.firstOrNull { it.id == id } ?: OPENAI
  }
}

enum class AiAutomationMode(val id: String, val label: String, val description: String) {
  MANUAL("manual", "Manual", "AI only changes things when you explicitly ask and approve."),
  SUGGESTIONS("suggestions", "Suggestions", "AI prepares improvement cards for your approval."),
  ADAPTIVE("adaptive", "Adaptive", "AI applies minor reversible layout & performance tweaks automatically."),
  AUTONOMOUS("autonomous", "Autonomous", "AI manages approved layouts, categories, and performance while confirming sensitive actions.");

  companion object {
    fun fromId(id: String?): AiAutomationMode = entries.firstOrNull { it.id == id } ?: SUGGESTIONS
  }
}

enum class AiResponseFrequency(val id: String, val label: String, val minIntervalMinutes: Long) {
  ON_DEMAND("on_demand", "On Demand Only", Long.MAX_VALUE),
  DAILY("daily", "Once Daily", 1440L),
  HOURLY("hourly", "Every Few Hours", 180L),
  CONTEXT_AWARE("context_aware", "Context Transitions", 45L);

  companion object {
    fun fromId(id: String?): AiResponseFrequency =
      entries.firstOrNull { it.id == id } ?: CONTEXT_AWARE
  }
}

enum class PerformanceProfile(val id: String, val label: String, val description: String) {
  AUTO("auto", "Auto", "Adapts to Fire Stick RAM and storage automatically."),
  HIGH_FIDELITY("high_fidelity", "High Fidelity", "Full spring animations, glow effects, and crisp artwork."),
  BALANCED("balanced", "Balanced", "Smooth animations with moderate image caching."),
  LITE_FIRESTICK("lite_firestick", "Lite (Fire Stick)", "Minimal animations and lower cache footprint for older sticks.");

  companion object {
    fun fromId(id: String?): PerformanceProfile = entries.firstOrNull { it.id == id } ?: AUTO
  }
}

enum class HomeLayoutStyle(val id: String, val label: String) {
  TVOS_GRID("tvos_grid", "Apple TV Grid"),
  CINEMA_HERO("cinema_hero", "Cinema Showcase"),
  COMPACT_DOCK("compact_dock", "Compact Dock"),
  MINIMAL_FOCUS("minimal_focus", "Minimal Focus");

  companion object {
    fun fromId(id: String?): HomeLayoutStyle = entries.firstOrNull { it.id == id } ?: TVOS_GRID
  }
}

enum class TileSizePreset(val id: String, val label: String, val aspectRatio: Float) {
  COMPACT("compact", "Compact", 1.78f),
  STANDARD("standard", "Standard", 1.60f),
  LARGE("large", "Large", 1.42f);

  companion object {
    fun fromId(id: String?): TileSizePreset = entries.firstOrNull { it.id == id } ?: STANDARD
  }
}

enum class InterfaceDensity(val id: String, val label: String) {
  SPACIOUS("spacious", "Spacious"),
  BALANCED("balanced", "Balanced"),
  COMPACT("compact", "Compact");

  companion object {
    fun fromId(id: String?): InterfaceDensity = entries.firstOrNull { it.id == id } ?: SPACIOUS
  }
}

enum class AnimationIntensity(val id: String, val label: String) {
  FULL("full", "Full"),
  SUBTLE("subtle", "Subtle"),
  REDUCED("reduced", "Reduced"),
  NONE("none", "Off");

  companion object {
    fun fromId(id: String?): AnimationIntensity = entries.firstOrNull { it.id == id } ?: FULL
  }
}

enum class FocusEffectStyle(val id: String, val label: String) {
  GLOW_AND_SCALE("glow_and_scale", "Glow & Enlarge"),
  CRISP_RING("crisp_ring", "Crisp Ring"),
  SUBTLE_SCALE("subtle_scale", "Subtle Scale"),
  HIGH_CONTRAST("high_contrast", "High Contrast");

  companion object {
    fun fromId(id: String?): FocusEffectStyle =
      entries.firstOrNull { it.id == id } ?: GLOW_AND_SCALE
  }
}

@Immutable
data class ContentCategory(
  val id: String,
  val title: String,
  val packageNames: List<String>,
)

@Immutable
data class AdaptiveUiConfig(
  val themeName: String = "Apple TV Navy",
  val layoutStyle: HomeLayoutStyle = HomeLayoutStyle.TVOS_GRID,
  val gridColumns: Int = 5,
  val tileSize: TileSizePreset = TileSizePreset.STANDARD,
  val density: InterfaceDensity = InterfaceDensity.SPACIOUS,
  val animationIntensity: AnimationIntensity = AnimationIntensity.REDUCED,
  val focusEffect: FocusEffectStyle = FocusEffectStyle.GLOW_AND_SCALE,
  val performanceProfile: PerformanceProfile = PerformanceProfile.AUTO,
  val backgroundPrimaryHex: String = "#030916",
  val backgroundSecondaryHex: String = "#0F2347",
  val accentColorHex: String = "#4BA3FF",
  val wallpaperId: String? = null,
  val typographyScale: Float = 1.0f,
  val sectionOrder: List<String> = DEFAULT_SECTION_ORDER,
  val prioritizedPackages: List<String> = emptyList(),
  val categories: List<ContentCategory> = emptyList(),
  val quickSettingIds: List<String> = emptyList(),
  val showRecentRow: Boolean = false,
  val showContinueWatching: Boolean = true,
  val showClock: Boolean = true,
  val summaryNote: String = "Classic Louis TV dark navy interface",
) {
  companion object {
    val DEFAULT_SECTION_ORDER =
      listOf("pinned", "continue_watching", "recent", "categories", "apps")
  }
}

enum class DashboardSchedule(val id: String, val label: String) {
  MANUAL("manual", "Manual Only"),
  MORNING("morning", "Morning (6am–12pm)"),
  EVENING("evening", "Evening (6pm–10pm)"),
  NIGHT("night", "Night (10pm–6am)"),
  WEEKEND("weekend", "Weekends");

  companion object {
    fun fromId(id: String?): DashboardSchedule = entries.firstOrNull { it.id == id } ?: MANUAL
  }
}

@Immutable
data class DashboardProfile(
  val id: String,
  val name: String,
  val description: String,
  val schedule: DashboardSchedule = DashboardSchedule.MANUAL,
  val config: AdaptiveUiConfig,
  val isBuiltIn: Boolean = false,
)

@Immutable
data class AiConfigSettings(
  val enabled: Boolean = false,
  val provider: AiProviderType = AiProviderType.OPENAI,
  val endpointUrl: String = AiProviderType.OPENAI.defaultEndpoint,
  val modelName: String = AiProviderType.OPENAI.defaultModel,
  val routineModelName: String = AiProviderType.OPENAI.routineModel,
  val systemInstructions: String =
    "Adapt Louis TV cleanly for a 1080p/4K television remote interface. Keep text concise and legible.",
  val maxTokens: Int = 900,
  val dailySpendLimitUsd: Double = 0.50,
  val monthlySpendLimitUsd: Double = 5.00,
  val responseFrequency: AiResponseFrequency = AiResponseFrequency.CONTEXT_AWARE,
  val automationMode: AiAutomationMode = AiAutomationMode.SUGGESTIONS,
  val adaptTimeOfDay: Boolean = true,
  val adaptDayOfWeek: Boolean = true,
  val adaptUsageFrequency: Boolean = true,
  val adaptLowMemory: Boolean = true,
  val adaptPreviousInstructions: Boolean = true,
  val shareUsageStats: Boolean = true,
  val shareInstalledAppNames: Boolean = true,
  val shareMemoryToAi: Boolean = true,
)

@Immutable
data class AiUsageStats(
  val totalRequests: Int = 0,
  val cacheHits: Int = 0,
  val dailyTokens: Int = 0,
  val monthlyTokens: Int = 0,
  val estimatedDailySpendUsd: Double = 0.0,
  val estimatedMonthlySpendUsd: Double = 0.0,
  val lastLatencyMs: Long = 0L,
  val lastResetDay: String = "",
  val lastResetMonth: String = "",
)

@Immutable
data class AiConversationEntry(
  val id: String,
  val timestampMs: Long,
  val prompt: String,
  val responseSummary: String,
  val providerName: String,
  val fromCache: Boolean,
)

@Immutable
data class AiChangeHistoryEntry(
  val id: String,
  val timestampMs: Long,
  val source: String,
  val summary: String,
  val configSnapshot: AdaptiveUiConfig,
)

@Immutable
data class AiSuggestion(
  val id: String,
  val title: String,
  val rationale: String,
  val proposedConfig: AdaptiveUiConfig,
  val isPerformanceSuggestion: Boolean = false,
)

@Immutable
data class ContinueWatchingItem(
  val id: String,
  val title: String,
  val subtitle: String,
  val sourceName: String,
  val targetPackage: String?,
  val deepLinkUri: String?,
  val progressPercent: Int?,
  val mediaType: String,
  val isVerifiedSource: Boolean,
  val artworkUrl: String? = null,
)

@Immutable
data class DeviceMetricsSnapshot(
  val availableRamMb: Long,
  val totalRamMb: Long,
  val isLowMemory: Boolean,
  val freeStorageMb: Long,
  val totalStorageMb: Long,
  val recommendedProfile: PerformanceProfile,
  val degradationReasons: List<String>,
  val safeRecommendations: List<String>,
)

@Immutable
data class AppUsageStat(
  val packageName: String,
  val launchCount: Int,
  val lastLaunchedMs: Long,
  val morningLaunches: Int,
  val afternoonLaunches: Int,
  val eveningLaunches: Int,
  val nightLaunches: Int,
  val weekendLaunches: Int,
)

@Immutable
data class AiMemoryData(
  val favouriteApps: List<String> = emptyList(),
  val preferredDesigns: List<String> = emptyList(),
  val favouriteGenres: List<String> = emptyList(),
  val preferredPerformanceNotes: String = "Smooth 60fps navigation",
  val previousRequests: List<String> = emptyList(),
  val approvedBehaviors: List<String> = emptyList(),
)

enum class PluginCategory(val label: String) {
  AI_PROVIDER("AI Providers"),
  MEDIA("Media & Tracking"),
  SMART_HOME("Smart Home"),
  CONTEXT("Weather & Context"),
}

enum class PluginStatus(val label: String) {
  CONNECTED("Connected"),
  READY("Ready"),
  OFF("Off"),
  EXPERIMENTAL("Experimental"),
  UNAVAILABLE("Needs Setup"),
}

@Immutable
data class PluginConfig(
  val id: String,
  val name: String,
  val category: PluginCategory,
  val description: String,
  val enabled: Boolean,
  val endpoint: String,
  val secondaryFieldLabel: String,
  val secondaryFieldValue: String,
  val permissionsInfo: String,
  val isExperimental: Boolean = false,
  val status: PluginStatus = PluginStatus.OFF,
  val lastTestMessage: String = "",
)

@Immutable
data class WeatherSnapshot(
  val temperatureC: Double,
  val conditionLabel: String,
  val locationLabel: String,
  val fetchedAtMs: Long,
)
