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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.launcher.AppIconCache
import com.example.launcher.AppItem
import com.example.launcher.AppSortOrder
import com.example.launcher.LauncherViewModel
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardFocused
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.NavyMid
import com.example.ui.theme.NavySurface
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val CardShape = RoundedCornerShape(14.dp)
private val IconBoxShape = RoundedCornerShape(11.dp)
private val UninstallRed = Color(0xFFFF6B7A)
private val UninstallFill = Color(0x2ED93848)
private val UninstallFocusedFill = Color(0xFFD93848)

private val NavyBackdropBrush =
  Brush.linearGradient(
    colors = listOf(NavyDeepest, NavyMid, NavySurface, NavyDeepest),
    start = Offset(0f, 0f),
    end = Offset(1600f, 1000f),
  )

@Composable
fun HomeScreen(viewModel: LauncherViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  val onOpen = remember(viewModel) { { app: AppItem -> viewModel.openApp(app) } }
  val onUninstall = remember(viewModel) { { app: AppItem -> viewModel.uninstallApp(app) } }
  val onSelectSort = remember(viewModel) { { order: AppSortOrder -> viewModel.setSortOrder(order) } }
  val onRefresh = remember(viewModel) { { viewModel.refreshApps() } }

  val listState = rememberLazyListState()
  val firstAppFocus = remember { FocusRequester() }
  var didInitialFocus by remember { mutableStateOf(false) }

  LaunchedEffect(uiState.statusMessage) {
    if (uiState.statusMessage != null) {
      delay(2400L)
      viewModel.clearStatusMessage()
    }
  }

  LaunchedEffect(uiState.isLoading, uiState.visibleApps.isNotEmpty()) {
    if (!uiState.isLoading && uiState.visibleApps.isNotEmpty() && !didInitialFocus) {
      didInitialFocus = true
      try {
        firstAppFocus.requestFocus()
      } catch (_: Exception) {
      }
    }
  }

  LaunchedEffect(uiState.sortOrder) {
    if (uiState.visibleApps.isNotEmpty()) {
      listState.scrollToItem(0)
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(NavyBackdropBrush)
        .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 920.dp)
          .fillMaxSize()
          .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Image(
            painter = painterResource(R.drawable.ic_louis_tv_simple_1797122060205),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(42.dp)
                .clip(IconBoxShape)
                .border(1.dp, Color.White.copy(alpha = 0.16f), IconBoxShape),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp),
              color = TextPrimary,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "${uiState.allApps.size} apps · ${uiState.userAppCount} uninstallable",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary.copy(alpha = 0.80f),
            )
          }
        }

        ActionPillButton(
          text = "Refresh",
          icon = Icons.Rounded.Refresh,
          contentDescription = "Refresh app list",
          bgColor = NavyCard,
          focusedBgColor = FocusRingWhite,
          fgColor = TextPrimary,
          focusedFgColor = NavyDeepest,
          borderColor = PanelBorder,
          onClick = onRefresh,
          modifier = Modifier.testTag("refresh_button"),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("sort_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        items(AppSortOrder.entries, key = { it.name }) { order ->
          SortChip(
            label = order.label,
            selected = uiState.sortOrder == order,
            onClick = { onSelectSort(order) },
            modifier = Modifier.testTag("sort_${order.name}"),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      when {
        uiState.isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = AccentBlue)
          }
        }
        uiState.visibleApps.isEmpty() -> {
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
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("apps_list"),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            itemsIndexed(
              items = uiState.visibleApps,
              key = { _, app -> app.packageName },
            ) { index, app ->
              AppListRow(
                app = app,
                sortOrder = uiState.sortOrder,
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
            .padding(bottom = 22.dp)
            .clip(CircleShape)
            .background(PanelSurface)
            .border(1.dp, PanelBorder, CircleShape)
            .padding(horizontal = 20.dp, vertical = 10.dp),
      ) {
        Text(text = msg, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
      }
    }
  }
}

@Composable
private fun SortChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isFocused by remember { mutableStateOf(false) }

  val bgColor =
    when {
      isFocused -> FocusRingWhite
      selected -> AccentBlue.copy(alpha = 0.22f)
      else -> NavyCard.copy(alpha = 0.60f)
    }
  val borderColor =
    when {
      isFocused -> FocusRingWhite
      selected -> AccentBlue.copy(alpha = 0.85f)
      else -> PanelBorder
    }
  val textColor =
    when {
      isFocused -> NavyDeepest
      selected -> TextPrimary
      else -> TextSecondary
    }

  Box(
    modifier =
      modifier
        .defaultMinSize(minHeight = 48.dp)
        .clip(CircleShape)
        .background(bgColor)
        .border(width = if (isFocused) 2.dp else 1.dp, color = borderColor, shape = CircleShape)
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
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = textColor,
      fontWeight = if (selected || isFocused) FontWeight.SemiBold else FontWeight.Medium,
    )
  }
}

