package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Build
import android.util.Log
import com.example.model.ElementType
import com.example.model.GameDifficulty
import com.example.model.RingTier
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

enum class BgmMood {
    TITLE_PEACE,
    EXPLORE,
    COMBAT,
    BOSS_EPIC
}

enum class AudioStyle(val displayName: String) {
    XIANXIA_HYBRID("仙侠融合"),
    RETRO_8BIT("复古8-bit")
}

/**
 * 44.1kHz Persistent Stereo Software Mixer + Hybrid (jsfxr 8-Bit × Douluo Xianxia FM) Audio Engine.
 *
 * Key architectural upgrades over legacy per-SFX MODE_STATIC tracks:
 * - Single persistent 44.1kHz Stereo MODE_STREAM AudioTrack: zero track creation overhead,
 *   zero short-SFX truncation on speakers/Bluetooth A2DP, automatic recovery on audio route switch.
 * - Up to 16 concurrent stereo SFX voices mixed in real-time with Auto-Ducking & tanh soft limiter.
 * - Native Kotlin jsfxr 8-bit synthesis (duty sweep, pitch slide, arpeggio, bitcrushed explosions)
 *   blended with Xianxia FM-Bell / Guzheng stereo synthesis + optional res/raw SoundPool override.
 * - Anti-fatigue system: 3-variant pools + 0.94..1.06 random pitch jitter + stereo pan jitter.
 * - 4 dynamic scene-aware stereo BGM moods with smooth crossfading.
 */
class ChiptuneAudioEngine(private val context: Context? = null) {

