package com.aistudio.vidwizard.abcxyz.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aistudio.vidwizard.abcxyz.ai.GeminiVideoService
import com.aistudio.vidwizard.abcxyz.media.PexelsRepository
import com.aistudio.vidwizard.abcxyz.model.AiConnectionBadge
import com.aistudio.vidwizard.abcxyz.model.AiConnectionStatus
import com.aistudio.vidwizard.abcxyz.model.AiProviderMode
import com.aistudio.vidwizard.abcxyz.model.AppConfig
import com.aistudio.vidwizard.abcxyz.model.AppPhase
import com.aistudio.vidwizard.abcxyz.model.LogEntry
import com.aistudio.vidwizard.abcxyz.model.LogType
import com.aistudio.vidwizard.abcxyz.model.OllamaConfig
import com.aistudio.vidwizard.abcxyz.model.ScriptSegment
import com.aistudio.vidwizard.abcxyz.model.StoryboardFrame
import com.aistudio.vidwizard.abcxyz.model.TextAnimation
import com.aistudio.vidwizard.abcxyz.model.TextTemplate
import com.aistudio.vidwizard.abcxyz.model.VideoEffect
import com.aistudio.vidwizard.abcxyz.model.VideoStyle
import com.aistudio.vidwizard.abcxyz.model.VoiceOption
import com.aistudio.vidwizard.abcxyz.video.VideoRendererEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val TAG = "VidWizardViewModel"
private const val OLLAMA_PREFS = "vidwizard_ollama_prefs"
private const val KEY_AI_MODE = "ai_mode"
private const val KEY_BASE_URL = "ollama_base_url"
private const val KEY_API_KEY = "ollama_api_key"
private const val KEY_MODEL_NAME = "ollama_model_name"

data class VidWizardUiState(
    val phase: AppPhase = AppPhase.INPUT,
    val config: AppConfig = AppConfig(),
    val ollamaConfig: OllamaConfig = OllamaConfig(),
    val connectionStatus: AiConnectionStatus = AiConnectionStatus(),
    val isTestingOllama: Boolean = false,
    val videoStyle: VideoStyle = VideoStyle.PROFESSIONAL,
    val segments: List<ScriptSegment> = emptyList(),
    val storyboardFrames: List<StoryboardFrame> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val progress: Int = 0,
    val previewFrame: Bitmap? = null,
    val finalVideoPath: String? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val refreshingSegmentIds: Set<String> = emptySet(),
    val regeneratingStoryboard: Boolean = false,
    val recordingSegmentId: String? = null,
    val mediaModalSegmentId: String? = null,
    val mediaSearchQuery: String = "",
    val mediaSearchResults: List<String> = emptyList(),
    val isSearchingMedia: Boolean = false
)

class VidWizardViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(OLLAMA_PREFS, Context.MODE_PRIVATE)
    private val geminiService = GeminiVideoService()
    private val pexelsRepository = PexelsRepository()
    private val rendererEngine = VideoRendererEngine(application.applicationContext, geminiService)

    private val _uiState = MutableStateFlow(
        VidWizardUiState(ollamaConfig = loadOllamaConfig())
    )
    val uiState: StateFlow<VidWizardUiState> = _uiState.asStateFlow()

    private var previewTts: TextToSpeech? = null
    private var previewTtsReady = false
    private var mediaRecorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null

    init {
        previewTts = TextToSpeech(application.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                previewTts?.language = Locale.US
                previewTtsReady = true
            }
        }
        testOllamaConnection(silent = true)
    }

    override fun onCleared() {
        super.onCleared()
        previewTts?.shutdown()
        stopRecorderSafely()
    }

    private fun loadOllamaConfig(): OllamaConfig {
        return OllamaConfig(
            mode = AiProviderMode.fromId(prefs.getString(KEY_AI_MODE, AiProviderMode.AUTO.id)),
            baseUrl = prefs.getString(KEY_BASE_URL, OllamaConfig.DEFAULT_BASE_URL)
                ?.takeIf { it.isNotBlank() } ?: OllamaConfig.DEFAULT_BASE_URL,
            apiKey = prefs.getString(KEY_API_KEY, "").orEmpty(),
            modelName = prefs.getString(KEY_MODEL_NAME, OllamaConfig.DEFAULT_MODEL)
                ?.takeIf { it.isNotBlank() } ?: OllamaConfig.DEFAULT_MODEL
        )
    }

    private fun persistOllamaConfig(cfg: OllamaConfig) {
        prefs.edit()
            .putString(KEY_AI_MODE, cfg.mode.id)
            .putString(KEY_BASE_URL, cfg.baseUrl)
            .putString(KEY_API_KEY, cfg.apiKey)
            .putString(KEY_MODEL_NAME, cfg.modelName)
            .apply()
    }

    fun updateAiMode(mode: AiProviderMode) {
        _uiState.update { state ->
            val updated = state.ollamaConfig.copy(mode = mode)
            persistOllamaConfig(updated)
            state.copy(ollamaConfig = updated)
        }
        testOllamaConnection(silent = true)
    }

    fun updateOllamaBaseUrl(url: String) {
        _uiState.update { state ->
            val updated = state.ollamaConfig.copy(baseUrl = url)
            persistOllamaConfig(updated)
            state.copy(ollamaConfig = updated)
        }
    }

    fun updateOllamaApiKey(apiKey: String) {
        _uiState.update { state ->
            val updated = state.ollamaConfig.copy(apiKey = apiKey)
            persistOllamaConfig(updated)
            state.copy(ollamaConfig = updated)
        }
    }

    fun updateOllamaModelName(modelName: String) {
        _uiState.update { state ->
            val updated = state.ollamaConfig.copy(modelName = modelName)
            persistOllamaConfig(updated)
            state.copy(ollamaConfig = updated)
        }
    }

    fun testOllamaConnection(silent: Boolean = false) {
        val cfg = _uiState.value.ollamaConfig
        viewModelScope.launch {
            if (cfg.mode == AiProviderMode.CLOUD) {
                val online = hasInternetConnection()
                _uiState.update {
                    it.copy(
                        isTestingOllama = false,
                        connectionStatus = if (online) {
                            AiConnectionStatus(
                                badge = AiConnectionBadge.CLOUD_AI,
                                label = "Cloud AI (Gemini)",
                                detail = "Cloud mode active"
                            )
                        } else {
                            AiConnectionStatus(
                                badge = AiConnectionBadge.OFFLINE_FALLBACK,
                                label = "Offline / Fallback",
                                detail = "No internet connection"
                            )
                        }
                    )
                }
                if (!silent) {
                    _uiState.update {
                        it.copy(
                            infoMessage = if (online) {
                                "Cloud AI (Gemini) mode ready."
                            } else {
                                "Device appears offline; offline fallback will be used."
                            }
                        )
                    }
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isTestingOllama = true,
                    connectionStatus = it.connectionStatus.copy(
                        badge = AiConnectionBadge.CHECKING,
                        label = "Checking Ollama..."
                    )
                )
            }

            val probe = geminiService.probeOllama(cfg.baseUrl, cfg.apiKey)
            val online = hasInternetConnection()

            if (probe.reachable) {
                val fetchedModels = probe.models
                val activeModel = if (fetchedModels.isNotEmpty() &&
                    fetchedModels.none { it == cfg.modelName || it.startsWith("${cfg.modelName}:") }
                ) {
                    fetchedModels.first()
                } else {
                    cfg.modelName
                }

                val updatedCfg = cfg.copy(modelName = activeModel)
                if (updatedCfg != cfg) persistOllamaConfig(updatedCfg)

                _uiState.update {
                    it.copy(
                        ollamaConfig = updatedCfg,
                        isTestingOllama = false,
                        connectionStatus = AiConnectionStatus(
                            badge = AiConnectionBadge.LOCAL_CONNECTED,
                            label = "Local Ollama Connected",
                            detail = if (fetchedModels.isNotEmpty()) {
                                "${fetchedModels.size} model(s) • $activeModel"
                            } else {
                                "Connected • $activeModel"
                            },
                            availableModels = fetchedModels
                        ),
                        infoMessage = if (!silent) {
                            "Connected to Ollama (${fetchedModels.size} model(s) found)."
                        } else it.infoMessage
                    )
                }
            } else {
                val fallbackBadge = when {
                    cfg.mode == AiProviderMode.AUTO && online -> AiConnectionBadge.CLOUD_AI
                    else -> AiConnectionBadge.OFFLINE_FALLBACK
                }
                val fallbackLabel = when (fallbackBadge) {
                    AiConnectionBadge.CLOUD_AI -> "Cloud AI (Gemini)"
                    else -> "Offline / Fallback"
                }
                val detail = probe.error ?: "Ollama unreachable"
                _uiState.update {
                    it.copy(
                        isTestingOllama = false,
                        connectionStatus = AiConnectionStatus(
                            badge = fallbackBadge,
                            label = fallbackLabel,
                            detail = detail,
                            availableModels = emptyList()
                        ),
                        infoMessage = if (!silent) {
                            "Ollama unreachable ($detail). Using $fallbackLabel."
                        } else it.infoMessage
                    )
                }
            }
        }
    }

    private fun hasInternetConnection(): Boolean {
        return try {
            val cm = getApplication<Application>()
                .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    private fun addLog(message: String, type: LogType = LogType.INFO) {
        _uiState.update { state ->
            state.copy(logs = state.logs + LogEntry(System.currentTimeMillis(), message, type))
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun updateTopic(topic: String) {
        _uiState.update { it.copy(config = it.config.copy(topic = topic), errorMessage = null) }
    }

    fun updateKnowledgeBase(text: String) {
        _uiState.update { it.copy(config = it.config.copy(knowledgeBase = text)) }
    }

    fun updateVideoStyle(style: VideoStyle) {
        _uiState.update { it.copy(videoStyle = style) }
    }

    fun updateDuration(duration: String) {
        _uiState.update { it.copy(config = it.config.copy(duration = duration)) }
    }

    fun updateVoice(voice: VoiceOption) {
        _uiState.update { it.copy(config = it.config.copy(baseVoice = voice)) }
    }

    fun updateStyleInstruction(instruction: String) {
        _uiState.update { it.copy(config = it.config.copy(styleInstruction = instruction)) }
    }

    fun updateBgmVolume(volume: Float) {
        _uiState.update { it.copy(config = it.config.copy(bgmVolume = volume.coerceIn(0f, 0.5f))) }
    }

    fun previewVoice(voice: VoiceOption) {
        val phrase = "Hello, this is a preview of voice ${voice.voiceName}. Let's create an amazing video."
        if (previewTtsReady) {
            previewTts?.setPitch(
                when (voice) {
                    VoiceOption.KORE -> 1.12f
                    VoiceOption.DESPINA -> 1.05f
                    VoiceOption.ZEPHYR -> 1.0f
                    VoiceOption.IAPETUS -> 0.88f
                    VoiceOption.CHARON -> 0.82f
                }
            )
            previewTts?.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "voice_preview")
        }
        _uiState.update { it.copy(infoMessage = "Playing preview for ${voice.voiceName}") }
    }

    fun importKnowledgeBaseDocument(uri: Uri) {
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            val fileName = resolveFileName(uri) ?: "document"
            val supportedExtensions = listOf(".txt", ".md", ".json", ".csv")
            if (supportedExtensions.none { fileName.lowercase().endsWith(it) }) {
                _uiState.update {
                    it.copy(errorMessage = "Please select a .txt, .md, .json, or .csv file.")
                }
                return@launch
            }
            try {
                val content = withContext(Dispatchers.IO) {
                    ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.orEmpty()
                if (content.isNotBlank()) {
                    _uiState.update { state ->
                        val existing = state.config.knowledgeBase
                        val merged = if (existing.isBlank()) content else "$existing\n\n$content"
                        state.copy(
                            config = state.config.copy(knowledgeBase = merged),
                            infoMessage = "Loaded content from $fileName"
                        )
                    }
                    addLog("Loaded content from $fileName", LogType.SUCCESS)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed reading document", e)
                _uiState.update { it.copy(errorMessage = "Could not read $fileName: ${e.localizedMessage}") }
            }
        }
    }

    fun startScriptGeneration() {
        val current = _uiState.value
        if (current.config.topic.isBlank() && current.config.customScript.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a video topic first.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = AppPhase.GENERATING_SCRIPT,
                    logs = emptyList(),
                    errorMessage = null
                )
            }
            addLog("Initializing AI Script Generation & 2D Storyboard...", LogType.INFO)

            try {
                val plan = geminiService.generateScriptAndStoryboard(
                    config = current.config,
                    videoStyle = current.videoStyle,
                    ollamaConfig = current.ollamaConfig,
                    onLog = { msg, type -> addLog(msg, type) }
                )
                addLog(
                    "2D Storyboard plan ready via ${plan.statusNote} (${plan.segments.size} scenes).",
                    LogType.SUCCESS
                )
                _uiState.update { state ->
                    state.copy(
                        segments = plan.segments,
                        storyboardFrames = plan.storyboardFrames,
                        phase = AppPhase.STORYBOARD,
                        connectionStatus = AiConnectionStatus(
                            badge = plan.providerUsed,
                            label = when (plan.providerUsed) {
                                AiConnectionBadge.LOCAL_CONNECTED -> "Local Ollama Connected"
                                AiConnectionBadge.CLOUD_AI -> "Cloud AI (Gemini)"
                                AiConnectionBadge.OFFLINE_FALLBACK -> "Offline / Fallback"
                                AiConnectionBadge.CHECKING -> "Checking Ollama..."
                            },
                            detail = plan.statusNote,
                            availableModels = plan.detectedModels.ifEmpty {
                                state.connectionStatus.availableModels
                            }
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Script generation timed out", e)
                addLog("Generation timed out after 60 seconds. Please try again.", LogType.ERROR)
                _uiState.update {
                    it.copy(
                        phase = AppPhase.INPUT,
                        errorMessage = "Generation timed out after 60 seconds. Please try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Script generation failed", e)
                val msg = e.localizedMessage ?: "Failed to generate script and storyboard."
                addLog("Error generating script: $msg", LogType.ERROR)
                _uiState.update {
                    it.copy(
                        phase = AppPhase.INPUT,
                        errorMessage = msg
                    )
                }
            }
        }
    }

    fun regenerateStoryboard(frameId: String) {
        val current = _uiState.value
        if (current.regeneratingStoryboard) return

        viewModelScope.launch {
            _uiState.update { it.copy(regeneratingStoryboard = true, errorMessage = null) }
            addLog("Regenerating storyboard frame ($frameId)...", LogType.INFO)
            try {
                val plan = geminiService.generateScriptAndStoryboard(
                    config = current.config,
                    videoStyle = current.videoStyle,
                    ollamaConfig = current.ollamaConfig,
                    onLog = { msg, type -> addLog(msg, type) }
                )
                addLog("Storyboard regenerated via ${plan.statusNote}.", LogType.SUCCESS)
                _uiState.update {
                    it.copy(
                        segments = plan.segments,
                        storyboardFrames = plan.storyboardFrames,
                        regeneratingStoryboard = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to regenerate storyboard", e)
                _uiState.update {
                    it.copy(
                        regeneratingStoryboard = false,
                        errorMessage = e.localizedMessage ?: "Failed to regenerate frame."
                    )
                }
            }
        }
    }

    fun updateStoryboardFrame(
        frameId: String,
        beatTitle: String? = null,
        cameraShot: String? = null,
        durationSec: Float? = null,
        subjectAction: String? = null,
        motionNotes: String? = null,
        narrationLine: String? = null
    ) {
        _uiState.update { state ->
            val updatedFrames = state.storyboardFrames.map { frame ->
                if (frame.id == frameId) {
                    frame.copy(
                        beatTitle = beatTitle ?: frame.beatTitle,
                        cameraShot = cameraShot ?: frame.cameraShot,
                        durationSec = durationSec ?: frame.durationSec,
                        characterOrSubjectAction = subjectAction ?: frame.characterOrSubjectAction,
                        motionNotes = motionNotes ?: frame.motionNotes,
                        narrationLine = narrationLine ?: frame.narrationLine
                    )
                } else frame
            }
            val updatedSegments = state.segments.mapIndexed { idx, seg ->
                val matchingFrame = updatedFrames.getOrNull(idx)
                if (matchingFrame != null) {
                    seg.copy(
                        text = matchingFrame.narrationLine,
                        svgContent = matchingFrame.svgContent,
                        durationSec = matchingFrame.durationSec
                    )
                } else seg
            }
            state.copy(storyboardFrames = updatedFrames, segments = updatedSegments)
        }
    }

    fun approveStoryboard() {
        _uiState.update { it.copy(phase = AppPhase.EDITOR, errorMessage = null) }
    }

    fun updateSegmentText(id: String, text: String) {
        updateSegment(id) { it.copy(text = text) }
    }

    fun updateSegmentVisualPrompt(id: String, prompt: String) {
        updateSegment(id) { it.copy(visualPrompt = prompt) }
    }

    fun updateSegmentTemplate(id: String, template: TextTemplate) {
        updateSegment(id) { it.copy(textTemplate = template) }
    }

    fun updateSegmentFontSize(id: String, percent: Int) {
        updateSegment(id) { it.copy(fontSizePercent = percent) }
    }

    fun updateSegmentAnimation(id: String, animation: TextAnimation) {
        updateSegment(id) { it.copy(textAnimation = animation) }
    }

    fun updateSegmentEffect(id: String, effect: VideoEffect) {
        updateSegment(id) { it.copy(videoEffect = effect) }
    }

    private fun updateSegment(id: String, transform: (ScriptSegment) -> ScriptSegment) {
        _uiState.update { state ->
            state.copy(segments = state.segments.map { if (it.id == id) transform(it) else it })
        }
    }

    fun moveSegment(index: Int, up: Boolean) {
        _uiState.update { state ->
            val list = state.segments.toMutableList()
            val target = if (up) index - 1 else index + 1
            if (index !in list.indices || target !in list.indices) return@update state
            val tmp = list[index]
            list[index] = list[target]
            list[target] = tmp
            state.copy(segments = list)
        }
    }

    fun deleteSegment(id: String) {
        _uiState.update { state ->
            if (state.segments.size <= 1) {
                return@update state.copy(errorMessage = "At least one scene is required.")
            }
            state.copy(segments = state.segments.filterNot { it.id == id })
        }
    }

    fun refreshSegmentImage(id: String, prompt: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(refreshingSegmentIds = it.refreshingSegmentIds + id) }
            try {
                val url = pexelsRepository.fetchSingleImage(prompt)
                updateSegment(id) { it.copy(imageUrl = url) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed refreshing image", e)
                _uiState.update { it.copy(errorMessage = "Failed to refresh visual.") }
            } finally {
                _uiState.update { it.copy(refreshingSegmentIds = it.refreshingSegmentIds - id) }
            }
        }
    }

    // --- Media Modal ---
    fun openMediaModal(segmentId: String, initialQuery: String) {
        _uiState.update {
            it.copy(
                mediaModalSegmentId = segmentId,
                mediaSearchQuery = initialQuery,
                mediaSearchResults = emptyList()
            )
        }
        searchMedia(initialQuery)
    }

    fun closeMediaModal() {
        _uiState.update {
            it.copy(
                mediaModalSegmentId = null,
                mediaSearchResults = emptyList(),
                isSearchingMedia = false
            )
        }
    }

    fun updateMediaSearchQuery(query: String) {
        _uiState.update { it.copy(mediaSearchQuery = query) }
    }

    fun searchMedia(query: String = _uiState.value.mediaSearchQuery) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingMedia = true) }
            val results = pexelsRepository.searchImages(query)
            _uiState.update { it.copy(mediaSearchResults = results, isSearchingMedia = false) }
        }
    }

    fun selectMediaForActiveSegment(uriOrUrl: String) {
        val targetId = _uiState.value.mediaModalSegmentId ?: return
        updateSegment(targetId) { it.copy(imageUrl = uriOrUrl) }
        closeMediaModal()
    }

    // --- Audio Recording & Upload ---
    fun startRecordingForSegment(segmentId: String) {
        stopRecorderSafely()
        val ctx = getApplication<Application>().applicationContext
        val recDir = File(ctx.cacheDir, "recordings").apply { mkdirs() }
        val recFile = File(recDir, "voice_${segmentId}_${System.currentTimeMillis()}.m4a")
        try {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(ctx)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(recFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            activeRecordingFile = recFile
            _uiState.update { it.copy(recordingSegmentId = segmentId) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start audio recording", e)
            recFile.delete()
            _uiState.update { it.copy(errorMessage = "Could not start microphone recording: ${e.localizedMessage}") }
        }
    }

    fun stopRecordingForSegment() {
        val segmentId = _uiState.value.recordingSegmentId ?: return
        val file = activeRecordingFile
        stopRecorderSafely()
        _uiState.update { it.copy(recordingSegmentId = null) }
        if (file != null && file.exists() && file.length() > 0) {
            val uriString = Uri.fromFile(file).toString()
            updateSegment(segmentId) {
                it.copy(customAudioUri = uriString, customAudioLabel = "Recorded Voiceover")
            }
        }
    }

    private fun stopRecorderSafely() {
        try {
            mediaRecorder?.stop()
        } catch (_: Exception) {
        } finally {
            try {
                mediaRecorder?.release()
            } catch (_: Exception) {
            }
            mediaRecorder = null
        }
    }

    fun setCustomAudioUri(segmentId: String, uri: Uri) {
        val name = resolveFileName(uri) ?: "Custom Audio"
        updateSegment(segmentId) {
            it.copy(customAudioUri = uri.toString(), customAudioLabel = name)
        }
    }

    fun clearCustomAudio(segmentId: String) {
        updateSegment(segmentId) {
            it.copy(customAudioUri = null, customAudioLabel = null)
        }
    }

    // --- Phase 5: Video Compilation ---
    fun startCompilation() {
        val current = _uiState.value
        if (current.segments.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = AppPhase.COMPILING,
                    progress = 0,
                    previewFrame = null,
                    finalVideoPath = null,
                    errorMessage = null
                )
            }
            addLog("Starting Phase 2: Asset Production & MP4 Compilation", LogType.INFO)

            try {
                val result = rendererEngine.compileVideo(
                    segments = current.segments,
                    voiceName = current.config.baseVoice.voiceName,
                    bgmVolume = current.config.bgmVolume,
                    onLog = { msg, type -> addLog(msg, type) },
                    onProgress = { pct -> _uiState.update { it.copy(progress = pct) } },
                    onPreviewFrame = { bmp -> _uiState.update { it.copy(previewFrame = bmp) } }
                )

                _uiState.update {
                    it.copy(
                        segments = result.updatedSegments,
                        finalVideoPath = result.outputFile.absolutePath,
                        progress = 100,
                        phase = AppPhase.FINISHED
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Compilation failed", e)
                val msg = e.localizedMessage ?: "Video compilation failed."
                addLog("Compilation failed: $msg", LogType.ERROR)
                _uiState.update {
                    it.copy(
                        phase = AppPhase.EDITOR,
                        errorMessage = msg
                    )
                }
            }
        }
    }

    fun saveFinalVideoToUri(destUri: Uri) {
        val srcPath = _uiState.value.finalVideoPath ?: return
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            try {
                withContext(Dispatchers.IO) {
                    val srcFile = File(srcPath)
                    ctx.contentResolver.openOutputStream(destUri)?.use { out ->
                        srcFile.inputStream().use { input -> input.copyTo(out) }
                    } ?: error("Cannot open destination file.")
                }
                _uiState.update { it.copy(infoMessage = "Video saved successfully!") }
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving video", e)
                _uiState.update { it.copy(errorMessage = "Could not save video: ${e.localizedMessage}") }
            }
        }
    }

    fun resetForNewVideo() {
        _uiState.update {
            it.copy(
                phase = AppPhase.INPUT,
                logs = emptyList(),
                progress = 0,
                previewFrame = null,
                finalVideoPath = null,
                segments = emptyList(),
                storyboardFrames = emptyList(),
                errorMessage = null
            )
        }
    }

    fun navigateBack() {
        _uiState.update { state ->
            when (state.phase) {
                AppPhase.STORYBOARD -> state.copy(phase = AppPhase.INPUT)
                AppPhase.EDITOR -> state.copy(phase = AppPhase.STORYBOARD)
                AppPhase.FINISHED -> state.copy(phase = AppPhase.EDITOR)
                else -> state
            }
        }
    }

    private fun resolveFileName(uri: Uri): String? {
        val ctx = getApplication<Application>().applicationContext
        if (uri.scheme == "content") {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        }
        return uri.lastPathSegment
    }
}
