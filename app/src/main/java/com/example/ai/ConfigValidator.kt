package com.example.ai

import org.json.JSONArray
import org.json.JSONObject

/**
 * Validates and sanitizes every AI-generated or user-edited AdaptiveUiConfig JSON payload.
 * Guarantees the native Compose renderer never receives invalid colors, bounds, or unsafe values.
 */
object ConfigValidator {
  private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
  private val ALLOWED_SECTIONS = setOf("pinned", "continue_watching", "recent", "categories", "apps")
  private val ALLOWED_WALLPAPER_IDS =
    setOf("navy_gradient", "aurora_navy", "midnight_horizon", "obsidian_waves", "custom_image")

  fun parseAndValidate(
    rawJson: String,
    installedPackages: Set<String> = emptySet(),
    fallback: AdaptiveUiConfig = AdaptiveUiConfig(),
  ): AdaptiveUiConfig {
    return try {
      val cleanJson = extractJsonObject(rawJson) ?: return fallback
      val obj = JSONObject(cleanJson)

      val themeName =
        obj.optString("themeName", fallback.themeName).trim().take(48).ifEmpty { fallback.themeName }

      val layoutStyle = HomeLayoutStyle.fromId(obj.optString("layoutStyle", fallback.layoutStyle.id))
      val gridColumns = obj.optInt("gridColumns", fallback.gridColumns).coerceIn(3, 7)
      val tileSize = TileSizePreset.fromId(obj.optString("tileSize", fallback.tileSize.id))
      val density = InterfaceDensity.fromId(obj.optString("density", fallback.density.id))
      val animationIntensity =
        AnimationIntensity.fromId(obj.optString("animationIntensity", fallback.animationIntensity.id))
      val focusEffect = FocusEffectStyle.fromId(obj.optString("focusEffect", fallback.focusEffect.id))
      val perfProfile =
        PerformanceProfile.fromId(obj.optString("performanceProfile", fallback.performanceProfile.id))

      val bgPrimary = validateHex(obj.optString("backgroundPrimaryHex"), fallback.backgroundPrimaryHex)
      val bgSecondary =
        validateHex(obj.optString("backgroundSecondaryHex"), fallback.backgroundSecondaryHex)
      val accentHex = validateHex(obj.optString("accentColorHex"), fallback.accentColorHex)

      val wallpaperRaw = obj.optString("wallpaperId", "").trim()
      val wallpaperId = wallpaperRaw.takeIf { it in ALLOWED_WALLPAPER_IDS }

      val typographyScale =
        obj.optDouble("typographyScale", fallback.typographyScale.toDouble())
          .toFloat()
          .coerceIn(0.85f, 1.25f)

      val parsedSections =
        readStringArray(obj.optJSONArray("sectionOrder"))
          .filter { it in ALLOWED_SECTIONS }
          .distinct()
      val sectionOrder =
        if (parsedSections.isEmpty()) fallback.sectionOrder
        else (parsedSections + AdaptiveUiConfig.DEFAULT_SECTION_ORDER).distinct()

      val prioritized =
        readStringArray(obj.optJSONArray("prioritizedPackages")).let { list ->
          if (installedPackages.isEmpty()) list else list.filter { it in installedPackages }
        }

      val categoriesJson = obj.optJSONArray("categories")
      val categories =
        if (categoriesJson == null) {
          fallback.categories
        } else {
          buildList {
            for (i in 0 until categoriesJson.length().coerceAtMost(8)) {
              val item = categoriesJson.optJSONObject(i) ?: continue
              val title = item.optString("title", "").trim().take(36)
              if (title.isEmpty()) continue
              val pkgs =
                readStringArray(item.optJSONArray("packageNames")).let { list ->
                  if (installedPackages.isEmpty()) list else list.filter { it in installedPackages }
                }
              if (pkgs.isNotEmpty()) {
                add(
                  ContentCategory(
                    id = item.optString("id", "cat_$i").ifBlank { "cat_$i" },
                    title = title,
                    packageNames = pkgs,
                  )
                )
              }
            }
          }
        }

      val quickSettingIds = readStringArray(obj.optJSONArray("quickSettingIds"))
      val showRecentRow = obj.optBoolean("showRecentRow", fallback.showRecentRow)
      val showContinueWatching =
        obj.optBoolean("showContinueWatching", fallback.showContinueWatching)
      val showClock = obj.optBoolean("showClock", fallback.showClock)
      val summaryNote =
        obj.optString("summaryNote", fallback.summaryNote)
          .trim()
          .take(120)
          .ifEmpty { fallback.summaryNote }

      AdaptiveUiConfig(
        themeName = themeName,
        layoutStyle = layoutStyle,
        gridColumns = gridColumns,
        tileSize = tileSize,
        density = density,
        animationIntensity = animationIntensity,
        focusEffect = focusEffect,
        performanceProfile = perfProfile,
        backgroundPrimaryHex = bgPrimary,
        backgroundSecondaryHex = bgSecondary,
        accentColorHex = accentHex,
        wallpaperId = wallpaperId,
        typographyScale = typographyScale,
        sectionOrder = sectionOrder,
        prioritizedPackages = prioritized,
        categories = categories,
        quickSettingIds = quickSettingIds,
        showRecentRow = showRecentRow,
        showContinueWatching = showContinueWatching,
        showClock = showClock,
        summaryNote = summaryNote,
      )
    } catch (_: Exception) {
      fallback
    }
  }

