package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.MusicTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Continuous cinematic orchestral fantasy soundtrack engine.
 * Synthesizes warm layered stereo strings, royal horn swells, shimmering harp
 * arpeggios, expressive melody, and hall reverb smoothly across tracks and
 * kingdom keys — zero abrupt loops or repetitive short sound effects.
 */
class RoyalMusicEngine {
    private val sampleRate = 22050
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null

    @Volatile var targetTrack: MusicTrack = MusicTrack.MAIN_MENU
    @Volatile var baseMidi: Int = 50 // D3 (Royal Golden Palace default)
    @Volatile var musicVolume: Float = 0.62f
    @Volatile var muted: Boolean = false
    @Volatile var enabled: Boolean = true

    private var smoothGain = 0f

    // Track-specific minor/fantasy chord progressions (semitone offsets from tonic)
    private val menuChords = arrayOf(
        intArrayOf(0, 3, 7, 10),   // Dm7
        intArrayOf(-4, 0, 3, 7),   // Bbmaj7
        intArrayOf(-9, -5, -2, 3), // Fmaj7
        intArrayOf(-2, 2, 5, 10)   // Csus/C
    )
    private val arenaChords = arrayOf(
        intArrayOf(0, 3, 7, 12),   // i
        intArrayOf(-5, -2, 3, 7),  // VI/iv
        intArrayOf(-4, 0, 3, 7),   // VI
        intArrayOf(-5, -1, 2, 7)   // V7 tension
    )
    private val victoryChords = arrayOf(
        intArrayOf(0, 4, 7, 11),   // Imaj7
        intArrayOf(5, 9, 12, 16),  // IVmaj7
        intArrayOf(7, 11, 14, 19), // V
        intArrayOf(0, 4, 7, 12)    // I triumphant
    )
    private val eliminationChords = arrayOf(
        intArrayOf(0, 3, 7, 10),
        intArrayOf(-7, -4, 0, 3),
        intArrayOf(-5, -2, 2, 5),
        intArrayOf(-1, 2, 5, 9)
    )
    private val melodyScale = intArrayOf(0, 2, 3, 5, 7, 8, 10, 12, 14, 15, 19)

