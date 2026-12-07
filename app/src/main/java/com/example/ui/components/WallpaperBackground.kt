package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.launcher.PreferencesStore
import com.example.launcher.WallpaperOption
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.NavyMid
import com.example.ui.theme.NavySurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun parseSafeHexColor(hex: String?, fallback: Color): Color {
  if (hex.isNullOrBlank()) return fallback
  return try {
    Color(android.graphics.Color.parseColor(hex))
  } catch (_: Exception) {
    fallback
  }
}

@Composable
fun WallpaperBackground(
  wallpaperOption: WallpaperOption,
  dimAlpha: Float,
  customWallpaperVersion: Long,
  primaryBgHex: String = "#030916",
  secondaryBgHex: String = "#0F2347",
  accentHex: String = "#4BA3FF",
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val primaryColor = parseSafeHexColor(primaryBgHex, NavyDeepest)
  val secondaryColor = parseSafeHexColor(secondaryBgHex, NavySurface)
  val accentColor = parseSafeHexColor(accentHex, AccentBlue)

  val customBitmap: ImageBitmap? by
    produceState<ImageBitmap?>(
      initialValue = null,
      key1 = wallpaperOption,
      key2 = customWallpaperVersion,
    ) {
      value =
        if (wallpaperOption == WallpaperOption.CUSTOM_IMAGE) {
          withContext(Dispatchers.IO) {
            val file = PreferencesStore(context).getCustomWallpaperFile()
            if (file.exists() && file.length() > 0L) {
              try {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
              } catch (_: Exception) {
                null
              }
            } else {
              null
            }
          }
        } else {
          null
        }
    }

  Box(modifier = modifier.fillMaxSize().background(primaryColor)) {
    Crossfade(
      targetState = wallpaperOption,
      animationSpec = tween(durationMillis = 350),
      label = "wallpaper_crossfade",
    ) { option ->
      when (option) {
        WallpaperOption.NAVY_GRADIENT ->
          AdaptiveGradientWallpaper(primaryColor, secondaryColor, accentColor)
        WallpaperOption.AURORA_NAVY -> {
          Image(
            painter = painterResource(id = R.drawable.img_wallpaper_aurora_navy_1796679152759),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        WallpaperOption.MIDNIGHT_HORIZON -> {
          Image(
            painter = painterResource(id = R.drawable.img_wallpaper_midnight_horizon_1796679152602),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        WallpaperOption.OBSIDIAN_WAVES -> {
          Image(
            painter = painterResource(id = R.drawable.img_wallpaper_obsidian_waves_1796679153196),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        WallpaperOption.CUSTOM_IMAGE -> {
          val bmp = customBitmap
          if (bmp != null) {
            Image(
              bitmap = bmp,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            AdaptiveGradientWallpaper(primaryColor, secondaryColor, accentColor)
          }
        }
      }
    }

    if (wallpaperOption != WallpaperOption.NAVY_GRADIENT) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    primaryColor.copy(alpha = (dimAlpha + 0.15f).coerceAtMost(0.85f)),
                    primaryColor.copy(alpha = dimAlpha),
                    primaryColor.copy(alpha = (dimAlpha + 0.2f).coerceAtMost(0.9f)),
                  )
              )
            )
      )
    }
  }
}

@Composable
private fun AdaptiveGradientWallpaper(
  primaryColor: Color,
  secondaryColor: Color,
  accentColor: Color,
) {
  val midColor =
    if (primaryColor == NavyDeepest && secondaryColor == NavySurface) NavyMid else secondaryColor
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.linearGradient(
            colors = listOf(primaryColor, midColor, secondaryColor, primaryColor),
            start = Offset(0f, 0f),
            end = Offset(1800f, 1100f),
          )
        )
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(accentColor.copy(alpha = 0.20f), Color.Transparent),
              center = Offset(960f, 180f),
              radius = 1200f,
            )
          )
    )
  }
}
