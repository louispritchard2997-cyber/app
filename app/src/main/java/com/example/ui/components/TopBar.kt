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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
  var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val accentColor = parseSafeHexColor(accentColorHex, AccentBlue)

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
              Brush.linearGradient(listOf(accentColor.copy(alpha = 0.30f), NavyCard))
            )
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.LiveTv,
          contentDescription = stringResource(R.string.app_name),
          tint = accentColor,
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
              else "$activeDashboardName · Hold OK for options",
            style = MaterialTheme.typography.bodyMedium,
            color = if (isReorderMode) ReorderAmber else TextSecondary.copy(alpha = 0.80f),
          )
        }
      }

      if (isReorderMode && !isCompactWidth) {
        Spacer(modifier = Modifier.width(14.dp))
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
      horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 8.dp else 12.dp),
    ) {
      if (weather != null && !isCompactWidth) {
        Row(
          modifier =
            Modifier.clip(CircleShape)
              .background(NavyCard.copy(alpha = 0.65f))
              .border(1.dp, PanelBorder, CircleShape)
              .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.WbSunny,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${weather.temperatureC.toInt()}°C · ${weather.conditionLabel}",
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
          compact = false,
          accentColor = accentColor,
          onClick = onOpenDashboards,
          modifier = Modifier.testTag("dashboards_button"),
        )
      }

      TopActionPillButton(
        icon = Icons.Rounded.Settings,
        label = "Settings",
        compact = isCompactWidth,
        accentColor = accentColor,
        onClick = onOpenQuickSettings,
        modifier = Modifier.testTag("settings_button"),
      )

      if (showClock) {
        Spacer(modifier = Modifier.width(4.dp))
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = timeText,
            style =
              MaterialTheme.typography.headlineMedium.copy(
                fontSize = if (isCompactWidth) 19.sp else 25.sp,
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
      targetValue = if (isFocused) 1.07f else 1.0f,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = 400f),
      label = "top_btn_scale",
    )
  val bgColor by
    animateColorAsState(
      targetValue = if (isFocused) NavyCardFocused else NavyCard.copy(alpha = 0.75f),
      label = "top_btn_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (isFocused) FocusRingWhite else PanelBorder,
      label = "top_btn_border",
    )

  Row(
    modifier =
      modifier
        .scale(scale)
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clip(CircleShape)
        .background(bgColor)
        .border(if (isFocused) 2.dp else 1.dp, borderColor, CircleShape)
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
        .padding(horizontal = if (compact) 11.dp else 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (isFocused) Color.White else accentColor,
      modifier = Modifier.size(19.dp),
    )
    if (!compact) {
      Spacer(modifier = Modifier.width(7.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (isFocused) Color.White else TextPrimary,
      )
    }
  }
}
