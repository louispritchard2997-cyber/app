package com.example.ai

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class PluginManager(
  private val storage: AiStorage,
  private val vault: CredentialVault,
) {
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .build()

  fun loadPlugins(aiSettings: AiConfigSettings): List<PluginConfig> {
    val overrides = storage.getPluginOverrides()
    return basePluginDefinitions().map { base ->
      val ov = overrides[base.id]
      val enabled = ov?.optBoolean("enabled", base.enabled) ?: base.enabled
      val endpoint = ov?.optString("endpoint", base.endpoint)?.ifBlank { base.endpoint } ?: base.endpoint
      val secondary = ov?.optString("secondaryValue", base.secondaryFieldValue) ?: base.secondaryFieldValue

      val computedStatus =
        when {
          !enabled -> if (base.isExperimental) PluginStatus.EXPERIMENTAL else PluginStatus.OFF
          base.isExperimental && endpoint.isBlank() -> PluginStatus.EXPERIMENTAL
          base.id == "weather" -> PluginStatus.READY
          base.id == "stremio" -> PluginStatus.READY
          base.id in setOf("chatgpt", "gemini", "claude", "openrouter") -> {
            val providerType = providerForPlugin(base.id)
            if (providerType != null && vault.hasSecret(CredentialVault.providerApiKeySlot(providerType))) {
              PluginStatus.CONNECTED
            } else if (aiSettings.enabled && aiSettings.provider == providerType) {
              PluginStatus.READY
            } else {
              PluginStatus.UNAVAILABLE
            }
          }
          base.id == "ollama" -> {
            if (endpoint.isNotBlank()) PluginStatus.READY else PluginStatus.UNAVAILABLE
          }
          else -> {
            val hasSecret = vault.hasSecret(CredentialVault.pluginSecretSlot(base.id))
            if (endpoint.isNotBlank() && (hasSecret || base.id == "kodi")) {
              PluginStatus.READY
            } else {
              PluginStatus.UNAVAILABLE
            }
          }
        }

      base.copy(
        enabled = enabled,
        endpoint = endpoint,
        secondaryFieldValue = secondary,
        status = computedStatus,
      )
    }
  }

  fun updatePlugin(
    id: String,
    enabled: Boolean,
    endpoint: String,
    secondaryValue: String,
    secretToken: String?,
  ) {
    storage.savePluginOverride(id, enabled, endpoint.trim(), secondaryValue.trim())
    if (secretToken != null) {
      val provider = providerForPlugin(id)
      if (provider != null) {
        vault.setSecret(CredentialVault.providerApiKeySlot(provider), secretToken)
      } else {
        vault.setSecret(CredentialVault.pluginSecretSlot(id), secretToken)
      }
    }
  }

  suspend fun fetchWeatherIfEnabled(plugins: List<PluginConfig>): WeatherSnapshot? =
    withContext(Dispatchers.IO) {
      val weather = plugins.firstOrNull { it.id == "weather" && it.enabled } ?: return@withContext null
      val coords = weather.secondaryFieldValue.split(",").mapNotNull { it.trim().toDoubleOrNull() }
      val lat = coords.getOrNull(0) ?: 51.5072
      val lon = coords.getOrNull(1) ?: -0.1276
      try {
        val url =
          "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current_weather=true"
        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@withContext null
          val current =
            JSONObject(resp.body?.string().orEmpty()).optJSONObject("current_weather")
              ?: return@withContext null
          val temp = current.optDouble("temperature", Double.NaN)
          val code = current.optInt("weathercode", 0)
          if (temp.isNaN()) return@withContext null
          WeatherSnapshot(
            temperatureC = temp,
            conditionLabel = weatherCodeToLabel(code),
            locationLabel = weather.endpoint.ifBlank { "Local" },
            fetchedAtMs = System.currentTimeMillis(),
          )
        }
      } catch (_: Exception) {
        null
      }
    }

  suspend fun testPluginConnection(plugin: PluginConfig): String =
    withContext(Dispatchers.IO) {
      try {
        when (plugin.id) {
          "weather" -> {
            val snap = fetchWeatherIfEnabled(listOf(plugin.copy(enabled = true)))
            if (snap != null) "Connected: ${snap.temperatureC}°C · ${snap.conditionLabel}"
            else "Could not reach Open-Meteo weather service"
          }
          "home_assistant" -> {
            val check = UrlPolicy.validateEndpoint(plugin.endpoint, allowLocalHttp = true)
            if (check is UrlPolicy.Result.Invalid) return@withContext check.reason
            val token = vault.getSecret(CredentialVault.pluginSecretSlot("home_assistant"))
            if (token.isBlank()) return@withContext "Enter a Long-Lived Access Token first"
            val req =
              Request.Builder()
                .url("${(check as UrlPolicy.Result.Valid).normalizedUrl}/api/")
                .addHeader("Authorization", "Bearer $token")
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (resp.isSuccessful) "Connected to Home Assistant API"
              else "Home Assistant returned HTTP ${resp.code}"
            }
          }
          "plex" -> {
            val check = UrlPolicy.validateEndpoint(plugin.endpoint, allowLocalHttp = true)
            if (check is UrlPolicy.Result.Invalid) return@withContext check.reason
            val token = vault.getSecret(CredentialVault.pluginSecretSlot("plex"))
            val req =
              Request.Builder()
                .url("${(check as UrlPolicy.Result.Valid).normalizedUrl}/identity")
                .addHeader("X-Plex-Token", token)
                .addHeader("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (resp.isSuccessful) "Connected to Plex Media Server"
              else "Plex returned HTTP ${resp.code}"
            }
          }
          "kodi" -> {
            val check = UrlPolicy.validateEndpoint(plugin.endpoint, allowLocalHttp = true)
            if (check is UrlPolicy.Result.Invalid) return@withContext check.reason
            val payload =
              JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "JSONRPC.Ping")
                .toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())
            val req =
              Request.Builder()
                .url("${(check as UrlPolicy.Result.Valid).normalizedUrl}/jsonrpc")
                .post(payload)
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (resp.isSuccessful) "Connected to Kodi JSON-RPC"
              else "Kodi returned HTTP ${resp.code}"
            }
          }
          "jellyfin" -> {
            val check = UrlPolicy.validateEndpoint(plugin.endpoint, allowLocalHttp = true)
            if (check is UrlPolicy.Result.Invalid) return@withContext check.reason
            val token = vault.getSecret(CredentialVault.pluginSecretSlot("jellyfin"))
            if (token.isBlank()) return@withContext "Enter your Jellyfin API key first"
            val req =
              Request.Builder()
                .url("${(check as UrlPolicy.Result.Valid).normalizedUrl}/System/Info")
                .addHeader("X-Emby-Token", token)
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (resp.isSuccessful) "Connected to Jellyfin server"
              else "Jellyfin returned HTTP ${resp.code}"
            }
          }
          "trakt" -> {
            val clientId = plugin.secondaryFieldValue.trim()
            if (clientId.isBlank()) return@withContext "Enter Trakt Client ID first"
            val req =
              Request.Builder()
                .url("https://api.trakt.tv/shows/popular?limit=1")
                .addHeader("trakt-api-version", "2")
                .addHeader("trakt-api-key", clientId)
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (resp.isSuccessful) "Connected to Trakt API"
              else "Trakt returned HTTP ${resp.code}"
            }
          }
          "tmdb" -> {
            val apiKey = vault.getSecret(CredentialVault.pluginSecretSlot("tmdb"))
            if (apiKey.isBlank()) return@withContext "Enter TMDB API key first"
            val req =
              Request.Builder()
                .url("https://api.themoviedb.org/3/configuration?api_key=$apiKey")
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (resp.isSuccessful) "Connected to TMDB API"
              else "TMDB returned HTTP ${resp.code}"
            }
          }
          "stremio" -> "App launch & deep-link ready (sync playback requires Trakt plugin)"
          else -> {
            if (plugin.isExperimental) {
              "Experimental integration: configure a valid HTTPS/LAN webhook endpoint to test"
            } else {
              "Configure inside AI Config tab to test provider"
            }
          }
        }
      } catch (e: Exception) {
        e.message ?: "Connection failed"
      }
    }

  private fun providerForPlugin(id: String): AiProviderType? =
    when (id) {
      "chatgpt" -> AiProviderType.OPENAI
      "gemini" -> AiProviderType.GEMINI
      "claude" -> AiProviderType.CLAUDE
      "openrouter" -> AiProviderType.OPENROUTER
      "ollama" -> AiProviderType.OLLAMA
      else -> null
    }

  private fun weatherCodeToLabel(code: Int): String =
    when (code) {
      0 -> "Clear"
      1, 2, 3 -> "Partly Cloudy"
      45, 48 -> "Fog"
      51, 53, 55, 61, 63, 65 -> "Rain"
      71, 73, 75 -> "Snow"
      95, 96, 99 -> "Thunderstorm"
      else -> "Cloudy"
    }

  private fun basePluginDefinitions(): List<PluginConfig> =
    listOf(
      PluginConfig(
        id = "chatgpt",
        name = "ChatGPT (OpenAI)",
        category = PluginCategory.AI_PROVIDER,
        description = "OpenAI Responses API with strict structured JSON UI outputs.",
        enabled = true,
        endpoint = AiProviderType.OPENAI.defaultEndpoint,
        secondaryFieldLabel = "Model",
        secondaryFieldValue = AiProviderType.OPENAI.defaultModel,
        permissionsInfo = "Internet access; sends only compact JSON context when enabled.",
      ),
      PluginConfig(
        id = "gemini",
        name = "Google Gemini",
        category = PluginCategory.AI_PROVIDER,
        description = "Gemini Flash/Pro models for fast layout adaptation and media Q&A.",
        enabled = true,
        endpoint = AiProviderType.GEMINI.defaultEndpoint,
        secondaryFieldLabel = "Model",
        secondaryFieldValue = AiProviderType.GEMINI.routineModel,
        permissionsInfo = "Internet access; uses user-supplied key or backend proxy.",
      ),
      PluginConfig(
        id = "claude",
        name = "Anthropic Claude",
        category = PluginCategory.AI_PROVIDER,
        description = "Claude Sonnet & Haiku via Anthropic Messages API.",
        enabled = false,
        endpoint = AiProviderType.CLAUDE.defaultEndpoint,
        secondaryFieldLabel = "Model",
        secondaryFieldValue = AiProviderType.CLAUDE.routineModel,
        permissionsInfo = "Internet access; encrypted API key stored locally.",
      ),
      PluginConfig(
        id = "openrouter",
        name = "OpenRouter",
        category = PluginCategory.AI_PROVIDER,
        description = "Unified gateway to multiple cloud language models.",
        enabled = false,
        endpoint = AiProviderType.OPENROUTER.defaultEndpoint,
        secondaryFieldLabel = "Model",
        secondaryFieldValue = AiProviderType.OPENROUTER.routineModel,
        permissionsInfo = "Internet access.",
      ),
      PluginConfig(
        id = "ollama",
        name = "Local Ollama",
        category = PluginCategory.AI_PROVIDER,
        description = "Run open-weight models on your own home PC/Mac over LAN.",
        enabled = false,
        endpoint = "http://192.168.0.10:11434",
        secondaryFieldLabel = "Model",
        secondaryFieldValue = "llama3.2",
        permissionsInfo = "Local LAN HTTP access; zero cloud data sharing.",
      ),
      PluginConfig(
        id = "plex",
        name = "Plex Media Server",
        category = PluginCategory.MEDIA,
        description = "Reads real Continue Watching & On Deck items from your Plex server.",
        enabled = false,
        endpoint = "http://192.168.0.10:32400",
        secondaryFieldLabel = "Server Label",
        secondaryFieldValue = "Home Plex",
        permissionsInfo = "LAN/HTTPS access using X-Plex-Token.",
      ),
      PluginConfig(
        id = "kodi",
        name = "Kodi JSON-RPC",
        category = PluginCategory.MEDIA,
        description = "Queries in-progress series and movies from a local Kodi instance.",
        enabled = false,
        endpoint = "http://192.168.0.10:8080",
        secondaryFieldLabel = "Instance Name",
        secondaryFieldValue = "Living Room Kodi",
        permissionsInfo = "Local LAN HTTP JSON-RPC.",
      ),
      PluginConfig(
        id = "jellyfin",
        name = "Jellyfin Media Server",
        category = PluginCategory.MEDIA,
        description = "Shows resumable movies and TV episodes from your Jellyfin server.",
        enabled = false,
        endpoint = "http://192.168.0.10:8096",
        secondaryFieldLabel = "Server Label",
        secondaryFieldValue = "Home Jellyfin",
        permissionsInfo = "LAN/HTTPS access using Jellyfin API key.",
      ),
      PluginConfig(
        id = "trakt",
        name = "Trakt",
        category = PluginCategory.MEDIA,
        description = "Verified playback progress & unfinished series sync across apps.",
        enabled = false,
        endpoint = "https://api.trakt.tv",
        secondaryFieldLabel = "Trakt Client ID",
        secondaryFieldValue = "",
        permissionsInfo = "HTTPS access with OAuth Bearer token & Client ID.",
      ),
      PluginConfig(
        id = "tmdb",
        name = "TMDB",
        category = PluginCategory.MEDIA,
        description = "Verified movie & series metadata for Continue Watching recommendations.",
        enabled = false,
        endpoint = "https://api.themoviedb.org/3",
        secondaryFieldLabel = "Region",
        secondaryFieldValue = "GB",
        permissionsInfo = "HTTPS access using TMDB API key.",
      ),
      PluginConfig(
        id = "stremio",
        name = "Stremio",
        category = PluginCategory.MEDIA,
        description = "Direct app launch & usage prioritization (playback sync via Trakt).",
        enabled = true,
        endpoint = "stremio://",
        secondaryFieldLabel = "Mode",
        secondaryFieldValue = "Launch & Usage",
        permissionsInfo = "No extra permissions; external playback progress requires Trakt.",
      ),
      PluginConfig(
        id = "home_assistant",
        name = "Home Assistant",
        category = PluginCategory.SMART_HOME,
        description = "Connects to your local Home Assistant server via REST API.",
        enabled = false,
        endpoint = "http://homeassistant.local:8123",
        secondaryFieldLabel = "Instance",
        secondaryFieldValue = "Home",
        permissionsInfo = "LAN/HTTPS access with Long-Lived Access Token.",
      ),
      PluginConfig(
        id = "weather",
        name = "Weather (Open-Meteo)",
        category = PluginCategory.CONTEXT,
        description = "Free keyless live weather badge for your Top Bar.",
        enabled = false,
        endpoint = "London",
        secondaryFieldLabel = "Lat,Lon",
        secondaryFieldValue = "51.5072,-0.1276",
        permissionsInfo = "HTTPS access to api.open-meteo.com; no location permission needed.",
      ),
      PluginConfig(
        id = "openclaw",
        name = "OpenClaw",
        category = PluginCategory.SMART_HOME,
        description = "Experimental local automation agent webhook connector.",
        enabled = false,
        endpoint = "",
        secondaryFieldLabel = "Webhook Path",
        secondaryFieldValue = "/api/louis-tv",
        permissionsInfo = "Experimental — requires user-hosted OpenClaw endpoint.",
        isExperimental = true,
      ),
      PluginConfig(
        id = "calendar",
        name = "Calendar Services",
        category = PluginCategory.CONTEXT,
        description = "Experimental iCal/CalDAV schedule bridge (unavailable without endpoint).",
        enabled = false,
        endpoint = "",
        secondaryFieldLabel = "Feed URL",
        secondaryFieldValue = "",
        permissionsInfo = "Experimental — disabled until a valid HTTPS feed is provided.",
        isExperimental = true,
      ),
      PluginConfig(
        id = "sports_info",
        name = "Sports Information",
        category = PluginCategory.CONTEXT,
        description = "Experimental matchday fixture webhook (unavailable without endpoint).",
        enabled = false,
        endpoint = "",
        secondaryFieldLabel = "League Filter",
        secondaryFieldValue = "Premier League",
        permissionsInfo = "Experimental — disabled until a supported sports API endpoint is set.",
        isExperimental = true,
      ),
    )
}
