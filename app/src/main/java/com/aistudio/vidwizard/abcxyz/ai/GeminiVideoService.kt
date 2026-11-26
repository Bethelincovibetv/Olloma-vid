package com.aistudio.vidwizard.abcxyz.ai

import android.util.Log
import com.aistudio.vidwizard.abcxyz.model.AiConnectionBadge
import com.aistudio.vidwizard.abcxyz.model.AiProviderMode
import com.aistudio.vidwizard.abcxyz.model.AppConfig
import com.aistudio.vidwizard.abcxyz.model.LogType
import com.aistudio.vidwizard.abcxyz.model.OllamaConfig
import com.aistudio.vidwizard.abcxyz.model.ScriptSegment
import com.aistudio.vidwizard.abcxyz.model.StoryboardFrame
import com.aistudio.vidwizard.abcxyz.model.TextAnimation
import com.aistudio.vidwizard.abcxyz.model.TextTemplate
import com.aistudio.vidwizard.abcxyz.model.VideoEffect
import com.aistudio.vidwizard.abcxyz.model.VideoStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiVideoService"

data class GeneratedVideoPlan(
    val segments: List<ScriptSegment>,
    val storyboardFrames: List<StoryboardFrame>,
    val providerUsed: AiConnectionBadge,
    val statusNote: String,
    val detectedModels: List<String> = emptyList()
)

data class OllamaProbeResult(
    val reachable: Boolean,
    val models: List<String> = emptyList(),
    val error: String? = null
)

class GeminiVideoService {

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(3000, TimeUnit.MILLISECONDS)
        .callTimeout(3500, TimeUnit.MILLISECONDS)
        .build()

    private val ollamaInferenceClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(65, TimeUnit.SECONDS)
        .build()

    private val segmentItemSchema = Schema.obj(
        properties = mapOf(
            "text" to Schema.string(description = "Concise voiceover narration line for this scene."),
            "visual_prompt" to Schema.string(description = "Short 3-5 word visual concept description."),
            "svgContent" to Schema.string(
                description = "Valid complete SVG string with viewBox='0 0 1920 1080' containing <g id='background'>, <g id='midground'>, <g id='hero_subject'>, and <g id='floating_accents'>."
            ),
            "transition" to Schema.enumeration(listOf("cut", "fade"), description = "Scene transition type."),
            "textTemplate" to Schema.enumeration(
                listOf("default", "minimal", "box_highlight", "neon", "cinematic", "word_pop"),
                description = "Caption overlay visual style."
            ),
            "textAnimation" to Schema.enumeration(
                listOf("none", "pop_in", "slide_up", "word_reveal", "bounce", "karaoke", "word_by_word"),
                description = "Caption text animation."
            ),
            "videoEffect" to Schema.enumeration(
                listOf("none", "vintage", "noir", "cyberpunk", "dreamy", "dramatic"),
                description = "Color grading filter."
            )
        )
    )

    private val scriptResponseSchema = Schema.obj(
        properties = mapOf(
            "segments" to Schema.array(
                items = segmentItemSchema,
                description = "Ordered list of video scenes."
            )
        )
    )

