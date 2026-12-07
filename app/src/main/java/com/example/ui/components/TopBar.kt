package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusGlowIce
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardFocused
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.ReorderAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun TopBar(
  use24HourClock: Boolean,
  isReorderMode: Boolean,
  isCompactWidth: Boolean,
  onOpenQuickSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

  LaunchedEffect(Unit) {
    while (true) {
      currentTimeMillis = System.currentTimeMillis()
      delay(1000L)
    }
  }

  val timePattern = if (use24HourClock) "HH:mm" else "h:mm a"
  val timeText =
    remember(currentTimeMillis / 1000L, use24HourClock) {
      SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(currentTimeMillis))
    }
  val dateText =
    remember(currentTimeMillis / 60000L) {
      SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(currentTimeMillis))
    }

  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier =
          Modifier.size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
              Brush.linearGradient(listOf(AccentBlue.copy(alpha = 0.28f), NavyCard))
            )
            .border(1.dp, FocusGlowIce.copy(alpha = 0.35f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.LiveTv,
          contentDescription = stringResource(R.string.app_name),
          tint = FocusGlowIce,
          modifier = Modifier.size(22.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineMedium,
          color = TextPrimary,
          fontWeight = FontWeight.SemiBold,
        )
        if (!isCompactWidth) {
          Text(
            text =
              if (isReorderMode) stringResource(R.string.reorder_hint)
              else stringResource(R.string.remote_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = if (isReorderMode) ReorderAmber else TextSecondary.copy(alpha = 0.78f),
          )
        }
      }

      if (isReorderMode && !isCompactWidth) {
        Spacer(modifier = Modifier.width(16.dp))
        Row(
          modifier =
            Modifier.clip(CircleShape)
              .background(ReorderAmber.copy(alpha = 0.16f))
              .border(1.dp, ReorderAmber.copy(alpha = 0.6f), CircleShape)
              .padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.OpenWith,
            contentDescription = null,
            tint = ReorderAmber,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Reordering",
            style = MaterialTheme.typography.labelLarge,
            color = ReorderAmber,
          )
        }
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 12.dp else 20.dp),
    ) {
      SettingsPillButton(
        compact = isCompactWidth,
        onClick = onOpenQuickSettings,
      )

      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = timeText,
          style =
            MaterialTheme.typography.headlineMedium.copy(
              fontSize = if (isCompactWidth) 20.sp else 26.sp,
              fontFeatureSettings = "tnum",
            ),
          color = TextPrimary,
          fontWeight = FontWeight.Medium,
        )
        Text(
          text = dateText,
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
      }
    }
  }
}

@Composable
private fun SettingsPillButton(
  compact: Boolean,
  onClick: () -> Unit,
) {
  var isFocused by remember { mutableStateOf(false) }
  val scale by
    animateFloatAsState(
      targetValue = if (isFocused) 1.08f else 1.0f,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = 400f),
      label = "settings_btn_scale",
    )
  val bgColor by
    animateColorAsState(
      targetValue = if (isFocused) NavyCardFocused else NavyCard.copy(alpha = 0.75f),
      label = "settings_btn_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (isFocused) FocusRingWhite else PanelBorder,
      label = "settings_btn_border",
    )

  Row(
    modifier =
      Modifier.scale(scale)
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clip(CircleShape)
        .background(bgColor)
        .border(if (isFocused) 2.dp else 1.dp, borderColor, CircleShape)
        .onFocusChanged { isFocused = it.isFocused }
        .focusable()
        .onPreviewKeyEvent { event ->
          if (
            event.type == KeyEventType.KeyUp &&
              (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter)
          ) {
            onClick()
            true
          } else {
            false
          }
        }
        .clickable(onClick = onClick)
        .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 10.dp)
        .testTag("settings_button"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = Icons.Rounded.Settings,
      contentDescription = stringResource(R.string.quick_settings_title),
      tint = if (isFocused) Color.White else TextSecondary,
      modifier = Modifier.size(20.dp),
    )
    if (!compact) {
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "Settings",
        style = MaterialTheme.typography.labelLarge,
        color = if (isFocused) Color.White else TextPrimary,
      )
    }
  }
}