@Composable
fun AppListRow(
  app: AppItem,
  sortOrder: AppSortOrder,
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

  val subtitle =
    remember(app, sortOrder) {
      buildAppSubtitle(app, sortOrder)
    }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier =
        Modifier.weight(1f)
          .defaultMinSize(minHeight = 66.dp)
          .clip(CardShape)
          .background(if (openFocused) NavyCardFocused else NavyCard.copy(alpha = 0.78f))
          .border(
            width = if (openFocused) 2.dp else 1.dp,
            color = if (openFocused) FocusRingWhite else PanelBorder,
            shape = CardShape,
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
      Box(
        modifier =
          Modifier.size(46.dp)
            .clip(IconBoxShape)
            .background(Color(0xFF0A1324))
            .border(1.dp, Color.White.copy(alpha = 0.08f), IconBoxShape),
        contentAlignment = Alignment.Center,
      ) {
        val currentIcon = icon
        if (currentIcon != null) {
          Image(
            bitmap = currentIcon,
            contentDescription = app.displayLabel,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(34.dp),
          )
        } else {
          Icon(
            painter = painterResource(R.drawable.ic_apps),
            contentDescription = app.displayLabel,
            tint = TextSecondary,
            modifier = Modifier.size(26.dp),
          )
        }
      }

      Spacer(modifier = Modifier.width(14.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = app.displayLabel,
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          fontWeight = if (openFocused) FontWeight.SemiBold else FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
          color = if (openFocused) TextSecondary else TextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Box(
        modifier =
          Modifier.clip(CircleShape)
            .background(if (openFocused) FocusRingWhite else AccentBlue.copy(alpha = 0.16f))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "Open",
          style = MaterialTheme.typography.labelLarge,
          color = if (openFocused) NavyDeepest else AccentBlue,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }

    if (app.canUninstall) {
      ActionPillButton(
        text = if (app.isUpdatedSystemApp) "Uninstall Updates" else "Uninstall",
        icon = Icons.Rounded.Delete,
        contentDescription = "Uninstall ${app.displayLabel}",
        bgColor = UninstallFill,
        focusedBgColor = UninstallFocusedFill,
        fgColor = UninstallRed,
        focusedFgColor = Color.White,
        borderColor = UninstallRed.copy(alpha = 0.42f),
        shape = CardShape,
        minHeight = 66.dp,
        onClick = { onUninstall(app) },
        modifier = Modifier.testTag("uninstall_${app.packageName}"),
      )
    }
  }
}

@Composable
private fun ActionPillButton(
  text: String,
  icon: ImageVector,
  contentDescription: String,
  bgColor: Color,
  focusedBgColor: Color,
  fgColor: Color,
  focusedFgColor: Color,
  borderColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  shape: RoundedCornerShape = CircleShape,
  minHeight: androidx.compose.ui.unit.Dp = 48.dp,
) {
  var isFocused by remember { mutableStateOf(false) }
  val activeFg = if (isFocused) focusedFgColor else fgColor

  Row(
    modifier =
      modifier
        .defaultMinSize(minHeight = minHeight)
        .clip(shape)
        .background(if (isFocused) focusedBgColor else bgColor)
        .border(
          width = if (isFocused) 2.dp else 1.dp,
          color = if (isFocused) FocusRingWhite else borderColor,
          shape = shape,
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
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = activeFg,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      color = activeFg,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

private fun buildAppSubtitle(app: AppItem, sortOrder: AppSortOrder): String {
  val kind =
    when {
      app.isSideloaded -> "Sideloaded"
      app.canUninstall -> "Installed"
      else -> "System app"
    }
  val formatter = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
  return when {
    sortOrder == AppSortOrder.RECENTLY_INSTALLED && app.firstInstallTime > 0L ->
      "$kind · Installed ${formatter.format(Date(app.firstInstallTime))}"
    sortOrder == AppSortOrder.RECENTLY_UPDATED && app.lastUpdateTime > 0L ->
      "$kind · Updated ${formatter.format(Date(app.lastUpdateTime))}"
    app.firstInstallTime > 0L && app.canUninstall ->
      "$kind · ${formatter.format(Date(app.firstInstallTime))}"
    else -> kind
  }
}
