package com.aistudio.vidwizard.abcxyz.media

import android.util.Log
import com.aistudio.vidwizard.abcxyz.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.random.Random

private const val TAG = "PexelsRepository"

class PexelsRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun searchImages(query: String): List<String> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()

        val apiKey = BuildConfig.PEXELS_API_KEY
        if (apiKey.isNotBlank() && apiKey != "your_pexels_api_key_here") {
            try {
                val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
                val request = Request.Builder()
                    .url("https://api.pexels.com/v1/search?query=$encoded&per_page=12&orientation=landscape")
                    .header("Authorization", apiKey)
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        val json = JSONObject(body)
                        val photos = json.optJSONArray("photos")
                        if (photos != null && photos.length() > 0) {
                            val urls = mutableListOf<String>()
                            for (i in 0 until photos.length()) {
                                val src = photos.getJSONObject(i).optJSONObject("src")
                                val url = src?.optString("large2x")?.takeIf { it.isNotBlank() }
                                    ?: src?.optString("medium")?.takeIf { it.isNotBlank() }
                                if (url != null) urls.add(url)
                            }
                            if (urls.isNotEmpty()) return@withContext urls
                        }
                    } else {
                        Log.w(TAG, "Pexels API returned HTTP ${response.code}; using AI fallback images.")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Pexels search failed for '$cleanQuery'; using AI fallback images.", e)
            }
        }

        buildPollinationsFallbacks(cleanQuery, count = 8)
    }

    suspend fun fetchSingleImage(query: String): String = withContext(Dispatchers.IO) {
        val results = searchImages(query)
        results.firstOrNull() ?: buildPollinationsFallbacks(query, count = 1).first()
    }

    private fun buildPollinationsFallbacks(query: String, count: Int): List<String> {
        val sanitized = query.replace(Regex("[^a-zA-Z0-9\\s]"), "").trim().take(40)
            .ifBlank { "modern motion graphic" }
        val encoded = URLEncoder.encode(sanitized, "UTF-8")
        return List(count) { idx ->
            val seed = Random.nextInt(1_000_000) + idx
            "https://image.pollinations.ai/prompt/$encoded?width=1280&height=720&nologo=true&model=flux&seed=$seed"
        }
    }
}
