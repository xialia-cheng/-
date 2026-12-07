package com.example

import com.example.audio.AudioStyle
import com.example.audio.BgmMood
import com.example.audio.ChiptuneAudioEngine
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioEngineDspTest {

    private fun computeRms(samples: FloatArray): Double {
        if (samples.isEmpty()) return 0.0
        var sumSq = 0.0
        for (s in samples) {
            sumSq += s.toDouble() * s.toDouble()
        }
        return sqrt(sumSq / samples.size)
    }

    @Test
    fun `all 4 BGM moods in both styles produce audible distortion-free stereo PCM`() {
        val engine = ChiptuneAudioEngine(context = null)
        try {
            val frames = ChiptuneAudioEngine.SAMPLE_RATE // 1 second of stereo audio
            for (style in AudioStyle.entries) {
                for (mood in BgmMood.entries) {
                    val pcm = engine.renderBgmBlock(mood, style, frames)
                    assertEquals(frames * 2, pcm.size)
                    var peak = 0f
                    for (s in pcm) {
                        assertFalse("NaN sample in $mood/$style", s.isNaN())
                        assertTrue("Out-of-range sample $s in $mood/$style", s in -1f..1f)
                        val a = abs(s)
                        if (a > peak) peak = a
                    }
                    val rms = computeRms(pcm)
                    assertTrue("BGM $mood/$style too quiet (rms=$rms)", rms > 0.06)
                    assertTrue("BGM $mood/$style peak too low (peak=$peak)", peak > 0.15f)
                }
            }
        } finally {
            engine.release()
        }
    }

    @Test
    fun `jsfxr 8-bit synthesizer generates crisp audible stereo waveform with pitch shift`() {
        val engine = ChiptuneAudioEngine(context = null)
        try {
            val params = ChiptuneAudioEngine.JsfxrParams(
                wave = ChiptuneAudioEngine.Wave.SQUARE,
                baseFreq = 680f,
                freqSlide = -600f,
                arpTime = 0.05f,
                arpMult = 1.33f,
                attack = 0.002f,
                sustain = 0.05f,
                decay = 0.14f,
                dutyCycle = 0.35f,
                volume = 0.55f
            )
            val low = engine.renderJsfxrBuffer(params, pitchScale = 0.94f, pan = -0.2f)
            val high = engine.renderJsfxrBuffer(params, pitchScale = 1.06f, pan = 0.2f)
            assertEquals(low.size, high.size)
            assertTrue("jsfxr RMS should be clearly audible", computeRms(low) > 0.10)
            // Verify pitch jitter produces distinct waveform
            var diffSum = 0.0
            for (i in low.indices) diffSum += abs(low[i] - high[i]).toDouble()
            assertTrue("Pitch/pan jitter must produce distinct stereo waveforms", diffSum > 5.0)
        } finally {
            engine.release()
        }
    }

    @Test
    fun `layered voice synthesizer handles bitcrush explosion and FM shimmer cleanly`() {
        val engine = ChiptuneAudioEngine(context = null)
        try {
            val voices = listOf(
                ChiptuneAudioEngine.Voice(0.0f, 0.35f, 2600f, 220f, ChiptuneAudioEngine.Wave.BITCRUSH_NOISE, 0.58f, cutoff = 0.45f),
                ChiptuneAudioEngine.Voice(0.02f, 0.40f, 880f, 440f, ChiptuneAudioEngine.Wave.FM_BELL, 0.44f, fmRatio = 3.1f, fmDepth = 2.4f),
                ChiptuneAudioEngine.Voice(0.0f, 0.45f, 98f, 30f, ChiptuneAudioEngine.Wave.SINE, 0.68f)
            )
            val pcm = engine.renderVoiceBuffer(durationSec = 0.5f, echoMix = 0.34f, voices = voices)
            assertTrue("Explosion SFX RMS should be punchy", computeRms(pcm) > 0.12)
            for (s in pcm) {
                assertFalse(s.isNaN())
                assertTrue("Sample $s exceeds [-1, 1]", s in -1f..1f)
            }
        } finally {
            engine.release()
        }
    }

    @Test
    fun `stereo mixer clamps output safely and respects mute flag`() {
        val engine = ChiptuneAudioEngine(context = null)
        try {
            engine.bgmVolume = 0.85f
            engine.sfxVolume = 0.95f
            engine.setBgmMood(BgmMood.BOSS_EPIC)

            val block = FloatArray(2048 * 2)
            engine.mixOneBlock(block, 2048)
            assertTrue("Unmuted mixer must output audible BGM", computeRms(block) > 0.05)
            for (s in block) {
                assertTrue("Mixer sample $s out of bounds", s in -1f..1f)
            }

            engine.isMuted = true
            engine.mixOneBlock(block, 2048)
            assertEquals("Muted mixer must output silence", 0.0, computeRms(block), 1e-6)
        } finally {
            engine.release()
        }
    }
}
