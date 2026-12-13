package com.example.launcher

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.util.Locale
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
  private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _uiState =
    MutableStateFlow(
      LauncherUiState(sortOrder = loadSavedSortOrder())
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
      val apps = repository.loadAllApps()
      _uiState.update { state ->
        state.copy(
          isLoading = false,
          allApps = apps,
          visibleApps = sortApps(apps, state.sortOrder),
          userAppCount = apps.count { it.canUninstall },
        )
      }
    }
  }

  fun setSortOrder(order: AppSortOrder) {
    prefs.edit().putString(KEY_SORT_ORDER, order.name).apply()
    _uiState.update { state ->
      state.copy(
        sortOrder = order,
        visibleApps = sortApps(state.allApps, order),
      )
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

  internal fun sortApps(apps: List<AppItem>, order: AppSortOrder): List<AppItem> {
    val locale = Locale.getDefault()
    return when (order) {
      AppSortOrder.NAME_ASC ->
        apps.sortedBy { it.displayLabel.lowercase(locale) }
      AppSortOrder.NAME_DESC ->
        apps.sortedByDescending { it.displayLabel.lowercase(locale) }
      AppSortOrder.RECENTLY_INSTALLED ->
        apps.sortedWith(
          compareByDescending<AppItem> { it.firstInstallTime }
            .thenBy { it.displayLabel.lowercase(locale) }
        )
      AppSortOrder.RECENTLY_UPDATED ->
        apps.sortedWith(
          compareByDescending<AppItem> { it.lastUpdateTime }
            .thenBy { it.displayLabel.lowercase(locale) }
        )
      AppSortOrder.USER_APPS_FIRST ->
        apps.sortedWith(
          compareBy<AppItem> { !it.canUninstall }
            .thenBy { it.displayLabel.lowercase(locale) }
        )
    }
  }

  private fun loadSavedSortOrder(): AppSortOrder {
    val saved = prefs.getString(KEY_SORT_ORDER, null) ?: return AppSortOrder.NAME_ASC
    return AppSortOrder.entries.firstOrNull { it.name == saved } ?: AppSortOrder.NAME_ASC
  }

  companion object {
    private const val PREFS_NAME = "louis_tv_browser_prefs"
    private const val KEY_SORT_ORDER = "sort_order"
  }
}
