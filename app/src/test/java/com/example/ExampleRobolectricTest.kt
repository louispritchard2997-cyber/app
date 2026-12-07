package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import com.example.launcher.AppRepository
import com.example.launcher.PreferencesStore
import com.example.launcher.WallpaperOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `app name is Louis TV`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Louis TV", appName)
  }

  @Test
  fun `preferences store persists pin rename hide order and wallpaper`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = PreferencesStore(context)

    prefs.setPinnedOrder(listOf("com.netflix.ninja", "com.google.android.youtube.tv"))
    prefs.setCustomOrder(listOf("org.xbmc.kodi", "com.plexapp.android"))
    prefs.setCustomNames(mapOf("org.xbmc.kodi" to "Media Center"))
    prefs.setHiddenPackages(setOf("com.amazon.avod"))
    prefs.setWallpaperOption(WallpaperOption.AURORA_NAVY)
    prefs.setWallpaperDimAlpha(0.45f)
    prefs.set24HourClock(true)

    val reloaded = PreferencesStore(context)
    assertEquals(listOf("com.netflix.ninja", "com.google.android.youtube.tv"), reloaded.getPinnedOrder())
    assertEquals(listOf("org.xbmc.kodi", "com.plexapp.android"), reloaded.getCustomOrder())
    assertEquals("Media Center", reloaded.getCustomNames()["org.xbmc.kodi"])
    assertTrue("com.amazon.avod" in reloaded.getHiddenPackages())
    assertEquals(WallpaperOption.AURORA_NAVY, reloaded.getWallpaperOption())
    assertEquals(0.45f, reloaded.getWallpaperDimAlpha(), 0.001f)
    assertTrue(reloaded.is24HourClock())
  }

  @Test
  fun `repository detects leanback and standard launcher apps and applies customizations`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val shadowPm = shadowOf(context.packageManager)

    val tvPkg = "com.example.tvplayer"
    val sideloadPkg = "com.example.sideloaded"
    val hiddenPkg = "com.example.hiddenapp"

    listOf(
        Triple(tvPkg, "TV Player", true),
        Triple(sideloadPkg, "Sideloaded Tool", false),
        Triple(hiddenPkg, "Hidden Tool", false),
      )
      .forEach { (pkg, label, isLeanback) ->
        val pkgInfo =
          PackageInfo().apply {
            packageName = pkg
            applicationInfo =
              ApplicationInfo().apply {
                packageName = pkg
                name = label
                nonLocalizedLabel = label
              }
            activities =
              arrayOf(
                ActivityInfo().apply {
                  packageName = pkg
                  name = "$pkg.MainActivity"
                  nonLocalizedLabel = label
                  applicationInfo = this@apply.applicationInfo
                }
              )
          }
        shadowPm.installPackage(pkgInfo)
        val intent =
          Intent(Intent.ACTION_MAIN).apply {
            addCategory(
              if (isLeanback) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER
            )
            setClassName(pkg, "$pkg.MainActivity")
          }
        shadowPm.addResolveInfoForIntent(
          Intent(Intent.ACTION_MAIN).apply {
            addCategory(
              if (isLeanback) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER
            )
          },
          android.content.pm.ResolveInfo().apply {
            activityInfo = pkgInfo.activities!![0]
            nonLocalizedLabel = label
          },
        )
        shadowPm.addActivityIfNotPresent(intent.component)
      }

    val prefs = PreferencesStore(context)
    prefs.setPinnedOrder(listOf(tvPkg))
    prefs.setHiddenPackages(setOf(hiddenPkg))
    prefs.setCustomNames(mapOf(sideloadPkg to "My Sideload"))

    val repo = AppRepository(context, prefs)
    val bundle = repo.loadAll()

    assertEquals(1, bundle.pinnedApps.size)
    assertEquals(tvPkg, bundle.pinnedApps.first().packageName)
    assertTrue(bundle.pinnedApps.first().isLeanback)

    assertEquals(1, bundle.regularApps.size)
    assertEquals("My Sideload", bundle.regularApps.first().displayLabel)
    assertFalse(bundle.regularApps.first().isLeanback)

    assertEquals(1, bundle.hiddenApps.size)
    assertEquals(hiddenPkg, bundle.hiddenApps.first().packageName)
  }
}
