package com.example.ai

import com.example.launcher.AppItem
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class ContinueWatchingRepository(
  private val storage: AiStorage,
  private val vault: CredentialVault,
  private val aiClient: AiClient,
) {
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .build()

  /**
   * Gathers ONLY verified playback items from configured Trakt, Plex, or Kodi plugins,
   * plus genuine local app launch history. Never invents playback progress or availability.
   */
  suspend fun loadVerifiedItems(
    plugins: List<PluginConfig>,
    installedApps: List<AppItem>,
  ): List<ContinueWatchingItem> =
    withContext(Dispatchers.IO) {
      val items = mutableListOf<ContinueWatchingItem>()
      val appsByPkg = installedApps.associateBy { it.packageName }

      val trakt = plugins.firstOrNull { it.id == "trakt" && it.enabled }
      if (trakt != null) {
        items += fetchTraktPlayback(trakt, appsByPkg)
      }

      val plex = plugins.firstOrNull { it.id == "plex" && it.enabled }
      if (plex != null) {
        items += fetchPlexContinueWatching(plex, appsByPkg)
      }

      val kodi = plugins.firstOrNull { it.id == "kodi" && it.enabled }
      if (kodi != null) {
        items += fetchKodiInProgress(kodi, appsByPkg)
      }

      // Append genuinely recorded local launches if no external playback items exist or as quick resume
      val usage = storage.getAppUsageStats().values.sortedByDescending { it.lastLaunchedMs }
      for (stat in usage.take(4)) {
        val app = appsByPkg[stat.packageName] ?: continue
        if (items.any { it.targetPackage == app.packageName && it.isVerifiedSource }) continue
        items +=
          ContinueWatchingItem(
            id = "local_${app.packageName}",
            title = app.displayLabel,
            subtitle = "Recently opened (${stat.launchCount}x)",
            sourceName = "Local History",
            targetPackage = app.packageName,
            deepLinkUri = null,
            progressPercent = null,
            mediaType = "App",
            isVerifiedSource = false,
          )
      }

      items
    }

  suspend fun answerMediaQuestion(
    question: String,
    settings: AiConfigSettings,
    plugins: List<PluginConfig>,
    verifiedItems: List<ContinueWatchingItem>,
  ): String =
    withContext(Dispatchers.IO) {
      val verifiedMediaOnly = verifiedItems.filter { it.isVerifiedSource }
      val tmdb = plugins.firstOrNull { it.id == "tmdb" && it.enabled }
      val tmdbResults =
        if (tmdb != null) queryTmdbRecommendations(tmdb, question) else emptyList()

      if (settings.enabled) {
        val contextObj =
          JSONObject().apply {
            put(
              "verifiedContinueWatching",
              JSONArray().apply {
                verifiedMediaOnly.take(10).forEach { item ->
                  put(
                    JSONObject()
                      .put("title", item.title)
                      .put("subtitle", item.subtitle)
                      .put("source", item.sourceName)
                      .put("progressPct", item.progressPercent ?: JSONObject.NULL)
                      .put("type", item.mediaType)
                  )
                }
              },
            )
            put("tmdbMatches", JSONArray(tmdbResults))
          }
        val aiRes =
          aiClient.askTextAssistant(
            settings = settings,
            userPrompt =
              "Answer strictly using ONLY the verifiedContinueWatching and tmdbMatches data below. " +
                "Never invent viewing history, progress percentages, or streaming availability. " +
                "If no playback history is connected, clearly say so and suggest connecting Trakt, Plex, or Kodi.\nQuestion: $question",
            compactContextJson = contextObj.toString(),
          )
        if (aiRes.success && aiRes.text.isNotBlank()) {
          return@withContext aiRes.text
        }
      }

      // Honest local answer when AI provider is off or offline
      val q = question.lowercase()
      when {
        "last night" in q || "unfinished" in q || "watching" in q -> {
          if (verifiedMediaOnly.isEmpty()) {
            val localNames = verifiedItems.take(3).joinToString(", ") { it.title }
            if (localNames.isBlank()) {
              "No playback history is connected yet. Enable the Trakt, Plex, or Kodi plugin in Intelligence → Plugins to see real unfinished episodes and movies."
            } else {
              "No synced episode progress is connected yet (enable Trakt, Plex, or Kodi in Plugins). Recently opened apps on this device: $localNames."
            }
          } else {
            val summary =
              verifiedMediaOnly.take(4).joinToString("\n") { item ->
                val pct = item.progressPercent?.let { " ($it%)" } ?: ""
                "• ${item.title} — ${item.subtitle}$pct [${item.sourceName}]"
              }
            "Verified in-progress items:\n$summary"
          }
        }
        tmdbResults.isNotEmpty() -> {
          "From TMDB:\n" + tmdbResults.take(5).joinToString("\n") { "• $it" }
        }
        verifiedMediaOnly.isNotEmpty() -> {
          val next = verifiedMediaOnly.first()
          "Up next from ${next.sourceName}: ${next.title} (${next.subtitle})."
        }
        else -> {
          "Connect TMDB for film/series discovery or Trakt/Plex/Kodi for real Continue Watching history in Intelligence → Plugins."
        }
      }
    }

  private fun fetchTraktPlayback(
    plugin: PluginConfig,
    appsByPkg: Map<String, AppItem>,
  ): List<ContinueWatchingItem> {
    val token = vault.getSecret(CredentialVault.pluginSecretSlot("trakt"))
    val clientId = plugin.secondaryFieldValue.trim()
    if (token.isBlank() || clientId.isBlank()) return emptyList()

    return try {
      val req =
        Request.Builder()
          .url("https://api.trakt.tv/sync/playback")
          .addHeader("Authorization", "Bearer $token")
          .addHeader("trakt-api-version", "2")
          .addHeader("trakt-api-key", clientId)
          .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return emptyList()
        val arr = JSONArray(resp.body?.string().orEmpty())
        val targetApp =
          appsByPkg["com.stremio.one"]?.packageName
            ?: appsByPkg["org.xbmc.kodi"]?.packageName
            ?: appsByPkg["com.plexapp.android"]?.packageName
        buildList {
          for (i in 0 until arr.length().coerceAtMost(8)) {
            val item = arr.optJSONObject(i) ?: continue
            val type = item.optString("type")
            val progress = item.optDouble("progress", 0.0).toInt().coerceIn(0, 99)
            if (type == "episode") {
              val showTitle = item.optJSONObject("show")?.optString("title").orEmpty()
              val ep = item.optJSONObject("episode")
              val s = ep?.optInt("season", 0) ?: 0
              val e = ep?.optInt("number", 0) ?: 0
              val epTitle = ep?.optString("title").orEmpty()
              add(
                ContinueWatchingItem(
                  id = "trakt_ep_${showTitle}_${s}_$e",
                  title = showTitle.ifBlank { epTitle },
                  subtitle = "S${s}E${e} · $epTitle",
                  sourceName = "Trakt",
                  targetPackage = targetApp,
                  deepLinkUri = null,
                  progressPercent = progress,
                  mediaType = "Series",
                  isVerifiedSource = true,
                )
              )
            } else if (type == "movie") {
              val movie = item.optJSONObject("movie")
              val title = movie?.optString("title").orEmpty()
              val year = movie?.optInt("year", 0) ?: 0
              if (title.isNotBlank()) {
                add(
                  ContinueWatchingItem(
                    id = "trakt_mov_${title}_$year",
                    title = title,
                    subtitle = if (year > 0) "Movie ($year)" else "Movie",
                    sourceName = "Trakt",
                    targetPackage = targetApp,
                    deepLinkUri = null,
                    progressPercent = progress,
                    mediaType = "Movie",
                    isVerifiedSource = true,
                  )
                )
              }
            }
          }
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun fetchPlexContinueWatching(
    plugin: PluginConfig,
    appsByPkg: Map<String, AppItem>,
  ): List<ContinueWatchingItem> {
    val token = vault.getSecret(CredentialVault.pluginSecretSlot("plex"))
    val endpointCheck = UrlPolicy.validateEndpoint(plugin.endpoint, allowLocalHttp = true)
    if (token.isBlank() || endpointCheck !is UrlPolicy.Result.Valid) return emptyList()

    return try {
      val req =
        Request.Builder()
          .url("${endpointCheck.normalizedUrl}/hubs/continueWatching/items")
          .addHeader("X-Plex-Token", token)
          .addHeader("Accept", "application/json")
          .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return emptyList()
        val metadata =
          JSONObject(resp.body?.string().orEmpty())
            .optJSONObject("MediaContainer")
            ?.optJSONArray("Metadata") ?: return emptyList()
        val plexPkg = appsByPkg["com.plexapp.android"]?.packageName
        buildList {
          for (i in 0 until metadata.length().coerceAtMost(8)) {
            val m = metadata.optJSONObject(i) ?: continue
            val type = m.optString("type")
            val title =
              if (type == "episode") m.optString("grandparentTitle").ifBlank { m.optString("title") }
              else m.optString("title")
            val sub =
              if (type == "episode") {
                "S${m.optInt("parentIndex")}E${m.optInt("index")} · ${m.optString("title")}"
              } else {
                "Plex Movie"
              }
            val duration = m.optLong("duration", 0L)
            val offset = m.optLong("viewOffset", 0L)
            val pct =
              if (duration > 0L && offset > 0L) ((offset * 100L) / duration).toInt().coerceIn(1, 99)
              else null
            if (title.isNotBlank()) {
              add(
                ContinueWatchingItem(
                  id = "plex_${m.optString("ratingKey")}",
                  title = title,
                  subtitle = sub,
                  sourceName = "Plex",
                  targetPackage = plexPkg,
                  deepLinkUri = null,
                  progressPercent = pct,
                  mediaType = type,
                  isVerifiedSource = true,
                )
              )
            }
          }
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun fetchKodiInProgress(
    plugin: PluginConfig,
    appsByPkg: Map<String, AppItem>,
  ): List<ContinueWatchingItem> {
    val endpointCheck = UrlPolicy.validateEndpoint(plugin.endpoint, allowLocalHttp = true)
    if (endpointCheck !is UrlPolicy.Result.Valid) return emptyList()

    return try {
      val body =
        JSONObject()
          .put("jsonrpc", "2.0")
          .put("id", 1)
          .put("method", "VideoLibrary.GetInProgressShows")
          .put(
            "params",
            JSONObject().put("properties", JSONArray(listOf("title", "playcount", "episode"))),
          )
          .toString()
          .toRequestBody("application/json; charset=utf-8".toMediaType())

      val req = Request.Builder().url("${endpointCheck.normalizedUrl}/jsonrpc").post(body).build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return emptyList()
        val shows =
          JSONObject(resp.body?.string().orEmpty())
            .optJSONObject("result")
            ?.optJSONArray("tvshows") ?: return emptyList()
        val kodiPkg = appsByPkg["org.xbmc.kodi"]?.packageName
        buildList {
          for (i in 0 until shows.length().coerceAtMost(6)) {
            val s = shows.optJSONObject(i) ?: continue
            val title = s.optString("title")
            if (title.isNotBlank()) {
              add(
                ContinueWatchingItem(
                  id = "kodi_${s.optInt("tvshowid")}",
                  title = title,
                  subtitle = "In-progress series on Kodi",
                  sourceName = "Kodi",
                  targetPackage = kodiPkg,
                  deepLinkUri = null,
                  progressPercent = null,
                  mediaType = "Series",
                  isVerifiedSource = true,
                )
              )
            }
          }
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun queryTmdbRecommendations(plugin: PluginConfig, question: String): List<String> {
    val apiKey = vault.getSecret(CredentialVault.pluginSecretSlot("tmdb"))
    if (apiKey.isBlank()) return emptyList()

    return try {
      val q = question.lowercase()
      val url =
        when {
          "funny" in q || "comedy" in q -> {
            val runtimeFilter = if ("30" in q) "&with_runtime.lte=35" else ""
            "https://api.themoviedb.org/3/discover/tv?api_key=$apiKey&with_genres=35$runtimeFilter&sort_by=popularity.desc"
          }
          "thriller" in q -> {
            "https://api.themoviedb.org/3/discover/movie?api_key=$apiKey&with_genres=53&sort_by=vote_average.desc&vote_count.gte=500"
          }
          else -> {
            val encoded = URLEncoder.encode(question.take(40), "UTF-8")
            "https://api.themoviedb.org/3/search/multi?api_key=$apiKey&query=$encoded"
          }
        }
      val req = Request.Builder().url(url).build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return emptyList()
        val results = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return emptyList()
        buildList {
          for (i in 0 until results.length().coerceAtMost(5)) {
            val r = results.optJSONObject(i) ?: continue
            val title = r.optString("title").ifBlank { r.optString("name") }
            val rating = r.optDouble("vote_average", 0.0)
            if (title.isNotBlank()) {
              add("$title (TMDB ${String.format("%.1f", rating)})")
            }
          }
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }
}
