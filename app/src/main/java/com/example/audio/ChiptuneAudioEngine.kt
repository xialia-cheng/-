package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.ElementType
import com.example.model.GameDifficulty
import com.example.model.RingTier
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * 44.1kHz Polyphonic Fantasy & Douluo Spirit Ring Audio Engine.
 * Features:
 * - Multi-voice polyphonic PCM mixing with smooth ADSR envelopes, soft-clipping, and shimmer echo tail
 * - 6 unique acoustic signatures for every Spirit Ring Tier (10yr White -> 1,000,000yr Divine Gold)
 * - 10 distinct elemental acoustic layers (Grass, Earth, Fire, Ice, Thunder, Wind, Metal, Poison, Light, Dark)
 * - Comprehensive game-wide SFX (UI jade taps, Awakening fanfare, Boss drums, Ring Shatter, Shield clang,
 *   Dodge swoosh, Forge anvil, Coin clinks, Status ticks, Campfire, God Ascension)
 * - Optional serene procedural Xianxia pentatonic ambient BGM loop (guzheng plucks + twilight pad)
 */
class ChiptuneAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bgmLock = Any()
    private val sfxSemaphore = Semaphore(8)

    @Volatile
    private var isBackgrounded: Boolean = false

    @Volatile
    var isMuted: Boolean = false
        set(value) {
            field = value
            if (value) stopBgm() else if (isBgmEnabled && !isBackgrounded) startBgm()
        }

    @Volatile
    var isBgmEnabled: Boolean = true
        set(value) {
            field = value
            if (value && !isMuted && !isBackgrounded) startBgm() else stopBgm()
        }

    @Volatile
    private var bgmJob: Job? = null
    private val sampleRate = 44100
    private val twoPi = 2.0 * PI
    private val lastCueTimes = ConcurrentHashMap<String, Long>()

    // =========================================================================
    // 1. UI & NAVIGATION AUDIO
    // =========================================================================

    fun playBlip() = playUiTap()

    fun playUiTap() = playLayered(
        durationSec = 0.085f,
        echoMix = 0.12f,
        voices = listOf(
            Voice(0.0f, 0.055f, 880f, 1046f, Wave.SINE, 0.18f, attack = 0.004f),
            Voice(0.0f, 0.045f, 1760f, 1760f, Wave.FM_BELL, 0.08f, fmRatio = 2.0f, fmDepth = 0.6f)
        )
    )

    fun playTabSwitch() = playLayered(
        durationSec = 0.13f,
        echoMix = 0.15f,
        voices = listOf(
            Voice(0.0f, 0.06f, 523f, 659f, Wave.TRIANGLE, 0.16f, attack = 0.005f),
            Voice(0.03f, 0.08f, 784f, 988f, Wave.SINE, 0.14f, attack = 0.006f),
            Voice(0.0f, 0.06f, 1400f, 2400f, Wave.LP_NOISE, 0.05f, cutoff = 0.25f)
        )
    )

    fun playSoulSelect(element: ElementType) {
        val base = when (element) {
            ElementType.GRASS -> 523.25f
            ElementType.EARTH -> 293.66f
            ElementType.FIRE -> 440.0f
            ElementType.ICE -> 880.0f
            ElementType.THUNDER -> 659.25f
            ElementType.WIND -> 783.99f
            ElementType.METAL -> 587.33f
            ElementType.POISON -> 369.99f
            ElementType.LIGHT -> 987.77f
            ElementType.DARK -> 246.94f
        }
        playLayered(
            durationSec = 0.28f,
            echoMix = 0.26f,
            voices = listOf(
                Voice(0.0f, 0.20f, base, base * 1.005f, Wave.FM_BELL, 0.22f, fmRatio = 2.4f, fmDepth = 1.1f),
                Voice(0.04f, 0.18f, base * 1.5f, base * 1.5f, Wave.SINE, 0.13f, attack = 0.01f)
            )
        )
    }

    fun playDifficultySelect(difficulty: GameDifficulty) {
        when (difficulty) {
            GameDifficulty.NORMAL -> playLayered(
                durationSec = 0.24f,
                echoMix = 0.22f,
                cueKey = "diff_select",
                voices = listOf(
                    Voice(0.00f, 0.18f, 523.25f, 659.25f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 0.9f),
                    Voice(0.05f, 0.16f, 783.99f, 783.99f, Wave.SINE, 0.14f)
                )
            )
            GameDifficulty.HARD -> playLayered(
                durationSec = 0.34f,
                echoMix = 0.26f,
                cueKey = "diff_select",
                voices = listOf(
                    Voice(0.00f, 0.22f, 293.66f, 293.66f, Wave.FM_BELL, 0.22f, fmRatio = 2.4f, fmDepth = 1.6f),
                    Voice(0.05f, 0.26f, 440.00f, 415.30f, Wave.SAW, 0.13f),
                    Voice(0.00f, 0.20f, 110.00f, 82.00f, Wave.SINE, 0.24f)
                )
            )
            GameDifficulty.SHURA -> playLayered(
                durationSec = 0.48f,
                echoMix = 0.32f,
                cueKey = "diff_select",
                voices = listOf(
                    Voice(0.00f, 0.40f, 78.0f, 46.0f, Wave.SINE, 0.36f, attack = 0.006f),
                    Voice(0.00f, 0.28f, 233.08f, 220.0f, Wave.FM_BELL, 0.24f, fmRatio = 3.41f, fmDepth = 2.6f),
                    Voice(0.04f, 0.24f, 311.13f, 293.66f, Wave.SAW, 0.14f),
                    Voice(0.00f, 0.20f, 900f, 220f, Wave.LP_NOISE, 0.16f, cutoff = 0.24f)
                )
            )
        }
    }

    fun playAwakeningFanfare() = playLayered(
        durationSec = 0.95f,
        echoMix = 0.34f,
        cueKey = "awakening",
        voices = listOf(
            Voice(0.00f, 0.45f, 146.83f, 146.83f, Wave.SINE, 0.22f, attack = 0.03f),
            Voice(0.00f, 0.24f, 293.66f, 293.66f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 1.2f),
            Voice(0.11f, 0.26f, 440.00f, 440.00f, Wave.FM_BELL, 0.21f, fmRatio = 2.0f, fmDepth = 1.2f),
            Voice(0.22f, 0.30f, 587.33f, 587.33f, Wave.FM_BELL, 0.22f, fmRatio = 2.5f, fmDepth = 1.4f),
            Voice(0.34f, 0.55f, 880.00f, 884.00f, Wave.FM_BELL, 0.25f, fmRatio = 3.0f, fmDepth = 1.0f),
            Voice(0.34f, 0.55f, 1174.66f, 1174.66f, Wave.SINE, 0.14f, attack = 0.02f),
            Voice(0.02f, 0.35f, 900f, 3600f, Wave.LP_NOISE, 0.09f, cutoff = 0.18f)
        )
    )

    // =========================================================================
    // 2. DEDICATED DOULUO SPIRIT RING SIGNATURE SOUNDS ("魂环专属音效")
    // =========================================================================

    /**
     * Plays the unmistakable acoustic voice of each of the 6 Spirit Ring Tiers.
     * Used when inspecting/selecting a ring in Ring Hall, hovering/tapping a dropped ring,
     * or summoning a ring's presence.
     */
    fun playSpiritRingResonance(tier: RingTier) {
        when (tier) {
            RingTier.TEN_YEAR -> playLayered(
                durationSec = 0.38f,
                echoMix = 0.30f,
                voices = listOf(
                    // Crisp airy jade wind-chime
                    Voice(0.00f, 0.26f, 1174.66f, 1178f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 0.8f),
                    Voice(0.06f, 0.25f, 1760.0f, 1760f, Wave.SINE, 0.12f, attack = 0.008f),
                    Voice(0.00f, 0.14f, 1800f, 2800f, Wave.LP_NOISE, 0.04f, cutoff = 0.22f)
                )
            )
            RingTier.HUNDRED_YEAR -> playLayered(
                durationSec = 0.48f,
                echoMix = 0.32f,
                voices = listOf(
                    // Bright golden bronze chime + warm harmonic fifth
                    Voice(0.00f, 0.32f, 587.33f, 587.33f, Wave.FM_BELL, 0.22f, fmRatio = 2.0f, fmDepth = 1.3f),
                    Voice(0.05f, 0.34f, 880.00f, 884.0f, Wave.FM_BELL, 0.20f, fmRatio = 2.5f, fmDepth = 1.1f),
                    Voice(0.10f, 0.32f, 1174.66f, 1174.66f, Wave.SINE, 0.14f, attack = 0.01f),
                    Voice(0.00f, 0.18f, 293.66f, 293.66f, Wave.TRIANGLE, 0.14f)
                )
            )
            RingTier.THOUSAND_YEAR -> playLayered(
                durationSec = 0.60f,
                echoMix = 0.38f,
                voices = listOf(
                    // Mystical amethyst bell chord + ethereal ascending sweep
                    Voice(0.00f, 0.45f, 164.81f, 164.81f, Wave.SINE, 0.18f, attack = 0.02f),
                    Voice(0.00f, 0.36f, 659.25f, 662f, Wave.FM_BELL, 0.22f, fmRatio = 2.75f, fmDepth = 1.6f),
                    Voice(0.06f, 0.38f, 987.77f, 992f, Wave.FM_BELL, 0.19f, fmRatio = 2.0f, fmDepth = 1.2f),
                    Voice(0.13f, 0.42f, 1479.98f, 1485f, Wave.SINE, 0.15f, attack = 0.015f),
                    Voice(0.00f, 0.26f, 600f, 2400f, Wave.LP_NOISE, 0.07f, cutoff = 0.20f)
                )
            )
            RingTier.TEN_THOUSAND_YEAR -> playLayered(
                durationSec = 0.72f,
                echoMix = 0.34f,
                voices = listOf(
                    // Deep ominous obsidian sub-bass thrum + dark serrated iron metallic resonance!
                    Voice(0.00f, 0.58f, 68f, 46f, Wave.SINE, 0.36f, attack = 0.015f),
                    Voice(0.00f, 0.50f, 110f, 98f, Wave.SAW, 0.12f, attack = 0.02f),
                    Voice(0.02f, 0.44f, 261.63f, 255f, Wave.FM_BELL, 0.22f, fmRatio = 3.41f, fmDepth = 2.4f),
                    Voice(0.08f, 0.46f, 311.13f, 308f, Wave.FM_BELL, 0.17f, fmRatio = 1.414f, fmDepth = 1.8f),
                    Voice(0.00f, 0.32f, 400f, 140f, Wave.LP_NOISE, 0.12f, cutoff = 0.14f)
                )
            )
            RingTier.HUNDRED_THOUSAND_YEAR -> playLayered(
                durationSec = 0.85f,
                echoMix = 0.42f,
                voices = listOf(
                    // Imperial crimson dragon-gong impact + blazing resonant fifth chord!
                    Voice(0.00f, 0.65f, 88f, 52f, Wave.SINE, 0.38f, attack = 0.008f),
                    Voice(0.00f, 0.24f, 800f, 220f, Wave.LP_NOISE, 0.22f, cutoff = 0.26f),
                    Voice(0.02f, 0.60f, 220.0f, 221.5f, Wave.FM_BELL, 0.25f, fmRatio = 2.41f, fmDepth = 2.6f),
                    Voice(0.06f, 0.62f, 329.63f, 331f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 1.8f),
                    Voice(0.11f, 0.64f, 659.25f, 664f, Wave.FM_BELL, 0.22f, fmRatio = 3.0f, fmDepth = 1.5f),
                    Voice(0.17f, 0.60f, 987.77f, 992f, Wave.SINE, 0.15f, attack = 0.02f)
                )
            )
            RingTier.MILLION_YEAR -> playLayered(
                durationSec = 1.05f,
                echoMix = 0.46f,
                voices = listOf(
                    // Celestial golden cathedral choir + shimmering octave pentatonic cascade!
                    Voice(0.00f, 0.85f, 65.41f, 65.41f, Wave.SINE, 0.32f, attack = 0.02f),
                    Voice(0.00f, 0.72f, 261.63f, 262.5f, Wave.FM_BELL, 0.24f, fmRatio = 2.0f, fmDepth = 1.8f),
                    Voice(0.05f, 0.68f, 392.00f, 393f, Wave.FM_BELL, 0.21f, fmRatio = 2.0f, fmDepth = 1.5f),
                    Voice(0.11f, 0.66f, 523.25f, 525f, Wave.FM_BELL, 0.22f, fmRatio = 2.5f, fmDepth = 1.6f),
                    Voice(0.18f, 0.62f, 659.25f, 661f, Wave.FM_BELL, 0.19f, fmRatio = 3.0f, fmDepth = 1.4f),
                    Voice(0.25f, 0.65f, 1046.50f, 1050f, Wave.SINE, 0.18f, attack = 0.015f),
                    Voice(0.32f, 0.68f, 1567.98f, 1572f, Wave.FM_BELL, 0.16f, fmRatio = 2.0f, fmDepth = 0.9f)
                )
            )
        }
    }

    /**
     * Mystical sound played when a slain Soul Beast condenses its floating Spirit Ring on RingAbsorbScreen.
     */
    fun playRingDropCondense(tier: RingTier) {
        val baseFreq = when (tier) {
            RingTier.TEN_YEAR -> 660f
            RingTier.HUNDRED_YEAR -> 587f
            RingTier.THOUSAND_YEAR -> 523f
            RingTier.TEN_THOUSAND_YEAR -> 220f
            RingTier.HUNDRED_THOUSAND_YEAR -> 330f
            RingTier.MILLION_YEAR -> 440f
        }
        playLayered(
            durationSec = 0.78f,
            echoMix = 0.40f,
            voices = listOf(
                Voice(0.00f, 0.32f, 220f, baseFreq * 1.5f, Wave.SINE, 0.16f, attack = 0.04f),
                Voice(0.00f, 0.30f, 300f, 2200f, Wave.LP_NOISE, 0.08f, cutoff = 0.18f),
                Voice(0.18f, 0.52f, baseFreq, baseFreq * 1.006f, Wave.FM_BELL, 0.25f, fmRatio = 2.5f, fmDepth = 1.8f),
                Voice(0.24f, 0.50f, baseFreq * 1.5f, baseFreq * 1.51f, Wave.FM_BELL, 0.19f, fmRatio = 2.0f, fmDepth = 1.2f),
                Voice(0.18f, 0.45f, if (tier == RingTier.TEN_THOUSAND_YEAR) 60f else 110f, 52f, Wave.SINE, 0.24f)
            )
        )
    }

    /**
     * Signature 2-Layer Spirit Skill Cast Audio:
     * Layer A = Ring Tier serrated spin-up + tier harmonic chime
     * Layer B = Element-specific acoustic burst (Fire roar, Ice shatter, Thunder zap, Metal sword ring, etc.)
     */
    fun playRingSkillCast(tier: RingTier, element: ElementType, isCrit: Boolean) {
        val voices = mutableListOf<Voice>()

        // --- LAYER A: SPIRIT RING TIER IGNITION + SERRATED GEAR SPIN-UP ---
        val ringPitch = when (tier) {
            RingTier.TEN_YEAR -> 880f
            RingTier.HUNDRED_YEAR -> 740f
            RingTier.THOUSAND_YEAR -> 622f
            RingTier.TEN_THOUSAND_YEAR -> 246f
            RingTier.HUNDRED_THOUSAND_YEAR -> 330f
            RingTier.MILLION_YEAR -> 523f
        }
        // Metallic serrated spin acceleration
        voices += Voice(0.00f, 0.16f, ringPitch * 0.75f, ringPitch * 1.55f, Wave.FM_BELL, 0.19f, fmRatio = 3.2f, fmDepth = 1.5f)
        if (tier.ordinal >= RingTier.TEN_THOUSAND_YEAR.ordinal) {
            // Heavy resonant sub-pulse for 10,000yr+ black/red/gold rings
            voices += Voice(0.00f, 0.34f, 82f, 44f, Wave.SINE, 0.32f, attack = 0.006f)
        }

        // --- LAYER B: ELEMENTAL SIGNATURE SOUND (starts at 0.07s right as ring flashes!) ---
        when (element) {
            ElementType.GRASS -> {
                // Whipping vine lash + natural emerald flute harmonic
                voices += Voice(0.06f, 0.14f, 950f, 2400f, Wave.LP_NOISE, 0.14f, cutoff = 0.28f)
                voices += Voice(0.09f, 0.22f, 587f, 880f, Wave.TRIANGLE, 0.20f)
                voices += Voice(0.14f, 0.24f, 1175f, 1046f, Wave.SINE, 0.14f)
            }
            ElementType.EARTH -> {
                // Seismic ground slam + deep tumbling stone crunch
                voices += Voice(0.06f, 0.36f, 110f, 36f, Wave.SINE, 0.38f, attack = 0.005f)
                voices += Voice(0.06f, 0.26f, 300f, 70f, Wave.LP_NOISE, 0.26f, cutoff = 0.14f)
                voices += Voice(0.08f, 0.18f, 140f, 62f, Wave.SAW, 0.14f)
            }
            ElementType.FIRE -> {
                // Explosive flame ignition whoosh + blazing heat roar
                voices += Voice(0.05f, 0.34f, 400f, 1800f, Wave.LP_NOISE, 0.24f, cutoff = 0.24f)
                voices += Voice(0.08f, 0.26f, 240f, 95f, Wave.SAW, 0.16f)
                voices += Voice(0.06f, 0.22f, 120f, 58f, Wave.SINE, 0.28f)
            }
            ElementType.ICE -> {
                // Sparkling frost crystallization + shattering crystal shards
                voices += Voice(0.06f, 0.20f, 1760f, 2637f, Wave.FM_BELL, 0.22f, fmRatio = 3.5f, fmDepth = 2.0f)
                voices += Voice(0.11f, 0.24f, 2349f, 1975f, Wave.FM_BELL, 0.18f, fmRatio = 4.1f, fmDepth = 1.6f)
                voices += Voice(0.07f, 0.16f, 3200f, 4500f, Wave.LP_NOISE, 0.12f, cutoff = 0.45f)
            }
            ElementType.THUNDER -> {
                // High-voltage arc snap + cracking thunderclap
                voices += Voice(0.05f, 0.10f, 1600f, 420f, Wave.SQUARE, 0.18f)
                voices += Voice(0.08f, 0.09f, 2200f, 520f, Wave.SAW, 0.16f)
                voices += Voice(0.07f, 0.26f, 2800f, 300f, Wave.LP_NOISE, 0.24f, cutoff = 0.36f)
                voices += Voice(0.09f, 0.30f, 95f, 42f, Wave.SINE, 0.30f)
            }
            ElementType.WIND -> {
                // Razor gale sweep + agile dual blade slices
                voices += Voice(0.05f, 0.28f, 500f, 3400f, Wave.LP_NOISE, 0.18f, cutoff = 0.32f)
                voices += Voice(0.08f, 0.16f, 987f, 1480f, Wave.SINE, 0.16f)
                voices += Voice(0.15f, 0.18f, 1318f, 1975f, Wave.TRIANGLE, 0.14f)
            }
            ElementType.METAL -> {
                // Piercing steel sword-draw metallic clang + razor slash!
                voices += Voice(0.06f, 0.34f, 880f, 872f, Wave.FM_BELL, 0.25f, fmRatio = 3.73f, fmDepth = 3.2f)
                voices += Voice(0.07f, 0.22f, 1760f, 1200f, Wave.FM_BELL, 0.18f, fmRatio = 2.41f, fmDepth = 2.4f)
                voices += Voice(0.06f, 0.10f, 2600f, 900f, Wave.LP_NOISE, 0.16f, cutoff = 0.40f)
            }
            ElementType.POISON -> {
                // Bubbling venomous hiss + eerie descending warble
                voices += Voice(0.06f, 0.26f, 1400f, 600f, Wave.LP_NOISE, 0.16f, cutoff = 0.22f)
                voices += Voice(0.07f, 0.18f, 466f, 293f, Wave.FM_BELL, 0.20f, fmRatio = 1.65f, fmDepth = 2.2f)
                voices += Voice(0.14f, 0.20f, 370f, 233f, Wave.SAW, 0.11f)
            }
            ElementType.LIGHT -> {
                // Radiant solar chime chord + angelic upward shimmer
                voices += Voice(0.06f, 0.34f, 784f, 788f, Wave.FM_BELL, 0.22f, fmRatio = 2.0f, fmDepth = 1.1f)
                voices += Voice(0.10f, 0.34f, 1175f, 1180f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 0.9f)
                voices += Voice(0.15f, 0.36f, 1568f, 1574f, Wave.SINE, 0.16f)
            }
            ElementType.DARK -> {
                // Abyssal gravity collapse + dark void resonance
                voices += Voice(0.05f, 0.38f, 180f, 45f, Wave.SINE, 0.34f)
                voices += Voice(0.07f, 0.32f, 311f, 185f, Wave.FM_BELL, 0.22f, fmRatio = 1.414f, fmDepth = 2.5f)
                voices += Voice(0.06f, 0.26f, 700f, 160f, Wave.LP_NOISE, 0.15f, cutoff = 0.15f)
            }
        }

        // Extra crisp golden impact accent on Critical Hit!
        if (isCrit) {
            voices += Voice(0.12f, 0.22f, 1318f, 1975f, Wave.FM_BELL, 0.22f, fmRatio = 2.5f, fmDepth = 1.6f)
            voices += Voice(0.10f, 0.14f, 150f, 50f, Wave.SINE, 0.28f, attack = 0.004f)
        }

        playLayered(durationSec = 0.62f, echoMix = 0.30f, voices = voices)
    }

    fun playRingRise() = playSpiritRingResonance(RingTier.THOUSAND_YEAR)

    /**
     * Colossal Douluo "大须弥炸环" (Ring Shatter) sound:
     * Serrated gear overload spin -> crystalline glass fracture -> earth-shaking sub-bass blast!
     */
    fun playRingShatter(tier: RingTier = RingTier.HUNDRED_THOUSAND_YEAR) = playLayered(
        durationSec = 0.96f,
        echoMix = 0.36f,
        voices = listOf(
            // 1. Rapid serrated ring overload whine (0.00 - 0.14s)
            Voice(0.00f, 0.15f, 340f, 1480f, Wave.SAW, 0.18f, attack = 0.008f),
            Voice(0.00f, 0.15f, 680f, 2200f, Wave.FM_BELL, 0.18f, fmRatio = 3.1f, fmDepth = 2.2f),
            // 2. Crystalline shatter explosion (0.13s)
            Voice(0.13f, 0.42f, 3400f, 280f, Wave.LP_NOISE, 0.32f, cutoff = 0.48f, attack = 0.003f),
            Voice(0.14f, 0.28f, 2400f, 920f, Wave.FM_BELL, 0.22f, fmRatio = 4.3f, fmDepth = 3.0f),
            Voice(0.18f, 0.26f, 1850f, 640f, Wave.FM_BELL, 0.18f, fmRatio = 3.7f, fmDepth = 2.5f),
            // 3. Massive shockwave sub-boom
            Voice(0.13f, 0.68f, if (tier.ordinal >= RingTier.HUNDRED_THOUSAND_YEAR.ordinal) 105f else 90f, 30f, Wave.SINE, 0.42f, attack = 0.004f)
        )
    )

    fun playRingAbsorbSuccess(tier: RingTier) = playLayered(
        durationSec = 1.05f,
        echoMix = 0.42f,
        voices = listOf(
            // Energy gathering vortex -> radiant tier breakthrough chord!
            Voice(0.00f, 0.34f, 220f, 880f, Wave.SINE, 0.18f, attack = 0.03f),
            Voice(0.00f, 0.32f, 400f, 2600f, Wave.LP_NOISE, 0.10f, cutoff = 0.22f),
            Voice(0.26f, 0.68f, 130.81f, 130.81f, Wave.SINE, 0.28f, attack = 0.01f),
            Voice(0.26f, 0.65f, 523.25f, 525f, Wave.FM_BELL, 0.24f, fmRatio = 2.0f, fmDepth = 1.4f),
            Voice(0.34f, 0.62f, 659.25f, 661f, Wave.FM_BELL, 0.22f, fmRatio = 2.0f, fmDepth = 1.2f),
            Voice(0.42f, 0.60f, 783.99f, 786f, Wave.FM_BELL, 0.22f, fmRatio = 2.5f, fmDepth = 1.1f),
            Voice(0.50f, 0.55f, if (tier.ordinal >= RingTier.HUNDRED_THOUSAND_YEAR.ordinal) 1567.98f else 1046.5f, 1050f, Wave.FM_BELL, 0.25f, fmRatio = 2.0f, fmDepth = 1.0f)
        )
    )

    fun playRingAbsorbFail() = playLayered(
        durationSec = 0.68f,
        echoMix = 0.28f,
        voices = listOf(
            Voice(0.00f, 0.18f, 1600f, 420f, Wave.LP_NOISE, 0.22f, cutoff = 0.38f),
            Voice(0.02f, 0.30f, 349f, 233f, Wave.FM_BELL, 0.22f, fmRatio = 1.414f, fmDepth = 2.4f),
            Voice(0.14f, 0.45f, 110f, 48f, Wave.SINE, 0.32f)
        )
    )

    // =========================================================================
    // 3. COMBAT, EXPLORATION, ECONOMY & PROGRESSION AUDIO
    // =========================================================================

    fun playHit() = playBasicAttack(ElementType.METAL, isCrit = false)

    fun playCrit() = playBasicAttack(ElementType.METAL, isCrit = true)

    fun playBasicAttack(element: ElementType, isCrit: Boolean) = playLayered(
        durationSec = if (isCrit) 0.34f else 0.22f,
        echoMix = if (isCrit) 0.24f else 0.12f,
        voices = buildList {
            // Crisp swing whoosh + punchy impact thud
            add(Voice(0.00f, 0.08f, 1400f, 450f, Wave.LP_NOISE, 0.16f, cutoff = 0.34f))
            add(Voice(0.03f, 0.12f, 175f, 58f, Wave.SINE, 0.30f, attack = 0.003f))
            add(Voice(0.03f, 0.09f, if (element == ElementType.METAL) 920f else 540f, 240f, Wave.FM_BELL, 0.16f, fmRatio = 2.7f, fmDepth = 1.8f))
            if (isCrit) {
                add(Voice(0.06f, 0.22f, 1046f, 1568f, Wave.FM_BELL, 0.24f, fmRatio = 2.0f, fmDepth = 1.3f))
                add(Voice(0.04f, 0.16f, 130f, 44f, Wave.SINE, 0.32f, attack = 0.003f))
            }
        }
    )

    fun playEnemyHit(isSpecial: Boolean) = playLayered(
        durationSec = if (isSpecial) 0.48f else 0.26f,
        echoMix = 0.18f,
        voices = buildList {
            add(Voice(0.00f, 0.18f, if (isSpecial) 130f else 150f, 42f, Wave.SINE, 0.34f, attack = 0.004f))
            add(Voice(0.00f, 0.16f, 600f, 140f, Wave.LP_NOISE, 0.22f, cutoff = 0.20f))
            if (isSpecial) {
                add(Voice(0.02f, 0.34f, 185f, 92f, Wave.SAW, 0.18f))
                add(Voice(0.05f, 0.30f, 260f, 110f, Wave.FM_BELL, 0.16f, fmRatio = 1.414f, fmDepth = 2.2f))
            }
        }
    )

    fun playShieldBlock() = playLayered(
        durationSec = 0.32f,
        echoMix = 0.28f,
        voices = listOf(
            Voice(0.00f, 0.26f, 520f, 510f, Wave.FM_BELL, 0.24f, fmRatio = 2.76f, fmDepth = 2.2f),
            Voice(0.00f, 0.14f, 160f, 90f, Wave.SINE, 0.24f)
        )
    )

    fun playDodge() = playLayered(
        durationSec = 0.20f,
        echoMix = 0.18f,
        voices = listOf(
            Voice(0.00f, 0.15f, 600f, 2600f, Wave.LP_NOISE, 0.15f, cutoff = 0.30f),
            Voice(0.02f, 0.14f, 660f, 1320f, Wave.SINE, 0.14f)
        )
    )

    fun playHeal() = playLayered(
        durationSec = 0.56f,
        echoMix = 0.34f,
        voices = listOf(
            Voice(0.00f, 0.22f, 523.25f, 523.25f, Wave.TRIANGLE, 0.18f),
            Voice(0.07f, 0.24f, 659.25f, 659.25f, Wave.TRIANGLE, 0.18f),
            Voice(0.14f, 0.28f, 783.99f, 783.99f, Wave.FM_BELL, 0.19f, fmRatio = 2.0f, fmDepth = 0.8f),
            Voice(0.21f, 0.34f, 1046.50f, 1050f, Wave.SINE, 0.20f)
        )
    )

    fun playStatusTick(element: ElementType) {
        when (element) {
            ElementType.POISON -> playLayered(
                durationSec = 0.20f,
                echoMix = 0.16f,
                voices = listOf(
                    Voice(0.00f, 0.14f, 420f, 260f, Wave.FM_BELL, 0.15f, fmRatio = 1.6f, fmDepth = 1.6f),
                    Voice(0.04f, 0.12f, 1200f, 600f, Wave.LP_NOISE, 0.08f, cutoff = 0.22f)
                )
            )
            else -> playLayered(
                durationSec = 0.20f,
                echoMix = 0.14f,
                voices = listOf(
                    Voice(0.00f, 0.16f, 800f, 1900f, Wave.LP_NOISE, 0.12f, cutoff = 0.26f),
                    Voice(0.02f, 0.12f, 320f, 190f, Wave.SAW, 0.10f)
                )
            )
        }
    }

    fun playEncounterStart(isBoss: Boolean) = if (isBoss) {
        playLayered(
            durationSec = 0.88f,
            echoMix = 0.36f,
            voices = listOf(
                // Ominous Boss War-Drum + Brass Sting
                Voice(0.00f, 0.36f, 92f, 44f, Wave.SINE, 0.38f, attack = 0.005f),
                Voice(0.20f, 0.44f, 82f, 38f, Wave.SINE, 0.40f, attack = 0.005f),
                Voice(0.02f, 0.56f, 146.83f, 138.59f, Wave.SAW, 0.15f, attack = 0.03f),
                Voice(0.22f, 0.60f, 220.0f, 207.65f, Wave.FM_BELL, 0.22f, fmRatio = 2.4f, fmDepth = 2.2f)
            )
        )
    } else {
        playLayered(
            durationSec = 0.36f,
            echoMix = 0.22f,
            voices = listOf(
                Voice(0.00f, 0.16f, 293.66f, 293.66f, Wave.TRIANGLE, 0.18f),
                Voice(0.09f, 0.24f, 440.00f, 444f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 1.2f)
            )
        )
    }

    fun playEventDiscover() = playLayered(
        durationSec = 0.52f,
        echoMix = 0.34f,
        cueKey = "event_discover",
        voices = listOf(
            Voice(0.00f, 0.26f, 587.33f, 587.33f, Wave.FM_BELL, 0.18f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.10f, 0.28f, 739.99f, 739.99f, Wave.FM_BELL, 0.18f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.20f, 0.32f, 1174.66f, 1178f, Wave.SINE, 0.16f)
        )
    )

    /** Warm crackling campfire arrival sound (distinct from playHeal!). */
    fun playCampfireOpen() = playLayered(
        durationSec = 0.58f,
        echoMix = 0.30f,
        cueKey = "campfire_open",
        voices = listOf(
            Voice(0.00f, 0.48f, 220.0f, 220.0f, Wave.SINE, 0.16f, attack = 0.06f),
            Voice(0.04f, 0.44f, 329.63f, 329.63f, Wave.TRIANGLE, 0.12f, attack = 0.06f),
            Voice(0.00f, 0.12f, 1800f, 2600f, Wave.LP_NOISE, 0.10f, cutoff = 0.34f),
            Voice(0.18f, 0.10f, 2200f, 1400f, Wave.LP_NOISE, 0.09f, cutoff = 0.36f),
            Voice(0.32f, 0.14f, 1600f, 2400f, Wave.LP_NOISE, 0.07f, cutoff = 0.30f)
        )
    )

    /** Wooden lantern & curtain chime when stepping into the Black Market (distinct from playCoinBuy!). */
    fun playMerchantOpen() = playLayered(
        durationSec = 0.44f,
        echoMix = 0.28f,
        cueKey = "merchant_open",
        voices = listOf(
            Voice(0.00f, 0.16f, 440.0f, 438.0f, Wave.TRIANGLE, 0.18f, attack = 0.006f),
            Voice(0.09f, 0.22f, 659.25f, 656.0f, Wave.FM_BELL, 0.18f, fmRatio = 2.0f, fmDepth = 0.9f),
            Voice(0.18f, 0.22f, 587.33f, 585.0f, Wave.FM_BELL, 0.15f, fmRatio = 2.0f, fmDepth = 0.8f),
            Voice(0.00f, 0.14f, 800f, 1500f, Wave.LP_NOISE, 0.05f, cutoff = 0.20f)
        )
    )

    /** Ominous dissonant minor bell & dark rumble for Calamity / Negative Event triggers & bad outcomes. */
    fun playNegativeEvent() = playLayered(
        durationSec = 0.72f,
        echoMix = 0.34f,
        cueKey = "negative_event",
        voices = listOf(
            Voice(0.00f, 0.58f, 92.5f, 55.0f, Wave.SINE, 0.32f, attack = 0.015f),
            Voice(0.00f, 0.44f, 311.13f, 293.66f, Wave.FM_BELL, 0.22f, fmRatio = 1.414f, fmDepth = 2.2f),
            Voice(0.14f, 0.48f, 220.00f, 207.65f, Wave.FM_BELL, 0.20f, fmRatio = 1.414f, fmDepth = 2.0f),
            Voice(0.02f, 0.36f, 500f, 140f, Wave.LP_NOISE, 0.13f, cutoff = 0.16f)
        )
    )

    /** Urgent double war-horn danger sting for sudden Ambushes & Beast Tides! */
    fun playAmbushAlarm() = playLayered(
        durationSec = 0.68f,
        echoMix = 0.28f,
        cueKey = "ambush_alarm",
        voices = listOf(
            Voice(0.00f, 0.18f, 196.0f, 185.0f, Wave.SAW, 0.20f, attack = 0.006f),
            Voice(0.00f, 0.20f, 98.0f, 62.0f, Wave.SINE, 0.34f, attack = 0.005f),
            Voice(0.22f, 0.36f, 233.08f, 174.61f, Wave.SAW, 0.22f, attack = 0.006f),
            Voice(0.22f, 0.40f, 88.0f, 44.0f, Wave.SINE, 0.36f, attack = 0.005f),
            Voice(0.22f, 0.28f, 466.16f, 311.13f, Wave.FM_BELL, 0.19f, fmRatio = 2.75f, fmDepth = 2.2f)
        )
    )

    /** Crisp crystalline lock-down sound when an enemy skips a turn due to Freeze / Stun / Root. */
    fun playControlLocked() = playLayered(
        durationSec = 0.28f,
        echoMix = 0.22f,
        cueKey = "control_locked",
        voices = listOf(
            Voice(0.00f, 0.16f, 1480f, 1175f, Wave.FM_BELL, 0.18f, fmRatio = 3.5f, fmDepth = 1.8f),
            Voice(0.05f, 0.18f, 880f, 659f, Wave.TRIANGLE, 0.15f)
        )
    )

    /** Single cohesive majestic gong & celestial brass chord when launching a God Trial battle! */
    fun playGodTrialStart() = playLayered(
        durationSec = 1.05f,
        echoMix = 0.44f,
        cueKey = "god_trial_start",
        voices = listOf(
            Voice(0.00f, 0.90f, 73.42f, 55.0f, Wave.SINE, 0.36f, attack = 0.01f),
            Voice(0.00f, 0.72f, 293.66f, 294.5f, Wave.FM_BELL, 0.24f, fmRatio = 2.41f, fmDepth = 2.2f),
            Voice(0.10f, 0.70f, 440.00f, 441.5f, Wave.FM_BELL, 0.21f, fmRatio = 2.0f, fmDepth = 1.4f),
            Voice(0.20f, 0.72f, 587.33f, 589.0f, Wave.FM_BELL, 0.22f, fmRatio = 2.5f, fmDepth = 1.3f),
            Voice(0.32f, 0.65f, 880.00f, 884.0f, Wave.SINE, 0.17f, attack = 0.02f)
        )
    )

    fun playCoinBuy() = playLayered(
        durationSec = 0.34f,
        echoMix = 0.26f,
        cueKey = "coin_buy",
        voices = listOf(
            Voice(0.00f, 0.16f, 1318.51f, 1318.51f, Wave.FM_BELL, 0.20f, fmRatio = 3.0f, fmDepth = 1.2f),
            Voice(0.08f, 0.24f, 1760.00f, 1764f, Wave.FM_BELL, 0.22f, fmRatio = 3.0f, fmDepth = 1.0f)
        )
    )

    fun playRingForge() = playLayered(
        durationSec = 0.64f,
        echoMix = 0.35f,
        voices = listOf(
            // Anvil strike + rising golden ring hum
            Voice(0.00f, 0.32f, 1046.5f, 1038f, Wave.FM_BELL, 0.26f, fmRatio = 3.41f, fmDepth = 3.0f),
            Voice(0.00f, 0.12f, 220f, 80f, Wave.SINE, 0.26f),
            Voice(0.14f, 0.44f, 523.25f, 783.99f, Wave.SINE, 0.18f, attack = 0.02f)
        )
    )

    fun playTwinSoulSwap() = playLayered(
        durationSec = 0.46f,
        echoMix = 0.34f,
        voices = listOf(
            Voice(0.00f, 0.22f, 880f, 440f, Wave.FM_BELL, 0.18f, fmRatio = 2.0f, fmDepth = 1.4f),
            Voice(0.10f, 0.32f, 440f, 1046f, Wave.FM_BELL, 0.22f, fmRatio = 2.5f, fmDepth = 1.5f),
            Voice(0.00f, 0.26f, 1200f, 2800f, Wave.LP_NOISE, 0.08f, cutoff = 0.26f)
        )
    )

    fun playLevelUp() = playLayered(
        durationSec = 0.78f,
        echoMix = 0.36f,
        voices = listOf(
            Voice(0.00f, 0.20f, 523.25f, 523.25f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.09f, 0.20f, 659.25f, 659.25f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.18f, 0.22f, 783.99f, 783.99f, Wave.FM_BELL, 0.22f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.28f, 0.48f, 1046.50f, 1050f, Wave.FM_BELL, 0.25f, fmRatio = 2.5f, fmDepth = 1.1f),
            Voice(0.28f, 0.48f, 523.25f, 523.25f, Wave.SINE, 0.18f)
        )
    )

    fun playVictory() = playLayered(
        durationSec = 0.92f,
        echoMix = 0.38f,
        voices = listOf(
            Voice(0.00f, 0.18f, 523.25f, 523.25f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 1.1f),
            Voice(0.10f, 0.18f, 659.25f, 659.25f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 1.1f),
            Voice(0.20f, 0.18f, 783.99f, 783.99f, Wave.FM_BELL, 0.22f, fmRatio = 2.0f, fmDepth = 1.1f),
            Voice(0.30f, 0.14f, 659.25f, 659.25f, Wave.TRIANGLE, 0.17f),
            Voice(0.39f, 0.50f, 1046.50f, 1050f, Wave.FM_BELL, 0.25f, fmRatio = 2.0f, fmDepth = 1.2f),
            Voice(0.39f, 0.50f, 261.63f, 261.63f, Wave.SINE, 0.22f)
        )
    )

    fun playGodAscension() = playLayered(
        durationSec = 1.45f,
        echoMix = 0.46f,
        voices = listOf(
            Voice(0.00f, 1.30f, 73.42f, 73.42f, Wave.SINE, 0.30f, attack = 0.04f),
            Voice(0.00f, 0.30f, 293.66f, 293.66f, Wave.FM_BELL, 0.20f, fmRatio = 2.0f, fmDepth = 1.3f),
            Voice(0.14f, 0.32f, 440.00f, 440.00f, Wave.FM_BELL, 0.21f, fmRatio = 2.0f, fmDepth = 1.3f),
            Voice(0.28f, 0.35f, 587.33f, 587.33f, Wave.FM_BELL, 0.22f, fmRatio = 2.5f, fmDepth = 1.4f),
            Voice(0.42f, 0.40f, 739.99f, 739.99f, Wave.FM_BELL, 0.22f, fmRatio = 2.5f, fmDepth = 1.2f),
            Voice(0.56f, 0.85f, 1174.66f, 1178f, Wave.FM_BELL, 0.26f, fmRatio = 2.0f, fmDepth = 1.1f),
            Voice(0.56f, 0.85f, 880.00f, 883f, Wave.SINE, 0.18f),
            Voice(0.64f, 0.78f, 1760.00f, 1766f, Wave.SINE, 0.14f)
        )
    )

    fun playFail() = playLayered(
        durationSec = 0.52f,
        echoMix = 0.24f,
        voices = listOf(
            Voice(0.00f, 0.16f, 329.63f, 311.13f, Wave.TRIANGLE, 0.20f),
            Voice(0.14f, 0.16f, 277.18f, 261.63f, Wave.TRIANGLE, 0.20f),
            Voice(0.28f, 0.24f, 220.00f, 164.81f, Wave.SINE, 0.24f)
        )
    )

    // =========================================================================
    // 4. SERENE PROCEDURAL XIANXIA PENTATONIC AMBIENT BGM LOOP
    // =========================================================================

    fun onAppBackground() {
        isBackgrounded = true
        stopBgm()
    }

    fun onAppForeground() {
        isBackgrounded = false
        if (!isMuted && isBgmEnabled) startBgm()
    }

    fun startBgm() {
        synchronized(bgmLock) {
            if (isMuted || !isBgmEnabled || isBackgrounded) return
            if (bgmJob?.isActive == true) return
            bgmJob = scope.launch {
                var track: AudioTrack? = null
                try {
                    val bgmRate = 22050
                    val minBuf = AudioTrack.getMinBufferSize(
                        bgmRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    ).coerceAtLeast(4096)

                    track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(bgmRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(minBuf * 2)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()

                    if (track.state != AudioTrack.STATE_INITIALIZED) return@launch
                    track.play()

                    // D-Minor / Celestial Pentatonic Xianxia melody (D4, F4, G4, A4, C5, D5, F5, A5)
                    val motif = floatArrayOf(
                        293.66f, 440.00f, 523.25f, 440.00f,
                        349.23f, 523.25f, 587.33f, 440.00f,
                        392.00f, 587.33f, 698.46f, 587.33f,
                        440.00f, 523.25f, 440.00f, 293.66f
                    )
                    val bassNotes = floatArrayOf(73.42f, 87.31f, 98.00f, 110.00f)
                    val chunk = ShortArray(2048)
                    var globalSample = 0L
                    val samplesPerBeat = (bgmRate * 0.62f).toInt()
                    var padPhase1 = 0.0
                    var padPhase2 = 0.0

                    while (isActive && !isMuted && isBgmEnabled && !isBackgrounded) {
                        for (i in chunk.indices) {
                            val beatIndex = (globalSample / samplesPerBeat).toInt()
                            val beatPos = (globalSample % samplesPerBeat).toFloat() / samplesPerBeat

                            // Soft warm twilight pad drone (wrapped modulo twoPi to prevent drift)
                            val bassF = bassNotes[(beatIndex / 4) % bassNotes.size].toDouble()
                            padPhase1 = (padPhase1 + twoPi * bassF / bgmRate) % twoPi
                            padPhase2 = (padPhase2 + twoPi * (bassF * 1.5) / bgmRate) % twoPi
                            val pad = (sin(padPhase1) * 0.55 + sin(padPhase2) * 0.25) * 0.055

                            // Plucked guzheng / jade harp pentatonic note with smooth end-of-beat fade
                            val noteF = motif[beatIndex % motif.size].toDouble()
                            val tNote = beatPos * 0.62
                            val beatFadeOut = if (beatPos > 0.94f) ((1f - beatPos) / 0.06f).toDouble() else 1.0
                            val pluckEnv = (1.0 - exp(-tNote * 85.0)) * exp(-tNote * 4.2) * beatFadeOut
                            val noteAngle = twoPi * noteF * tNote
                            val guzheng = (sin(noteAngle) * 0.65 + sin(noteAngle * 2.0) * 0.25 + sin(noteAngle * 3.0) * 0.10) * pluckEnv * 0.075

                            val mixed = tanh((pad + guzheng) * 1.15)
                            chunk[i] = (mixed * Short.MAX_VALUE).toInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                            globalSample++
                        }
                        val written = track.write(chunk, 0, chunk.size)
                        if (written < 0) break
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Ignore audio output issues on headless devices
                } finally {
                    track?.let { t ->
                        if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            runCatching { t.stop() }
                        }
                        runCatching { t.release() }
                    }
                }
            }
        }
    }

    fun stopBgm() {
        synchronized(bgmLock) {
            bgmJob?.cancel()
            bgmJob = null
        }
    }

    fun release() {
        stopBgm()
        scope.cancel()
    }

    // =========================================================================
    // 5. CORE 44.1kHz POLYPHONIC SYNTHESIS & SHIMMER ECHO ENGINE
    // =========================================================================

    private enum class Wave { SINE, TRIANGLE, SQUARE, SAW, FM_BELL, LP_NOISE }

    private data class Voice(
        val startSec: Float,
        val durationSec: Float,
        val startFreq: Float,
        val endFreq: Float,
        val wave: Wave,
        val volume: Float,
        val attack: Float = 0.008f,
        val fmRatio: Float = 2.0f,
        val fmDepth: Float = 1.2f,
        val cutoff: Float = 0.25f
    )

    private fun playLayered(
        durationSec: Float,
        echoMix: Float = 0.20f,
        cueKey: String? = null,
        minGapMs: Long = 55L,
        voices: List<Voice>
    ) {
        if (isMuted || isBackgrounded) return
        if (cueKey != null) {
            val now = System.currentTimeMillis()
            val prev = lastCueTimes[cueKey] ?: 0L
            if (now - prev < minGapMs) return
            lastCueTimes[cueKey] = now
        }
        if (!sfxSemaphore.tryAcquire()) return
        scope.launch {
            var track: AudioTrack? = null
            try {
                val tailSec = if (echoMix > 0.01f) 0.24f else 0.02f
                val totalSamples = ((durationSec + tailSec) * sampleRate).toInt().coerceAtLeast(1024)
                val mix = FloatArray(totalSamples)

                for (v in voices) {
                    val startIdx = (v.startSec * sampleRate).toInt().coerceAtLeast(0)
                    val len = (v.durationSec * sampleRate).toInt().coerceAtLeast(1)
                    val endIdx = (startIdx + len).coerceAtMost(totalSamples)
                    if (startIdx >= endIdx) continue

                    val attackSamples = (v.attack * sampleRate).toInt().coerceAtLeast(1)
                    var phase = 0.0
                    var modPhase = 0.0
                    var lpState = 0f
                    var lfsr = (0xACE1 xor (v.startFreq.toInt() * 31)).coerceAtLeast(1)

                    for (idx in startIdx until endIdx) {
                        val localI = idx - startIdx
                        val t = localI.toFloat() / len
                        val curFreq = v.startFreq + (v.endFreq - v.startFreq) * t

                        // Smooth attack + natural exponential release (zero clicks!)
                        val attEnv = if (localI < attackSamples) localI.toFloat() / attackSamples else 1f
                        val decEnv = exp((-t * 3.8f).toDouble()).toFloat()
                        val env = attEnv * decEnv * (1f - (t * t * t * 0.25f))

                        val dtPhase = curFreq.toDouble() / sampleRate
                        phase += dtPhase

                        val raw = when (v.wave) {
                            Wave.SINE -> sin(twoPi * phase).toFloat()
                            Wave.TRIANGLE -> {
                                val p = (phase % 1.0).toFloat()
                                1f - 4f * abs(p - 0.5f)
                            }
                            Wave.SQUARE -> if ((phase % 1.0) < 0.5) 0.85f else -0.85f
                            Wave.SAW -> (((phase % 1.0) * 2.0) - 1.0).toFloat() * 0.85f
                            Wave.FM_BELL -> {
                                modPhase += dtPhase * v.fmRatio
                                val modIndex = v.fmDepth * (1f - t * 0.65f)
                                sin(twoPi * phase + modIndex * sin(twoPi * modPhase)).toFloat()
                            }
                            Wave.LP_NOISE -> {
                                val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                                lfsr = (lfsr shr 1) or (bit shl 15)
                                val white = if ((lfsr and 1) == 1) 1f else -1f
                                lpState += v.cutoff * (white - lpState)
                                lpState
                            }
                        }

                        mix[idx] += raw * v.volume * env
                    }
                }

                // Subtle dual-tap shimmer echo for atmospheric fantasy resonance
                if (echoMix > 0.01f) {
                    val tap1 = (0.092f * sampleRate).toInt()
                    val tap2 = (0.178f * sampleRate).toInt()
                    for (i in tap1 until totalSamples) {
                        var fb = mix[i - tap1] * echoMix
                        if (i >= tap2) {
                            fb += mix[i - tap2] * (echoMix * 0.48f)
                        }
                        mix[i] += fb
                    }
                }

                val fadeOutSamples = (0.015f * sampleRate).toInt().coerceAtMost(totalSamples / 4)
                val pcm = ShortArray(totalSamples)
                for (i in 0 until totalSamples) {
                    val tailFade = if (i >= totalSamples - fadeOutSamples) {
                        (totalSamples - i).toFloat() / fadeOutSamples
                    } else 1f
                    // Warm soft-clipping limiter so loud layered chords stay silky clean!
                    val limited = tanh(mix[i].toDouble() * 1.15) * tailFade
                    pcm[i] = (limited * Short.MAX_VALUE * 0.92).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                val byteCount = pcm.size * 2
                track = AudioTrack.Builder()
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
                    .setBufferSizeInBytes(byteCount.coerceAtLeast(2048))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                if (track.state != AudioTrack.STATE_INITIALIZED) return@launch
                track.write(pcm, 0, pcm.size)
                track.play()
                val sleepMs = ((totalSamples.toFloat() / sampleRate) * 1000f).toLong() + 60L
                delay(sleepMs)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Gracefully ignore audio errors on headless/emulator devices
            } finally {
                track?.let { t ->
                    if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        runCatching { t.stop() }
                    }
                    runCatching { t.release() }
                }
                sfxSemaphore.release()
            }
        }
    }
}
