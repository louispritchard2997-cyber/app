package com.example.ui.ai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.AiAutomationMode
import com.example.ai.AiConfigSettings
import com.example.ai.AiProviderType
import com.example.ai.AiResponseFrequency
import com.example.ai.DashboardSchedule
import com.example.ai.PerformanceProfile
import com.example.ai.PluginConfig
import com.example.launcher.AiHubTab
import com.example.launcher.LauncherUiState
import com.example.launcher.LauncherViewModel
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardFocused
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.OverlayScrim
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AiHubOverlay(
  uiState: LauncherUiState,
  viewModel: LauncherViewModel,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  val firstTabFocus = remember { FocusRequester() }
  LaunchedEffect(Unit) { firstTabFocus.requestFocus() }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(OverlayScrim)
        .clickable(onClick = onDismiss)
        .padding(20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.widthIn(max = 880.dp)
          .fillMaxWidth()
          .fillMaxHeight(0.94f)
          .clip(RoundedCornerShape(24.dp))
          .background(PanelSurface)
          .border(1.dp, PanelBorder, RoundedCornerShape(24.dp))
          .clickable(enabled = false, onClick = {})
          .padding(22.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Psychology, contentDescription = null, tint = AccentBlue)
          Spacer(Modifier.width(10.dp))
          Text(
            text = "Louis TV Intelligence",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
          )
        }
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_hub_close"),
        ) {
          Icon(Icons.Rounded.Close, contentDescription = "Close")
          Spacer(Modifier.width(4.dp))
          Text("Close")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AiHubTab.entries.forEachIndexed { idx, tab ->
          val selected = uiState.activeAiHubTab == tab
          Button(
            onClick = { viewModel.selectAiHubTab(tab) },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = if (selected) AccentBlue else NavyCard,
                contentColor = if (selected) NavyDeepest else TextPrimary,
              ),
            modifier =
              (if (idx == 0) Modifier.focusRequester(firstTabFocus) else Modifier)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("ai_tab_${tab.name.lowercase()}"),
          ) {
            Text(tab.label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
          }
        }
      }

      HorizontalDivider(color = PanelBorder)

      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (uiState.activeAiHubTab) {
          AiHubTab.AI_CONFIG -> AiConfigTabContent(uiState, viewModel)
          AiHubTab.ADAPTIVE_PERF -> AdaptiveAndPerfTabContent(uiState, viewModel)
          AiHubTab.DASHBOARDS -> DashboardsTabContent(uiState, viewModel)
          AiHubTab.MEMORY_SAFETY -> MemoryAndSafetyTabContent(uiState, viewModel)
          AiHubTab.PLUGINS -> PluginsTabContent(uiState, viewModel)
          AiHubTab.COMPANION -> CompanionTabContent(uiState, viewModel)
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiConfigTabContent(uiState: LauncherUiState, viewModel: LauncherViewModel) {
  val settings = uiState.aiSettings
  var endpoint by remember(settings.provider, settings.endpointUrl) { mutableStateOf(settings.endpointUrl) }
  var model by remember(settings.provider, settings.modelName) { mutableStateOf(settings.modelName) }
  var routineModel by remember(settings.provider, settings.routineModelName) { mutableStateOf(settings.routineModelName) }
  var sysInstr by remember(settings.systemInstructions) { mutableStateOf(settings.systemInstructions) }
  var maxTokensStr by remember(settings.maxTokens) { mutableStateOf(settings.maxTokens.toString()) }
  var dailyLimitStr by remember(settings.dailySpendLimitUsd) { mutableStateOf(settings.dailySpendLimitUsd.toString()) }
  var monthlyLimitStr by remember(settings.monthlySpendLimitUsd) { mutableStateOf(settings.monthlySpendLimitUsd.toString()) }
  var apiKeyInput by remember(settings.provider) { mutableStateOf("") }
  val hasStoredKey = viewModel.credentialVault.hasSecret(com.example.ai.CredentialVault.providerApiKeySlot(settings.provider))

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SettingToggleCard(
      title = "Enable Louis AI Engine",
      subtitle = "Home screen remains 100% functional offline even when disabled",
      checked = settings.enabled,
      onCheckedChange = { viewModel.updateAiSettings(settings.copy(enabled = it)) },
    )

    Text("Automation Mode", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      AiAutomationMode.entries.forEach { mode ->
        val selected = settings.automationMode == mode
        Button(
          onClick = { viewModel.updateAiSettings(settings.copy(automationMode = mode)) },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = if (selected) AccentBlue else NavyCard,
              contentColor = if (selected) NavyDeepest else TextPrimary,
            ),
          modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) { Text(mode.label) }
      }
    }
    Text(settings.automationMode.description, style = MaterialTheme.typography.bodyMedium, color = TextMuted)

    Text("AI Provider Plugin", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      AiProviderType.entries.forEach { provider ->
        val selected = settings.provider == provider
        Button(
          onClick = {
            endpoint = provider.defaultEndpoint
            model = provider.defaultModel
            routineModel = provider.routineModel
            viewModel.updateAiSettings(
              settings.copy(
                provider = provider,
                endpointUrl = provider.defaultEndpoint,
                modelName = provider.defaultModel,
                routineModelName = provider.routineModel,
              )
            )
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = if (selected) AccentBlue else NavyCard,
              contentColor = if (selected) NavyDeepest else TextPrimary,
            ),
          modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) { Text(provider.displayName) }
      }
    }

    HubTextField(value = endpoint, onValueChange = { endpoint = it }, label = "Endpoint / Secure Backend URL")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      HubTextField(value = model, onValueChange = { model = it }, label = "Primary Model", modifier = Modifier.weight(1f))
      HubTextField(value = routineModel, onValueChange = { routineModel = it }, label = "Routine Fast Model", modifier = Modifier.weight(1f))
    }

    OutlinedTextField(
      value = apiKeyInput,
      onValueChange = { apiKeyInput = it },
      singleLine = true,
      visualTransformation = PasswordVisualTransformation(),
      label = {
        Text(
          if (hasStoredKey) "API Key / Backend Token (Stored Encrypted — enter to replace)"
          else "API Key / Backend Token (Stored Encrypted Locally)"
        )
      },
      colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedBorderColor = AccentBlue, unfocusedBorderColor = PanelBorder),
      modifier = Modifier.fillMaxWidth(),
    )

    HubTextField(value = sysInstr, onValueChange = { sysInstr = it }, label = "Custom System Instructions", singleLine = false)

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      HubTextField(value = maxTokensStr, onValueChange = { maxTokensStr = it }, label = "Max Tokens", modifier = Modifier.weight(1f))
      HubTextField(value = dailyLimitStr, onValueChange = { dailyLimitStr = it }, label = "Daily Cap ($)", modifier = Modifier.weight(1f))
      HubTextField(value = monthlyLimitStr, onValueChange = { monthlyLimitStr = it }, label = "Monthly Cap ($)", modifier = Modifier.weight(1f))
    }

    Text("AI Response Frequency", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      AiResponseFrequency.entries.forEach { freq ->
        val selected = settings.responseFrequency == freq
        Button(
          onClick = { viewModel.updateAiSettings(settings.copy(responseFrequency = freq)) },
          colors = ButtonDefaults.buttonColors(containerColor = if (selected) AccentBlue else NavyCard, contentColor = if (selected) NavyDeepest else TextPrimary),
          modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) { Text(freq.label) }
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Button(
        onClick = {
          viewModel.updateAiSettings(
            settings.copy(
              endpointUrl = endpoint.trim(),
              modelName = model.trim(),
              routineModelName = routineModel.trim(),
              systemInstructions = sysInstr.trim(),
              maxTokens = maxTokensStr.toIntOrNull()?.coerceIn(128, 4096) ?: settings.maxTokens,
              dailySpendLimitUsd = dailyLimitStr.toDoubleOrNull()?.coerceIn(0.01, 50.0) ?: settings.dailySpendLimitUsd,
              monthlySpendLimitUsd = monthlyLimitStr.toDoubleOrNull()?.coerceIn(0.1, 500.0) ?: settings.monthlySpendLimitUsd,
            )
          )
          if (apiKeyInput.isNotBlank()) {
            viewModel.saveProviderApiKey(settings.provider, apiKeyInput)
            apiKeyInput = ""
          }
          viewModel.showStatus("Saved AI provider configuration")
        },
        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = NavyDeepest),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_save_config"),
      ) {
        Icon(Icons.Rounded.Save, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Save Config", fontWeight = FontWeight.SemiBold)
      }

      OutlinedButton(
        onClick = { viewModel.testAiConnection() },
        enabled = !uiState.aiBusy,
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_test_conn"),
      ) {
        Icon(Icons.Rounded.NetworkCheck, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Test Connection")
      }
    }

    uiState.connectionTestResult?.let { res ->
      Text(res, style = MaterialTheme.typography.bodyLarge, color = AccentBlue)
    }

    val usage = uiState.aiUsage
    Column(
      modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NavyCard).padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text("Usage Statistics", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
      Text(
        "Requests: ${usage.totalRequests} · Cache hits: ${usage.cacheHits} · Last latency: ${usage.lastLatencyMs} ms",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )
      Text(
        "Daily: ${usage.dailyTokens} tok ($${String.format("%.4f", usage.estimatedDailySpendUsd)}) · Monthly: ${usage.monthlyTokens} tok ($${String.format("%.4f", usage.estimatedMonthlySpendUsd)})",
        style = MaterialTheme.typography.bodyMedium,
        color = TextMuted,
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(onClick = { viewModel.clearAiConversations() }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
        Icon(Icons.Rounded.Delete, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Clear History (${uiState.conversations.size})")
      }
      OutlinedButton(onClick = { viewModel.resetAiPreferences() }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Reset AI Preferences")
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdaptiveAndPerfTabContent(uiState: LauncherUiState, viewModel: LauncherViewModel) {
  val settings = uiState.aiSettings
  val metrics = uiState.deviceMetrics

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    uiState.pendingSuggestion?.let { suggestion ->
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NavyCard)
            .border(1.5.dp, AccentBlue, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text("AI Suggestion: ${suggestion.title}", style = MaterialTheme.typography.titleMedium, color = AccentBlue, fontWeight = FontWeight.SemiBold)
        Text(suggestion.rationale, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = { viewModel.approvePendingSuggestion() },
            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = NavyDeepest),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
          ) { Text("Approve") }
          OutlinedButton(
            onClick = { viewModel.dismissPendingSuggestion() },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
          ) { Text("Dismiss") }
        }
      }
    }

    Text("Adaptive Home Controls", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    SettingToggleCard("Time of Day Adaptation", "Morning news/YouTube, evening streaming", settings.adaptTimeOfDay) {
      viewModel.updateAiSettings(settings.copy(adaptTimeOfDay = it))
    }
    SettingToggleCard("Day of Week Adaptation", "Prioritize entertainment on weekends", settings.adaptDayOfWeek) {
      viewModel.updateAiSettings(settings.copy(adaptDayOfWeek = it))
    }
    SettingToggleCard("App Usage Learning", "Surface frequent apps like Stremio without overriding pins", settings.adaptUsageFrequency) {
      viewModel.updateAiSettings(settings.copy(adaptUsageFrequency = it))
    }
    SettingToggleCard("Low Memory Adaptation", "Automatically switch to lighter UI when RAM drops", settings.adaptLowMemory) {
      viewModel.updateAiSettings(settings.copy(adaptLowMemory = it))
    }
    SettingToggleCard("Remember Previous Instructions", "Keep context from past Ask Louis AI customizations", settings.adaptPreviousInstructions) {
      viewModel.updateAiSettings(settings.copy(adaptPreviousInstructions = it))
    }

    HorizontalDivider(color = PanelBorder)
    Text("AI Performance Manager", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      PerformanceProfile.entries.forEach { prof ->
        val selected = uiState.adaptiveConfig.performanceProfile == prof
        Button(
          onClick = { viewModel.setPerformanceProfile(prof) },
          colors = ButtonDefaults.buttonColors(containerColor = if (selected) AccentBlue else NavyCard, contentColor = if (selected) NavyDeepest else TextPrimary),
          modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) { Text(prof.label) }
      }
    }

    if (metrics != null) {
      Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NavyCard).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          "RAM: ${metrics.availableRamMb} MB free / ${metrics.totalRamMb} MB · Storage: ${metrics.freeStorageMb} MB free",
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
        )
        metrics.degradationReasons.forEach { reason ->
          Text("• $reason", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        metrics.safeRecommendations.forEach { rec ->
          Text("✓ $rec", style = MaterialTheme.typography.bodyMedium, color = AccentBlue)
        }
      }
    }

    OutlinedButton(
      onClick = { viewModel.applySafeCacheOptimization() },
      modifier = Modifier.defaultMinSize(minHeight = 48.dp),
    ) {
      Icon(Icons.Rounded.Speed, contentDescription = null)
      Spacer(Modifier.width(6.dp))
      Text("Trim Launcher Cache Safely")
    }
  }
}

@Composable
internal fun SettingToggleCard(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  var focused by remember { mutableStateOf(false) }
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(if (focused) NavyCardFocused else NavyCard)
        .border(
          if (focused) 2.dp else 1.dp,
          if (focused) FocusRingWhite else PanelBorder,
          RoundedCornerShape(14.dp),
        )
        .onFocusChanged { focused = it.isFocused }
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
    }
    Spacer(Modifier.width(12.dp))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
internal fun HubTextField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  singleLine: Boolean = true,
  modifier: Modifier = Modifier,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    singleLine = singleLine,
    label = { Text(label) },
    colors =
      OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedBorderColor = AccentBlue,
        unfocusedBorderColor = PanelBorder,
      ),
    modifier = modifier.fillMaxWidth(),
  )
}
