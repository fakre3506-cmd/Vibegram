package com.example.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class LicensedMusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val mood: String,
    val durationMs: Long,
    val bpm: Int,
    val chordHz: List<Float>,
    val licenseLabel: String = "VibeGram Royalty-Free Original",
)

object LicensedMusicCatalog {
    val tracks: List<LicensedMusicTrack> = listOf(
        LicensedMusicTrack(
            id = "vg_sunset_lofi",
            title = "Sunset Rooftop Lo-Fi",
            artist = "VibeGram Sound Lab",
            mood = "Chill",
            durationMs = 45_000L,
            bpm = 82,
            chordHz = listOf(261.63f, 329.63f, 392.00f, 493.88f),
        ),
        LicensedMusicTrack(
            id = "vg_coral_pulse",
            title = "Coral Horizon",
            artist = "VibeGram Sound Lab",
            mood = "Upbeat",
            durationMs = 45_000L,
            bpm = 118,
            chordHz = listOf(293.66f, 369.99f, 440.00f, 587.33f),
        ),
        LicensedMusicTrack(
            id = "vg_midnight_synth",
            title = "Neon Midnight Drive",
            artist = "VibeGram Sound Lab",
            mood = "Synthwave",
            durationMs = 60_000L,
            bpm = 104,
            chordHz = listOf(220.00f, 261.63f, 329.63f, 440.00f),
        ),
        LicensedMusicTrack(
            id = "vg_morning_acoustic",
            title = "Morning Brew Breeze",
            artist = "VibeGram Sound Lab",
            mood = "Acoustic",
            durationMs = 45_000L,
            bpm = 92,
            chordHz = listOf(329.63f, 415.30f, 493.88f, 659.25f),
        ),
        LicensedMusicTrack(
            id = "vg_city_groove",
            title = "Velvet City Groove",
            artist = "VibeGram Sound Lab",
            mood = "Lo-Fi",
            durationMs = 60_000L,
            bpm = 96,
            chordHz = listOf(246.94f, 293.66f, 369.99f, 440.00f),
        ),
        LicensedMusicTrack(
            id = "vg_summer_bounce",
            title = "Golden Hour Bounce",
            artist = "VibeGram Sound Lab",
            mood = "Upbeat",
            durationMs = 45_000L,
            bpm = 122,
            chordHz = listOf(349.23f, 440.00f, 523.25f, 659.25f),
        ),
        LicensedMusicTrack(
            id = "vg_calm_waves",
            title = "Ocean Mist Ambient",
            artist = "VibeGram Sound Lab",
            mood = "Chill",
            durationMs = 60_000L,
            bpm = 72,
            chordHz = listOf(196.00f, 246.94f, 293.66f, 392.00f),
        ),
        LicensedMusicTrack(
            id = "vg_starlight_echo",
            title = "Starlight Echoes",
            artist = "VibeGram Sound Lab",
            mood = "Synthwave",
            durationMs = 45_000L,
            bpm = 110,
            chordHz = listOf(277.18f, 329.63f, 415.30f, 554.37f),
        ),
    )

    fun findById(id: String): LicensedMusicTrack? = tracks.firstOrNull { it.id == id }

    fun search(query: String): List<LicensedMusicTrack> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return tracks
        return tracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.mood.lowercase().contains(q)
        }
    }
}

/**
 * Lightweight, zero-dependency player for VibeGram's royalty-free synthesized tracks.
 * Plays clean harmonic chord loops with adjustable section offset and volume.
 * Safe no-op if audio hardware is unavailable (e.g., headless unit tests).
 */
class StoryMusicPreviewPlayer {
    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null
    @Volatile
    private var currentVolume: Float = 0.8f

    fun updateVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        runCatching { audioTrack?.setVolume(currentVolume) }
    }

    fun start(
        scope: CoroutineScope,
        track: LicensedMusicTrack,
        startMs: Long = 0L,
        volume: Float = 0.8f,
    ) {
        stop()
        currentVolume = volume.coerceIn(0f, 1f)
        playJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22_050
            val minBuf = runCatching {
                AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            }.getOrDefault(0)
            if (minBuf <= 0) return@launch

            val trackPlayer = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, sampleRate))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            audioTrack = trackPlayer
            runCatching {
                trackPlayer.setVolume(currentVolume)
                trackPlayer.play()
                val beatSamples = ((60.0 / track.bpm.coerceAtLeast(60)) * sampleRate).toInt().coerceAtLeast(1)
                val chunk = ShortArray(2048)
                var sampleIndex = ((startMs / 1000.0) * sampleRate).toLong().coerceAtLeast(0L)
                while (isActive) {
                    for (i in chunk.indices) {
                        val t = (sampleIndex + i).toDouble() / sampleRate
                        val step = ((sampleIndex + i) / beatSamples).toInt()
                        val chordIdx = step % track.chordHz.size
                        val noteLocal = ((sampleIndex + i) % beatSamples).toDouble() / beatSamples
                        val envelope = exp(-noteLocal * 3.0) * 0.65 + 0.35
                        val root = track.chordHz[chordIdx].toDouble()
                        val fifth = root * 1.5
                        val pad = 0.52 * sin(2.0 * PI * root * t) +
                            0.28 * sin(2.0 * PI * fifth * t) +
                            0.14 * sin(2.0 * PI * (root * 0.5) * t)
                        val softSample = (pad * envelope * currentVolume * 0.35 * Short.MAX_VALUE)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        chunk[i] = softSample.toShort()
                    }
                    sampleIndex += chunk.size
                    trackPlayer.write(chunk, 0, chunk.size)
                }
            }
            runCatching {
                trackPlayer.stop()
                trackPlayer.release()
            }
            if (audioTrack === trackPlayer) audioTrack = null
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        val t = audioTrack
        audioTrack = null
        if (t != null) {
            runCatching {
                t.pause()
                t.flush()
                t.release()
            }
        }
    }
}
