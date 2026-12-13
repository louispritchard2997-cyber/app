package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.launcher.AppItem
import com.example.launcher.AppRepository
import com.example.launcher.AppSortOrder
import com.example.launcher.LauncherViewModel
import com.example.ui.AppListRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
  fun `repository detects apps, timestamps, and distinguishes system vs uninstallable`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val shadowPm = shadowOf(context.packageManager)

    val tvPkg = "com.example.tvplayer"
    val sideloadPkg = "com.example.sideloaded"
    val sysPkg = "com.example.systemapp"

    listOf(
        Triple(tvPkg, "TV Player", Pair(true, 0)),
        Triple(sideloadPkg, "Sideloaded Tool", Pair(false, 0)),
        Triple(sysPkg, "Built-in System", Pair(true, ApplicationInfo.FLAG_SYSTEM)),
      )
      .forEachIndexed { idx, (pkg, label, flagsPair) ->
        val (isLeanback, flagsValue) = flagsPair
        val appInfo =
          ApplicationInfo().apply {
            packageName = pkg
            name = label
            nonLocalizedLabel = label
            flags = flagsValue
          }
        val pkgInfo =
          PackageInfo().apply {
            packageName = pkg
            applicationInfo = appInfo
            firstInstallTime = 1_700_000_000_000L + idx * 100_000L
            lastUpdateTime = 1_700_000_500_000L + idx * 100_000L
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
        val category =
          if (isLeanback) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER
        val intent =
          Intent(Intent.ACTION_MAIN).apply {
            addCategory(category)
            setClassName(pkg, "$pkg.MainActivity")
          }
        @Suppress("DEPRECATION")
        shadowPm.addResolveInfoForIntent(
          Intent(Intent.ACTION_MAIN).apply { addCategory(category) },
          ResolveInfo().apply {
            activityInfo = pkgInfo.activities!![0]
            nonLocalizedLabel = label
          },
        )
        shadowPm.addActivityIfNotPresent(intent.component)
      }

    val repo = AppRepository(context)
    val apps = repo.loadAllApps()

    val tvApp = apps.firstOrNull { it.packageName == tvPkg }
    val sideloadApp = apps.firstOrNull { it.packageName == sideloadPkg }
    val systemApp = apps.firstOrNull { it.packageName == sysPkg }

    assertNotNull(tvApp)
    assertTrue(tvApp!!.canUninstall)
    assertTrue(tvApp.isLeanback)
    assertEquals(1_700_000_000_000L, tvApp.firstInstallTime)

    assertNotNull(sideloadApp)
    assertTrue(sideloadApp!!.canUninstall)
    assertTrue(sideloadApp.isSideloaded)

    assertNotNull(systemApp)
    assertFalse(systemApp!!.canUninstall)
  }

  @Test
  fun `repository launches ACTION_DELETE intent to uninstall user app`() {
    val appContext = ApplicationProvider.getApplicationContext<Application>()
    val repo = AppRepository(appContext)
    val userApp =
      AppItem(
        packageName = "com.example.removable",
        activityName = ".MainActivity",
        displayLabel = "Removable App",
        isLeanback = true,
        isSystem = false,
        isUpdatedSystemApp = false,
        isSideloaded = false,
      )

    val started = repo.uninstallApp(userApp)
    assertTrue(started)

    val nextIntent = shadowOf(appContext).nextStartedActivity
    assertNotNull(nextIntent)
    assertEquals(Intent.ACTION_DELETE, nextIntent.action)
    assertEquals("package:com.example.removable", nextIntent.dataString)
  }

  @Test
  fun `viewModel sorts apps across all sort orders and blocks system uninstall`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = LauncherViewModel(app)

    val alphaSys =
      AppItem(
        packageName = "com.example.alpha",
        activityName = ".MainActivity",
        displayLabel = "Alpha",
        isLeanback = true,
        isSystem = true,
        isUpdatedSystemApp = false,
        isSideloaded = false,
        firstInstallTime = 100L,
        lastUpdateTime = 300L,
      )
    val betaUser =
      AppItem(
        packageName = "com.example.beta",
        activityName = ".MainActivity",
        displayLabel = "Beta",
        isLeanback = true,
        isSystem = false,
        isUpdatedSystemApp = false,
        isSideloaded = false,
        firstInstallTime = 500L,
        lastUpdateTime = 200L,
      )
    val gammaUser =
      AppItem(
        packageName = "com.example.gamma",
        activityName = ".MainActivity",
        displayLabel = "Gamma",
        isLeanback = false,
        isSystem = false,
        isUpdatedSystemApp = false,
        isSideloaded = true,
        firstInstallTime = 200L,
        lastUpdateTime = 900L,
      )

    val input = listOf(gammaUser, alphaSys, betaUser)

    assertEquals(
      listOf("Alpha", "Beta", "Gamma"),
      vm.sortApps(input, AppSortOrder.NAME_ASC).map { it.displayLabel },
    )
    assertEquals(
      listOf("Gamma", "Beta", "Alpha"),
      vm.sortApps(input, AppSortOrder.NAME_DESC).map { it.displayLabel },
    )
    assertEquals(
      listOf("Beta", "Gamma", "Alpha"),
      vm.sortApps(input, AppSortOrder.RECENTLY_INSTALLED).map { it.displayLabel },
    )
    assertEquals(
      listOf("Gamma", "Alpha", "Beta"),
      vm.sortApps(input, AppSortOrder.RECENTLY_UPDATED).map { it.displayLabel },
    )
    assertEquals(
      listOf("Beta", "Gamma", "Alpha"),
      vm.sortApps(input, AppSortOrder.USER_APPS_FIRST).map { it.displayLabel },
    )

    vm.setSortOrder(AppSortOrder.RECENTLY_INSTALLED)
    assertEquals(AppSortOrder.RECENTLY_INSTALLED, vm.uiState.value.sortOrder)

    vm.uninstallApp(alphaSys)
    assertTrue(vm.uiState.value.statusMessage?.contains("system app") == true)
  }

  @Test
  fun `app list row supports open and uninstall for user apps`() {
    var opened = false
    var uninstalled = false
    val userApp =
      AppItem(
        packageName = "com.example.player",
        activityName = ".MainActivity",
        displayLabel = "Media Player",
        isLeanback = true,
        isSystem = false,
        isUpdatedSystemApp = false,
        isSideloaded = false,
      )

    composeTestRule.setContent {
      AppListRow(
        app = userApp,
        sortOrder = AppSortOrder.NAME_ASC,
        iconCache = null,
        onOpen = { opened = true },
        onUninstall = { uninstalled = true },
      )
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("open_com.example.player").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("uninstall_com.example.player").assertIsDisplayed().performClick()
    assertTrue(opened)
    assertTrue(uninstalled)
  }

  @Test
  fun `app list row hides uninstall button for system apps`() {
    val systemApp =
      AppItem(
        packageName = "com.example.sys",
        activityName = ".MainActivity",
        displayLabel = "System Settings",
        isLeanback = true,
        isSystem = true,
        isUpdatedSystemApp = false,
        isSideloaded = false,
      )

    composeTestRule.setContent {
      AppListRow(
        app = systemApp,
        sortOrder = AppSortOrder.NAME_ASC,
        iconCache = null,
        onOpen = {},
        onUninstall = {},
      )
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("open_com.example.sys").assertIsDisplayed()
    assertEquals(
      0,
      composeTestRule.onAllNodesWithTag("uninstall_com.example.sys").fetchSemanticsNodes().size,
    )
  }
}
