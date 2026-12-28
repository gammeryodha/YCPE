package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Lightweight procedural retro PCM sound generator (no external audio files needed).
 */
class SoundManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    var enabled: Boolean = true

    fun playClick() {
        if (!enabled) return
        playTone(startHz = 560f, endHz = 420f, durationMs = 45, volume = 0.16f)
    }

    fun playBreakBlock() {
        if (!enabled) return
        playTone(startHz = 260f, endHz = 95f, durationMs = 95, volume = 0.24f, noisy = true)
    }

    fun playPlaceBlock() {
        if (!enabled) return
        playTone(startHz = 180f, endHz = 340f, durationMs = 70, volume = 0.22f)
    }

    fun playWorldReady() {
        if (!enabled) return
        playTone(startHz = 392f, endHz = 587f, durationMs = 150, volume = 0.18f)
    }

    fun playHurt() {
        if (!enabled) return
        playTone(startHz = 190f, endHz = 68f, durationMs = 160, volume = 0.30f, noisy = true)
    }

    fun playMobHit() {
        if (!enabled) return
        playTone(startHz = 340f, endHz = 140f, durationMs = 85, volume = 0.25f, noisy = true)
    }

    fun playHiss() {
        if (!enabled) return
        playTone(startHz = 820f, endHz = 1100f, durationMs = 240, volume = 0.16f, noisy = true)
    }

    fun playExplosion() {
        if (!enabled) return
        playTone(startHz = 140f, endHz = 36f, durationMs = 340, volume = 0.35f, noisy = true)
    }

    fun playEat() {
        if (!enabled) return
        playTone(startHz = 280f, endHz = 460f, durationMs = 90, volume = 0.20f)
    }

    fun playBowShoot() {
        if (!enabled) return
        playTone(startHz = 620f, endHz = 210f, durationMs = 110, volume = 0.22f, noisy = true)
    }

    fun playCraft() {
        if (!enabled) return
        playTone(startHz = 440f, endHz = 660f, durationMs = 120, volume = 0.22f)
    }

    fun playLeverFlip() {
        if (!enabled) return
        playTone(startHz = 520f, endHz = 780f, durationMs = 40, volume = 0.18f)
    }

    fun playPiston() {
        if (!enabled) return
        playTone(startHz = 135f, endHz = 220f, durationMs = 110, volume = 0.24f, noisy = true)
    }

    fun playEnginePulse() {
        if (!enabled) return
        playTone(startHz = 110f, endHz = 165f, durationMs = 55, volume = 0.12f, noisy = true)
    }

    fun playPickup() {
        if (!enabled) return
        playTone(startHz = 520f, endHz = 1180f, durationMs = 55, volume = 0.19f)
    }

    fun playItemLand() {
        if (!enabled) return
        playTone(startHz = 155f, endHz = 92f, durationMs = 28, volume = 0.075f, noisy = true)
    }

    fun playSizzle() {
        if (!enabled) return
        playTone(startHz = 1400f, endHz = 620f, durationMs = 110, volume = 0.10f, noisy = true)
    }

    private fun playTone(
        startHz: Float,
        endHz: Float,
        durationMs: Int,
        volume: Float,
        noisy: Boolean = false
    ) {
        scope.launch {
            runCatching {
                val sampleRate = 22050
                val count = (sampleRate * durationMs) / 1000
                val samples = ShortArray(count)
                var phase = 0.0
                var noiseSeed = 1234567
                for (i in 0 until count) {
                    val t = i.toFloat() / count.coerceAtLeast(1)
                    val freq = startHz + (endHz - startHz) * t
                    phase += 2.0 * PI * freq / sampleRate
                    val env = (1f - t) * (1f - t)
                    val wave = if (noisy) {
                        noiseSeed = noiseSeed * 1664525 + 1013904223
                        val n = ((noiseSeed ushr 16) and 0xFFFF) / 32768f - 1f
                        (sin(phase).toFloat() * 0.45f + n * 0.55f)
                    } else {
                        if (sin(phase) >= 0) 0.7f else -0.7f // Crisp retro square wave
                    }
                    samples[i] = (wave * env * volume * Short.MAX_VALUE).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 40L)
                track.stop()
                track.release()
            }
        }
    }
}
