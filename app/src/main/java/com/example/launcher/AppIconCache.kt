package com.example.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

class AppIconCache(context: Context) {
  private val pm: PackageManager = context.applicationContext.packageManager
  private val cache = LruCache<String, ImageBitmap>(64)

  fun getCached(app: AppItem): ImageBitmap? = cache.get(key(app))

  fun get(app: AppItem): ImageBitmap? {
    val k = key(app)
    cache.get(k)?.let { return it }

    val drawable =
      try {
        pm.getActivityIcon(ComponentName(app.packageName, app.activityName))
      } catch (_: Exception) {
        try {
          pm.getApplicationIcon(app.packageName)
        } catch (_: Exception) {
          null
        }
      } ?: return null

    val bitmap = drawableToBitmap(drawable) ?: return null
    return bitmap.asImageBitmap().also { cache.put(k, it) }
  }

  fun invalidate(packageName: String) {
    val snapshot = cache.snapshot().keys
    for (k in snapshot) {
      if (k.startsWith("$packageName/")) {
        cache.remove(k)
      }
    }
  }

  private fun key(app: AppItem): String = "${app.packageName}/${app.activityName}"

  private fun drawableToBitmap(drawable: Drawable): Bitmap? {
    return try {
      if (drawable is BitmapDrawable && drawable.bitmap != null) {
        val bmp = drawable.bitmap
        if (bmp.width <= ICON_SIZE && bmp.height <= ICON_SIZE) return bmp
        val ratio = minOf(ICON_SIZE.toFloat() / bmp.width, ICON_SIZE.toFloat() / bmp.height)
        return Bitmap.createScaledBitmap(
          bmp,
          (bmp.width * ratio).toInt().coerceAtLeast(1),
          (bmp.height * ratio).toInt().coerceAtLeast(1),
          true,
        )
      }
      val bitmap = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bitmap)
      drawable.setBounds(0, 0, canvas.width, canvas.height)
      drawable.draw(canvas)
      bitmap
    } catch (_: Exception) {
      null
    }
  }

  companion object {
    private const val ICON_SIZE = 96
  }
}