    companion object {
        private const val TAG = "DouluoAudio"
        const val SAMPLE_RATE = 44100
        private const val MIX_BLOCK_FRAMES = 1024
        private const val MAX_CONCURRENT_SFX = 16
        private const val TWO_PI = 2.0 * PI
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mixerLock = Any()

    @Volatile
    private var isBackgrounded: Boolean = false

    @Volatile
    private var focusDucked: Boolean = false

    @Volatile
    private var focusPaused: Boolean = false

    @Volatile
    var isMuted: Boolean = false
        set(value) {
            field = value
            if (value) {
                activeVoices.clear()
                stopMixer()
            } else if (!isBackgrounded) {
                ensureMixerRunning()
            }
        }

    @Volatile
    var isBgmEnabled: Boolean = true
        set(value) {
            field = value
            if (!isMuted && !isBackgrounded) ensureMixerRunning()
        }

    @Volatile
    var bgmVolume: Float = 0.75f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    @Volatile
    var sfxVolume: Float = 0.90f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    @Volatile
    var audioStyle: AudioStyle = AudioStyle.XIANXIA_HYBRID

    @Volatile
    private var currentMood: BgmMood = BgmMood.TITLE_PEACE

    @Volatile
    private var targetMood: BgmMood = BgmMood.TITLE_PEACE

    @Volatile
    private var moodCrossfade: Float = 1f // 1f = fully on targetMood

    @Volatile
    private var duckLevel: Float = 1f // smoothly ducks BGM when high-impact SFX plays

    @Volatile
    private var mixerJob: Job? = null

    private val lastCueTimes = ConcurrentHashMap<String, Long>()

    private class PlayingSfx(
        val stereoPcm: FloatArray, // interleaved L, R
        val gain: Float,
        var frameCursor: Int = 0
    ) {
        val totalFrames: Int get() = stereoPcm.size / 2
    }

    private val activeVoices = CopyOnWriteArrayList<PlayingSfx>()

    // Optional res/raw CC0 WAV/OGG override layer (zero overhead if no raw files exist)
    private val rawResCache = ConcurrentHashMap<String, Int>()
    private val soundPoolIds = ConcurrentHashMap<String, Int>()
    private val loadedSoundIds = ConcurrentHashMap.newKeySet<Int>()
    @Volatile
    private var soundPool: SoundPool? = null

    // Android AudioFocus state
    private var audioManager: AudioManager? = null
    private var focusRequestObj: Any? = null
    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                focusPaused = true
                stopMixer()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                focusDucked = true
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                focusPaused = false
                focusDucked = false
                if (!isMuted && !isBackgrounded) ensureMixerRunning()
            }
        }
    }

    init {
        if (context != null) {
            audioManager = runCatching {
                context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            }.getOrNull()
        }
    }

    // =========================================================================
    // LIFECYCLE, MOOD & MIXER CONTROL
    // =========================================================================

    fun setBgmMood(mood: BgmMood) {
        if (mood != targetMood) {
            currentMood = targetMood
            targetMood = mood
            moodCrossfade = 0f
        }
    }

    fun onAppBackground() {
        isBackgrounded = true
        activeVoices.clear()
        stopMixer()
        abandonAudioFocus()
    }

    fun onAppForeground() {
        isBackgrounded = false
        focusPaused = false
        if (!isMuted) {
            ensureMixerRunning()
        }
    }

    fun startBgm() {
        if (!isMuted && !isBackgrounded) {
            ensureMixerRunning()
        }
    }

    fun stopBgm() {
        // BGM silence is handled live inside the persistent mixer via isBgmEnabled;
        // if fully muted or backgrounded, stop the mixer track completely.
        if (isMuted || isBackgrounded) {
            stopMixer()
        }
    }

    fun release() {
        activeVoices.clear()
        stopMixer()
        abandonAudioFocus()
        runCatching { soundPool?.release() }
        soundPool = null
        scope.cancel()
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
                focusRequestObj = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                (focusRequestObj as? AudioFocusRequest)?.let { am.abandonAudioFocusRequest(it) }
                focusRequestObj = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusChangeListener)
            }
        }
    }

    private fun ensureMixerRunning() {
        synchronized(mixerLock) {
            if (isMuted || isBackgrounded || focusPaused) return
            if (mixerJob?.isActive == true) return
            requestAudioFocus()
            mixerJob = scope.launch {
                runPersistentMixerLoop()
            }
        }
    }

    private fun stopMixer() {
        synchronized(mixerLock) {
            mixerJob?.cancel()
            mixerJob = null
        }
    }

    private fun buildStereoStreamTrack(): AudioTrack? {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(MIX_BLOCK_FRAMES * 4)
        val bufferBytes = (minBuf * 2).coerceAtLeast(MIX_BLOCK_FRAMES * 8)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        // Try low-latency first on API 26+, then fall back to standard mode if unsupported
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val lowLat = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    .build()
            }.getOrNull()
            if (lowLat != null && lowLat.state == AudioTrack.STATE_INITIALIZED) {
                return lowLat
            }
            runCatching { lowLat?.release() }
        }

        val std = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull()
        if (std != null && std.state == AudioTrack.STATE_INITIALIZED) {
            return std
        }
        runCatching { std?.release() }
        return null
    }

    private suspend fun runPersistentMixerLoop() {
        val floatBlock = FloatArray(MIX_BLOCK_FRAMES * 2)
        val pcmBlock = ShortArray(MIX_BLOCK_FRAMES * 2)
        var consecutiveFailures = 0

        while (scope.isActive && !isMuted && !isBackgrounded && !focusPaused) {
            var track: AudioTrack? = null
            try {
                track = buildStereoStreamTrack()
                if (track == null) {
                    consecutiveFailures++
                    if (consecutiveFailures <= 3) {
                        runCatching { Log.w(TAG, "AudioTrack init failed (attempt $consecutiveFailures), retrying...") }
                    }
                    if (consecutiveFailures >= 6) return
                    delay(350L)
                    continue
                }
                consecutiveFailures = 0
                track.play()

                while (scope.isActive && !isMuted && !isBackgrounded && !focusPaused) {
                    mixOneBlock(floatBlock, MIX_BLOCK_FRAMES)
                    for (i in pcmBlock.indices) {
                        pcmBlock[i] = (floatBlock[i] * Short.MAX_VALUE)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                    }
                    val written = track.write(pcmBlock, 0, pcmBlock.size)
                    if (written < 0) {
                        runCatching { Log.w(TAG, "AudioTrack write error ($written), rebuilding stream...") }
                        break
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                runCatching { Log.w(TAG, "Mixer loop exception: ${t.message}") }
                delay(250L)
            } finally {
                track?.let { t ->
                    if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        runCatching { t.pause(); t.flush(); t.stop() }
                    }
                    runCatching { t.release() }
                }
            }
            if (scope.isActive && !isMuted && !isBackgrounded && !focusPaused) {
                delay(200L)
            }
        }
    }

    // =========================================================================
    // 1. UI & NAVIGATION AUDIO (jsfxr 8-bit Crisp + Xianxia Jade Chime)
    // =========================================================================

    fun playBlip() = playUiTap()

    fun playUiTap() {
        if (tryPlayRawAsset("ui_tap")) return
        val variant = Random.nextInt(3)
        if (audioStyle == AudioStyle.RETRO_8BIT) {
            val baseF = floatArrayOf(780f, 880f, 960f)[variant]
            submitJsfxr(
                JsfxrParams(
                    wave = Wave.SQUARE,
                    baseFreq = baseF,
                    freqSlide = 180f,
                    attack = 0.002f,
                    sustain = 0.03f,
                    decay = 0.055f,
                    dutyCycle = 0.35f,
                    volume = 0.50f
                ),
                cueKey = "ui_tap",
                minGapMs = 35L,
                jitterPitch = true
            )
            return
        }
        val pitchBase = floatArrayOf(880f, 932.33f, 987.77f)[variant]
        playLayered(
            durationSec = 0.11f,
            echoMix = 0.16f,
            cueKey = "ui_tap",
            minGapMs = 35L,
            jitterPitch = true,
            voices = listOf(
                Voice(0.0f, 0.065f, pitchBase, pitchBase * 1.18f, Wave.SINE, 0.42f, attack = 0.003f),
                Voice(0.0f, 0.055f, pitchBase * 2f, pitchBase * 2.02f, Wave.FM_BELL, 0.22f, fmRatio = 2.0f, fmDepth = 0.7f)
            )
        )
    }

    fun playTabSwitch() {
        if (tryPlayRawAsset("tab_switch")) return
        if (audioStyle == AudioStyle.RETRO_8BIT) {
            submitJsfxr(
                JsfxrParams(
                    wave = Wave.SQUARE,
                    baseFreq = 523.25f,
                    arpTime = 0.045f,
                    arpMult = 1.498f,
                    attack = 0.003f,
                    sustain = 0.05f,
                    decay = 0.09f,
                    dutyCycle = 0.4f,
                    volume = 0.48f
                ),
                cueKey = "tab_switch",
                minGapMs = 45L,
                jitterPitch = true
            )
            return
        }
        playLayered(
            durationSec = 0.15f,
            echoMix = 0.18f,
            cueKey = "tab_switch",
            minGapMs = 45L,
            jitterPitch = true,
            voices = listOf(
                Voice(0.0f, 0.07f, 523.25f, 659.25f, Wave.TRIANGLE, 0.38f, attack = 0.004f),
                Voice(0.035f, 0.095f, 783.99f, 987.77f, Wave.SINE, 0.34f, attack = 0.005f),
                Voice(0.0f, 0.07f, 1400f, 2600f, Wave.LP_NOISE, 0.12f, cutoff = 0.28f)
            )
        )
    }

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
            durationSec = 0.30f,
            echoMix = 0.28f,
            cueKey = "soul_select",
            voices = listOf(
                Voice(0.0f, 0.22f, base, base * 1.008f, Wave.FM_BELL, 0.42f, fmRatio = 2.4f, fmDepth = 1.1f),
                Voice(0.04f, 0.20f, base * 1.5f, base * 1.5f, Wave.SINE, 0.28f, attack = 0.008f)
            )
        )
    }

    fun playDifficultySelect(difficulty: GameDifficulty) {
        when (difficulty) {
            GameDifficulty.NORMAL -> playLayered(
                durationSec = 0.26f,
                echoMix = 0.22f,
                cueKey = "diff_select",
                voices = listOf(
                    Voice(0.00f, 0.18f, 523.25f, 659.25f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 0.9f),
                    Voice(0.05f, 0.18f, 783.99f, 783.99f, Wave.SINE, 0.28f)
                )
            )
            GameDifficulty.HARD -> playLayered(
                durationSec = 0.36f,
                echoMix = 0.26f,
                cueKey = "diff_select",
                voices = listOf(
                    Voice(0.00f, 0.24f, 293.66f, 293.66f, Wave.FM_BELL, 0.42f, fmRatio = 2.4f, fmDepth = 1.6f),
                    Voice(0.05f, 0.26f, 440.00f, 415.30f, Wave.SAW, 0.24f),
                    Voice(0.00f, 0.22f, 110.00f, 82.00f, Wave.SINE, 0.46f)
                )
            )
            GameDifficulty.SHURA -> playLayered(
                durationSec = 0.50f,
                echoMix = 0.32f,
                cueKey = "diff_select",
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.42f, 78.0f, 44.0f, Wave.SINE, 0.58f, attack = 0.005f),
                    Voice(0.00f, 0.30f, 233.08f, 220.0f, Wave.FM_BELL, 0.42f, fmRatio = 3.41f, fmDepth = 2.6f),
                    Voice(0.04f, 0.26f, 311.13f, 293.66f, Wave.SAW, 0.26f),
                    Voice(0.00f, 0.22f, 900f, 220f, Wave.BITCRUSH_NOISE, 0.30f, cutoff = 0.26f)
                )
            )
        }
    }

    fun playAwakeningFanfare() = playLayered(
        durationSec = 1.00f,
        echoMix = 0.36f,
        cueKey = "awakening",
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.50f, 146.83f, 146.83f, Wave.SINE, 0.40f, attack = 0.02f),
            Voice(0.00f, 0.24f, 293.66f, 293.66f, Wave.FM_BELL, 0.36f, fmRatio = 2.0f, fmDepth = 1.2f),
            Voice(0.11f, 0.26f, 440.00f, 440.00f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.2f),
            Voice(0.22f, 0.30f, 587.33f, 587.33f, Wave.FM_BELL, 0.40f, fmRatio = 2.5f, fmDepth = 1.4f),
            Voice(0.34f, 0.58f, 880.00f, 884.00f, Wave.FM_BELL, 0.44f, fmRatio = 3.0f, fmDepth = 1.0f),
            Voice(0.34f, 0.58f, 1174.66f, 1174.66f, Wave.SINE, 0.28f, attack = 0.015f),
            Voice(0.02f, 0.35f, 900f, 3600f, Wave.LP_NOISE, 0.16f, cutoff = 0.20f)
        )
    )

    // =========================================================================
    // 2. DEDICATED DOULUO SPIRIT RING SIGNATURE SOUNDS ("魂环专属音效")
    // =========================================================================

    fun playSpiritRingResonance(tier: RingTier) {
        if (tryPlayRawAsset("ring_${tier.name.lowercase()}")) return
        when (tier) {
            RingTier.TEN_YEAR -> playLayered(
                durationSec = 0.40f,
                echoMix = 0.30f,
                voices = listOf(
                    Voice(0.00f, 0.28f, 1174.66f, 1178f, Wave.FM_BELL, 0.40f, fmRatio = 2.0f, fmDepth = 0.8f),
                    Voice(0.06f, 0.26f, 1760.0f, 1760f, Wave.SINE, 0.26f, attack = 0.008f),
                    Voice(0.00f, 0.14f, 1800f, 2800f, Wave.LP_NOISE, 0.10f, cutoff = 0.24f)
                )
            )
            RingTier.HUNDRED_YEAR -> playLayered(
                durationSec = 0.50f,
                echoMix = 0.32f,
                voices = listOf(
                    Voice(0.00f, 0.34f, 587.33f, 587.33f, Wave.FM_BELL, 0.42f, fmRatio = 2.0f, fmDepth = 1.3f),
                    Voice(0.05f, 0.36f, 880.00f, 884.0f, Wave.FM_BELL, 0.38f, fmRatio = 2.5f, fmDepth = 1.1f),
                    Voice(0.10f, 0.34f, 1174.66f, 1174.66f, Wave.SINE, 0.28f, attack = 0.01f),
                    Voice(0.00f, 0.20f, 293.66f, 293.66f, Wave.TRIANGLE, 0.28f)
                )
            )
            RingTier.THOUSAND_YEAR -> playLayered(
                durationSec = 0.62f,
                echoMix = 0.38f,
                voices = listOf(
                    Voice(0.00f, 0.46f, 164.81f, 164.81f, Wave.SINE, 0.36f, attack = 0.02f),
                    Voice(0.00f, 0.38f, 659.25f, 662f, Wave.FM_BELL, 0.42f, fmRatio = 2.75f, fmDepth = 1.6f),
                    Voice(0.06f, 0.40f, 987.77f, 992f, Wave.FM_BELL, 0.36f, fmRatio = 2.0f, fmDepth = 1.2f),
                    Voice(0.13f, 0.44f, 1479.98f, 1485f, Wave.SINE, 0.28f, attack = 0.015f),
                    Voice(0.00f, 0.26f, 600f, 2400f, Wave.LP_NOISE, 0.14f, cutoff = 0.22f)
                )
            )
            RingTier.TEN_THOUSAND_YEAR -> playLayered(
                durationSec = 0.74f,
                echoMix = 0.36f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.60f, 70f, 46f, Wave.SINE, 0.60f, attack = 0.012f),
                    Voice(0.00f, 0.52f, 110f, 98f, Wave.SAW, 0.24f, attack = 0.018f),
                    Voice(0.02f, 0.46f, 261.63f, 255f, Wave.FM_BELL, 0.42f, fmRatio = 3.41f, fmDepth = 2.4f),
                    Voice(0.08f, 0.48f, 311.13f, 308f, Wave.FM_BELL, 0.34f, fmRatio = 1.414f, fmDepth = 1.8f),
                    Voice(0.00f, 0.32f, 400f, 140f, Wave.LP_NOISE, 0.22f, cutoff = 0.16f)
                )
            )
            RingTier.HUNDRED_THOUSAND_YEAR -> playLayered(
                durationSec = 0.88f,
                echoMix = 0.42f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.68f, 88f, 50f, Wave.SINE, 0.64f, attack = 0.006f),
                    Voice(0.00f, 0.26f, 800f, 220f, Wave.BITCRUSH_NOISE, 0.36f, cutoff = 0.28f),
                    Voice(0.02f, 0.62f, 220.0f, 221.5f, Wave.FM_BELL, 0.46f, fmRatio = 2.41f, fmDepth = 2.6f),
                    Voice(0.06f, 0.64f, 329.63f, 331f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.8f),
                    Voice(0.11f, 0.66f, 659.25f, 664f, Wave.FM_BELL, 0.40f, fmRatio = 3.0f, fmDepth = 1.5f),
                    Voice(0.17f, 0.62f, 987.77f, 992f, Wave.SINE, 0.30f, attack = 0.015f)
                )
            )
            RingTier.MILLION_YEAR -> playLayered(
                durationSec = 1.10f,
                echoMix = 0.48f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.90f, 65.41f, 65.41f, Wave.SINE, 0.58f, attack = 0.018f),
                    Voice(0.00f, 0.74f, 261.63f, 262.5f, Wave.FM_BELL, 0.44f, fmRatio = 2.0f, fmDepth = 1.8f),
                    Voice(0.05f, 0.70f, 392.00f, 393f, Wave.FM_BELL, 0.40f, fmRatio = 2.0f, fmDepth = 1.5f),
                    Voice(0.11f, 0.68f, 523.25f, 525f, Wave.FM_BELL, 0.42f, fmRatio = 2.5f, fmDepth = 1.6f),
                    Voice(0.18f, 0.64f, 659.25f, 661f, Wave.FM_BELL, 0.38f, fmRatio = 3.0f, fmDepth = 1.4f),
                    Voice(0.25f, 0.68f, 1046.50f, 1050f, Wave.SINE, 0.34f, attack = 0.015f),
                    Voice(0.32f, 0.70f, 1567.98f, 1572f, Wave.FM_BELL, 0.32f, fmRatio = 2.0f, fmDepth = 0.9f)
                )
            )
        }
    }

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
            durationSec = 0.80f,
            echoMix = 0.40f,
            duckBgm = true,
            voices = listOf(
                Voice(0.00f, 0.32f, 220f, baseFreq * 1.5f, Wave.SINE, 0.32f, attack = 0.03f),
                Voice(0.00f, 0.30f, 300f, 2200f, Wave.LP_NOISE, 0.16f, cutoff = 0.20f),
                Voice(0.18f, 0.54f, baseFreq, baseFreq * 1.006f, Wave.FM_BELL, 0.46f, fmRatio = 2.5f, fmDepth = 1.8f),
                Voice(0.24f, 0.52f, baseFreq * 1.5f, baseFreq * 1.51f, Wave.FM_BELL, 0.36f, fmRatio = 2.0f, fmDepth = 1.2f),
                Voice(0.18f, 0.46f, if (tier == RingTier.TEN_THOUSAND_YEAR) 60f else 110f, 52f, Wave.SINE, 0.46f)
            )
        )
    }

    fun playRingSkillCast(tier: RingTier, element: ElementType, isCrit: Boolean) {
        val voices = mutableListOf<Voice>()
        val ringPitch = when (tier) {
            RingTier.TEN_YEAR -> 880f
            RingTier.HUNDRED_YEAR -> 740f
            RingTier.THOUSAND_YEAR -> 622f
            RingTier.TEN_THOUSAND_YEAR -> 246f
            RingTier.HUNDRED_THOUSAND_YEAR -> 330f
            RingTier.MILLION_YEAR -> 523f
        }
        voices += Voice(0.00f, 0.16f, ringPitch * 0.75f, ringPitch * 1.55f, Wave.FM_BELL, 0.36f, fmRatio = 3.2f, fmDepth = 1.5f)
        if (tier.ordinal >= RingTier.TEN_THOUSAND_YEAR.ordinal) {
            voices += Voice(0.00f, 0.36f, 82f, 44f, Wave.SINE, 0.56f, attack = 0.005f)
        }

        when (element) {
            ElementType.GRASS -> {
                voices += Voice(0.06f, 0.15f, 950f, 2400f, Wave.LP_NOISE, 0.26f, cutoff = 0.28f)
                voices += Voice(0.09f, 0.24f, 587f, 880f, Wave.TRIANGLE, 0.38f)
                voices += Voice(0.14f, 0.26f, 1175f, 1046f, Wave.SINE, 0.28f)
            }
            ElementType.EARTH -> {
                voices += Voice(0.06f, 0.38f, 110f, 36f, Wave.SINE, 0.64f, attack = 0.004f)
                voices += Voice(0.06f, 0.28f, 300f, 70f, Wave.BITCRUSH_NOISE, 0.42f, cutoff = 0.16f)
                voices += Voice(0.08f, 0.20f, 140f, 62f, Wave.SAW, 0.28f)
            }
            ElementType.FIRE -> {
                voices += Voice(0.05f, 0.36f, 400f, 1800f, Wave.BITCRUSH_NOISE, 0.40f, cutoff = 0.26f)
                voices += Voice(0.08f, 0.28f, 240f, 95f, Wave.SAW, 0.30f)
                voices += Voice(0.06f, 0.24f, 120f, 58f, Wave.SINE, 0.52f)
            }
            ElementType.ICE -> {
                voices += Voice(0.06f, 0.22f, 1760f, 2637f, Wave.FM_BELL, 0.40f, fmRatio = 3.5f, fmDepth = 2.0f)
                voices += Voice(0.11f, 0.26f, 2349f, 1975f, Wave.FM_BELL, 0.34f, fmRatio = 4.1f, fmDepth = 1.6f)
                voices += Voice(0.07f, 0.18f, 3200f, 4500f, Wave.LP_NOISE, 0.22f, cutoff = 0.45f)
            }
            ElementType.THUNDER -> {
                voices += Voice(0.05f, 0.11f, 1600f, 420f, Wave.SQUARE, 0.34f)
                voices += Voice(0.08f, 0.10f, 2200f, 520f, Wave.SAW, 0.30f)
                voices += Voice(0.07f, 0.28f, 2800f, 300f, Wave.BITCRUSH_NOISE, 0.40f, cutoff = 0.38f)
                voices += Voice(0.09f, 0.32f, 95f, 42f, Wave.SINE, 0.56f)
            }
            ElementType.WIND -> {
                voices += Voice(0.05f, 0.30f, 500f, 3400f, Wave.LP_NOISE, 0.34f, cutoff = 0.34f)
                voices += Voice(0.08f, 0.18f, 987f, 1480f, Wave.SINE, 0.32f)
                voices += Voice(0.15f, 0.20f, 1318f, 1975f, Wave.TRIANGLE, 0.28f)
            }
            ElementType.METAL -> {
                voices += Voice(0.06f, 0.36f, 880f, 872f, Wave.FM_BELL, 0.46f, fmRatio = 3.73f, fmDepth = 3.2f)
                voices += Voice(0.07f, 0.24f, 1760f, 1200f, Wave.FM_BELL, 0.34f, fmRatio = 2.41f, fmDepth = 2.4f)
                voices += Voice(0.06f, 0.12f, 2600f, 900f, Wave.LP_NOISE, 0.28f, cutoff = 0.42f)
            }
            ElementType.POISON -> {
                voices += Voice(0.06f, 0.28f, 1400f, 600f, Wave.LP_NOISE, 0.30f, cutoff = 0.24f)
                voices += Voice(0.07f, 0.20f, 466f, 293f, Wave.FM_BELL, 0.38f, fmRatio = 1.65f, fmDepth = 2.2f)
                voices += Voice(0.14f, 0.22f, 370f, 233f, Wave.SAW, 0.22f)
            }
            ElementType.LIGHT -> {
                voices += Voice(0.06f, 0.36f, 784f, 788f, Wave.FM_BELL, 0.42f, fmRatio = 2.0f, fmDepth = 1.1f)
                voices += Voice(0.10f, 0.36f, 1175f, 1180f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 0.9f)
                voices += Voice(0.15f, 0.38f, 1568f, 1574f, Wave.SINE, 0.30f)
            }
            ElementType.DARK -> {
                voices += Voice(0.05f, 0.40f, 180f, 45f, Wave.SINE, 0.60f)
                voices += Voice(0.07f, 0.34f, 311f, 185f, Wave.FM_BELL, 0.42f, fmRatio = 1.414f, fmDepth = 2.5f)
                voices += Voice(0.06f, 0.28f, 700f, 160f, Wave.BITCRUSH_NOISE, 0.30f, cutoff = 0.16f)
            }
        }

        if (isCrit) {
            voices += Voice(0.12f, 0.24f, 1318f, 1975f, Wave.FM_BELL, 0.40f, fmRatio = 2.5f, fmDepth = 1.6f)
            voices += Voice(0.10f, 0.16f, 150f, 48f, Wave.SINE, 0.52f, attack = 0.003f)
        }

        playLayered(
            durationSec = 0.64f,
            echoMix = 0.30f,
            jitterPitch = true,
            duckBgm = tier.ordinal >= RingTier.TEN_THOUSAND_YEAR.ordinal || isCrit,
            voices = voices
        )
    }

    fun playRingRise() = playSpiritRingResonance(RingTier.THOUSAND_YEAR)

    /**
     * 3-variant 8-Bit Explosion × Sub-Bass "大须弥炸环" (Clear Sky Hammer Ring Shatter).
     */
    fun playRingShatter(tier: RingTier = RingTier.HUNDRED_THOUSAND_YEAR) {
        if (tryPlayRawAsset("ring_shatter")) return
        val variant = Random.nextInt(3)
        val subBase = when {
            tier.ordinal >= RingTier.HUNDRED_THOUSAND_YEAR.ordinal -> 108f + variant * 6f
            else -> 92f + variant * 5f
        }
        val whineTop = floatArrayOf(1480f, 1660f, 1320f)[variant]
        val shardTop = floatArrayOf(2400f, 2850f, 2100f)[variant]
        playLayered(
            durationSec = 1.02f,
            echoMix = 0.38f,
            duckBgm = true,
            voices = listOf(
                // 1. Rapid serrated ring overload whine
                Voice(0.00f, 0.15f, 340f, whineTop, Wave.SAW, 0.34f, attack = 0.006f),
                Voice(0.00f, 0.15f, 680f, whineTop * 1.45f, Wave.FM_BELL, 0.34f, fmRatio = 3.1f, fmDepth = 2.2f),
                // 2. 8-bit bitcrushed crystalline explosion
                Voice(0.13f, 0.48f, 3400f, 220f, Wave.BITCRUSH_NOISE, 0.58f, cutoff = 0.52f, attack = 0.002f),
                Voice(0.14f, 0.30f, shardTop, 920f, Wave.FM_BELL, 0.42f, fmRatio = 4.3f, fmDepth = 3.0f),
                Voice(0.18f, 0.28f, shardTop * 0.78f, 640f, Wave.FM_BELL, 0.34f, fmRatio = 3.7f, fmDepth = 2.5f),
                // 3. Earth-shaking sub-bass shockwave
                Voice(0.13f, 0.72f, subBase, 28f, Wave.SINE, 0.72f, attack = 0.003f)
            )
        )
    }

    /**
     * Dedicated acoustic signatures for all 10 Martial Soul Signature Arts.
     */
    fun playSignatureArt(soulId: String, tier: RingTier = RingTier.THOUSAND_YEAR) {
        when (soulId) {
            "clear_sky_hammer" -> playRingShatter(tier)
            "blue_silver_grass" -> playLayered(
                durationSec = 0.78f,
                echoMix = 0.38f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.24f, 600f, 2400f, Wave.LP_NOISE, 0.30f, cutoff = 0.30f),
                    Voice(0.04f, 0.32f, 523.25f, 659.25f, Wave.TRIANGLE, 0.38f),
                    Voice(0.12f, 0.36f, 783.99f, 1046.5f, Wave.FM_BELL, 0.40f, fmRatio = 2.0f, fmDepth = 1.1f),
                    Voice(0.22f, 0.45f, 1318.5f, 1324f, Wave.SINE, 0.30f)
                )
            )
            "titan_ape" -> playLayered(
                durationSec = 0.82f,
                echoMix = 0.32f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.46f, 150f, 44f, Wave.SAW, 0.44f, attack = 0.008f),
                    Voice(0.00f, 0.56f, 92f, 34f, Wave.SINE, 0.68f, attack = 0.004f),
                    Voice(0.08f, 0.40f, 400f, 90f, Wave.BITCRUSH_NOISE, 0.42f, cutoff = 0.18f),
                    Voice(0.14f, 0.52f, 440f, 436f, Wave.FM_BELL, 0.44f, fmRatio = 2.76f, fmDepth = 2.5f)
                )
            )
            "evil_phoenix" -> playLayered(
                durationSec = 0.86f,
                echoMix = 0.38f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.44f, 400f, 2600f, Wave.BITCRUSH_NOISE, 0.44f, cutoff = 0.34f),
                    Voice(0.06f, 0.40f, 880f, 1975f, Wave.FM_BELL, 0.44f, fmRatio = 2.5f, fmDepth = 1.6f),
                    Voice(0.22f, 0.54f, 1760f, 1318f, Wave.SINE, 0.36f),
                    Voice(0.00f, 0.36f, 120f, 52f, Wave.SINE, 0.56f)
                )
            )
            "ice_scorpion" -> playLayered(
                durationSec = 0.82f,
                echoMix = 0.40f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.16f, 3400f, 4800f, Wave.LP_NOISE, 0.28f, cutoff = 0.46f),
                    Voice(0.03f, 0.44f, 1760f, 2637f, Wave.FM_BELL, 0.46f, fmRatio = 3.5f, fmDepth = 2.2f),
                    Voice(0.11f, 0.48f, 2349f, 1975f, Wave.FM_BELL, 0.40f, fmRatio = 4.1f, fmDepth = 1.8f),
                    Voice(0.18f, 0.52f, 1318.5f, 1312f, Wave.SINE, 0.34f)
                )
            )
            "blue_lightning_dragon" -> playLayered(
                durationSec = 0.84f,
                echoMix = 0.32f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.12f, 1800f, 420f, Wave.SQUARE, 0.42f, attack = 0.002f),
                    Voice(0.07f, 0.12f, 2400f, 500f, Wave.SQUARE, 0.40f, attack = 0.002f),
                    Voice(0.12f, 0.44f, 3000f, 240f, Wave.BITCRUSH_NOISE, 0.48f, cutoff = 0.42f),
                    Voice(0.10f, 0.58f, 98f, 36f, Wave.SINE, 0.68f, attack = 0.004f)
                )
            )
            "swift_swallow" -> playLayered(
                durationSec = 0.70f,
                echoMix = 0.26f,
                duckBgm = true,
                // Crisp 6-slice ascending arcade gale flurry!
                voices = List(6) { hit ->
                    val t = hit * 0.072f
                    val f = 587f + hit * 165f
                    Voice(t, 0.08f, f, f * 1.18f, if (hit % 2 == 0) Wave.SQUARE else Wave.FM_BELL, 0.38f, attack = 0.002f, fmRatio = 2.2f, fmDepth = 1.1f)
                } + Voice(0.00f, 0.36f, 700f, 3600f, Wave.LP_NOISE, 0.28f, cutoff = 0.38f)
            )
            "jade_phosphor_serpent" -> playLayered(
                durationSec = 0.78f,
                echoMix = 0.34f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.38f, 1800f, 520f, Wave.LP_NOISE, 0.36f, cutoff = 0.24f),
                    Voice(0.04f, 0.36f, 466.16f, 277.18f, Wave.FM_BELL, 0.42f, fmRatio = 1.65f, fmDepth = 2.4f),
                    Voice(0.14f, 0.40f, 369.99f, 220.0f, Wave.SAW, 0.28f),
                    Voice(0.08f, 0.48f, 110f, 52f, Wave.SINE, 0.48f)
                )
            )
            "six_winged_angel" -> playLayered(
                durationSec = 0.96f,
                echoMix = 0.46f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.78f, 261.63f, 261.63f, Wave.SINE, 0.44f, attack = 0.02f),
                    Voice(0.04f, 0.74f, 523.25f, 525f, Wave.FM_BELL, 0.40f, fmRatio = 2.0f, fmDepth = 1.0f),
                    Voice(0.10f, 0.72f, 659.25f, 661f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.0f),
                    Voice(0.16f, 0.70f, 783.99f, 786f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.0f),
                    Voice(0.24f, 0.68f, 1567.98f, 1574f, Wave.SINE, 0.32f)
                )
            )
            "spirit_eyes" -> playLayered(
                durationSec = 0.84f,
                echoMix = 0.42f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 0.42f, 190f, 48f, Wave.SINE, 0.62f, attack = 0.008f),
                    Voice(0.04f, 0.50f, 622.25f, 311.13f, Wave.FM_BELL, 0.44f, fmRatio = 1.414f, fmDepth = 2.8f),
                    Voice(0.12f, 0.48f, 932.33f, 466.16f, Wave.FM_BELL, 0.36f, fmRatio = 2.75f, fmDepth = 2.2f),
                    Voice(0.02f, 0.32f, 1200f, 240f, Wave.BITCRUSH_NOISE, 0.28f, cutoff = 0.20f)
                )
            )
            else -> playRingSkillCast(tier, ElementType.LIGHT, isCrit = true)
        }
    }

    fun playRingAbsorbSuccess(tier: RingTier) = playLayered(
        durationSec = 1.10f,
        echoMix = 0.44f,
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.34f, 220f, 880f, Wave.SINE, 0.34f, attack = 0.02f),
            Voice(0.00f, 0.32f, 400f, 2600f, Wave.LP_NOISE, 0.18f, cutoff = 0.24f),
            Voice(0.26f, 0.70f, 130.81f, 130.81f, Wave.SINE, 0.52f, attack = 0.01f),
            Voice(0.26f, 0.68f, 523.25f, 525f, Wave.FM_BELL, 0.44f, fmRatio = 2.0f, fmDepth = 1.4f),
            Voice(0.34f, 0.64f, 659.25f, 661f, Wave.FM_BELL, 0.40f, fmRatio = 2.0f, fmDepth = 1.2f),
            Voice(0.42f, 0.62f, 783.99f, 786f, Wave.FM_BELL, 0.40f, fmRatio = 2.5f, fmDepth = 1.1f),
            Voice(0.50f, 0.58f, if (tier.ordinal >= RingTier.HUNDRED_THOUSAND_YEAR.ordinal) 1567.98f else 1046.5f, 1050f, Wave.FM_BELL, 0.46f, fmRatio = 2.0f, fmDepth = 1.0f)
        )
    )

    fun playRingAbsorbFail() = playLayered(
        durationSec = 0.72f,
        echoMix = 0.28f,
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.20f, 1600f, 420f, Wave.BITCRUSH_NOISE, 0.38f, cutoff = 0.38f),
            Voice(0.02f, 0.32f, 349f, 233f, Wave.FM_BELL, 0.40f, fmRatio = 1.414f, fmDepth = 2.4f),
            Voice(0.14f, 0.48f, 110f, 46f, Wave.SINE, 0.58f)
        )
    )

    // =========================================================================
    // 3. COMBAT, EXPLORATION, ECONOMY & PROGRESSION AUDIO
    // =========================================================================

    fun playHit() = playBasicAttack(ElementType.METAL, isCrit = false)

    fun playCrit() = playBasicAttack(ElementType.METAL, isCrit = true)

    fun playBasicAttack(element: ElementType, isCrit: Boolean) {
        if (tryPlayRawAsset(if (isCrit) "crit_hit" else "basic_attack")) return
        val variant = Random.nextInt(3)
        if (audioStyle == AudioStyle.RETRO_8BIT) {
            submitJsfxr(
                JsfxrParams(
                    wave = if (isCrit) Wave.SAW else Wave.SQUARE,
                    baseFreq = if (isCrit) 680f + variant * 60f else 420f + variant * 45f,
                    freqSlide = -900f,
                    attack = 0.002f,
                    sustain = if (isCrit) 0.06f else 0.04f,
                    decay = if (isCrit) 0.16f else 0.10f,
                    dutyCycle = 0.3f,
                    volume = if (isCrit) 0.62f else 0.52f
                ),
                jitterPitch = true
            )
            return
        }
        val impactFreq = floatArrayOf(175f, 195f, 160f)[variant]
        val clangFreq = if (element == ElementType.METAL) 920f + variant * 55f else 540f + variant * 40f
        playLayered(
            durationSec = if (isCrit) 0.36f else 0.24f,
            echoMix = if (isCrit) 0.24f else 0.14f,
            jitterPitch = true,
            duckBgm = isCrit,
            voices = buildList {
                add(Voice(0.00f, 0.085f, 1500f, 420f, Wave.LP_NOISE, 0.30f, cutoff = 0.36f))
                add(Voice(0.025f, 0.13f, impactFreq, 54f, Wave.SINE, 0.56f, attack = 0.002f))
                add(Voice(0.025f, 0.10f, clangFreq, 240f, Wave.FM_BELL, 0.32f, fmRatio = 2.7f, fmDepth = 1.8f))
                if (isCrit) {
                    add(Voice(0.055f, 0.24f, 1046f, 1568f, Wave.FM_BELL, 0.44f, fmRatio = 2.0f, fmDepth = 1.3f))
                    add(Voice(0.035f, 0.18f, 130f, 42f, Wave.SINE, 0.58f, attack = 0.002f))
                }
            }
        )
    }

    fun playEnemyHit(isSpecial: Boolean) {
        if (tryPlayRawAsset(if (isSpecial) "enemy_special" else "enemy_hit")) return
        val variant = Random.nextInt(3)
        val thud = (if (isSpecial) 132f else 154f) + (variant - 1) * 12f
        playLayered(
            durationSec = if (isSpecial) 0.52f else 0.28f,
            echoMix = 0.20f,
            jitterPitch = true,
            duckBgm = isSpecial,
            voices = buildList {
                add(Voice(0.00f, 0.20f, thud, 40f, Wave.SINE, 0.62f, attack = 0.003f))
                add(Voice(0.00f, 0.18f, 650f, 140f, Wave.BITCRUSH_NOISE, 0.38f, cutoff = 0.24f))
                if (isSpecial) {
                    add(Voice(0.02f, 0.36f, 185f, 88f, Wave.SAW, 0.34f))
                    add(Voice(0.05f, 0.32f, 260f, 110f, Wave.FM_BELL, 0.32f, fmRatio = 1.414f, fmDepth = 2.2f))
                }
            }
        )
    }

    fun playShieldBlock() = playLayered(
        durationSec = 0.34f,
        echoMix = 0.28f,
        jitterPitch = true,
        voices = listOf(
            Voice(0.00f, 0.28f, 520f, 510f, Wave.FM_BELL, 0.44f, fmRatio = 2.76f, fmDepth = 2.2f),
            Voice(0.00f, 0.15f, 165f, 88f, Wave.SINE, 0.44f)
        )
    )

    fun playDodge() = playLayered(
        durationSec = 0.22f,
        echoMix = 0.18f,
        jitterPitch = true,
        voices = listOf(
            Voice(0.00f, 0.16f, 600f, 2600f, Wave.LP_NOISE, 0.28f, cutoff = 0.32f),
            Voice(0.02f, 0.15f, 660f, 1320f, Wave.SINE, 0.28f)
        )
    )

    fun playHeal() = playLayered(
        durationSec = 0.58f,
        echoMix = 0.34f,
        voices = listOf(
            Voice(0.00f, 0.24f, 523.25f, 523.25f, Wave.TRIANGLE, 0.34f),
            Voice(0.07f, 0.26f, 659.25f, 659.25f, Wave.TRIANGLE, 0.34f),
            Voice(0.14f, 0.30f, 783.99f, 783.99f, Wave.FM_BELL, 0.36f, fmRatio = 2.0f, fmDepth = 0.8f),
            Voice(0.21f, 0.36f, 1046.50f, 1050f, Wave.SINE, 0.38f)
        )
    )

    fun playSpringHeal() = playLayered(
        durationSec = 0.72f,
        echoMix = 0.42f,
        voices = listOf(
            Voice(0.00f, 0.22f, 900f, 1800f, Wave.LP_NOISE, 0.18f, cutoff = 0.24f),
            Voice(0.04f, 0.30f, 587.33f, 587.33f, Wave.SINE, 0.34f),
            Voice(0.12f, 0.34f, 880.00f, 884.0f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 0.7f),
            Voice(0.22f, 0.44f, 1174.66f, 1180f, Wave.FM_BELL, 0.36f, fmRatio = 2.0f, fmDepth = 0.6f)
        )
    )

    fun playStatusTick(element: ElementType) {
        when (element) {
            ElementType.POISON -> playLayered(
                durationSec = 0.22f,
                echoMix = 0.16f,
                jitterPitch = true,
                voices = listOf(
                    Voice(0.00f, 0.15f, 420f, 260f, Wave.FM_BELL, 0.30f, fmRatio = 1.6f, fmDepth = 1.6f),
                    Voice(0.04f, 0.13f, 1200f, 600f, Wave.LP_NOISE, 0.16f, cutoff = 0.24f)
                )
            )
            else -> playLayered(
                durationSec = 0.22f,
                echoMix = 0.14f,
                jitterPitch = true,
                voices = listOf(
                    Voice(0.00f, 0.17f, 800f, 1900f, Wave.LP_NOISE, 0.24f, cutoff = 0.28f),
                    Voice(0.02f, 0.13f, 320f, 190f, Wave.SAW, 0.20f)
                )
            )
        }
    }

    fun playEncounterStart(isBoss: Boolean) = if (isBoss) {
        playLayered(
            durationSec = 0.92f,
            echoMix = 0.36f,
            duckBgm = true,
            voices = listOf(
                Voice(0.00f, 0.38f, 92f, 44f, Wave.SINE, 0.66f, attack = 0.004f),
                Voice(0.20f, 0.46f, 82f, 36f, Wave.SINE, 0.70f, attack = 0.004f),
                Voice(0.02f, 0.58f, 146.83f, 138.59f, Wave.SAW, 0.28f, attack = 0.025f),
                Voice(0.22f, 0.62f, 220.0f, 207.65f, Wave.FM_BELL, 0.42f, fmRatio = 2.4f, fmDepth = 2.2f)
            )
        )
    } else {
        playLayered(
            durationSec = 0.38f,
            echoMix = 0.24f,
            voices = listOf(
                Voice(0.00f, 0.18f, 293.66f, 293.66f, Wave.TRIANGLE, 0.34f),
                Voice(0.09f, 0.26f, 440.00f, 444f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.2f)
            )
        )
    }

    fun playEventDiscover() = playLayered(
        durationSec = 0.54f,
        echoMix = 0.34f,
        cueKey = "event_discover",
        voices = listOf(
            Voice(0.00f, 0.28f, 587.33f, 587.33f, Wave.FM_BELL, 0.34f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.10f, 0.30f, 739.99f, 739.99f, Wave.FM_BELL, 0.34f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.20f, 0.34f, 1174.66f, 1178f, Wave.SINE, 0.32f)
        )
    )

    fun playCampfireOpen() = playLayered(
        durationSec = 0.60f,
        echoMix = 0.30f,
        cueKey = "campfire_open",
        voices = listOf(
            Voice(0.00f, 0.50f, 220.0f, 220.0f, Wave.SINE, 0.32f, attack = 0.05f),
            Voice(0.04f, 0.46f, 329.63f, 329.63f, Wave.TRIANGLE, 0.24f, attack = 0.05f),
            Voice(0.00f, 0.13f, 1800f, 2600f, Wave.LP_NOISE, 0.20f, cutoff = 0.34f),
            Voice(0.18f, 0.11f, 2200f, 1400f, Wave.LP_NOISE, 0.18f, cutoff = 0.36f),
            Voice(0.32f, 0.15f, 1600f, 2400f, Wave.LP_NOISE, 0.15f, cutoff = 0.30f)
        )
    )

    fun playMerchantOpen() = playLayered(
        durationSec = 0.46f,
        echoMix = 0.28f,
        cueKey = "merchant_open",
        voices = listOf(
            Voice(0.00f, 0.18f, 440.0f, 438.0f, Wave.TRIANGLE, 0.34f, attack = 0.005f),
            Voice(0.09f, 0.24f, 659.25f, 656.0f, Wave.FM_BELL, 0.34f, fmRatio = 2.0f, fmDepth = 0.9f),
            Voice(0.18f, 0.24f, 587.33f, 585.0f, Wave.FM_BELL, 0.30f, fmRatio = 2.0f, fmDepth = 0.8f),
            Voice(0.00f, 0.15f, 800f, 1500f, Wave.LP_NOISE, 0.12f, cutoff = 0.22f)
        )
    )

    fun playNegativeEvent() = playLayered(
        durationSec = 0.74f,
        echoMix = 0.34f,
        cueKey = "negative_event",
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.60f, 92.5f, 55.0f, Wave.SINE, 0.56f, attack = 0.012f),
            Voice(0.00f, 0.46f, 311.13f, 293.66f, Wave.FM_BELL, 0.40f, fmRatio = 1.414f, fmDepth = 2.2f),
            Voice(0.14f, 0.50f, 220.00f, 207.65f, Wave.FM_BELL, 0.36f, fmRatio = 1.414f, fmDepth = 2.0f),
            Voice(0.02f, 0.38f, 500f, 140f, Wave.LP_NOISE, 0.24f, cutoff = 0.18f)
        )
    )

    fun playAmbushAlarm() = playLayered(
        durationSec = 0.70f,
        echoMix = 0.28f,
        cueKey = "ambush_alarm",
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.19f, 196.0f, 185.0f, Wave.SAW, 0.38f, attack = 0.005f),
            Voice(0.00f, 0.22f, 98.0f, 62.0f, Wave.SINE, 0.60f, attack = 0.004f),
            Voice(0.22f, 0.38f, 233.08f, 174.61f, Wave.SAW, 0.40f, attack = 0.005f),
            Voice(0.22f, 0.42f, 88.0f, 44.0f, Wave.SINE, 0.62f, attack = 0.004f),
            Voice(0.22f, 0.30f, 466.16f, 311.13f, Wave.FM_BELL, 0.36f, fmRatio = 2.75f, fmDepth = 2.2f)
        )
    )

    fun playControlLocked() = playLayered(
        durationSec = 0.30f,
        echoMix = 0.22f,
        cueKey = "control_locked",
        voices = listOf(
            Voice(0.00f, 0.18f, 1480f, 1175f, Wave.FM_BELL, 0.36f, fmRatio = 3.5f, fmDepth = 1.8f),
            Voice(0.05f, 0.20f, 880f, 659f, Wave.TRIANGLE, 0.30f)
        )
    )

    fun playGodTrialStart() = playLayered(
        durationSec = 1.10f,
        echoMix = 0.46f,
        cueKey = "god_trial_start",
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.92f, 73.42f, 55.0f, Wave.SINE, 0.64f, attack = 0.01f),
            Voice(0.00f, 0.74f, 293.66f, 294.5f, Wave.FM_BELL, 0.44f, fmRatio = 2.41f, fmDepth = 2.2f),
            Voice(0.10f, 0.72f, 440.00f, 441.5f, Wave.FM_BELL, 0.40f, fmRatio = 2.0f, fmDepth = 1.4f),
            Voice(0.20f, 0.74f, 587.33f, 589.0f, Wave.FM_BELL, 0.42f, fmRatio = 2.5f, fmDepth = 1.3f),
            Voice(0.32f, 0.68f, 880.00f, 884.0f, Wave.SINE, 0.32f, attack = 0.02f)
        )
    )

    fun playCoinBuy() {
        if (tryPlayRawAsset("coin_buy")) return
        submitJsfxr(
            JsfxrParams(
                wave = Wave.SQUARE,
                baseFreq = 987.77f,
                arpTime = 0.065f,
                arpMult = 1.335f,
                attack = 0.002f,
                sustain = 0.07f,
                decay = 0.18f,
                dutyCycle = 0.42f,
                volume = 0.50f
            ),
            cueKey = "coin_buy",
            jitterPitch = true
        )
    }

    fun playChestReward() = playLayered(
        durationSec = 0.58f,
        echoMix = 0.34f,
        voices = listOf(
            Voice(0.00f, 0.16f, 587.33f, 587.33f, Wave.SQUARE, 0.28f),
            Voice(0.08f, 0.16f, 783.99f, 783.99f, Wave.SQUARE, 0.30f),
            Voice(0.16f, 0.20f, 987.77f, 987.77f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.24f, 0.34f, 1174.66f, 1180f, Wave.FM_BELL, 0.42f, fmRatio = 2.0f, fmDepth = 0.9f)
        )
    )

    fun playRingForge() = playLayered(
        durationSec = 0.66f,
        echoMix = 0.36f,
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.34f, 1046.5f, 1038f, Wave.FM_BELL, 0.48f, fmRatio = 3.41f, fmDepth = 3.0f),
            Voice(0.00f, 0.14f, 220f, 80f, Wave.SINE, 0.48f),
            Voice(0.14f, 0.46f, 523.25f, 783.99f, Wave.SINE, 0.34f, attack = 0.015f)
        )
    )

    fun playTwinSoulSwap() = playLayered(
        durationSec = 0.48f,
        echoMix = 0.34f,
        voices = listOf(
            Voice(0.00f, 0.24f, 880f, 440f, Wave.FM_BELL, 0.36f, fmRatio = 2.0f, fmDepth = 1.4f),
            Voice(0.10f, 0.34f, 440f, 1046f, Wave.FM_BELL, 0.42f, fmRatio = 2.5f, fmDepth = 1.5f),
            Voice(0.00f, 0.28f, 1200f, 2800f, Wave.LP_NOISE, 0.16f, cutoff = 0.28f)
        )
    )

    fun playLevelUp() = playLayered(
        durationSec = 0.80f,
        echoMix = 0.36f,
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.20f, 523.25f, 523.25f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.09f, 0.20f, 659.25f, 659.25f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.18f, 0.22f, 783.99f, 783.99f, Wave.FM_BELL, 0.40f, fmRatio = 2.0f, fmDepth = 1.0f),
            Voice(0.28f, 0.50f, 1046.50f, 1050f, Wave.FM_BELL, 0.46f, fmRatio = 2.5f, fmDepth = 1.1f),
            Voice(0.28f, 0.50f, 523.25f, 523.25f, Wave.SINE, 0.34f)
        )
    )

    fun playVictory() = playLayered(
        durationSec = 0.94f,
        echoMix = 0.38f,
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.18f, 523.25f, 523.25f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.1f),
            Voice(0.10f, 0.18f, 659.25f, 659.25f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.1f),
            Voice(0.20f, 0.18f, 783.99f, 783.99f, Wave.FM_BELL, 0.40f, fmRatio = 2.0f, fmDepth = 1.1f),
            Voice(0.30f, 0.15f, 659.25f, 659.25f, Wave.TRIANGLE, 0.32f),
            Voice(0.39f, 0.52f, 1046.50f, 1050f, Wave.FM_BELL, 0.46f, fmRatio = 2.0f, fmDepth = 1.2f),
            Voice(0.39f, 0.52f, 261.63f, 261.63f, Wave.SINE, 0.40f)
        )
    )

    fun playGodAscension() = playLayered(
        durationSec = 1.48f,
        echoMix = 0.48f,
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 1.32f, 73.42f, 73.42f, Wave.SINE, 0.56f, attack = 0.03f),
            Voice(0.00f, 0.30f, 293.66f, 293.66f, Wave.FM_BELL, 0.38f, fmRatio = 2.0f, fmDepth = 1.3f),
            Voice(0.14f, 0.32f, 440.00f, 440.00f, Wave.FM_BELL, 0.40f, fmRatio = 2.0f, fmDepth = 1.3f),
            Voice(0.28f, 0.35f, 587.33f, 587.33f, Wave.FM_BELL, 0.42f, fmRatio = 2.5f, fmDepth = 1.4f),
            Voice(0.42f, 0.40f, 739.99f, 739.99f, Wave.FM_BELL, 0.42f, fmRatio = 2.5f, fmDepth = 1.2f),
            Voice(0.56f, 0.88f, 1174.66f, 1178f, Wave.FM_BELL, 0.48f, fmRatio = 2.0f, fmDepth = 1.1f),
            Voice(0.56f, 0.88f, 880.00f, 883f, Wave.SINE, 0.34f),
            Voice(0.64f, 0.80f, 1760.00f, 1766f, Wave.SINE, 0.28f)
        )
    )

    fun playFail() = playLayered(
        durationSec = 0.50f,
        echoMix = 0.24f,
        voices = listOf(
            Voice(0.00f, 0.16f, 329.63f, 311.13f, Wave.TRIANGLE, 0.36f),
            Voice(0.14f, 0.16f, 277.18f, 261.63f, Wave.TRIANGLE, 0.36f),
            Voice(0.28f, 0.24f, 220.00f, 164.81f, Wave.SINE, 0.44f)
        )
    )

    fun playDefeat() = playLayered(
        durationSec = 1.15f,
        echoMix = 0.40f,
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.90f, 82.41f, 55.0f, Wave.SINE, 0.58f, attack = 0.02f),
            Voice(0.00f, 0.36f, 293.66f, 277.18f, Wave.FM_BELL, 0.38f, fmRatio = 1.414f, fmDepth = 1.8f),
            Voice(0.24f, 0.38f, 246.94f, 220.00f, Wave.FM_BELL, 0.36f, fmRatio = 1.414f, fmDepth = 1.6f),
            Voice(0.50f, 0.62f, 174.61f, 146.83f, Wave.FM_BELL, 0.40f, fmRatio = 1.5f, fmDepth = 1.4f)
        )
    )

    // =========================================================================
    // 4. REAL-TIME STEREO MIXER + 4-MOOD DYNAMIC BGM SYNTHESIZER
    // =========================================================================

    private var bgmGlobalFrame: Long = 0L
    private var bgmPadPhase1: Double = 0.0
    private var bgmPadPhase2: Double = 0.0
    private var bgmSubPhase: Double = 0.0

    internal fun activeSfxCount(): Int = activeVoices.size

    internal fun mixOneBlock(outInterleaved: FloatArray, frames: Int) {
        val bgmGain = if (isBgmEnabled && !isMuted) bgmVolume * (if (focusDucked) 0.25f else 1f) else 0f
        val sfxGainMaster = if (!isMuted) sfxVolume * (if (focusDucked) 0.50f else 1f) else 0f
        val style = audioStyle

        // Smooth duck recovery (~400ms back to 1.0)
        val duckRecoveryPerFrame = 1f / (SAMPLE_RATE * 0.40f)
        val crossfadeStepPerFrame = 1f / (SAMPLE_RATE * 0.35f)

        for (f in 0 until frames) {
            if (duckLevel < 1f) {
                duckLevel = (duckLevel + duckRecoveryPerFrame).coerceAtMost(1f)
            }
            if (moodCrossfade < 1f) {
                moodCrossfade = (moodCrossfade + crossfadeStepPerFrame).coerceAtMost(1f)
            }

            var mixL = 0f
            var mixR = 0f

            if (bgmGain > 0.001f) {
                val (tL, tR) = synthBgmSample(targetMood, style, bgmGlobalFrame)
                val (bL, bR) = if (moodCrossfade < 0.999f) {
                    val (cL, cR) = synthBgmSample(currentMood, style, bgmGlobalFrame)
                    val m = moodCrossfade
                    (cL * (1f - m) + tL * m) to (cR * (1f - m) + tR * m)
                } else {
                    tL to tR
                }
                val effBgm = bgmGain * duckLevel
                mixL += bL * effBgm
                mixR += bR * effBgm
            }
            bgmGlobalFrame++

            outInterleaved[f * 2] = mixL
            outInterleaved[f * 2 + 1] = mixR
        }

        // Mix active SFX voices into the stereo block and recycle finished ones
        if (activeVoices.isNotEmpty()) {
            var anyFinished = false
            for (voice in activeVoices) {
                val startCursor = voice.frameCursor
                val remaining = voice.totalFrames - startCursor
                if (remaining <= 0) {
                    anyFinished = true
                    continue
                }
                val count = remaining.coerceAtMost(frames)
                val g = voice.gain * sfxGainMaster
                val src = voice.stereoPcm
                var srcIdx = startCursor * 2
                var dstIdx = 0
                for (i in 0 until count) {
                    outInterleaved[dstIdx] += src[srcIdx] * g
                    outInterleaved[dstIdx + 1] += src[srcIdx + 1] * g
                    srcIdx += 2
                    dstIdx += 2
                }
                voice.frameCursor = startCursor + count
                if (voice.frameCursor >= voice.totalFrames) {
                    anyFinished = true
                }
            }
            if (anyFinished) {
                activeVoices.removeAll { it.frameCursor >= it.totalFrames }
            }
        }

        // Master warm soft-clipping limiter so phone speakers stay loud, punchy & distortion-free
        for (i in 0 until frames * 2) {
            outInterleaved[i] = tanh(outInterleaved[i].toDouble() * 1.12).toFloat().coerceIn(-0.98f, 0.98f)
        }
    }

    internal fun renderBgmBlock(mood: BgmMood, style: AudioStyle, frames: Int): FloatArray {
        val out = FloatArray(frames * 2)
        var frameIdx = 0L
        for (f in 0 until frames) {
            val (l, r) = synthBgmSample(mood, style, frameIdx++)
            out[f * 2] = tanh(l.toDouble()).toFloat()
            out[f * 2 + 1] = tanh(r.toDouble()).toFloat()
        }
        return out
    }

    private val titleMotif = floatArrayOf(
        293.66f, 440.00f, 523.25f, 440.00f,
        349.23f, 523.25f, 587.33f, 440.00f,
        392.00f, 587.33f, 698.46f, 587.33f,
        440.00f, 523.25f, 440.00f, 293.66f
    )
    private val exploreMotif = floatArrayOf(
        392.00f, 440.00f, 523.25f, 587.33f,
        659.25f, 587.33f, 523.25f, 440.00f,
        392.00f, 523.25f, 587.33f, 783.99f,
        659.25f, 587.33f, 440.00f, 392.00f
    )
    private val combatMotif = floatArrayOf(
        293.66f, 293.66f, 440.00f, 392.00f,
        349.23f, 440.00f, 523.25f, 440.00f,
        587.33f, 523.25f, 440.00f, 349.23f,
        392.00f, 440.00f, 523.25f, 587.33f
    )
    private val bossMotif = floatArrayOf(
        293.66f, 349.23f, 440.00f, 587.33f,
        523.25f, 587.33f, 698.46f, 587.33f,
        659.25f, 587.33f, 523.25f, 440.00f,
        349.23f, 440.00f, 587.33f, 880.00f
    )

    private val titleBass = floatArrayOf(73.42f, 87.31f, 98.00f, 110.00f)
    private val combatBass = floatArrayOf(73.42f, 73.42f, 87.31f, 98.00f)
    private val bossBass = floatArrayOf(73.42f, 65.41f, 82.41f, 73.42f)

    private fun synthBgmSample(mood: BgmMood, style: AudioStyle, frame: Long): Pair<Float, Float> {
        val beatDurSec = when (mood) {
            BgmMood.TITLE_PEACE -> 0.56f
            BgmMood.EXPLORE -> 0.42f
            BgmMood.COMBAT -> 0.28f
            BgmMood.BOSS_EPIC -> 0.23f
        }
        val samplesPerBeat = (SAMPLE_RATE * beatDurSec).toInt().coerceAtLeast(1)
        val beatIndex = (frame / samplesPerBeat).toInt()
        val beatPos = (frame % samplesPerBeat).toFloat() / samplesPerBeat
        val tNote = beatPos * beatDurSec.toDouble()
        val fadeOut = if (beatPos > 0.92f) ((1f - beatPos) / 0.08f).toDouble() else 1.0

        val motif = when (mood) {
            BgmMood.TITLE_PEACE -> titleMotif
            BgmMood.EXPLORE -> exploreMotif
            BgmMood.COMBAT -> combatMotif
            BgmMood.BOSS_EPIC -> bossMotif
        }
        val bassArr = when (mood) {
            BgmMood.TITLE_PEACE, BgmMood.EXPLORE -> titleBass
            BgmMood.COMBAT -> combatBass
            BgmMood.BOSS_EPIC -> bossBass
        }

        val bassF = bassArr[(beatIndex / 4) % bassArr.size].toDouble()
        val noteF = motif[beatIndex % motif.size].toDouble()

        bgmPadPhase1 = (bgmPadPhase1 + TWO_PI * bassF / SAMPLE_RATE) % TWO_PI
        bgmPadPhase2 = (bgmPadPhase2 + TWO_PI * (bassF * 1.5) / SAMPLE_RATE) % TWO_PI
        bgmSubPhase = (bgmSubPhase + TWO_PI * (bassF * 2.0) / SAMPLE_RATE) % TWO_PI

        // Stereo pad drone (calibrated for audible -14 dBFS phone playback!)
        val padL = (sin(bgmPadPhase1) * 0.60 + sin(bgmPadPhase2) * 0.28) * 0.17
        val padR = (sin(bgmPadPhase1 + 0.35) * 0.60 + sin(bgmPadPhase2 - 0.25) * 0.28) * 0.17

        // Lead instrument (Xianxia Guzheng/Flute vs Retro 8-bit Square/Triangle)
        val leadL: Double
        val leadR: Double
        if (style == AudioStyle.RETRO_8BIT) {
            val sqPhase = (noteF * tNote) % 1.0
            val sq = if (sqPhase < 0.25) 1.0 else -1.0
            val env = (1.0 - exp(-tNote * 120.0)) * exp(-tNote * 5.2) * fadeOut
            val panOffset = if (beatIndex % 2 == 0) 0.18 else -0.18
            val sig = sq * env * 0.20
            leadL = sig * (1.0 - panOffset)
            leadR = sig * (1.0 + panOffset)
        } else {
            val pluckEnv = (1.0 - exp(-tNote * 95.0)) * exp(-tNote * 3.8) * fadeOut
            val ang = TWO_PI * noteF * tNote
            val guzheng = (sin(ang) * 0.62 + sin(ang * 2.0) * 0.26 + sin(ang * 3.0) * 0.12) * pluckEnv * 0.26
            // Gentle stereo width alternation per note
            val pan = if (beatIndex % 2 == 0) 0.16 else -0.16
            leadL = guzheng * (1.0 - pan)
            leadR = guzheng * (1.0 + pan)
        }

        // Combat & Boss rhythmic war drums!
        var drum = 0.0
        if (mood == BgmMood.COMBAT || mood == BgmMood.BOSS_EPIC) {
            val isKickBeat = (beatIndex % 2 == 0) || (mood == BgmMood.BOSS_EPIC && beatIndex % 4 == 3)
            if (isKickBeat && tNote < 0.16) {
                val kickEnv = exp(-tNote * 22.0)
                val kickFreq = 52.0 + 78.0 * exp(-tNote * 34.0)
                drum = sin(TWO_PI * kickFreq * tNote) * kickEnv * (if (mood == BgmMood.BOSS_EPIC) 0.30 else 0.22)
            }
        }

        return (padL + leadL + drum).toFloat() to (padR + leadR + drum).toFloat()
    }

    // =========================================================================
    // 5. SYNTHESIS ENGINES: POLYPHONIC VOICE + JSFXR 8-BIT + OPTIONAL RAW LAYER
    // =========================================================================

    internal enum class Wave { SINE, TRIANGLE, SQUARE, SAW, FM_BELL, LP_NOISE, BITCRUSH_NOISE }

    internal data class Voice(
        val startSec: Float,
        val durationSec: Float,
        val startFreq: Float,
        val endFreq: Float,
        val wave: Wave,
        val volume: Float,
        val attack: Float = 0.006f,
        val fmRatio: Float = 2.0f,
        val fmDepth: Float = 1.2f,
        val cutoff: Float = 0.25f
    )

    internal data class JsfxrParams(
        val wave: Wave = Wave.SQUARE,
        val baseFreq: Float = 440f,
        val freqSlide: Float = 0f,
        val arpTime: Float = 0f,
        val arpMult: Float = 1f,
        val attack: Float = 0.003f,
        val sustain: Float = 0.05f,
        val decay: Float = 0.12f,
        val dutyCycle: Float = 0.5f,
        val volume: Float = 0.50f
    )

    private fun tryPlayRawAsset(cueKey: String): Boolean {
        val ctx = context ?: return false
        if (isMuted || isBackgrounded) return true
        val resId = rawResCache.getOrPut(cueKey) {
            runCatching { ctx.resources.getIdentifier("sfx_$cueKey", "raw", ctx.packageName) }.getOrDefault(0)
        }
        if (resId == 0) return false

        val sp = soundPool ?: synchronized(this) {
            soundPool ?: SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build()
                .also { pool ->
                    pool.setOnLoadCompleteListener { _, sampleId, status ->
                        if (status == 0) loadedSoundIds.add(sampleId)
                    }
                    soundPool = pool
                }
        }

        val soundId = soundPoolIds.getOrPut(cueKey) { sp.load(ctx, resId, 1) }
        if (soundId !in loadedSoundIds) return false // fallback to synth on very first play while loading
        val rate = 0.94f + Random.nextFloat() * 0.12f
        val vol = sfxVolume * (if (focusDucked) 0.50f else 1f)
        sp.play(soundId, vol, vol, 1, 0, rate)
        return true
    }

    private fun checkCueCooldown(cueKey: String?, minGapMs: Long): Boolean {
        if (cueKey == null) return true
        val now = System.currentTimeMillis()
        val prev = lastCueTimes[cueKey] ?: 0L
        if (now - prev < minGapMs) return false
        lastCueTimes[cueKey] = now
        return true
    }

    private fun enqueueStereoBuffer(stereoPcm: FloatArray, gain: Float = 1f, duckBgm: Boolean = false) {
        if (isMuted || isBackgrounded) return
        ensureMixerRunning()
        if (duckBgm) {
            duckLevel = 0.65f
        }
        if (activeVoices.size >= MAX_CONCURRENT_SFX) {
            activeVoices.removeAt(0)
        }
        activeVoices.add(PlayingSfx(stereoPcm, gain))
    }

    private fun submitJsfxr(
        params: JsfxrParams,
        cueKey: String? = null,
        minGapMs: Long = 45L,
        jitterPitch: Boolean = true,
        duckBgm: Boolean = false
    ) {
        if (isMuted || isBackgrounded) return
        if (!checkCueCooldown(cueKey, minGapMs)) return
        val pitchScale = if (jitterPitch) 0.94f + Random.nextFloat() * 0.12f else 1f
        val pan = if (jitterPitch) (Random.nextFloat() - 0.5f) * 0.34f else 0f
        scope.launch {
            val buf = renderJsfxrBuffer(params, pitchScale, pan)
            enqueueStereoBuffer(buf, gain = 1f, duckBgm = duckBgm)
        }
    }

    internal fun renderJsfxrBuffer(
        params: JsfxrParams,
        pitchScale: Float = 1f,
        pan: Float = 0f
    ): FloatArray {
        val totalSec = (params.attack + params.sustain + params.decay).coerceAtLeast(0.04f)
        val totalFrames = (totalSec * SAMPLE_RATE).toInt().coerceAtLeast(512)
        val out = FloatArray(totalFrames * 2)

        val atkFrames = (params.attack * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val susFrames = (params.sustain * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val decFrames = (totalFrames - atkFrames - susFrames).coerceAtLeast(1)
        val arpFrame = if (params.arpTime > 0f) (params.arpTime * SAMPLE_RATE).toInt() else Int.MAX_VALUE

        val panRad = ((pan.coerceIn(-1f, 1f) + 1f) * 0.25f) * PI
        val gainL = cos(panRad).toFloat() * 1.25f
        val gainR = sin(panRad).toFloat() * 1.25f

        var phase = 0.0
        var lfsr = 0xACE1
        var arpApplied = false
        var curBaseFreq = params.baseFreq * pitchScale

        for (i in 0 until totalFrames) {
            if (!arpApplied && i >= arpFrame) {
                curBaseFreq *= params.arpMult
                arpApplied = true
            }
            val tSec = i.toFloat() / SAMPLE_RATE
            val freq = (curBaseFreq + params.freqSlide * tSec).coerceIn(32f, 14000f)
            phase += freq.toDouble() / SAMPLE_RATE

            val env = when {
                i < atkFrames -> i.toFloat() / atkFrames
                i < atkFrames + susFrames -> 1f
                else -> {
                    val d = (i - atkFrames - susFrames).toFloat() / decFrames
                    (1f - d).coerceAtLeast(0f) * (1f - d).coerceAtLeast(0f)
                }
            }

            val raw = when (params.wave) {
                Wave.SQUARE -> if ((phase % 1.0) < params.dutyCycle) 0.9f else -0.9f
                Wave.SAW -> (((phase % 1.0) * 2.0) - 1.0).toFloat() * 0.9f
                Wave.TRIANGLE -> 1f - 4f * abs((phase % 1.0).toFloat() - 0.5f)
                Wave.BITCRUSH_NOISE, Wave.LP_NOISE -> {
                    if (i % 4 == 0) {
                        val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                        lfsr = (lfsr shr 1) or (bit shl 15)
                    }
                    if ((lfsr and 1) == 1) 0.9f else -0.9f
                }
                else -> sin(TWO_PI * phase).toFloat()
            }

            val sample = raw * env * params.volume
            out[i * 2] = sample * gainL
            out[i * 2 + 1] = sample * gainR
        }
        return out
    }

    private fun playLayered(
        durationSec: Float,
        echoMix: Float = 0.20f,
        cueKey: String? = null,
        minGapMs: Long = 50L,
        jitterPitch: Boolean = false,
        duckBgm: Boolean = false,
        voices: List<Voice>
    ) {
        if (isMuted || isBackgrounded) return
        if (!checkCueCooldown(cueKey, minGapMs)) return
        val pitchScale = if (jitterPitch) 0.94f + Random.nextFloat() * 0.12f else 1f
        val pan = if (jitterPitch) (Random.nextFloat() - 0.5f) * 0.34f else 0f
        val style = audioStyle
        scope.launch {
            val buf = renderVoiceBuffer(durationSec, echoMix, voices, pitchScale, pan, style)
            enqueueStereoBuffer(buf, gain = 1f, duckBgm = duckBgm)
        }
    }

    internal fun renderVoiceBuffer(
        durationSec: Float,
        echoMix: Float = 0.20f,
        voices: List<Voice>,
        pitchScale: Float = 1f,
        pan: Float = 0f,
        style: AudioStyle = AudioStyle.XIANXIA_HYBRID
    ): FloatArray {
        val tailSec = if (echoMix > 0.01f) 0.24f else 0.03f
        val totalFrames = ((durationSec + tailSec) * SAMPLE_RATE).toInt().coerceAtLeast(1024)
        val mixL = FloatArray(totalFrames)
        val mixR = FloatArray(totalFrames)

        val panRad = ((pan.coerceIn(-1f, 1f) + 1f) * 0.25f) * PI
        val baseGainL = cos(panRad).toFloat() * 1.28f
        val baseGainR = sin(panRad).toFloat() * 1.28f

        for ((vIdx, v) in voices.withIndex()) {
            val startIdx = (v.startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
            val len = (v.durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
            val endIdx = (startIdx + len).coerceAtMost(totalFrames)
            if (startIdx >= endIdx) continue

            val attackSamples = (v.attack * SAMPLE_RATE).toInt().coerceAtLeast(1)
            var phase = 0.0
            var modPhase = 0.0
            var lpState = 0f
            var heldNoise = 0f
            var lfsr = (0xACE1 xor (v.startFreq.toInt() * 31)).coerceAtLeast(1)

            // Subtle per-voice stereo spread for lush polyphony
            val vSpread = if (vIdx % 2 == 0) 0.12f else -0.12f
            val vGainL = (baseGainL * (1f - vSpread)).coerceAtLeast(0.2f)
            val vGainR = (baseGainR * (1f + vSpread)).coerceAtLeast(0.2f)

            val effectiveWave = if (style == AudioStyle.RETRO_8BIT && v.wave == Wave.FM_BELL) {
                Wave.SQUARE
            } else {
                v.wave
            }

            for (idx in startIdx until endIdx) {
                val localI = idx - startIdx
                val t = localI.toFloat() / len
                val curFreq = (v.startFreq + (v.endFreq - v.startFreq) * t) * pitchScale

                val attEnv = if (localI < attackSamples) localI.toFloat() / attackSamples else 1f
                val decEnv = exp((-t * 3.4f).toDouble()).toFloat()
                val env = attEnv * decEnv * (1f - (t * t * t * 0.22f))

                val dtPhase = curFreq.toDouble() / SAMPLE_RATE
                phase += dtPhase

                val raw = when (effectiveWave) {
                    Wave.SINE -> sin(TWO_PI * phase).toFloat()
                    Wave.TRIANGLE -> 1f - 4f * abs((phase % 1.0).toFloat() - 0.5f)
                    Wave.SQUARE -> if ((phase % 1.0) < 0.42) 0.88f else -0.88f
                    Wave.SAW -> (((phase % 1.0) * 2.0) - 1.0).toFloat() * 0.88f
                    Wave.FM_BELL -> {
                        modPhase += dtPhase * v.fmRatio
                        val modIndex = v.fmDepth * (1f - t * 0.65f)
                        sin(TWO_PI * phase + modIndex * sin(TWO_PI * modPhase)).toFloat()
                    }
                    Wave.LP_NOISE -> {
                        val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                        lfsr = (lfsr shr 1) or (bit shl 15)
                        val white = if ((lfsr and 1) == 1) 1f else -1f
                        lpState += v.cutoff * (white - lpState)
                        lpState
                    }
                    Wave.BITCRUSH_NOISE -> {
                        // Retro 8-bit sample-and-hold quantized explosion noise!
                        val holdStep = (3 + (t * 8).toInt()).coerceAtLeast(2)
                        if (localI % holdStep == 0) {
                            val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                            lfsr = (lfsr shr 1) or (bit shl 15)
                            val white = if ((lfsr and 1) == 1) 1f else -1f
                            lpState += v.cutoff * (white - lpState)
                            heldNoise = floor(lpState * 6f) / 6f
                        }
                        heldNoise
                    }
                }

                val sig = raw * v.volume * env
                mixL[idx] += sig * vGainL
                mixR[idx] += sig * vGainR
            }
        }

        // Cross-stereo ping-pong shimmer echo!
        if (echoMix > 0.01f) {
            val tap1 = (0.088f * SAMPLE_RATE).toInt()
            val tap2 = (0.172f * SAMPLE_RATE).toInt()
            for (i in tap1 until totalFrames) {
                var fbL = mixR[i - tap1] * echoMix
                var fbR = mixL[i - tap1] * echoMix
                if (i >= tap2) {
                    fbL += mixL[i - tap2] * (echoMix * 0.45f)
                    fbR += mixR[i - tap2] * (echoMix * 0.45f)
                }
                mixL[i] += fbL
                mixR[i] += fbR
            }
        }

        val fadeOutSamples = (0.015f * SAMPLE_RATE).toInt().coerceAtMost(totalFrames / 4)
        val stereo = FloatArray(totalFrames * 2)
        for (i in 0 until totalFrames) {
            val tailFade = if (i >= totalFrames - fadeOutSamples) {
                (totalFrames - i).toFloat() / fadeOutSamples
            } else 1f
            stereo[i * 2] = (tanh(mixL[i].toDouble() * 1.15) * tailFade * 0.92).toFloat()
            stereo[i * 2 + 1] = (tanh(mixR[i].toDouble() * 1.15) * tailFade * 0.92).toFloat()
        }
        return stereo
    }
}
