package com.example.ui.components

import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.NavyCard
import com.example.ui.theme.NavyCardFocused
import com.example.ui.theme.PanelBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * TV-friendly text input that stays in a non-editing D-pad navigable state until explicitly
 * clicked or activated with OK/Enter, preventing Fire TV from auto-opening the on-screen keyboard
 * while browsing forms.
 */
@Composable
fun TvTextField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  singleLine: Boolean = true,
  isPassword: Boolean = false,
  placeholder: String? = null,
  imeAction: ImeAction = ImeAction.Done,
  focusRequester: FocusRequester? = null,
  onImeSubmit: (() -> Unit)? = null,
) {
  var isEditing by remember { mutableStateOf(false) }
  var isFocused by remember { mutableStateOf(false) }
  var editHadFocus by remember { mutableStateOf(false) }
  var restoreBrowseFocus by remember { mutableStateOf(false) }
  val editFocusRequester = remember { FocusRequester() }
  val browseFocusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current

  BackHandler(enabled = isEditing) {
    restoreBrowseFocus = true
    isEditing = false
    editHadFocus = false
    keyboardController?.hide()
  }

  LaunchedEffect(isEditing) {
    if (isEditing) {
      editHadFocus = false
      try {
        editFocusRequester.requestFocus()
        keyboardController?.show()
      } catch (_: Exception) {
      }
    } else if (restoreBrowseFocus) {
      restoreBrowseFocus = false
      try {
        browseFocusRequester.requestFocus()
      } catch (_: Exception) {
      }
    }
  }

  if (isEditing) {
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      singleLine = singleLine,
      visualTransformation =
        if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
      label = { Text(label) },
      keyboardOptions = KeyboardOptions(imeAction = imeAction),
      keyboardActions =
        KeyboardActions(
          onDone = {
            restoreBrowseFocus = true
            isEditing = false
            editHadFocus = false
            keyboardController?.hide()
            onImeSubmit?.invoke()
          },
          onSend = {
            restoreBrowseFocus = true
            isEditing = false
            editHadFocus = false
            keyboardController?.hide()
            onImeSubmit?.invoke()
          },
        ),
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
      modifier =
        modifier
          .fillMaxWidth()
          .focusRequester(editFocusRequester)
          .onFocusChanged { state ->
            if (state.isFocused) {
              editHadFocus = true
            } else if (editHadFocus) {
              isEditing = false
              editHadFocus = false
              keyboardController?.hide()
            }
          },
    )
  } else {
    val displayText =
      when {
        value.isBlank() -> placeholder ?: "Press OK or tap to type"
        isPassword -> "•".repeat(value.length.coerceIn(6, 18))
        else -> value
      }
    val shape = RoundedCornerShape(12.dp)

    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 56.dp)
          .clip(shape)
          .background(if (isFocused) NavyCardFocused else NavyCard.copy(alpha = 0.65f))
          .border(
            width = if (isFocused) 2.dp else 1.dp,
            color = if (isFocused) FocusRingWhite else PanelBorder,
            shape = shape,
          )
          .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
          .focusRequester(browseFocusRequester)
          .onFocusChanged { isFocused = it.isFocused }
          .onPreviewKeyEvent { keyEvent ->
            val code = keyEvent.nativeKeyEvent.keyCode
            val isSelect =
              code == NativeKeyEvent.KEYCODE_DPAD_CENTER ||
                code == NativeKeyEvent.KEYCODE_ENTER ||
                code == NativeKeyEvent.KEYCODE_NUMPAD_ENTER
            if (isSelect) {
              if (keyEvent.type == KeyEventType.KeyUp) {
                isEditing = true
              }
              true
            } else {
              false
            }
          }
          .clickable { isEditing = true }
          .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (isFocused) FocusRingWhite else AccentBlue,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          if (isFocused) {
            Text(
              text = "Click to type",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.72f),
            )
          }
        }
        Text(
          text = displayText,
          style = MaterialTheme.typography.bodyLarge,
          color = if (value.isBlank()) TextMuted else TextPrimary,
          maxLines = if (singleLine) 1 else 3,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
