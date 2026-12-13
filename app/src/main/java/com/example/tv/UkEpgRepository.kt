package com.example.tv

import android.util.Log
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class ChannelSchedule(
  val nowPlaying: LiveProgramme? = null,
  val nextUp: LiveProgramme? = null,
)

class UkEpgRepository {
  @Volatile private var cachedAtMillis: Long = 0L
  @Volatile private var cachedSchedules: Map<String, ChannelSchedule> = emptyMap()

  suspend fun fetchLiveSchedules(
    channels: List<UkChannel>,
    forceRefresh: Boolean = false,
    nowMillis: Long = System.currentTimeMillis(),
  ): Map<String, ChannelSchedule> {
    if (!forceRefresh && cachedSchedules.isNotEmpty() && (nowMillis - cachedAtMillis) < CACHE_TTL_MS) {
      return cachedSchedules
    }

    val merged = LinkedHashMap<String, ChannelSchedule>(channels.size)

    // 1. Primary fast source: Sky UK linear JSON API (covers BBC, ITV, C4, C5, Freeview & full Sky lineup)
    val skySchedules =
      try {
        fetchFromSkyHawkApi(channels, nowMillis)
      } catch (e: Exception) {
        Log.w(TAG, "Sky EPG fetch failed: ${e.message}")
        emptyMap()
      }
    merged.putAll(skySchedules)

    // 2. Fallback / gap-fill: UK XMLTV feeds for any remaining channels not covered yet
    if (merged.size < (channels.size * 0.75).toInt()) {
      val aliasToChannelId = buildAliasLookup(channels)
      for (feedUrl in XMLTV_FEED_URLS) {
        val parsed =
          try {
            downloadAndParseGzipXmltv(feedUrl, aliasToChannelId, nowMillis)
          } catch (e: Exception) {
            Log.w(TAG, "XMLTV feed failed ($feedUrl): ${e.message}")
            emptyMap()
          }
        if (parsed.isNotEmpty()) {
          for ((channelId, sched) in parsed) {
            val existing = merged[channelId]
            if (existing == null) {
              merged[channelId] = sched
            } else if (existing.nowPlaying == null && sched.nowPlaying != null) {
              merged[channelId] =
                existing.copy(
                  nowPlaying = sched.nowPlaying,
                  nextUp = existing.nextUp ?: sched.nextUp,
                )
            } else if (existing.nextUp == null && sched.nextUp != null) {
              merged[channelId] = existing.copy(nextUp = sched.nextUp)
            }
          }
          if (merged.size >= (channels.size * 0.85).toInt()) {
            break
          }
        }
      }
    }

    if (merged.isNotEmpty()) {
      cachedSchedules = merged
      cachedAtMillis = nowMillis
    }
    return if (merged.isNotEmpty()) merged else cachedSchedules
  }

  private suspend fun fetchFromSkyHawkApi(
    channels: List<UkChannel>,
    nowMillis: Long,
  ): Map<String, ChannelSchedule> = coroutineScope {
    var sidToChannelId: Map<String, String> = emptyMap()
    for (servicesUrl in SKY_SERVICES_URLS) {
      val servicesJson = httpGetString(servicesUrl) ?: continue
      val parsed = parseSkyServicesJson(servicesJson, channels)
      if (parsed.isNotEmpty()) {
        sidToChannelId = parsed
        break
      }
    }
    if (sidToChannelId.isEmpty()) return@coroutineScope emptyMap()

    val ukDateFormat =
      SimpleDateFormat("yyyyMMdd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Europe/London")
      }
    val todayStr = ukDateFormat.format(Date(nowMillis))

    val batches = sidToChannelId.keys.toList().chunked(20)
    val results = LinkedHashMap<String, ChannelSchedule>(sidToChannelId.size)

    val todayBatches =
      batches.map { batch ->
        async(Dispatchers.IO) {
          val url = "$SKY_SCHEDULE_BASE_URL/$todayStr/${batch.joinToString(",")}"
          val body = httpGetString(url) ?: return@async emptyMap<String, ChannelSchedule>()
          parseSkyScheduleJson(body, sidToChannelId, nowMillis)
        }
      }
    for (batchMap in todayBatches.awaitAll()) {
      mergeScheduleMaps(results, batchMap)
    }

    // Handle programmes that started before midnight UK time and are still airing
    val missingNowSids =
      sidToChannelId.entries
        .filter { (_, channelId) -> results[channelId]?.nowPlaying == null }
        .map { it.key }
        .distinct()

