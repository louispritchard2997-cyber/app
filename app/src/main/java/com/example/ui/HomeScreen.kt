package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private object ContinueWatchingArtworkCache {
  private val cache = LruCache<String, ImageBitmap>(16)
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .build()

  fun getCached(url: String): ImageBitmap? = cache.get(url)

  suspend fun load(context: android.content.Context, url: String): ImageBitmap? {
    cache.get(url)?.let { return it }
    return withContext(Dispatchers.IO) {
      val bmp =
        try {
          val decodeOpts =
            BitmapFactory.Options().apply {
              inPreferredConfig = Bitmap.Config.RGB_565
            }
          if (url.startsWith("content://")) {
            context.contentResolver.openInputStream(Uri.parse(url))?.use { stream ->
              BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
          } else if (url.startsWith("https://") || url.startsWith("http://")) {
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
              if (resp.isSuccessful) {
                resp.body?.bytes()?.let { bytes ->
                  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                  BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                  var sample = 1
                  while (bounds.outWidth / (sample * 2) >= 544 && bounds.outHeight / (sample * 2) >= 304) {
                    sample *= 2
                  }
                  decodeOpts.inSampleSize = sample
                  BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                }
              } else null
            }
          } else null
        } catch (_: Exception) {
          null
        }
      bmp?.asImageBitmap()?.also { cache.put(url, it) }
    }
  }
}

