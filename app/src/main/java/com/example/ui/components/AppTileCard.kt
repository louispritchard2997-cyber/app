package com.example.ui.components

import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ai.AdaptiveUiConfig
import com.example.ai.AnimationIntensity
import com.example.ai.FocusEffectStyle
import com.example.launcher.AppIconCache
import com.example.launcher.AppItem
import com.example.launcher.CachedAppGraphics
import com.example.ui.theme.AccentGold
import com.example.ui.theme.FocusGlowIce
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.NavyCard
import com.example.ui.theme.ReorderAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TileShape = RoundedCornerShape(18.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTileCard(
  app: AppItem,
  iconCache: AppIconCache,
  columnCount: Int,
  adaptiveConfig: AdaptiveUiConfig,
  isReorderMode: Boolean,
  isReorderingThis: Boolean,
  focusRequester: FocusRequester? = null,
  onLaunch: () -> Unit,
  onOpenOptions: () -> Unit,
  onReorderMove: (Int) -> Unit,
  onFinishReorder: () -> Unit,
  onOpenQuickSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isFocused by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  var longPressJob by remember { mutableStateOf<Job?>(null) }
  var longPressTriggered by remember { mutableStateOf(false) }

  val accentThemeColor =
    remember(adaptiveConfig.accentColorHex) {
      parseSafeHexColor(adaptiveConfig.accentColorHex, FocusGlowIce)
    }

  // Synchronous RAM lookup first — avoids coroutine thrashing & blank flicker during scrolling
  var graphics by
    remember(app.packageName, app.activityName) {
      mutableStateOf<CachedAppGraphics?>(iconCache.getCached(app))
    }

  LaunchedEffect(app.packageName, app.activityName) {
    if (graphics == null) {
      graphics = withContext(Dispatchers.IO) { iconCache.get(app) }
    }
  }

  LaunchedEffect(isReorderingThis) {
    if (isReorderingThis) {
      focusRequester?.requestFocus()
    }
  }

  val focusScaleTarget =
    when {
      isReorderingThis -> 1.09f
      !isFocused -> 1.0f
      adaptiveConfig.focusEffect == FocusEffectStyle.CRISP_RING -> 1.03f
      adaptiveConfig.focusEffect == FocusEffectStyle.SUBTLE_SCALE -> 1.045f
      else -> 1.07f
    }

  val scale by
    if (adaptiveConfig.animationIntensity == AnimationIntensity.NONE) {
      remember(focusScaleTarget) { mutableStateOf(focusScaleTarget) }
    } else {
      animateFloatAsState(
        targetValue = focusScaleTarget,
        animationSpec =
          when (adaptiveConfig.animationIntensity) {
            AnimationIntensity.REDUCED -> tween(75)
            AnimationIntensity.SUBTLE -> tween(110)
            else -> spring(dampingRatio = 0.82f, stiffness = 540f)
          },
        label = "tile_scale",
      )
    }

  val borderColor =
    when {
      isReorderingThis -> ReorderAmber
      isFocused && adaptiveConfig.focusEffect == FocusEffectStyle.HIGH_CONTRAST -> accentThemeColor
      isFocused -> FocusRingWhite
      else -> Color.White.copy(alpha = 0.08f)
    }

  val cardBgBrush =
    remember(graphics?.accentColor) {
      Brush.linearGradient(
        colors = listOf(graphics?.accentColor ?: NavyCard, Color(0xFF0A1426)),
        start = Offset(0f, 0f),
        end = Offset(340f, 220f),
      )
    }

  Column(
    modifier =
      modifier
        .zIndex(if (isFocused || isReorderingThis) 2f else 0f)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .onFocusChanged { focusState ->
          isFocused = focusState.isFocused
          if (!focusState.isFocused) {
            longPressJob?.cancel()
            longPressJob = null
          }
        }
        .focusable()
        .onPreviewKeyEvent { keyEvent ->
          val native = keyEvent.nativeKeyEvent
          val keyCode = native.keyCode

          if (isReorderingThis) {
            if (keyEvent.type == KeyEventType.KeyDown) {
              when (keyCode) {
                NativeKeyEvent.KEYCODE_DPAD_LEFT -> {
                  onReorderMove(-1)
                  return@onPreviewKeyEvent true
                }
                NativeKeyEvent.KEYCODE_DPAD_RIGHT -> {
                  onReorderMove(1)
                  return@onPreviewKeyEvent true
                }
                NativeKeyEvent.KEYCODE_DPAD_UP -> {
                  onReorderMove(-columnCount)
                  return@onPreviewKeyEvent true
                }
                NativeKeyEvent.KEYCODE_DPAD_DOWN -> {
                  onReorderMove(columnCount)
                  return@onPreviewKeyEvent true
                }
                NativeKeyEvent.KEYCODE_DPAD_CENTER,
                NativeKeyEvent.KEYCODE_ENTER,
                NativeKeyEvent.KEYCODE_NUMPAD_ENTER,
                NativeKeyEvent.KEYCODE_BACK -> {
                  onFinishReorder()
                  return@onPreviewKeyEvent true
                }
              }
            }
            return@onPreviewKeyEvent false
          }

          if (
            keyCode == NativeKeyEvent.KEYCODE_MENU ||
              keyCode == NativeKeyEvent.KEYCODE_SETTINGS
          ) {
            if (keyEvent.type == KeyEventType.KeyUp) {
              onOpenQuickSettings()
            }
            return@onPreviewKeyEvent true
          }

          val isSelectKey =
            keyCode == NativeKeyEvent.KEYCODE_DPAD_CENTER ||
              keyCode == NativeKeyEvent.KEYCODE_ENTER ||
              keyCode == NativeKeyEvent.KEYCODE_NUMPAD_ENTER

          if (isSelectKey) {
            when (keyEvent.type) {
              KeyEventType.KeyDown -> {
                if (native.repeatCount == 0) {
                  longPressTriggered = false
                  longPressJob?.cancel()
                  longPressJob =
                    scope.launch {
                      delay(430L)
                      longPressTriggered = true
                      onOpenOptions()
                    }
                } else if (native.isLongPress && !longPressTriggered) {
                  longPressTriggered = true
                  longPressJob?.cancel()
                  onOpenOptions()
                }
                true
              }
              KeyEventType.KeyUp -> {
                longPressJob?.cancel()
                longPressJob = null
                if (!longPressTriggered && !isReorderMode) {
                  onLaunch()
                }
                longPressTriggered = false
                true
              }
              else -> false
            }
          } else {
            false
          }
        }
        .combinedClickable(
          onClick = { if (isReorderingThis) onFinishReorder() else onLaunch() },
          onLongClick = onOpenOptions,
        )
        .testTag("app_tile_${app.packageName}"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .aspectRatio(adaptiveConfig.tileSize.aspectRatio)
          .clip(TileShape)
          .background(cardBgBrush)
          .border(
            width =
              when {
                isReorderingThis -> 2.5.dp
                isFocused && adaptiveConfig.focusEffect == FocusEffectStyle.HIGH_CONTRAST -> 3.dp
                isFocused -> 2.5.dp
                else -> 1.dp
              },
            color = borderColor,
            shape = TileShape,
          ),
      contentAlignment = Alignment.Center,
    ) {
      val currentGraphics = graphics
      val banner = currentGraphics?.banner
      val icon = currentGraphics?.icon

      if (banner != null) {
        Image(
          bitmap = banner,
          contentDescription = app.displayLabel,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else if (icon != null) {
        Image(
          bitmap = icon,
          contentDescription = app.displayLabel,
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(0.50f),
        )
      } else {
        Icon(
          imageVector = Icons.Rounded.Apps,
          contentDescription = app.displayLabel,
          tint = TextSecondary,
          modifier = Modifier.size(40.dp),
        )
      }

      if (isFocused && adaptiveConfig.focusEffect != FocusEffectStyle.CRISP_RING) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color.White.copy(alpha = 0.06f))
        )
      }

      if (isReorderingThis) {
        Box(
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(8.dp)
              .size(22.dp)
              .clip(CircleShape)
              .background(ReorderAmber),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.OpenWith,
            contentDescription = "Reordering",
            tint = Color.Black,
            modifier = Modifier.size(13.dp),
          )
        }
      } else if (app.isPinned && isFocused) {
        Box(
          modifier =
            Modifier.align(Alignment.TopEnd)
              .padding(9.dp)
              .size(7.dp)
              .clip(CircleShape)
              .background(AccentGold)
        )
      }
    }

    Spacer(modifier = Modifier.height(7.dp))

    Text(
      text = app.displayLabel,
      style =
        MaterialTheme.typography.titleMedium.copy(
          fontSize = (14f * adaptiveConfig.typographyScale).sp
        ),
      fontWeight = if (isFocused || isReorderingThis) FontWeight.SemiBold else FontWeight.Normal,
      color =
        when {
          isReorderingThis -> ReorderAmber
          isFocused -> TextPrimary
          else -> TextSecondary.copy(alpha = 0.70f)
        },
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
  }
}