    if (missingNowSids.isNotEmpty()) {
      val yesterdayStr = ukDateFormat.format(Date(nowMillis - 24L * 60L * 60L * 1000L))
      val yesterdayBatches =
        missingNowSids.chunked(20).map { batch ->
          async(Dispatchers.IO) {
            val url = "$SKY_SCHEDULE_BASE_URL/$yesterdayStr/${batch.joinToString(",")}"
            val body = httpGetString(url) ?: return@async emptyMap<String, ChannelSchedule>()
            parseSkyScheduleJson(body, sidToChannelId, nowMillis)
          }
        }
      for (batchMap in yesterdayBatches.awaitAll()) {
        mergeScheduleMaps(results, batchMap)
      }
    }

    results
  }

  internal fun parseSkyServicesJson(
    jsonText: String,
    channels: List<UkChannel>,
  ): Map<String, String> {
    val root = JSONObject(jsonText)
    val services = root.optJSONArray("services") ?: return emptyMap()

    val aliasToChannelId = buildAliasLookup(channels)
    val channelById = channels.associateBy { it.id }
    val skyNumberToChannelId =
      channels
        .filter { it.skyNumber != null && it.category != ChannelCategory.REGIONAL }
        .associate { it.skyNumber.toString() to it.id }

    data class ServiceEntry(
      val sid: String,
      val title: String,
      val channelNum: String,
      val channelNumInt: Int,
    )

    val entries = ArrayList<ServiceEntry>(services.length())
    for (i in 0 until services.length()) {
      val svc = services.optJSONObject(i) ?: continue
      val sid = svc.optString("sid", "").trim()
      if (sid.isEmpty()) continue
      val title = svc.optString("t", "").trim()
      if (title.contains("+1") || title.contains("+ 1")) continue
      val channelNum = svc.optString("c", "").trim()
      entries.add(
        ServiceEntry(
          sid = sid,
          title = title,
          channelNum = channelNum,
          channelNumInt = channelNum.toIntOrNull() ?: Int.MAX_VALUE,
        )
      )
    }

    val channelIdToBestEntry = LinkedHashMap<String, ServiceEntry>(channels.size)

    // Pass 1: Match by normalized alias/title, preferring exact Sky channel number or lowest EPG slot
    for (entry in entries) {
      val matchedId = aliasToChannelId[normalizeChannelKey(entry.title)] ?: continue
      val targetChannel = channelById[matchedId]
      val existing = channelIdToBestEntry[matchedId]
      val isExactSkySlot = targetChannel?.skyNumber?.toString() == entry.channelNum
      val existingIsExactSlot = targetChannel?.skyNumber?.toString() == existing?.channelNum

      if (
        existing == null ||
          (isExactSkySlot && !existingIsExactSlot) ||
          (isExactSkySlot == existingIsExactSlot && entry.channelNumInt < existing.channelNumInt)
      ) {
        channelIdToBestEntry[matchedId] = entry
      }
    }

    // Pass 2: Fill remaining unmatched channels by primary Sky channel number
    for (entry in entries) {
      val matchedId = skyNumberToChannelId[entry.channelNum] ?: continue
      if (!channelIdToBestEntry.containsKey(matchedId)) {
        channelIdToBestEntry[matchedId] = entry
      }
    }

    return channelIdToBestEntry.entries.associate { (channelId, entry) -> entry.sid to channelId }
  }

  internal fun parseSkyScheduleJson(
    jsonText: String,
    sidToChannelId: Map<String, String>,
    nowMillis: Long,
  ): Map<String, ChannelSchedule> {
    val root = JSONObject(jsonText)
    val scheduleArr = root.optJSONArray("schedule") ?: return emptyMap()
    val horizonMillis = nowMillis + 6L * 60L * 60L * 1000L
    val result = LinkedHashMap<String, ChannelSchedule>()

    for (i in 0 until scheduleArr.length()) {
      val item = scheduleArr.optJSONObject(i) ?: continue
      val sid = item.optString("sid", "").trim()
      val channelId = sidToChannelId[sid] ?: continue
      val events = item.optJSONArray("events") ?: continue

      var nowProg: LiveProgramme? = null
      var nextProg: LiveProgramme? = null

      for (j in 0 until events.length()) {
        val ev = events.optJSONObject(j) ?: continue
        val startSec = ev.optLong("st", 0L)
        val durSec = ev.optLong("d", 0L)
        val title = ev.optString("t", "").trim()
        if (startSec <= 0L || durSec <= 0L || title.isEmpty()) continue

        val startMs = startSec * 1000L
        val endMs = (startSec + durSec) * 1000L
        if (endMs <= nowMillis || startMs > horizonMillis) continue

        val prog = LiveProgramme(title = title, startMillis = startMs, endMillis = endMs)
        if (startMs <= nowMillis && nowMillis < endMs) {
          nowProg = prog
        } else if (startMs > nowMillis && (nextProg == null || startMs < nextProg.startMillis)) {
          nextProg = prog
        }
      }

      if (nowProg != null || nextProg != null) {
        result[channelId] = ChannelSchedule(nowPlaying = nowProg, nextUp = nextProg)
      }
    }
    return result
  }

  internal fun parseXmltvStream(
    stream: InputStream,
    channels: List<UkChannel>,
    nowMillis: Long,
  ): Map<String, ChannelSchedule> {
    val aliasToChannelId = buildAliasLookup(channels)
    return parseXmltvInternal(stream, aliasToChannelId, nowMillis)
  }

  private fun downloadAndParseGzipXmltv(
    feedUrl: String,
    aliasToChannelId: Map<String, String>,
    nowMillis: Long,
  ): Map<String, ChannelSchedule> {
    val conn =
      (URL(feedUrl).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 20_000
        instanceFollowRedirects = true
        setRequestProperty("Accept-Encoding", "gzip")
        setRequestProperty("User-Agent", "TVAppUK/1.0")
      }
    return try {
      if (conn.responseCode !in 200..299) {
        emptyMap()
      } else {
        val rawStream = conn.inputStream
        val stream =
          if (feedUrl.endsWith(".gz", ignoreCase = true) || conn.contentEncoding == "gzip") {
            GZIPInputStream(rawStream)
          } else {
            rawStream
          }
        stream.use { parseXmltvInternal(it, aliasToChannelId, nowMillis) }
      }
    } finally {
      conn.disconnect()
    }
  }

  private fun parseXmltvInternal(
    input: InputStream,
    aliasToChannelId: Map<String, String>,
    nowMillis: Long,
  ): Map<String, ChannelSchedule> {
    val factory = XmlPullParserFactory.newInstance()
    val parser = factory.newPullParser()
    parser.setInput(input, "UTF-8")

    val xmltvIdToCatalogId = HashMap<String, String>(512)
    val nowByChannel = HashMap<String, LiveProgramme>(256)
    val nextByChannel = HashMap<String, LiveProgramme>(256)

    val horizonMillis = nowMillis + 6L * 60L * 60L * 1000L
    var currentXmlChannelId: String? = null
    var activeCatalogChannelId: String? = null
    var progStart = 0L
    var progStop = 0L
    var progTitle: String? = null
    var inProgramme = false
    var inChannel = false

    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "channel" -> {
              inChannel = true
              val idAttr = parser.getAttributeValue(null, "id")
              currentXmlChannelId = idAttr
              if (idAttr != null) {
                val matched = aliasToChannelId[normalizeChannelKey(idAttr)]
                if (matched != null) {
                  xmltvIdToCatalogId[idAttr] = matched
                }
              }
            }
            "display-name" -> {
              val xmlId = currentXmlChannelId
              if (inChannel && xmlId != null && !xmltvIdToCatalogId.containsKey(xmlId)) {
                val displayName = safeNextText(parser)
                val matched = aliasToChannelId[normalizeChannelKey(displayName)]
                if (matched != null) {
                  xmltvIdToCatalogId[xmlId] = matched
                }
              }
            }
            "programme" -> {
              val chId = parser.getAttributeValue(null, "channel")
              val mappedCatalogId =
                chId?.let { xmltvIdToCatalogId[it] ?: aliasToChannelId[normalizeChannelKey(it)] }
              if (mappedCatalogId != null) {
                val start = parseXmltvTime(parser.getAttributeValue(null, "start"))
                val stop = parseXmltvTime(parser.getAttributeValue(null, "stop"))
                if (start > 0L && stop > nowMillis && start <= horizonMillis) {
                  inProgramme = true
                  activeCatalogChannelId = mappedCatalogId
                  progStart = start
                  progStop = stop
                  progTitle = null
                }
              }
            }
            "title" -> {
              if (inProgramme && progTitle == null) {
                progTitle = safeNextText(parser).trim().takeIf { it.isNotEmpty() }
              }
            }
          }
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "channel" -> {
              inChannel = false
              currentXmlChannelId = null
            }
            "programme" -> {
              val catId = activeCatalogChannelId
              val title = progTitle
              if (inProgramme && catId != null && title != null) {
                val prog = LiveProgramme(title = title, startMillis = progStart, endMillis = progStop)
                if (progStart <= nowMillis && nowMillis < progStop) {
                  nowByChannel[catId] = prog
                } else if (progStart > nowMillis) {
                  val existingNext = nextByChannel[catId]
                  if (existingNext == null || progStart < existingNext.startMillis) {
                    nextByChannel[catId] = prog
                  }
                }
              }
              inProgramme = false
              activeCatalogChannelId = null
              progTitle = null
            }
          }
        }
      }
      event = parser.next()
    }

    val allIds = nowByChannel.keys + nextByChannel.keys
    return allIds.associateWith { id ->
      ChannelSchedule(nowPlaying = nowByChannel[id], nextUp = nextByChannel[id])
    }
  }

  private fun mergeScheduleMaps(
    target: MutableMap<String, ChannelSchedule>,
    source: Map<String, ChannelSchedule>,
  ) {
    for ((id, incoming) in source) {
      val existing = target[id]
      if (existing == null) {
        target[id] = incoming
      } else {
        target[id] =
          ChannelSchedule(
            nowPlaying = existing.nowPlaying ?: incoming.nowPlaying,
            nextUp = existing.nextUp ?: incoming.nextUp,
          )
      }
    }
  }

  private fun httpGetString(urlString: String): String? {
    val conn =
      (URL(urlString).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 10_000
        instanceFollowRedirects = true
        setRequestProperty("Accept", "application/json")
        setRequestProperty("Accept-Encoding", "gzip")
        setRequestProperty(
          "User-Agent",
          "Mozilla/5.0 (Linux; Android 11; TV) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36",
        )
      }
    return try {
      if (conn.responseCode !in 200..299) {
        null
      } else {
        val stream =
          if (conn.contentEncoding.equals("gzip", ignoreCase = true)) {
            GZIPInputStream(conn.inputStream)
          } else {
            conn.inputStream
          }
        stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      }
    } finally {
      conn.disconnect()
    }
  }

  private fun safeNextText(parser: XmlPullParser): String {
    return try {
      parser.nextText() ?: ""
    } catch (_: Exception) {
      ""
    }
  }

  private fun buildAliasLookup(channels: List<UkChannel>): Map<String, String> {
    val map = HashMap<String, String>(channels.size * 4)
    for (ch in channels) {
      map.putIfAbsent(normalizeChannelKey(ch.name), ch.id)
      for (alias in ch.epgAliases) {
        map.putIfAbsent(normalizeChannelKey(alias), ch.id)
      }
    }
    return map
  }

  internal fun normalizeChannelKey(raw: String): String {
    return raw
      .lowercase(Locale.UK)
      .replace("&amp;", "and")
      .replace("&", "and")
      .replace("+", "plus")
      .replace(Regex("\\b(uk|gb|hd|sd|uhd|fhd)\\b"), "")
      .replace(Regex("[^a-z0-9]"), "")
  }

  internal fun parseXmltvTime(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0L
    val trimmed = raw.trim()
    return try {
      SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).parse(trimmed)?.time ?: 0L
    } catch (_: Exception) {
      try {
        SimpleDateFormat("yyyyMMddHHmmss", Locale.US).parse(trimmed.take(14))?.time ?: 0L
      } catch (_: Exception) {
        0L
      }
    }
  }

  companion object {
    private const val TAG = "UkEpgRepository"
    private const val CACHE_TTL_MS = 15L * 60L * 1000L
    private val SKY_SERVICES_URLS =
      listOf(
        "https://awk.epgsky.com/hawk/linear/services/4101/1",
        "https://awk.epgsky.com/hawk/linear/services/4097/1",
      )
    private const val SKY_SCHEDULE_BASE_URL = "https://awk.epgsky.com/hawk/linear/schedule"
    private val XMLTV_FEED_URLS =
      listOf(
        "https://epgshare01.online/epgshare01/epg_ripper_UK1.xml.gz",
        "https://www.open-epg.com/files/unitedkingdom.xml.gz",
      )
  }
}