    private val scriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scriptResponseSchema
            }
        )
    }

    suspend fun probeOllama(baseUrl: String, apiKey: String): OllamaProbeResult =
        withContext(Dispatchers.IO) {
            val normalized = normalizeBaseUrl(baseUrl)
                ?: return@withContext OllamaProbeResult(
                    reachable = false,
                    error = "Invalid URL (use http:// or https://)"
                )

            try {
                val requestBuilder = Request.Builder()
                    .url("$normalized/api/tags")
                    .get()
                if (apiKey.isNotBlank()) {
                    requestBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
                }

                probeClient.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext OllamaProbeResult(
                            reachable = false,
                            error = "HTTP ${response.code}"
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    val models = parseOllamaTags(body)
                    OllamaProbeResult(reachable = true, models = models)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Ollama probe unreachable at $normalized: ${e.message}")
                OllamaProbeResult(
                    reachable = false,
                    error = e.localizedMessage ?: "Connection unreachable"
                )
            }
        }

    suspend fun generateScriptAndStoryboard(
        config: AppConfig,
        videoStyle: VideoStyle,
        ollamaConfig: OllamaConfig = OllamaConfig(),
        onLog: (String, LogType) -> Unit = { _, _ -> }
    ): GeneratedVideoPlan {
        val prompt = buildScriptPrompt(config, videoStyle)

        return when (ollamaConfig.mode) {
            AiProviderMode.FORCE_LOCAL -> {
                onLog("Checking local Ollama server...", LogType.INFO)
                val probe = probeOllama(ollamaConfig.baseUrl, ollamaConfig.apiKey)
                if (probe.reachable) {
                    val chosenModel = resolveModelName(ollamaConfig.modelName, probe.models)
                    onLog("Local Ollama connected ($chosenModel). Generating script...", LogType.SUCCESS)
                    try {
                        generateWithOllama(
                            config = config,
                            prompt = prompt,
                            ollamaConfig = ollamaConfig.copy(modelName = chosenModel),
                            detectedModels = probe.models
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Force Local Ollama inference failed, falling back offline", e)
                        onLog(
                            "Local Ollama error (${e.localizedMessage ?: "failed"}), using offline generator.",
                            LogType.ERROR
                        )
                        buildOfflineFallbackPlan(
                            config = config,
                            reason = "Ollama error: ${e.localizedMessage ?: "unreachable"}"
                        )
                    }
                } else {
                    onLog(
                        "Ollama unreachable (${probe.error ?: "offline"}). Using offline fallback.",
                        LogType.ERROR
                    )
                    buildOfflineFallbackPlan(
                        config = config,
                        reason = probe.error ?: "Local server unreachable"
                    )
                }
            }

            AiProviderMode.AUTO -> {
                onLog("Checking local Ollama server...", LogType.INFO)
                val probe = probeOllama(ollamaConfig.baseUrl, ollamaConfig.apiKey)
                if (probe.reachable) {
                    val chosenModel = resolveModelName(ollamaConfig.modelName, probe.models)
                    onLog("Local Ollama detected ($chosenModel). Generating locally...", LogType.SUCCESS)
                    try {
                        return generateWithOllama(
                            config = config,
                            prompt = prompt,
                            ollamaConfig = ollamaConfig.copy(modelName = chosenModel),
                            detectedModels = probe.models
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Local Ollama failed in Auto mode, falling back to Cloud Gemini", e)
                        onLog("Local Ollama failed (${e.localizedMessage}), trying Cloud AI...", LogType.INFO)
                    }
                } else {
                    onLog("Local Ollama not detected, using Cloud Gemini...", LogType.INFO)
                }

                try {
                    generateWithCloudGemini(config, prompt, detectedModels = probe.models)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Cloud Gemini unavailable, using offline fallback", e)
                    onLog(
                        "Cloud AI unavailable (${e.localizedMessage ?: "offline"}). Using offline fallback.",
                        LogType.INFO
                    )
                    buildOfflineFallbackPlan(
                        config = config,
                        reason = "Offline fallback (${e.localizedMessage ?: "no network"})"
                    )
                }
            }

            AiProviderMode.CLOUD -> {
                onLog("Sending prompt to Cloud Gemini via Firebase AI Logic...", LogType.INFO)
                try {
                    generateWithCloudGemini(config, prompt)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Cloud Gemini failed, using offline fallback", e)
                    onLog(
                        "Cloud AI error (${e.localizedMessage ?: "offline"}). Using offline fallback.",
                        LogType.ERROR
                    )
                    buildOfflineFallbackPlan(
                        config = config,
                        reason = e.localizedMessage ?: "Cloud AI unavailable"
                    )
                }
            }
        }
    }

    private suspend fun generateWithCloudGemini(
        config: AppConfig,
        prompt: String,
        detectedModels: List<String> = emptyList()
    ): GeneratedVideoPlan {
        val response = withTimeout(60_000L) {
            scriptModel.generateContent(prompt)
        }
        val jsonString = response.text
            ?: throw IllegalStateException("Gemini returned an empty response.")

        val root = JSONObject(jsonString)
        val segmentsJson = root.getJSONArray("segments")
        if (segmentsJson.length() == 0) {
            throw IllegalStateException("Gemini returned zero video segments.")
        }

        return parseSegmentsJsonArray(
            segmentsJson = segmentsJson,
            topic = config.topic,
            providerUsed = AiConnectionBadge.CLOUD_AI,
            statusNote = "Cloud AI (Gemini)",
            detectedModels = detectedModels
        )
    }

    private suspend fun generateWithOllama(
        config: AppConfig,
        prompt: String,
        ollamaConfig: OllamaConfig,
        detectedModels: List<String>
    ): GeneratedVideoPlan = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(ollamaConfig.baseUrl)
            ?: throw IllegalArgumentException("Invalid Ollama Base URL")
        val model = ollamaConfig.modelName.trim().ifBlank { OllamaConfig.DEFAULT_MODEL }
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        val systemInstruction = """
            You are a professional motion designer and video scriptwriter.
            Return ONLY valid JSON with a top-level "segments" array:
            {
              "segments": [
                {
                  "text": "Concise voiceover line.",
                  "visual_prompt": "3-5 visual keywords",
                  "svgContent": "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 1920 1080'>...</svg>",
                  "transition": "fade",
                  "textTemplate": "default",
                  "textAnimation": "pop_in",
                  "videoEffect": "none"
                }
              ]
            }
        """.trimIndent()

        val chatBody = JSONObject().apply {
            put("model", model)
            put(
                "messages",
                JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", systemInstruction)
                    })
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", prompt)
                    })
                }
            )
            put("stream", false)
            put("format", "json")
        }

        val chatRequest = Request.Builder()
            .url("$baseUrl/api/chat")
            .post(chatBody.toString().toRequestBody(jsonMediaType))
            .apply {
                if (ollamaConfig.apiKey.isNotBlank()) {
                    header("Authorization", "Bearer ${ollamaConfig.apiKey.trim()}")
                }
            }
            .build()

        var rawModelText: String? = null
        var shouldTryGenerateEndpoint = false

        ollamaInferenceClient.newCall(chatRequest).execute().use { resp ->
            if (resp.code == 404) {
                shouldTryGenerateEndpoint = true
            } else if (!resp.isSuccessful) {
                throw IllegalStateException("Ollama /api/chat returned HTTP ${resp.code}")
            } else {
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                rawModelText = json.optJSONObject("message")?.optString("content")
                    ?: json.optString("response")
            }
        }

        if (shouldTryGenerateEndpoint) {
            val genBody = JSONObject().apply {
                put("model", model)
                put("prompt", "$systemInstruction\n\n$prompt")
                put("stream", false)
                put("format", "json")
            }
            val genRequest = Request.Builder()
                .url("$baseUrl/api/generate")
                .post(genBody.toString().toRequestBody(jsonMediaType))
                .apply {
                    if (ollamaConfig.apiKey.isNotBlank()) {
                        header("Authorization", "Bearer ${ollamaConfig.apiKey.trim()}")
                    }
                }
                .build()

            ollamaInferenceClient.newCall(genRequest).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Ollama /api/generate returned HTTP ${resp.code}")
                }
                val bodyStr = resp.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                rawModelText = json.optString("response")
            }
        }

        val content = rawModelText?.trim().orEmpty()
        if (content.isBlank()) {
            throw IllegalStateException("Ollama returned an empty response.")
        }

        val segmentsJson = extractSegmentsArrayFromText(content)
        if (segmentsJson.length() == 0) {
            throw IllegalStateException("Ollama returned zero video segments.")
        }

        parseSegmentsJsonArray(
            segmentsJson = segmentsJson,
            topic = config.topic,
            providerUsed = AiConnectionBadge.LOCAL_CONNECTED,
            statusNote = "Local Ollama ($model)",
            detectedModels = detectedModels
        )
    }

    private fun extractSegmentsArrayFromText(raw: String): JSONArray {
        val cleaned = raw
            .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
            .replace("```", "")
            .trim()

        val firstBrace = cleaned.indexOf('{')
        val firstBracket = cleaned.indexOf('[')

        if (firstBrace >= 0 && (firstBracket < 0 || firstBrace < firstBracket)) {
            val lastBrace = cleaned.lastIndexOf('}')
            val jsonSlice = if (lastBrace > firstBrace) cleaned.substring(firstBrace, lastBrace + 1) else cleaned
            val obj = JSONObject(jsonSlice)
            obj.optJSONArray("segments")?.let { return it }
            obj.optJSONArray("scenes")?.let { return it }
            throw IllegalStateException("JSON object missing 'segments' array.")
        }

        if (firstBracket >= 0) {
            val lastBracket = cleaned.lastIndexOf(']')
            val arrSlice = if (lastBracket > firstBracket) cleaned.substring(firstBracket, lastBracket + 1) else cleaned
            return JSONArray(arrSlice)
        }

        throw IllegalStateException("Could not locate JSON in Ollama response.")
    }

    private fun parseSegmentsJsonArray(
        segmentsJson: JSONArray,
        topic: String,
        providerUsed: AiConnectionBadge,
        statusNote: String,
        detectedModels: List<String>
    ): GeneratedVideoPlan {
        val segments = mutableListOf<ScriptSegment>()
        val frames = mutableListOf<StoryboardFrame>()

        for (i in 0 until segmentsJson.length()) {
            val obj = segmentsJson.getJSONObject(i)
            val text = obj.optString("text").trim()
                .ifBlank { obj.optString("narration").trim() }
                .ifBlank { "Exploring $topic — Scene ${i + 1}." }
            val visualPrompt = obj.optString("visual_prompt").trim()
                .ifBlank { obj.optString("visualPrompt").trim() }
                .ifBlank { topic.ifBlank { "Motion Graphic" } }
            val rawSvg = obj.optString("svgContent").trim()
            val svgContent = if (rawSvg.contains("<svg")) {
                rawSvg
            } else {
                buildFallbackSvg(text.ifBlank { topic }, i)
            }
            val transition = obj.optString("transition", "fade")
            val textTemplate = TextTemplate.fromId(obj.optString("textTemplate"))
            val textAnimation = TextAnimation.fromId(obj.optString("textAnimation"))
            val videoEffect = VideoEffect.fromId(obj.optString("videoEffect"))

            val segment = ScriptSegment(
                text = text,
                visualPrompt = visualPrompt,
                transition = transition,
                textTemplate = textTemplate,
                textAnimation = textAnimation,
                videoEffect = videoEffect,
                svgContent = svgContent,
                durationSec = 5f
            )
            segments.add(segment)

            frames.add(
                StoryboardFrame(
                    sceneNumber = i + 1,
                    beatTitle = "Scene ${i + 1}: $visualPrompt",
                    durationSec = 5f,
                    cameraShot = if (i % 2 == 0) "Medium Action Shot" else "Wide Establishing Shot",
                    characterOrSubjectAction = visualPrompt,
                    backgroundSetting = "Dynamic animated SVG motion graphics",
                    motionNotes = "Parallax pan, zoom, and ${videoEffect.id} grading",
                    narrationLine = text,
                    svgContent = svgContent,
                    videoEffect = videoEffect,
                    textTemplate = textTemplate,
                    textAnimation = textAnimation
                )
            )
        }

        return GeneratedVideoPlan(
            segments = segments,
            storyboardFrames = frames,
            providerUsed = providerUsed,
            statusNote = statusNote,
            detectedModels = detectedModels
        )
    }

    private fun buildOfflineFallbackPlan(config: AppConfig, reason: String): GeneratedVideoPlan {
        val topic = config.topic.trim().ifBlank { "Creative Vision" }
        val lines: List<String> = if (config.customScript.isNotBlank()) {
            config.customScript
                .split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf(config.customScript.trim()) }
        } else if (config.knowledgeBase.isNotBlank()) {
            val kbLines = config.knowledgeBase
                .split(Regex("(?<=[.!?\\n])\\s+"))
                .map { it.trim() }
                .filter { it.length > 15 }
                .take(4)
            kbLines.ifEmpty {
                defaultOfflineBeats(topic)
            }
        } else {
            defaultOfflineBeats(topic)
        }

        val segments = lines.mapIndexed { idx, line ->
            val template = when (idx % 3) {
                1 -> TextTemplate.BOX_HIGHLIGHT
                2 -> TextTemplate.NEON
                else -> TextTemplate.DEFAULT
            }
            val effect = if (idx == lines.lastIndex) VideoEffect.CYBERPUNK else VideoEffect.NONE
            ScriptSegment(
                text = line,
                visualPrompt = "$topic scene ${idx + 1}",
                transition = "fade",
                textTemplate = template,
                textAnimation = TextAnimation.POP_IN,
                videoEffect = effect,
                svgContent = buildFallbackSvg(topic, idx),
                durationSec = 5f
            )
        }

        val frames = segments.mapIndexed { idx, seg ->
            StoryboardFrame(
                sceneNumber = idx + 1,
                beatTitle = "Scene ${idx + 1}: ${seg.visualPrompt}",
                durationSec = 5f,
                cameraShot = if (idx % 2 == 0) "Medium Action Shot" else "Wide Establishing Shot",
                characterOrSubjectAction = seg.visualPrompt,
                backgroundSetting = "Offline vector motion graphics",
                motionNotes = "Parallax pan, zoom, and ${seg.videoEffect.id} grading",
                narrationLine = seg.text,
                svgContent = seg.svgContent,
                videoEffect = seg.videoEffect,
                textTemplate = seg.textTemplate,
                textAnimation = seg.textAnimation
            )
        }

        return GeneratedVideoPlan(
            segments = segments,
            storyboardFrames = frames,
            providerUsed = AiConnectionBadge.OFFLINE_FALLBACK,
            statusNote = "Offline / Fallback ($reason)"
        )
    }

    private fun defaultOfflineBeats(topic: String): List<String> = listOf(
        "Welcome to an exploration of $topic. Let's dive into what makes it truly transformative.",
        "Examining the core dynamics of $topic, we uncover essential insights and breakthroughs.",
        "Combining smart execution with clear design unlocks the full potential of $topic.",
        "Looking ahead, the future of $topic promises extraordinary impact and innovation."
    )

    private fun buildScriptPrompt(config: AppConfig, videoStyle: VideoStyle): String {
        val knowledgeSection = if (config.knowledgeBase.isNotBlank()) {
            """
            Use this KNOWLEDGE BASE for content accuracy:
            ${config.knowledgeBase.take(8000)}
            """.trimIndent()
        } else {
            ""
        }

        return if (config.customScript.isNotBlank()) {
            """
            Analyze the following custom script provided by the user and break it down into professional video scenes and motion graphics segments. Keep the user's exact lines/meaning.
            Script: "${config.customScript}"
            """.trimIndent()
        } else {
            """
            Act as a PROFESSIONAL MOTION DESIGNER and Video Scriptwriter.
            Create a video script specifically about the user's topic: "${config.topic}".
            Target duration: ${config.duration}.
            Tone: ${config.styleInstruction}.
            Editing Style: ${videoStyle.promptDescription}

            $knowledgeSection

            Break it down into 4 to 6 cohesive scenes based strictly on "${config.topic}". For each segment:
            1. Write the concise voiceover "text" covering "${config.topic}".
            2. Choose a short "visual_prompt" (3-5 keywords for stock photo / visual search).
            3. Provide a complete, valid SVG string in "svgContent" with viewBox="0 0 1920 1080". Include distinct semantic groups:
               - <g id="background"> (deep rich gradient rects and ambient glow circles)
               - <g id="midground"> (geometric shapes, abstract grid lines, or atmospheric elements)
               - <g id="hero_subject"> (a central iconic illustration, shapes, or UI card representing "${config.topic}")
               - <g id="floating_accents"> (sparkles, floating circles, or data dots)
               Use vibrant colors, linear/radial gradients, and clean SVG attributes without external CSS dependencies.
            4. Choose "transition" ('cut' or 'fade'), "textTemplate", "textAnimation", and "videoEffect".
            """.trimIndent()
        }
    }

    private fun normalizeBaseUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return null
        return trimmed
    }

    private fun parseOllamaTags(body: String): List<String> {
        return try {
            val json = JSONObject(body)
            val arr = json.optJSONArray("models") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val name = arr.optJSONObject(i)?.optString("name")?.trim()
                    if (!name.isNullOrEmpty()) add(name)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing /api/tags response", e)
            emptyList()
        }
    }

    private fun resolveModelName(configured: String, available: List<String>): String {
        val trimmed = configured.trim()
        if (available.isEmpty()) return trimmed.ifBlank { OllamaConfig.DEFAULT_MODEL }
        if (trimmed.isNotBlank() && available.any { it == trimmed || it.startsWith("$trimmed:") }) {
            return available.first { it == trimmed || it.startsWith("$trimmed:") }
        }
        return trimmed.ifBlank { available.first() }
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun generateTtsPcm(text: String, voiceName: String): ByteArray {
        try {
            val ttsModel = Firebase.ai.generativeModel(
                modelName = "gemini-3.1-flash-tts-preview",
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(Voice(voiceName))
                }
            )
            val response = withTimeout(30_000L) {
                ttsModel.generateContent(text)
            }
            val candidate = response.candidates.firstOrNull()
            val audioPart = candidate?.content?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()
            val bytes = audioPart?.inlineData
            if (bytes == null || bytes.isEmpty()) {
                throw IllegalStateException("Gemini TTS returned empty audio payload.")
            }
            return bytes
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini TTS failed for voice=$voiceName", e)
            throw e
        }
    }

    companion object {
        fun buildFallbackSvg(topicOrText: String, index: Int): String {
            val palettes = listOf(
                Triple("#1E1B4B", "#312E81", "#4F46E5"),
                Triple("#0F172A", "#1E293B", "#0EA5E9"),
                Triple("#3B0764", "#581C87", "#9333EA"),
                Triple("#022C22", "#064E3B", "#10B981")
            )
            val (c1, c2, c3) = palettes[index % palettes.size]
            val safeTitle = topicOrText
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .let { if (it.length > 30) it.take(27) + "..." else it }

            return """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1920 1080" width="1920" height="1080">
                  <defs>
                    <linearGradient id="bg$index" x1="0%" y1="0%" x2="100%" y2="100%">
                      <stop offset="0%" stop-color="$c1"/>
                      <stop offset="100%" stop-color="$c2"/>
                    </linearGradient>
                  </defs>
                  <g id="background">
                    <rect width="1920" height="1080" fill="url(#bg$index)"/>
                    <circle cx="960" cy="540" r="520" fill="$c3" opacity="0.22"/>
                  </g>
                  <g id="midground">
                    <circle cx="320" cy="300" r="150" fill="none" stroke="$c3" stroke-width="4" opacity="0.4"/>
                    <circle cx="1600" cy="780" r="210" fill="none" stroke="$c3" stroke-width="3" opacity="0.3"/>
                  </g>
                  <g id="hero_subject">
                    <rect x="460" y="300" width="1000" height="460" rx="32" fill="$c2" stroke="$c3" stroke-width="5" opacity="0.92"/>
                    <text x="960" y="510" font-family="sans-serif" font-size="52" font-weight="bold" fill="#FFFFFF" text-anchor="middle">$safeTitle</text>
                    <text x="960" y="590" font-family="sans-serif" font-size="28" fill="#CBD5E1" text-anchor="middle">Scene ${index + 1} • Motion Graphics</text>
                  </g>
                  <g id="floating_accents">
                    <circle cx="440" cy="210" r="14" fill="$c3"/>
                    <circle cx="1480" cy="250" r="18" fill="#38BDF8"/>
                    <circle cx="280" cy="840" r="10" fill="#F43F5E"/>
                    <circle cx="1650" cy="840" r="15" fill="#A855F7"/>
                  </g>
                </svg>
            """.trimIndent()
        }
    }
}
