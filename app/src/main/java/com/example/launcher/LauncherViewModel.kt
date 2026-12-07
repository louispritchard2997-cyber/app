package com.example.launcher

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AdaptiveUiConfig
import com.example.ai.AiChangeHistoryEntry
import com.example.ai.AiClient
import com.example.ai.AiConfigSettings
import com.example.ai.AiConversationEntry
import com.example.ai.AiMemoryData
import com.example.ai.AiProviderType
import com.example.ai.AiStorage
import com.example.ai.AiAutomationMode
import com.example.ai.AnimationIntensity
import com.example.ai.CompanionBridge
import com.example.ai.CompanionServer
import com.example.ai.ConfigValidator
import com.example.ai.ContinueWatchingItem
import com.example.ai.ContinueWatchingRepository
import com.example.ai.CredentialVault
import com.example.ai.DashboardProfile
import com.example.ai.DashboardSchedule
import com.example.ai.FocusEffectStyle
import com.example.ai.LocalIntelligenceEngine
import com.example.ai.PerformanceProfile
import com.example.ai.PluginConfig
import com.example.ai.PluginManager
import java.util.Calendar
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class LauncherViewModel(application: Application) : AndroidViewModel(application), CompanionBridge {
  val prefs = PreferencesStore(application)
  val iconCache = AppIconCache(application)
  val aiStorage = AiStorage(application)
  val credentialVault = CredentialVault(application)
  private val repository = AppRepository(application, prefs)
  private val aiClient = AiClient(aiStorage, credentialVault)
  private val localEngine = LocalIntelligenceEngine(application, aiStorage)
  private val continueWatchingRepo =
    ContinueWatchingRepository(application, aiStorage, credentialVault, aiClient)
  private val pluginManager = PluginManager(aiStorage, credentialVault)
  private val companionServer =
    CompanionServer(aiStorage.getCompanionPort(), credentialVault, this)

  private val undoStack = ArrayDeque<AdaptiveUiConfig>()
  private val redoStack = ArrayDeque<AdaptiveUiConfig>()
  private var lastAutoEvalMs = 0L
  private var lastContinueWatchingRefreshMs = 0L

  private val _uiState =
    MutableStateFlow(
      LauncherUiState(
        wallpaperOption = prefs.getWallpaperOption(),
        wallpaperDimAlpha = prefs.getWallpaperDimAlpha(),
        hasCustomWallpaperFile = prefs.hasCustomWallpaper(),
        launchOnBoot = prefs.isLaunchOnBootEnabled(),
        use24HourClock = prefs.is24HourClock(),
        adaptiveConfig = aiStorage.getActiveUiConfig(),
        aiSettings = aiStorage.getSettings(),
        aiUsage = aiStorage.getUsageStatsWithResets(),
        conversations = aiStorage.getConversations(),
        changeHistory = aiStorage.getChangeHistory(),
        dashboards = aiStorage.getDashboards(),
        activeDashboardId = aiStorage.getActiveDashboardId(),
        aiMemory = aiStorage.getMemory(),
      )
    )
  val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

  init {
    refreshApps()
    refreshIntelligenceState()
    if (aiStorage.isCompanionEnabled()) {
      startCompanionInternal()
    }
  }

  override fun onCleared() {
    companionServer.stop()
    super.onCleared()
  }

  fun refreshApps(changedPackage: String? = null) {
    if (changedPackage != null) iconCache.invalidate(changedPackage)
    viewModelScope.launch(Dispatchers.IO) {
      val bundle = repository.loadAll()
      val allVisible = bundle.pinnedApps + bundle.regularApps
      val usageMap = aiStorage.getAppUsageStats()
      val recent =
        allVisible
          .filter { (usageMap[it.packageName]?.lastLaunchedMs ?: 0L) > 0L }
          .sortedByDescending { usageMap[it.packageName]?.lastLaunchedMs ?: 0L }
          .take(5)

      val orderedRegular = applyAiPriorityWithoutOverridingManualPins(bundle.regularApps)

      _uiState.update { state ->
        state.copy(
          isLoading = false,
          pinnedApps = bundle.pinnedApps,
          regularApps = orderedRegular,
          recentApps = recent,
          hiddenApps = bundle.hiddenApps,
          vpnApps = bundle.vpnApps,
          quickSettings = bundle.quickSettings,
          hasCustomWallpaperFile = prefs.hasCustomWallpaper(),
        )
      }
      iconCache.prewarm(bundle.pinnedApps + orderedRegular, limit = 10)
      refreshContinueWatching(throttled = true)
    }
  }

  private fun applyAiPriorityWithoutOverridingManualPins(regular: List<AppItem>): List<AppItem> {
    val prioritized = _uiState.value.adaptiveConfig.prioritizedPackages
    if (prioritized.isEmpty()) return regular
    val rank = prioritized.withIndex().associate { it.value to it.index }
    return regular.sortedBy { rank[it.packageName] ?: Int.MAX_VALUE }
  }

  fun refreshIntelligenceState() {
    viewModelScope.launch(Dispatchers.IO) {
      val settings = aiStorage.getSettings()
      val plugins = pluginManager.loadPlugins(settings)
      val metrics = localEngine.inspectDeviceMetrics()
      val weather = pluginManager.fetchWeatherIfEnabled(plugins)

      _uiState.update {
        it.copy(
          aiSettings = settings,
          aiUsage = aiStorage.getUsageStatsWithResets(),
          plugins = plugins,
          deviceMetrics = metrics,
          weather = weather,
          dashboards = aiStorage.getDashboards(),
          aiMemory = aiStorage.getMemory(),
          changeHistory = aiStorage.getChangeHistory(),
        )
      }
      evaluateAdaptationIfIdle()
    }
  }

  fun refreshContinueWatching(throttled: Boolean = false) {
    val now = System.currentTimeMillis()
    if (throttled && (now - lastContinueWatchingRefreshMs) < 20_000L) return
    lastContinueWatchingRefreshMs = now
    viewModelScope.launch(Dispatchers.IO) {
      val state = _uiState.value
      val items =
        continueWatchingRepo.loadVerifiedItems(
          plugins = state.plugins.ifEmpty { pluginManager.loadPlugins(state.aiSettings) },
          installedApps = state.pinnedApps + state.regularApps,
        )
      _uiState.update { it.copy(continueWatching = items) }
    }
  }

  fun launchApp(app: AppItem) {
    val launched = repository.launchApp(app)
    if (launched) {
      aiStorage.recordAppLaunch(app.packageName)
    } else {
      postStatus("Unable to open ${app.displayLabel}")
    }
  }

  fun launchContinueWatchingItem(item: ContinueWatchingItem) {
    val deepLink = item.deepLinkUri
    if (!deepLink.isNullOrBlank()) {
      val intent =
        try {
          if (deepLink.startsWith("intent:", ignoreCase = true)) {
            Intent.parseUri(deepLink, Intent.URI_INTENT_SCHEME).apply {
              component = null
              selector = null
              addCategory(Intent.CATEGORY_BROWSABLE)
              if (!item.targetPackage.isNullOrBlank()) `package` = item.targetPackage
            }
          } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)).apply {
              if (!item.targetPackage.isNullOrBlank()) `package` = item.targetPackage
            }
          }
        } catch (_: Exception) {
          null
        }
      if (intent != null && repository.tryStartActivity(intent)) return
    }
    val pkg = item.targetPackage
    if (pkg != null) {
      val target =
        (_uiState.value.pinnedApps + _uiState.value.regularApps).firstOrNull {
          it.packageName == pkg
        }
      if (target != null) {
        launchApp(target)
        return
      }
    }
    postStatus("Install or open ${item.sourceName} to resume playback")
  }

  fun openAppOptions(app: AppItem) {
    _uiState.update {
      it.copy(selectedAppForOptions = app, isReorderMode = false, reorderingPackage = null)
    }
  }

  fun closeAppOptions() {
    _uiState.update { it.copy(selectedAppForOptions = null) }
  }

  fun togglePin(app: AppItem) {
    val currentPinned = prefs.getPinnedOrder().toMutableList()
    if (app.packageName in currentPinned) {
      currentPinned.remove(app.packageName)
      postStatus("Unpinned ${app.displayLabel}")
    } else {
      currentPinned.add(app.packageName)
      val mem = aiStorage.getMemory()
      aiStorage.saveMemory(mem.copy(favouriteApps = (mem.favouriteApps + app.packageName).distinct()))
      postStatus("Pinned ${app.displayLabel} to top row")
    }
    prefs.setPinnedOrder(currentPinned)
    _uiState.update { it.copy(selectedAppForOptions = null, aiMemory = aiStorage.getMemory()) }
    refreshApps()
  }

  fun openRenameDialog(app: AppItem) {
    _uiState.update { it.copy(selectedAppForOptions = null, renamingApp = app) }
  }

  fun closeRenameDialog() {
    _uiState.update { it.copy(renamingApp = null) }
  }

  fun renameApp(packageName: String, newLabel: String) {
    val names = prefs.getCustomNames().toMutableMap()
    val trimmed = newLabel.trim()
    if (trimmed.isEmpty()) names.remove(packageName) else names[packageName] = trimmed
    prefs.setCustomNames(names)
    _uiState.update { it.copy(renamingApp = null) }
    refreshApps()
  }

  fun resetAppName(packageName: String) {
    val names = prefs.getCustomNames().toMutableMap()
    names.remove(packageName)
    prefs.setCustomNames(names)
    _uiState.update { it.copy(renamingApp = null) }
    refreshApps()
  }

  fun hideApp(app: AppItem) {
    val hidden = prefs.getHiddenPackages().toMutableSet()
    hidden.add(app.packageName)
    prefs.setHiddenPackages(hidden)
    val pinned = prefs.getPinnedOrder().toMutableList()
    if (pinned.remove(app.packageName)) prefs.setPinnedOrder(pinned)
    _uiState.update { it.copy(selectedAppForOptions = null) }
    postStatus("${app.displayLabel} hidden")
    refreshApps()
  }

  fun unhideApp(packageName: String) {
    val hidden = prefs.getHiddenPackages().toMutableSet()
    hidden.remove(packageName)
    prefs.setHiddenPackages(hidden)
    refreshApps()
  }

  fun openAppInfo(app: AppItem) {
    _uiState.update { it.copy(selectedAppForOptions = null) }
    if (!repository.openAppInfo(app.packageName)) postStatus("App info unavailable on this device")
  }

  fun startReorder(app: AppItem) {
    _uiState.update {
      it.copy(selectedAppForOptions = null, isReorderMode = true, reorderingPackage = app.packageName)
    }
  }

  fun stopReorder() {
    _uiState.update { it.copy(isReorderMode = false, reorderingPackage = null) }
  }

  fun moveReorderingAppByOffset(offset: Int) {
    val state = _uiState.value
    val pkg = state.reorderingPackage ?: return
    val pinnedIdx = state.pinnedApps.indexOfFirst { it.packageName == pkg }
    if (pinnedIdx >= 0) {
      val target = (pinnedIdx + offset).coerceIn(0, state.pinnedApps.lastIndex)
      if (target == pinnedIdx) return
      val updated = state.pinnedApps.toMutableList()
      updated.add(target, updated.removeAt(pinnedIdx))
      prefs.setPinnedOrder(updated.map { it.packageName })
      _uiState.update { it.copy(pinnedApps = updated) }
      return
    }
    val regularIdx = state.regularApps.indexOfFirst { it.packageName == pkg }
    if (regularIdx >= 0) {
      val target = (regularIdx + offset).coerceIn(0, state.regularApps.lastIndex)
      if (target == regularIdx) return
      val updated = state.regularApps.toMutableList()
      updated.add(target, updated.removeAt(regularIdx))
      prefs.setCustomOrder(updated.map { it.packageName })
      _uiState.update { it.copy(regularApps = updated) }
    }
  }

  fun toggleQuickSettings(show: Boolean? = null) {
    _uiState.update {
      it.copy(
        showQuickSettings = show ?: !it.showQuickSettings,
        selectedAppForOptions = null,
        isReorderMode = false,
        reorderingPackage = null,
      )
    }
  }

  fun openAskLouisAi(show: Boolean) {
    _uiState.update {
      it.copy(
        showAskLouisAi = show,
        showQuickSettings = false,
        showAiHub = false,
        mediaQaAnswer = if (!show) null else it.mediaQaAnswer,
      )
    }
  }

  fun openAiHub(show: Boolean, tab: AiHubTab = _uiState.value.activeAiHubTab) {
    _uiState.update {
      it.copy(
        showAiHub = show,
        activeAiHubTab = tab,
        showQuickSettings = false,
        showAskLouisAi = false,
        connectionTestResult = null,
      )
    }
    if (show) refreshIntelligenceState()
  }

  fun selectAiHubTab(tab: AiHubTab) {
    _uiState.update { it.copy(activeAiHubTab = tab, connectionTestResult = null) }
  }

  fun openHiddenAppsDialog(show: Boolean) {
    _uiState.update { it.copy(showHiddenAppsDialog = show, showQuickSettings = false) }
  }

  fun openWallpaperDialog(show: Boolean) {
    _uiState.update { it.copy(showWallpaperDialog = show, showQuickSettings = false) }
  }

  fun closeVpnChooser() {
    _uiState.update { it.copy(showVpnChooserDialog = false) }
  }

  fun returnHome() {
    _uiState.update {
      it.copy(
        showQuickSettings = false,
        selectedAppForOptions = null,
        renamingApp = null,
        showHiddenAppsDialog = false,
        showWallpaperDialog = false,
        showVpnChooserDialog = false,
        showAskLouisAi = false,
        showAiHub = false,
        isReorderMode = false,
        reorderingPackage = null,
      )
    }
  }

  fun setWallpaperOption(option: WallpaperOption) {
    if (option == WallpaperOption.CUSTOM_IMAGE && !prefs.hasCustomWallpaper()) {
      postStatus("Select a custom photo first")
      return
    }
    prefs.setWallpaperOption(option)
    _uiState.update { it.copy(wallpaperOption = option) }
  }

  fun setWallpaperDimAlpha(alpha: Float) {
    val clamped = alpha.coerceIn(0f, 0.75f)
    prefs.setWallpaperDimAlpha(clamped)
    _uiState.update { it.copy(wallpaperDimAlpha = clamped) }
  }

  fun importCustomWallpaper(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      if (prefs.saveCustomWallpaperFromUri(uri)) {
        prefs.setWallpaperOption(WallpaperOption.CUSTOM_IMAGE)
        _uiState.update {
          it.copy(
            wallpaperOption = WallpaperOption.CUSTOM_IMAGE,
            hasCustomWallpaperFile = true,
            customWallpaperVersion = System.currentTimeMillis(),
            statusMessage = "Custom wallpaper applied",
          )
        }
      } else {
        postStatus("Could not load selected image")
      }
    }
  }

  fun setLaunchOnBoot(enabled: Boolean) {
    prefs.setLaunchOnBootEnabled(enabled)
    _uiState.update { it.copy(launchOnBoot = enabled) }
  }

  fun set24HourClock(enabled: Boolean) {
    prefs.set24HourClock(enabled)
    _uiState.update { it.copy(use24HourClock = enabled) }
  }

  // --- Ask Louis AI & Adaptive Config ---

  fun submitAskLouisAiPrompt(prompt: String) {
    val clean = prompt.trim()
    if (clean.isEmpty()) return
    _uiState.update { it.copy(aiBusy = true, mediaQaAnswer = null) }

    viewModelScope.launch(Dispatchers.IO) {
      val state = _uiState.value
      val allApps = state.pinnedApps + state.regularApps
      val installedSet = allApps.map { it.packageName }.toSet()
      val metrics = localEngine.inspectDeviceMetrics()

      val localFallback =
        localEngine.interpretPromptLocally(clean, state.adaptiveConfig, allApps)

      var proposed = localFallback
      var providerLabel = "Local Intelligence"
      var fromCache = false

      if (state.aiSettings.enabled) {
        val compactContext =
          localEngine.buildCompactContextJson(
            settings = state.aiSettings,
            allApps = allApps,
            currentConfig = state.adaptiveConfig,
            metrics = metrics,
          )
        val res =
          aiClient.generateConfigFromPrompt(
            settings = state.aiSettings,
            userPrompt = clean,
            compactContextJson = compactContext,
          )
        if (res.success) {
          proposed =
            ConfigValidator.parseAndValidate(
              rawJson = res.text,
              installedPackages = installedSet,
              fallback = localFallback,
            )
          providerLabel = state.aiSettings.provider.displayName
          fromCache = res.fromCache
        } else {
          postStatus("${res.errorMessage ?: "Provider unavailable"} — previewing local match")
        }
      }

      aiStorage.addConversation(
        AiConversationEntry(
          id = UUID.randomUUID().toString(),
          timestampMs = System.currentTimeMillis(),
          prompt = clean,
          responseSummary = proposed.summaryNote,
          providerName = providerLabel,
          fromCache = fromCache,
        )
      )

      val mem = aiStorage.getMemory()
      aiStorage.saveMemory(
        mem.copy(
          previousRequests = (listOf(clean) + mem.previousRequests).distinct().take(20),
          preferredDesigns = (listOf(proposed.themeName) + mem.preferredDesigns).distinct().take(15),
        )
      )

      _uiState.update {
        it.copy(
          aiBusy = false,
          previewConfig = proposed,
          previewSourcePrompt = clean,
          conversations = aiStorage.getConversations(),
          aiUsage = aiStorage.getUsageStatsWithResets(),
          aiMemory = aiStorage.getMemory(),
        )
      }
    }
  }

  fun askContinueWatchingQuestion(question: String) {
    val clean = question.trim()
    if (clean.isEmpty()) return
    _uiState.update { it.copy(aiBusy = true) }
    viewModelScope.launch(Dispatchers.IO) {
      val state = _uiState.value
      val answer =
        continueWatchingRepo.answerMediaQuestion(
          question = clean,
          settings = state.aiSettings,
          plugins = state.plugins,
          verifiedItems = state.continueWatching,
        )
      _uiState.update {
        it.copy(
          aiBusy = false,
          mediaQaAnswer = answer,
          aiUsage = aiStorage.getUsageStatsWithResets(),
        )
      }
    }
  }

  fun approvePreviewConfig() {
    val preview = _uiState.value.previewConfig ?: return
    val source = _uiState.value.previewSourcePrompt.ifBlank { "Ask Louis AI" }
    applyAdaptiveConfig(preview, source = "Ask Louis AI: $source")
    _uiState.update { it.copy(previewConfig = null, previewSourcePrompt = "") }
    postStatus("Applied ${preview.themeName}")
  }

  fun discardPreviewConfig() {
    _uiState.update { it.copy(previewConfig = null, previewSourcePrompt = "") }
  }

  fun savePreviewOrCurrentAsDashboard(name: String, schedule: DashboardSchedule = DashboardSchedule.MANUAL) {
    val cleanName = name.trim().ifEmpty { "Custom Dashboard" }
    val cfg = _uiState.value.previewConfig ?: _uiState.value.adaptiveConfig
    val id = "dash_${System.currentTimeMillis()}"
    val profile =
      DashboardProfile(
        id = id,
        name = cleanName,
        description = cfg.summaryNote,
        schedule = schedule,
        config = cfg,
        isBuiltIn = false,
      )
    aiStorage.saveCustomDashboard(profile)
    aiStorage.setActiveDashboardId(id)
    _uiState.update {
      it.copy(dashboards = aiStorage.getDashboards(), activeDashboardId = id)
    }
    postStatus("Saved dashboard: $cleanName")
  }

  fun createDashboardFromPrompt(name: String, prompt: String, schedule: DashboardSchedule) {
    val cleanName = name.trim().ifEmpty { "AI Dashboard" }
    val cleanPrompt = prompt.trim().ifEmpty { cleanName }
    val allApps = _uiState.value.pinnedApps + _uiState.value.regularApps
    val cfg = localEngine.interpretPromptLocally(cleanPrompt, AdaptiveUiConfig(), allApps)
    val id = "dash_${System.currentTimeMillis()}"
    val profile =
      DashboardProfile(
        id = id,
        name = cleanName,
        description = cfg.summaryNote,
        schedule = schedule,
        config = cfg,
        isBuiltIn = false,
      )
    aiStorage.saveCustomDashboard(profile)
    switchDashboard(id)
  }

  fun switchDashboard(dashboardId: String) {
    val dash = aiStorage.getDashboards().firstOrNull { it.id == dashboardId } ?: return
    aiStorage.setActiveDashboardId(dash.id)
    applyAdaptiveConfig(dash.config, source = "Dashboard: ${dash.name}")
    _uiState.update { it.copy(activeDashboardId = dash.id) }
    postStatus("Switched to ${dash.name}")
  }

  fun deleteDashboard(dashboardId: String) {
    aiStorage.deleteCustomDashboard(dashboardId)
    val nextId = if (_uiState.value.activeDashboardId == dashboardId) "default" else _uiState.value.activeDashboardId
    aiStorage.setActiveDashboardId(nextId)
    _uiState.update { it.copy(dashboards = aiStorage.getDashboards(), activeDashboardId = nextId) }
  }

  fun undoConfig() {
    if (undoStack.isEmpty()) return
    val current = _uiState.value.adaptiveConfig
    val previous = undoStack.removeLast()
    redoStack.addLast(current)
    persistAndApplyConfigOnly(previous)
    postStatus("Undid layout change")
  }

  fun redoConfig() {
    if (redoStack.isEmpty()) return
    val current = _uiState.value.adaptiveConfig
    val next = redoStack.removeLast()
    undoStack.addLast(current)
    persistAndApplyConfigOnly(next)
    postStatus("Redid layout change")
  }

  fun restoreDefaultConfig() {
    applyAdaptiveConfig(AdaptiveUiConfig(), source = "Restore Default")
    aiStorage.setActiveDashboardId("default")
    _uiState.update { it.copy(activeDashboardId = "default", previewConfig = null) }
    postStatus("Restored Apple TV Classic interface")
  }

  fun restoreConfigBackup() {
    val restored = aiStorage.restoreBackupUiConfig()
    persistAndApplyConfigOnly(restored)
    postStatus("Restored previous backup configuration")
  }

  private fun applyAdaptiveConfig(newConfig: AdaptiveUiConfig, source: String) {
    val current = _uiState.value.adaptiveConfig
    undoStack.addLast(current)
    if (undoStack.size > 15) undoStack.removeFirst()
    redoStack.clear()

    aiStorage.saveActiveUiConfig(newConfig, saveBackup = true)
    aiStorage.recordChangeHistory(
      AiChangeHistoryEntry(
        id = UUID.randomUUID().toString(),
        timestampMs = System.currentTimeMillis(),
        source = source,
        summary = "${newConfig.themeName} · ${newConfig.summaryNote}",
        configSnapshot = newConfig,
      )
    )
    newConfig.wallpaperId?.let { wpId ->
      val option = WallpaperOption.fromId(wpId)
      if (option != WallpaperOption.CUSTOM_IMAGE || prefs.hasCustomWallpaper()) {
        prefs.setWallpaperOption(option)
        _uiState.update { it.copy(wallpaperOption = option) }
      }
    }
    val priorityChanged = newConfig.prioritizedPackages != current.prioritizedPackages
    _uiState.update {
      it.copy(
        adaptiveConfig = newConfig,
        canUndoConfig = undoStack.isNotEmpty(),
        canRedoConfig = redoStack.isNotEmpty(),
        changeHistory = aiStorage.getChangeHistory(),
      )
    }
    if (priorityChanged) {
      refreshApps()
    }
  }

  private fun persistAndApplyConfigOnly(config: AdaptiveUiConfig) {
    val priorityChanged = config.prioritizedPackages != _uiState.value.adaptiveConfig.prioritizedPackages
    aiStorage.saveActiveUiConfig(config, saveBackup = false)
    _uiState.update {
      it.copy(
        adaptiveConfig = config,
        canUndoConfig = undoStack.isNotEmpty(),
        canRedoConfig = redoStack.isNotEmpty(),
      )
    }
    if (priorityChanged) {
      refreshApps()
    }
  }

  // --- AI Settings, Adaptation, Performance, Memory & Plugins ---

  fun updateAiSettings(updated: AiConfigSettings) {
    aiStorage.saveSettings(updated)
    _uiState.update {
      it.copy(
        aiSettings = updated,
        plugins = pluginManager.loadPlugins(updated),
      )
    }
  }

  fun saveProviderApiKey(provider: AiProviderType, key: String) {
    credentialVault.setSecret(CredentialVault.providerApiKeySlot(provider), key)
    _uiState.update { it.copy(plugins = pluginManager.loadPlugins(it.aiSettings)) }
    postStatus("Saved encrypted credentials for ${provider.displayName}")
  }

  fun testAiConnection() {
    _uiState.update { it.copy(aiBusy = true, connectionTestResult = "Testing connection...") }
    viewModelScope.launch(Dispatchers.IO) {
      val res = aiClient.testConnection(_uiState.value.aiSettings)
      val msg =
        if (res.success) "Connected (${res.latencyMs} ms)"
        else "Failed: ${res.errorMessage}"
      _uiState.update {
        it.copy(
          aiBusy = false,
          connectionTestResult = msg,
          aiUsage = aiStorage.getUsageStatsWithResets(),
        )
      }
    }
  }

  fun clearAiConversations() {
    aiStorage.clearConversations()
    _uiState.update { it.copy(conversations = emptyList()) }
    postStatus("Conversation history cleared")
  }

  fun resetAiPreferences() {
    aiStorage.resetAiPreferences()
    undoStack.clear()
    redoStack.clear()
    _uiState.update {
      it.copy(
        aiSettings = aiStorage.getSettings(),
        adaptiveConfig = AdaptiveUiConfig(),
        conversations = emptyList(),
        activeDashboardId = "default",
        canUndoConfig = false,
        canRedoConfig = false,
        pendingSuggestion = null,
      )
    }
    postStatus("AI preferences reset")
  }

  fun emergencyResetAll() {
    companionServer.stop()
    aiStorage.emergencyResetAll()
    credentialVault.clearAll()
    undoStack.clear()
    redoStack.clear()
    _uiState.update {
      it.copy(
        aiSettings = AiConfigSettings(),
        adaptiveConfig = AdaptiveUiConfig(),
        conversations = emptyList(),
        changeHistory = emptyList(),
        aiMemory = AiMemoryData(),
        dashboards = aiStorage.getDashboards(),
        activeDashboardId = "default",
        pendingSuggestion = null,
        companionRunning = false,
        canUndoConfig = false,
        canRedoConfig = false,
      )
    }
    postStatus("Emergency reset completed")
  }

  fun evaluateAdaptationIfIdle() {
    val state = _uiState.value
    if (
      state.isReorderMode ||
        state.showQuickSettings ||
        state.selectedAppForOptions != null ||
        state.showAskLouisAi ||
        state.showAiHub
    ) {
      return
    }
    val settings = state.aiSettings
    val minIntervalMs = settings.responseFrequency.minIntervalMinutes * 60_000L
    val now = System.currentTimeMillis()
    if (now - lastAutoEvalMs < minIntervalMs && minIntervalMs != Long.MAX_VALUE) {
      return
    }
    lastAutoEvalMs = now

    // Check scheduled dashboards first
    val cal = Calendar.getInstance()
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val isWeekend =
      cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
        cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    val matchedSchedule =
      when {
        isWeekend -> DashboardSchedule.WEEKEND
        hour in 6..11 -> DashboardSchedule.MORNING
        hour in 18..21 -> DashboardSchedule.EVENING
        hour >= 22 || hour < 6 -> DashboardSchedule.NIGHT
        else -> DashboardSchedule.MANUAL
      }
    if (
      settings.enabled &&
        settings.automationMode == AiAutomationMode.AUTONOMOUS &&
        matchedSchedule != DashboardSchedule.MANUAL
    ) {
      val scheduledDash =
        state.dashboards.firstOrNull { it.schedule == matchedSchedule && it.id != state.activeDashboardId }
      if (scheduledDash != null) {
        switchDashboard(scheduledDash.id)
        return
      }
    }

    val metrics = state.deviceMetrics ?: localEngine.inspectDeviceMetrics()
    val suggestion =
      localEngine.evaluateContextualAdaptation(
        settings = settings,
        currentConfig = state.adaptiveConfig,
        allApps = state.pinnedApps + state.regularApps,
        metrics = metrics,
      ) ?: return

    when (settings.automationMode) {
      AiAutomationMode.MANUAL -> Unit
      AiAutomationMode.SUGGESTIONS -> _uiState.update { it.copy(pendingSuggestion = suggestion) }
      AiAutomationMode.ADAPTIVE,
      AiAutomationMode.AUTONOMOUS -> {
        applyAdaptiveConfig(suggestion.proposedConfig, source = "Auto (${settings.automationMode.label})")
      }
    }
  }

  fun approvePendingSuggestion() {
    val s = _uiState.value.pendingSuggestion ?: return
    applyAdaptiveConfig(s.proposedConfig, source = "Approved: ${s.title}")
    _uiState.update { it.copy(pendingSuggestion = null) }
    postStatus("Applied ${s.title}")
  }

  fun dismissPendingSuggestion() {
    _uiState.update { it.copy(pendingSuggestion = null) }
  }

  fun setPerformanceProfile(profile: PerformanceProfile) {
    val current = _uiState.value.adaptiveConfig
    val next =
      when (profile) {
        PerformanceProfile.LITE_FIRESTICK ->
          current.copy(
            performanceProfile = profile,
            animationIntensity = AnimationIntensity.NONE,
            focusEffect = FocusEffectStyle.CRISP_RING,
            summaryNote = "Lite Fire Stick performance profile",
          )
        PerformanceProfile.BALANCED ->
          current.copy(
            performanceProfile = profile,
            animationIntensity = AnimationIntensity.SUBTLE,
            summaryNote = "Balanced performance profile",
          )
        PerformanceProfile.HIGH_FIDELITY ->
          current.copy(
            performanceProfile = profile,
            animationIntensity = AnimationIntensity.FULL,
            focusEffect = FocusEffectStyle.GLOW_AND_SCALE,
            summaryNote = "High fidelity profile",
          )
        PerformanceProfile.AUTO ->
          current.copy(performanceProfile = profile, summaryNote = "Auto performance profile")
      }
    if (profile == PerformanceProfile.LITE_FIRESTICK) {
      iconCache.clearAll()
    }
    applyAdaptiveConfig(next, source = "Performance Profile: ${profile.label}")
  }

  fun applySafeCacheOptimization() {
    iconCache.clearAll()
    val metrics = localEngine.inspectDeviceMetrics()
    _uiState.update { it.copy(deviceMetrics = metrics) }
    postStatus("Trimmed icon cache safely (apps, VPN & Alexa untouched)")
  }

  fun updateMemory(updated: AiMemoryData) {
    aiStorage.saveMemory(updated)
    _uiState.update { it.copy(aiMemory = updated) }
  }

  fun exportMemoryJson(): String = aiStorage.exportMemoryJson()

  fun clearAiMemory() {
    aiStorage.clearMemory()
    _uiState.update { it.copy(aiMemory = AiMemoryData()) }
    postStatus("AI memory cleared")
  }

  fun savePlugin(
    id: String,
    enabled: Boolean,
    endpoint: String,
    secondaryValue: String,
    secretToken: String?,
  ) {
    pluginManager.updatePlugin(id, enabled, endpoint, secondaryValue, secretToken)
    refreshIntelligenceState()
    refreshContinueWatching()
    postStatus("Saved plugin settings")
  }

  fun testPlugin(plugin: PluginConfig) {
    _uiState.update { it.copy(aiBusy = true) }
    viewModelScope.launch(Dispatchers.IO) {
      val msg = pluginManager.testPluginConnection(plugin)
      _uiState.update { state ->
        state.copy(
          aiBusy = false,
          plugins =
            state.plugins.map { if (it.id == plugin.id) it.copy(lastTestMessage = msg) else it },
        )
      }
    }
  }

  // --- Companion Server ---

  fun toggleCompanionServer(enable: Boolean) {
    aiStorage.setCompanionEnabled(enable)
    if (enable) startCompanionInternal()
    else {
      companionServer.stop()
      _uiState.update { it.copy(companionRunning = false, companionUrl = "", companionPin = "") }
    }
  }

  fun regenerateCompanionPin() {
    val pin = companionServer.regeneratePairingCredentials()
    _uiState.update { it.copy(companionPin = pin) }
    postStatus("New pairing PIN generated")
  }

  fun generateCompanionQrBitmap(): ImageBitmap? {
    val url = _uiState.value.companionUrl
    return if (url.isNotBlank()) companionServer.generateQrBitmap(url) else null
  }

  private fun startCompanionInternal() {
    val started = companionServer.start(viewModelScope)
    val ip = companionServer.getLocalIpAddress()
    val port = aiStorage.getCompanionPort()
    _uiState.update {
      it.copy(
        companionRunning = started,
        companionUrl = if (started) "http://$ip:$port" else "",
        companionPin = if (started) companionServer.getOrCreatePairingPin() else "",
      )
    }
  }

  override fun getStatusSummaryJson(): JSONObject {
    val state = _uiState.value
    return JSONObject().apply {
      put("themeName", state.adaptiveConfig.themeName)
      put("provider", state.aiSettings.provider.id)
      put("endpointUrl", state.aiSettings.endpointUrl)
      put("modelName", state.aiSettings.modelName)
      put("systemInstructions", state.aiSettings.systemInstructions)
      put("totalRequests", state.aiUsage.totalRequests)
      put("dailyTokens", state.aiUsage.dailyTokens)
      put(
        "dashboards",
        JSONArray().apply {
          state.dashboards.forEach { d ->
            put(JSONObject().put("id", d.id).put("name", d.name))
          }
        },
      )
      put(
        "apps",
        JSONArray().apply {
          (state.pinnedApps + state.regularApps).take(25).forEach { a ->
            put(
              JSONObject()
                .put("packageName", a.packageName)
                .put("label", a.displayLabel)
                .put("pinned", a.isPinned)
            )
          }
        },
      )
    }
  }

  override fun applyPromptFromCompanion(prompt: String): JSONObject {
    val allApps = _uiState.value.pinnedApps + _uiState.value.regularApps
    val cfg = localEngine.interpretPromptLocally(prompt, _uiState.value.adaptiveConfig, allApps)
    applyAdaptiveConfig(cfg, source = "Companion: $prompt")
    return JSONObject().put("ok", true).put("message", "Applied ${cfg.themeName}")
  }

  override fun switchDashboardFromCompanion(dashboardId: String): JSONObject {
    switchDashboard(dashboardId)
    return JSONObject().put("ok", true)
  }

  override fun togglePinFromCompanion(packageName: String): JSONObject {
    val app = (_uiState.value.pinnedApps + _uiState.value.regularApps).firstOrNull { it.packageName == packageName }
    if (app != null) togglePin(app)
    return JSONObject().put("ok", app != null)
  }

  override fun updateAiSettingsFromCompanion(payload: JSONObject): JSONObject {
    val current = _uiState.value.aiSettings
    val provider = AiProviderType.fromId(payload.optString("provider", current.provider.id))
    val candidateUrl =
      payload.optString("endpointUrl", current.endpointUrl).ifBlank { provider.defaultEndpoint }
    val allowLocalHttp =
      provider == AiProviderType.OLLAMA ||
        provider == AiProviderType.CUSTOM_OPENAI ||
        provider == AiProviderType.SECURE_BACKEND
    val check = com.example.ai.UrlPolicy.validateEndpoint(candidateUrl, allowLocalHttp)
    if (check is com.example.ai.UrlPolicy.Result.Invalid) {
      return JSONObject().put("ok", false).put("message", check.reason)
    }
    val validUrl = (check as com.example.ai.UrlPolicy.Result.Valid).normalizedUrl
    val updated =
      current.copy(
        provider = provider,
        endpointUrl = validUrl,
        modelName = payload.optString("modelName", current.modelName).ifBlank { provider.defaultModel },
        systemInstructions = payload.optString("systemInstructions", current.systemInstructions),
      )
    updateAiSettings(updated)
    val newKey = payload.optString("apiKey", "")
    if (newKey.isNotBlank()) saveProviderApiKey(provider, newKey)
    return JSONObject().put("ok", true).put("message", "Saved AI configuration")
  }

  // --- Quick Settings Execution ---

  fun executeQuickSetting(action: QuickSettingAction) {
    when (action.kind) {
      QuickSettingKind.SYSTEM_INTENT,
      QuickSettingKind.AMAZON_HOME -> {
        _uiState.update { it.copy(showQuickSettings = false) }
        val intent = action.intent
        if (intent == null || !repository.tryStartActivity(intent)) {
          postStatus("${action.title} is not supported on this device")
        }
      }
      QuickSettingKind.VPN_SHORTCUT -> {
        val vpnApps = _uiState.value.vpnApps
        if (vpnApps.isNotEmpty()) {
          _uiState.update { it.copy(showQuickSettings = false, showVpnChooserDialog = true) }
        } else if (action.intent != null) {
          _uiState.update { it.copy(showQuickSettings = false) }
          if (!repository.tryStartActivity(action.intent)) postStatus("VPN settings unavailable")
        }
      }
      QuickSettingKind.RESTART_DEVICE -> {
        _uiState.update { it.copy(showQuickSettings = false) }
        if (!repository.rebootDevice()) postStatus("Device restart requires system permission")
      }
    }
  }

  fun openSystemVpnSettings() {
    val vpnAction = _uiState.value.quickSettings.firstOrNull { it.id == "vpn" }
    _uiState.update { it.copy(showVpnChooserDialog = false) }
    val intent = vpnAction?.intent
    if (intent == null || !repository.tryStartActivity(intent)) postStatus("System VPN settings unavailable")
  }

  fun showStatus(message: String) = postStatus(message)

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  private fun postStatus(message: String) {
    _uiState.update { it.copy(statusMessage = message) }
  }
}
