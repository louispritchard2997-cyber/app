package com.example.ui.ai

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.CredentialVault
import com.example.ai.DashboardSchedule
import com.example.ai.PluginConfig
import com.example.ai.PluginStatus
import com.example.launcher.LauncherUiState
import com.example.launcher.LauncherViewModel
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.ReorderAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardsTabContent(uiState: LauncherUiState, viewModel: LauncherViewModel) {
  var newName by remember { mutableStateOf("") }
  var newPrompt by remember { mutableStateOf("") }
  var newSchedule by remember { mutableStateOf(DashboardSchedule.MANUAL) }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text("Intelligent Dashboards", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    uiState.dashboards.forEach { dash ->
      val active = dash.id == uiState.activeDashboardId
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NavyCard)
            .border(1.dp, if (active) AccentBlue else PanelBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${dash.name} (${dash.schedule.label})",
            style = MaterialTheme.typography.titleMedium,
            color = if (active) AccentBlue else TextPrimary,
            fontWeight = FontWeight.SemiBold,
          )
          Text(dash.description, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { viewModel.switchDashboard(dash.id) },
            colors = ButtonDefaults.buttonColors(containerColor = if (active) AccentBlue else Color(0xFF1D3B70), contentColor = if (active) NavyDeepest else TextPrimary),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
          ) {
            if (active) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
            }
            Text(if (active) "Active" else "Activate")
          }
          if (!dash.isBuiltIn) {
            OutlinedButton(
              onClick = { viewModel.deleteDashboard(dash.id) },
              modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete")
            }
          }
        }
      }
    }

    HorizontalDivider(color = PanelBorder)
    Text("Create Dashboard with Natural Language", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    HubTextField(value = newName, onValueChange = { newName = it }, label = "Dashboard Name (e.g. Matchday)")
    HubTextField(value = newPrompt, onValueChange = { newPrompt = it }, label = "Describe layout & theme (e.g. Football black & green, larger icons)")

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      DashboardSchedule.entries.forEach { sched ->
        val sel = newSchedule == sched
        Button(
          onClick = { newSchedule = sched },
          colors = ButtonDefaults.buttonColors(containerColor = if (sel) AccentBlue else NavyCard, contentColor = if (sel) NavyDeepest else TextPrimary),
          modifier = Modifier.defaultMinSize(minHeight = 44.dp),
        ) { Text(sched.label) }
      }
    }

    Button(
      onClick = {
        viewModel.createDashboardFromPrompt(newName, newPrompt, newSchedule)
        newName = ""
        newPrompt = ""
      },
      enabled = newName.isNotBlank() || newPrompt.isNotBlank(),
      colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = NavyDeepest),
      modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("create_dashboard_btn"),
    ) {
      Icon(Icons.Rounded.Add, contentDescription = null)
      Spacer(Modifier.width(6.dp))
      Text("Create & Switch Dashboard", fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
fun MemoryAndSafetyTabContent(uiState: LauncherUiState, viewModel: LauncherViewModel) {
  val mem = uiState.aiMemory
  val settings = uiState.aiSettings
  var genresText by remember(mem.favouriteGenres) { mutableStateOf(mem.favouriteGenres.joinToString(", ")) }
  var exportedJson by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text("AI Memory & Privacy Controls", style = MaterialTheme.typography.titleMedium, color = TextPrimary)

    SettingToggleCard("Share App List with AI", "Send installed app names in compact context", settings.shareInstalledAppNames) {
      viewModel.updateAiSettings(settings.copy(shareInstalledAppNames = it))
    }
    SettingToggleCard("Share Usage Frequency with AI", "Allow usage counts in AI recommendations", settings.shareUsageStats) {
      viewModel.updateAiSettings(settings.copy(shareUsageStats = it))
    }
    SettingToggleCard("Share Memory Preferences", "Include genres and design tastes in prompts", settings.shareMemoryToAi) {
      viewModel.updateAiSettings(settings.copy(shareMemoryToAi = it))
    }

    Column(
      modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NavyCard).padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text("Stored Memory Summary", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
      Text("Favourite Apps: ${mem.favouriteApps.joinToString(", ").ifBlank { "None yet" }}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
      Text("Preferred Designs: ${mem.preferredDesigns.joinToString(", ").ifBlank { "None yet" }}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
      Text("Recent Requests: ${mem.previousRequests.take(3).joinToString(" · ").ifBlank { "None yet" }}", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
      HubTextField(value = genresText, onValueChange = { genresText = it }, label = "Favourite Genres (comma separated)", modifier = Modifier.weight(1f))
      Button(
        onClick = {
          val parsed = genresText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
          viewModel.updateMemory(mem.copy(favouriteGenres = parsed))
          viewModel.showStatus("Updated AI memory genres")
        },
        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = NavyDeepest),
        modifier = Modifier.defaultMinSize(minHeight = 52.dp),
      ) { Text("Save") }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(
        onClick = { exportedJson = viewModel.exportMemoryJson() },
        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
      ) {
        Icon(Icons.Rounded.Download, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Export Memory JSON")
      }
      OutlinedButton(
        onClick = {
          exportedJson = null
          viewModel.clearAiMemory()
        },
        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
      ) {
        Icon(Icons.Rounded.Delete, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Delete Memory")
      }
    }

    exportedJson?.let { json ->
      Text(json, style = MaterialTheme.typography.bodyMedium, color = AccentBlue, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(NavyCard).padding(12.dp))
    }

    HorizontalDivider(color = PanelBorder)
    Text("Change History & Recovery", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(onClick = { viewModel.restoreConfigBackup() }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
        Icon(Icons.Rounded.Restore, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Restore Backup")
      }
      Button(
        onClick = { viewModel.emergencyResetAll() },
        colors = ButtonDefaults.buttonColors(containerColor = ReorderAmber, contentColor = NavyDeepest),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("emergency_reset_btn"),
      ) {
        Icon(Icons.Rounded.Warning, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Emergency Reset", fontWeight = FontWeight.SemiBold)
      }
    }

    uiState.changeHistory.take(8).forEach { entry ->
      Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NavyCard).padding(12.dp)) {
        Text(entry.source, style = MaterialTheme.typography.labelLarge, color = AccentBlue)
        Text(entry.summary, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
      }
    }
  }
}

@Composable
fun PluginsTabContent(uiState: LauncherUiState, viewModel: LauncherViewModel) {
  var editingPlugin by remember { mutableStateOf<PluginConfig?>(null) }

  if (editingPlugin != null) {
    val plugin = uiState.plugins.firstOrNull { it.id == editingPlugin!!.id } ?: editingPlugin!!
    var enabled by remember(plugin.id) { mutableStateOf(plugin.enabled) }
    var endpoint by remember(plugin.id) { mutableStateOf(plugin.endpoint) }
    var secondary by remember(plugin.id) { mutableStateOf(plugin.secondaryFieldValue) }
    var secret by remember(plugin.id) { mutableStateOf("") }

    Column(
      modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
          Text(plugin.name, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
          Text("Status: ${plugin.status.label} · ${plugin.category.label}", style = MaterialTheme.typography.bodyMedium, color = AccentBlue)
        }
        OutlinedButton(onClick = { editingPlugin = null }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
          Text("Back to Plugins")
        }
      }
      Text(plugin.description, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
      Text("Permissions: ${plugin.permissionsInfo}", style = MaterialTheme.typography.bodyMedium, color = TextMuted)

      SettingToggleCard("Enable Plugin", "Active plugins appear in Intelligence & Continue Watching", enabled) { enabled = it }
      HubTextField(value = endpoint, onValueChange = { endpoint = it }, label = "Endpoint / Host / Location")
      HubTextField(value = secondary, onValueChange = { secondary = it }, label = plugin.secondaryFieldLabel)
      OutlinedTextField(
        value = secret,
        onValueChange = { secret = it },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        label = { Text("API Key / Token (optional, stored encrypted)") },
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedBorderColor = AccentBlue, unfocusedBorderColor = PanelBorder),
        modifier = Modifier.fillMaxWidth(),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = {
            viewModel.savePlugin(plugin.id, enabled, endpoint, secondary, secret.ifBlank { null })
            secret = ""
          },
          colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = NavyDeepest),
          modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) { Text("Save Plugin", fontWeight = FontWeight.SemiBold) }

        OutlinedButton(
          onClick = { viewModel.testPlugin(plugin.copy(enabled = enabled, endpoint = endpoint, secondaryFieldValue = secondary)) },
          modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
          Icon(Icons.Rounded.NetworkCheck, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("Test Plugin")
        }
      }

      if (plugin.lastTestMessage.isNotBlank()) {
        Text(plugin.lastTestMessage, style = MaterialTheme.typography.bodyLarge, color = AccentBlue)
      }
    }
    return
  }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text("Modular Integrations (${uiState.plugins.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    uiState.plugins.forEach { plugin ->
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NavyCard)
            .border(1.dp, PanelBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(plugin.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            val badgeColor =
              when (plugin.status) {
                PluginStatus.CONNECTED, PluginStatus.READY -> AccentBlue
                PluginStatus.EXPERIMENTAL -> ReorderAmber
                else -> TextMuted
              }
            Text("[${plugin.status.label}]", style = MaterialTheme.typography.labelLarge, color = badgeColor)
          }
          Text(plugin.description, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        }
        Spacer(Modifier.width(10.dp))
        OutlinedButton(
          onClick = { editingPlugin = plugin },
          modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("plugin_cfg_${plugin.id}"),
        ) { Text("Configure") }
      }
    }
  }
}

@Composable
fun CompanionTabContent(uiState: LauncherUiState, viewModel: LauncherViewModel) {
  val qrBitmap =
    remember(uiState.companionRunning, uiState.companionUrl) {
      if (uiState.companionRunning) viewModel.generateCompanionQrBitmap() else null
    }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    SettingToggleCard(
      title = "Enable Local Companion Configuration",
      subtitle = "Disabled by default. Requires 6-digit PIN pairing on your home Wi-Fi.",
      checked = uiState.companionRunning,
      onCheckedChange = { viewModel.toggleCompanionServer(it) },
    )

    if (uiState.companionRunning) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NavyCard)
            .border(1.dp, AccentBlue.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (qrBitmap != null) {
          Image(
            bitmap = qrBitmap,
            contentDescription = "Companion Pairing QR Code",
            modifier = Modifier.size(160.dp).clip(RoundedCornerShape(12.dp)),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Scan QR or open in phone/computer browser:", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
          Text(uiState.companionUrl, style = MaterialTheme.typography.titleLarge, color = AccentBlue, fontWeight = FontWeight.SemiBold)
          Text("Pairing PIN: ${uiState.companionPin}", style = MaterialTheme.typography.headlineMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
          Text("Stored credentials are never sent back to the browser.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
          OutlinedButton(
            onClick = { viewModel.regenerateCompanionPin() },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Regenerate PIN & Revoke Sessions")
          }
        }
      }
    } else {
      Text(
        "Turn on Companion Configuration whenever you want to type long AI prompts, edit provider endpoints, manage favourites, or switch dashboards from a phone or computer on the same Wi-Fi.",
        style = MaterialTheme.typography.bodyLarge,
        color = TextSecondary,
      )
    }
  }
}
