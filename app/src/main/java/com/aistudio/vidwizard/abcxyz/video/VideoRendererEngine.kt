package com.aistudio.vidwizard.abcxyz.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.aistudio.vidwizard.abcxyz.ai.GeminiVideoService
import com.aistudio.vidwizard.abcxyz.model.LogType
import com.aistudio.vidwizard.abcxyz.model.ScriptSegment
import com.aistudio.vidwizard.abcxyz.model.VideoEffect
import com.aistudio.vidwizard.abcxyz.model.VidWizardConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "VideoRendererEngine"
private const val TARGET_SAMPLE_RATE = 44100
private const val VIDEO_WIDTH = 1280
private const val VIDEO_HEIGHT = 720
private const val VIDEO_FPS = 24
private const val VIDEO_BITRATE = 4_000_000
private const val AUDIO_BITRATE = 128_000

class VideoRendererEngine(
    private val context: Context,
    private val geminiService: GeminiVideoService
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    data class RenderResult(
        val outputFile: File,
        val updatedSegments: List<ScriptSegment>
    )

    suspend fun compileVideo(
        segments: List<ScriptSegment>,
        voiceName: String,
        bgmVolume: Float,
        onLog: (String, LogType) -> Unit,
        onProgress: (Int) -> Unit,
        onPreviewFrame: (Bitmap) -> Unit
    ): RenderResult = withContext(Dispatchers.Default) {
        require(segments.isNotEmpty()) { "No scenes available to compile." }

        onLog("Synchronizing voiceover segments...", LogType.INFO)
        val segmentPcms = mutableListOf<ShortArray>()
        val updatedSegments = segments.toMutableList()

        for (i in updatedSegments.indices) {
            val seg = updatedSegments[i]
            onLog("Processing audio for scene ${i + 1}/${updatedSegments.size}...", LogType.INFO)

            val pcm44k: ShortArray = if (!seg.customAudioUri.isNullOrBlank()) {
                val decoded = decodeUriToPcm44k(Uri.parse(seg.customAudioUri))
                if (decoded != null && decoded.isNotEmpty()) {
                    onLog("  -> Used custom audio", LogType.SUCCESS)
                    decoded
                } else {
                    onLog("  -> Custom audio decode failed, falling back to TTS", LogType.ERROR)
                    synthesizeSegmentVoiceover(seg.text, voiceName, onLog)
                }
            } else {
                if (i > 0) delay(150)
                synthesizeSegmentVoiceover(seg.text, voiceName, onLog)
            }

            segmentPcms.add(pcm44k)
            val durationSec = (pcm44k.size.toFloat() / TARGET_SAMPLE_RATE).coerceAtLeast(1.5f)
            updatedSegments[i] = seg.copy(durationSec = durationSec)
        }

        val stitchedVoicePcm = stitchPcms(segmentPcms)
        val totalDurationSec = stitchedVoicePcm.size.toFloat() / TARGET_SAMPLE_RATE
        onLog("Voiceover sync complete. Total Duration: ${"%.1f".format(totalDurationSec)}s", LogType.SUCCESS)

        // Fetch BGM
        onLog("Loading background music...", LogType.INFO)
        val bgmPcm = if (bgmVolume > 0.005f) {
            fetchAndDecodeBgm(VidWizardConstants.BGM_URL)
        } else null
        if (bgmPcm == null && bgmVolume > 0.005f) {
            onLog("Could not load BGM, proceeding with voiceover audio.", LogType.INFO)
        }

        val masterPcm = mixVoiceAndBgm(stitchedVoicePcm, bgmPcm, bgmVolume)

        // Prepare Scene Visuals
        onLog("Preparing motion graphics scenes...", LogType.INFO)
        val sceneBitmaps = updatedSegments.mapIndexed { idx, seg ->
            SvgBitmapRenderer.loadSceneBitmap(
                context = context,
                imageUrl = seg.imageUrl,
                svgContent = seg.svgContent,
                fallbackTitle = seg.visualPrompt,
                sceneIndex = idx,
                width = VIDEO_WIDTH,
                height = VIDEO_HEIGHT
            )
        }
        onLog("All motion graphics assets ready.", LogType.SUCCESS)

        // Render MP4 via MediaCodec + MediaMuxer
        onLog("Starting Native MP4 Rendering Engine...", LogType.INFO)
        val videosDir = File(context.cacheDir, "videos").apply { mkdirs() }
        val outputFile = File(videosDir, "vidwizard_${System.currentTimeMillis()}.mp4")

        encodeVideoAndAudioToMp4(
            outputFile = outputFile,
            segments = updatedSegments,
            sceneBitmaps = sceneBitmaps,
            masterPcm = masterPcm,
            onProgress = onProgress,
            onPreviewFrame = onPreviewFrame
        )

        onProgress(100)
        onLog("Video processing complete!", LogType.SUCCESS)
        RenderResult(outputFile = outputFile, updatedSegments = updatedSegments)
    }

    private suspend fun synthesizeSegmentVoiceover(
        text: String,
        voiceName: String,
        onLog: (String, LogType) -> Unit
    ): ShortArray {
        val cleanText = text.ifBlank { "Scene narration." }
        try {
            val rawPcm24k = geminiService.generateTtsPcm(cleanText, voiceName)
            val samples24k = bytesToShortArray(rawPcm24k)
            if (samples24k.isNotEmpty()) {
                return resamplePcm(samples24k, 24000, TARGET_SAMPLE_RATE)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onLog("  -> Gemini TTS unavailable (${e.localizedMessage ?: "error"}), using on-device voice...", LogType.INFO)
        }

        val androidTtsPcm = synthesizeWithAndroidTts(cleanText)
        if (androidTtsPcm != null && androidTtsPcm.isNotEmpty()) {
            return androidTtsPcm
        }

        // Timed silence + gentle cue pad fallback so duration matches reading pace
        val estSeconds = (cleanText.length / 13f).coerceIn(2.5f, 8f)
        return ShortArray((estSeconds * TARGET_SAMPLE_RATE).toInt())
    }

    private suspend fun synthesizeWithAndroidTts(text: String): ShortArray? =
        withContext(Dispatchers.IO) {
            val wavFile = File(context.cacheDir, "tts_${UUID.randomUUID()}.wav")
            try {
                val ok = suspendCancellableCoroutine<Boolean> { cont ->
                    var tts: TextToSpeech? = null
                    tts = TextToSpeech(context) { status ->
                        if (status != TextToSpeech.SUCCESS) {
                            tts?.shutdown()
                            if (cont.isActive) cont.resume(false)
                            return@TextToSpeech
                        }
                        tts?.language = Locale.US
                        val utteranceId = UUID.randomUUID().toString()
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(id: String?) {}
                            override fun onDone(id: String?) {
                                tts?.shutdown()
                                if (cont.isActive) cont.resume(true)
                            }
                            @Deprecated("Deprecated in Java")
                            override fun onError(id: String?) {
                                tts?.shutdown()
                                if (cont.isActive) cont.resume(false)
                            }
                        })
                        val params = Bundle()
                        val res = tts?.synthesizeToFile(text, params, wavFile, utteranceId)
                        if (res != TextToSpeech.SUCCESS) {
                            tts?.shutdown()
                            if (cont.isActive) cont.resume(false)
                        }
                    }
                    cont.invokeOnCancellation {
                        tts?.shutdown()
                    }
                }
                if (ok && wavFile.exists() && wavFile.length() > 44) {
                    decodeFileToPcm44k(wavFile.absolutePath)
                } else {
                    null
                }
            } catch (e: Exception) {
                Log.w(TAG, "Android TextToSpeech synthesis failed", e)
                null
            } finally {
                wavFile.delete()
            }
        }

    private suspend fun fetchAndDecodeBgm(url: String): ShortArray? = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "bgm_${System.currentTimeMillis()}.mp3")
        try {
            val request = Request.Builder().url(url).build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val bytes = resp.body?.bytes() ?: return@withContext null
                FileOutputStream(tempFile).use { it.write(bytes) }
            }
            decodeFileToPcm44k(tempFile.absolutePath)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to download/decode BGM", e)
            null
        } finally {
            tempFile.delete()
        }
    }

    private fun decodeUriToPcm44k(uri: Uri): ShortArray? {
        val tempFile = File(context.cacheDir, "custom_audio_${UUID.randomUUID()}")
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: return null
            decodeFileToPcm44k(tempFile.absolutePath)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode custom audio URI", e)
            null
        } finally {
            tempFile.delete()
        }
    }

    private fun decodeFileToPcm44k(path: String): ShortArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(path)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val trackFormat = extractor.getTrackFormat(i)
                val mime = trackFormat.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = trackFormat
                    break
                }
            }
            if (audioTrackIndex == -1 || format == null) return null

            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val decodedSamples = mutableListOf<Short>()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFmt = codec.outputFormat
                    sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channelCount = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)!!
                    if (bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val chunk = ByteArray(bufferInfo.size)
                        outBuf.get(chunk)
                        val shorts = bytesToShortArray(chunk)
                        if (channelCount == 2) {
                            for (i in 0 until shorts.size - 1 step 2) {
                                val mono = ((shorts[i].toInt() + shorts[i + 1].toInt()) / 2).toShort()
                                decodedSamples.add(mono)
                            }
                        } else {
                            for (s in shorts) decodedSamples.add(s)
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }

            val monoArray = decodedSamples.toShortArray()
            if (sampleRate != TARGET_SAMPLE_RATE) {
                resamplePcm(monoArray, sampleRate, TARGET_SAMPLE_RATE)
            } else {
                monoArray
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio decode failed for $path", e)
            null
        } finally {
            try { codec?.stop(); codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }
    }

    private fun bytesToShortArray(bytes: ByteArray): ShortArray {
        val count = bytes.size / 2
        val shorts = ShortArray(count)
        ByteBuffer.wrap(bytes, 0, count * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asShortBuffer()
            .get(shorts)
        return shorts
    }

    private fun resamplePcm(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        if (input.isEmpty() || srcRate == dstRate) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = (input.size / ratio).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
            val frac = srcPos - idx0
            val sample = input[idx0] * (1.0 - frac) + input[idx1] * frac
            out[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun stitchPcms(chunks: List<ShortArray>): ShortArray {
        val totalSize = chunks.sumOf { it.size }
        val result = ShortArray(totalSize)
        var offset = 0
        for (chunk in chunks) {
            System.arraycopy(chunk, 0, result, offset, chunk.size)
            offset += chunk.size
        }
        return result
    }

    private fun mixVoiceAndBgm(voice: ShortArray, bgm: ShortArray?, bgmVolume: Float): ShortArray {
        if (bgm == null || bgm.isEmpty() || bgmVolume <= 0.005f) return voice
        val mixed = ShortArray(voice.size)
        for (i in voice.indices) {
            val b = bgm[i % bgm.size]
            val sum = voice[i].toFloat() + b.toFloat() * bgmVolume
            mixed[i] = sum.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return mixed
    }

    private fun encodeVideoAndAudioToMp4(
        outputFile: File,
        segments: List<ScriptSegment>,
        sceneBitmaps: List<Bitmap>,
        masterPcm: ShortArray,
        onProgress: (Int) -> Unit,
        onPreviewFrame: (Bitmap) -> Unit
    ) {
        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, VIDEO_WIDTH, VIDEO_HEIGHT).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, TARGET_SAMPLE_RATE, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = videoEncoder.createInputSurface()
        videoEncoder.start()

        val audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        audioEncoder.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        audioEncoder.start()

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var muxerStarted = false

        val totalDurationSec = (masterPcm.size.toFloat() / TARGET_SAMPLE_RATE).coerceAtLeast(1f)
        val totalFrames = (totalDurationSec * VIDEO_FPS).toInt().coerceAtLeast(1)

        // Compute segment timings
        data class SegmentTiming(val start: Float, val end: Float, val segment: ScriptSegment, val bitmap: Bitmap, val index: Int)
        val timings = mutableListOf<SegmentTiming>()
        var cursor = 0f
        segments.forEachIndexed { idx, seg ->
            val end = cursor + seg.durationSec
            timings.add(SegmentTiming(cursor, end, seg, sceneBitmaps[idx], idx))
            cursor = end
        }

        val previewBitmap = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
        val previewCanvas = Canvas(previewBitmap)

        val videoInfo = MediaCodec.BufferInfo()
        val audioInfo = MediaCodec.BufferInfo()

        var frameIndex = 0
        var audioSampleOffset = 0
        var videoInputEosSent = false
        var videoOutputEos = false
        var audioInputEosSent = false
        var audioOutputEos = false

        fun drainEncoders(waitForFormats: Boolean = false) {
            // Drain video
            while (true) {
                val outIdx = videoEncoder.dequeueOutputBuffer(videoInfo, if (waitForFormats) 5_000 else 0)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (videoTrackIndex == -1) {
                        videoTrackIndex = muxer.addTrack(videoEncoder.outputFormat)
                        if (audioTrackIndex != -1 && !muxerStarted) {
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                } else if (outIdx >= 0) {
                    val buf = videoEncoder.getOutputBuffer(outIdx)!!
                    if ((videoInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && videoInfo.size > 0 && muxerStarted) {
                        buf.position(videoInfo.offset)
                        buf.limit(videoInfo.offset + videoInfo.size)
                        muxer.writeSampleData(videoTrackIndex, buf, videoInfo)
                    }
                    videoEncoder.releaseOutputBuffer(outIdx, false)
                    if ((videoInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        videoOutputEos = true
                        break
                    }
                } else {
                    break
                }
            }

            // Drain audio
            while (true) {
                val outIdx = audioEncoder.dequeueOutputBuffer(audioInfo, if (waitForFormats) 5_000 else 0)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (audioTrackIndex == -1) {
                        audioTrackIndex = muxer.addTrack(audioEncoder.outputFormat)
                        if (videoTrackIndex != -1 && !muxerStarted) {
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                } else if (outIdx >= 0) {
                    val buf = audioEncoder.getOutputBuffer(outIdx)!!
                    if ((audioInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && audioInfo.size > 0 && muxerStarted) {
                        buf.position(audioInfo.offset)
                        buf.limit(audioInfo.offset + audioInfo.size)
                        muxer.writeSampleData(audioTrackIndex, buf, audioInfo)
                    }
                    audioEncoder.releaseOutputBuffer(outIdx, false)
                    if ((audioInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        audioOutputEos = true
                        break
                    }
                } else {
                    break
                }
            }
        }

        try {
            while (!videoOutputEos || !audioOutputEos) {
                // Feed video frame via Surface Canvas
                if (!videoInputEosSent) {
                    if (frameIndex < totalFrames) {
                        val currentTime = frameIndex.toFloat() / VIDEO_FPS
                        val timing = timings.firstOrNull { currentTime >= it.start && currentTime < it.end }
                            ?: timings.last()
                        val prevBitmap = if (timing.index > 0) sceneBitmaps[timing.index - 1] else null

                        val surfaceCanvas = inputSurface.lockCanvas(null)
                        try {
                            drawMotionGraphicsFrame(
                                canvas = surfaceCanvas,
                                width = VIDEO_WIDTH,
                                height = VIDEO_HEIGHT,
                                currentTime = currentTime,
                                segStart = timing.start,
                                segEnd = timing.end,
                                segIndex = timing.index,
                                segment = timing.segment,
                                bitmap = timing.bitmap,
                                prevBitmap = prevBitmap
                            )
                        } finally {
                            inputSurface.unlockCanvasAndPost(surfaceCanvas)
                        }

                        // Emit preview frame every 4 frames (~6fps UI preview)
                        if (frameIndex % 4 == 0) {
                            previewCanvas.save()
                            previewCanvas.scale(0.5f, 0.5f)
                            drawMotionGraphicsFrame(
                                canvas = previewCanvas,
                                width = VIDEO_WIDTH,
                                height = VIDEO_HEIGHT,
                                currentTime = currentTime,
                                segStart = timing.start,
                                segEnd = timing.end,
                                segIndex = timing.index,
                                segment = timing.segment,
                                bitmap = timing.bitmap,
                                prevBitmap = prevBitmap
                            )
                            previewCanvas.restore()
                            onPreviewFrame(previewBitmap.copy(Bitmap.Config.ARGB_8888, false))
                        }

                        frameIndex++
                        val pct = ((frameIndex.toFloat() / totalFrames) * 95f).toInt().coerceIn(0, 99)
                        onProgress(pct)
                    } else {
                        videoEncoder.signalEndOfInputStream()
                        videoInputEosSent = true
                    }
                }

                // Feed audio PCM chunks
                if (!audioInputEosSent) {
                    val inIdx = audioEncoder.dequeueInputBuffer(2_000)
                    if (inIdx >= 0) {
                        val inBuf = audioEncoder.getInputBuffer(inIdx)!!
                        inBuf.clear()
                        if (audioSampleOffset >= masterPcm.size) {
                            val ptsUs = (audioSampleOffset.toLong() * 1_000_000L) / TARGET_SAMPLE_RATE
                            audioEncoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            audioInputEosSent = true
                        } else {
                            val maxSamples = inBuf.remaining() / 2
                            val count = minOf(maxSamples, masterPcm.size - audioSampleOffset, 1024)
                            val ptsUs = (audioSampleOffset.toLong() * 1_000_000L) / TARGET_SAMPLE_RATE
                            val byteArr = ByteArray(count * 2)
                            ByteBuffer.wrap(byteArr).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                .put(masterPcm, audioSampleOffset, count)
                            inBuf.put(byteArr)
                            audioEncoder.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                            audioSampleOffset += count
                        }
                    }
                }

                drainEncoders(waitForFormats = !muxerStarted)
            }
        } finally {
            try { videoEncoder.stop(); videoEncoder.release() } catch (_: Exception) {}
            try { audioEncoder.stop(); audioEncoder.release() } catch (_: Exception) {}
            try { inputSurface.release() } catch (_: Exception) {}
            try {
                if (muxerStarted) muxer.stop()
                muxer.release()
            } catch (_: Exception) {}
        }
    }

    private fun drawMotionGraphicsFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        currentTime: Float,
        segStart: Float,
        segEnd: Float,
        segIndex: Int,
        segment: ScriptSegment,
        bitmap: Bitmap,
        prevBitmap: Bitmap?
    ) {
        canvas.drawColor(Color.parseColor("#050505"))

        val segDuration = (segEnd - segStart).coerceAtLeast(0.1f)
        val segProgress = ((currentTime - segStart) / segDuration).coerceIn(0f, 1f)
        val transitionTime = currentTime - segStart

        val floatX = sin(currentTime * 1.8 + segIndex).toFloat() * 10f
        val floatY = cos(currentTime * 1.4 + segIndex).toFloat() * 8f
        val breathScale = 1.0f + sin(currentTime * 2.2).toFloat() * 0.02f
        val rotationDeg = sin(currentTime * 0.9).toFloat() * 0.2f

        val direction = if (segIndex % 2 == 0) 1f else -1f
        val zoomType = segIndex % 3
        var scale = 1.0f
        var tx = floatX
        var ty = floatY

        when (zoomType) {
            0 -> scale = (1.0f + segProgress * 0.06f) * breathScale
            1 -> scale = (1.06f - segProgress * 0.06f) * breathScale
            else -> {
                scale = 1.03f * breathScale
                tx += (direction * 30f * segProgress) - (direction * 15f)
            }
        }

        if (transitionTime < 0.3f) {
            val shake = (1f - transitionTime / 0.3f) * 6f
            tx += (Random.nextFloat() - 0.5f) * shake
            ty += (Random.nextFloat() - 0.5f) * shake
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        applyColorFilter(paint, segment.videoEffect)

        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(scale, scale)
        canvas.rotate(rotationDeg)
        canvas.translate(-width / 2f + tx, -height / 2f + ty)
        canvas.drawBitmap(bitmap, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
        canvas.restore()

        // Cross-dissolve transition
        if (segment.transition != "cut" && transitionTime < 0.4f && prevBitmap != null) {
            val alpha = ((1f - transitionTime / 0.4f) * 255).toInt().coerceIn(0, 255)
            val prevPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.alpha = alpha
            }
            canvas.drawBitmap(prevBitmap, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), prevPaint)
        }

        // Effect overlays (tinted glow / dramatic vignette)
        drawVideoEffectOverlay(canvas, segment.videoEffect, width, height)

        // Ambient particles
        drawAmbientParticles(canvas, width, height, currentTime)

        // CapCut-style lower-third captions
        drawCapCutCaptions(canvas, segment.text, segProgress, segDuration, width, height)
    }

    private fun applyColorFilter(paint: Paint, effect: VideoEffect) {
        val cm = ColorMatrix()
        when (effect) {
            VideoEffect.NOIR -> {
                cm.setSaturation(0f)
                val contrast = ColorMatrix(
                    floatArrayOf(
                        1.25f, 0f, 0f, 0f, -20f,
                        0f, 1.25f, 0f, 0f, -20f,
                        0f, 0f, 1.25f, 0f, -20f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(contrast)
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
            VideoEffect.VINTAGE -> {
                cm.setSaturation(0.55f)
                val sepia = ColorMatrix(
                    floatArrayOf(
                        1.15f, 0.1f, 0f, 0f, 12f,
                        0.05f, 1.05f, 0f, 0f, 6f,
                        0f, 0f, 0.8f, 0f, -10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(sepia)
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
            VideoEffect.CYBERPUNK -> {
                cm.setSaturation(1.5f)
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
            VideoEffect.DREAMY -> {
                val dream = ColorMatrix(
                    floatArrayOf(
                        1.08f, 0f, 0f, 0f, 14f,
                        0f, 1.08f, 0f, 0f, 14f,
                        0f, 0f, 1.12f, 0f, 18f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                paint.colorFilter = ColorMatrixColorFilter(dream)
            }
            VideoEffect.DRAMATIC -> {
                cm.setSaturation(0.8f)
                val contrast = ColorMatrix(
                    floatArrayOf(
                        1.35f, 0f, 0f, 0f, -25f,
                        0f, 1.35f, 0f, 0f, -25f,
                        0f, 0f, 1.35f, 0f, -25f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(contrast)
                paint.colorFilter = ColorMatrixColorFilter(cm)
            }
            VideoEffect.NONE -> paint.colorFilter = null
        }
    }

    private fun drawVideoEffectOverlay(canvas: Canvas, effect: VideoEffect, width: Int, height: Int) {
        when (effect) {
            VideoEffect.VINTAGE -> {
                val p = Paint().apply { color = Color.argb(40, 240, 230, 140) }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
            }
            VideoEffect.CYBERPUNK -> {
                val p = Paint().apply { color = Color.argb(45, 80, 0, 255) }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
            }
            VideoEffect.DRAMATIC -> {
                val vignette = Paint().apply {
                    shader = RadialGradient(
                        width / 2f, height / 2f, width * 0.7f,
                        intArrayOf(Color.TRANSPARENT, Color.argb(160, 0, 0, 0)),
                        floatArrayOf(0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignette)
            }
            else -> Unit
        }
    }

    private fun drawAmbientParticles(canvas: Canvas, width: Int, height: Int, time: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(85, 255, 255, 255)
        }
        for (i in 0 until 24) {
            val px = ((sin(time * 0.4 + i * 17.3) * 0.5 + 0.5) * width).toFloat()
            val py = (((cos(time * 0.25 + i * 9.1) * 0.5 + 0.5) * height + time * (20 + (i % 5) * 4)) % height).toFloat()
            val radius = (i % 3) + 1.5f
            canvas.drawCircle(px, py, radius, p)
        }
    }

    private fun drawCapCutCaptions(
        canvas: Canvas,
        text: String,
        segProgress: Float,
        segDuration: Float,
        width: Int,
        height: Int
    ) {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return

        val totalChars = words.sumOf { it.length }.coerceAtLeast(1)
        val elapsed = segProgress * segDuration
        var accumulated = 0f
        var activeWordIndex = 0
        for (i in words.indices) {
            accumulated += (words[i].length.toFloat() / totalChars) * segDuration
            if (elapsed <= accumulated) {
                activeWordIndex = i
                break
            }
            if (i == words.lastIndex) activeWordIndex = i
        }

        val chunkSize = 3
        val chunkStart = (activeWordIndex / chunkSize) * chunkSize
        val chunkEnd = minOf(words.size, chunkStart + chunkSize)
        val activeChunk = words.subList(chunkStart, chunkEnd)

        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.WHITE
            setShadowLayer(4f, 0f, 2f, Color.argb(200, 0, 0, 0))
        }
        val activePaint = Paint(basePaint).apply {
            color = Color.parseColor("#FACC15")
            textSize = 36f
            setShadowLayer(10f, 0f, 0f, Color.argb(210, 250, 204, 21))
        }

        val spaceWidth = basePaint.measureText(" ")
        val wordWidths = activeChunk.mapIndexed { idx, w ->
            val p = if (chunkStart + idx == activeWordIndex) activePaint else basePaint
            p.measureText(w)
        }
        val totalLineWidth = wordWidths.sum() + spaceWidth * (activeChunk.size - 1).coerceAtLeast(0)

        val centerY = height * 0.86f
        val pillRect = RectF(
            width / 2f - totalLineWidth / 2f - 24f,
            centerY - 34f,
            width / 2f + totalLineWidth / 2f + 24f,
            centerY + 34f
        )

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 10, 15, 28)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(45, 255, 255, 255)
        }
        canvas.drawRoundRect(pillRect, 14f, 14f, bgPaint)
        canvas.drawRoundRect(pillRect, 14f, 14f, borderPaint)

        var cursorX = width / 2f - totalLineWidth / 2f
        val fm = basePaint.fontMetrics
        val textBaselineY = centerY - (fm.ascent + fm.descent) / 2f

        activeChunk.forEachIndexed { idx, word ->
            val isActive = (chunkStart + idx) == activeWordIndex
            val paint = if (isActive) activePaint else basePaint
            canvas.drawText(word, cursorX, textBaselineY, paint)
            cursorX += wordWidths[idx] + spaceWidth
        }
    }
}
