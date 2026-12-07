package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.launcher.AppRepository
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

  @Test
  fun `config validator sanitizes colors, bounds, and unknown packages`() {
    val installed = setOf("com.netflix.ninja", "org.xbmc.kodi")
    val raw =
      """
      ```json
      {
        "themeName": "Cinema Gold",
        "layoutStyle": "cinema_hero",
        "gridColumns": 99,
        "backgroundPrimaryHex": "not-a-hex",
        "backgroundSecondaryHex": "#1A140A",
        "accentColorHex": "#e8b94b",
        "prioritizedPackages": ["com.netflix.ninja", "com.fake.malware"],
        "sectionOrder": ["pinned", "invalid_section", "apps"]
      }
      ```
      """.trimIndent()

    val validated = com.example.ai.ConfigValidator.parseAndValidate(raw, installed)
    assertEquals("Cinema Gold", validated.themeName)
    assertEquals(com.example.ai.HomeLayoutStyle.CINEMA_HERO, validated.layoutStyle)
    assertEquals(7, validated.gridColumns)
    assertEquals("#030916", validated.backgroundPrimaryHex)
    assertEquals("#1A140A", validated.backgroundSecondaryHex)
    assertEquals("#E8B94B", validated.accentColorHex)
    assertEquals(listOf("com.netflix.ninja"), validated.prioritizedPackages)
    assertTrue("invalid_section" !in validated.sectionOrder)

    val malformed = com.example.ai.ConfigValidator.parseAndValidate("not json at all", installed)
    assertEquals("Apple TV Navy", malformed.themeName)
  }

  @Test
  fun `url policy enforces https for remote endpoints and allows local http only when permitted`() {
    assertTrue(
      com.example.ai.UrlPolicy.validateEndpoint("https://api.openai.com/v1/responses", false)
        is com.example.ai.UrlPolicy.Result.Valid
    )
    assertTrue(
      com.example.ai.UrlPolicy.validateEndpoint("http://api.openai.com/v1/responses", false)
        is com.example.ai.UrlPolicy.Result.Invalid
    )
    assertTrue(
      com.example.ai.UrlPolicy.validateEndpoint("http://169.254.169.254/latest/meta-data", true)
        is com.example.ai.UrlPolicy.Result.Invalid
    )
    assertTrue(
      com.example.ai.UrlPolicy.validateEndpoint("http://192.168.1.50:11434", true)
        is com.example.ai.UrlPolicy.Result.Valid
    )
    assertTrue(
      com.example.ai.UrlPolicy.validateEndpoint("http://localhost:11434/", true)
        is com.example.ai.UrlPolicy.Result.Valid
    )
  }

  @Test
  fun `local intelligence engine interprets natural language themes and speed instructions`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val storage = com.example.ai.AiStorage(context)
    val engine = com.example.ai.LocalIntelligenceEngine(context, storage)
    val apps =
      listOf(
        com.example.launcher.AppItem(
          packageName = "com.netflix.ninja",
          activityName = ".MainActivity",
          originalLabel = "Netflix",
          displayLabel = "Netflix",
          isPinned = false,
          isHidden = false,
          isLeanback = true,
          isSideloaded = false,
        ),
        com.example.launcher.AppItem(
          packageName = "com.dazn",
          activityName = ".MainActivity",
          originalLabel = "DAZN Sports",
          displayLabel = "DAZN Sports",
          isPinned = false,
          isHidden = false,
          isLeanback = true,
          isSideloaded = false,
        ),
      )

    val gold =
      engine.interpretPromptLocally(
        "Give me a cinematic black and gold theme with larger icons",
        com.example.ai.AdaptiveUiConfig(),
        apps,
      )
    assertEquals("#050507", gold.backgroundPrimaryHex)
    assertEquals("#E8B94B", gold.accentColorHex)
    assertEquals(4, gold.gridColumns)
    assertEquals(com.example.ai.TileSizePreset.LARGE, gold.tileSize)

    val fast =
      engine.interpretPromptLocally(
        "Make everything faster and remove unnecessary animations",
        com.example.ai.AdaptiveUiConfig(),
        apps,
      )
    assertEquals(com.example.ai.AnimationIntensity.NONE, fast.animationIntensity)
    assertEquals(com.example.ai.PerformanceProfile.LITE_FIRESTICK, fast.performanceProfile)
  }

  @Test
  fun `ai storage persists settings dashboards memory and backup restore`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val storage = com.example.ai.AiStorage(context)
    storage.emergencyResetAll()

    val first = com.example.ai.AdaptiveUiConfig(themeName = "First Theme", gridColumns = 5)
    val second = com.example.ai.AdaptiveUiConfig(themeName = "Second Theme", gridColumns = 4)
    storage.saveActiveUiConfig(first, saveBackup = true)
    storage.saveActiveUiConfig(second, saveBackup = true)

    assertEquals("Second Theme", storage.getActiveUiConfig().themeName)
    val restored = storage.restoreBackupUiConfig()
    assertEquals("First Theme", restored.themeName)

    storage.saveMemory(
      com.example.ai.AiMemoryData(
        favouriteApps = listOf("com.netflix.ninja"),
        favouriteGenres = listOf("Sci-Fi", "Football"),
      )
    )
    assertTrue(storage.exportMemoryJson().contains("Sci-Fi"))
    storage.clearMemory()
    assertTrue(storage.getMemory().favouriteGenres.isEmpty())

    assertTrue(storage.getDashboards().size >= 9)
    assertFalse(storage.isCompanionEnabled())
  }

  @Test
  fun `continue watching never emits app shortcuts when no media playback source is connected`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val storage = com.example.ai.AiStorage(context)
    val vault = com.example.ai.CredentialVault(context)
    val client = com.example.ai.AiClient(storage, vault)
    val repo = com.example.ai.ContinueWatchingRepository(context, storage, vault, client)

    storage.recordAppLaunch("com.netflix.ninja")
    val apps =
      listOf(
        com.example.launcher.AppItem(
          packageName = "com.netflix.ninja",
          activityName = ".MainActivity",
          originalLabel = "Netflix",
          displayLabel = "Netflix",
          isPinned = true,
          isHidden = false,
          isLeanback = true,
          isSideloaded = false,
        )
      )

    val items = kotlinx.coroutines.runBlocking { repo.loadVerifiedItems(emptyList(), apps) }
    assertTrue(items.none { it.mediaType.equals("App", ignoreCase = true) })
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

    val isEditable = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetText)
    composeTestRule.onNodeWithTag("tv_field").assert(!isEditable)
    composeTestRule.onNodeWithTag("tv_field").performClick()
    composeTestRule.onNodeWithTag("tv_field").assert(isEditable)
  }
}
