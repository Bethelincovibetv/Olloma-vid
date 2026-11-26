package com.aistudio.vidwizard.abcxyz.model

import java.util.UUID

enum class VoiceOption(val voiceName: String) {
    KORE("Kore"),
    DESPINA("Despina"),
    IAPETUS("Iapetus"),
    ZEPHYR("Zephyr"),
    CHARON("Charon")
}

enum class TextTemplate(val id: String, val label: String) {
    DEFAULT("default", "Default"),
    MINIMAL("minimal", "Minimal"),
    BOX_HIGHLIGHT("box_highlight", "Box Highlight"),
    NEON("neon", "Neon Glow"),
    CINEMATIC("cinematic", "Cinematic"),
    WORD_POP("word_pop", "Viral Word Pop"),
    INFOGRAPHIC("infographic", "Infographic");

    companion object {
        fun fromId(value: String?): TextTemplate =
            entries.firstOrNull { it.id.equals(value, ignoreCase = true) } ?: DEFAULT
    }
}

enum class TextAnimation(val id: String, val label: String) {
    NONE("none", "None"),
    POP_IN("pop_in", "Pop In"),
    SLIDE_UP("slide_up", "Slide Up"),
    WORD_REVEAL("word_reveal", "Word Reveal"),
    BOUNCE("bounce", "Bounce"),
    KARAOKE("karaoke", "Karaoke"),
    WORD_BY_WORD("word_by_word", "Word by Word (Emoji)");

    companion object {
        fun fromId(value: String?): TextAnimation =
            entries.firstOrNull { it.id.equals(value, ignoreCase = true) } ?: POP_IN
    }
}

enum class VideoEffect(val id: String, val label: String) {
    NONE("none", "Original"),
    VINTAGE("vintage", "Vintage (Sepia)"),
    NOIR("noir", "Noir (B&W)"),
    CYBERPUNK("cyberpunk", "Cyberpunk"),
    DREAMY("dreamy", "Dreamy"),
    DRAMATIC("dramatic", "Dramatic");

    companion object {
        fun fromId(value: String?): VideoEffect =
            entries.firstOrNull { it.id.equals(value, ignoreCase = true) } ?: NONE
    }
}

enum class VideoStyle(val id: String, val label: String, val promptDescription: String) {
    PROFESSIONAL("professional", "Professional / Business", "Clean, corporate, authoritative, trustworthy."),
    ENERGETIC("energetic", "Energetic / Viral", "Fast-paced, high energy, exciting, trendy, lots of cuts."),
    DOCUMENTARY("documentary", "Documentary / Storytelling", "Slow-paced, informative, serious, narrative-driven."),
    MEME("meme", "Meme / Shorts", "Humorous, internet culture, fast cuts, ironic."),
    DRAMATIC("dramatic", "Cinematic / Dramatic", "Emotional, cinematic, high contrast, slow movement.")
}

enum class AppPhase {
    INPUT,
    GENERATING_SCRIPT,
    STORYBOARD,
    EDITOR,
    COMPILING,
    FINISHED
}

enum class LogType {
    INFO,
    SUCCESS,
    ERROR
}

data class LogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val message: String,
    val type: LogType = LogType.INFO
)

data class AppConfig(
    val topic: String = "The Future of Artificial Intelligence and Creativity",
    val customScript: String = "",
    val knowledgeBase: String = "",
    val duration: String = "60 seconds",
    val baseVoice: VoiceOption = VoiceOption.DESPINA,
    val styleInstruction: String = "Inspiring, professional, and engaging.",
    val musicPrompt: String = "Modern ambient electronic music.",
    val bgmVolume: Float = 0.15f
)

data class ScriptSegment(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val visualPrompt: String,
    val transition: String = "fade",
    val textTemplate: TextTemplate = TextTemplate.DEFAULT,
    val textAnimation: TextAnimation = TextAnimation.POP_IN,
    val videoEffect: VideoEffect = VideoEffect.NONE,
    val imageUrl: String? = null,
    val svgContent: String? = null,
    val durationSec: Float = 5f,
    val fontSizePercent: Int = 100,
    val customAudioUri: String? = null,
    val customAudioLabel: String? = null
)

data class StoryboardFrame(
    val id: String = UUID.randomUUID().toString(),
    val sceneNumber: Int,
    val beatTitle: String,
    val durationSec: Float = 5f,
    val cameraShot: String,
    val characterOrSubjectAction: String,
    val backgroundSetting: String,
    val motionNotes: String,
    val narrationLine: String,
    val svgContent: String? = null,
    val videoEffect: VideoEffect = VideoEffect.NONE,
    val textTemplate: TextTemplate = TextTemplate.DEFAULT,
    val textAnimation: TextAnimation = TextAnimation.POP_IN
)

enum class AiProviderMode(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    FORCE_LOCAL("force_local", "Force Local"),
    CLOUD("cloud", "Cloud");

    companion object {
        fun fromId(id: String?): AiProviderMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class AiConnectionBadge {
    CHECKING,
    LOCAL_CONNECTED,
    CLOUD_AI,
    OFFLINE_FALLBACK
}

data class AiConnectionStatus(
    val badge: AiConnectionBadge = AiConnectionBadge.CHECKING,
    val label: String = "Checking Ollama...",
    val detail: String? = null,
    val availableModels: List<String> = emptyList()
)

data class OllamaConfig(
    val mode: AiProviderMode = AiProviderMode.AUTO,
    val baseUrl: String = DEFAULT_BASE_URL,
    val apiKey: String = "",
    val modelName: String = DEFAULT_MODEL
) {
    companion object {
        const val DEFAULT_BASE_URL = "http://10.0.2.2:11434"
        const val DEFAULT_MODEL = "llama3.2"
    }
}

object VidWizardConstants {
    const val BGM_URL = "https://cdn.pixabay.com/audio/2022/05/27/audio_1808fbf07a.mp3"

    val DURATION_OPTIONS = listOf(
        "30 seconds",
        "60 seconds",
        "90 seconds",
        "2 minutes",
        "6 minutes"
    )

    val SUGGESTED_OLLAMA_MODELS = listOf(
        "llama3.2",
        "qwen2.5",
        "gemma3"
    )
}
