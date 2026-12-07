package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.launcher.LauncherViewModel
import com.example.ui.HomeScreen
import com.example.ui.theme.LouisTvTheme

class MainActivity : ComponentActivity() {
  private val viewModel: LauncherViewModel by viewModels()

  private val packageChangeReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        val changedPkg = intent?.data?.schemeSpecificPart
        viewModel.refreshApps(changedPackage = changedPkg)
      }
    }

  private var receiverRegistered = false

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    configureImmersiveTvBars()
    registerPackageMonitor()

    lifecycle.addObserver(
      LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_RESUME) {
          viewModel.refreshContinueWatching(throttled = true)
        }
      }
    )

    setContent {
      LouisTvTheme {
        HomeScreen(viewModel = viewModel)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    viewModel.returnHome()
  }

  override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
    if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_SETTINGS) {
      val state = viewModel.uiState.value
      if (
        state.selectedAppForOptions == null &&
          state.renamingApp == null &&
          !state.showHiddenAppsDialog &&
          !state.showWallpaperDialog &&
          !state.showVpnChooserDialog &&
          !state.showAskLouisAi &&
          !state.showAiHub
      ) {
        viewModel.toggleQuickSettings()
        return true
      }
    }
    return super.onKeyUp(keyCode, event)
  }

  override fun onDestroy() {
    if (receiverRegistered) {
      try {
        unregisterReceiver(packageChangeReceiver)
      } catch (_: Exception) {
        // Ignore if already unregistered
      }
      receiverRegistered = false
    }
    super.onDestroy()
  }

  private fun registerPackageMonitor() {
    val filter =
      IntentFilter().apply {
        addAction(Intent.ACTION_PACKAGE_ADDED)
        addAction(Intent.ACTION_PACKAGE_REMOVED)
        addAction(Intent.ACTION_PACKAGE_REPLACED)
        addAction(Intent.ACTION_PACKAGE_CHANGED)
        addDataScheme("package")
      }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver(packageChangeReceiver, filter, RECEIVER_NOT_EXPORTED)
    } else {
      @Suppress("UnspecifiedRegisterReceiverFlag")
      registerReceiver(packageChangeReceiver, filter)
    }
    receiverRegistered = true
  }

  private fun configureImmersiveTvBars() {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }
}
