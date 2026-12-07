package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Authentic 8-bit Chiptune synthesizer using square wave, triangle wave, and noise PCM synthesis.
 * Runs asynchronously on Dispatchers.Default so UI & particle frame rate remain completely smooth.
 */
class ChiptuneAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile
    var isMuted: Boolean = false

    private val sampleRate = 22050

    fun playBlip() = playSequence(listOf(ToneNote(784f, 0.045f, WaveType.SQUARE, 0.16f)))

    fun playHit() = playSequence(
        listOf(
            ToneNote(220f, 0.04f, WaveType.NOISE, 0.24f),
            ToneNote(140f, 0.06f, WaveType.SQUARE, 0.22f, endFreq = 75f)
        )
    )

    fun playCrit() = playSequence(
        listOf(
            ToneNote(620f, 0.04f, WaveType.SQUARE, 0.22f, endFreq = 980f),
            ToneNote(310f, 0.06f, WaveType.NOISE, 0.26f),
            ToneNote(1180f, 0.09f, WaveType.SQUARE, 0.20f)
        )
    )

    fun playRingRise() = playSequence(
        listOf(
            ToneNote(392f, 0.055f, WaveType.SQUARE, 0.20f),
            ToneNote(523f, 0.055f, WaveType.SQUARE, 0.21f),
            ToneNote(659f, 0.065f, WaveType.SQUARE, 0.22f),
            ToneNote(1046f, 0.14f, WaveType.TRIANGLE, 0.25f)
        )
    )

    fun playRingShatter() = playSequence(
        listOf(
            ToneNote(880f, 0.05f, WaveType.SQUARE, 0.24f, endFreq = 180f),
            ToneNote(260f, 0.16f, WaveType.NOISE, 0.30f),
            ToneNote(130f, 0.18f, WaveType.TRIANGLE, 0.28f, endFreq = 55f)
        )
    )

    fun playLevelUp() = playSequence(
        listOf(
            ToneNote(523f, 0.07f, WaveType.SQUARE, 0.20f),
            ToneNote(659f, 0.07f, WaveType.SQUARE, 0.20f),
            ToneNote(784f, 0.07f, WaveType.SQUARE, 0.22f),
            ToneNote(1046f, 0.22f, WaveType.SQUARE, 0.24f)
        )
    )

    fun playVictory() = playSequence(
        listOf(
            ToneNote(523f, 0.08f, WaveType.SQUARE, 0.20f),
            ToneNote(659f, 0.08f, WaveType.SQUARE, 0.20f),
            ToneNote(784f, 0.08f, WaveType.SQUARE, 0.22f),
            ToneNote(659f, 0.06f, WaveType.SQUARE, 0.18f),
            ToneNote(1046f, 0.26f, WaveType.SQUARE, 0.24f)
        )
    )

    fun playFail() = playSequence(
        listOf(
            ToneNote(311f, 0.10f, WaveType.SQUARE, 0.20f),
            ToneNote(277f, 0.10f, WaveType.SQUARE, 0.20f),
            ToneNote(220f, 0.20f, WaveType.TRIANGLE, 0.22f, endFreq = 130f)
        )
    )

    private enum class WaveType { SQUARE, TRIANGLE, NOISE }

    private data class ToneNote(
        val freq: Float,
        val durationSec: Float,
        val wave: WaveType,
        val volume: Float,
        val endFreq: Float = freq
    )

    private fun playSequence(notes: List<ToneNote>) {
        if (isMuted) return
        scope.launch {
            try {
                val totalSamples = notes.sumOf { (it.durationSec * sampleRate).toInt().coerceAtLeast(1) }
                val pcm = ShortArray(totalSamples)
                var cursor = 0
                var lfsr = 0xACE1

                for (note in notes) {
                    val count = (note.durationSec * sampleRate).toInt().coerceAtLeast(1)
                    var phase = 0.0
                    for (i in 0 until count) {
                        val t = i.toFloat() / count
                        val curFreq = note.freq + (note.endFreq - note.freq) * t
                        phase += curFreq / sampleRate
                        val env = (1f - t * 0.72f).coerceIn(0f, 1f)
                        val rawSample = when (note.wave) {
                            WaveType.SQUARE -> if ((phase % 1.0) < 0.5) 1f else -1f
                            WaveType.TRIANGLE -> {
                                val p = (phase % 1.0).toFloat()
                                1f - 4f * abs(p - 0.5f)
                            }
                            WaveType.NOISE -> {
                                if (i % 3 == 0) {
                                    val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                                    lfsr = (lfsr shr 1) or (bit shl 15)
                                }
                                if ((lfsr and 1) == 1) 1f else -1f
                            }
                        }
                        val sampleVal = (rawSample * note.volume * env * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        if (cursor < totalSamples) {
                            pcm[cursor++] = sampleVal.toShort()
                        }
                    }
                }

                val byteCount = pcm.size * 2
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
                    .setBufferSizeInBytes(byteCount.coerceAtLeast(1024))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val sleepMs = ((totalSamples.toFloat() / sampleRate) * 1000f).toLong() + 50L
                kotlinx.coroutines.delay(sleepMs)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                // Gracefully ignore audio errors on headless/emulator devices
            }
        }
    }
}
