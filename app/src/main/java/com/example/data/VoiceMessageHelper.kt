package com.example.data

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File
import java.util.Locale

data class VoiceRecordingResult(
    val uri: String,
    val file: File,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val mimeType: String = "audio/mp4",
)

/**
 * Real Android MediaRecorder helper for VibeGram voice messages.
 * Stores recordings safely inside app-private filesDir/velo_media/ with size limits.
 */
class VoiceRecorderController(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    fun startRecording(): Result<File> = runCatching {
        cancelRecording()
        val dir = File(context.filesDir, "velo_media").apply { if (!exists()) mkdirs() }
        val file = File(dir, "voice_${SecurityUtils.newId()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(96000)
            setMaxDuration(180_000) // 3 min max voice note
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        outputFile = file
        startedAtMs = System.currentTimeMillis()
        file
    }.onFailure {
        runCatching { recorder?.release() }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }

    fun stopRecording(): Result<VoiceRecordingResult> = runCatching {
        val mr = recorder ?: throw IllegalStateException("Not currently recording.")
        val file = outputFile ?: throw IllegalStateException("Recording file missing.")
        val durationMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(300L)
        recorder = null
        outputFile = null
        try {
            mr.stop()
        } catch (e: Exception) {
            file.delete()
            throw IllegalStateException("Recording was too short. Hold or record longer.", e)
        } finally {
            runCatching { mr.release() }
        }
        if (!file.exists() || file.length() == 0L) {
            file.delete()
            throw IllegalStateException("Recording failed to save audio.")
        }
        if (file.length() > MediaStorageHelper.MAX_AUDIO_BYTES) {
            file.delete()
            throw IllegalArgumentException("Voice message exceeds maximum allowed size.")
        }
        VoiceRecordingResult(
            uri = Uri.fromFile(file).toString(),
            file = file,
            durationMs = durationMs,
            fileSizeBytes = file.length(),
        )
    }

    fun cancelRecording() {
        val mr = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        runCatching { file?.delete() }
    }

    fun currentElapsedMs(): Long =
        if (recorder == null) 0L else (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
}

/**
 * Safe MediaPlayer controller for playing voice messages inside VibeGram chats.
 */
class VoicePlaybackController {
    private var player: MediaPlayer? = null
    var activeMessageId: String? = null
        private set

    fun play(
        context: Context,
        messageId: String,
        mediaUri: String,
        onPrepared: (durationMs: Int) -> Unit = {},
        onComplete: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        stop()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(context, Uri.parse(mediaUri))
                setOnPreparedListener {
                    activeMessageId = messageId
                    onPrepared(it.duration.coerceAtLeast(0))
                    it.start()
                }
                setOnCompletionListener {
                    stop()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onError("Unable to play voice message.")
                    true
                }
                prepareAsync()
            }
            player = mp
        }.onFailure {
            stop()
            onError(it.message ?: "Unable to play voice message.")
        }
    }

    fun pause() {
        runCatching { if (player?.isPlaying == true) player?.pause() }
    }

    fun resume() {
        runCatching { player?.start() }
    }

    fun seekTo(positionMs: Int) {
        runCatching { player?.seekTo(positionMs.coerceAtLeast(0)) }
    }

    fun currentPositionMs(): Int =
        runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)

    fun durationMs(): Int =
        runCatching { player?.duration ?: 0 }.getOrDefault(0)

    fun isPlaying(): Boolean =
        runCatching { player?.isPlaying == true }.getOrDefault(false)

    fun stop() {
        val mp = player
        player = null
        activeMessageId = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
    }
}

fun formatAudioDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
