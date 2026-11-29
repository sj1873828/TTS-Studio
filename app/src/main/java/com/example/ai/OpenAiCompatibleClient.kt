package com.example.ai

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object OpenAiCompatibleClient {
    private const val TAG = "OpenAiClient"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    /**
     * Fetches available model IDs from standard OpenAI-compatible GET /models endpoint.
     */
    suspend fun fetchModels(baseUrl: String, apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val endpoint = if (cleanBase.endsWith("/models", ignoreCase = true)) {
                cleanBase
            } else {
                "$cleanBase/models"
            }

            val requestBuilder = Request.Builder()
                .url(endpoint)
                .get()
                .header("Accept", "application/json")

            if (apiKey.isNotBlank()) {
                requestBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
            }

            val response = httpClient.newCall(requestBuilder.build()).execute()
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                val errMessage = try {
                    JSONObject(responseBody).optJSONObject("error")?.optString("message") ?: "Error HTTP ${response.code}"
                } catch (_: Exception) {
                    "Error HTTP ${response.code}: $responseBody"
                }
                return@withContext Result.failure(Exception(errMessage))
            }

            val json = JSONObject(responseBody)
            val modelList = mutableListOf<String>()
            val dataArray = json.optJSONArray("data")
            if (dataArray != null) {
                for (i in 0 until dataArray.length()) {
                    val item = dataArray.optJSONObject(i)
                    val id = item?.optString("id")
                    if (!id.isNullOrBlank()) {
                        modelList.add(id)
                    }
                }
            } else {
                // Some providers return a list directly or under "models"
                val altArray = json.optJSONArray("models")
                if (altArray != null) {
                    for (i in 0 until altArray.length()) {
                        val item = altArray.opt(i)
                        if (item is JSONObject) {
                            val id = item.optString("id").ifBlank { item.optString("name") }
                            if (id.isNotBlank()) modelList.add(id)
                        } else if (item is String && item.isNotBlank()) {
                            modelList.add(item)
                        }
                    }
                }
            }

            if (modelList.isEmpty()) {
                return@withContext Result.failure(Exception("No se encontraron modelos en la respuesta"))
            }

            val sorted = modelList.distinct().sorted()
            Result.success(sorted)
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching models from $baseUrl", e)
            Result.failure(e)
        }
    }

    /**
     * Calls POST /chat/completions to generate a summary or rewritten text.
     */
    suspend fun generateSummary(
        baseUrl: String,
        apiKey: String,
        model: String,
        prompt: String,
        textToProcess: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (textToProcess.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("El texto para resumir está vacío"))
            }

            val cleanBase = baseUrl.trim().trimEnd('/')
            val endpoint = if (cleanBase.endsWith("/chat/completions", ignoreCase = true)) {
                cleanBase
            } else {
                "$cleanBase/chat/completions"
            }

            val payload = JSONObject().apply {
                put("model", model.trim())
                val messages = JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", prompt.trim())
                    })
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", textToProcess.trim())
                    })
                }
                put("messages", messages)
                put("temperature", 0.5)
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = payload.toString().toRequestBody(mediaType)

            val requestBuilder = Request.Builder()
                .url(endpoint)
                .post(requestBody)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")

            if (apiKey.isNotBlank()) {
                requestBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
            }

            val response = httpClient.newCall(requestBuilder.build()).execute()
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                val errMessage = try {
                    JSONObject(responseBody).optJSONObject("error")?.optString("message")
                        ?: "Error HTTP ${response.code}: $responseBody"
                } catch (_: Exception) {
                    "Error HTTP ${response.code}: $responseBody"
                }
                return@withContext Result.failure(Exception(errMessage))
            }

            val json = JSONObject(responseBody)
            val choices = json.optJSONArray("choices")
            if (choices == null || choices.length() == 0) {
                return@withContext Result.failure(Exception("La API no devolvió contenido generado"))
            }

            val firstChoice = choices.getJSONObject(0)
            val message = firstChoice.optJSONObject("message")
            val content = message?.optString("content")?.trim() ?: ""

            if (content.isBlank()) {
                return@withContext Result.failure(Exception("El resumen devuelto por el modelo está vacío"))
            }

            Result.success(content)
        } catch (e: Exception) {
            Log.e(TAG, "Error generating summary", e)
            Result.failure(e)
        }
    }
}