  fun toJson(config: AdaptiveUiConfig): JSONObject {
    return JSONObject().apply {
      put("themeName", config.themeName)
      put("layoutStyle", config.layoutStyle.id)
      put("gridColumns", config.gridColumns)
      put("tileSize", config.tileSize.id)
      put("density", config.density.id)
      put("animationIntensity", config.animationIntensity.id)
      put("focusEffect", config.focusEffect.id)
      put("performanceProfile", config.performanceProfile.id)
      put("backgroundPrimaryHex", config.backgroundPrimaryHex)
      put("backgroundSecondaryHex", config.backgroundSecondaryHex)
      put("accentColorHex", config.accentColorHex)
      put("wallpaperId", config.wallpaperId ?: JSONObject.NULL)
      put("typographyScale", config.typographyScale.toDouble())
      put("sectionOrder", JSONArray(config.sectionOrder))
      put("prioritizedPackages", JSONArray(config.prioritizedPackages))
      put(
        "categories",
        JSONArray().apply {
          config.categories.forEach { cat ->
            put(
              JSONObject().apply {
                put("id", cat.id)
                put("title", cat.title)
                put("packageNames", JSONArray(cat.packageNames))
              }
            )
          }
        },
      )
      put("quickSettingIds", JSONArray(config.quickSettingIds))
      put("showRecentRow", config.showRecentRow)
      put("showContinueWatching", config.showContinueWatching)
      put("showClock", config.showClock)
      put("summaryNote", config.summaryNote)
    }
  }

  fun openAiJsonSchema(): JSONObject {
    val stringArray =
      JSONObject().put("type", "array").put("items", JSONObject().put("type", "string"))
    val props =
      JSONObject()
        .put("themeName", JSONObject().put("type", "string"))
        .put(
          "layoutStyle",
          JSONObject()
            .put("type", "string")
            .put("enum", JSONArray(HomeLayoutStyle.entries.map { it.id })),
        )
        .put("gridColumns", JSONObject().put("type", "integer"))
        .put(
          "tileSize",
          JSONObject()
            .put("type", "string")
            .put("enum", JSONArray(TileSizePreset.entries.map { it.id })),
        )
        .put(
          "density",
          JSONObject()
            .put("type", "string")
            .put("enum", JSONArray(InterfaceDensity.entries.map { it.id })),
        )
        .put(
          "animationIntensity",
          JSONObject()
            .put("type", "string")
            .put("enum", JSONArray(AnimationIntensity.entries.map { it.id })),
        )
        .put(
          "focusEffect",
          JSONObject()
            .put("type", "string")
            .put("enum", JSONArray(FocusEffectStyle.entries.map { it.id })),
        )
        .put(
          "performanceProfile",
          JSONObject()
            .put("type", "string")
            .put("enum", JSONArray(PerformanceProfile.entries.map { it.id })),
        )
        .put("backgroundPrimaryHex", JSONObject().put("type", "string"))
        .put("backgroundSecondaryHex", JSONObject().put("type", "string"))
        .put("accentColorHex", JSONObject().put("type", "string"))
        .put("typographyScale", JSONObject().put("type", "number"))
        .put("sectionOrder", stringArray)
        .put("prioritizedPackages", stringArray)
        .put("showRecentRow", JSONObject().put("type", "boolean"))
        .put("showContinueWatching", JSONObject().put("type", "boolean"))
        .put("showClock", JSONObject().put("type", "boolean"))
        .put("summaryNote", JSONObject().put("type", "string"))

    return JSONObject()
      .put("type", "object")
      .put("properties", props)
      .put("required", JSONArray(props.keys().asSequence().toList()))
      .put("additionalProperties", false)
  }

  private fun validateHex(candidate: String?, fallback: String): String {
    val clean = candidate?.trim() ?: return fallback
    return if (HEX_COLOR_REGEX.matches(clean)) clean.uppercase() else fallback
  }

  private fun readStringArray(array: JSONArray?): List<String> {
    if (array == null) return emptyList()
    return buildList {
      for (i in 0 until array.length()) {
        val v = array.optString(i, "").trim()
        if (v.isNotEmpty()) add(v)
      }
    }
  }

  private fun extractJsonObject(raw: String): String? {
    val start = raw.indexOf('{')
    val end = raw.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return raw.substring(start, end + 1)
  }
}
