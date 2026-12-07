package com.example.ai

import java.net.InetAddress
import java.net.URI

object UrlPolicy {
  sealed class Result {
    data class Valid(val normalizedUrl: String) : Result()
    data class Invalid(val reason: String) : Result()
  }

  fun validateEndpoint(rawUrl: String, allowLocalHttp: Boolean): Result {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) {
      return Result.Invalid("Endpoint URL cannot be empty")
    }
    val uri =
      try {
        URI(trimmed)
      } catch (_: Exception) {
        return Result.Invalid("Malformed URL")
      }

    val scheme = uri.scheme?.lowercase() ?: return Result.Invalid("Missing URL scheme")
    val host = uri.host?.lowercase() ?: return Result.Invalid("Missing hostname")

    if (scheme != "https" && scheme != "http") {
      return Result.Invalid("Only HTTPS or local HTTP URLs are supported")
    }

    if (isLinkLocalMetadata(host)) {
      return Result.Invalid("Link-local metadata addresses are not permitted")
    }

    if (scheme == "http") {
      if (!allowLocalHttp) {
        return Result.Invalid("Remote endpoints must use HTTPS")
      }
      if (!isPrivateOrLoopbackHost(host)) {
        return Result.Invalid("HTTP is only allowed for local LAN or localhost addresses")
      }
    }

    return Result.Valid(trimmed.trimEnd('/'))
  }

  fun isPrivateOrLoopbackHost(host: String): Boolean {
    val h = host.lowercase()
    if (h == "localhost" || h.endsWith(".local") || h == "127.0.0.1" || h == "::1") {
      return true
    }
    return try {
      val addr = InetAddress.getByName(h)
      addr.isLoopbackAddress || addr.isSiteLocalAddress
    } catch (_: Exception) {
      h.startsWith("192.168.") || h.startsWith("10.") || h.startsWith("172.16.") ||
        h.startsWith("172.17.") || h.startsWith("172.18.") || h.startsWith("172.19.") ||
        h.startsWith("172.2") || h.startsWith("172.30.") || h.startsWith("172.31.")
    }
  }

  private fun isLinkLocalMetadata(host: String): Boolean {
    return host == "169.254.169.254" || host.startsWith("169.254.") || host == "metadata.google.internal"
  }
}
