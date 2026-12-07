package com.example.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb

data class CachedAppGraphics(
  val banner: ImageBitmap?,
  val icon: ImageBitmap?,
  val accentColor: Color,
)

class AppIconCache(context: Context) {
  private val appContext = context.applicationContext
  private val pm: PackageManager = appContext.packageManager

  private val cache: LruCache<String, CachedAppGraphics> =
    object : LruCache<String, CachedAppGraphics>(calculateCacheSizeBytes()) {
      override fun sizeOf(key: String, value: CachedAppGraphics): Int {
        val bannerBytes = value.banner?.let { it.width * it.height * 4 } ?: 0
        val iconBytes = value.icon?.let { it.width * it.height * 4 } ?: 0
        return (bannerBytes + iconBytes).coerceAtLeast(1024)
      }
    }

  fun getCached(app: AppItem): CachedAppGraphics? {
    val cacheKey = "${app.packageName}/${app.activityName}"
    return cache.get(cacheKey)
  }

  fun get(app: AppItem): CachedAppGraphics {
    val cacheKey = "${app.packageName}/${app.activityName}"
    cache.get(cacheKey)?.let {
      return it
    }
    val loaded = loadGraphics(app)
    cache.put(cacheKey, loaded)
    return loaded
  }

  fun prewarm(apps: List<AppItem>, limit: Int = 10) {
    for (app in apps.take(limit)) {
      val cacheKey = "${app.packageName}/${app.activityName}"
      if (cache.get(cacheKey) == null) {
        cache.put(cacheKey, loadGraphics(app))
      }
    }
  }

  fun invalidate(packageName: String) {
    val snapshot = cache.snapshot().keys
    for (key in snapshot) {
      if (key.startsWith("$packageName/")) {
        cache.remove(key)
      }
    }
  }

  fun clearAll() {
    cache.evictAll()
  }

  private fun loadGraphics(app: AppItem): CachedAppGraphics {
    val component = ComponentName(app.packageName, app.activityName)

    val bannerDrawable: Drawable? =
      try {
        pm.getActivityBanner(component) ?: pm.getApplicationBanner(app.packageName)
      } catch (_: Exception) {
        null
      }

    if (bannerDrawable != null) {
      val bannerBitmap =
        drawableToBitmap(bannerDrawable, MAX_BANNER_WIDTH, MAX_BANNER_HEIGHT, preferRgb565 = true)
      if (bannerBitmap != null) {
        return CachedAppGraphics(
          banner = bannerBitmap.asImageBitmap(),
          icon = null,
          accentColor = Color(0xFF15284A),
        )
      }
    }

    val iconDrawable: Drawable? =
      try {
        pm.getActivityIcon(component)
      } catch (_: Exception) {
        try {
          pm.getApplicationIcon(app.packageName)
        } catch (_: Exception) {
          null
        }
      }

    val iconBitmap =
      iconDrawable?.let { drawableToBitmap(it, MAX_ICON_SIZE, MAX_ICON_SIZE, preferRgb565 = false) }
    val accent = iconBitmap?.let { sampleAccentColor(it) } ?: Color(0xFF15284A)

    return CachedAppGraphics(
      banner = null,
      icon = iconBitmap?.asImageBitmap(),
      accentColor = accent,
    )
  }

  private fun drawableToBitmap(
    drawable: Drawable,
    maxWidth: Int,
    maxHeight: Int,
    preferRgb565: Boolean,
  ): Bitmap? {
    return try {
      if (drawable is BitmapDrawable && drawable.bitmap != null) {
        val bmp = drawable.bitmap
        if (bmp.width <= maxWidth && bmp.height <= maxHeight) {
          return bmp
        }
        val ratio = minOf(maxWidth.toFloat() / bmp.width, maxHeight.toFloat() / bmp.height)
        val w = (bmp.width * ratio).toInt().coerceAtLeast(1)
        val h = (bmp.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, w, h, true)
      }

      val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxWidth
      val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxHeight
      val ratio = minOf(1f, minOf(maxWidth.toFloat() / intrinsicW, maxHeight.toFloat() / intrinsicH))
      val width = (intrinsicW * ratio).toInt().coerceAtLeast(1)
      val height = (intrinsicH * ratio).toInt().coerceAtLeast(1)

      val config =
        if (preferRgb565 && drawable.opacity == android.graphics.PixelFormat.OPAQUE) {
          Bitmap.Config.RGB_565
        } else {
          Bitmap.Config.ARGB_8888
        }
      val bitmap = Bitmap.createBitmap(width, height, config)
      val canvas = Canvas(bitmap)
      drawable.setBounds(0, 0, canvas.width, canvas.height)
      drawable.draw(canvas)
      bitmap
    } catch (_: OutOfMemoryError) {
      null
    } catch (_: Exception) {
      null
    }
  }

  private fun sampleAccentColor(bitmap: Bitmap): Color {
    return try {
      val small = Bitmap.createScaledBitmap(bitmap, 4, 4, false)
      var rSum = 0L
      var gSum = 0L
      var bSum = 0L
      var count = 0L
      for (x in 0 until small.width) {
        for (y in 0 until small.height) {
          val pixel = small.getPixel(x, y)
          val alpha = (pixel ushr 24) and 0xFF
          if (alpha > 80) {
            rSum += (pixel ushr 16) and 0xFF
            gSum += (pixel ushr 8) and 0xFF
            bSum += pixel and 0xFF
            count++
          }
        }
      }
      if (small !== bitmap) {
        small.recycle()
      }
      if (count == 0L) {
        Color(0xFF15284A)
      } else {
        val avgR = ((rSum / count).toInt() * 0.42f).toInt().coerceIn(10, 105)
        val avgG = ((gSum / count).toInt() * 0.42f).toInt().coerceIn(18, 115)
        val avgB = ((bSum / count).toInt() * 0.52f).toInt().coerceIn(32, 140)
        Color(android.graphics.Color.rgb(avgR, avgG, avgB)).copy(alpha = 0.85f)
      }
    } catch (_: Exception) {
      Color(Color(0xFF15284A).toArgb())
    }
  }

  companion object {
    private const val MAX_ICON_SIZE = 128
    private const val MAX_BANNER_WIDTH = 320
    private const val MAX_BANNER_HEIGHT = 180

    private fun calculateCacheSizeBytes(): Int {
      val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
      val targetBytes = (maxMemoryKb / 10) * 1024
      return targetBytes.coerceIn(4 * 1024 * 1024, 16 * 1024 * 1024)
    }
  }
}
