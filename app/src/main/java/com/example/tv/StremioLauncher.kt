package com.example.tv

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

class StremioLauncher(context: Context) {
  private val appContext = context.applicationContext
  private val pm: PackageManager = appContext.packageManager

  fun isStremioInstalled(): Boolean = findInstalledStremioPackage() != null

  fun findInstalledStremioPackage(): String? {
    for (pkg in STREMIO_PACKAGES) {
      val installed =
        try {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
          } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, 0)
          }
          true
        } catch (_: Exception) {
          false
        }
      if (installed) return pkg
    }
    return null
  }

  fun openSearchInStremio(query: String): Boolean {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return false

    val encoded = Uri.encode(trimmed)
    val installedPkg = findInstalledStremioPackage()

    val primaryUri = Uri.parse("stremio:///search?search=$encoded")
    val fallbackUri = Uri.parse("stremio://search?search=$encoded")

    val candidates = buildList {
      if (installedPkg != null) {
        add(
          Intent(Intent.ACTION_VIEW, primaryUri).apply {
            setPackage(installedPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
          }
        )
        add(
          Intent(Intent.ACTION_VIEW, fallbackUri).apply {
            setPackage(installedPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
          }
        )
        add(
          Intent(Intent.ACTION_SEARCH).apply {
            setPackage(installedPkg)
            putExtra(SearchManager.QUERY, trimmed)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
          }
        )
      }
      add(
        Intent(Intent.ACTION_VIEW, primaryUri).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
      )
      add(
        Intent(Intent.ACTION_VIEW, fallbackUri).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
      )
    }

    for (intent in candidates) {
      if (tryStartActivity(intent)) {
        return true
      }
    }
    return false
  }

  private fun tryStartActivity(intent: Intent): Boolean {
    return try {
      appContext.startActivity(intent)
      true
    } catch (_: Exception) {
      false
    }
  }

  companion object {
    val STREMIO_PACKAGES = listOf("com.stremio.one", "com.stremio")
  }
}
