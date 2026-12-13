package com.example.ui

import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.tv.ChannelCategory
import com.example.tv.ChannelPlatform
import com.example.tv.UkChannel
import com.example.tv.UkTvViewModel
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
import java.util.TimeZone
import kotlinx.coroutines.delay

private val CardShape = RoundedCornerShape(14.dp)
private val LogoShape = RoundedCornerShape(11.dp)
private val LiveGreen = Color(0xFF22C55E)

private val UkTvBackdropBrush =
  Brush.linearGradient(
    colors = listOf(NavyDeepest, NavyMid, NavySurface, NavyDeepest),
    start = Offset(0f, 0f),
    end = Offset(1600f, 1000f),
  )

@Composable
fun HomeScreen(viewModel: UkTvViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  val onOpenChannel =
    remember(viewModel) { { ch: UkChannel -> viewModel.openChannelInStremio(ch) } }
  val onSelectCategory =
    remember(viewModel) { { cat: ChannelCategory -> viewModel.selectCategory(cat) } }
  val onCycleSort = remember(viewModel) { { viewModel.cycleSortMode() } }
  val onToggleSearch = remember(viewModel) { { viewModel.toggleSearchBar() } }
  val onRefreshEpg = remember(viewModel) { { viewModel.refreshLiveGuide(force = true) } }

  val gridState = rememberLazyGridState()
  val firstChannelFocus = remember { FocusRequester() }
  var didInitialFocus by remember { mutableStateOf(false) }

  BackHandler(enabled = uiState.showSearchBar) {
    viewModel.toggleSearchBar(false)
  }

  LaunchedEffect(uiState.statusMessage) {
    if (uiState.statusMessage != null) {
      delay(2800L)
      viewModel.clearStatusMessage()
    }
  }

  LaunchedEffect(uiState.visibleChannels.isNotEmpty()) {
    if (uiState.visibleChannels.isNotEmpty() && !didInitialFocus) {
      didInitialFocus = true
      try {
        firstChannelFocus.requestFocus()
      } catch (_: Exception) {
      }
    }
  }

  LaunchedEffect(uiState.selectedCategory, uiState.sortMode) {
    if (uiState.visibleChannels.isNotEmpty()) {
      gridState.scrollToItem(0)
    }
  }

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(UkTvBackdropBrush)
        .windowInsetsPadding(WindowInsets.safeDrawing),
    contentAlignment = Alignment.TopCenter,
  ) {
    val isCompact = maxWidth < 600.dp
    val columns = if (isCompact) 1 else 2

    Column(
      modifier =
        Modifier.widthIn(max = 1120.dp)
          .fillMaxSize()
          .padding(horizontal = if (isCompact) 16.dp else 32.dp, vertical = 18.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Image(
            painter = painterResource(R.drawable.ic_tv_app_mark_1797134119669),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(44.dp)
                .clip(LogoShape)
                .border(1.dp, Color.White.copy(alpha = 0.18f), LogoShape),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = stringResource(R.string.app_name),
                style =
                  MaterialTheme.typography.headlineMedium.copy(
                    fontSize = if (isCompact) 20.sp else 24.sp
                  ),
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
              )
              if (uiState.epgMatchedCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                  modifier =
                    Modifier.clip(CircleShape)
                      .background(LiveGreen.copy(alpha = 0.18f))
                      .border(1.dp, LiveGreen.copy(alpha = 0.6f), CircleShape)
                      .padding(horizontal = 8.dp, vertical = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(LiveGreen))
                  Spacer(modifier = Modifier.width(5.dp))
                  Text(
                    text = "LIVE",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp),
                    color = LiveGreen,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
            Text(
              text = "${uiState.visibleChannels.size} UK channels · ${uiState.epgStatusText}",
              style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
              color = TextSecondary.copy(alpha = 0.80f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HeaderPillButton(
            text = if (isCompact) null else uiState.sortMode.label,
            icon = null,
            contentDescription = "Sort channels: ${uiState.sortMode.label}",
            isActive = false,
            onClick = onCycleSort,
            modifier = Modifier.testTag("sort_button"),
            fallbackText = uiState.sortMode.label,
          )

          HeaderPillButton(
            text = if (isCompact) null else if (uiState.showSearchBar) "Close" else "Search",
            icon = if (uiState.showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
            contentDescription = if (uiState.showSearchBar) "Close search" else "Search channels",
            isActive = uiState.showSearchBar,
            onClick = onToggleSearch,
            modifier = Modifier.testTag("search_button"),
          )

          HeaderPillButton(
            text = if (isCompact) null else if (uiState.isLoadingEpg) "Updating" else "Refresh",
            icon = Icons.Rounded.Refresh,
            contentDescription = "Refresh live TV guide",
            isActive = uiState.isLoadingEpg,
            onClick = onRefreshEpg,
            modifier = Modifier.testTag("refresh_button"),
          )
        }
      }

      if (uiState.showSearchBar) {
        Spacer(modifier = Modifier.height(12.dp))
        ClickToTypeSearchField(
          value = uiState.searchQuery,
          onValueChange = { viewModel.setSearchQuery(it) },
          modifier = Modifier.fillMaxWidth().testTag("channel_search_input"),
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("category_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        items(ChannelCategory.entries, key = { it.name }) { category ->
          CategoryPill(
            label = category.label,
            selected = uiState.selectedCategory == category,
            onClick = { onSelectCategory(category) },
            modifier = Modifier.testTag("cat_${category.name}"),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      if (uiState.visibleChannels.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = stringResource(R.string.no_channels_found),
              style = MaterialTheme.typography.titleLarge,
              color = TextSecondary,
            )
            if (uiState.isLoadingEpg) {
              Spacer(modifier = Modifier.height(12.dp))
              CircularProgressIndicator(color = AccentBlue)
            }
          }
        }
      } else {
        LazyVerticalGrid(
          state = gridState,
          columns = GridCells.Fixed(columns),
          contentPadding = PaddingValues(vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxSize().testTag("channels_grid"),
        ) {
          itemsIndexed(
            items = uiState.visibleChannels,
            key = { _, channel -> channel.id },
          ) { index, channel ->
            UkChannelCard(
              channel = channel,
              focusRequester = if (index == 0) firstChannelFocus else null,
              onClick = { onOpenChannel(channel) },
            )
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
fun UkChannelCard(
  channel: UkChannel,
  focusRequester: FocusRequester? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isFocused by remember { mutableStateOf(false) }
  val accentColor = remember(channel.accentColorHex) { Color(channel.accentColorHex) }

  val channelNumBadge =
    remember(channel.freeviewNumber, channel.skyNumber) {
      when {
        channel.freeviewNumber != null -> "CH ${channel.freeviewNumber}"
        channel.skyNumber != null -> "SKY ${channel.skyNumber}"
        else -> "UK TV"
      }
    }

  val platformLabel =
    remember(channel.platforms, channel.freeviewNumber, channel.skyNumber) {
      buildString {
        if (ChannelPlatform.FREEVIEW in channel.platforms) {
          append("Freeview")
          if (channel.freeviewNumber != null) append(" ${channel.freeviewNumber}")
        }
        if (ChannelPlatform.SKY in channel.platforms) {
          if (isNotEmpty()) append(" · ")
          append("Sky")
          if (channel.skyNumber != null) append(" ${channel.skyNumber}")
        }
      }
    }

  val nowLine =
    remember(channel.nowPlaying) {
      val now = channel.nowPlaying ?: return@remember null
      val timeFmt =
        SimpleDateFormat("HH:mm", Locale.UK).apply {
          timeZone = TimeZone.getTimeZone("Europe/London")
        }
      val range = "${timeFmt.format(Date(now.startMillis))}–${timeFmt.format(Date(now.endMillis))}"
      "Now ($range): ${now.title}"
    }

  val nextLine =
    remember(channel.nextUp) {
      val next = channel.nextUp ?: return@remember null
      val timeFmt =
        SimpleDateFormat("HH:mm", Locale.UK).apply {
          timeZone = TimeZone.getTimeZone("Europe/London")
        }
      "Next ${timeFmt.format(Date(next.startMillis))}: ${next.title}"
    }

  val liveProgress =
    remember(channel.nowPlaying) {
      val now = channel.nowPlaying ?: return@remember null
      val total = (now.endMillis - now.startMillis).coerceAtLeast(1L)
      ((System.currentTimeMillis() - now.startMillis).toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 84.dp)
        .clip(CardShape)
        .background(if (isFocused) NavyCardFocused else NavyCard.copy(alpha = 0.80f))
        .border(
          width = if (isFocused) 2.dp else 1.dp,
          color = if (isFocused) FocusRingWhite else PanelBorder,
          shape = CardShape,
        )
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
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
        .padding(horizontal = 14.dp, vertical = 12.dp)
        .testTag("channel_${channel.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier.width(72.dp)
          .height(48.dp)
          .clip(LogoShape)
          .background(accentColor.copy(alpha = 0.16f))
          .border(1.dp, accentColor.copy(alpha = 0.55f), LogoShape),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = channelNumBadge,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
        color = TextPrimary,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = channel.name,
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (channel.nowPlaying != null) {
          Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(LiveGreen))
        }
      }

      Spacer(modifier = Modifier.height(3.dp))

      if (nowLine != null) {
        Text(
          text = nowLine,
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
          color = if (isFocused) TextPrimary else AccentBlue,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (liveProgress != null) {
          Spacer(modifier = Modifier.height(4.dp))
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(PanelBorder)
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth(liveProgress.coerceAtLeast(0.03f))
                  .height(3.dp)
                  .clip(CircleShape)
                  .background(accentColor)
            )
          }
        }
        if (nextLine != null) {
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = nextLine,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
            color = if (isFocused) TextSecondary else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      } else {
        Text(
          text = nextLine ?: "$platformLabel · ${channel.category.label}",
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
          color = if (isFocused) TextSecondary else TextMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Spacer(modifier = Modifier.width(10.dp))

    Row(
      modifier =
        Modifier.clip(CircleShape)
          .background(if (isFocused) FocusRingWhite else AccentBlue.copy(alpha = 0.18f))
          .padding(horizontal = 12.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.PlayArrow,
        contentDescription = "Search ${channel.name} in Stremio",
        tint = if (isFocused) NavyDeepest else AccentBlue,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(3.dp))
      Text(
        text = "Stremio",
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
        color = if (isFocused) NavyDeepest else AccentBlue,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@Composable
private fun CategoryPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isFocused by remember { mutableStateOf(false) }

  val bgColor =
    when {
      isFocused -> FocusRingWhite
      selected -> AccentBlue.copy(alpha = 0.24f)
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
        .padding(horizontal = 15.dp, vertical = 10.dp),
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
private fun HeaderPillButton(
  text: String?,
  icon: ImageVector?,
  contentDescription: String,
  isActive: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  fallbackText: String? = null,
) {
  var isFocused by remember { mutableStateOf(false) }
  val bgColor =
    when {
      isFocused -> FocusRingWhite
      isActive -> AccentBlue.copy(alpha = 0.22f)
      else -> NavyCard.copy(alpha = 0.72f)
    }
  val borderColor =
    when {
      isFocused -> FocusRingWhite
      isActive -> AccentBlue.copy(alpha = 0.85f)
      else -> PanelBorder
    }
  val fgColor =
    when {
      isFocused -> NavyDeepest
      isActive -> AccentBlue
      else -> TextPrimary
    }

  val displayLabel = text ?: if (icon == null) fallbackText else null

  Row(
    modifier =
      modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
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
        .padding(horizontal = if (displayLabel != null) 14.dp else 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = fgColor,
        modifier = Modifier.size(18.dp),
      )
      if (displayLabel != null) {
        Spacer(modifier = Modifier.width(6.dp))
      }
    }
    if (displayLabel != null) {
      Text(
        text = displayLabel,
        style = MaterialTheme.typography.labelLarge,
        color = fgColor,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@Composable
fun ClickToTypeSearchField(
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var isEditing by remember { mutableStateOf(false) }
  var isFocused by remember { mutableStateOf(false) }
  var editHadFocus by remember { mutableStateOf(false) }
  val editFocusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current

  BackHandler(enabled = isEditing) {
    isEditing = false
    editHadFocus = false
    keyboardController?.hide()
  }

  LaunchedEffect(isEditing) {
    if (isEditing) {
      editHadFocus = false
      try {
        editFocusRequester.requestFocus()
        keyboardController?.show()
      } catch (_: Exception) {
      }
    }
  }

  if (isEditing) {
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = true,
      label = { Text("Search UK channels or shows") },
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
      keyboardActions =
        KeyboardActions(
          onSearch = {
            isEditing = false
            editHadFocus = false
            keyboardController?.hide()
          },
          onDone = {
            isEditing = false
            editHadFocus = false
            keyboardController?.hide()
          },
        ),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedTextColor = TextPrimary,
          unfocusedTextColor = TextPrimary,
          focusedBorderColor = AccentBlue,
          unfocusedBorderColor = PanelBorder,
          focusedLabelColor = AccentBlue,
          unfocusedLabelColor = TextSecondary,
          cursorColor = AccentBlue,
        ),
      modifier =
        modifier
          .focusRequester(editFocusRequester)
          .onFocusChanged { state ->
            if (state.isFocused) {
              editHadFocus = true
            } else if (editHadFocus) {
              isEditing = false
              editHadFocus = false
              keyboardController?.hide()
            }
          },
    )
  } else {
    Box(
      modifier =
        modifier
          .defaultMinSize(minHeight = 52.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(if (isFocused) NavyCardFocused else NavyCard.copy(alpha = 0.72f))
          .border(
            width = if (isFocused) 2.dp else 1.dp,
            color = if (isFocused) FocusRingWhite else PanelBorder,
            shape = RoundedCornerShape(12.dp),
          )
          .onFocusChanged { isFocused = it.isFocused }
          .onPreviewKeyEvent { keyEvent ->
            val code = keyEvent.nativeKeyEvent.keyCode
            val isSelect =
              code == NativeKeyEvent.KEYCODE_DPAD_CENTER ||
                code == NativeKeyEvent.KEYCODE_ENTER ||
                code == NativeKeyEvent.KEYCODE_NUMPAD_ENTER
            if (isSelect) {
              if (keyEvent.type == KeyEventType.KeyUp) {
                isEditing = true
              }
              true
            } else {
              false
            }
          }
          .clickable { isEditing = true }
          .padding(horizontal = 16.dp, vertical = 14.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      Text(
        text = value.ifBlank { "Click or press OK to type channel name or number..." },
        style = MaterialTheme.typography.bodyLarge,
        color = if (value.isBlank()) TextMuted else TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
