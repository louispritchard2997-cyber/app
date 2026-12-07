package com.example.ui.components

import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.launcher.AppItem
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardFocused
import com.example.ui.theme.OverlayScrim
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AppOptionsOverlay(
  app: AppItem,
  onOpen: () -> Unit,
  onTogglePin: () -> Unit,
  onRename: () -> Unit,
  onReorder: () -> Unit,
  onHide: () -> Unit,
  onAppInfo: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)

  val firstOptionFocus = remember { FocusRequester() }
  LaunchedEffect(app.packageName) {
    firstOptionFocus.requestFocus()
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(OverlayScrim)
        .clickable(onClick = onDismiss)
        .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 440.dp)
          .heightIn(max = 468.dp)
          .fillMaxWidth()
          .clip(RoundedCornerShape(24.dp))
          .background(PanelSurface)
          .border(1.dp, PanelBorder, RoundedCornerShape(24.dp))
          .clickable(enabled = false, onClick = {})
          .verticalScroll(rememberScrollState())
          .padding(22.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(modifier = Modifier.padding(bottom = 8.dp)) {
        Text(
          text = app.displayLabel,
          style = MaterialTheme.typography.headlineMedium,
          color = TextPrimary,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text =
            buildString {
              append(app.packageName)
              if (app.isSideloaded) append(" · Sideloaded")
            },
          style = MaterialTheme.typography.bodyMedium,
          color = TextMuted,
        )
      }

      OptionRow(
        icon = Icons.Rounded.OpenInNew,
        title = "Open ${app.displayLabel}",
        onClick = onOpen,
        modifier = Modifier.focusRequester(firstOptionFocus).testTag("option_open"),
      )
      OptionRow(
        icon = Icons.Rounded.PushPin,
        title = if (app.isPinned) "Unpin from Top Row" else "Pin to Top Row",
        onClick = onTogglePin,
        modifier = Modifier.testTag("option_pin"),
      )
      OptionRow(
        icon = Icons.Rounded.Edit,
        title = "Rename App",
        onClick = onRename,
        modifier = Modifier.testTag("option_rename"),
      )
      OptionRow(
        icon = Icons.Rounded.OpenWith,
        title = "Move / Reorder",
        onClick = onReorder,
        modifier = Modifier.testTag("option_reorder"),
      )
      OptionRow(
        icon = Icons.Rounded.VisibilityOff,
        title = "Hide App",
        onClick = onHide,
        modifier = Modifier.testTag("option_hide"),
      )
      OptionRow(
        icon = Icons.Rounded.Info,
        title = "App Info",
        onClick = onAppInfo,
        modifier = Modifier.testTag("option_info"),
      )

      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Press Back to close",
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted,
      )
    }
  }
}

@Composable
internal fun OptionRow(
  icon: ImageVector,
  title: String,
  subtitle: String? = null,
  trailingText: String? = null,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isFocused by remember { mutableStateOf(false) }
  val scale by
    animateFloatAsState(
      targetValue = if (isFocused) 1.03f else 1.0f,
      animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
      label = "option_scale",
    )
  val bgColor by
    animateColorAsState(
      targetValue = if (isFocused) NavyCardFocused else NavyCard.copy(alpha = 0.72f),
      label = "option_bg",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (isFocused) FocusRingWhite else Color.White.copy(alpha = 0.08f),
      label = "option_border",
    )

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .scale(scale)
        .defaultMinSize(minHeight = 52.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(bgColor)
        .border(if (isFocused) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
        .onFocusChanged { isFocused = it.isFocused }
        .focusable()
        .onPreviewKeyEvent { keyEvent ->
          val code = keyEvent.nativeKeyEvent.keyCode
          val isSelect =
            code == NativeKeyEvent.KEYCODE_DPAD_CENTER ||
              code == NativeKeyEvent.KEYCODE_ENTER ||
              code == NativeKeyEvent.KEYCODE_NUMPAD_ENTER
          if (isSelect) {
            if (keyEvent.type == KeyEventType.KeyUp) {
              onClick()
            }
            true
          } else {
            false
          }
        }
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (isFocused) Color.White else TextSecondary,
      modifier = Modifier.size(22.dp),
    )
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = if (isFocused) Color.White else TextPrimary,
        fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Medium,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary.copy(alpha = 0.8f),
        )
      }
    }
    if (!trailingText.isNullOrBlank()) {
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = trailingText,
        style = MaterialTheme.typography.labelLarge,
        color = if (isFocused) Color.White else TextSecondary,
      )
    }
  }
}
