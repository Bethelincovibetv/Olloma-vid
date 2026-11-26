package com.aistudio.vidwizard.abcxyz.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.util.Log
import com.caverock.androidsvg.SVG
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private const val TAG = "SvgBitmapRenderer"

object SvgBitmapRenderer {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun renderSvgToBitmap(
        svgContent: String?,
        fallbackTitle: String,
        sceneIndex: Int,
        width: Int = 960,
        height: Int = 540
    ): Bitmap {
        if (!svgContent.isNullOrBlank()) {
            try {
                val svg = SVG.getFromString(svgContent)
                svg.setDocumentWidth("100%")
                svg.setDocumentHeight("100%")
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.parseColor("#0B1120"))
                svg.renderToCanvas(canvas, RectF(0f, 0f, width.toFloat(), height.toFloat()))
                return bitmap
            } catch (e: Exception) {
                Log.w(TAG, "AndroidSVG failed to parse scene $sceneIndex SVG, rendering vector fallback", e)
            }
        }
        return renderFallbackMotionCard(fallbackTitle, sceneIndex, width, height)
    }

    suspend fun loadSceneBitmap(
        context: Context,
        imageUrl: String?,
        svgContent: String?,
        fallbackTitle: String,
        sceneIndex: Int,
        width: Int = 1280,
        height: Int = 720
    ): Bitmap = withContext(Dispatchers.IO) {
        if (!imageUrl.isNullOrBlank()) {
            val loaded = decodeImageUrl(context, imageUrl)
            if (loaded != null) {
                return@withContext scaleCenterCrop(loaded, width, height)
            }
        }
        renderSvgToBitmap(svgContent, fallbackTitle, sceneIndex, width, height)
    }

    private fun decodeImageUrl(context: Context, imageUrl: String): Bitmap? {
        return try {
            when {
                imageUrl.startsWith("content://") || imageUrl.startsWith("file://") -> {
                    context.contentResolver.openInputStream(Uri.parse(imageUrl))?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                imageUrl.startsWith("http://") || imageUrl.startsWith("https://") -> {
                    val req = Request.Builder().url(imageUrl).build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            resp.body?.byteStream()?.use { BitmapFactory.decodeStream(it) }
                        } else {
                            null
                        }
                    }
                }
                else -> null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load image bitmap from $imageUrl", e)
            null
        }
    }

    private fun scaleCenterCrop(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val scale = maxOf(
            targetWidth.toFloat() / source.width,
            targetHeight.toFloat() / source.height
        )
        val scaledW = source.width * scale
        val scaledH = source.height * scale
        val left = (targetWidth - scaledW) / 2f
        val top = (targetHeight - scaledH) / 2f
        val destRect = RectF(left, top, left + scaledW, top + scaledH)
        canvas.drawBitmap(source, null, destRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return output
    }

    private fun renderFallbackMotionCard(
        title: String,
        sceneIndex: Int,
        width: Int,
        height: Int
    ): Bitmap {
        val palettes = listOf(
            intArrayOf(Color.parseColor("#1E1B4B"), Color.parseColor("#312E81"), Color.parseColor("#6366F1")),
            intArrayOf(Color.parseColor("#0F172A"), Color.parseColor("#1E293B"), Color.parseColor("#0EA5E9")),
            intArrayOf(Color.parseColor("#3B0764"), Color.parseColor("#581C87"), Color.parseColor("#A855F7")),
            intArrayOf(Color.parseColor("#022C22"), Color.parseColor("#064E3B"), Color.parseColor("#10B981"))
        )
        val (c1, c2, accent) = palettes[sceneIndex % palettes.size].let { Triple(it[0], it[1], it[2]) }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                c1, c2, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = accent
            alpha = 90
        }
        canvas.drawCircle(width * 0.18f, height * 0.25f, width * 0.10f, ringPaint)
        canvas.drawCircle(width * 0.84f, height * 0.76f, width * 0.13f, ringPaint)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c2
            alpha = 235
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = accent
        }
        val cardRect = RectF(width * 0.16f, height * 0.26f, width * 0.84f, height * 0.72f)
        canvas.drawRoundRect(cardRect, 28f, 28f, cardPaint)
        canvas.drawRoundRect(cardRect, 28f, 28f, cardBorderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = height * 0.062f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = height * 0.036f
            textAlign = Paint.Align.CENTER
        }

        val displayTitle = if (title.length > 34) title.take(31) + "..." else title
        canvas.drawText(displayTitle, width / 2f, height * 0.48f, titlePaint)
        canvas.drawText("Scene ${sceneIndex + 1} • Motion Graphics", width / 2f, height * 0.57f, subtitlePaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawCircle(width * 0.23f, height * 0.19f, 10f, dotPaint)
        canvas.drawCircle(width * 0.77f, height * 0.22f, 12f, dotPaint)
        return bitmap
    }
}
