package com.example.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import org.json.JSONArray
import org.json.JSONObject

class PreferencesStore(context: Context) {
  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getPinnedOrder(): List<String> = readStringList(KEY_PINNED_ORDER)

  fun setPinnedOrder(order: List<String>) {
    writeStringList(KEY_PINNED_ORDER, order)
  }

  fun getCustomOrder(): List<String> = readStringList(KEY_CUSTOM_ORDER)

  fun setCustomOrder(order: List<String>) {
    writeStringList(KEY_CUSTOM_ORDER, order)
  }

  fun getHiddenPackages(): Set<String> = readStringList(KEY_HIDDEN_PACKAGES).toSet()

  fun setHiddenPackages(hidden: Set<String>) {
    writeStringList(KEY_HIDDEN_PACKAGES, hidden.toList())
  }

  fun getCustomNames(): Map<String, String> {
    val raw = prefs.getString(KEY_CUSTOM_NAMES, null) ?: return emptyMap()
    return try {
      val json = JSONObject(raw)
      val result = mutableMapOf<String, String>()
      val keys = json.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val v = json.optString(k, "")
        if (v.isNotBlank()) {
          result[k] = v
        }
      }
      result
    } catch (_: Exception) {
      emptyMap()
    }
  }

  fun setCustomNames(names: Map<String, String>) {
    val json = JSONObject()
    names.forEach { (pkg, label) -> json.put(pkg, label) }
    prefs.edit().putString(KEY_CUSTOM_NAMES, json.toString()).apply()
  }

  fun getWallpaperOption(): WallpaperOption {
    return WallpaperOption.fromId(prefs.getString(KEY_WALLPAPER_OPTION, WallpaperOption.NAVY_GRADIENT.id))
  }

  fun setWallpaperOption(option: WallpaperOption) {
    prefs.edit().putString(KEY_WALLPAPER_OPTION, option.id).apply()
  }

  fun getWallpaperDimAlpha(): Float {
    return prefs.getFloat(KEY_WALLPAPER_DIM, 0.25f).coerceIn(0f, 0.75f)
  }

  fun setWallpaperDimAlpha(alpha: Float) {
    prefs.edit().putFloat(KEY_WALLPAPER_DIM, alpha.coerceIn(0f, 0.75f)).apply()
  }

  fun isLaunchOnBootEnabled(): Boolean {
    return prefs.getBoolean(KEY_LAUNCH_ON_BOOT, true)
  }

  fun setLaunchOnBootEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_LAUNCH_ON_BOOT, enabled).apply()
  }

  fun is24HourClock(): Boolean {
    return prefs.getBoolean(KEY_24H_CLOCK, false)
  }

  fun set24HourClock(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_24H_CLOCK, enabled).apply()
  }

  fun getCustomWallpaperFile(): File {
    return File(appContext.filesDir, CUSTOM_WALLPAPER_FILENAME)
  }

  fun hasCustomWallpaper(): Boolean {
    val file = getCustomWallpaperFile()
    return file.exists() && file.length() > 0L
  }

  fun saveCustomWallpaperFromUri(uri: Uri): Boolean {
    return try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      appContext.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 1920, 1080)
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val bitmap =
        appContext.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return false

      val outFile = getCustomWallpaperFile()
      FileOutputStream(outFile).use { fos ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
      }
      bitmap.recycle()
      true
    } catch (_: Exception) {
      false
    }
  }

  private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
    var inSampleSize = 1
    if (height > reqH || width > reqW) {
      val halfH = height / 2
      val halfW = width / 2
      while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
        inSampleSize *= 2
      }
    }
    return inSampleSize.coerceAtLeast(1)
  }

  private fun readStringList(key: String): List<String> {
    val raw = prefs.getString(key, null) ?: return emptyList()
    return try {
      val array = JSONArray(raw)
      buildList(array.length()) {
        for (i in 0 until array.length()) {
          val value = array.optString(i, "")
          if (value.isNotBlank()) add(value)
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun writeStringList(key: String, list: List<String>) {
    val array = JSONArray()
    list.forEach { array.put(it) }
    prefs.edit().putString(key, array.toString()).apply()
  }

  companion object {
    private const val PREFS_NAME = "louis_tv_prefs"
    private const val KEY_PINNED_ORDER = "pinned_order"
    private const val KEY_CUSTOM_ORDER = "custom_order"
    private const val KEY_HIDDEN_PACKAGES = "hidden_packages"
    private const val KEY_CUSTOM_NAMES = "custom_names"
    private const val KEY_WALLPAPER_OPTION = "wallpaper_option"
    private const val KEY_WALLPAPER_DIM = "wallpaper_dim"
    private const val KEY_LAUNCH_ON_BOOT = "launch_on_boot"
    private const val KEY_24H_CLOCK = "use_24h_clock"
    private const val CUSTOM_WALLPAPER_FILENAME = "custom_wallpaper.jpg"
  }
}
