package com.example.ai

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import com.example.launcher.AppItem
import java.util.Calendar
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

class LocalIntelligenceEngine(
  context: Context,
  private val storage: AiStorage,
) {
  private val appContext = context.applicationContext

  fun inspectDeviceMetrics(): DeviceMetricsSnapshot {
    val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)

    val availMb = memInfo.availMem / (1024L * 1024L)
    val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
    val isLowMem = memInfo.lowMemory || availMb < 320L

    val statFs = StatFs(Environment.getDataDirectory().path)
    val freeStorageMb = statFs.availableBytes / (1024L * 1024L)
    val totalStorageMb = (statFs.totalBytes / (1024L * 1024L)).coerceAtLeast(1L)

    val reasons = mutableListOf<String>()
    val recommendations = mutableListOf<String>()

    if (isLowMem) {
      reasons += "Available RAM is low (${availMb} MB of ${totalMb} MB)."
      recommendations += "Enable Lite (Fire Stick) profile and disable heavy focus animations."
      recommendations += "Trim launcher icon cache to keep 60fps scrolling."
    }
    if (freeStorageMb < 600L) {
      reasons += "Internal storage is tight (${freeStorageMb} MB free)."
      recommendations += "Avoid high-resolution custom photo wallpapers and keep cache trimmed."
    }
    if (reasons.isEmpty()) {
      reasons += "Device memory (${availMb} MB free) and storage (${freeStorageMb} MB free) look healthy."
      recommendations += "Balanced or High Fidelity profile works smoothly."
    }
    recommendations += "Active streaming apps, VPNs, and Alexa are never terminated."

    val recommendedProfile =
      when {
        isLowMem || totalMb <= 1200L -> PerformanceProfile.LITE_FIRESTICK
        availMb < 600L -> PerformanceProfile.BALANCED
        else -> PerformanceProfile.HIGH_FIDELITY
      }

    return DeviceMetricsSnapshot(
      availableRamMb = availMb,
      totalRamMb = totalMb,
      isLowMemory = isLowMem,
      freeStorageMb = freeStorageMb,
      totalStorageMb = totalStorageMb,
      recommendedProfile = recommendedProfile,
      degradationReasons = reasons,
      safeRecommendations = recommendations,
    )
  }

  /**
   * Builds a compact JSON context (< 1.5KB) for remote AI providers so token usage stays tiny.
   */
  fun buildCompactContextJson(
    settings: AiConfigSettings,
    allApps: List<AppItem>,
    currentConfig: AdaptiveUiConfig,
    metrics: DeviceMetricsSnapshot,
  ): String {
    val cal = Calendar.getInstance()
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val dayOfWeek =
      cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.US) ?: "Day"

    val obj =
      JSONObject().apply {
        put("hour", hour)
        put("day", dayOfWeek)
        put("availRamMb", metrics.availableRamMb)
        put("freeStorageMb", metrics.freeStorageMb)
        put("currentTheme", currentConfig.themeName)
        put("gridColumns", currentConfig.gridColumns)
        if (settings.shareInstalledAppNames) {
          val appArr = JSONArray()
          allApps.take(35).forEach { app ->
            appArr.put(
              JSONObject()
                .put("pkg", app.packageName)
                .put("name", app.displayLabel)
                .put("pinned", app.isPinned)
            )
          }
          put("apps", appArr)
        }
        if (settings.shareUsageStats) {
          val topUsed =
            storage.getAppUsageStats().values.sortedByDescending { it.launchCount }.take(8)
          val usageArr = JSONArray()
          topUsed.forEach { u ->
            usageArr.put(JSONObject().put("pkg", u.packageName).put("count", u.launchCount))
          }
          put("topUsed", usageArr)
        }
        if (settings.shareMemoryToAi) {
          val mem = storage.getMemory()
          put("favGenres", JSONArray(mem.favouriteGenres))
          put("preferredDesigns", JSONArray(mem.preferredDesigns.take(5)))
        }
      }
    return obj.toString()
  }

  /**
   * Deterministic offline natural-language interpreter for Ask Louis AI & custom dashboards.
   * Works immediately with zero tokens when offline or as a baseline before/alongside LLM output.
   */
  fun interpretPromptLocally(
    prompt: String,
    currentConfig: AdaptiveUiConfig,
    allApps: List<AppItem>,
  ): AdaptiveUiConfig {
    val p = prompt.lowercase(Locale.ROOT)
    var next = currentConfig

    // Theme & mood rules
    when {
      "black" in p && "gold" in p -> {
        next =
          next.copy(
            themeName = "Cinema Black & Gold",
            layoutStyle = HomeLayoutStyle.CINEMA_HERO,
            backgroundPrimaryHex = "#050507",
            backgroundSecondaryHex = "#1A1409",
            accentColorHex = "#E8B94B",
            summaryNote = "Cinematic black and gold aesthetic",
          )
      }
      "christmas" in p || "holiday" in p || "festive" in p -> {
        next =
          next.copy(
            themeName = "Christmas Hearth",
            layoutStyle = HomeLayoutStyle.CINEMA_HERO,
            backgroundPrimaryHex = "#081912",
            backgroundSecondaryHex = "#2E0E14",
            accentColorHex = "#FBBF24",
            summaryNote = "Warm festive Christmas theme",
          )
      }
      "football" in p || "soccer" in p || "sports" in p -> {
        val sportPkgs =
          findMatchingPackages(
            allApps,
            listOf("sky", "tnt", "bt", "dazn", "espn", "bbc", "itv", "prime", "youtube", "kodi", "stremio"),
          )
        next =
          next.copy(
            themeName = "Matchday Football",
            layoutStyle = HomeLayoutStyle.TVOS_GRID,
            backgroundPrimaryHex = "#03130D",
            backgroundSecondaryHex = "#0E3626",
            accentColorHex = "#34D399",
            focusEffect = FocusEffectStyle.HIGH_CONTRAST,
            prioritizedPackages = sportPkgs,
            categories =
              if (sportPkgs.isNotEmpty()) {
                listOf(ContentCategory("sports", "Live Sports & Matchday", sportPkgs))
              } else next.categories,
            summaryNote = "Football-themed dashboard with sports apps prioritized",
          )
      }
      "night" in p || "dark" in p && "bed" in p || "dim" in p -> {
        next =
          next.copy(
            themeName = "Night Viewing",
            backgroundPrimaryHex = "#020409",
            backgroundSecondaryHex = "#060D1A",
            accentColorHex = "#5E9EFF",
            animationIntensity = AnimationIntensity.SUBTLE,
            focusEffect = FocusEffectStyle.SUBTLE_SCALE,
            wallpaperId = "midnight_horizon",
            summaryNote = "Low-glare nighttime viewing layout",
          )
      }
      "apple tv" in p || "tvos" in p -> {
        next =
          next.copy(
            themeName = "Apple TV Classic",
            layoutStyle = HomeLayoutStyle.TVOS_GRID,
            gridColumns = 5,
            tileSize = TileSizePreset.STANDARD,
            density = InterfaceDensity.SPACIOUS,
            animationIntensity = AnimationIntensity.FULL,
            focusEffect = FocusEffectStyle.GLOW_AND_SCALE,
            backgroundPrimaryHex = "#030916",
            backgroundSecondaryHex = "#0F2347",
            accentColorHex = "#7CC4FF",
            wallpaperId = "navy_gradient",
            summaryNote = "Sleek Apple TV navy glass interface",
          )
      }
      "completely different" in p || "fresh" in p || "redesign" in p -> {
        next =
          next.copy(
            themeName = "Nordic Obsidian Dock",
            layoutStyle = HomeLayoutStyle.COMPACT_DOCK,
            gridColumns = 4,
            tileSize = TileSizePreset.LARGE,
            focusEffect = FocusEffectStyle.CRISP_RING,
            backgroundPrimaryHex = "#0A0914",
            backgroundSecondaryHex = "#1E1938",
            accentColorHex = "#38BDF8",
            sectionOrder = listOf("pinned", "categories", "continue_watching", "recent", "apps"),
            summaryNote = "Redesigned 4-column Nordic showcase layout",
          )
      }
    }

    // Speed / performance / animations
    if ("faster" in p || "speed" in p || "performance" in p || "lag" in p) {
      next =
        next.copy(
          animationIntensity = AnimationIntensity.NONE,
          focusEffect = FocusEffectStyle.CRISP_RING,
          performanceProfile = PerformanceProfile.LITE_FIRESTICK,
          density = InterfaceDensity.COMPACT,
          summaryNote = "Optimized for maximum Fire Stick speed",
        )
    } else if ("remove" in p && "animation" in p || "no animation" in p) {
      next =
        next.copy(
          animationIntensity = AnimationIntensity.NONE,
          summaryNote = "Animations disabled for instant navigation",
        )
    }

    // Minimalist
    if ("minimal" in p || "clean" in p || "simple" in p) {
      next =
        next.copy(
          layoutStyle = HomeLayoutStyle.MINIMAL_FOCUS,
          showRecentRow = false,
          showContinueWatching = false,
          density = InterfaceDensity.SPACIOUS,
          summaryNote = "Minimalist clutter-free home screen",
        )
    }

    // Icon / tile size
    if ("larger" in p || "bigger" in p || "large" in p) {
      next =
        next.copy(
          gridColumns = 4,
          tileSize = TileSizePreset.LARGE,
          typographyScale = 1.08f,
          summaryNote = "Larger tiles and readable TV labels",
        )
    } else if ("smaller" in p || "more apps" in p || "6 column" in p) {
      next =
        next.copy(
          gridColumns = 6,
          tileSize = TileSizePreset.COMPACT,
          density = InterfaceDensity.COMPACT,
          summaryNote = "Compact 6-column grid",
        )
    }

    // Streaming priority
    if ("streaming" in p || "movie" in p || "cinema" in p) {
      val streamPkgs =
        findMatchingPackages(
          allApps,
          listOf("netflix", "prime", "disney", "stremio", "plex", "kodi", "hbo", "max", "apple", "youtube"),
        )
      if (streamPkgs.isNotEmpty()) {
        next =
          next.copy(
            prioritizedPackages = streamPkgs,
            summaryNote = "Streaming applications prioritized below pinned apps",
          )
      }
    }

    return next
  }

  /**
   * Computes non-disruptive contextual suggestions or safe reversible adaptations.
   */
  fun evaluateContextualAdaptation(
    settings: AiConfigSettings,
    currentConfig: AdaptiveUiConfig,
    allApps: List<AppItem>,
    metrics: DeviceMetricsSnapshot,
  ): AiSuggestion? {
    if (!settings.enabled) return null

    // 1. Low-memory protection
    if (
      settings.adaptLowMemory &&
        metrics.isLowMemory &&
        currentConfig.performanceProfile != PerformanceProfile.LITE_FIRESTICK
    ) {
      val liteConfig =
        currentConfig.copy(
          performanceProfile = PerformanceProfile.LITE_FIRESTICK,
          animationIntensity = AnimationIntensity.REDUCED,
          summaryNote = "Auto-tuned for low available RAM (${metrics.availableRamMb} MB)",
        )
      return AiSuggestion(
        id = "perf_low_ram",
        title = "Enable Lite Fire Stick Mode",
        rationale = "Available RAM is ${metrics.availableRamMb} MB. Reducing animations keeps scrolling smooth.",
        proposedConfig = liteConfig,
        isPerformanceSuggestion = true,
      )
    }

    // 2. Time-of-day & weekend prioritization (never overrides manually pinned apps!)
    val cal = Calendar.getInstance()
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val day = cal.get(Calendar.DAY_OF_WEEK)
    val isWeekend = day == Calendar.SATURDAY || day == Calendar.SUNDAY
    val usageStats = storage.getAppUsageStats()

    if (settings.adaptUsageFrequency) {
      val frequentUnpinned =
        allApps
          .filter { !it.isPinned && !it.isHidden }
          .sortedByDescending { usageStats[it.packageName]?.launchCount ?: 0 }
          .filter { (usageStats[it.packageName]?.launchCount ?: 0) >= 2 }
          .map { it.packageName }
          .take(5)
      if (frequentUnpinned.isNotEmpty() && currentConfig.prioritizedPackages != frequentUnpinned) {
        val adapted =
          currentConfig.copy(
            prioritizedPackages = frequentUnpinned,
            summaryNote = "Prioritized your most frequently opened apps",
          )
        return AiSuggestion(
          id = "usage_priority",
          title = "Prioritize Frequent Apps",
          rationale = "Moves your most frequently launched apps toward the top without changing pinned favorites.",
          proposedConfig = adapted,
        )
      }
    }

    if (settings.adaptTimeOfDay) {
      when {
        hour in 6..11 -> {
          val morningPkgs =
            findMatchingPackages(allApps, listOf("youtube", "news", "bbc", "weather", "silk"))
          if (morningPkgs.isNotEmpty() && currentConfig.prioritizedPackages != morningPkgs) {
            return AiSuggestion(
              id = "morning_news_yt",
              title = "Morning News & YouTube Focus",
              rationale = "It's morning — elevate YouTube and news apps for quick browsing.",
              proposedConfig =
                currentConfig.copy(
                  prioritizedPackages = morningPkgs,
                  summaryNote = "Morning news & YouTube prioritization",
                ),
            )
          }
        }
        hour in 18..23 -> {
          val eveningPkgs =
            findMatchingPackages(
              allApps,
              listOf("netflix", "prime", "stremio", "plex", "kodi", "disney", "apple"),
            )
          if (eveningPkgs.isNotEmpty() && currentConfig.prioritizedPackages != eveningPkgs) {
            return AiSuggestion(
              id = "evening_cinema",
              title = "Evening Streaming Focus",
              rationale = "Evening hours detected — surface your streaming services first.",
              proposedConfig =
                currentConfig.copy(
                  prioritizedPackages = eveningPkgs,
                  summaryNote = "Evening movie & streaming prioritization",
                ),
            )
          }
        }
      }
    }

    if (settings.adaptDayOfWeek && isWeekend) {
      val weekendPkgs =
        findMatchingPackages(
          allApps,
          listOf("netflix", "prime", "disney", "stremio", "plex", "youtube", "twitch", "game"),
        )
      if (weekendPkgs.isNotEmpty() && currentConfig.prioritizedPackages != weekendPkgs) {
        return AiSuggestion(
          id = "weekend_ent",
          title = "Weekend Entertainment Layout",
          rationale = "Weekend mode surfaces streaming and entertainment apps.",
          proposedConfig =
            currentConfig.copy(
              prioritizedPackages = weekendPkgs,
              summaryNote = "Weekend entertainment prioritization",
            ),
        )
      }
    }

    return null
  }

  private fun findMatchingPackages(allApps: List<AppItem>, keywords: List<String>): List<String> {
    return allApps
      .filter { app ->
        !app.isPinned &&
          !app.isHidden &&
          keywords.any { kw ->
            app.displayLabel.lowercase(Locale.ROOT).contains(kw) ||
              app.packageName.lowercase(Locale.ROOT).contains(kw)
          }
      }
      .map { it.packageName }
      .take(6)
  }
}
