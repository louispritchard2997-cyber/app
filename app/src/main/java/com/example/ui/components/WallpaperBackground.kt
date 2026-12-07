package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.launcher.PreferencesStore
import com.example.launcher.WallpaperOption
import com.example.ui.theme.NavyDeepest
import com.example.ui.theme.NavyMid
import com.example.ui.theme.NavySurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val NavyGradientBrush =
  Brush.linearGradient(
    colors = listOf(NavyDeepest, NavyMid, NavySurface, NavyDeepest),
    start = Offset(0f, 0f),
    end = Offset(1600f, 1000f),
  )

private object WallpaperBitmapCache {
  private val cache = LruCache<String, ImageBitmap>(2)

  fun get(key: String): ImageBitmap? = cache.get(key)

  fun put(key: String, bmp: ImageBitmap) {
    cache.put(key, bmp)
  }
}

@Composable
fun WallpaperBackground(
  wallpaperOption: WallpaperOption,
  dimAlpha: Float,
  customWallpaperVersion: Long,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val cacheKey =
    if (wallpaperOption == WallpaperOption.CUSTOM_IMAGE) "custom_$customWallpaperVersion"
    else wallpaperOption.id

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

  if (wallpaperOption == WallpaperOption.NAVY_GRADIENT || decodedBitmap == null) {
    Box(modifier = modifier.fillMaxSize().background(NavyGradientBrush))
  } else {
    val dimBrush =
      remember(dimAlpha) {
        Brush.verticalGradient(
          colors =
            listOf(
              NavyDeepest.copy(alpha = (dimAlpha + 0.14f).coerceAtMost(0.85f)),
              NavyDeepest.copy(alpha = dimAlpha),
              NavyDeepest.copy(alpha = (dimAlpha + 0.22f).coerceAtMost(0.92f)),
            )
        )
      }
    Box(modifier = modifier.fillMaxSize().background(NavyDeepest)) {
      decodedBitmap?.let { bmp ->
        Image(
          bitmap = bmp,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      Box(modifier = Modifier.fillMaxSize().background(dimBrush))
    }
  }
}

private fun decodeSampledResource(
  res: android.content.res.Resources,
  resId: Int,
): Bitmap? {
  return try {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(res, resId, opts)
    opts.inSampleSize = computeSampleSize(opts.outWidth, opts.outHeight, 1280, 720)
    opts.inJustDecodeBounds = false
    opts.inPreferredConfig = Bitmap.Config.RGB_565
    BitmapFactory.decodeResource(res, resId, opts)
  } catch (_: OutOfMemoryError) {
    null
  } catch (_: Exception) {
    null
  }
}

private fun decodeSampledFile(path: String): Bitmap? {
  return try {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, opts)
    opts.inSampleSize = computeSampleSize(opts.outWidth, opts.outHeight, 1280, 720)
    opts.inJustDecodeBounds = false
    opts.inPreferredConfig = Bitmap.Config.RGB_565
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
