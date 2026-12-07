package com.example.ui

import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.ContinueWatchingItem
import com.example.ai.InterfaceDensity
import com.example.launcher.AiHubTab
import com.example.launcher.AppItem
import com.example.launcher.LauncherViewModel
import com.example.ui.ai.AiHubOverlay
import com.example.ui.ai.AskLouisAiOverlay
import com.example.ui.components.AppOptionsOverlay
import com.example.ui.components.AppTileCard
import com.example.ui.components.HiddenAppsDialog
import com.example.ui.components.QuickSettingsPanel
import com.example.ui.components.RenameAppDialog
import com.example.ui.components.TopBar
import com.example.ui.components.VpnChooserDialog
import com.example.ui.components.WallpaperBackground
import com.example.ui.components.WallpaperPickerDialog
import com.example.ui.components.parseSafeHexColor
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardFocused
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(viewModel: LauncherViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val adaptive = uiState.adaptiveConfig
  val accentColor = parseSafeHexColor(adaptive.accentColorHex, AccentBlue)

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
      uiState.showVpnChooserDialog ||
      uiState.showAskLouisAi ||
      uiState.showAiHub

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
              !uiState.showVpnChooserDialog &&
              !uiState.showAskLouisAi &&
              !uiState.showAiHub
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
    val columnCount = if (isCompactWidth) 3 else adaptive.gridColumns.coerceIn(3, 7)
    val horizontalPadding =
      when {
        isCompactWidth -> 18.dp
        adaptive.density == InterfaceDensity.COMPACT -> 30.dp
        else -> 44.dp
      }
    val verticalPadding =
      when {
        isCompactWidth -> 16.dp
        adaptive.density == InterfaceDensity.COMPACT -> 20.dp
        else -> 28.dp
      }
    val gridSpacing =
      when {
        isCompactWidth -> 14.dp
        adaptive.density == InterfaceDensity.COMPACT -> 16.dp
        else -> 22.dp
      }

    WallpaperBackground(
      wallpaperOption = uiState.wallpaperOption,
      dimAlpha = uiState.wallpaperDimAlpha,
      customWallpaperVersion = uiState.customWallpaperVersion,
      primaryBgHex = adaptive.backgroundPrimaryHex,
      secondaryBgHex = adaptive.backgroundSecondaryHex,
      accentHex = adaptive.accentColorHex,
    )

    val activeDashboardName =
      uiState.dashboards.firstOrNull { it.id == uiState.activeDashboardId }?.name
        ?: adaptive.themeName

    Column(
      modifier =
        Modifier.fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = horizontalPadding, vertical = verticalPadding)
    ) {
      TopBar(
        use24HourClock = uiState.use24HourClock,
        showClock = adaptive.showClock,
        isReorderMode = uiState.isReorderMode,
        isCompactWidth = isCompactWidth,
        activeDashboardName = activeDashboardName,
        accentColorHex = adaptive.accentColorHex,
        weather = uiState.weather,
        onOpenAskAi = { viewModel.openAskLouisAi(true) },
        onOpenDashboards = { viewModel.openAiHub(true, AiHubTab.DASHBOARDS) },
        onOpenQuickSettings = { viewModel.toggleQuickSettings(true) },
      )

      uiState.pendingSuggestion?.let { suggestion ->
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(PanelSurface)
              .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
              .padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("AI Suggestion: ${suggestion.title}", style = MaterialTheme.typography.titleMedium, color = accentColor, fontWeight = FontWeight.SemiBold)
            Text(suggestion.rationale, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { viewModel.approvePendingSuggestion() },
              colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = NavyDeepest),
              modifier = Modifier.defaultMinSize(minHeight = 44.dp),
            ) { Text("Apply") }
            OutlinedButton(
              onClick = { viewModel.dismissPendingSuggestion() },
              modifier = Modifier.defaultMinSize(minHeight = 44.dp),
            ) { Text("Dismiss") }
          }
        }
      }

      Spacer(modifier = Modifier.height(if (isCompactWidth) 14.dp else 20.dp))

      if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = accentColor)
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
        val allVisibleMap = (uiState.pinnedApps + uiState.regularApps).associateBy { it.packageName }
        var assignedFirstFocus = false

        LazyVerticalGrid(
          columns = GridCells.Fixed(columnCount),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(gridSpacing),
          verticalArrangement = Arrangement.spacedBy(gridSpacing),
          modifier = Modifier.fillMaxSize(),
        ) {
          adaptive.sectionOrder.forEach { sectionId ->
            when (sectionId) {
              "pinned" -> {
                if (uiState.pinnedApps.isNotEmpty()) {
                  item(span = { GridItemSpan(columnCount) }, key = "header_pinned") {
                    GridSectionTitle(title = stringResource(R.string.pinned_section_title))
                  }
                  val assignFirstHere = !assignedFirstFocus
                  if (assignFirstHere) assignedFirstFocus = true
                  itemsIndexed(
                    items = uiState.pinnedApps,
                    key = { _, app -> "pinned_${app.packageName}" },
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
                      adaptiveConfig = adaptive,
                      isReorderMode = uiState.isReorderMode,
                      isReorderingThis = isReorderingThis,
                      focusRequester = requester,
                      onLaunch = { viewModel.launchApp(app) },
                      onOpenOptions = { viewModel.openAppOptions(app) },
                      onReorderMove = { offset -> viewModel.moveReorderingAppByOffset(offset) },
                      onFinishReorder = { viewModel.stopReorder() },
                      onOpenQuickSettings = { viewModel.toggleQuickSettings(true) },
                    )
                  }
                }
              }

              "continue_watching" -> {
                if (adaptive.showContinueWatching && uiState.continueWatching.isNotEmpty()) {
                  item(span = { GridItemSpan(columnCount) }, key = "section_cw") {
                    ContinueWatchingSection(
                      items = uiState.continueWatching,
                      accentColor = accentColor,
                      onItemClick = { item -> viewModel.launchContinueWatchingItem(item) },
                      onAskAiClick = { viewModel.openAskLouisAi(true) },
                    )
                  }
                }
              }

              "recent" -> {
                if (adaptive.showRecentRow && uiState.recentApps.isNotEmpty()) {
                  item(span = { GridItemSpan(columnCount) }, key = "header_recent") {
                    GridSectionTitle(title = "Recently Used", modifier = Modifier.padding(top = 4.dp))
                  }
                  itemsIndexed(
                    items = uiState.recentApps.take(columnCount),
                    key = { _, app -> "recent_${app.packageName}" },
                  ) { _, app ->
                    AppTileCard(
                      app = app,
                      iconCache = viewModel.iconCache,
                      columnCount = columnCount,
                      adaptiveConfig = adaptive,
                      isReorderMode = false,
                      isReorderingThis = false,
                      onLaunch = { viewModel.launchApp(app) },
                      onOpenOptions = { viewModel.openAppOptions(app) },
                      onReorderMove = {},
                      onFinishReorder = {},
                      onOpenQuickSettings = { viewModel.toggleQuickSettings(true) },
                    )
                  }
                }
              }

              "categories" -> {
                adaptive.categories.forEach { cat ->
                  val catApps = cat.packageNames.mapNotNull { allVisibleMap[it] }
                  if (catApps.isNotEmpty()) {
                    item(span = { GridItemSpan(columnCount) }, key = "header_cat_${cat.id}") {
                      GridSectionTitle(title = cat.title, modifier = Modifier.padding(top = 4.dp))
                    }
                    itemsIndexed(
                      items = catApps,
                      key = { _, app -> "cat_${cat.id}_${app.packageName}" },
                    ) { _, app ->
                      AppTileCard(
                        app = app,
                        iconCache = viewModel.iconCache,
                        columnCount = columnCount,
                        adaptiveConfig = adaptive,
                        isReorderMode = false,
                        isReorderingThis = false,
                        onLaunch = { viewModel.launchApp(app) },
                        onOpenOptions = { viewModel.openAppOptions(app) },
                        onReorderMove = {},
                        onFinishReorder = {},
                        onOpenQuickSettings = { viewModel.toggleQuickSettings(true) },
                      )
                    }
                  }
                }
              }

              "apps" -> {
                if (uiState.regularApps.isNotEmpty()) {
                  if (uiState.pinnedApps.isNotEmpty()) {
                    item(span = { GridItemSpan(columnCount) }, key = "header_all_apps") {
                      GridSectionTitle(
                        title = stringResource(R.string.all_apps_section_title),
                        modifier = Modifier.padding(top = 6.dp),
                      )
                    }
                  }
                  val assignFirstHere = !assignedFirstFocus
                  if (assignFirstHere) assignedFirstFocus = true
                  itemsIndexed(
                    items = uiState.regularApps,
                    key = { _, app -> "app_${app.packageName}" },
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
                      adaptiveConfig = adaptive,
                      isReorderMode = uiState.isReorderMode,
                      isReorderingThis = isReorderingThis,
                      focusRequester = requester,
                      onLaunch = { viewModel.launchApp(app) },
                      onOpenOptions = { viewModel.openAppOptions(app) },
                      onReorderMove = { offset -> viewModel.moveReorderingAppByOffset(offset) },
                      onFinishReorder = { viewModel.stopReorder() },
                      onOpenQuickSettings = { viewModel.toggleQuickSettings(true) },
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    AnimatedVisibility(
      visible = uiState.statusMessage != null,
      enter = fadeIn(),
      exit = fadeOut(),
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
      enter = fadeIn() + slideInHorizontally { it / 3 },
      exit = fadeOut() + slideOutHorizontally { it / 3 },
    ) {
      QuickSettingsPanel(
        quickSettings = uiState.quickSettings,
        hiddenCount = uiState.hiddenApps.size,
        wallpaperOption = uiState.wallpaperOption,
        use24HourClock = uiState.use24HourClock,
        launchOnBoot = uiState.launchOnBoot,
        aiEnabled = uiState.aiSettings.enabled,
        onExecuteQuickSetting = { action -> viewModel.executeQuickSetting(action) },
        onOpenAskAi = { viewModel.openAskLouisAi(true) },
        onOpenAiHub = { tab -> viewModel.openAiHub(true, tab) },
        onOpenWallpaperDialog = { viewModel.openWallpaperDialog(true) },
        onOpenHiddenAppsDialog = { viewModel.openHiddenAppsDialog(true) },
        onToggle24HourClock = { viewModel.set24HourClock(!uiState.use24HourClock) },
        onToggleLaunchOnBoot = { viewModel.setLaunchOnBoot(!uiState.launchOnBoot) },
        onRefreshApps = { viewModel.refreshApps() },
        onDismiss = { viewModel.toggleQuickSettings(false) },
      )
    }

    if (uiState.showAskLouisAi) {
      AskLouisAiOverlay(
        currentConfig = adaptive,
        previewConfig = uiState.previewConfig,
        mediaQaAnswer = uiState.mediaQaAnswer,
        isBusy = uiState.aiBusy,
        canUndo = uiState.canUndoConfig,
        canRedo = uiState.canRedoConfig,
        onSubmitCustomizePrompt = { viewModel.submitAskLouisAiPrompt(it) },
        onSubmitMediaQuestion = { viewModel.askContinueWatchingQuestion(it) },
        onApprovePreview = { viewModel.approvePreviewConfig() },
        onDiscardPreview = { viewModel.discardPreviewConfig() },
        onSaveAsDashboard = { name -> viewModel.savePreviewOrCurrentAsDashboard(name) },
        onUndo = { viewModel.undoConfig() },
        onRedo = { viewModel.redoConfig() },
        onRestoreDefault = { viewModel.restoreDefaultConfig() },
        onDismiss = { viewModel.openAskLouisAi(false) },
      )
    }

    if (uiState.showAiHub) {
      AiHubOverlay(
        uiState = uiState,
        viewModel = viewModel,
        onDismiss = { viewModel.openAiHub(false) },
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
private fun ContinueWatchingSection(
  items: List<ContinueWatchingItem>,
  accentColor: androidx.compose.ui.graphics.Color,
  onItemClick: (ContinueWatchingItem) -> Unit,
  onAskAiClick: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      GridSectionTitle(title = "Continue Watching", modifier = Modifier.weight(1f))
      OutlinedButton(
        onClick = onAskAiClick,
        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
      ) {
        Text("Ask What to Watch", style = MaterialTheme.typography.labelLarge)
      }
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      items(items, key = { it.id }) { item ->
        var focused by remember { mutableStateOf(false) }
        Column(
          modifier =
            Modifier.width(240.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(if (focused) NavyCardFocused else NavyCard)
              .border(
                if (focused) 2.dp else 1.dp,
                if (focused) FocusRingWhite else PanelBorder,
                RoundedCornerShape(16.dp),
              )
              .onFocusChanged { focused = it.isFocused }
              .clickable { onItemClick(item) }
              .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "${item.sourceName} · ${item.mediaType}",
            style = MaterialTheme.typography.labelLarge,
            color = accentColor,
          )
          Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          item.progressPercent?.let { pct ->
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
              progress = { (pct / 100f).coerceIn(0f, 1f) },
              color = accentColor,
              trackColor = PanelBorder,
              modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
            )
          }
        }
      }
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
    style = MaterialTheme.typography.titleLarge,
    fontWeight = FontWeight.SemiBold,
    color = TextPrimary.copy(alpha = 0.88f),
    modifier = modifier.padding(start = 2.dp, bottom = 2.dp),
  )
}
