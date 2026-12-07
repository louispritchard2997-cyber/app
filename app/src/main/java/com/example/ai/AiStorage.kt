package com.example.ai

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

class AiStorage(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getSettings(): AiConfigSettings {
    val raw = prefs.getString(KEY_SETTINGS, null) ?: return AiConfigSettings()
    return try {
      val j = JSONObject(raw)
      val provider = AiProviderType.fromId(j.optString("provider"))
      AiConfigSettings(
        enabled = j.optBoolean("enabled", false),
        provider = provider,
        endpointUrl = j.optString("endpointUrl", provider.defaultEndpoint).ifBlank { provider.defaultEndpoint },
        modelName = j.optString("modelName", provider.defaultModel).ifBlank { provider.defaultModel },
        routineModelName =
          j.optString("routineModelName", provider.routineModel).ifBlank { provider.routineModel },
        systemInstructions =
          j.optString("systemInstructions", AiConfigSettings().systemInstructions),
        maxTokens = j.optInt("maxTokens", 900).coerceIn(128, 4096),
        dailySpendLimitUsd = j.optDouble("dailySpendLimitUsd", 0.50).coerceIn(0.01, 50.0),
        monthlySpendLimitUsd = j.optDouble("monthlySpendLimitUsd", 5.00).coerceIn(0.10, 500.0),
        responseFrequency = AiResponseFrequency.fromId(j.optString("responseFrequency")),
        automationMode = AiAutomationMode.fromId(j.optString("automationMode")),
        adaptTimeOfDay = j.optBoolean("adaptTimeOfDay", true),
        adaptDayOfWeek = j.optBoolean("adaptDayOfWeek", true),
        adaptUsageFrequency = j.optBoolean("adaptUsageFrequency", true),
        adaptLowMemory = j.optBoolean("adaptLowMemory", true),
        adaptPreviousInstructions = j.optBoolean("adaptPreviousInstructions", true),
        shareUsageStats = j.optBoolean("shareUsageStats", true),
        shareInstalledAppNames = j.optBoolean("shareInstalledAppNames", true),
        shareMemoryToAi = j.optBoolean("shareMemoryToAi", true),
      )
    } catch (_: Exception) {
      AiConfigSettings()
    }
  }

  fun saveSettings(settings: AiConfigSettings) {
    val j =
      JSONObject().apply {
        put("enabled", settings.enabled)
        put("provider", settings.provider.id)
        put("endpointUrl", settings.endpointUrl)
        put("modelName", settings.modelName)
        put("routineModelName", settings.routineModelName)
        put("systemInstructions", settings.systemInstructions)
        put("maxTokens", settings.maxTokens)
        put("dailySpendLimitUsd", settings.dailySpendLimitUsd)
        put("monthlySpendLimitUsd", settings.monthlySpendLimitUsd)
        put("responseFrequency", settings.responseFrequency.id)
        put("automationMode", settings.automationMode.id)
        put("adaptTimeOfDay", settings.adaptTimeOfDay)
        put("adaptDayOfWeek", settings.adaptDayOfWeek)
        put("adaptUsageFrequency", settings.adaptUsageFrequency)
        put("adaptLowMemory", settings.adaptLowMemory)
        put("adaptPreviousInstructions", settings.adaptPreviousInstructions)
        put("shareUsageStats", settings.shareUsageStats)
        put("shareInstalledAppNames", settings.shareInstalledAppNames)
        put("shareMemoryToAi", settings.shareMemoryToAi)
      }
    prefs.edit().putString(KEY_SETTINGS, j.toString()).apply()
  }

  fun resetAiPreferences() {
    prefs.edit()
      .remove(KEY_SETTINGS)
      .remove(KEY_CONVERSATIONS)
      .remove(KEY_ACTIVE_UI_CONFIG)
      .remove(KEY_ACTIVE_DASHBOARD_ID)
      .apply()
  }

  fun getActiveUiConfig(): AdaptiveUiConfig {
    val raw = prefs.getString(KEY_ACTIVE_UI_CONFIG, null) ?: return AdaptiveUiConfig()
    return ConfigValidator.parseAndValidate(raw)
  }

  fun saveActiveUiConfig(config: AdaptiveUiConfig, saveBackup: Boolean = true) {
    val current = prefs.getString(KEY_ACTIVE_UI_CONFIG, null)
    val editor = prefs.edit()
    if (saveBackup && !current.isNullOrBlank()) {
      editor.putString(KEY_BACKUP_UI_CONFIG, current)
    }
    editor.putString(KEY_ACTIVE_UI_CONFIG, ConfigValidator.toJson(config).toString()).apply()
  }

  fun restoreBackupUiConfig(): AdaptiveUiConfig {
    val backup = prefs.getString(KEY_BACKUP_UI_CONFIG, null) ?: return AdaptiveUiConfig()
    val validated = ConfigValidator.parseAndValidate(backup)
    saveActiveUiConfig(validated, saveBackup = false)
    return validated
  }

  fun getActiveDashboardId(): String = prefs.getString(KEY_ACTIVE_DASHBOARD_ID, "default") ?: "default"

  fun setActiveDashboardId(id: String) {
    prefs.edit().putString(KEY_ACTIVE_DASHBOARD_ID, id).apply()
  }

  fun getUsageStatsWithResets(): AiUsageStats {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val month = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    val raw = prefs.getString(KEY_USAGE_STATS, null)
    val base =
      if (raw == null) {
        AiUsageStats(lastResetDay = today, lastResetMonth = month)
      } else {
        try {
          val j = JSONObject(raw)
          AiUsageStats(
            totalRequests = j.optInt("totalRequests", 0),
            cacheHits = j.optInt("cacheHits", 0),
            dailyTokens = j.optInt("dailyTokens", 0),
            monthlyTokens = j.optInt("monthlyTokens", 0),
            estimatedDailySpendUsd = j.optDouble("estimatedDailySpendUsd", 0.0),
            estimatedMonthlySpendUsd = j.optDouble("estimatedMonthlySpendUsd", 0.0),
            lastLatencyMs = j.optLong("lastLatencyMs", 0L),
            lastResetDay = j.optString("lastResetDay", today),
            lastResetMonth = j.optString("lastResetMonth", month),
          )
        } catch (_: Exception) {
          AiUsageStats(lastResetDay = today, lastResetMonth = month)
        }
      }

    var updated = base
    if (updated.lastResetDay != today) {
      updated = updated.copy(dailyTokens = 0, estimatedDailySpendUsd = 0.0, lastResetDay = today)
    }
    if (updated.lastResetMonth != month) {
      updated =
        updated.copy(monthlyTokens = 0, estimatedMonthlySpendUsd = 0.0, lastResetMonth = month)
    }
    if (updated != base) saveUsageStats(updated)
    return updated
  }

  fun recordUsage(tokens: Int, costUsd: Double, latencyMs: Long) {
    val current = getUsageStatsWithResets()
    saveUsageStats(
      current.copy(
        totalRequests = current.totalRequests + 1,
        dailyTokens = current.dailyTokens + tokens,
        monthlyTokens = current.monthlyTokens + tokens,
        estimatedDailySpendUsd = current.estimatedDailySpendUsd + costUsd,
        estimatedMonthlySpendUsd = current.estimatedMonthlySpendUsd + costUsd,
        lastLatencyMs = latencyMs,
      )
    )
  }

  fun recordCacheHit() {
    val current = getUsageStatsWithResets()
    saveUsageStats(current.copy(cacheHits = current.cacheHits + 1))
  }

  private fun saveUsageStats(stats: AiUsageStats) {
    val j =
      JSONObject().apply {
        put("totalRequests", stats.totalRequests)
        put("cacheHits", stats.cacheHits)
        put("dailyTokens", stats.dailyTokens)
        put("monthlyTokens", stats.monthlyTokens)
        put("estimatedDailySpendUsd", stats.estimatedDailySpendUsd)
        put("estimatedMonthlySpendUsd", stats.estimatedMonthlySpendUsd)
        put("lastLatencyMs", stats.lastLatencyMs)
        put("lastResetDay", stats.lastResetDay)
        put("lastResetMonth", stats.lastResetMonth)
      }
    prefs.edit().putString(KEY_USAGE_STATS, j.toString()).apply()
  }

  fun getConversations(): List<AiConversationEntry> {
    val raw = prefs.getString(KEY_CONVERSATIONS, null) ?: return emptyList()
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val j = arr.optJSONObject(i) ?: continue
          add(
            AiConversationEntry(
              id = j.optString("id"),
              timestampMs = j.optLong("timestampMs"),
              prompt = j.optString("prompt"),
              responseSummary = j.optString("responseSummary"),
              providerName = j.optString("providerName"),
              fromCache = j.optBoolean("fromCache", false),
            )
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun addConversation(entry: AiConversationEntry) {
    val list = (listOf(entry) + getConversations()).take(30)
    val arr = JSONArray()
    list.forEach { e ->
      arr.put(
        JSONObject().apply {
          put("id", e.id)
          put("timestampMs", e.timestampMs)
          put("prompt", e.prompt)
          put("responseSummary", e.responseSummary)
          put("providerName", e.providerName)
          put("fromCache", e.fromCache)
        }
      )
    }
    prefs.edit().putString(KEY_CONVERSATIONS, arr.toString()).apply()
  }

  fun clearConversations() {
    prefs.edit().remove(KEY_CONVERSATIONS).apply()
  }

  fun getChangeHistory(): List<AiChangeHistoryEntry> {
    val raw = prefs.getString(KEY_CHANGE_HISTORY, null) ?: return emptyList()
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val j = arr.optJSONObject(i) ?: continue
          add(
            AiChangeHistoryEntry(
              id = j.optString("id"),
              timestampMs = j.optLong("timestampMs"),
              source = j.optString("source"),
              summary = j.optString("summary"),
              configSnapshot =
                ConfigValidator.parseAndValidate(j.optJSONObject("config")?.toString().orEmpty()),
            )
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun recordChangeHistory(entry: AiChangeHistoryEntry) {
    val list = (listOf(entry) + getChangeHistory()).take(25)
    val arr = JSONArray()
    list.forEach { item ->
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("timestampMs", item.timestampMs)
          put("source", item.source)
          put("summary", item.summary)
          put("config", ConfigValidator.toJson(item.configSnapshot))
        }
      )
    }
    prefs.edit().putString(KEY_CHANGE_HISTORY, arr.toString()).apply()
  }

  fun getDashboards(): List<DashboardProfile> {
    val builtIns = defaultDashboards()
    val raw = prefs.getString(KEY_CUSTOM_DASHBOARDS, null)
    if (raw == null) return builtIns
    val custom =
      try {
        val arr = JSONArray(raw)
        buildList {
          for (i in 0 until arr.length()) {
            val j = arr.optJSONObject(i) ?: continue
            add(
              DashboardProfile(
                id = j.optString("id"),
                name = j.optString("name"),
                description = j.optString("description"),
                schedule = DashboardSchedule.fromId(j.optString("schedule")),
                config =
                  ConfigValidator.parseAndValidate(j.optJSONObject("config")?.toString().orEmpty()),
                isBuiltIn = false,
              )
            )
          }
        }
      } catch (_: Exception) {
        emptyList()
      }
    val customIds = custom.map { it.id }.toSet()
    return builtIns.filter { it.id !in customIds } + custom
  }

  fun saveCustomDashboard(profile: DashboardProfile) {
    val existingCustom = getDashboards().filter { !it.isBuiltIn && it.id != profile.id }
    val updated = existingCustom + profile.copy(isBuiltIn = false)
    val arr = JSONArray()
    updated.forEach { d ->
      arr.put(
        JSONObject().apply {
          put("id", d.id)
          put("name", d.name)
          put("description", d.description)
          put("schedule", d.schedule.id)
          put("config", ConfigValidator.toJson(d.config))
        }
      )
    }
    prefs.edit().putString(KEY_CUSTOM_DASHBOARDS, arr.toString()).apply()
  }

  fun deleteCustomDashboard(id: String) {
    val updated = getDashboards().filter { !it.isBuiltIn && it.id != id }
    val arr = JSONArray()
    updated.forEach { d ->
      arr.put(
        JSONObject().apply {
          put("id", d.id)
          put("name", d.name)
          put("description", d.description)
          put("schedule", d.schedule.id)
          put("config", ConfigValidator.toJson(d.config))
        }
      )
    }
    prefs.edit().putString(KEY_CUSTOM_DASHBOARDS, arr.toString()).apply()
  }

  fun recordAppLaunch(packageName: String) {
    val all = getAppUsageStats().toMutableMap()
    val cal = Calendar.getInstance()
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val day = cal.get(Calendar.DAY_OF_WEEK)
    val isWeekend = day == Calendar.SATURDAY || day == Calendar.SUNDAY

    val prev =
      all[packageName]
        ?: AppUsageStat(
          packageName = packageName,
          launchCount = 0,
          lastLaunchedMs = 0L,
          morningLaunches = 0,
          afternoonLaunches = 0,
          eveningLaunches = 0,
          nightLaunches = 0,
          weekendLaunches = 0,
        )

    all[packageName] =
      prev.copy(
        launchCount = prev.launchCount + 1,
        lastLaunchedMs = System.currentTimeMillis(),
        morningLaunches = prev.morningLaunches + if (hour in 5..11) 1 else 0,
        afternoonLaunches = prev.afternoonLaunches + if (hour in 12..17) 1 else 0,
        eveningLaunches = prev.eveningLaunches + if (hour in 18..21) 1 else 0,
        nightLaunches = prev.nightLaunches + if (hour >= 22 || hour < 5) 1 else 0,
        weekendLaunches = prev.weekendLaunches + if (isWeekend) 1 else 0,
      )

    val arr = JSONArray()
    all.values.forEach { s ->
      arr.put(
        JSONObject().apply {
          put("packageName", s.packageName)
          put("launchCount", s.launchCount)
          put("lastLaunchedMs", s.lastLaunchedMs)
          put("morningLaunches", s.morningLaunches)
          put("afternoonLaunches", s.afternoonLaunches)
          put("eveningLaunches", s.eveningLaunches)
          put("nightLaunches", s.nightLaunches)
          put("weekendLaunches", s.weekendLaunches)
        }
      )
    }
    prefs.edit().putString(KEY_APP_USAGE, arr.toString()).apply()
  }

  fun getAppUsageStats(): Map<String, AppUsageStat> {
    val raw = prefs.getString(KEY_APP_USAGE, null) ?: return emptyMap()
    return try {
      val arr = JSONArray(raw)
      buildMap {
        for (i in 0 until arr.length()) {
          val j = arr.optJSONObject(i) ?: continue
          val pkg = j.optString("packageName")
          if (pkg.isBlank()) continue
          put(
            pkg,
            AppUsageStat(
              packageName = pkg,
              launchCount = j.optInt("launchCount"),
              lastLaunchedMs = j.optLong("lastLaunchedMs"),
              morningLaunches = j.optInt("morningLaunches"),
              afternoonLaunches = j.optInt("afternoonLaunches"),
              eveningLaunches = j.optInt("eveningLaunches"),
              nightLaunches = j.optInt("nightLaunches"),
              weekendLaunches = j.optInt("weekendLaunches"),
            ),
          )
        }
      }
    } catch (_: Exception) {
      emptyMap()
    }
  }

  fun getMemory(): AiMemoryData {
    val raw = prefs.getString(KEY_AI_MEMORY, null) ?: return AiMemoryData()
    return try {
      val j = JSONObject(raw)
      AiMemoryData(
        favouriteApps = readStrList(j.optJSONArray("favouriteApps")),
        preferredDesigns = readStrList(j.optJSONArray("preferredDesigns")),
        favouriteGenres = readStrList(j.optJSONArray("favouriteGenres")),
        preferredPerformanceNotes =
          j.optString("preferredPerformanceNotes", "Smooth 60fps navigation"),
        previousRequests = readStrList(j.optJSONArray("previousRequests")),
        approvedBehaviors = readStrList(j.optJSONArray("approvedBehaviors")),
      )
    } catch (_: Exception) {
      AiMemoryData()
    }
  }

  fun saveMemory(memory: AiMemoryData) {
    val j =
      JSONObject().apply {
        put("favouriteApps", JSONArray(memory.favouriteApps.distinct().take(20)))
        put("preferredDesigns", JSONArray(memory.preferredDesigns.distinct().take(15)))
        put("favouriteGenres", JSONArray(memory.favouriteGenres.distinct().take(15)))
        put("preferredPerformanceNotes", memory.preferredPerformanceNotes)
        put("previousRequests", JSONArray(memory.previousRequests.take(20)))
        put("approvedBehaviors", JSONArray(memory.approvedBehaviors.distinct().take(15)))
      }
    prefs.edit().putString(KEY_AI_MEMORY, j.toString()).apply()
  }

  fun exportMemoryJson(): String {
    val mem = getMemory()
    return JSONObject().apply {
      put("favouriteApps", JSONArray(mem.favouriteApps))
      put("preferredDesigns", JSONArray(mem.preferredDesigns))
      put("favouriteGenres", JSONArray(mem.favouriteGenres))
      put("preferredPerformanceNotes", mem.preferredPerformanceNotes)
      put("previousRequests", JSONArray(mem.previousRequests))
      put("approvedBehaviors", JSONArray(mem.approvedBehaviors))
    }.toString(2)
  }

  fun clearMemory() {
    prefs.edit().remove(KEY_AI_MEMORY).apply()
  }

  fun getPluginOverrides(): Map<String, JSONObject> {
    val raw = prefs.getString(KEY_PLUGINS, null) ?: return emptyMap()
    return try {
      val j = JSONObject(raw)
      buildMap {
        val keys = j.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          j.optJSONObject(k)?.let { put(k, it) }
        }
      }
    } catch (_: Exception) {
      emptyMap()
    }
  }

  fun savePluginOverride(id: String, enabled: Boolean, endpoint: String, secondaryValue: String) {
    val existing = JSONObject(prefs.getString(KEY_PLUGINS, "{}") ?: "{}")
    existing.put(
      id,
      JSONObject().apply {
        put("enabled", enabled)
        put("endpoint", endpoint)
        put("secondaryValue", secondaryValue)
      },
    )
    prefs.edit().putString(KEY_PLUGINS, existing.toString()).apply()
  }

  fun isCompanionEnabled(): Boolean = prefs.getBoolean(KEY_COMPANION_ENABLED, false)

  fun setCompanionEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_COMPANION_ENABLED, enabled).apply()
  }

  fun getCompanionPort(): Int = prefs.getInt(KEY_COMPANION_PORT, 8787)

  fun emergencyResetAll() {
    prefs.edit().clear().apply()
  }

  private fun readStrList(arr: JSONArray?): List<String> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val v = arr.optString(i, "").trim()
        if (v.isNotEmpty()) add(v)
      }
    }
  }

  companion object {
    private const val PREFS_NAME = "louis_tv_ai_storage"
    private const val KEY_SETTINGS = "ai_settings"
    private const val KEY_ACTIVE_UI_CONFIG = "active_ui_config"
    private const val KEY_BACKUP_UI_CONFIG = "backup_ui_config"
    private const val KEY_ACTIVE_DASHBOARD_ID = "active_dashboard_id"
    private const val KEY_USAGE_STATS = "ai_usage_stats"
    private const val KEY_CONVERSATIONS = "ai_conversations"
    private const val KEY_CHANGE_HISTORY = "ai_change_history"
    private const val KEY_CUSTOM_DASHBOARDS = "custom_dashboards"
    private const val KEY_APP_USAGE = "app_usage_stats"
    private const val KEY_AI_MEMORY = "ai_memory"
    private const val KEY_PLUGINS = "plugins_config"
    private const val KEY_COMPANION_ENABLED = "companion_enabled"
    private const val KEY_COMPANION_PORT = "companion_port"

    fun defaultDashboards(): List<DashboardProfile> =
      listOf(
        DashboardProfile(
          id = "default",
          name = "Apple TV Classic",
          description = "Minimalist dark navy gradient with 5-column tvOS grid",
          schedule = DashboardSchedule.MANUAL,
          config = AdaptiveUiConfig(),
          isBuiltIn = true,
        ),
        DashboardProfile(
          id = "cinema",
          name = "Cinema Mode",
          description = "Black & warm gold showcase for evening films",
          schedule = DashboardSchedule.EVENING,
          config =
            AdaptiveUiConfig(
              themeName = "Cinema Black & Gold",
              layoutStyle = HomeLayoutStyle.CINEMA_HERO,
              gridColumns = 4,
              tileSize = TileSizePreset.LARGE,
              backgroundPrimaryHex = "#050507",
              backgroundSecondaryHex = "#1A140A",
              accentColorHex = "#E6B84D",
              sectionOrder = listOf("pinned", "continue_watching", "recent", "apps"),
              summaryNote = "Cinematic black and gold viewing layout",
            ),
          isBuiltIn = true,
        ),
        DashboardProfile(
          id = "sports",
          name = "Sports Mode",
          description = "Matchday sapphire-emerald layout with high-contrast focus",
          schedule = DashboardSchedule.WEEKEND,
          config =
            AdaptiveUiConfig(
              themeName = "Matchday Pitch",
              layoutStyle = HomeLayoutStyle.TVOS_GRID,
              gridColumns = 5,
              focusEffect = FocusEffectStyle.HIGH_CONTRAST,
              backgroundPrimaryHex = "#03120D",
              backgroundSecondaryHex = "#0D3526",
              accentColorHex = "#34D399",
              summaryNote = "High-contrast live sports & matchday layout",
            ),
          isBuiltIn = true,
        ),
        DashboardProfile(
          id = "gaming",
          name = "Gaming Mode",
          description = "Crisp midnight indigo with fast response & reduced motion",
          schedule = DashboardSchedule.MANUAL,
          config =
            AdaptiveUiConfig(
              themeName = "Arcade Midnight",
              layoutStyle = HomeLayoutStyle.COMPACT_DOCK,
              gridColumns = 5,
              animationIntensity = AnimationIntensity.REDUCED,
              focusEffect = FocusEffectStyle.CRISP_RING,
              backgroundPrimaryHex = "#07061A",
              backgroundSecondaryHex = "#1C1447",
              accentColorHex = "#A78BFA",
              summaryNote = "Low-latency gaming dashboard",
            ),
          isBuiltIn = true,
        ),
        DashboardProfile(
          id = "youtube",
          name = "YouTube Mode",
          description = "Morning & video discovery layout with spacious cards",
          schedule = DashboardSchedule.MORNING,
          config =
            AdaptiveUiConfig(
              themeName = "Studio Slate",
              layoutStyle = HomeLayoutStyle.TVOS_GRID,
              gridColumns = 4,
              tileSize = TileSizePreset.LARGE,
              backgroundPrimaryHex = "#0B0D14",
              backgroundSecondaryHex = "#1E1218",
              accentColorHex = "#F87171",
              summaryNote = "Video & news morning focus",
            ),
          isBuiltIn = true,
        ),
        DashboardProfile(
          id = "minimal",
          name = "Minimal Mode",
          description = "Distraction-free single-focus grid with pinned essentials",
          schedule = DashboardSchedule.MANUAL,
          config =
            AdaptiveUiConfig(
              themeName = "Pure Minimal",
              layoutStyle = HomeLayoutStyle.MINIMAL_FOCUS,
              gridColumns = 5,
              showRecentRow = false,
              showContinueWatching = false,
              backgroundPrimaryHex = "#040812",
              backgroundSecondaryHex = "#081224",
              accentColorHex = "#93C5FD",
              summaryNote = "Clean minimalist launcher view",
            ),
          isBuiltIn = true,
        ),
        DashboardProfile(
          id = "night",
          name = "Night Mode",
          description = "Ultra-dim obsidian navy easy on dark rooms",
          schedule = DashboardSchedule.NIGHT,
          config =
            AdaptiveUiConfig(
              themeName = "Midnight Obsidian",
              layoutStyle = HomeLayoutStyle.TVOS_GRID,
              gridColumns = 5,
              animationIntensity = AnimationIntensity.SUBTLE,
              focusEffect = FocusEffectStyle.SUBTLE_SCALE,
              backgroundPrimaryHex = "#02040A",
              backgroundSecondaryHex = "#070D1A",
              accentColorHex = "#60A5FA",
              wallpaperId = "midnight_horizon",
              summaryNote = "Low-glare nighttime viewing theme",
            ),
          isBuiltIn = true,
        ),
        DashboardProfile(
          id = "performance",
          name = "Performance Mode",
          description = "Zero bloat, animations off, tuned for older Fire Sticks",
          schedule = DashboardSchedule.MANUAL,
          config =
            AdaptiveUiConfig(
              themeName = "Lite Fire Stick",
              layoutStyle = HomeLayoutStyle.COMPACT_DOCK,
              gridColumns = 5,
              density = InterfaceDensity.COMPACT,
              animationIntensity = AnimationIntensity.NONE,
              focusEffect = FocusEffectStyle.CRISP_RING,
              performanceProfile = PerformanceProfile.LITE_FIRESTICK,
              backgroundPrimaryHex = "#040A16",
              backgroundSecondaryHex = "#09152B",
              accentColorHex = "#7CC4FF",
              showRecentRow = false,
              summaryNote = "Maximum responsiveness and minimal RAM usage",
            ),
          isBuiltIn = true,
        ),
        DashboardProfile(
          id = "christmas",
          name = "Christmas Mode",
          description = "Warm festive evergreen & crimson glow for the holidays",
          schedule = DashboardSchedule.MANUAL,
          config =
            AdaptiveUiConfig(
              themeName = "Winter Hearth",
              layoutStyle = HomeLayoutStyle.CINEMA_HERO,
              gridColumns = 5,
              tileSize = TileSizePreset.LARGE,
              backgroundPrimaryHex = "#091712",
              backgroundSecondaryHex = "#290D12",
              accentColorHex = "#FBBF24",
              summaryNote = "Festive holiday cinema dashboard",
            ),
          isBuiltIn = true,
        ),
      )
  }
}