    fun start() {
        if (running.getAndSet(true)) return
        thread = Thread({ renderLoop() }, "RoyalMusicEngine").apply {
            priority = Thread.MIN_PRIORITY + 1
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running.set(false)
        thread?.join(350)
        thread = null
    }

    fun setWorldKey(midiRoot: Int) {
        baseMidi = midiRoot.coerceIn(45, 62)
    }

    private fun renderLoop() {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            running.set(false)
            return
        }

        val chunkFrames = 512
        val pcm = ShortArray(chunkFrames * 2)
        val reverbLenL = (sampleRate * 0.37f).toInt()
        val reverbLenR = (sampleRate * 0.43f).toInt()
        val delayL = FloatArray(reverbLenL)
        val delayR = FloatArray(reverbLenR)
        var dIdxL = 0
        var dIdxR = 0

        val stringPhasesL = DoubleArray(4)
        val stringPhasesR = DoubleArray(4)
        var bassPhase = 0.0
        var hornPhase = 0.0
        var melodyPhase = 0.0
        var harpPhase = 0.0
        var harpFreq = 440.0
        var harpEnv = 0.0
        var lastHarpStep = -1
        var melFreq = 440.0
        var currentMelFreq = 440.0
        var sampleCounter = 0L
        var lpL = 0.0
        var lpR = 0.0

        try {
            track.play()
            while (running.get()) {
                val targetGain = if (enabled && !muted) musicVolume.coerceIn(0f, 1f) * 0.56f else 0f
                val activeTrack = targetTrack
                val tempoScale = when (activeTrack) {
                    MusicTrack.MAIN_MENU -> 0.85
                    MusicTrack.ARENA -> 1.12
                    MusicTrack.VICTORY -> 1.0
                    MusicTrack.ELIMINATION -> 0.65
                    MusicTrack.SPECIAL_EVENT -> 1.24
                }
                val chords = when (activeTrack) {
                    MusicTrack.MAIN_MENU -> menuChords
                    MusicTrack.ARENA -> arenaChords
                    MusicTrack.VICTORY -> victoryChords
                    MusicTrack.ELIMINATION -> eliminationChords
                    MusicTrack.SPECIAL_EVENT -> victoryChords
                }
                val barSec = 4.2 / tempoScale
                val root = baseMidi

                for (i in 0 until chunkFrames) {
                    val t = sampleCounter.toDouble() / sampleRate.toDouble()
                    sampleCounter++
                    smoothGain += (targetGain - smoothGain) * 0.0006f

                    if (smoothGain < 0.0005f) {
                        pcm[i * 2] = 0
                        pcm[i * 2 + 1] = 0
                        continue
                    }

                    val totalBars = t / barSec
                    val barIdx = totalBars.toInt()
                    val barFrac = totalBars - barIdx
                    val chord = chords[barIdx % chords.size]

                    // 1. Lush warm orchestral string ensemble (detuned stereo voices)
                    var strL = 0.0
                    var strR = 0.0
                    val breath = 0.72 + 0.28 * sin(t * 0.55)
                    for (v in 0 until 4) {
                        val freq = midiToHz(root + chord[v] + if (v == 3) 12 else 0)
                        val detune = 1.0 + (v - 1.5) * 0.0028
                        val vib = 1.0 + 0.0022 * sin(t * 4.8 + v * 1.1)
                        stringPhasesL[v] += (2.0 * PI * freq * vib) / sampleRate
                        stringPhasesR[v] += (2.0 * PI * freq * detune * vib) / sampleRate
                        val sL = sin(stringPhasesL[v]) * 0.65 + sin(stringPhasesL[v] * 2.0) * 0.22 + sin(stringPhasesL[v] * 3.0) * 0.08
                        val sR = sin(stringPhasesR[v]) * 0.65 + sin(stringPhasesR[v] * 2.0) * 0.22 + sin(stringPhasesR[v] * 3.0) * 0.08
                        val pan = (v.toDouble() / 3.0) * 0.5 + 0.25
                        strL += sL * (1.0 - pan * 0.45)
                        strR += sR * (0.55 + pan * 0.45)
                    }
                    strL *= 0.14 * breath
                    strR *= 0.14 * breath

                    // 2. Deep royal contrabass / cello pedal
                    val bassHz = midiToHz(root + chord[0] - 12)
                    bassPhase += (2.0 * PI * bassHz) / sampleRate
                    val bass = (sin(bassPhase) * 0.8 + sin(bassPhase * 2.0) * 0.2) * 0.19 * (0.85 + 0.15 * sin(t * 0.9))

                    // 3. Noble French horn swell on mid-bar
                    val hornHz = midiToHz(root + chord[2])
                    hornPhase += (2.0 * PI * hornHz) / sampleRate
                    val hornEnv = sin(barFrac * PI).pow(1.4) * (if (activeTrack == MusicTrack.ELIMINATION) 0.06 else 0.12)
                    val horn = (sin(hornPhase) * 0.72 + sin(hornPhase * 2.0) * 0.22 + sin(hornPhase * 3.0) * 0.06) * hornEnv

                    // 4. Celestial harp arpeggios
                    val harpStep = (totalBars * 6.0).toInt()
                    if (harpStep != lastHarpStep) {
                        lastHarpStep = harpStep
                        val noteOffset = chord[harpStep % chord.size] + if ((harpStep / 4) % 2 == 0) 12 else 24
                        harpFreq = midiToHz(root + noteOffset)
                        harpEnv = if (activeTrack == MusicTrack.ELIMINATION) 0.08 else 0.14
                    }
                    harpEnv *= 0.99968
                    harpPhase += (2.0 * PI * harpFreq) / sampleRate
                    val harp = (sin(harpPhase) * 0.75 + sin(harpPhase * 2.0) * 0.25) * harpEnv

                    // 5. Slow-breathing expressive royal flute/violin melody
                    val melIdx = (barIdx * 3 + (barFrac * 2.0).toInt()) % melodyScale.size
                    val melOctave = if (activeTrack == MusicTrack.VICTORY) 24 else 12
                    melFreq = midiToHz(root + melOctave + melodyScale[(melIdx + (barIdx / 4)) % melodyScale.size])
                    currentMelFreq += (melFreq - currentMelFreq) * 0.0014
                    melodyPhase += (2.0 * PI * currentMelFreq * (1.0 + 0.003 * sin(t * 5.2))) / sampleRate
                    val melEnv = (0.4 + 0.6 * sin((barFrac * 2.0 % 1.0) * PI).pow(0.85)) *
                        (if (activeTrack == MusicTrack.MAIN_MENU) 0.11 else 0.09)
                    val melody = (sin(melodyPhase) * 0.8 + sin(melodyPhase * 2.0) * 0.16) * melEnv

                    // Combine + gentle low-pass warmth
                    val dryL = strL + bass + horn * 0.9 + harp * 1.1 + melody * 0.85
                    val dryR = strR + bass + horn * 1.1 + harp * 0.75 + melody * 1.05

                    lpL += (dryL - lpL) * 0.26
                    lpR += (dryR - lpR) * 0.26

                    // Palace hall stereo reverb tail
                    val wetL = delayL[dIdxL].toDouble()
                    val wetR = delayR[dIdxR].toDouble()
                    delayL[dIdxL] = (lpL + wetR * 0.42).toFloat()
                    delayR[dIdxR] = (lpR + wetL * 0.40).toFloat()
                    dIdxL = (dIdxL + 1) % reverbLenL
                    dIdxR = (dIdxR + 1) % reverbLenR

                    val outL = tanh((lpL * 0.78 + wetL * 0.34) * smoothGain) * 0.88
                    val outR = tanh((lpR * 0.78 + wetR * 0.34) * smoothGain) * 0.88
                    pcm[i * 2] = (outL * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                    pcm[i * 2 + 1] = (outR * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                }
                track.write(pcm, 0, pcm.size)
            }
        } catch (_: Exception) {
            // Audio output gracefully terminated
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)
}
