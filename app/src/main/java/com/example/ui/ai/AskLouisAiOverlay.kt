package com.example.ui.ai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.ai.AdaptiveUiConfig
import com.example.ui.components.parseSafeHexColor
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.OverlayScrim
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskLouisAiOverlay(
  currentConfig: AdaptiveUiConfig,
  previewConfig: AdaptiveUiConfig?,
  mediaQaAnswer: String?,
  isBusy: Boolean,
  canUndo: Boolean,
  canRedo: Boolean,
  onSubmitCustomizePrompt: (String) -> Unit,
  onSubmitMediaQuestion: (String) -> Unit,
  onApprovePreview: () -> Unit,
  onDiscardPreview: () -> Unit,
  onSaveAsDashboard: (String) -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onRestoreDefault: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  var promptText by remember { mutableStateOf("") }
  var isMediaMode by remember { mutableStateOf(false) }
  val firstFocus = remember { FocusRequester() }

  LaunchedEffect(Unit) { firstFocus.requestFocus() }

  val customizePresets =
    listOf(
      "Make my interface look like Apple TV",
      "Give me a cinematic black and gold theme",
      "Make everything faster",
      "Remove unnecessary animations",
      "Put my favourite streaming apps first",
      "Create a football-themed dashboard",
      "Create a nighttime viewing layout",
      "Make application icons larger",
      "Make the interface more minimalist",
    )

  val mediaPresets =
    listOf(
      "What was I watching last night?",
      "What should I watch next?",
      "Find me something funny under 30 minutes",
      "Find a thriller similar to the last film I watched",
      "Show me television series I haven't finished",
    )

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
        Modifier.widthIn(max = 780.dp)
          .fillMaxWidth()
          .fillMaxHeight(0.92f)
          .clip(RoundedCornerShape(24.dp))
          .background(PanelSurface)
          .border(1.dp, PanelBorder, RoundedCornerShape(24.dp))
          .clickable(enabled = false, onClick = {})
          .verticalScroll(rememberScrollState())
          .padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = AccentBlue,
            modifier = Modifier.size(26.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "Ask Louis AI",
              style = MaterialTheme.typography.headlineMedium,
              color = TextPrimary,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Active Theme: ${currentConfig.themeName} · ${currentConfig.gridColumns} columns",
              style = MaterialTheme.typography.bodyMedium,
              color = TextMuted,
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onUndo,
            enabled = canUndo,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_undo"),
          ) {
            Icon(Icons.Rounded.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Undo")
          }
          OutlinedButton(
            onClick = onRedo,
            enabled = canRedo,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_redo"),
          ) {
            Icon(Icons.Rounded.Redo, contentDescription = "Redo", modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Redo")
          }
          OutlinedButton(
            onClick = onRestoreDefault,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_restore_default"),
          ) {
            Icon(
              Icons.Rounded.RestartAlt,
              contentDescription = "Restore Default",
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text("Default")
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ModeChipButton(
          selected = !isMediaMode,
          icon = Icons.Rounded.AutoAwesome,
          label = "Customize Interface",
          onClick = { isMediaMode = false },
          modifier = Modifier.focusRequester(firstFocus).testTag("ask_mode_customize"),
        )
        ModeChipButton(
          selected = isMediaMode,
          icon = Icons.Rounded.Movie,
          label = "Continue Watching Q&A",
          onClick = { isMediaMode = true },
          modifier = Modifier.testTag("ask_mode_watching"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = promptText,
          onValueChange = { promptText = it },
          singleLine = true,
          label = {
            Text(
              if (isMediaMode) "Ask about what to watch next..."
              else "Describe how you want Louis TV to look or behave..."
            )
          },
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions =
            KeyboardActions(
              onSend = {
                if (isMediaMode) onSubmitMediaQuestion(promptText)
                else onSubmitCustomizePrompt(promptText)
              }
            ),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedTextColor = TextPrimary,
              unfocusedTextColor = TextPrimary,
              focusedBorderColor = AccentBlue,
              unfocusedBorderColor = PanelBorder,
            ),
          modifier = Modifier.weight(1f).testTag("ask_ai_input"),
        )

        Button(
          onClick = {
            if (isMediaMode) onSubmitMediaQuestion(promptText)
            else onSubmitCustomizePrompt(promptText)
          },
          enabled = !isBusy && promptText.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = NavyDeepest),
          modifier = Modifier.defaultMinSize(minHeight = 52.dp).testTag("ask_ai_submit"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = NavyDeepest)
          } else {
            Text(if (isMediaMode) "Ask" else "Preview", fontWeight = FontWeight.SemiBold)
          }
        }
      }

      Text(
        text = if (isMediaMode) "Quick Questions" else "Quick Instructions",
        style = MaterialTheme.typography.labelLarge,
        color = TextSecondary,
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val list = if (isMediaMode) mediaPresets else customizePresets
        list.forEach { preset ->
          OutlinedButton(
            onClick = {
              promptText = preset
              if (isMediaMode) onSubmitMediaQuestion(preset)
              else onSubmitCustomizePrompt(preset)
            },
            modifier = Modifier.defaultMinSize(minHeight = 44.dp),
          ) {
            Text(preset, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
          }
        }
      }

      if (isMediaMode && !mediaQaAnswer.isNullOrBlank()) {
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(NavyCard)
              .border(1.dp, AccentBlue.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
              .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Verified Watching Insights",
            style = MaterialTheme.typography.titleMedium,
            color = AccentBlue,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = mediaQaAnswer,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
          )
        }
      }

      if (!isMediaMode && previewConfig != null) {
        val bg1 = parseSafeHexColor(previewConfig.backgroundPrimaryHex, NavyDeepest)
        val bg2 = parseSafeHexColor(previewConfig.backgroundSecondaryHex, NavyCard)
        val acc = parseSafeHexColor(previewConfig.accentColorHex, AccentBlue)

        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(NavyCard)
              .border(1.5.dp, acc, RoundedCornerShape(18.dp))
              .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Preview: ${previewConfig.themeName}",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = previewConfig.summaryNote,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(bg1).border(1.dp, PanelBorder, CircleShape))
              Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(bg2).border(1.dp, PanelBorder, CircleShape))
              Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(acc).border(1.dp, PanelBorder, CircleShape))
            }
          }

          Text(
            text =
              "Layout: ${previewConfig.layoutStyle.label} · ${previewConfig.gridColumns} columns · " +
                "Tiles: ${previewConfig.tileSize.label} · Animations: ${previewConfig.animationIntensity.label} · " +
                "Profile: ${previewConfig.performanceProfile.label}",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
          ) {
            OutlinedButton(
              onClick = onDiscardPreview,
              modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("preview_discard"),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Discard")
            }
            OutlinedButton(
              onClick = { onSaveAsDashboard(previewConfig.themeName) },
              modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("preview_save_dash"),
            ) {
              Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Save Dashboard")
            }
            Button(
              onClick = onApprovePreview,
              colors = ButtonDefaults.buttonColors(containerColor = acc, contentColor = NavyDeepest),
              modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("preview_apply"),
            ) {
              Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Approve & Apply", fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ModeChipButton(
  selected: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Button(
    onClick = onClick,
    colors =
      ButtonDefaults.buttonColors(
        containerColor = if (selected) AccentBlue else NavyCard,
        contentColor = if (selected) NavyDeepest else TextPrimary,
      ),
    modifier = modifier.defaultMinSize(minHeight = 48.dp),
  ) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
  }
}
