package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

enum class CropPreset(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    SQUARE("1:1", 1f),
    PORTRAIT("4:5", 0.8f),
    LANDSCAPE("16:9", 16f / 9f),
}

enum class PhotoFilterPreset(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM("Warm"),
    COOL("Cool"),
    MONO("Mono"),
    FADE("Fade"),
    MOODY("Moody"),
}

data class PhotoEditParams(
    val cropPreset: CropPreset = CropPreset.ORIGINAL,
    val rotationDegrees: Int = 0, // 0, 90, 180, 270
    val zoom: Float = 1f, // 1f..3f
    val filterPreset: PhotoFilterPreset = PhotoFilterPreset.ORIGINAL,
    val brightness: Float = 0f, // -0.4f..0.4f
    val contrast: Float = 1f, // 0.6f..1.6f
) {
    val isModified: Boolean
        get() = cropPreset != CropPreset.ORIGINAL ||
            rotationDegrees % 360 != 0 ||
            zoom != 1f ||
            filterPreset != PhotoFilterPreset.ORIGINAL ||
            brightness != 0f ||
            contrast != 1f
}

object PhotoEditorHelper {
    private const val MEDIA_DIR = "velo_media"
    private const val MAX_OUTPUT_DIMENSION = 2048

    /**
     * Builds a 4x5 Android ColorMatrix array (length 20) representing the filter + brightness + contrast.
     * Works identically in Compose `ColorFilter.colorMatrix` and Canvas `ColorMatrixColorFilter`.
     */
    fun buildColorMatrixValues(
        filter: PhotoFilterPreset,
        brightness: Float,
        contrast: Float,
    ): FloatArray {
        val result = ColorMatrix()

        // Filter preset transform
        val presetMatrix = when (filter) {
            PhotoFilterPreset.ORIGINAL -> ColorMatrix()
            PhotoFilterPreset.VIVID -> ColorMatrix().apply { setSaturation(1.45f) }
            PhotoFilterPreset.WARM -> ColorMatrix(
                floatArrayOf(
                    1.12f, 0f, 0f, 0f, 12f,
                    0f, 1.02f, 0f, 0f, 4f,
                    0f, 0f, 0.88f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
            PhotoFilterPreset.COOL -> ColorMatrix(
                floatArrayOf(
                    0.90f, 0f, 0f, 0f, -6f,
                    0f, 1.02f, 0f, 0f, 4f,
                    0f, 0f, 1.16f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
            PhotoFilterPreset.MONO -> ColorMatrix().apply { setSaturation(0f) }
            PhotoFilterPreset.FADE -> ColorMatrix(
                floatArrayOf(
                    0.88f, 0f, 0f, 0f, 22f,
                    0f, 0.88f, 0f, 0f, 22f,
                    0f, 0f, 0.90f, 0f, 28f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
            PhotoFilterPreset.MOODY -> ColorMatrix(
                floatArrayOf(
                    0.94f, 0.04f, 0f, 0f, -12f,
                    0f, 0.92f, 0.04f, 0f, -10f,
                    0.02f, 0.02f, 0.96f, 0f, -4f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
        }
        result.postConcat(presetMatrix)

        // Contrast & brightness transform
        val c = contrast.coerceIn(0.6f, 1.6f)
        val b = (brightness.coerceIn(-0.4f, 0.4f) * 255f)
        val translate = (-0.5f * c + 0.5f) * 255f + b
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        result.postConcat(bcMatrix)
        return result.array
    }

    /**
     * Bakes crop, rotation, zoom, filter, brightness, and contrast permanently into a new JPEG file.
     * Returns the original URI metadata if no edits were applied.
     */
    suspend fun bakeEditsToStorage(
        context: Context,
        sourceUri: String,
        params: PhotoEditParams,
    ): Result<StoredMediaResult> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(sourceUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            } ?: throw IllegalStateException("Unable to read image for editing.")

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_OUTPUT_DIMENSION)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val original = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: throw IllegalStateException("Unable to decode image.")

            // 1. Rotate
            val rotation = ((params.rotationDegrees % 360) + 360) % 360
            val rotated = if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
                    .also { if (it !== original) original.recycle() }
            } else original

            // 2. Crop aspect ratio + zoom
            val srcW = rotated.width
            val srcH = rotated.height
            val targetRatio = params.cropPreset.ratio
            val (baseCropW, baseCropH) = if (targetRatio != null) {
                val srcRatio = srcW.toFloat() / srcH.toFloat()
                if (srcRatio > targetRatio) {
                    (srcH * targetRatio).roundToInt() to srcH
                } else {
                    srcW to (srcW / targetRatio).roundToInt()
                }
            } else {
                srcW to srcH
            }
            val safeZoom = params.zoom.coerceIn(1f, 3f)
            val cropW = (baseCropW / safeZoom).roundToInt().coerceIn(1, srcW)
            val cropH = (baseCropH / safeZoom).roundToInt().coerceIn(1, srcH)
            val cropX = ((srcW - cropW) / 2).coerceIn(0, srcW - cropW)
            val cropY = ((srcH - cropH) / 2).coerceIn(0, srcH - cropH)

            val cropped = Bitmap.createBitmap(rotated, cropX, cropY, cropW, cropH)
            if (cropped !== rotated) rotated.recycle()

            // 3. Apply filter, brightness & contrast
            val output = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(
                    buildColorMatrixValues(params.filterPreset, params.brightness, params.contrast)
                )
            }
            canvas.drawBitmap(cropped, 0f, 0f, paint)
            cropped.recycle()

            // 4. Persist optimized JPEG
            val dir = File(context.filesDir, MEDIA_DIR).apply { if (!exists()) mkdirs() }
            val destFile = File(dir, "edited_${SecurityUtils.newId()}.jpg")
            FileOutputStream(destFile).use { fos ->
                output.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            val outW = output.width
            val outH = output.height
            output.recycle()

            StoredMediaResult(
                uri = Uri.fromFile(destFile).toString(),
                mediaType = "PHOTO",
                mimeType = "image/jpeg",
                width = outW,
                height = outH,
                fileSizeBytes = destFile.length(),
            )
        }
    }

    internal fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        if (width > maxDim || height > maxDim) {
            val halfW = width / 2
            val halfH = height / 2
            while (halfW / inSampleSize >= maxDim || halfH / inSampleSize >= maxDim) {
                inSampleSize *= 2
            }
        }
        return min(inSampleSize, 16)
    }
}