@Composable
fun HomeScreen(viewModel: LauncherViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val adaptive = uiState.adaptiveConfig
  val accentColor = remember(adaptive.accentColorHex) { parseSafeHexColor(adaptive.accentColorHex, AccentBlue) }

  val onLaunchApp = remember(viewModel) { { app: AppItem -> viewModel.launchApp(app) } }
  val onOpenAppOptions = remember(viewModel) { { app: AppItem -> viewModel.openAppOptions(app) } }
  val onReorderMove = remember(viewModel) { { offset: Int -> viewModel.moveReorderingAppByOffset(offset) } }
  val onFinishReorder = remember(viewModel) { { viewModel.stopReorder() } }
  val onOpenQuickSettings = remember(viewModel) { { viewModel.toggleQuickSettings(true) } }
  val onLaunchCwItem = remember(viewModel) { { item: ContinueWatchingItem -> viewModel.launchContinueWatchingItem(item) } }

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
        isCompactWidth -> 16.dp
        adaptive.density == InterfaceDensity.COMPACT -> 32.dp
        else -> 44.dp
      }
    val verticalPadding =
      when {
        isCompactWidth -> 14.dp
        adaptive.density == InterfaceDensity.COMPACT -> 18.dp
        else -> 24.dp
      }
    val gridSpacing =
      when {
        isCompactWidth -> 14.dp
        adaptive.density == InterfaceDensity.COMPACT -> 16.dp
        else -> 20.dp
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
            Text(
              "AI Suggestion: ${suggestion.title}",
              style = MaterialTheme.typography.titleMedium,
              color = accentColor,
              fontWeight = FontWeight.SemiBold,
            )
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

      Spacer(modifier = Modifier.height(if (isCompactWidth) 12.dp else 18.dp))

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
        val allVisibleMap =
          remember(uiState.pinnedApps, uiState.regularApps) {
            (uiState.pinnedApps + uiState.regularApps).associateBy { it.packageName }
          }
        var assignedFirstFocus = false

        LazyVerticalGrid(
          columns = GridCells.Fixed(columnCount),
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(gridSpacing),
          verticalArrangement = Arrangement.spacedBy(gridSpacing),
          modifier = Modifier.fillMaxSize(),
        ) {
          adaptive.sectionOrder.forEach { sectionId ->
            when (sectionId) {
              "pinned" -> {
                if (uiState.pinnedApps.isNotEmpty()) {
                  item(
                    span = { GridItemSpan(columnCount) },
                    key = "header_pinned",
                    contentType = { "header" },
                  ) {
                    GridSectionTitle(title = "Favorites")
                  }
                  val assignFirstHere = !assignedFirstFocus
                  if (assignFirstHere) assignedFirstFocus = true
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
                      onLaunch = onLaunchApp,
                      onOpenOptions = onOpenAppOptions,
                      onReorderMove = onReorderMove,
                      onFinishReorder = onFinishReorder,
                      onOpenQuickSettings = onOpenQuickSettings,
                    )
                  }
                }
              }

              "continue_watching" -> {
                // Only renders when real shows, episodes, or movies are present (never apps)
                if (adaptive.showContinueWatching && uiState.continueWatching.isNotEmpty()) {
                  item(
                    span = { GridItemSpan(columnCount) },
                    key = "section_cw",
                    contentType = { "continue_watching" },
                  ) {
                    ContinueWatchingSection(
                      items = uiState.continueWatching,
                      accentColor = accentColor,
                      onItemClick = onLaunchCwItem,
                    )
                  }
                }
              }

              "recent" -> {
                if (adaptive.showRecentRow && uiState.recentApps.isNotEmpty()) {
                  item(
                    span = { GridItemSpan(columnCount) },
                    key = "header_recent",
                    contentType = { "header" },
                  ) {
                    GridSectionTitle(title = "Recently Used", modifier = Modifier.padding(top = 4.dp))
                  }
                  itemsIndexed(
                    items = uiState.recentApps.take(columnCount),
                    key = { _, app -> "recent_${app.packageName}" },
                    contentType = { _, _ -> "app_tile" },
                  ) { _, app ->
                    AppTileCard(
                      app = app,
                      iconCache = viewModel.iconCache,
                      columnCount = columnCount,
                      adaptiveConfig = adaptive,
                      isReorderMode = false,
                      isReorderingThis = false,
                      onLaunch = onLaunchApp,
                      onOpenOptions = onOpenAppOptions,
                      onReorderMove = onReorderMove,
                      onFinishReorder = onFinishReorder,
                      onOpenQuickSettings = onOpenQuickSettings,
                    )
                  }
                }
              }

              "categories" -> {
                adaptive.categories.forEach { cat ->
                  val catApps = cat.packageNames.mapNotNull { allVisibleMap[it] }
                  if (catApps.isNotEmpty()) {
                    item(
                      span = { GridItemSpan(columnCount) },
                      key = "header_cat_${cat.id}",
                      contentType = { "header" },
                    ) {
                      GridSectionTitle(title = cat.title, modifier = Modifier.padding(top = 4.dp))
                    }
                    itemsIndexed(
                      items = catApps,
                      key = { _, app -> "cat_${cat.id}_${app.packageName}" },
                      contentType = { _, _ -> "app_tile" },
                    ) { _, app ->
                      AppTileCard(
                        app = app,
                        iconCache = viewModel.iconCache,
                        columnCount = columnCount,
                        adaptiveConfig = adaptive,
                        isReorderMode = false,
                        isReorderingThis = false,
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

              "apps" -> {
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
                  if (assignFirstHere) assignedFirstFocus = true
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
                      adaptiveConfig = adaptive,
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
      enter = fadeIn(tween(80)),
      exit = fadeOut(tween(70)),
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
  accentColor: Color,
  onItemClick: (ContinueWatchingItem) -> Unit,
) {
  val context = LocalContext.current
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    GridSectionTitle(title = "Continue Watching")

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(18.dp),
      contentPadding = PaddingValues(vertical = 4.dp),
    ) {
      items(items, key = { it.id }) { item ->
        var focused by remember { mutableStateOf(false) }
        val scale = if (focused) 1.05f else 1.0f

        val artUrl = item.artworkUrl
        var artBitmap by
          remember(artUrl) {
            mutableStateOf<ImageBitmap?>(artUrl?.let { ContinueWatchingArtworkCache.getCached(it) })
          }
        LaunchedEffect(artUrl) {
          if (artUrl != null && artBitmap == null) {
            artBitmap = ContinueWatchingArtworkCache.load(context, artUrl)
          }
        }

        val fallbackBg =
          remember(accentColor) {
            Brush.linearGradient(
              colors = listOf(Color(0xFF142648), Color(0xFF091224)),
              start = Offset(0f, 0f),
              end = Offset(400f, 240f),
            )
          }

        val scrimBrush =
          remember {
            Brush.verticalGradient(
              colors = listOf(Color.Transparent, Color(0xCC040914), Color(0xF2040914))
            )
          }

        Column(
          modifier =
            Modifier.width(272.dp)
              .zIndex(if (focused) 2f else 0f)
              .graphicsLayer {
                scaleX = scale
                scaleY = scale
              },
          verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(152.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(fallbackBg)
                .border(
                  if (focused) 2.5.dp else 1.dp,
                  if (focused) FocusRingWhite else Color.White.copy(alpha = 0.12f),
                  RoundedCornerShape(18.dp),
                )
                .onFocusChanged { focused = it.isFocused }
                .clickable { onItemClick(item) }
          ) {
            val loadedArt = artBitmap
            if (loadedArt != null) {
              Image(
                bitmap = loadedArt,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }

            Box(modifier = Modifier.fillMaxSize().background(scrimBrush))

            Row(
              modifier =
                Modifier.align(Alignment.TopStart)
                  .padding(12.dp)
                  .clip(CircleShape)
                  .background(Color.Black.copy(alpha = 0.55f))
                  .padding(horizontal = 9.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = FocusRingWhite,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(3.dp))
              Text(
                text = "${item.sourceName} · ${item.mediaType}",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = FocusRingWhite,
              )
            }

            Column(
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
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
                color = TextSecondary.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              item.progressPercent?.let { pct ->
                Spacer(modifier = Modifier.height(2.dp))
                LinearProgressIndicator(
                  progress = { (pct / 100f).coerceIn(0f, 1f) },
                  color = FocusRingWhite,
                  trackColor = Color.White.copy(alpha = 0.25f),
                  modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                )
              }
            }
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
