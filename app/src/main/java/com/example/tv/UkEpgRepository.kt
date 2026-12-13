package com.example.tv

import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.zip.GZIPInputStream
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class ChannelSchedule(
  val nowPlaying: LiveProgramme? = null,
  val nextUp: LiveProgramme? = null,
)

class UkEpgRepository {
  @Volatile private var cachedAtMillis: Long = 0L
  @Volatile private var cachedSchedules: Map<String, ChannelSchedule> = emptyMap()

  fun fetchLiveSchedules(
    channels: List<UkChannel>,
    forceRefresh: Boolean = false,
    nowMillis: Long = System.currentTimeMillis(),
  ): Map<String, ChannelSchedule> {
    if (!forceRefresh && cachedSchedules.isNotEmpty() && (nowMillis - cachedAtMillis) < CACHE_TTL_MS) {
      return cachedSchedules
    }

    val aliasToChannelId = buildAliasLookup(channels)

    for (feedUrl in EPG_FEED_URLS) {
      val parsed =
        try {
          downloadAndParseGzipXmltv(feedUrl, aliasToChannelId, nowMillis)
        } catch (_: Exception) {
          emptyMap()
        }
      if (parsed.isNotEmpty()) {
        cachedSchedules = parsed
        cachedAtMillis = nowMillis
        return parsed
      }
    }

    return cachedSchedules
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
        readTimeout = 15_000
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

    val xmltvIdToCatalogId = HashMap<String, String>(256)
    val nowByChannel = HashMap<String, LiveProgramme>(128)
    val nextByChannel = HashMap<String, LiveProgramme>(128)

    val horizonMillis = nowMillis + 4L * 60L * 60L * 1000L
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
              currentXmlChannelId = parser.getAttributeValue(null, "id")
              val normalizedId = currentXmlChannelId?.let(::normalizeChannelKey)
              val matched = normalizedId?.let { aliasToChannelId[it] }
              if (matched != null && currentXmlChannelId != null) {
                xmltvIdToCatalogId[currentXmlChannelId] = matched
              }
            }
            "display-name" -> {
              if (inChannel && currentXmlChannelId != null && !xmltvIdToCatalogId.containsKey(currentXmlChannelId)) {
                val displayName = safeNextText(parser)
                val matched = aliasToChannelId[normalizeChannelKey(displayName)]
                if (matched != null) {
                  xmltvIdToCatalogId[currentXmlChannelId] = matched
                }
              }
            }
            "programme" -> {
              val chId = parser.getAttributeValue(null, "channel")
              val mappedCatalogId = chId?.let { xmltvIdToCatalogId[it] ?: aliasToChannelId[normalizeChannelKey(it)] }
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
              if (inProgramme && activeCatalogChannelId != null && progTitle != null) {
                val catId = activeCatalogChannelId!!
                val prog = LiveProgramme(title = progTitle!!, startMillis = progStart, endMillis = progStop)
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

  private fun safeNextText(parser: XmlPullParser): String {
    return try {
      parser.nextText() ?: ""
    } catch (_: Exception) {
      ""
    }
  }

  private fun buildAliasLookup(channels: List<UkChannel>): Map<String, String> {
    val map = HashMap<String, String>(channels.size * 3)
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
      .replace(Regex("\\b(uk|hd|sd|uhd|fhd)\\b"), "")
      .replace(Regex("[^a-z0-9]"), "")
  }

  internal fun parseXmltvTime(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0L
    val trimmed = raw.trim()
    return try {
      val withTz = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
      withTz.parse(trimmed)?.time ?: 0L
    } catch (_: Exception) {
      try {
        val compact = trimmed.take(14)
        SimpleDateFormat("yyyyMMddHHmmss", Locale.US).parse(compact)?.time ?: 0L
      } catch (_: Exception) {
        0L
      }
    }
  }

  companion object {
    private const val CACHE_TTL_MS = 20L * 60L * 1000L
    private val EPG_FEED_URLS =
      listOf(
        "https://epgshare01.online/epgshare01/epg_ripper_UK1.xml.gz",
        "https://www.open-epg.com/files/unitedkingdom.xml.gz",
      )
  }
}
