package com.example.launcher

import androidx.compose.runtime.Immutable

enum class AppSortOrder(val label: String) {
  NAME_ASC("A–Z"),
  NAME_DESC("Z–A"),
  RECENTLY_INSTALLED("Recently Installed"),
  RECENTLY_UPDATED("Recently Updated"),
  USER_APPS_FIRST("User Apps First"),
}

@Immutable
data class AppItem(
  val packageName: String,
  val activityName: String,
  val displayLabel: String,
  val isLeanback: Boolean,
  val isSystem: Boolean,
  val isUpdatedSystemApp: Boolean,
  val isSideloaded: Boolean,
  val firstInstallTime: Long = 0L,
  val lastUpdateTime: Long = 0L,
) {
  val canUninstall: Boolean
    get() = !isSystem || isUpdatedSystemApp
}

@Immutable
data class LauncherUiState(
  val isLoading: Boolean = true,
  val allApps: List<AppItem> = emptyList(),
  val visibleApps: List<AppItem> = emptyList(),
  val userAppCount: Int = 0,
  val sortOrder: AppSortOrder = AppSortOrder.NAME_ASC,
  val statusMessage: String? = null,
)
