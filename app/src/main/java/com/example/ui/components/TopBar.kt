package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
  isReorderMode: Boolean,
  isCompactWidth: Boolean,
  onOpenQuickSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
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
          painter = painterResource(R.drawable.ic_tv),
          contentDescription = stringResource(R.string.app_name),
          tint = AccentBlue,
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
            painter = painterResource(R.drawable.ic_reorder),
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
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 10.dp else 14.dp),
    ) {
      SettingsPillButton(
        onClick = onOpenQuickSettings,
        modifier = Modifier.testTag("settings_button"),
      )
      LiveClockDisplay(use24HourClock = use24HourClock, isCompactWidth = isCompactWidth)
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
private fun SettingsPillButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isFocused by remember { mutableStateOf(false) }
  val scale = if (isFocused) 1.07f else 1.0f
  val bgColor = if (isFocused) FocusRingWhite else NavyCard.copy(alpha = 0.55f)

  Box(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clip(CircleShape)
        .background(bgColor)
        .border(1.dp, if (isFocused) FocusRingWhite else PanelBorder, CircleShape)
        .onFocusChanged { isFocused = it.isFocused }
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
        .padding(11.dp),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = Icons.Rounded.Settings,
      contentDescription = stringResource(R.string.quick_settings_title),
      tint = if (isFocused) NavyDeepest else AccentBlue,
      modifier = Modifier.size(19.dp),
    )
  }
}
