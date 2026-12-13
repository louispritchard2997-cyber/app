package com.example.launcher

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LauncherViewModel(
  application: Application,
) : AndroidViewModel(application) {
  val iconCache = AppIconCache(application)
  private val repository = AppRepository(application)

  private val _uiState = MutableStateFlow(LauncherUiState())
  val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

  init {
    refreshApps()
  }

  fun refreshApps(changedPackage: String? = null) {
    if (changedPackage != null) {
      iconCache.invalidate(changedPackage)
    }
    viewModelScope.launch(Dispatchers.IO) {
      val apps = repository.loadAllApps()
      _uiState.update { state ->
        state.copy(isLoading = false, apps = apps)
      }
    }
  }

  fun openApp(app: AppItem) {
    if (!repository.launchApp(app)) {
      _uiState.update { it.copy(statusMessage = "Unable to open ${app.displayLabel}") }
    }
  }

  fun uninstallApp(app: AppItem) {
    if (!app.canUninstall) {
      _uiState.update {
        it.copy(statusMessage = "${app.displayLabel} is a system app and cannot be uninstalled")
      }
      return
    }
    if (!repository.uninstallApp(app)) {
      _uiState.update { it.copy(statusMessage = "Unable to uninstall ${app.displayLabel}") }
    }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }
}
