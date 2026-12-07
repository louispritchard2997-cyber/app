package com.example.ui.components

import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.launcher.AppItem
import com.example.launcher.WallpaperOption
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.OverlayScrim
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RenameAppDialog(
  app: AppItem,
  onSave: (String) -> Unit,
  onReset: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  var nameText by remember(app.packageName) { mutableStateOf(app.displayLabel) }
  val fieldFocus = remember { FocusRequester() }

  LaunchedEffect(app.packageName) {
    fieldFocus.requestFocus()
  }

  ModalFrame(title = "Rename App", subtitle = "Original: ${app.originalLabel}", onDismiss = onDismiss) {
    OutlinedTextField(
      value = nameText,
      onValueChange = { nameText = it },
      singleLine = true,
      label = { Text("Display Name") },
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { onSave(nameText) }),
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
      modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus).testTag("rename_input"),
    )

    Spacer(modifier = Modifier.height(18.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
    ) {
      if (app.displayLabel != app.originalLabel) {
        OutlinedButton(
          onClick = onReset,
          modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("rename_reset"),
        ) {
          Text("Reset")
        }
      }
      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("rename_cancel"),
      ) {
        Text("Cancel")
      }
      Button(
        onClick = { onSave(nameText) },
        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = NavyDeepest),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("rename_save"),
      ) {
        Text("Save", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
fun HiddenAppsDialog(
  hiddenApps: List<AppItem>,
  onUnhide: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  val firstFocus = remember { FocusRequester() }

  LaunchedEffect(hiddenApps.size) {
    firstFocus.requestFocus()
  }

  ModalFrame(
    title = stringResource(R.string.hidden_apps_title),
    subtitle = "Select an app to restore it to the home screen",
    onDismiss = onDismiss,
  ) {
    if (hiddenApps.isEmpty()) {
      Text(
        text = stringResource(R.string.no_hidden_apps),
        style = MaterialTheme.typography.bodyLarge,
        color = TextSecondary,
        modifier = Modifier.padding(vertical = 12.dp),
      )
      Spacer(modifier = Modifier.height(8.dp))
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = NavyDeepest),
        modifier =
          Modifier.align(Alignment.End)
            .defaultMinSize(minHeight = 48.dp)
            .focusRequester(firstFocus)
            .testTag("hidden_close"),
      ) {
        Text("Done", fontWeight = FontWeight.SemiBold)
      }
    } else {
      LazyColumn(
        modifier = Modifier.heightIn(max = 320.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        itemsIndexed(hiddenApps, key = { _, app -> app.packageName }) { index, app ->
          OptionRow(
            icon = Icons.Rounded.Visibility,
            title = app.displayLabel,
            subtitle = app.packageName,
            trailingText = "Unhide",
            onClick = { onUnhide(app.packageName) },
            modifier =
              if (index == 0) {
                Modifier.focusRequester(firstFocus).testTag("unhide_${app.packageName}")
              } else {
                Modifier.testTag("unhide_${app.packageName}")
              },
          )
        }
      }
    }
  }
}

@Composable
fun WallpaperPickerDialog(
  selectedOption: WallpaperOption,
  dimAlpha: Float,
  hasCustomWallpaper: Boolean,
  onSelectOption: (WallpaperOption) -> Unit,
  onPickCustomPhoto: () -> Unit,
  onCycleDim: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  val firstFocus = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    firstFocus.requestFocus()
  }

  ModalFrame(
    title = stringResource(R.string.wallpaper_title),
    subtitle = "Choose a background or import your own image",
    onDismiss = onDismiss,
  ) {
    LazyColumn(
      modifier = Modifier.heightIn(max = 360.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      val presets =
        listOf(
          WallpaperOption.NAVY_GRADIENT,
          WallpaperOption.AURORA_NAVY,
          WallpaperOption.MIDNIGHT_HORIZON,
          WallpaperOption.OBSIDIAN_WAVES,
        )

      itemsIndexed(presets, key = { _, opt -> opt.id }) { index, option ->
        OptionRow(
          icon =
            if (option == selectedOption) Icons.Rounded.CheckCircle else Icons.Rounded.Wallpaper,
          title = option.label,
          trailingText = if (option == selectedOption) "Active" else null,
          onClick = { onSelectOption(option) },
          modifier =
            if (index == 0) {
              Modifier.focusRequester(firstFocus).testTag("wp_${option.id}")
            } else {
              Modifier.testTag("wp_${option.id}")
            },
        )
      }

      if (hasCustomWallpaper) {
        item {
          OptionRow(
            icon =
              if (selectedOption == WallpaperOption.CUSTOM_IMAGE) Icons.Rounded.CheckCircle
              else Icons.Rounded.PhotoLibrary,
            title = "Saved Custom Photo",
            trailingText = if (selectedOption == WallpaperOption.CUSTOM_IMAGE) "Active" else "Use",
            onClick = { onSelectOption(WallpaperOption.CUSTOM_IMAGE) },
            modifier = Modifier.testTag("wp_custom_saved"),
          )
        }
      }

      item {
        OptionRow(
          icon = Icons.Rounded.PhotoLibrary,
          title = "Pick Custom Image...",
          subtitle = "Works without storage permissions",
          onClick = onPickCustomPhoto,
          modifier = Modifier.testTag("wp_pick_photo"),
        )
      }

      if (selectedOption != WallpaperOption.NAVY_GRADIENT) {
        item {
          val dimPercent = (dimAlpha * 100).toInt()
          OptionRow(
            icon = Icons.Rounded.Brightness6,
            title = "Wallpaper Dimming",
            subtitle = "Improves icon & text contrast",
            trailingText = "$dimPercent%",
            onClick = onCycleDim,
            modifier = Modifier.testTag("wp_dim_cycle"),
          )
        }
      }
    }
  }
}

@Composable
fun VpnChooserDialog(
  vpnApps: List<AppItem>,
  hasSystemVpnSettings: Boolean,
  onLaunchVpnApp: (AppItem) -> Unit,
  onOpenSystemVpnSettings: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  val firstFocus = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    firstFocus.requestFocus()
  }

  ModalFrame(
    title = "VPN Applications",
    subtitle = "Select a VPN app to launch",
    onDismiss = onDismiss,
  ) {
    LazyColumn(
      modifier = Modifier.heightIn(max = 320.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      itemsIndexed(vpnApps, key = { _, app -> app.packageName }) { index, app ->
        OptionRow(
          icon = Icons.Rounded.VpnLock,
          title = app.displayLabel,
          subtitle = app.packageName,
          onClick = { onLaunchVpnApp(app) },
          modifier =
            if (index == 0) {
              Modifier.focusRequester(firstFocus).testTag("vpn_app_${app.packageName}")
            } else {
              Modifier.testTag("vpn_app_${app.packageName}")
            },
        )
      }

      if (hasSystemVpnSettings) {
        item {
          OptionRow(
            icon = Icons.Rounded.Settings,
            title = "System VPN Settings",
            onClick = onOpenSystemVpnSettings,
            modifier =
              if (vpnApps.isEmpty()) {
                Modifier.focusRequester(firstFocus).testTag("vpn_system_settings")
              } else {
                Modifier.testTag("vpn_system_settings")
              },
          )
        }
      }
    }
  }
}

@Composable
private fun ModalFrame(
  title: String,
  subtitle: String,
  onDismiss: () -> Unit,
  content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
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
        Modifier.widthIn(max = 480.dp)
          .fillMaxWidth()
          .clip(RoundedCornerShape(24.dp))
          .background(PanelSurface)
          .border(1.dp, PanelBorder, RoundedCornerShape(24.dp))
          .clickable(enabled = false, onClick = {})
          .padding(24.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = TextPrimary,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted,
      )
      Spacer(modifier = Modifier.height(16.dp))
      content()
    }
  }
}
