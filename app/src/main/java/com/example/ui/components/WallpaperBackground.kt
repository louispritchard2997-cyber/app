package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.launcher.PreferencesStore
import com.example.launcher.WallpaperOption
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.NavyMid
import com.example.ui.theme.NavySurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object WallpaperBitmapCache {
  private val cache = LruCache<String, ImageBitmap>(3)

  fun get(key: String): ImageBitmap? = cache.get(key)

  fun put(key: String, bmp: ImageBitmap) {
    cache.put(key, bmp)
  }

  fun clearCustom() {
    cache.remove("custom_wallpaper")
  }
}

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
  primaryBgHex: String = "#040914",
  secondaryBgHex: String = "#102244",
  accentHex: String = "#56A8FF",
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val primaryColor = remember(primaryBgHex) { parseSafeHexColor(primaryBgHex, NavyDeepest) }
  val secondaryColor = remember(secondaryBgHex) { parseSafeHexColor(secondaryBgHex, NavySurface) }
  val accentColor = remember(accentHex) { parseSafeHexColor(accentHex, AccentBlue) }

  val cacheKey =
    when (wallpaperOption) {
      WallpaperOption.CUSTOM_IMAGE -> "custom_$customWallpaperVersion"
      else -> wallpaperOption.id
    }

  val decodedBitmap: ImageBitmap? by
    produceState<ImageBitmap?>(
      initialValue = WallpaperBitmapCache.get(cacheKey),
      key1 = wallpaperOption,
      key2 = customWallpaperVersion,
    ) {
      if (wallpaperOption == WallpaperOption.NAVY_GRADIENT) {
        value = null
        return@produceState
      }
      WallpaperBitmapCache.get(cacheKey)?.let {
        value = it
        return@produceState
      }
      value =
        withContext(Dispatchers.IO) {
          val bmp =
            when (wallpaperOption) {
              WallpaperOption.AURORA_NAVY ->
                decodeSampledResource(context.resources, R.drawable.img_wallpaper_aurora_navy_1796679152759)
              WallpaperOption.MIDNIGHT_HORIZON ->
                decodeSampledResource(context.resources, R.drawable.img_wallpaper_midnight_horizon_1796679152602)
              WallpaperOption.OBSIDIAN_WAVES ->
                decodeSampledResource(context.resources, R.drawable.img_wallpaper_obsidian_waves_1796679153196)
              WallpaperOption.CUSTOM_IMAGE -> {
                val file = PreferencesStore(context).getCustomWallpaperFile()
                if (file.exists() && file.length() > 0L) {
                  decodeSampledFile(file.absolutePath)
                } else {
                  null
                }
              }
              WallpaperOption.NAVY_GRADIENT -> null
            }
          bmp?.asImageBitmap()?.also { WallpaperBitmapCache.put(cacheKey, it) }
        }
    }

  val dimBrush =
    remember(primaryColor, dimAlpha) {
      Brush.verticalGradient(
        colors =
          listOf(
            primaryColor.copy(alpha = (dimAlpha + 0.14f).coerceAtMost(0.85f)),
            primaryColor.copy(alpha = dimAlpha),
            primaryColor.copy(alpha = (dimAlpha + 0.22f).coerceAtMost(0.92f)),
          )
      )
    }

  Box(modifier = modifier.fillMaxSize().background(primaryColor)) {
    Crossfade(
      targetState = wallpaperOption,
      animationSpec = tween(durationMillis = 220),
      label = "wallpaper_crossfade",
    ) { option ->
      if (option == WallpaperOption.NAVY_GRADIENT || decodedBitmap == null) {
        AdaptiveGradientWallpaper(primaryColor, secondaryColor, accentColor)
      } else {
        decodedBitmap?.let { bmp ->
          Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }

    if (wallpaperOption != WallpaperOption.NAVY_GRADIENT && decodedBitmap != null) {
      Box(modifier = Modifier.fillMaxSize().background(dimBrush))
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
  val baseBrush =
    remember(primaryColor, midColor, secondaryColor) {
      Brush.linearGradient(
        colors = listOf(primaryColor, midColor, secondaryColor, primaryColor),
        start = Offset(0f, 0f),
        end = Offset(1600f, 1000f),
      )
    }
  val glowBrush =
    remember(accentColor) {
      Brush.radialGradient(
        colors = listOf(accentColor.copy(alpha = 0.16f), Color.Transparent),
        center = Offset(960f, 140f),
        radius = 1100f,
      )
    }

  Box(modifier = Modifier.fillMaxSize().background(baseBrush)) {
    Box(modifier = Modifier.fillMaxSize().background(glowBrush))
  }
}

private fun decodeSampledResource(
  res: android.content.res.Resources,
  resId: Int,
): android.graphics.Bitmap? {
  return try {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(res, resId, opts)
    opts.inSampleSize = computeSampleSize(opts.outWidth, opts.outHeight, 1280, 720)
    opts.inJustDecodeBounds = false
    BitmapFactory.decodeResource(res, resId, opts)
  } catch (_: OutOfMemoryError) {
    null
  } catch (_: Exception) {
    null
  }
}

private fun decodeSampledFile(path: String): android.graphics.Bitmap? {
  return try {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, opts)
    opts.inSampleSize = computeSampleSize(opts.outWidth, opts.outHeight, 1280, 720)
    opts.inJustDecodeBounds = false
    BitmapFactory.decodeFile(path, opts)
  } catch (_: OutOfMemoryError) {
    null
  } catch (_: Exception) {
    null
  }
}

private fun computeSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
  var inSampleSize = 1
  if (height > reqH || width > reqW) {
    val halfH = height / 2
    val halfW = width / 2
    while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
      inSampleSize *= 2
    }
  }
  return inSampleSize
}
