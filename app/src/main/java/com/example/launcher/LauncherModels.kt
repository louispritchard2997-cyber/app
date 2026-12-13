package com.example.launcher

import androidx.compose.runtime.Immutable

@Immutable
data class AppItem(
  val packageName: String,
  val activityName: String,
  val displayLabel: String,
  val isLeanback: Boolean,
  val isSystem: Boolean,
  val isUpdatedSystemApp: Boolean,
  val isSideloaded: Boolean,
) {
  val canUninstall: Boolean
    get() = !isSystem || isUpdatedSystemApp
}

@Immutable
data class LauncherUiState(
  val isLoading: Boolean = true,
  val apps: List<AppItem> = emptyList(),
  val statusMessage: String? = null,
)
