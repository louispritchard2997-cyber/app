package com.example.ui

import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.launcher.AppIconCache
import com.example.launcher.AppItem
import com.example.launcher.LauncherViewModel
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val RowShape = RoundedCornerShape(10.dp)
private val RowBg = Color(0xFF182030)
private val RowFocusedBg = Color(0xFF273754)
private val UninstallBg = Color(0xFF421C22)
private val UninstallFocusedBg = Color(0xFFD93848)

@Composable
fun HomeScreen(viewModel: LauncherViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  val onOpen = remember(viewModel) { { app: AppItem -> viewModel.openApp(app) } }
  val onUninstall = remember(viewModel) { { app: AppItem -> viewModel.uninstallApp(app) } }
  val onRefresh = remember(viewModel) { { viewModel.refreshApps() } }

  LaunchedEffect(uiState.statusMessage) {
    if (uiState.statusMessage != null) {
      delay(2400L)
      viewModel.clearStatusMessage()
    }
  }

  val firstAppFocus = remember { FocusRequester() }
  var didInitialFocus by remember { mutableStateOf(false) }

  LaunchedEffect(uiState.isLoading, uiState.apps.isNotEmpty()) {
    if (!uiState.isLoading && uiState.apps.isNotEmpty() && !didInitialFocus) {
      didInitialFocus = true
      try {
        firstAppFocus.requestFocus()
      } catch (_: Exception) {
      }
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(NavyDeepest)
        .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 840.dp)
          .fillMaxSize()
          .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "${uiState.apps.size} apps",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }

        SimpleButton(
          text = "Refresh",
          bgColor = RowBg,
          focusedBgColor = RowFocusedBg,
          onClick = onRefresh,
          modifier = Modifier.testTag("refresh_button"),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      when {
        uiState.isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = AccentBlue)
          }
        }
        uiState.apps.isEmpty() -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
              text = stringResource(R.string.no_apps_found),
              style = MaterialTheme.typography.titleLarge,
              color = TextSecondary,
            )
          }
        }
        else -> {
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("apps_list"),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            itemsIndexed(
              items = uiState.apps,
              key = { _, app -> app.packageName },
            ) { index, app ->
              AppListRow(
                app = app,
                iconCache = viewModel.iconCache,
                focusRequester = if (index == 0) firstAppFocus else null,
                onOpen = onOpen,
                onUninstall = onUninstall,
              )
            }
          }
        }
      }
    }

    uiState.statusMessage?.let { msg ->
      Box(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .padding(bottom = 20.dp)
            .clip(RowShape)
            .background(PanelSurface)
            .border(1.dp, PanelBorder, RowShape)
            .padding(horizontal = 18.dp, vertical = 10.dp),
      ) {
        Text(text = msg, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
      }
    }
  }
}

@Composable
fun AppListRow(
  app: AppItem,
  iconCache: AppIconCache?,
  focusRequester: FocusRequester? = null,
  onOpen: (AppItem) -> Unit,
  onUninstall: (AppItem) -> Unit,
) {
  var openFocused by remember { mutableStateOf(false) }
  var icon by
    remember(app.packageName, app.activityName) {
      mutableStateOf<ImageBitmap?>(iconCache?.getCached(app))
    }

  LaunchedEffect(app.packageName, app.activityName) {
    if (icon == null && iconCache != null) {
      icon = withContext(Dispatchers.IO) { iconCache.get(app) }
    }
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier =
        Modifier.weight(1f)
          .defaultMinSize(minHeight = 56.dp)
          .clip(RowShape)
          .background(if (openFocused) RowFocusedBg else RowBg)
          .border(
            width = if (openFocused) 2.dp else 1.dp,
            color = if (openFocused) FocusRingWhite else PanelBorder,
            shape = RowShape,
          )
          .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
          .onFocusChanged { openFocused = it.isFocused }
          .onPreviewKeyEvent { event ->
            val code = event.nativeKeyEvent.keyCode
            val isSelect =
              code == NativeKeyEvent.KEYCODE_DPAD_CENTER ||
                code == NativeKeyEvent.KEYCODE_ENTER ||
                code == NativeKeyEvent.KEYCODE_NUMPAD_ENTER
            if (isSelect) {
              if (event.type == KeyEventType.KeyUp) {
                onOpen(app)
              }
              true
            } else {
              false
            }
          }
          .clickable { onOpen(app) }
          .padding(horizontal = 14.dp, vertical = 10.dp)
          .testTag("open_${app.packageName}"),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val currentIcon = icon
      if (currentIcon != null) {
        Image(
          bitmap = currentIcon,
          contentDescription = app.displayLabel,
          contentScale = ContentScale.Fit,
          modifier = Modifier.size(36.dp),
        )
      } else {
        Icon(
          painter = painterResource(R.drawable.ic_apps),
          contentDescription = app.displayLabel,
          tint = TextSecondary,
          modifier = Modifier.size(32.dp),
        )
      }

      Spacer(modifier = Modifier.width(14.dp))

      Text(
        text = app.displayLabel,
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary,
        fontWeight = if (openFocused) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )

      Text(
        text = "Open",
        style = MaterialTheme.typography.labelLarge,
        color = if (openFocused) FocusRingWhite else TextSecondary,
      )
    }

    if (app.canUninstall) {
      SimpleButton(
        text = if (app.isUpdatedSystemApp) "Uninstall Updates" else "Uninstall",
        bgColor = UninstallBg,
        focusedBgColor = UninstallFocusedBg,
        onClick = { onUninstall(app) },
        modifier = Modifier.testTag("uninstall_${app.packageName}"),
      )
    }
  }
}

@Composable
private fun SimpleButton(
  text: String,
  bgColor: Color,
  focusedBgColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isFocused by remember { mutableStateOf(false) }

  Box(
    modifier =
      modifier
        .defaultMinSize(minWidth = 88.dp, minHeight = 56.dp)
        .clip(RowShape)
        .background(if (isFocused) focusedBgColor else bgColor)
        .border(
          width = if (isFocused) 2.dp else 1.dp,
          color = if (isFocused) FocusRingWhite else PanelBorder,
          shape = RowShape,
        )
        .onFocusChanged { isFocused = it.isFocused }
        .onPreviewKeyEvent { event ->
          val code = event.nativeKeyEvent.keyCode
          val isSelect =
            code == NativeKeyEvent.KEYCODE_DPAD_CENTER ||
              code == NativeKeyEvent.KEYCODE_ENTER ||
              code == NativeKeyEvent.KEYCODE_NUMPAD_ENTER
          if (isSelect) {
            if (event.type == KeyEventType.KeyUp) {
              onClick()
            }
            true
          } else {
            false
          }
        }
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      color = TextPrimary,
      fontWeight = FontWeight.Medium,
    )
  }
}
