package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ai.WeatherSnapshot
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyDeepest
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
  showClock: Boolean,
  isReorderMode: Boolean,
  isCompactWidth: Boolean,
  activeDashboardName: String,
  accentColorHex: String,
  weather: WeatherSnapshot?,
  onOpenAskAi: () -> Unit,
  onOpenDashboards: () -> Unit,
  onOpenQuickSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accentColor = remember(accentColorHex) { parseSafeHexColor(accentColorHex, AccentBlue) }
  val isDefaultTheme =
    activeDashboardName == "Apple TV Navy" || activeDashboardName == "Apple TV Classic"

  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier =
          Modifier.size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.LiveTv,
          contentDescription = stringResource(R.string.app_name),
          tint = accentColor,
          modifier = Modifier.size(19.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = stringResource(R.string.app_name),
        style =
          MaterialTheme.typography.headlineMedium.copy(
            fontSize = if (isCompactWidth) 20.sp else 24.sp,
            letterSpacing = (-0.5).sp,
          ),
        color = TextPrimary,
        fontWeight = FontWeight.SemiBold,
      )

      if (isReorderMode && !isCompactWidth) {
        Spacer(modifier = Modifier.width(14.dp))
        Row(
          modifier =
            Modifier.clip(CircleShape)
              .background(ReorderAmber.copy(alpha = 0.18f))
              .border(1.dp, ReorderAmber.copy(alpha = 0.65f), CircleShape)
              .padding(horizontal = 12.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.OpenWith,
            contentDescription = null,
            tint = ReorderAmber,
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.reorder_hint),
            style = MaterialTheme.typography.labelLarge,
            color = ReorderAmber,
          )
        }
      } else if (!isDefaultTheme && !isCompactWidth) {
        Spacer(modifier = Modifier.width(12.dp))
        Text(
          text = activeDashboardName,
          style = MaterialTheme.typography.labelLarge,
          color = accentColor.copy(alpha = 0.90f),
          modifier =
            Modifier.clip(CircleShape)
              .background(accentColor.copy(alpha = 0.12f))
              .border(1.dp, accentColor.copy(alpha = 0.30f), CircleShape)
              .padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 8.dp else 10.dp),
    ) {
      if (weather != null && !isCompactWidth) {
        Row(
          modifier =
            Modifier.clip(CircleShape)
              .background(Color.White.copy(alpha = 0.06f))
              .border(1.dp, PanelBorder, CircleShape)
              .padding(horizontal = 11.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.WbSunny,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "${weather.temperatureC.toInt()}°",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
          )
        }
      }

      TopActionPillButton(
        icon = Icons.Rounded.AutoAwesome,
        label = "Ask AI",
        compact = isCompactWidth,
        accentColor = accentColor,
        onClick = onOpenAskAi,
        modifier = Modifier.testTag("ask_ai_button"),
      )

      if (!isCompactWidth) {
        TopActionPillButton(
          icon = Icons.Rounded.Dashboard,
          label = "Modes",
          compact = true,
          accentColor = accentColor,
          onClick = onOpenDashboards,
          modifier = Modifier.testTag("dashboards_button"),
        )
      }

      TopActionPillButton(
        icon = Icons.Rounded.Settings,
        label = "Settings",
        compact = true,
        accentColor = accentColor,
        onClick = onOpenQuickSettings,
        modifier = Modifier.testTag("settings_button"),
      )

      if (showClock) {
        Spacer(modifier = Modifier.width(6.dp))
        LiveClockDisplay(use24HourClock = use24HourClock, isCompactWidth = isCompactWidth)
      }
    }
  }
}

@Composable
private fun LiveClockDisplay(
  use24HourClock: Boolean,
  isCompactWidth: Boolean,
) {
  var minuteTick by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000L) }

  LaunchedEffect(Unit) {
    while (true) {
      val now = System.currentTimeMillis()
      minuteTick = now / 60_000L
      val msToNextMinute = (60_000L - (now % 60_000L)).coerceAtLeast(1000L)
      delay(msToNextMinute)
    }
  }

  val timePattern = if (use24HourClock) "HH:mm" else "h:mm a"
  val dateMillis = minuteTick * 60_000L
  val timeText =
    remember(minuteTick, use24HourClock) {
      SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(dateMillis))
    }
  val dateText =
    remember(minuteTick) {
      SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(dateMillis))
    }

  Column(horizontalAlignment = Alignment.End) {
    Text(
      text = timeText,
      style =
        MaterialTheme.typography.headlineMedium.copy(
          fontSize = if (isCompactWidth) 18.sp else 24.sp,
          fontFeatureSettings = "tnum",
        ),
      color = TextPrimary,
      fontWeight = FontWeight.Medium,
    )
    Text(
      text = dateText,
      style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
      color = TextSecondary.copy(alpha = 0.78f),
    )
  }
}

@Composable
private fun TopActionPillButton(
  icon: ImageVector,
  label: String,
  compact: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isFocused by remember { mutableStateOf(false) }
  val scale by
    animateFloatAsState(
      targetValue = if (isFocused) 1.08f else 1.0f,
      animationSpec = tween(durationMillis = 100),
      label = "top_btn_scale",
    )
  val bgColor by
    animateColorAsState(
      targetValue = if (isFocused) FocusRingWhite else NavyCard.copy(alpha = 0.55f),
      animationSpec = tween(durationMillis = 100),
      label = "top_btn_bg",
    )

  Row(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
        .clip(CircleShape)
        .background(bgColor)
        .border(1.dp, if (isFocused) FocusRingWhite else PanelBorder, CircleShape)
        .onFocusChanged { isFocused = it.isFocused }
        .focusable()
        .onPreviewKeyEvent { event ->
          if (
            event.type == KeyEventType.KeyUp &&
              (event.key == Key.DirectionCenter ||
                event.key == Key.Enter ||
                event.key == Key.NumPadEnter)
          ) {
            onClick()
            true
          } else {
            false
          }
        }
        .clickable(onClick = onClick)
        .padding(horizontal = if (compact) 11.dp else 14.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (isFocused) NavyDeepest else accentColor,
      modifier = Modifier.size(18.dp),
    )
    if (!compact) {
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (isFocused) NavyDeepest else TextPrimary,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}
