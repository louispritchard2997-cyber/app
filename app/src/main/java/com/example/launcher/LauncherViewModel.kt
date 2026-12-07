package com.example.launcher

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
  val prefs = PreferencesStore(application)
  val iconCache = AppIconCache(application)
  private val repository = AppRepository(application, prefs)

  private val _uiState =
    MutableStateFlow(
      LauncherUiState(
        wallpaperOption = prefs.getWallpaperOption(),
        wallpaperDimAlpha = prefs.getWallpaperDimAlpha(),
        hasCustomWallpaperFile = prefs.hasCustomWallpaper(),
        launchOnBoot = prefs.isLaunchOnBootEnabled(),
        use24HourClock = prefs.is24HourClock(),
      )
    )
  val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

  init {
    refreshApps()
  }

  fun refreshApps(changedPackage: String? = null) {
    if (changedPackage != null) {
      iconCache.invalidate(changedPackage)
    }
    viewModelScope.launch(Dispatchers.IO) {
      val bundle = repository.loadAll()
      _uiState.update { state ->
        state.copy(
          isLoading = false,
          pinnedApps = bundle.pinnedApps,
          regularApps = bundle.regularApps,
          hiddenApps = bundle.hiddenApps,
          vpnApps = bundle.vpnApps,
          quickSettings = bundle.quickSettings,
          hasCustomWallpaperFile = prefs.hasCustomWallpaper(),
        )
      }
    }
  }

  fun launchApp(app: AppItem) {
    val launched = repository.launchApp(app)
    if (!launched) {
      postStatus("Unable to open ${app.displayLabel}")
    }
  }

  fun openAppOptions(app: AppItem) {
    _uiState.update {
      it.copy(
        selectedAppForOptions = app,
        isReorderMode = false,
        reorderingPackage = null,
      )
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
      postStatus("Pinned ${app.displayLabel} to top row")
    }
    prefs.setPinnedOrder(currentPinned)
    _uiState.update { it.copy(selectedAppForOptions = null) }
    refreshApps()
  }

  fun openRenameDialog(app: AppItem) {
    _uiState.update { it.copy(selectedAppForOptions = null, renamingApp = app) }
  }

  fun closeRenameDialog() {
    _uiState.update { it.copy(renamingApp = null) }
  }

  fun renameApp(packageName: String, newLabel: String) {
    val trimmed = newLabel.trim()
    val names = prefs.getCustomNames().toMutableMap()
    if (trimmed.isEmpty()) {
      names.remove(packageName)
    } else {
      names[packageName] = trimmed
    }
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
    if (pinned.remove(app.packageName)) {
      prefs.setPinnedOrder(pinned)
    }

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
    if (!repository.openAppInfo(app.packageName)) {
      postStatus("App info unavailable on this device")
    }
  }

  fun startReorder(app: AppItem) {
    _uiState.update {
      it.copy(
        selectedAppForOptions = null,
        isReorderMode = true,
        reorderingPackage = app.packageName,
      )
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
      val item = updated.removeAt(pinnedIdx)
      updated.add(target, item)
      prefs.setPinnedOrder(updated.map { it.packageName })
      _uiState.update { it.copy(pinnedApps = updated) }
      return
    }

    val regularIdx = state.regularApps.indexOfFirst { it.packageName == pkg }
    if (regularIdx >= 0) {
      val target = (regularIdx + offset).coerceIn(0, state.regularApps.lastIndex)
      if (target == regularIdx) return
      val updated = state.regularApps.toMutableList()
      val item = updated.removeAt(regularIdx)
      updated.add(target, item)
      prefs.setCustomOrder(updated.map { it.packageName })
      _uiState.update { it.copy(regularApps = updated) }
    }
  }

  fun toggleQuickSettings(show: Boolean? = null) {
    _uiState.update { state ->
      val next = show ?: !state.showQuickSettings
      state.copy(
        showQuickSettings = next,
        selectedAppForOptions = null,
        isReorderMode = false,
        reorderingPackage = null,
      )
    }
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
      val saved = prefs.saveCustomWallpaperFromUri(uri)
      if (saved) {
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
          if (!repository.tryStartActivity(action.intent)) {
            postStatus("VPN settings unavailable")
          }
        }
      }
      QuickSettingKind.RESTART_DEVICE -> {
        _uiState.update { it.copy(showQuickSettings = false) }
        if (!repository.rebootDevice()) {
          postStatus("Device restart requires system permission")
        }
      }
    }
  }

  fun openSystemVpnSettings() {
    val vpnAction = _uiState.value.quickSettings.firstOrNull { it.id == "vpn" }
    _uiState.update { it.copy(showVpnChooserDialog = false) }
    val intent = vpnAction?.intent
    if (intent == null || !repository.tryStartActivity(intent)) {
      postStatus("System VPN settings unavailable")
    }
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
        isReorderMode = false,
        reorderingPackage = null,
      )
    }
  }

  fun showStatus(message: String) {
    postStatus(message)
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  private fun postStatus(message: String) {
    _uiState.update { it.copy(statusMessage = message) }
  }
}
