package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.launcher.AppItem
import com.example.launcher.AppRepository
import com.example.launcher.LauncherViewModel
import com.example.launcher.PreferencesStore
import com.example.launcher.WallpaperOption
import com.example.ui.components.TvTextField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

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
        val appInfo =
          ApplicationInfo().apply {
            packageName = pkg
            name = label
            nonLocalizedLabel = label
          }
        val pkgInfo =
          PackageInfo().apply {
            packageName = pkg
            applicationInfo = appInfo
            activities =
              arrayOf(
                ActivityInfo().apply {
                  packageName = pkg
                  name = "$pkg.MainActivity"
                  nonLocalizedLabel = label
                  applicationInfo = appInfo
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

  @Test
  fun `viewModel manages pin rename hide and settings cleanly offline`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = LauncherViewModel(app)
    val sample =
      AppItem(
        packageName = "com.example.video",
        activityName = ".MainActivity",
        originalLabel = "Video App",
        displayLabel = "Video App",
        isPinned = false,
        isHidden = false,
        isLeanback = true,
        isSideloaded = false,
      )

    vm.togglePin(sample)
    assertTrue("com.example.video" in vm.prefs.getPinnedOrder())

    vm.renameApp("com.example.video", "Movies")
    assertEquals("Movies", vm.prefs.getCustomNames()["com.example.video"])

    vm.hideApp(sample)
    assertTrue("com.example.video" in vm.prefs.getHiddenPackages())
    assertFalse("com.example.video" in vm.prefs.getPinnedOrder())
  }

  @Test
  fun `tv text field does not trigger typing until clicked`() {
    composeTestRule.setContent {
      TvTextField(
        value = "Netflix",
        onValueChange = {},
        label = "Display Name",
        modifier = Modifier.testTag("tv_field"),
      )
    }

    composeTestRule.waitForIdle()
    val isEditable = SemanticsMatcher.keyIsDefined(SemanticsActions.SetText)
    composeTestRule.onNodeWithTag("tv_field").assert(!isEditable)
    composeTestRule.onNodeWithTag("tv_field").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tv_field").assert(isEditable)
  }
}
