package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.launcher.AiHubTab
import com.example.launcher.QuickSettingAction
import com.example.launcher.QuickSettingIcon
import com.example.launcher.WallpaperOption
import com.example.ui.theme.OverlayScrim
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun QuickSettingsPanel(
  quickSettings: List<QuickSettingAction>,
  hiddenCount: Int,
  wallpaperOption: WallpaperOption,
  use24HourClock: Boolean,
  launchOnBoot: Boolean,
  aiEnabled: Boolean,
  onExecuteQuickSetting: (QuickSettingAction) -> Unit,
  onOpenAskAi: () -> Unit,
  onOpenAiHub: (AiHubTab) -> Unit,
  onOpenWallpaperDialog: () -> Unit,
  onOpenHiddenAppsDialog: () -> Unit,
  onToggle24HourClock: () -> Unit,
  onToggleLaunchOnBoot: () -> Unit,
  onRefreshApps: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)

  val firstFocus = remember { FocusRequester() }
  LaunchedEffect(Unit) {
    firstFocus.requestFocus()
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(OverlayScrim)
        .clickable(onClick = onDismiss)
        .padding(24.dp),
    contentAlignment = Alignment.CenterEnd,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 460.dp)
          .fillMaxWidth()
          .fillMaxHeight(0.92f)
          .clip(RoundedCornerShape(24.dp))
          .background(PanelSurface)
          .border(1.dp, PanelBorder, RoundedCornerShape(24.dp))
          .clickable(enabled = false, onClick = {})
          .padding(24.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = stringResource(R.string.quick_settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Louis TV v1.0 · Intelligence",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      LazyColumn(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        item {
          SectionHeader("Louis TV Intelligence")
        }
        item {
          OptionRow(
            icon = Icons.Rounded.AutoAwesome,
            title = "Ask Louis AI",
            subtitle = "Customize theme, layout & Continue Watching",
            onClick = onOpenAskAi,
            modifier = Modifier.focusRequester(firstFocus).testTag("qs_ask_ai"),
          )
        }
        item {
          OptionRow(
            icon = Icons.Rounded.Psychology,
            title = "AI Hub, Plugins & Companion",
            subtitle = "Providers, Dashboards, Performance, Memory",
            trailingText = if (aiEnabled) "On" else "Local",
            onClick = { onOpenAiHub(AiHubTab.AI_CONFIG) },
            modifier = Modifier.testTag("qs_ai_hub"),
          )
        }

        if (quickSettings.isNotEmpty()) {
          item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = PanelBorder)
            SectionHeader("Device Shortcuts")
          }
          itemsIndexed(quickSettings, key = { _, item -> item.id }) { _, action ->
            OptionRow(
              icon = iconForQuickSetting(action.icon),
              title = action.title,
              subtitle = action.subtitle,
              onClick = { onExecuteQuickSetting(action) },
              modifier = Modifier.testTag("qs_${action.id}"),
            )
          }
        }

        item {
          HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = PanelBorder)
          SectionHeader(stringResource(R.string.launcher_settings_title))
        }

        item {
          OptionRow(
            icon = Icons.Rounded.Wallpaper,
            title = stringResource(R.string.wallpaper_title),
            subtitle = "Background theme & custom photo",
            trailingText = wallpaperOption.label,
            onClick = onOpenWallpaperDialog,
            modifier = Modifier.testTag("ls_wallpaper"),
          )
        }

        item {
          OptionRow(
            icon = Icons.Rounded.Visibility,
            title = stringResource(R.string.hidden_apps_title),
            subtitle = "Restore hidden applications",
            trailingText = if (hiddenCount > 0) "$hiddenCount hidden" else "None",
            onClick = onOpenHiddenAppsDialog,
            modifier = Modifier.testTag("ls_hidden_apps"),
          )
        }

        item {
          OptionRow(
            icon = Icons.Rounded.Schedule,
            title = "Clock Format",
            subtitle = "Top-right time display",
            trailingText = if (use24HourClock) "24-hour" else "12-hour",
            onClick = onToggle24HourClock,
            modifier = Modifier.testTag("ls_clock_format"),
          )
        }

        item {
          OptionRow(
            icon = Icons.Rounded.PowerSettingsNew,
            title = "Launch After Reboot",
            subtitle = "Start Louis TV on boot where permitted",
            trailingText = if (launchOnBoot) "On" else "Off",
            onClick = onToggleLaunchOnBoot,
            modifier = Modifier.testTag("ls_boot_launch"),
          )
        }

        item {
          OptionRow(
            icon = Icons.Rounded.Refresh,
            title = "Refresh App List",
            subtitle = "Rescan installed & sideloaded apps",
            onClick = {
              onRefreshApps()
              onDismiss()
            },
            modifier = Modifier.testTag("ls_refresh"),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = "Press Back or Menu to return home",
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted,
      )
    }
  }
}

@Composable
private fun SectionHeader(title: String) {
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelLarge,
    color = TextSecondary.copy(alpha = 0.78f),
    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
  )
}

private fun iconForQuickSetting(icon: QuickSettingIcon): ImageVector {
  return when (icon) {
    QuickSettingIcon.WIFI -> Icons.Rounded.Wifi
    QuickSettingIcon.BLUETOOTH -> Icons.Rounded.Bluetooth
    QuickSettingIcon.DISPLAY -> Icons.Rounded.Tv
    QuickSettingIcon.AUDIO -> Icons.Rounded.VolumeUp
    QuickSettingIcon.APPS -> Icons.Rounded.Apps
    QuickSettingIcon.VPN -> Icons.Rounded.VpnLock
    QuickSettingIcon.SYSTEM -> Icons.Rounded.Settings
    QuickSettingIcon.HOME -> Icons.Rounded.Home
    QuickSettingIcon.RESTART -> Icons.Rounded.PowerSettingsNew
  }
}
