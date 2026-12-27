package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object MediaStorageHelper {
    private const val MEDIA_DIR = "velo_media"
    const val MAX_IMAGE_BYTES = 20L * 1024L * 1024L // 20 MB
    const val MAX_VIDEO_BYTES = 100L * 1024L * 1024L // 100 MB
    const val MAX_AUDIO_BYTES = 25L * 1024L * 1024L // 25 MB
    private const val MAX_IMAGE_DIMENSION = 2048

    private val allowedImageMimes = setOf("image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif")
    private val allowedVideoMimes = setOf("video/mp4", "video/webm", "video/quicktime", "video/3gpp", "video/mkv")
    private val allowedAudioMimes = setOf("audio/mp4", "audio/m4a", "audio/x-m4a", "audio/aac", "audio/mpeg", "audio/ogg", "audio/3gpp", "audio/wav")

    fun isAllowedMimeType(mimeType: String): Boolean {
        val clean = mimeType.lowercase(Locale.ROOT)
        return clean in allowedImageMimes || clean in allowedVideoMimes || clean in allowedAudioMimes
    }

    fun isAudioMimeType(mimeType: String): Boolean =
        mimeType.lowercase(Locale.ROOT) in allowedAudioMimes

    fun formatFileSize(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024f)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    }

    suspend fun copyMediaToAppStorage(
        context: Context,
        sourceUri: Uri,
    ): Result<Pair<String, String>> =
        storeValidatedMedia(context, sourceUri).map { it.uri to it.mediaType }

    suspend fun storeValidatedMedia(
        context: Context,
        sourceUri: Uri,
        onProgress: (Float) -> Unit = {},
    ): Result<StoredMediaResult> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(sourceUri).orEmpty().lowercase(Locale.ROOT)
            val fallbackMime = guessMimeFromUri(sourceUri)
            val mimeType = rawMime.ifBlank { fallbackMime }

            if (mimeType.isNotBlank() && !isAllowedMimeType(mimeType)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Unsupported file type ($mimeType). Choose a JPEG, PNG, WebP, GIF, MP4/WebM video, or M4A/MP3 audio.")
                )
            }

            val isVideo = mimeType.startsWith("video/")
            val isAudio = mimeType.startsWith("audio/")
            val mediaType = when {
                isVideo -> "VIDEO"
                isAudio -> "VOICE"
                else -> "PHOTO"
            }
            val maxBytes = when {
                isVideo -> MAX_VIDEO_BYTES
                isAudio -> MAX_AUDIO_BYTES
                else -> MAX_IMAGE_BYTES
            }

            // Check reported size before copying
            val reportedSize = queryFileSize(context, sourceUri)
            if (reportedSize > maxBytes) {
                val maxLabel = if (isVideo) "100 MB" else "20 MB"
                return@withContext Result.failure(
                    IllegalArgumentException("File is too large (${formatFileSize(reportedSize)}). Maximum size is $maxLabel.")
                )
            }

            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                ?: when {
                    isVideo -> "mp4"
                    isAudio -> "m4a"
                    else -> "jpg"
                }
            val dir = File(context.filesDir, MEDIA_DIR).apply { if (!exists()) mkdirs() }
            val destFile = File(dir, "${if (isAudio) "voice" else "media"}_${SecurityUtils.newId()}.$ext")

            var totalCopied = 0L
            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read = input.read(buffer)
                    while (read != -1) {
                        totalCopied += read
                        if (totalCopied > maxBytes) {
                            destFile.delete()
                            val maxLabel = when {
                                isVideo -> "100 MB"
                                isAudio -> "25 MB"
                                else -> "20 MB"
                            }
                            return@withContext Result.failure(
                                IllegalArgumentException("File exceeds maximum allowed size ($maxLabel).")
                            )
                        }
                        output.write(buffer, 0, read)
                        if (reportedSize > 0) {
                            onProgress((totalCopied.toFloat() / reportedSize.toFloat()).coerceIn(0f, 0.85f))
                        }
                        read = input.read(buffer)
                    }
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected media."))

            if (isAudio) {
                onProgress(1f)
                Result.success(
                    StoredMediaResult(
                        uri = Uri.fromFile(destFile).toString(),
                        mediaType = "VOICE",
                        mimeType = mimeType.ifBlank { "audio/mp4" },
                        fileSizeBytes = destFile.length(),
                    )
                )
            } else if (!isVideo && mimeType != "image/gif") {
                val optimized = optimizeImageInPlace(destFile)
                onProgress(1f)
                Result.success(
                    StoredMediaResult(
                        uri = Uri.fromFile(optimized.file).toString(),
                        mediaType = "PHOTO",
                        mimeType = if (optimized.reencoded) "image/jpeg" else mimeType.ifBlank { "image/jpeg" },
                        width = optimized.width,
                        height = optimized.height,
                        fileSizeBytes = optimized.file.length(),
                    )
                )
            } else if (isVideo) {
                val meta = extractVideoMetadataAndCover(destFile, dir)
                onProgress(1f)
                Result.success(
                    StoredMediaResult(
                        uri = Uri.fromFile(destFile).toString(),
                        coverUri = meta.coverUri,
                        mediaType = "VIDEO",
                        mimeType = mimeType.ifBlank { "video/mp4" },
                        width = meta.width,
                        height = meta.height,
                        fileSizeBytes = destFile.length(),
                    )
                )
            } else {
                onProgress(1f)
                Result.success(
                    StoredMediaResult(
                        uri = Uri.fromFile(destFile).toString(),
                        mediaType = "PHOTO",
                        mimeType = mimeType,
                        fileSizeBytes = destFile.length(),
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class OptimizedImageInfo(val file: File, val width: Int, val height: Int, val reencoded: Boolean)

    private fun optimizeImageInPlace(sourceFile: File): OptimizedImageInfo {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return OptimizedImageInfo(sourceFile, 0, 0, false)
            }
            if (bounds.outWidth <= MAX_IMAGE_DIMENSION && bounds.outHeight <= MAX_IMAGE_DIMENSION && sourceFile.length() <= 2L * 1024L * 1024L) {
                return OptimizedImageInfo(sourceFile, bounds.outWidth, bounds.outHeight, false)
            }
            val sample = PhotoEditorHelper.calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIMENSION)
            val bitmap = BitmapFactory.decodeFile(
                sourceFile.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return OptimizedImageInfo(sourceFile, bounds.outWidth, bounds.outHeight, false)

            val outFile = File(sourceFile.parentFile, "opt_${SecurityUtils.newId()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, fos)
            }
            val w = bitmap.width
            val h = bitmap.height
            bitmap.recycle()
            sourceFile.delete()
            OptimizedImageInfo(outFile, w, h, true)
        } catch (_: Exception) {
            OptimizedImageInfo(sourceFile, 0, 0, false)
        }
    }

    private data class VideoMeta(val width: Int = 0, val height: Int = 0, val coverUri: String = "")

    private fun extractVideoMetadataAndCover(videoFile: File, dir: File): VideoMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoFile.absolutePath)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            val coverUri = if (frame != null) {
                val coverFile = File(dir, "cover_${SecurityUtils.newId()}.jpg")
                FileOutputStream(coverFile).use { fos ->
                    frame.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
                frame.recycle()
                Uri.fromFile(coverFile).toString()
            } else ""
            VideoMeta(width, height, coverUri)
        } catch (_: Exception) {
            VideoMeta()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && c.moveToFirst() && !c.isNull(idx)) c.getLong(idx) else -1L
            } ?: -1L
        } catch (_: Exception) {
            -1L
        }
    }

    private fun guessMimeFromUri(uri: Uri): String {
        val ext = MimeTypeMap.getFileExtensionFromUrl(uri.toString()).orEmpty().lowercase(Locale.ROOT)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext).orEmpty()
    }
}
