package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class RoyalSfxEngine {
    private val executor = Executors.newSingleThreadExecutor()
    private val sampleRate = 22050

    @Volatile var sfxVolume: Float = 0.78f
    @Volatile var muted: Boolean = false

    fun playGemChime(royalRelic: Boolean) {
        if (muted || sfxVolume <= 0.01f) return
        if (royalRelic) {
            playChord(floatArrayOf(587.33f, 739.99f, 880f, 1174.66f), 0.34f, 0.28f)
        } else {
            playTone(659.25f, 880f, 0.14f, 0.18f)
        }
    }

    fun playCrownFanfare() {
        if (muted || sfxVolume <= 0.01f) return
        playChord(floatArrayOf(293.66f, 440f, 587.33f, 739.99f, 880f), 0.58f, 0.32f)
    }

    fun playEliminationGong() {
        if (muted || sfxVolume <= 0.01f) return
        playTone(146.83f, 92.5f, 0.55f, 0.36f)
    }

    fun playRoyalTick() {
        if (muted || sfxVolume <= 0.01f) return
        playTone(523.25f, 659.25f, 0.06f, 0.12f)
    }

    private fun playTone(fStart: Float, fEnd: Float, durSec: Float, amp: Float) {
        val vol = (sfxVolume * amp).coerceIn(0f, 0.7f)
        executor.execute {
            val frames = (sampleRate * durSec).toInt()
            val pcm = ShortArray(frames)
            var phase = 0.0
            for (i in 0 until frames) {
                val p = i.toFloat() / frames
                val f = fStart + (fEnd - fStart) * p
                phase += (2.0 * PI * f) / sampleRate
                val env = (1.0f - p) * exp(-p * 3.5f)
                pcm[i] = (sin(phase) * env * vol * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(pcm)
        }
    }

    private fun playChord(freqs: FloatArray, durSec: Float, amp: Float) {
        val vol = (sfxVolume * amp / freqs.size.coerceAtLeast(1)).coerceIn(0f, 0.6f)
        executor.execute {
            val frames = (sampleRate * durSec).toInt()
            val pcm = ShortArray(frames)
            for (i in 0 until frames) {
                val t = i.toDouble() / sampleRate
                val p = i.toFloat() / frames
                var sum = 0.0
                for (f in freqs) {
                    sum += sin(2.0 * PI * f * t)
                }
                val env = exp(-p * 2.8f) * (p * 18f).coerceAtMost(1f)
                pcm[i] = (sum * env * vol * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(pcm)
        }
    }

    private fun playPcm(pcm: ShortArray) {
        try {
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
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L / sampleRate) + 40L)
            track.stop()
            track.release()
        } catch (_: Exception) {
        }
    }

    fun release() {
        executor.shutdownNow()
    }
}
