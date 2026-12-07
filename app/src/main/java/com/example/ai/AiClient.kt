package com.example.ai

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class AiCompletionResult(
  val success: Boolean,
  val text: String,
  val tokensUsed: Int,
  val estimatedCostUsd: Double,
  val latencyMs: Long,
  val fromCache: Boolean = false,
  val errorMessage: String? = null,
)

class AiClient(
  private val storage: AiStorage,
  private val vault: CredentialVault,
) {
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .writeTimeout(12, TimeUnit.SECONDS)
      .build()

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
  private val responseCache = LinkedHashMap<String, AiCompletionResult>(32, 0.75f, true)

  suspend fun testConnection(settings: AiConfigSettings): AiCompletionResult {
    return executePrompt(
      settings = settings,
      userPrompt = "Reply with JSON {\"ok\":true,\"status\":\"connected\"} only.",
      compactContextJson = "{}",
      isRoutineTask = true,
      useStructuredUiSchema = false,
      bypassCache = true,
      ignoreEnabledFlag = true,
    )
  }

  suspend fun generateConfigFromPrompt(
    settings: AiConfigSettings,
    userPrompt: String,
    compactContextJson: String,
  ): AiCompletionResult {
    return executePrompt(
      settings = settings,
      userPrompt = userPrompt,
      compactContextJson = compactContextJson,
      isRoutineTask = false,
      useStructuredUiSchema = true,
      bypassCache = false,
      ignoreEnabledFlag = false,
    )
  }

  suspend fun askTextAssistant(
    settings: AiConfigSettings,
    userPrompt: String,
    compactContextJson: String,
  ): AiCompletionResult {
    return executePrompt(
      settings = settings,
      userPrompt = userPrompt,
      compactContextJson = compactContextJson,
      isRoutineTask = true,
      useStructuredUiSchema = false,
      bypassCache = false,
      ignoreEnabledFlag = false,
    )
  }

  private suspend fun executePrompt(
    settings: AiConfigSettings,
    userPrompt: String,
    compactContextJson: String,
    isRoutineTask: Boolean,
    useStructuredUiSchema: Boolean,
    bypassCache: Boolean,
    ignoreEnabledFlag: Boolean,
  ): AiCompletionResult =
    withContext(Dispatchers.IO) {
      if (!ignoreEnabledFlag && !settings.enabled) {
        return@withContext AiCompletionResult(
          success = false,
          text = "",
          tokensUsed = 0,
          estimatedCostUsd = 0.0,
          latencyMs = 0L,
          errorMessage = "Louis AI is disabled.",
        )
      }

      val usage = storage.getUsageStatsWithResets()
      if (!bypassCache) {
        if (usage.estimatedDailySpendUsd >= settings.dailySpendLimitUsd) {
          return@withContext AiCompletionResult(
            success = false,
            text = "",
            tokensUsed = 0,
            estimatedCostUsd = 0.0,
            latencyMs = 0L,
            errorMessage = "Daily AI spend limit reached ($${settings.dailySpendLimitUsd}).",
          )
        }
        if (usage.estimatedMonthlySpendUsd >= settings.monthlySpendLimitUsd) {
          return@withContext AiCompletionResult(
            success = false,
            text = "",
            tokensUsed = 0,
            estimatedCostUsd = 0.0,
            latencyMs = 0L,
            errorMessage = "Monthly AI spend limit reached ($${settings.monthlySpendLimitUsd}).",
          )
        }
      }

      val chosenModel =
        if (isRoutineTask) settings.routineModelName.ifBlank { settings.modelName }
        else settings.modelName.ifBlank { settings.provider.defaultModel }

      val cacheKey =
        "${settings.provider.id}|$chosenModel|$useStructuredUiSchema|${userPrompt.trim()}|${compactContextJson.hashCode()}"
      if (!bypassCache) {
        synchronized(responseCache) { responseCache[cacheKey] }?.let { cached ->
          storage.recordCacheHit()
          return@withContext cached.copy(fromCache = true, tokensUsed = 0, estimatedCostUsd = 0.0)
        }
      }

      val allowLocalHttp =
        settings.provider == AiProviderType.OLLAMA ||
          settings.provider == AiProviderType.CUSTOM_OPENAI ||
          settings.provider == AiProviderType.SECURE_BACKEND

      val endpointCheck = UrlPolicy.validateEndpoint(settings.endpointUrl, allowLocalHttp)
      if (endpointCheck is UrlPolicy.Result.Invalid) {
        return@withContext AiCompletionResult(
          success = false,
          text = "",
          tokensUsed = 0,
          estimatedCostUsd = 0.0,
          latencyMs = 0L,
          errorMessage = endpointCheck.reason,
        )
      }
      val endpoint = (endpointCheck as UrlPolicy.Result.Valid).normalizedUrl
      val apiKey = vault.getSecret(CredentialVault.providerApiKeySlot(settings.provider))

      if (settings.provider.requiresApiKey && apiKey.isBlank()) {
        return@withContext AiCompletionResult(
          success = false,
          text = "",
          tokensUsed = 0,
          estimatedCostUsd = 0.0,
          latencyMs = 0L,
          errorMessage = "API key or secure backend is not configured for ${settings.provider.displayName}.",
        )
      }

      val systemPrompt =
        buildString {
          append(settings.systemInstructions)
          if (useStructuredUiSchema) {
            append(
              " Return ONLY a single valid JSON object matching the AdaptiveUiConfig schema: " +
                "{themeName,layoutStyle(tvos_grid|cinema_hero|compact_dock|minimal_focus),gridColumns(3..7)," +
                "tileSize(compact|standard|large),density(spacious|balanced|compact)," +
                "animationIntensity(full|subtle|reduced|none)," +
                "focusEffect(glow_and_scale|crisp_ring|subtle_scale|high_contrast)," +
                "performanceProfile(auto|high_fidelity|balanced|lite_firestick)," +
                "backgroundPrimaryHex(#RRGGBB),backgroundSecondaryHex(#RRGGBB),accentColorHex(#RRGGBB)," +
                "typographyScale(0.85..1.25),sectionOrder(array of pinned|continue_watching|recent|categories|apps)," +
                "prioritizedPackages(array),showRecentRow(bool),showContinueWatching(bool),showClock(bool),summaryNote(string)}."
            )
          }
        }

      val fullUserInput =
        if (compactContextJson == "{}") userPrompt
        else "$userPrompt\n\nDeviceContextJSON:\n$compactContextJson"

      val startNs = System.nanoTime()
      try {
        val request =
          buildHttpRequest(
            provider = settings.provider,
            endpoint = endpoint,
            apiKey = apiKey,
            model = chosenModel,
            systemPrompt = systemPrompt,
            userPrompt = fullUserInput,
            maxTokens = settings.maxTokens.coerceIn(128, 4096),
            useStructuredUiSchema = useStructuredUiSchema,
          )

        val response = httpClient.newCall(request).execute()
        val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
        val bodyStr = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          return@withContext AiCompletionResult(
            success = false,
            text = "",
            tokensUsed = 0,
            estimatedCostUsd = 0.0,
            latencyMs = latencyMs,
            errorMessage = "HTTP ${response.code}: ${extractErrorMessage(bodyStr)}",
          )
        }

        val (parsedText, tokens) = parseProviderResponse(settings.provider, bodyStr)
        val estimatedCost = estimateCostUsd(settings.provider, isRoutineTask, tokens)

        val result =
          AiCompletionResult(
            success = parsedText.isNotBlank(),
            text = parsedText,
            tokensUsed = tokens,
            estimatedCostUsd = estimatedCost,
            latencyMs = latencyMs,
            fromCache = false,
            errorMessage = if (parsedText.isBlank()) "Empty response from provider" else null,
          )

        if (result.success) {
          storage.recordUsage(tokens, estimatedCost, latencyMs)
          if (!bypassCache) {
            synchronized(responseCache) {
              if (responseCache.size >= 30) {
                val eldest = responseCache.keys.firstOrNull()
                if (eldest != null) responseCache.remove(eldest)
              }
              responseCache[cacheKey] = result
            }
          }
        }
        result
      } catch (e: Exception) {
        val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
        AiCompletionResult(
          success = false,
          text = "",
          tokensUsed = 0,
          estimatedCostUsd = 0.0,
          latencyMs = latencyMs,
          errorMessage = e.message ?: "Network request failed",
        )
      }
    }

  private fun buildHttpRequest(
    provider: AiProviderType,
    endpoint: String,
    apiKey: String,
    model: String,
    systemPrompt: String,
    userPrompt: String,
    maxTokens: Int,
    useStructuredUiSchema: Boolean,
  ): Request {
    return when (provider) {
      AiProviderType.OPENAI -> {
        val url =
          if (endpoint.endsWith("/responses")) endpoint else "$endpoint/v1/responses"
        val payload =
          JSONObject().apply {
            put("model", model)
            put("instructions", systemPrompt)
            put("input", userPrompt)
            put("max_output_tokens", maxTokens)
            if (useStructuredUiSchema) {
              put(
                "text",
                JSONObject().put(
                  "format",
                  JSONObject()
                    .put("type", "json_schema")
                    .put("name", "louis_tv_adaptive_config")
                    .put("strict", true)
                    .put("schema", ConfigValidator.openAiJsonSchema()),
                ),
              )
            }
          }
        Request.Builder()
          .url(url)
          .addHeader("Authorization", "Bearer $apiKey")
          .post(payload.toString().toRequestBody(jsonMediaType))
          .build()
      }

      AiProviderType.GEMINI -> {
        val url = "$endpoint/models/$model:generateContent"
        val genConfig =
          JSONObject().apply {
            put("maxOutputTokens", maxTokens)
            if (useStructuredUiSchema) {
              put("responseMimeType", "application/json")
            }
          }
        val payload =
          JSONObject().apply {
            put(
              "systemInstruction",
              JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))),
            )
            put(
              "contents",
              JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
              ),
            )
            put("generationConfig", genConfig)
          }
        Request.Builder()
          .url(url)
          .addHeader("x-goog-api-key", apiKey)
          .post(payload.toString().toRequestBody(jsonMediaType))
          .build()
      }

      AiProviderType.CLAUDE -> {
        val payload =
          JSONObject().apply {
            put("model", model)
            put("max_tokens", maxTokens)
            put("system", systemPrompt)
            put(
              "messages",
              JSONArray().put(JSONObject().put("role", "user").put("content", userPrompt)),
            )
          }
        Request.Builder()
          .url(endpoint)
          .addHeader("x-api-key", apiKey)
          .addHeader("anthropic-version", "2023-06-01")
          .post(payload.toString().toRequestBody(jsonMediaType))
          .build()
      }

      AiProviderType.OLLAMA -> {
        val url = if (endpoint.endsWith("/api/chat")) endpoint else "$endpoint/api/chat"
        val payload =
          JSONObject().apply {
            put("model", model)
            put("stream", false)
            if (useStructuredUiSchema) {
              put("format", "json")
            }
            put(
              "messages",
              JSONArray()
                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                .put(JSONObject().put("role", "user").put("content", userPrompt)),
            )
          }
        Request.Builder()
          .url(url)
          .post(payload.toString().toRequestBody(jsonMediaType))
          .build()
      }

      AiProviderType.OPENROUTER,
      AiProviderType.CUSTOM_OPENAI -> {
        val payload =
          JSONObject().apply {
            put("model", model)
            put("max_tokens", maxTokens)
            put(
              "messages",
              JSONArray()
                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                .put(JSONObject().put("role", "user").put("content", userPrompt)),
            )
          }
        val builder = Request.Builder().url(endpoint)
        if (apiKey.isNotBlank()) {
          builder.addHeader("Authorization", "Bearer $apiKey")
        }
        if (provider == AiProviderType.OPENROUTER) {
          builder.addHeader("X-Title", "Louis TV")
        }
        builder.post(payload.toString().toRequestBody(jsonMediaType)).build()
      }

      AiProviderType.SECURE_BACKEND -> {
        val payload =
          JSONObject().apply {
            put("model", model)
            put("systemInstructions", systemPrompt)
            put("prompt", userPrompt)
            put("maxTokens", maxTokens)
            put("structuredUiConfig", useStructuredUiSchema)
          }
        val builder = Request.Builder().url(endpoint)
        if (apiKey.isNotBlank()) {
          builder.addHeader("Authorization", "Bearer $apiKey")
        }
        builder.post(payload.toString().toRequestBody(jsonMediaType)).build()
      }
    }
  }

  private fun parseProviderResponse(provider: AiProviderType, body: String): Pair<String, Int> {
    return try {
      val json = JSONObject(body)
      when (provider) {
        AiProviderType.OPENAI -> {
          val direct = json.optString("output_text", "")
          val text =
            if (direct.isNotBlank()) direct
            else {
              val outputArr = json.optJSONArray("output")
              buildString {
                if (outputArr != null) {
                  for (i in 0 until outputArr.length()) {
                    val content = outputArr.optJSONObject(i)?.optJSONArray("content") ?: continue
                    for (j in 0 until content.length()) {
                      val part = content.optJSONObject(j)
                      val t = part?.optString("text", "").orEmpty()
                      if (t.isNotBlank()) append(t)
                    }
                  }
                }
              }
            }
          val tokens = json.optJSONObject("usage")?.optInt("total_tokens", 0) ?: 0
          text to tokens
        }

        AiProviderType.GEMINI -> {
          val candidates = json.optJSONArray("candidates")
          val parts =
            candidates?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
          val text = parts?.optJSONObject(0)?.optString("text", "").orEmpty()
          val tokens = json.optJSONObject("usageMetadata")?.optInt("totalTokenCount", 0) ?: 0
          text to tokens
        }

        AiProviderType.CLAUDE -> {
          val content = json.optJSONArray("content")
          val text = content?.optJSONObject(0)?.optString("text", "").orEmpty()
          val usage = json.optJSONObject("usage")
          val tokens =
            (usage?.optInt("input_tokens", 0) ?: 0) + (usage?.optInt("output_tokens", 0) ?: 0)
          text to tokens
        }

        AiProviderType.OLLAMA -> {
          val text = json.optJSONObject("message")?.optString("content", "").orEmpty()
          val tokens =
            json.optInt("prompt_eval_count", 0) + json.optInt("eval_count", 0)
          text to tokens
        }

        AiProviderType.OPENROUTER,
        AiProviderType.CUSTOM_OPENAI -> {
          val choices = json.optJSONArray("choices")
          val text =
            choices?.optJSONObject(0)?.optJSONObject("message")?.optString("content", "").orEmpty()
          val tokens = json.optJSONObject("usage")?.optInt("total_tokens", 0) ?: 0
          text to tokens
        }

        AiProviderType.SECURE_BACKEND -> {
          val text =
            json.optString("text").ifBlank {
              json.optString("output_text").ifBlank { json.optJSONObject("config")?.toString().orEmpty() }
            }
          val tokens = json.optInt("tokensUsed", 0)
          text to tokens
        }
      }
    } catch (_: Exception) {
      "" to 0
    }
  }

  private fun estimateCostUsd(provider: AiProviderType, isRoutine: Boolean, tokens: Int): Double {
    if (provider == AiProviderType.OLLAMA || tokens <= 0) return 0.0
    val ratePerMillion =
      when (provider) {
        AiProviderType.OPENAI -> if (isRoutine) 0.80 else 4.00
        AiProviderType.GEMINI -> if (isRoutine) 0.35 else 2.50
        AiProviderType.CLAUDE -> if (isRoutine) 1.00 else 6.00
        else -> 1.50
      }
    return (tokens / 1_000_000.0) * ratePerMillion
  }

  private fun extractErrorMessage(body: String): String {
    return try {
      val json = JSONObject(body)
      json.optJSONObject("error")?.optString("message").orEmpty().ifBlank { body.take(120) }
    } catch (_: Exception) {
      body.take(120)
    }
  }
}
