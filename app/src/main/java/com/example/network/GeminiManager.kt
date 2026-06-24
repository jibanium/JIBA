package com.example.network

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

object GeminiManager {
    private const val TAG = "GeminiManager"
    private val JSON_MEDIA_TYPE = "application/json".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    suspend fun performAiAnalysis(phoneNumber: String): String = withContext(Dispatchers.IO) {
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Exception) {
            ""
        }

        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "⚠️ Gemini API Key is not set or using the default placeholder.\n\nPlease configure your GEMINI_API_KEY in the AI Studio Secrets Panel to unlock satellite-grade AI analysis for any phone number."
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"

        val prompt = """
            You are a professional telecommunications and signals geolocator. 
            Analyze the following phone number in depth: $phoneNumber
            
            Provide a detailed carrier, regulatory registration, and geographic intelligence dossier for this number. 
            Include:
            1. Unified Carrier Profile & Typical Network Bands (e.g., GSM (900/1800 MHz), WCDMA, or 5G NR bands).
            2. Exact Administrative Area details (Region, City, State/Province).
            3. Local timezone offset, current standard calling cost rates, and approximate cell network latency hops.
            4. Detailed historical background about the region's telecom routing infrastructure.
            
            Format the output with aesthetic, bold bullet points, clear spacing, and styled text. Make it read like a professional, satellite intelligence report. Keep it engaging, educational, and high-fidelity, approximately 150-200 words.
        """.trimIndent()

        val jsonRequest = """
            {
              "contents": [
                {
                  "parts": [
                    {
                      "text": ${escapeJsonString(prompt)}
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        try {
            val request = Request.Builder()
                .url(url)
                .post(jsonRequest.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string() ?: ""
                    Log.e(TAG, "Error from Gemini: $errBody")
                    return@withContext "❌ Satellite Connection Refused (HTTP ${response.code}).\n\nEnsure your GEMINI_API_KEY is active and valid."
                }

                val bodyString = response.body?.string() ?: ""
                val mappedText = extractTextFromGeminiResponse(bodyString)
                if (mappedText.isNullOrEmpty()) {
                    "❌ Failed to parse telemetry. AI provided empty signal dossier."
                } else {
                    mappedText
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception querying Gemini API", e)
            "❌ Radio Interference Occurred: ${e.message}\n\nPlease check your internet connection and try compiling again."
        }
    }

    private fun escapeJsonString(input: String): String {
        val adapter = moshi.adapter(String::class.java)
        return adapter.toJson(input)
    }

    private fun extractTextFromGeminiResponse(json: String): String? {
        // Quick string search parsing to avoid complex json models in low dependency environment
        // Structure looks like: {"candidates": [{"content": {"parts": [{"text": "response string"}]}}]}
        val targetStart = "\"text\":"
        var index = json.indexOf(targetStart)
        if (index == -1) return null
        
        index += targetStart.length
        // skip whitespace or quotes
        while (index < json.length && (json[index] == ' ' || json[index] == '\n' || json[index] == ':')) {
            index++
        }
        
        if (index >= json.length) return null
        
        if (json[index] == '"') {
            index++ // start of string content
            val sb = java.lang.StringBuilder()
            var escaped = false
            while (index < json.length) {
                val c = json[index]
                if (escaped) {
                    when (c) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        'r' -> sb.append('\r')
                        '\\' -> sb.append('\\')
                        '"' -> sb.append('"')
                        else -> sb.append(c)
                    }
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    break // end of string
                } else {
                    sb.append(c)
                }
                index++
            }
            return sb.toString()
        }
        return null
    }
}
