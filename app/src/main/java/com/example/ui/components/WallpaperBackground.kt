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
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.NavyMid
import com.example.ui.theme.NavySurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WallpaperBackground(
  wallpaperOption: WallpaperOption,
  dimAlpha: Float,
  customWallpaperVersion: Long,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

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

  Box(modifier = modifier.fillMaxSize().background(NavyDeepest)) {
    Crossfade(
      targetState = wallpaperOption,
      animationSpec = tween(durationMillis = 450),
      label = "wallpaper_crossfade",
    ) { option ->
      when (option) {
        WallpaperOption.NAVY_GRADIENT -> DefaultNavyGradientWallpaper()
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
            DefaultNavyGradientWallpaper()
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
                    NavyDeepest.copy(alpha = (dimAlpha + 0.15f).coerceAtMost(0.85f)),
                    NavyDeepest.copy(alpha = dimAlpha),
                    NavyDeepest.copy(alpha = (dimAlpha + 0.2f).coerceAtMost(0.9f)),
                  )
              )
            )
      )
    }
  }
}

@Composable
private fun DefaultNavyGradientWallpaper() {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.linearGradient(
            colors = listOf(NavyDeepest, NavyMid, NavySurface, Color(0xFF071329)),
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
              colors = listOf(Color(0x332C62B5), Color.Transparent),
              center = Offset(960f, 180f),
              radius = 1200f,
            )
          )
    )
  }
}
