package com.example.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MainActivity

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    if (
      action == Intent.ACTION_BOOT_COMPLETED ||
        action == "android.intent.action.QUICKBOOT_POWERON" ||
        action == "com.htc.intent.action.QUICKBOOT_POWERON"
    ) {
      val prefs = PreferencesStore(context)
      if (!prefs.isLaunchOnBootEnabled()) return

      try {
        val launchIntent =
          Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
          }
        context.startActivity(launchIntent)
      } catch (_: Exception) {
        // Ignored on OS versions that restrict background activity launches after boot
      }
    }
  }
}
