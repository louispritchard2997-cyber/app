package com.example.ai

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
  context: Context,
  private val storage: AiStorage,
  private val vault: CredentialVault,
  private val aiClient: AiClient,
) {
  private val appContext = context.applicationContext

  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .build()

  /**
   * Returns ONLY real shows, episodes, and movies to continue watching
   * (from Android TV Watch Next, Trakt, Plex, Jellyfin, or Kodi).
   * Never places launcher app shortcuts inside Continue Watching.
   */
  suspend fun loadVerifiedItems(
    plugins: List<PluginConfig>,
    installedApps: List<AppItem>,
  ): List<ContinueWatchingItem> =
    withContext(Dispatchers.IO) {
      val items = mutableListOf<ContinueWatchingItem>()
      val appsByPkg = installedApps.associateBy { it.packageName }

      // 1. System Android TV / Fire TV Watch Next programs (if readable on device)
      items += fetchSystemWatchNext(appsByPkg)

      // 2. Trakt paused / in-progress episodes and movies (used by Stremio, Kodi, etc.)
      val trakt = plugins.firstOrNull { it.id == "trakt" && it.enabled }
      if (trakt != null) {
        items += fetchTraktPlayback(trakt, appsByPkg)
      }

      // 3. Plex Media Server Continue Watching
      val plex = plugins.firstOrNull { it.id == "plex" && it.enabled }
      if (plex != null) {
        items += fetchPlexContinueWatching(plex, appsByPkg)
      }

      // 4. Jellyfin Resumable Movies & Episodes
      val jellyfin = plugins.firstOrNull { it.id == "jellyfin" && it.enabled }
      if (jellyfin != null) {
        items += fetchJellyfinResume(jellyfin, appsByPkg)
      }

      // 5. Kodi in-progress shows & movies
      val kodi = plugins.firstOrNull { it.id == "kodi" && it.enabled }
      if (kodi != null) {
        items += fetchKodiInProgress(kodi, appsByPkg)
      }

      items.distinctBy { "${it.sourceName}:${it.title}:${it.subtitle}" }.take(12)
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
                "If no playback history is connected, clearly say so and suggest connecting Trakt, Plex, Jellyfin, or Kodi.\nQuestion: $question",
            compactContextJson = contextObj.toString(),
          )
        if (aiRes.success && aiRes.text.isNotBlank()) {
          return@withContext aiRes.text
        }
      }

      val q = question.lowercase()
      when {
        "last night" in q || "unfinished" in q || "watching" in q -> {
          if (verifiedMediaOnly.isEmpty()) {
            "No show or movie playback history is connected yet. Enable Trakt, Plex, Jellyfin, or Kodi in Intelligence → Plugins to see real unfinished episodes and films."
          } else {
            val summary =
              verifiedMediaOnly.take(4).joinToString("\n") { item ->
                val pct = item.progressPercent?.let { " ($it%)" } ?: ""
                "• ${item.title} — ${item.subtitle}$pct [${item.sourceName}]"
              }
            "In-progress shows & movies:\n$summary"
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
          "Connect Trakt, Plex, Jellyfin, or Kodi in Intelligence → Plugins for real Continue Watching shows and movies."
        }
      }
    }

  private fun hasTvWatchNextProvider(): Boolean {
    return try {
      val pm = appContext.packageManager
      val info =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.resolveContentProvider("android.media.tv", PackageManager.ComponentInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.resolveContentProvider("android.media.tv", 0)
        }
      info != null
    } catch (_: Exception) {
      false
    }
  }

  private fun fetchSystemWatchNext(
    appsByPkg: Map<String, AppItem>,
  ): List<ContinueWatchingItem> {
    if (!hasTvWatchNextProvider()) {
      return emptyList()
    }
    val uri = Uri.parse("content://android.media.tv/watch_next_program")
    val projection =
      arrayOf(
        "_id",
        "package_name",
        "title",
        "episode_title",
        "season_display_number",
        "episode_display_number",
        "last_playback_position_millis",
        "duration_millis",
        "intent_uri",
        "poster_art_uri",
        "thumbnail_uri",
        "type",
      )
    return try {
      appContext.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
        val idxId = cursor.getColumnIndex("_id")
        val idxPkg = cursor.getColumnIndex("package_name")
        val idxTitle = cursor.getColumnIndex("title")
        val idxEpTitle = cursor.getColumnIndex("episode_title")
        val idxSeason = cursor.getColumnIndex("season_display_number")
        val idxEpNum = cursor.getColumnIndex("episode_display_number")
        val idxPos = cursor.getColumnIndex("last_playback_position_millis")
        val idxDur = cursor.getColumnIndex("duration_millis")
        val idxIntent = cursor.getColumnIndex("intent_uri")
        val idxPoster = cursor.getColumnIndex("poster_art_uri")
        val idxThumb = cursor.getColumnIndex("thumbnail_uri")

        buildList {
          while (cursor.moveToNext() && size < 8) {
            val title = if (idxTitle >= 0) cursor.getString(idxTitle).orEmpty().trim() else ""
            if (title.isBlank()) continue
            val pkg = if (idxPkg >= 0) cursor.getString(idxPkg) else null
            val epTitle = if (idxEpTitle >= 0) cursor.getString(idxEpTitle).orEmpty().trim() else ""
            val season = if (idxSeason >= 0) cursor.getString(idxSeason).orEmpty().trim() else ""
            val epNum = if (idxEpNum >= 0) cursor.getString(idxEpNum).orEmpty().trim() else ""
            val pos = if (idxPos >= 0) cursor.getLong(idxPos) else 0L
            val dur = if (idxDur >= 0) cursor.getLong(idxDur) else 0L
            val intentUri = if (idxIntent >= 0) cursor.getString(idxIntent) else null
            val art =
              (if (idxThumb >= 0) cursor.getString(idxThumb) else null)
                ?.takeIf { it.isNotBlank() }
                ?: (if (idxPoster >= 0) cursor.getString(idxPoster) else null)?.takeIf { it.isNotBlank() }

            val pct =
              if (dur > 0L && pos > 0L) ((pos * 100L) / dur).toInt().coerceIn(1, 99) else null
            val epCode =
              if (season.isNotBlank() && epNum.isNotBlank()) "S${season}E${epNum}"
              else if (epNum.isNotBlank()) "Ep $epNum"
              else ""
            val subtitle =
              listOf(epCode, epTitle).filter { it.isNotBlank() }.joinToString(" · ")
                .ifBlank { appsByPkg[pkg]?.displayLabel ?: "Resume Playback" }
            val sourceLabel = appsByPkg[pkg]?.displayLabel ?: "Watch Next"
            val rowId = if (idxId >= 0) cursor.getLong(idxId) else size.toLong()

            add(
              ContinueWatchingItem(
                id = "wn_${rowId}_$title",
                title = title,
                subtitle = subtitle,
                sourceName = sourceLabel,
                targetPackage = pkg,
                deepLinkUri = intentUri,
                progressPercent = pct,
                mediaType = if (epCode.isNotBlank() || epTitle.isNotBlank()) "Episode" else "Movie",
                isVerifiedSource = true,
                artworkUrl = art,
              )
            )
          }
        }
      } ?: emptyList()
    } catch (_: SecurityException) {
      emptyList()
    } catch (_: Exception) {
      emptyList()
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
                  subtitle = "S${s}E${e}${if (epTitle.isNotBlank()) " · $epTitle" else ""}",
                  sourceName = "Trakt",
                  targetPackage = targetApp,
                  deepLinkUri = null,
                  progressPercent = progress,
                  mediaType = "Episode",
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

    val baseUrl = endpointCheck.normalizedUrl
    return try {
      val req =
        Request.Builder()
          .url("$baseUrl/hubs/continueWatching/items")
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
                val yr = m.optInt("year", 0)
                if (yr > 0) "Movie ($yr)" else "Movie"
              }
            val duration = m.optLong("duration", 0L)
            val offset = m.optLong("viewOffset", 0L)
            val pct =
              if (duration > 0L && offset > 0L) ((offset * 100L) / duration).toInt().coerceIn(1, 99)
              else null
            val thumbPath = m.optString("art").ifBlank { m.optString("thumb") }
            val artUrl =
              if (thumbPath.startsWith("/")) "$baseUrl$thumbPath?X-Plex-Token=$token" else null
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
                  mediaType = if (type == "episode") "Episode" else "Movie",
                  isVerifiedSource = true,
                  artworkUrl = artUrl,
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

  private fun fetchJellyfinResume(
    plugin: PluginConfig,
    appsByPkg: Map<String, AppItem>,
  ): List<ContinueWatchingItem> {
    val token = vault.getSecret(CredentialVault.pluginSecretSlot("jellyfin"))
    val endpointCheck = UrlPolicy.validateEndpoint(plugin.endpoint, allowLocalHttp = true)
    if (token.isBlank() || endpointCheck !is UrlPolicy.Result.Valid) return emptyList()

    val baseUrl = endpointCheck.normalizedUrl
    return try {
      val req =
        Request.Builder()
          .url("$baseUrl/Items?Filters=IsResumable&Recursive=true&IncludeItemTypes=Movie,Episode&SortBy=DatePlayed&SortOrder=Descending&Limit=8")
          .addHeader("X-Emby-Token", token)
          .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return emptyList()
        val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("Items") ?: return emptyList()
        val jellyfinPkg =
          appsByPkg["org.jellyfin.androidtv"]?.packageName
            ?: appsByPkg["org.jellyfin.mobile"]?.packageName
        buildList {
          for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val itemId = item.optString("Id")
            val type = item.optString("Type")
            val name = item.optString("Name")
            val series = item.optString("SeriesName")
            val title = if (type == "Episode" && series.isNotBlank()) series else name
            val sub =
              if (type == "Episode") {
                val s = item.optInt("ParentIndexNumber", 0)
                val e = item.optInt("IndexNumber", 0)
                "S${s}E${e}${if (name.isNotBlank()) " · $name" else ""}"
              } else {
                val yr = item.optInt("ProductionYear", 0)
                if (yr > 0) "Movie ($yr)" else "Movie"
              }
            val pct =
              item.optJSONObject("UserData")?.optDouble("PlayedPercentage", -1.0)?.let {
                if (it in 1.0..99.0) it.toInt() else null
              }
            val artUrl =
              if (itemId.isNotBlank()) "$baseUrl/Items/$itemId/Images/Primary?maxWidth=480&api_key=$token"
              else null
            if (title.isNotBlank()) {
              add(
                ContinueWatchingItem(
                  id = "jf_$itemId",
                  title = title,
                  subtitle = sub,
                  sourceName = "Jellyfin",
                  targetPackage = jellyfinPkg,
                  deepLinkUri = null,
                  progressPercent = pct,
                  mediaType = type.ifBlank { "Media" },
                  isVerifiedSource = true,
                  artworkUrl = artUrl,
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

    val baseUrl = endpointCheck.normalizedUrl
    val kodiPkg = appsByPkg["org.xbmc.kodi"]?.packageName
    val results = mutableListOf<ContinueWatchingItem>()

    try {
      val showsBody =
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

      val req = Request.Builder().url("$baseUrl/jsonrpc").post(showsBody).build()
      httpClient.newCall(req).execute().use { resp ->
        if (resp.isSuccessful) {
          val shows =
            JSONObject(resp.body?.string().orEmpty())
              .optJSONObject("result")
              ?.optJSONArray("tvshows")
          if (shows != null) {
            for (i in 0 until shows.length().coerceAtMost(5)) {
              val s = shows.optJSONObject(i) ?: continue
              val title = s.optString("title")
              if (title.isNotBlank()) {
                results +=
                  ContinueWatchingItem(
                    id = "kodi_show_${s.optInt("tvshowid")}",
                    title = title,
                    subtitle = "Continue series on Kodi",
                    sourceName = "Kodi",
                    targetPackage = kodiPkg,
                    deepLinkUri = null,
                    progressPercent = null,
                    mediaType = "Series",
                    isVerifiedSource = true,
                  )
              }
            }
          }
        }
      }

      val moviesBody =
        JSONObject()
          .put("jsonrpc", "2.0")
          .put("id", 2)
          .put("method", "VideoLibrary.GetMovies")
          .put(
            "params",
            JSONObject()
              .put("properties", JSONArray(listOf("title", "year", "resume")))
              .put(
                "filter",
                JSONObject()
                  .put("field", "inprogress")
                  .put("operator", "true")
                  .put("value", ""),
              ),
          )
          .toString()
          .toRequestBody("application/json; charset=utf-8".toMediaType())

      val mReq = Request.Builder().url("$baseUrl/jsonrpc").post(moviesBody).build()
      httpClient.newCall(mReq).execute().use { resp ->
        if (resp.isSuccessful) {
          val movies =
            JSONObject(resp.body?.string().orEmpty())
              .optJSONObject("result")
              ?.optJSONArray("movies")
          if (movies != null) {
            for (i in 0 until movies.length().coerceAtMost(4)) {
              val m = movies.optJSONObject(i) ?: continue
              val title = m.optString("title")
              val year = m.optInt("year", 0)
              val resume = m.optJSONObject("resume")
              val pos = resume?.optDouble("position", 0.0) ?: 0.0
              val total = resume?.optDouble("total", 0.0) ?: 0.0
              val pct =
                if (total > 0.0 && pos > 0.0) ((pos * 100.0) / total).toInt().coerceIn(1, 99)
                else null
              if (title.isNotBlank()) {
                results +=
                  ContinueWatchingItem(
                    id = "kodi_mov_${m.optInt("movieid")}",
                    title = title,
                    subtitle = if (year > 0) "Movie ($year)" else "Movie",
                    sourceName = "Kodi",
                    targetPackage = kodiPkg,
                    deepLinkUri = null,
                    progressPercent = pct,
                    mediaType = "Movie",
                    isVerifiedSource = true,
                  )
              }
            }
          }
        }
      }
    } catch (_: Exception) {
      // Ignore transient Kodi LAN errors
    }
    return results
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
