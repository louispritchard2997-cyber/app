package com.example.ui

import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.launcher.AppItem
import com.example.launcher.LauncherViewModel
import com.example.ui.components.AppOptionsOverlay
import com.example.ui.components.AppTileCard
import com.example.ui.components.HiddenAppsDialog
import com.example.ui.components.QuickSettingsPanel
import com.example.ui.components.RenameAppDialog
import com.example.ui.components.TopBar
import com.example.ui.components.VpnChooserDialog
import com.example.ui.components.WallpaperBackground
import com.example.ui.components.WallpaperPickerDialog
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(viewModel: LauncherViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  val onLaunchApp = remember(viewModel) { { app: AppItem -> viewModel.launchApp(app) } }
  val onOpenAppOptions = remember(viewModel) { { app: AppItem -> viewModel.openAppOptions(app) } }
  val onReorderMove = remember(viewModel) { { offset: Int -> viewModel.moveReorderingAppByOffset(offset) } }
  val onFinishReorder = remember(viewModel) { { viewModel.stopReorder() } }
  val onOpenQuickSettings = remember(viewModel) { { viewModel.toggleQuickSettings(true) } }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
      onResult = { uri -> if (uri != null) viewModel.importCustomWallpaper(uri) },
    )

  val openDocFallbackLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument(),
      onResult = { uri -> if (uri != null) viewModel.importCustomWallpaper(uri) },
    )

  val hasAnyModalOpen =
    uiState.showQuickSettings ||
      uiState.selectedAppForOptions != null ||
      uiState.renamingApp != null ||
      uiState.showHiddenAppsDialog ||
      uiState.showWallpaperDialog ||
      uiState.showVpnChooserDialog

  BackHandler(enabled = !hasAnyModalOpen) {
    if (uiState.isReorderMode) {
      viewModel.stopReorder()
    }
  }

  LaunchedEffect(uiState.statusMessage) {
    if (uiState.statusMessage != null) {
      delay(2400L)
      viewModel.clearStatusMessage()
    }
  }

  val firstTileFocusRequester = remember { FocusRequester() }
  val firstAppPackage =
    uiState.pinnedApps.firstOrNull()?.packageName ?: uiState.regularApps.firstOrNull()?.packageName

  LaunchedEffect(uiState.isLoading, firstAppPackage, hasAnyModalOpen) {
    if (!uiState.isLoading && firstAppPackage != null && !hasAnyModalOpen) {
      try {
        firstTileFocusRequester.requestFocus()
      } catch (_: Exception) {
      }
    }
  }

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .onPreviewKeyEvent { keyEvent ->
          val code = keyEvent.nativeKeyEvent.keyCode
          if (
            (code == NativeKeyEvent.KEYCODE_MENU || code == NativeKeyEvent.KEYCODE_SETTINGS) &&
              uiState.selectedAppForOptions == null &&
              uiState.renamingApp == null &&
              !uiState.showHiddenAppsDialog &&
              !uiState.showWallpaperDialog &&
              !uiState.showVpnChooserDialog
          ) {
            if (keyEvent.type == KeyEventType.KeyUp) {
              viewModel.toggleQuickSettings()
            }
            true
          } else {
            false
          }
        }
  ) {
    val isCompactWidth = maxWidth < 600.dp
    val columnCount = if (isCompactWidth) 3 else 5
    val horizontalPadding = if (isCompactWidth) 16.dp else 44.dp
    val verticalPadding = if (isCompactWidth) 14.dp else 24.dp
    val gridSpacing = if (isCompactWidth) 14.dp else 20.dp

    WallpaperBackground(
      wallpaperOption = uiState.wallpaperOption,
      dimAlpha = uiState.wallpaperDimAlpha,
      customWallpaperVersion = uiState.customWallpaperVersion,
    )

    Column(
      modifier =
        Modifier.fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = horizontalPadding, vertical = verticalPadding)
    ) {
      TopBar(
        use24HourClock = uiState.use24HourClock,
        isReorderMode = uiState.isReorderMode,
        isCompactWidth = isCompactWidth,
        onOpenQuickSettings = onOpenQuickSettings,
      )

      Spacer(modifier = Modifier.height(if (isCompactWidth) 12.dp else 18.dp))

      if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = AccentBlue)
        }
      } else if (uiState.pinnedApps.isEmpty() && uiState.regularApps.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(R.string.no_apps_found),
            style = MaterialTheme.typography.titleLarge,
            color = TextSecondary,
          )
        }
      } else {
        var assignedFirstFocus = false

        LazyVerticalGrid(
          columns = GridCells.Fixed(columnCount),
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(gridSpacing),
          verticalArrangement = Arrangement.spacedBy(gridSpacing),
          modifier = Modifier.fillMaxSize(),
        ) {
          if (uiState.pinnedApps.isNotEmpty()) {
            item(
              span = { GridItemSpan(columnCount) },
              key = "header_pinned",
              contentType = { "header" },
            ) {
              GridSectionTitle(title = "Favorites")
            }
            assignedFirstFocus = true
            itemsIndexed(
              items = uiState.pinnedApps,
              key = { _, app -> "pinned_${app.packageName}" },
              contentType = { _, _ -> "app_tile" },
            ) { index, app ->
              val isReorderingThis =
                uiState.isReorderMode && uiState.reorderingPackage == app.packageName
              val requester =
                when {
                  isReorderingThis -> remember(app.packageName) { FocusRequester() }
                  index == 0 -> firstTileFocusRequester
                  else -> null
                }
              AppTileCard(
                app = app,
                iconCache = viewModel.iconCache,
                columnCount = columnCount,
                isReorderMode = uiState.isReorderMode,
                isReorderingThis = isReorderingThis,
                focusRequester = requester,
                onLaunch = onLaunchApp,
                onOpenOptions = onOpenAppOptions,
                onReorderMove = onReorderMove,
                onFinishReorder = onFinishReorder,
                onOpenQuickSettings = onOpenQuickSettings,
              )
            }
          }

          if (uiState.regularApps.isNotEmpty()) {
            if (uiState.pinnedApps.isNotEmpty()) {
              item(
                span = { GridItemSpan(columnCount) },
                key = "header_all_apps",
                contentType = { "header" },
              ) {
                GridSectionTitle(
                  title = stringResource(R.string.all_apps_section_title),
                  modifier = Modifier.padding(top = 6.dp),
                )
              }
            }
            val assignFirstHere = !assignedFirstFocus
            itemsIndexed(
              items = uiState.regularApps,
              key = { _, app -> "app_${app.packageName}" },
              contentType = { _, _ -> "app_tile" },
            ) { index, app ->
              val isReorderingThis =
                uiState.isReorderMode && uiState.reorderingPackage == app.packageName
              val requester =
                when {
                  isReorderingThis -> remember(app.packageName) { FocusRequester() }
                  assignFirstHere && index == 0 -> firstTileFocusRequester
                  else -> null
                }
              AppTileCard(
                app = app,
                iconCache = viewModel.iconCache,
                columnCount = columnCount,
                isReorderMode = uiState.isReorderMode,
                isReorderingThis = isReorderingThis,
                focusRequester = requester,
                onLaunch = onLaunchApp,
                onOpenOptions = onOpenAppOptions,
                onReorderMove = onReorderMove,
                onFinishReorder = onFinishReorder,
                onOpenQuickSettings = onOpenQuickSettings,
              )
            }
          }
        }
      }
    }

    AnimatedVisibility(
      visible = uiState.statusMessage != null,
      enter = fadeIn(tween(80)),
      exit = fadeOut(tween(70)),
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(bottom = 24.dp),
    ) {
      uiState.statusMessage?.let { msg ->
        Box(
          modifier =
            Modifier.clip(CircleShape)
              .background(PanelSurface)
              .border(1.dp, PanelBorder, CircleShape)
              .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
          Text(text = msg, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }
      }
    }

    AnimatedVisibility(
      visible = uiState.showQuickSettings,
      enter = fadeIn(tween(80)),
      exit = fadeOut(tween(70)),
    ) {
      QuickSettingsPanel(
        quickSettings = uiState.quickSettings,
        hiddenCount = uiState.hiddenApps.size,
        wallpaperOption = uiState.wallpaperOption,
        use24HourClock = uiState.use24HourClock,
        launchOnBoot = uiState.launchOnBoot,
        onExecuteQuickSetting = { action -> viewModel.executeQuickSetting(action) },
        onOpenWallpaperDialog = { viewModel.openWallpaperDialog(true) },
        onOpenHiddenAppsDialog = { viewModel.openHiddenAppsDialog(true) },
        onToggle24HourClock = { viewModel.set24HourClock(!uiState.use24HourClock) },
        onToggleLaunchOnBoot = { viewModel.setLaunchOnBoot(!uiState.launchOnBoot) },
        onRefreshApps = { viewModel.refreshApps() },
        onDismiss = { viewModel.toggleQuickSettings(false) },
      )
    }

    uiState.selectedAppForOptions?.let { selectedApp ->
      AppOptionsOverlay(
        app = selectedApp,
        onOpen = {
          viewModel.closeAppOptions()
          viewModel.launchApp(selectedApp)
        },
        onTogglePin = { viewModel.togglePin(selectedApp) },
        onRename = { viewModel.openRenameDialog(selectedApp) },
        onReorder = { viewModel.startReorder(selectedApp) },
        onHide = { viewModel.hideApp(selectedApp) },
        onAppInfo = { viewModel.openAppInfo(selectedApp) },
        onDismiss = { viewModel.closeAppOptions() },
      )
    }

    uiState.renamingApp?.let { app ->
      RenameAppDialog(
        app = app,
        onSave = { newName -> viewModel.renameApp(app.packageName, newName) },
        onReset = { viewModel.resetAppName(app.packageName) },
        onDismiss = { viewModel.closeRenameDialog() },
      )
    }

    if (uiState.showHiddenAppsDialog) {
      HiddenAppsDialog(
        hiddenApps = uiState.hiddenApps,
        onUnhide = { pkg -> viewModel.unhideApp(pkg) },
        onDismiss = { viewModel.openHiddenAppsDialog(false) },
      )
    }

    if (uiState.showWallpaperDialog) {
      WallpaperPickerDialog(
        selectedOption = uiState.wallpaperOption,
        dimAlpha = uiState.wallpaperDimAlpha,
        hasCustomWallpaper = uiState.hasCustomWallpaperFile,
        onSelectOption = { option -> viewModel.setWallpaperOption(option) },
        onPickCustomPhoto = {
          try {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          } catch (_: Exception) {
            try {
              openDocFallbackLauncher.launch(arrayOf("image/*"))
            } catch (_: Exception) {
              viewModel.showStatus("No image picker app available on this Fire TV")
            }
          }
        },
        onCycleDim = {
          val nextDim =
            when {
              uiState.wallpaperDimAlpha < 0.2f -> 0.25f
              uiState.wallpaperDimAlpha < 0.4f -> 0.45f
              uiState.wallpaperDimAlpha < 0.6f -> 0.65f
              else -> 0.10f
            }
          viewModel.setWallpaperDimAlpha(nextDim)
        },
        onDismiss = { viewModel.openWallpaperDialog(false) },
      )
    }

    if (uiState.showVpnChooserDialog) {
      val hasSystemVpn = uiState.quickSettings.any { it.id == "vpn" && it.intent != null }
      VpnChooserDialog(
        vpnApps = uiState.vpnApps,
        hasSystemVpnSettings = hasSystemVpn,
        onLaunchVpnApp = { app ->
          viewModel.closeVpnChooser()
          viewModel.launchApp(app)
        },
        onOpenSystemVpnSettings = { viewModel.openSystemVpnSettings() },
        onDismiss = { viewModel.closeVpnChooser() },
      )
    }
  }
}

@Composable
private fun GridSectionTitle(
  title: String,
  modifier: Modifier = Modifier,
) {
  Text(
    text = title,
    style =
      MaterialTheme.typography.titleMedium.copy(
        fontSize = 15.sp,
        letterSpacing = 0.3.sp,
      ),
    fontWeight = FontWeight.SemiBold,
    color = TextPrimary.copy(alpha = 0.86f),
    modifier = modifier.padding(start = 4.dp, bottom = 2.dp),
  )
}
