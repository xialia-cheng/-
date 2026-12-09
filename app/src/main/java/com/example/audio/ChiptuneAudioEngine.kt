package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.util.Log
import com.example.model.ElementType
import com.example.model.GameDifficulty
import com.example.model.RingTier
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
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
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

enum class BgmMood {
    TITLE_PEACE,
    EXPLORE,
    COMBAT,
    BOSS_EPIC
}

enum class AudioStyle(val displayName: String) {
    SYMPHONIC_CINEMATIC("交响史诗 · 混合引擎"),
    XIANXIA_HYBRID("仙侠融合"),
    RETRO_8BIT("复古8-bit")
}

/**
 * 44.1kHz Persistent Stereo Software Mixer + Hybrid Symphonic (External OGG MediaPlayer/SoundPool
 * with automatic Xianxia FM / jsfxr 8-Bit fallback) Audio Engine.
 */
class ChiptuneAudioEngine(private val context: Context? = null) {

    companion object {
        private const val TAG = "DouluoAudio"
        const val SAMPLE_RATE = 44100
        private const val MIX_BLOCK_FRAMES = 1024
        private const val MAX_CONCURRENT_SFX = 16
        private const val TWO_PI = 2.0 * PI
        private const val EXTERNAL_BGM_BUS_TRIM = 0.32f
        private const val EXTERNAL_SFX_BUS_TRIM = 0.78f
        private const val EXTERNAL_CROSSFADE_MS = 1200L
        private const val IDLE_SLEEP_BLOCKS = 65 // ~1.5s of silence -> sleep AudioTrack

        const val AUDIO_CREDITS_TEXT =
            "交响史诗混合引擎支持 CC0 / CC-BY 开源音色包（assets/audio/bgm 与 assets/audio/sfx），" +
                "缺失外置音色时自动无缝回退至 44.1kHz 仙侠融合实时合成引擎。"
    }

    private val exceptionHandler = CoroutineExceptionHandler { _, t ->
        runCatching { Log.w(TAG, "Audio coroutine exception: ${t.message}") }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val mixerLock = Any()
    private val voicesLock = Any()
    private val extBgmLock = Any()

    @Volatile
    private var isBackgrounded: Boolean = false

    @Volatile
    private var focusDucked: Boolean = false

    @Volatile
    private var focusPaused: Boolean = false

    @Volatile
    private var currentAudioTrack: AudioTrack? = null

    @Volatile
    var isMuted: Boolean = false
        set(value) {
            field = value
            if (value) {
                synchronized(voicesLock) { activeVoices.clear() }
                stopMixer()
                stopExternalBgm()
                abandonAudioFocus()
            } else if (!isBackgrounded) {
                focusPaused = false
                if (audioStyle == AudioStyle.SYMPHONIC_CINEMATIC && isBgmEnabled) {
                    syncExternalBgmForMood(targetMood)
                }
                ensureMixerRunning()
            }
        }

    @Volatile
    var isBgmEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                stopExternalBgm()
            } else if (!isMuted && !isBackgrounded) {
                if (audioStyle == AudioStyle.SYMPHONIC_CINEMATIC) {
                    syncExternalBgmForMood(targetMood)
                }
                ensureMixerRunning()
            }
        }

    @Volatile
    var bgmVolume: Float = 0.75f
        set(value) {
            field = value.coerceIn(0f, 1f)
            updateExternalBgmVolume()
        }

    @Volatile
    var sfxVolume: Float = 0.90f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    @Volatile
    var audioStyle: AudioStyle = AudioStyle.SYMPHONIC_CINEMATIC
        set(value) {
            if (field == value) return
            field = value
            if (value == AudioStyle.SYMPHONIC_CINEMATIC && isBgmEnabled && !isMuted && !isBackgrounded) {
                syncExternalBgmForMood(targetMood)
            } else {
                stopExternalBgm()
            }
        }

    @Volatile
    private var currentMood: BgmMood = BgmMood.TITLE_PEACE

    @Volatile
    private var targetMood: BgmMood = BgmMood.TITLE_PEACE

    private val pendingMoodRequest = AtomicReference<BgmMood?>(null)

    @Volatile
    private var moodCrossfade: Float = 1f // 1f = fully on targetMood

    @Volatile
    var combatTensionEnraged: Boolean = false

    @Volatile
    var combatTensionLowHp: Boolean = false

    @Volatile
    private var duckLevel: Float = 1f

    @Volatile
    private var pendingDuckTarget: Float = 1f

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

    private val activeVoices = ArrayList<PlayingSfx>(MAX_CONCURRENT_SFX + 2)

    // Optional res/raw & assets/audio/sfx OGG SoundPool override layer (active in SYMPHONIC_CINEMATIC)
    private val rawResCache = ConcurrentHashMap<String, Int>()
    private val assetSfxCache = ConcurrentHashMap<String, List<String>>()
    private val soundPoolIds = ConcurrentHashMap<String, Int>()
    private val loadedSoundIds = ConcurrentHashMap.newKeySet<Int>()
    @Volatile
    private var soundPool: SoundPool? = null

    // Dual MediaPlayer A/B crossfade decks for assets/audio/bgm/*.ogg
    private var extDeckA: MediaPlayer? = null
    private var extDeckB: MediaPlayer? = null
    private var extUsingA: Boolean = true
    private var extFadeJob: Job? = null
    private var extDuckJob: Job? = null
    @Volatile
    private var extDuckGain: Float = 1f
    @Volatile
    private var isExternalBgmActive: Boolean = false
    @Volatile
    private var currentExternalMood: BgmMood? = null

    val hasExternalSymphonicAssets: Boolean by lazy {
        val ctx = context ?: return@lazy false
        runCatching {
            val bgmList = ctx.assets.list("audio/bgm").orEmpty()
            val sfxList = ctx.assets.list("audio/sfx").orEmpty()
            bgmList.any { it.endsWith(".ogg", ignoreCase = true) } ||
                sfxList.any { it.endsWith(".ogg", ignoreCase = true) }
        }.getOrDefault(false)
    }

    // Android AudioFocus state
    private var audioManager: AudioManager? = null
    private var focusRequestObj: Any? = null
    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                focusPaused = true
                stopMixer()
                pauseExternalBgm()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                focusDucked = true
                updateExternalBgmVolume()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                focusPaused = false
                focusDucked = false
                updateExternalBgmVolume()
                if (!isMuted && !isBackgrounded) {
                    if (audioStyle == AudioStyle.SYMPHONIC_CINEMATIC && isBgmEnabled) {
                        resumeExternalBgmOrSync()
                    }
                    ensureMixerRunning()
                }
            }
        }
    }

    init {
        context?.let { ctx ->
            audioManager = runCatching {
                ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            }.getOrNull()
        }
    }

    // =========================================================================
    // LIFECYCLE, MOOD & MIXER CONTROL
    // =========================================================================

    fun setBgmMood(mood: BgmMood) {
        if (mood != targetMood && mood != pendingMoodRequest.get()) {
            pendingMoodRequest.set(mood)
        }
        if (audioStyle == AudioStyle.SYMPHONIC_CINEMATIC && isBgmEnabled && !isMuted && !isBackgrounded) {
            syncExternalBgmForMood(mood)
        }
    }

    fun setCombatTension(enraged: Boolean, lowHp: Boolean) {
        combatTensionEnraged = enraged
        combatTensionLowHp = lowHp
    }

    fun onBecomingNoisy() {
        focusPaused = true
        synchronized(voicesLock) { activeVoices.clear() }
        stopMixer()
        pauseExternalBgm()
    }

    fun onAppBackground() {
        isBackgrounded = true
        synchronized(voicesLock) { activeVoices.clear() }
        stopMixer()
        pauseExternalBgm()
        abandonAudioFocus()
    }

    fun onAppForeground() {
        isBackgrounded = false
        focusPaused = false
        if (!isMuted) {
            if (audioStyle == AudioStyle.SYMPHONIC_CINEMATIC && isBgmEnabled) {
                resumeExternalBgmOrSync()
            }
            ensureMixerRunning()
        }
    }

    fun startBgm() {
        if (!isMuted && !isBackgrounded) {
            if (audioStyle == AudioStyle.SYMPHONIC_CINEMATIC && isBgmEnabled) {
                syncExternalBgmForMood(targetMood)
            }
            ensureMixerRunning()
        }
    }

    fun stopBgm() {
        if (isMuted || isBackgrounded) {
            stopMixer()
            stopExternalBgm()
        }
    }

    fun release() {
        synchronized(voicesLock) { activeVoices.clear() }
        stopMixer()
        stopExternalBgm()
        abandonAudioFocus()
        runCatching { soundPool?.release() }
        soundPool = null
        scope.cancel()
    }

    private fun moodToAssetPath(mood: BgmMood): String = when (mood) {
        BgmMood.TITLE_PEACE -> "audio/bgm/bgm_title.ogg"
        BgmMood.EXPLORE -> "audio/bgm/bgm_explore.ogg"
        BgmMood.COMBAT -> "audio/bgm/bgm_combat.ogg"
        BgmMood.BOSS_EPIC -> "audio/bgm/bgm_boss.ogg"
    }

    private fun effectiveExternalBgmVol(): Float {
        if (isMuted || !isBgmEnabled || isBackgrounded || focusPaused) return 0f
        return (bgmVolume * EXTERNAL_BGM_BUS_TRIM * extDuckGain * (if (focusDucked) 0.25f else 1f))
            .coerceIn(0f, 1f)
    }

    private fun updateExternalBgmVolume() {
        synchronized(extBgmLock) {
            if (!isExternalBgmActive) return
            val vol = effectiveExternalBgmVol()
            val activePlayer = if (extUsingA) extDeckA else extDeckB
            runCatching { activePlayer?.setVolume(vol, vol) }
        }
    }

    private fun triggerExternalDuck() {
        if (!isExternalBgmActive) return
        extDuckGain = 0.55f
        updateExternalBgmVolume()
        extDuckJob?.cancel()
        extDuckJob = scope.launch {
            val steps = 10
            for (i in 1..steps) {
                delay(40L)
                extDuckGain = 0.55f + 0.45f * (i.toFloat() / steps)
                updateExternalBgmVolume()
            }
            extDuckGain = 1f
            updateExternalBgmVolume()
        }
    }

    private fun syncExternalBgmForMood(mood: BgmMood) {
        val ctx = context ?: return
        if (audioStyle != AudioStyle.SYMPHONIC_CINEMATIC || isMuted || !isBgmEnabled || isBackgrounded || focusPaused) {
            return
        }
        synchronized(extBgmLock) {
            if (isExternalBgmActive && currentExternalMood == mood) {
                val activePlayer = if (extUsingA) extDeckA else extDeckB
                if (activePlayer != null && !activePlayer.isPlaying) {
                    runCatching {
                        val v = effectiveExternalBgmVol()
                        activePlayer.setVolume(v, v)
                        activePlayer.start()
                    }
                }
                return
            }
        }
        val assetPath = moodToAssetPath(mood)
        val afd = runCatching { ctx.assets.openFd(assetPath) }.getOrNull()
        if (afd == null) {
            // No external asset bundled for this mood -> gracefully fall back to Xianxia synth
            stopExternalBgm()
            return
        }
        if (!requestAudioFocus()) {
            runCatching { afd.close() }
            return
        }
        val nextPlayer = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                isLooping = true
                setVolume(0f, 0f)
                prepare()
            }
        }.getOrNull()
        runCatching { afd.close() }
        if (nextPlayer == null) {
            stopExternalBgm()
            return
        }

        val oldPlayer: MediaPlayer?
        synchronized(extBgmLock) {
            extFadeJob?.cancel()
            oldPlayer = if (extUsingA) extDeckA else extDeckB
            if (extUsingA) {
                extDeckB?.let { runCatching { it.stop(); it.release() } }
                extDeckB = nextPlayer
            } else {
                extDeckA?.let { runCatching { it.stop(); it.release() } }
                extDeckA = nextPlayer
            }
            extUsingA = !extUsingA
            currentExternalMood = mood
            isExternalBgmActive = true
        }

        runCatching { nextPlayer.start() }
        extFadeJob = scope.launch {
            val steps = 20
            val stepDelay = EXTERNAL_CROSSFADE_MS / steps
            for (i in 1..steps) {
                val t = i.toFloat() / steps
                val targetVol = effectiveExternalBgmVol()
                runCatching { nextPlayer.setVolume(targetVol * t, targetVol * t) }
                oldPlayer?.let { p ->
                    runCatching { p.setVolume(targetVol * (1f - t), targetVol * (1f - t)) }
                }
                delay(stepDelay)
            }
            oldPlayer?.let { p ->
                runCatching {
                    if (p.isPlaying) p.stop()
                    p.release()
                }
                synchronized(extBgmLock) {
                    if (extDeckA === p) extDeckA = null
                    if (extDeckB === p) extDeckB = null
                }
            }
        }
    }

    private fun pauseExternalBgm() {
        synchronized(extBgmLock) {
            extFadeJob?.cancel()
            runCatching { if (extDeckA?.isPlaying == true) extDeckA?.pause() }
            runCatching { if (extDeckB?.isPlaying == true) extDeckB?.pause() }
        }
    }

    private fun resumeExternalBgmOrSync() {
        val activePlayer = synchronized(extBgmLock) {
            if (!isExternalBgmActive) null else if (extUsingA) extDeckA else extDeckB
        }
        if (activePlayer != null) {
            if (requestAudioFocus()) {
                runCatching {
                    val v = effectiveExternalBgmVol()
                    activePlayer.setVolume(v, v)
                    activePlayer.start()
                }
            }
        } else {
            syncExternalBgmForMood(targetMood)
        }
    }

    private fun stopExternalBgm() {
        synchronized(extBgmLock) {
            extFadeJob?.cancel()
            extFadeJob = null
            extDuckJob?.cancel()
            extDuckJob = null
            isExternalBgmActive = false
            currentExternalMood = null
            extDeckA?.let { runCatching { if (it.isPlaying) it.stop(); it.release() } }
            extDeckB?.let { runCatching { if (it.isPlaying) it.stop(); it.release() } }
            extDeckA = null
            extDeckB = null
        }
    }

    private fun requestAudioFocus(): Boolean {
        val am = audioManager ?: return true
        return runCatching {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                (focusRequestObj as? AudioFocusRequest)?.let { old ->
                    runCatching { am.abandonAudioFocusRequest(old) }
                }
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
            if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                focusPaused = false
                true
            } else {
                focusPaused = (result == AudioManager.AUDIOFOCUS_REQUEST_FAILED)
                result != AudioManager.AUDIOFOCUS_REQUEST_FAILED
            }
        }.getOrDefault(true)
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
            val hasVoices = synchronized(voicesLock) { activeVoices.isNotEmpty() }
            val needsSynthBgm = isBgmEnabled && !isExternalBgmActive
            if (!needsSynthBgm && !hasVoices) return
            if (mixerJob?.isActive == true) return
            if (!requestAudioFocus()) return
            mixerJob = scope.launch {
                runPersistentMixerLoop()
            }
        }
    }

    private fun stopMixer() {
        synchronized(mixerLock) {
            mixerJob?.cancel()
            mixerJob = null
            currentAudioTrack?.let { t ->
                runCatching {
                    if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        t.pause()
                        t.flush()
                        t.stop()
                    }
                }
            }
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

        while (kotlinx.coroutines.currentCoroutineContext().isActive && !isMuted && !isBackgrounded && !focusPaused) {
            var track: AudioTrack? = null
            var shouldSleepIdle = false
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
                currentAudioTrack = track
                consecutiveFailures = 0
                track.play()
                var idleBlocks = 0

                while (kotlinx.coroutines.currentCoroutineContext().isActive && !isMuted && !isBackgrounded && !focusPaused) {
                    val hasVoices = synchronized(voicesLock) { activeVoices.isNotEmpty() }
                    val needsSynthBgm = isBgmEnabled && !isExternalBgmActive
                    if (!needsSynthBgm && !hasVoices) {
                        idleBlocks++
                        if (idleBlocks >= IDLE_SLEEP_BLOCKS) {
                            shouldSleepIdle = true
                            break
                        }
                    } else {
                        idleBlocks = 0
                    }

                    mixOneBlock(floatBlock, MIX_BLOCK_FRAMES)
                    for (i in pcmBlock.indices) {
                        pcmBlock[i] = (floatBlock[i] * Short.MAX_VALUE)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                    }
                    var offset = 0
                    var writeErr = false
                    var zeroCount = 0
                    while (offset < pcmBlock.size && kotlinx.coroutines.currentCoroutineContext().isActive && !isMuted && !isBackgrounded && !focusPaused) {
                        val written = track.write(pcmBlock, offset, pcmBlock.size - offset)
                        if (written < 0) {
                            runCatching { Log.w(TAG, "AudioTrack write error ($written), rebuilding stream...") }
                            writeErr = true
                            break
                        }
                        if (written == 0) {
                            zeroCount++
                            if (zeroCount > 24) {
                                writeErr = true
                                break
                            }
                            delay(5L)
                            continue
                        }
                        offset += written
                    }
                    if (writeErr) break
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                runCatching { Log.w(TAG, "Mixer loop exception: ${t.message}") }
                delay(250L)
            } finally {
                if (currentAudioTrack === track) currentAudioTrack = null
                track?.let { t ->
                    if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        runCatching { t.pause(); t.flush(); t.stop() }
                    }
                    runCatching { t.release() }
                }
            }
            if (shouldSleepIdle) {
                val myJob = kotlinx.coroutines.currentCoroutineContext()[Job]
                synchronized(mixerLock) {
                    if (mixerJob === myJob) {
                        mixerJob = null
                    }
                }
                return
            }
            if (kotlinx.coroutines.currentCoroutineContext().isActive && !isMuted && !isBackgrounded && !focusPaused) {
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
            RingTier.GOD_RING -> playLayered(
                durationSec = 1.28f,
                echoMix = 0.52f,
                duckBgm = true,
                voices = listOf(
                    Voice(0.00f, 1.05f, 55.00f, 55.00f, Wave.SINE, 0.64f, attack = 0.015f),
                    Voice(0.00f, 0.84f, 293.66f, 295.0f, Wave.FM_BELL, 0.46f, fmRatio = 2.0f, fmDepth = 1.6f, pan = -0.22f),
                    Voice(0.06f, 0.80f, 440.00f, 442.0f, Wave.FM_BELL, 0.42f, fmRatio = 2.5f, fmDepth = 1.4f, pan = 0.22f),
                    Voice(0.13f, 0.78f, 587.33f, 590.0f, Wave.FM_BELL, 0.44f, fmRatio = 3.0f, fmDepth = 1.4f),
                    Voice(0.22f, 0.76f, 880.00f, 884.0f, Wave.PLUCK_STRING, 0.36f, pan = -0.18f),
                    Voice(0.30f, 0.80f, 1174.66f, 1180.0f, Wave.BREATH_FLUTE, 0.34f, pan = 0.18f),
                    Voice(0.38f, 0.82f, 1567.98f, 1574.0f, Wave.FM_BELL, 0.36f, fmRatio = 2.0f, fmDepth = 0.9f)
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
            RingTier.GOD_RING -> 587.33f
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

    fun playSuperArtifactCast() = playLayered(
        durationSec = 1.15f,
        echoMix = 0.46f,
        cueKey = "super_artifact_cast",
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.65f, 82.41f, 38f, Wave.SINE, 0.70f, attack = 0.005f, expSweep = true),
            Voice(0.02f, 0.38f, 520f, 2800f, Wave.BP_NOISE, 0.34f, cutoff = 0.36f),
            Voice(0.05f, 0.72f, 440f, 880f, Wave.FM_BELL, 0.46f, fmRatio = 2.5f, fmDepth = 2.2f, pan = -0.22f),
            Voice(0.12f, 0.76f, 659.25f, 1318.5f, Wave.FM_BELL, 0.44f, fmRatio = 3.0f, fmDepth = 1.8f, pan = 0.22f),
            Voice(0.20f, 0.80f, 1567.98f, 1574f, Wave.PLUCK_STRING, 0.36f)
        )
    )

    fun playRingSkillCast(tier: RingTier, element: ElementType, isCrit: Boolean) {
        val voices = mutableListOf<Voice>()
        val ringPitch = when (tier) {
            RingTier.TEN_YEAR -> 880f
            RingTier.HUNDRED_YEAR -> 740f
            RingTier.THOUSAND_YEAR -> 622f
            RingTier.TEN_THOUSAND_YEAR -> 246f
            RingTier.HUNDRED_THOUSAND_YEAR -> 330f
            RingTier.MILLION_YEAR -> 523f
            RingTier.GOD_RING -> 659.25f
        }
        // Stage 1: Tier-scaled Spirit Ring Ignition Chime
        voices += Voice(0.00f, 0.18f, ringPitch * 0.78f, ringPitch * 1.48f, Wave.FM_BELL, 0.36f, fmRatio = 3.1f, fmDepth = 1.6f, pan = -0.18f, decayRate = 4.2f)
        voices += Voice(0.02f, 0.22f, ringPitch * 1.18f, ringPitch * 1.50f, Wave.PLUCK_STRING, 0.26f, pan = 0.20f, decayRate = 4.6f)
        if (tier.ordinal >= RingTier.TEN_THOUSAND_YEAR.ordinal) {
            voices += Voice(0.00f, 0.40f, 96f, 40f, Wave.SINE, 0.56f, attack = 0.004f, expSweep = true, decayRate = 3.2f)
        }

        // Stage 2 & 3: Elemental Body + Tail
        when (element) {
            ElementType.GRASS -> {
                voices += Voice(0.05f, 0.16f, 950f, 2600f, Wave.BP_NOISE, 0.28f, cutoff = 0.32f, pan = -0.22f)
                voices += Voice(0.08f, 0.28f, 587.33f, 880f, Wave.BREATH_FLUTE, 0.36f, vibratoHz = 5.5f, vibratoDepth = 0.02f, pan = 0.18f)
                voices += Voice(0.14f, 0.30f, 1174.66f, 1046.5f, Wave.PLUCK_STRING, 0.32f, pan = -0.10f)
            }
            ElementType.EARTH -> {
                voices += Voice(0.05f, 0.44f, 128f, 34f, Wave.SINE, 0.64f, attack = 0.003f, expSweep = true, decayRate = 2.8f)
                voices += Voice(0.06f, 0.26f, 480f, 85f, Wave.BITCRUSH_NOISE, 0.42f, cutoff = 0.20f, expSweep = true, pan = -0.15f)
                voices += Voice(0.08f, 0.26f, 165f, 58f, Wave.SOFT_SAT_SAW, 0.30f, expSweep = true, pan = 0.15f)
            }
            ElementType.FIRE -> {
                voices += Voice(0.05f, 0.36f, 460f, 2100f, Wave.BP_NOISE, 0.42f, cutoff = 0.30f, pan = 0.18f)
                voices += Voice(0.07f, 0.30f, 260f, 88f, Wave.SOFT_SAT_SAW, 0.32f, expSweep = true, pan = -0.16f)
                voices += Voice(0.06f, 0.28f, 136f, 52f, Wave.SINE, 0.54f, expSweep = true)
            }
            ElementType.ICE -> {
                voices += Voice(0.05f, 0.12f, 3800f, 5200f, Wave.BP_NOISE, 0.24f, cutoff = 0.48f, pan = 0.25f)
                voices += Voice(0.06f, 0.26f, 1760f, 2637f, Wave.FM_BELL, 0.40f, fmRatio = 3.5f, fmDepth = 2.1f, pan = -0.22f, decayRate = 3.2f)
                voices += Voice(0.11f, 0.30f, 2349f, 1975f, Wave.FM_BELL, 0.36f, fmRatio = 4.1f, fmDepth = 1.6f, pan = 0.22f, decayRate = 2.9f)
            }
            ElementType.THUNDER -> {
                voices += Voice(0.05f, 0.10f, 1750f, 420f, Wave.SQUARE, 0.34f, expSweep = true, pan = -0.30f)
                voices += Voice(0.08f, 0.10f, 2350f, 520f, Wave.SOFT_SAT_SAW, 0.30f, expSweep = true, pan = 0.30f)
                voices += Voice(0.06f, 0.26f, 3200f, 320f, Wave.BP_NOISE, 0.40f, cutoff = 0.44f, expSweep = true)
                voices += Voice(0.09f, 0.36f, 108f, 38f, Wave.SINE, 0.58f, expSweep = true)
            }
            ElementType.WIND -> {
                voices += Voice(0.04f, 0.32f, 580f, 3600f, Wave.BP_NOISE, 0.36f, cutoff = 0.38f, pan = -0.28f)
                voices += Voice(0.08f, 0.24f, 987.77f, 1480f, Wave.BREATH_FLUTE, 0.34f, vibratoHz = 6.2f, vibratoDepth = 0.024f, pan = 0.24f)
                voices += Voice(0.14f, 0.24f, 1318.5f, 1975f, Wave.PLUCK_STRING, 0.30f, pan = -0.14f)
            }
            ElementType.METAL -> {
                voices += Voice(0.05f, 0.11f, 3200f, 980f, Wave.BP_NOISE, 0.30f, cutoff = 0.46f, expSweep = true)
                voices += Voice(0.06f, 0.38f, 880f, 872f, Wave.FM_BELL, 0.46f, fmRatio = 3.73f, fmDepth = 3.2f, pan = -0.18f, decayRate = 2.8f)
                voices += Voice(0.07f, 0.28f, 1760f, 1320f, Wave.FM_BELL, 0.34f, fmRatio = 2.41f, fmDepth = 2.4f, pan = 0.22f, decayRate = 3.4f)
            }
            ElementType.POISON -> {
                voices += Voice(0.06f, 0.28f, 1500f, 560f, Wave.BP_NOISE, 0.32f, cutoff = 0.26f, pan = -0.20f)
                voices += Voice(0.07f, 0.24f, 466.16f, 293.66f, Wave.FM_BELL, 0.38f, fmRatio = 1.65f, fmDepth = 2.2f, pan = 0.18f)
                voices += Voice(0.13f, 0.26f, 369.99f, 220f, Wave.SOFT_SAT_SAW, 0.24f, vibratoHz = 7.5f, vibratoDepth = 0.03f)
            }
            ElementType.LIGHT -> {
                voices += Voice(0.06f, 0.38f, 783.99f, 788f, Wave.FM_BELL, 0.42f, fmRatio = 2.0f, fmDepth = 1.1f, pan = -0.22f, decayRate = 2.6f)
                voices += Voice(0.10f, 0.38f, 1174.66f, 1180f, Wave.PLUCK_STRING, 0.36f, pan = 0.22f, decayRate = 2.8f)
                voices += Voice(0.15f, 0.40f, 1567.98f, 1574f, Wave.BREATH_FLUTE, 0.30f, vibratoHz = 4.8f, vibratoDepth = 0.015f)
            }
            ElementType.DARK -> {
                voices += Voice(0.05f, 0.42f, 195f, 44f, Wave.SINE, 0.62f, expSweep = true, decayRate = 2.7f)
                voices += Voice(0.07f, 0.36f, 311.13f, 185f, Wave.FM_BELL, 0.42f, fmRatio = 1.414f, fmDepth = 2.5f, pan = -0.24f)
                voices += Voice(0.06f, 0.28f, 760f, 160f, Wave.BITCRUSH_NOISE, 0.30f, cutoff = 0.18f, pan = 0.24f)
            }
        }

        if (isCrit) {
            voices += Voice(0.11f, 0.28f, 1318.5f, 1975.5f, Wave.FM_BELL, 0.42f, fmRatio = 2.5f, fmDepth = 1.6f, pan = 0.16f)
            voices += Voice(0.10f, 0.18f, 165f, 46f, Wave.SINE, 0.54f, attack = 0.002f, expSweep = true)
        }

        playLayered(
            durationSec = 0.68f,
            echoMix = 0.32f,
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

    fun playRingAbsorbSuccess(tier: RingTier) {
        val isHighTier = tier.ordinal >= RingTier.HUNDRED_THOUSAND_YEAR.ordinal
        val climaxStart = if (isHighTier) 1567.98f else 1046.5f
        val climaxEnd = if (isHighTier) 1572.0f else 1050.0f
        playLayered(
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
                Voice(0.50f, 0.58f, climaxStart, climaxEnd, Wave.FM_BELL, 0.46f, fmRatio = 2.0f, fmDepth = 1.0f)
            )
        )
    }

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
            val baseF = when (element) {
                ElementType.METAL -> 560f
                ElementType.THUNDER -> 640f
                ElementType.ICE -> 720f
                ElementType.EARTH -> 260f
                ElementType.DARK -> 290f
                else -> 430f
            } + variant * 45f + (if (isCrit) 210f else 0f)
            submitJsfxr(
                JsfxrParams(
                    wave = if (isCrit) Wave.SAW else Wave.SQUARE,
                    baseFreq = baseF,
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
        val voices = buildList {
            when (element) {
                ElementType.GRASS -> {
                    add(Voice(0.00f, 0.08f, 1100f, 2400f, Wave.BP_NOISE, 0.28f, cutoff = 0.34f, pan = -0.15f))
                    add(Voice(0.02f, 0.14f, 523.25f + variant * 32f, 349.23f, Wave.PLUCK_STRING, 0.36f, pan = 0.12f))
                    add(Voice(0.02f, 0.11f, impactFreq, 64f, Wave.SINE, 0.44f, expSweep = true))
                }
                ElementType.EARTH -> {
                    add(Voice(0.00f, 0.11f, 500f, 110f, Wave.BITCRUSH_NOISE, 0.36f, cutoff = 0.22f))
                    add(Voice(0.01f, 0.19f, 145f + variant * 12f, 40f, Wave.SINE, 0.64f, attack = 0.002f, expSweep = true))
                    add(Voice(0.02f, 0.14f, 240f, 120f, Wave.SOFT_SAT_SAW, 0.26f, expSweep = true))
                }
                ElementType.FIRE -> {
                    add(Voice(0.00f, 0.13f, 700f, 2200f, Wave.BP_NOISE, 0.36f, cutoff = 0.30f))
                    add(Voice(0.02f, 0.14f, impactFreq, 54f, Wave.SINE, 0.52f, expSweep = true))
                    add(Voice(0.03f, 0.12f, 320f + variant * 25f, 140f, Wave.SOFT_SAT_SAW, 0.28f))
                }
                ElementType.ICE -> {
                    add(Voice(0.00f, 0.07f, 3400f, 4800f, Wave.BP_NOISE, 0.24f, cutoff = 0.48f))
                    add(Voice(0.02f, 0.16f, 1568f + variant * 75f, 2093f, Wave.FM_BELL, 0.36f, fmRatio = 3.5f, fmDepth = 1.9f))
                    add(Voice(0.02f, 0.11f, impactFreq, 60f, Wave.SINE, 0.42f, expSweep = true))
                }
                ElementType.THUNDER -> {
                    add(Voice(0.00f, 0.07f, 1650f + variant * 90f, 460f, Wave.SQUARE, 0.32f, expSweep = true, pan = -0.2f))
                    add(Voice(0.02f, 0.12f, 2400f, 340f, Wave.BP_NOISE, 0.32f, cutoff = 0.44f, pan = 0.2f))
                    add(Voice(0.02f, 0.14f, 150f, 46f, Wave.SINE, 0.56f, expSweep = true))
                }
                ElementType.WIND -> {
                    add(Voice(0.00f, 0.13f, 650f, 3000f, Wave.BP_NOISE, 0.34f, cutoff = 0.38f, pan = -0.22f))
                    add(Voice(0.03f, 0.14f, 880f + variant * 45f, 1318f, Wave.BREATH_FLUTE, 0.28f, pan = 0.22f))
                    add(Voice(0.02f, 0.10f, impactFreq * 1.1f, 70f, Wave.TRIANGLE, 0.34f))
                }
                ElementType.METAL -> {
                    add(Voice(0.00f, 0.085f, 2200f, 620f, Wave.BP_NOISE, 0.30f, cutoff = 0.42f))
                    add(Voice(0.02f, 0.15f, 940f + variant * 60f, 420f, Wave.FM_BELL, 0.40f, fmRatio = 3.2f, fmDepth = 2.4f))
                    add(Voice(0.02f, 0.13f, impactFreq, 52f, Wave.SINE, 0.56f, attack = 0.002f, expSweep = true))
                }
                ElementType.POISON -> {
                    add(Voice(0.00f, 0.11f, 1300f, 520f, Wave.BP_NOISE, 0.28f, cutoff = 0.26f))
                    add(Voice(0.02f, 0.15f, 440f + variant * 28f, 277f, Wave.FM_BELL, 0.36f, fmRatio = 1.65f, fmDepth = 2.0f))
                    add(Voice(0.03f, 0.12f, 155f, 58f, Wave.SINE, 0.46f, expSweep = true))
                }
                ElementType.LIGHT -> {
                    add(Voice(0.00f, 0.09f, 1600f, 2400f, Wave.LP_NOISE, 0.22f, cutoff = 0.35f))
                    add(Voice(0.02f, 0.18f, 784f + variant * 45f, 1046.5f, Wave.PLUCK_STRING, 0.36f, pan = -0.14f))
                    add(Voice(0.02f, 0.16f, 1175f, 1180f, Wave.FM_BELL, 0.32f, fmRatio = 2.0f, fmDepth = 1.0f, pan = 0.14f))
                }
                ElementType.DARK -> {
                    add(Voice(0.00f, 0.12f, 920f, 190f, Wave.BITCRUSH_NOISE, 0.28f, cutoff = 0.20f))
                    add(Voice(0.02f, 0.18f, 311.13f + variant * 20f, 220f, Wave.FM_BELL, 0.38f, fmRatio = 1.414f, fmDepth = 2.2f))
                    add(Voice(0.01f, 0.16f, 140f, 42f, Wave.SINE, 0.56f, expSweep = true))
                }
            }
            if (isCrit) {
                add(Voice(0.055f, 0.24f, 1046f, 1568f, Wave.FM_BELL, 0.44f, fmRatio = 2.0f, fmDepth = 1.3f, pan = 0.18f))
                add(Voice(0.035f, 0.18f, 136f, 42f, Wave.SINE, 0.58f, attack = 0.002f, expSweep = true))
            }
        }
        playLayered(
            durationSec = if (isCrit) 0.38f else 0.26f,
            echoMix = if (isCrit) 0.25f else 0.15f,
            jitterPitch = true,
            duckBgm = isCrit,
            voices = voices
        )
    }

    fun playSkillCooldownDenied() = playLayered(
        durationSec = 0.22f,
        echoMix = 0.12f,
        cueKey = "cd_denied",
        minGapMs = 90L,
        voices = listOf(
            Voice(0.00f, 0.08f, 220f, 185f, Wave.TRIANGLE, 0.34f, attack = 0.003f),
            Voice(0.07f, 0.10f, 165f, 130f, Wave.SINE, 0.38f, attack = 0.003f)
        )
    )

    fun playBossEnrage() = playLayered(
        durationSec = 0.96f,
        echoMix = 0.38f,
        cueKey = "boss_enrage",
        duckBgm = true,
        voices = listOf(
            Voice(0.00f, 0.24f, 96f, 42f, Wave.SINE, 0.68f, attack = 0.004f, expSweep = true),
            Voice(0.18f, 0.42f, 88f, 36f, Wave.SINE, 0.72f, attack = 0.004f, expSweep = true),
            Voice(0.02f, 0.54f, 146.83f, 220f, Wave.SOFT_SAT_SAW, 0.34f, attack = 0.025f, pan = -0.22f),
            Voice(0.10f, 0.58f, 233.08f, 220f, Wave.FM_BELL, 0.44f, fmRatio = 2.75f, fmDepth = 2.4f, pan = 0.22f),
            Voice(0.18f, 0.44f, 900f, 240f, Wave.BITCRUSH_NOISE, 0.32f, cutoff = 0.28f)
        )
    )

    fun playStatusImmune() = playLayered(
        durationSec = 0.28f,
        echoMix = 0.24f,
        cueKey = "status_immune",
        minGapMs = 80L,
        voices = listOf(
            Voice(0.00f, 0.20f, 1244.5f, 1240f, Wave.FM_BELL, 0.38f, fmRatio = 2.41f, fmDepth = 1.8f, pan = -0.18f, decayRate = 4.0f),
            Voice(0.04f, 0.22f, 1864.6f, 1858f, Wave.FM_BELL, 0.32f, fmRatio = 3.0f, fmDepth = 1.4f, pan = 0.18f, decayRate = 4.2f)
        )
    )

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
    // 4. REAL-TIME STEREO MIXER + 64-BEAT MULTI-VOICE DYNAMIC BGM SYNTHESIZER
    // =========================================================================

    private class BgmDeckState {
        var padPhase1: Double = 0.0
        var padPhase2: Double = 0.0
        var padPhase3: Double = 0.0
        var leadPhase: Double = 0.0
        var flutePhase: Double = 0.0
        var harmPhase: Double = 0.0
        var arpPhase: Double = 0.0
        var subPhase: Double = 0.0
        var lfsr: Int = 0xACE1
        var hpState: Double = 0.0
        var prevNoise: Double = 0.0
    }

    private class StereoBgmReverb {
        private val tap1 = (0.023f * SAMPLE_RATE).toInt()
        private val tap2 = (0.037f * SAMPLE_RATE).toInt()
        private val bufL = FloatArray(tap2 + 4)
        private val bufR = FloatArray(tap2 + 4)
        private var idx = 0
        private var lpL = 0f
        private var lpR = 0f

        fun process(inL: Float, inR: Float): Pair<Float, Float> {
            val rIdx1 = (idx - tap1 + bufL.size) % bufL.size
            val rIdx2 = (idx - tap2 + bufL.size) % bufL.size
            val wetRawL = bufR[rIdx1] * 0.55f + bufL[rIdx2] * 0.35f
            val wetRawR = bufL[rIdx1] * 0.55f + bufR[rIdx2] * 0.35f
            lpL += 0.28f * (wetRawL - lpL)
            lpR += 0.28f * (wetRawR - lpR)
            bufL[idx] = (inL + lpL * 0.22f).coerceIn(-1.2f, 1.2f)
            bufR[idx] = (inR + lpR * 0.22f).coerceIn(-1.2f, 1.2f)
            idx = (idx + 1) % bufL.size
            return (inL + lpL * 0.16f) to (inR + lpR * 0.16f)
        }
    }

    private var bgmGlobalFrame: Long = 0L
    private var activeDeck = BgmDeckState()
    private var fadingDeck = BgmDeckState()
    private val bgmReverb = StereoBgmReverb()

    internal fun activeSfxCount(): Int = synchronized(voicesLock) { activeVoices.size }

    internal fun mixOneBlock(outInterleaved: FloatArray, frames: Int) {
        val requested = pendingMoodRequest.getAndSet(null)
        if (requested != null && requested != targetMood) {
            currentMood = targetMood
            targetMood = requested
            fadingDeck = activeDeck
            activeDeck = BgmDeckState()
            moodCrossfade = 0f
        }

        val reqDuck = pendingDuckTarget
        if (reqDuck < 0.999f) {
            duckLevel = minOf(duckLevel, reqDuck)
            pendingDuckTarget = 1f
        }

        val synthBgmActive = isBgmEnabled && !isMuted && !isExternalBgmActive
        val bgmGain = if (synthBgmActive) bgmVolume * (if (focusDucked) 0.25f else 1f) else 0f
        val sfxGainMaster = if (!isMuted) sfxVolume * (if (focusDucked) 0.50f else 1f) else 0f
        val style = audioStyle
        val tension = (if (combatTensionEnraged) 0.6f else 0f) + (if (combatTensionLowHp) 0.4f else 0f)

        // Smooth duck recovery (~400ms back to 1.0)
        val duckRecoveryPerFrame = 1f / (SAMPLE_RATE * 0.40f)
        val crossfadeStepPerFrame = 1f / (SAMPLE_RATE * 0.42f)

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
                val (tL, tR) = synthBgmSample(targetMood, style, bgmGlobalFrame, activeDeck, tension)
                val (bL, bR) = if (moodCrossfade < 0.999f) {
                    val (cL, cR) = synthBgmSample(currentMood, style, bgmGlobalFrame, fadingDeck, tension * 0.5f)
                    val m = moodCrossfade
                    (cL * (1f - m) + tL * m) to (cR * (1f - m) + tR * m)
                } else {
                    tL to tR
                }
                val (revL, revR) = bgmReverb.process(bL, bR)
                val effBgm = bgmGain * duckLevel
                mixL += revL * effBgm
                mixR += revR * effBgm
            }
            bgmGlobalFrame++

            outInterleaved[f * 2] = mixL
            outInterleaved[f * 2 + 1] = mixR
        }

        // Mix active SFX voices into the stereo block under voicesLock to prevent concurrent OOB
        synchronized(voicesLock) {
            if (activeVoices.isNotEmpty()) {
                val it = activeVoices.iterator()
                while (it.hasNext()) {
                    val voice = it.next()
                    val startCursor = voice.frameCursor
                    val remaining = voice.totalFrames - startCursor
                    if (remaining <= 0) {
                        it.remove()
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
                        it.remove()
                    }
                }
            }
        }

        // Master warm soft-clipping limiter so phone speakers stay loud, punchy & distortion-free
        for (i in 0 until frames * 2) {
            outInterleaved[i] = tanh(outInterleaved[i].toDouble() * 1.12).toFloat().coerceIn(-0.98f, 0.98f)
        }
    }

    internal fun renderBgmBlock(mood: BgmMood, style: AudioStyle, frames: Int): FloatArray {
        val out = FloatArray(frames * 2)
        val deck = BgmDeckState()
        val rev = StereoBgmReverb()
        var frameIdx = 0L
        for (f in 0 until frames) {
            val (rawL, rawR) = synthBgmSample(mood, style, frameIdx++, deck, 0f)
            val (l, r) = rev.process(rawL, rawR)
            out[f * 2] = tanh(l.toDouble()).toFloat()
            out[f * 2 + 1] = tanh(r.toDouble()).toFloat()
        }
        return out
    }

    // 64-beat A/A'/B/C Pentatonic Xianxia Motifs (D minor / F major pentatonic)
    private val titleMotif = floatArrayOf(
        // A (0..15)
        293.66f, 440.00f, 523.25f, 440.00f,  349.23f, 523.25f, 587.33f, 440.00f,
        392.00f, 587.33f, 698.46f, 587.33f,  440.00f, 523.25f, 440.00f, 293.66f,
        // A' (16..31)
        349.23f, 523.25f, 587.33f, 698.46f,  659.25f, 587.33f, 523.25f, 440.00f,
        392.00f, 440.00f, 523.25f, 587.33f,  440.00f, 392.00f, 349.23f, 293.66f,
        // B (32..47)
        587.33f, 698.46f, 880.00f, 698.46f,  659.25f, 587.33f, 523.25f, 440.00f,
        523.25f, 587.33f, 698.46f, 783.99f,  880.00f, 783.99f, 698.46f, 587.33f,
        // C (48..63)
        698.46f, 659.25f, 587.33f, 523.25f,  440.00f, 523.25f, 587.33f, 440.00f,
        392.00f, 440.00f, 523.25f, 392.00f,  349.23f, 440.00f, 293.66f, 293.66f
    )
    private val titleCounter = floatArrayOf(
        // B-section lush flute counter-melody (64 beats, silent or harmonic in A/A', lyrical in B/C)
        0f, 0f, 0f, 0f,  0f, 0f, 0f, 0f,  0f, 0f, 0f, 0f,  0f, 0f, 0f, 0f,
        440.00f, 0f, 523.25f, 0f,  587.33f, 0f, 523.25f, 0f,  440.00f, 0f, 392.00f, 0f,  440.00f, 0f, 293.66f, 0f,
        880.00f, 783.99f, 698.46f, 587.33f,  523.25f, 587.33f, 698.46f, 587.33f,
        698.46f, 783.99f, 880.00f, 1046.50f,  880.00f, 783.99f, 698.46f, 587.33f,
        523.25f, 587.33f, 698.46f, 587.33f,  523.25f, 440.00f, 392.00f, 440.00f,
        523.25f, 440.00f, 392.00f, 349.23f,  440.00f, 523.25f, 587.33f, 440.00f
    )

    private val exploreMotif = floatArrayOf(
        // A
        392.00f, 440.00f, 523.25f, 587.33f,  659.25f, 587.33f, 523.25f, 440.00f,
        392.00f, 523.25f, 587.33f, 783.99f,  659.25f, 587.33f, 440.00f, 392.00f,
        // A'
        440.00f, 523.25f, 659.25f, 587.33f,  523.25f, 440.00f, 392.00f, 329.63f,
        392.00f, 440.00f, 523.25f, 659.25f,  783.99f, 659.25f, 587.33f, 523.25f,
        // B
        783.99f, 880.00f, 1046.50f, 880.00f, 783.99f, 659.25f, 587.33f, 523.25f,
        659.25f, 783.99f, 880.00f, 783.99f,  659.25f, 587.33f, 523.25f, 440.00f,
        // C
        523.25f, 587.33f, 659.25f, 783.99f,  659.25f, 587.33f, 523.25f, 440.00f,
        392.00f, 440.00f, 523.25f, 440.00f,  392.00f, 329.63f, 392.00f, 440.00f
    )
    private val exploreCounter = floatArrayOf(
        0f, 0f, 0f, 0f,  0f, 0f, 0f, 0f,  0f, 0f, 0f, 0f,  0f, 0f, 0f, 0f,
        523.25f, 0f, 587.33f, 0f,  659.25f, 0f, 523.25f, 0f,  440.00f, 0f, 392.00f, 0f,  440.00f, 0f, 523.25f, 0f,
        587.33f, 659.25f, 783.99f, 659.25f,  587.33f, 523.25f, 440.00f, 392.00f,
        523.25f, 659.25f, 783.99f, 659.25f,  587.33f, 523.25f, 440.00f, 392.00f,
        783.99f, 0f, 659.25f, 0f,  587.33f, 0f, 523.25f, 0f,
        440.00f, 0f, 523.25f, 0f,  587.33f, 0f, 392.00f, 0f
    )

    private val combatMotif = floatArrayOf(
        // A
        293.66f, 293.66f, 440.00f, 392.00f,  349.23f, 440.00f, 523.25f, 440.00f,
        587.33f, 523.25f, 440.00f, 349.23f,  392.00f, 440.00f, 523.25f, 587.33f,
        // A'
        293.66f, 349.23f, 440.00f, 523.25f,  587.33f, 523.25f, 440.00f, 392.00f,
        349.23f, 392.00f, 440.00f, 523.25f,  440.00f, 392.00f, 349.23f, 293.66f,
        // B
        587.33f, 587.33f, 698.46f, 659.25f,  587.33f, 523.25f, 440.00f, 523.25f,
        698.46f, 659.25f, 587.33f, 523.25f,  698.46f, 783.99f, 880.00f, 698.46f,
        // C
        587.33f, 523.25f, 440.00f, 392.00f,  349.23f, 440.00f, 523.25f, 587.33f,
        659.25f, 587.33f, 523.25f, 440.00f,  392.00f, 440.00f, 349.23f, 293.66f
    )
    private val combatCounter = floatArrayOf(
        0f, 0f, 0f, 0f,  0f, 0f, 0f, 0f,  0f, 0f, 0f, 0f,  0f, 0f, 0f, 0f,
        587.33f, 0f, 523.25f, 0f,  440.00f, 0f, 523.25f, 0f,  698.46f, 0f, 587.33f, 0f,  523.25f, 0f, 440.00f, 0f,
        880.00f, 880.00f, 783.99f, 698.46f,  659.25f, 587.33f, 523.25f, 587.33f,
        783.99f, 698.46f, 659.25f, 587.33f,  880.00f, 1046.50f, 1174.66f, 880.00f,
        783.99f, 698.46f, 587.33f, 523.25f,  587.33f, 698.46f, 880.00f, 783.99f,
        698.46f, 587.33f, 523.25f, 440.00f,  523.25f, 587.33f, 440.00f, 587.33f
    )

    private val bossMotif = floatArrayOf(
        // A
        293.66f, 349.23f, 440.00f, 587.33f,  523.25f, 587.33f, 698.46f, 587.33f,
        659.25f, 587.33f, 523.25f, 440.00f,  349.23f, 440.00f, 587.33f, 880.00f,
        // A'
        880.00f, 783.99f, 698.46f, 587.33f,  659.25f, 587.33f, 523.25f, 440.00f,
        392.00f, 440.00f, 523.25f, 587.33f,  698.46f, 587.33f, 440.00f, 349.23f,
        // B
        587.33f, 698.46f, 880.00f, 1046.50f, 880.00f, 783.99f, 698.46f, 659.25f,
        698.46f, 880.00f, 1046.50f, 1174.66f, 1046.50f, 880.00f, 783.99f, 698.46f,
        // C
        659.25f, 698.46f, 880.00f, 783.99f,  698.46f, 659.25f, 587.33f, 523.25f,
        440.00f, 523.25f, 587.33f, 698.46f,  880.00f, 698.46f, 587.33f, 440.00f
    )
    private val bossCounter = floatArrayOf(
        440.00f, 0f, 523.25f, 0f,  698.46f, 0f, 587.33f, 0f,  523.25f, 0f, 440.00f, 0f,  587.33f, 0f, 698.46f, 0f,
        587.33f, 523.25f, 440.00f, 392.00f,  440.00f, 523.25f, 587.33f, 698.46f,
        880.00f, 783.99f, 698.46f, 659.25f,  587.33f, 523.25f, 440.00f, 523.25f,
        1174.66f, 1046.50f, 880.00f, 783.99f,  1046.50f, 880.00f, 783.99f, 698.46f,
        880.00f, 1046.50f, 1174.66f, 1318.51f, 1174.66f, 1046.50f, 880.00f, 783.99f,
        783.99f, 698.46f, 659.25f, 587.33f,  523.25f, 587.33f, 698.46f, 783.99f,
        880.00f, 783.99f, 698.46f, 587.33f,  523.25f, 440.00f, 587.33f, 440.00f
    )

    private val titleBass = floatArrayOf(
        73.42f, 87.31f, 98.00f, 110.00f,  87.31f, 98.00f, 110.00f, 73.42f,
        98.00f, 110.00f, 87.31f, 98.00f,  110.00f, 98.00f, 87.31f, 73.42f
    )
    private val exploreBass = floatArrayOf(
        98.00f, 110.00f, 130.81f, 98.00f,  110.00f, 98.00f, 87.31f, 98.00f,
        130.81f, 110.00f, 98.00f, 110.00f,  87.31f, 98.00f, 110.00f, 98.00f
    )
    private val combatBass = floatArrayOf(
        73.42f, 73.42f, 87.31f, 98.00f,  73.42f, 87.31f, 98.00f, 73.42f,
        98.00f, 87.31f, 110.00f, 98.00f,  87.31f, 98.00f, 110.00f, 73.42f
    )
    private val bossBass = floatArrayOf(
        73.42f, 65.41f, 82.41f, 73.42f,  87.31f, 82.41f, 98.00f, 73.42f,
        98.00f, 110.00f, 87.31f, 82.41f,  110.00f, 98.00f, 87.31f, 73.42f
    )

    private fun synthBgmSample(
        mood: BgmMood,
        style: AudioStyle,
        frame: Long,
        deck: BgmDeckState,
        tension: Float
    ): Pair<Float, Float> {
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
        val counterArr = when (mood) {
            BgmMood.TITLE_PEACE -> titleCounter
            BgmMood.EXPLORE -> exploreCounter
            BgmMood.COMBAT -> combatCounter
            BgmMood.BOSS_EPIC -> bossCounter
        }
        val bassArr = when (mood) {
            BgmMood.TITLE_PEACE -> titleBass
            BgmMood.EXPLORE -> exploreBass
            BgmMood.COMBAT -> combatBass
            BgmMood.BOSS_EPIC -> bossBass
        }

        val step64 = beatIndex % 64
        val bassF = bassArr[(step64 / 4) % bassArr.size].toDouble()
        val noteF = motif[step64].toDouble()
        val counterF = counterArr[step64].toDouble()

        // Step continuous oscillators cleanly inside this deck (zero crossfade pitch bugs!)
        deck.padPhase1 = (deck.padPhase1 + TWO_PI * bassF / SAMPLE_RATE) % TWO_PI
        deck.padPhase2 = (deck.padPhase2 + TWO_PI * (bassF * 1.5) / SAMPLE_RATE) % TWO_PI
        deck.padPhase3 = (deck.padPhase3 + TWO_PI * (bassF * 2.25) / SAMPLE_RATE) % TWO_PI
        deck.subPhase = (deck.subPhase + TWO_PI * (bassF * 2.0) / SAMPLE_RATE) % TWO_PI

        // Advance LFSR noise generator for drums / flute breath
        val nBit = ((deck.lfsr shr 0) xor (deck.lfsr shr 2) xor (deck.lfsr shr 3) xor (deck.lfsr shr 5)) and 1
        deck.lfsr = (deck.lfsr shr 1) or (nBit shl 15)
        val whiteNoise = if ((deck.lfsr and 1) == 1) 1.0 else -1.0
        val hpNoise = whiteNoise - deck.prevNoise * 0.86
        deck.prevNoise = whiteNoise
        deck.hpState += 0.35 * (hpNoise - deck.hpState)

        // Dynamic tension 16th-note ostinato accent (for Boss Enrage / Low HP) with anti-click fade
        var tensionPulse = 0.0
        if (tension > 0.05f && (mood == BgmMood.COMBAT || mood == BgmMood.BOSS_EPIC)) {
            val subStep = (beatPos * 4f).toInt().coerceIn(0, 3)
            val subPos = (beatPos * 4f) - subStep
            val subMult = if (subStep % 2 == 0) 2.0 else 3.0
            deck.arpPhase = (deck.arpPhase + TWO_PI * (bassF * subMult) / SAMPLE_RATE) % TWO_PI
            val subAtt = if (subPos < 0.06f) (subPos / 0.06f).toDouble() else 1.0
            val subRel = if (subPos > 0.88f) ((1f - subPos) / 0.12f).toDouble() else 1.0
            val subEnv = subAtt * exp(-subPos * 7.5) * subRel
            tensionPulse = sin(deck.arpPhase) * subEnv * 0.14 * tension.toDouble()
        }

        if (style == AudioStyle.RETRO_8BIT) {
            // Authentic 4-channel Chiptune: Triangle Bass + 25% Pulse 1 Lead + 50% Pulse 2 Harmony + LFSR Drum Kit
            val triVal = 1.0 - 4.0 * abs(((deck.padPhase1 / TWO_PI) % 1.0) - 0.5)
            val bassSig = triVal * 0.18

            deck.leadPhase = (deck.leadPhase + noteF / SAMPLE_RATE) % 1.0
            val p1 = if (deck.leadPhase < 0.25) 1.0 else -1.0
            val p1Env = (1.0 - exp(-tNote * 130.0)) * exp(-tNote * 5.0) * fadeOut
            val p1Sig = p1 * p1Env * 0.16

            var p2SigL = 0.0
            var p2SigR = 0.0
            if (counterF > 1f) {
                deck.flutePhase = (deck.flutePhase + counterF / SAMPLE_RATE) % 1.0
                val p2 = if (deck.flutePhase < 0.50) 1.0 else -1.0
                val p2Env = (1.0 - exp(-tNote * 45.0)) * exp(-tNote * 2.4) * fadeOut
                p2SigL = p2 * p2Env * 0.08
                p2SigR = p2 * p2Env * 0.105
            } else {
                deck.harmPhase = (deck.harmPhase + (noteF * 0.75) / SAMPLE_RATE) % 1.0
                val h = if (deck.harmPhase < 0.50) 1.0 else -1.0
                val hEnv = (1.0 - exp(-tNote * 90.0)) * exp(-tNote * 7.0) * fadeOut
                p2SigL = h * hEnv * 0.055
                p2SigR = h * hEnv * 0.038
            }

            var chipDrum = 0.0
            if (mood == BgmMood.COMBAT || mood == BgmMood.BOSS_EPIC) {
                val isKick = (step64 % 2 == 0) || (mood == BgmMood.BOSS_EPIC && step64 % 4 == 3)
                if (isKick && tNote < 0.12) {
                    // Analytical phase integral of 55 + 95*exp(-40*t) for true downward pitch sweep
                    val kickPhase = TWO_PI * (55.0 * tNote + (95.0 / 40.0) * (1.0 - exp(-40.0 * tNote)))
                    val kickTail = if (tNote > 0.10) ((0.12 - tNote) / 0.02) else 1.0
                    chipDrum += sin(kickPhase) * exp(-tNote * 26.0) * kickTail * 0.22
                }
                if (step64 % 4 == 2 && tNote < 0.09) {
                    val snrTail = if (tNote > 0.075) ((0.09 - tNote) / 0.015) else 1.0
                    chipDrum += deck.hpState * exp(-tNote * 32.0) * snrTail * 0.14
                }
                if (beatPos in 0.50f..0.62f) {
                    val hatTail = if (beatPos > 0.60f) ((0.62f - beatPos) / 0.02f).toDouble() else 1.0
                    chipDrum += deck.hpState * exp(-(beatPos - 0.50f) * 38.0) * hatTail * 0.07
                }
            } else if (mood == BgmMood.EXPLORE && step64 % 2 == 1 && tNote < 0.05) {
                chipDrum += deck.hpState * exp(-tNote * 48.0) * 0.04
            }

            val pan = if (step64 % 2 == 0) 0.18 else -0.18
            val outL = bassSig + p1Sig * (1.0 - pan) + p2SigL + chipDrum + tensionPulse
            val outR = bassSig + p1Sig * (1.0 + pan) + p2SigR + chipDrum + tensionPulse
            return outL.toFloat() to outR.toFloat()
        }

        // === XIANXIA_HYBRID / SYMPHONIC_CINEMATIC fallback: Multi-Voice Stereo Orchestration ===
        // 1. Warm Stereo Fifth + Ninth String Pad with pure frame-parameter LFO
        val breathLfo = 0.90 + 0.10 * sin(frame * 0.00018)
        val padL = (sin(deck.padPhase1) * 0.52 + sin(deck.padPhase2) * 0.28 + sin(deck.padPhase3) * 0.12) * 0.16 * breathLfo
        val padR = (sin(deck.padPhase1 + 0.38) * 0.52 + sin(deck.padPhase2 - 0.28) * 0.28 + sin(deck.padPhase3 + 0.22) * 0.12) * 0.16 * breathLfo

        // 2. Expressive Guzheng / Pipa Plucked Lead with subtle pitch vibrato
        deck.leadPhase = (deck.leadPhase + TWO_PI * noteF / SAMPLE_RATE) % TWO_PI
        val vib = sin(tNote * 34.0) * 0.005 * (1.0 - exp(-tNote * 8.0))
        val ang = deck.leadPhase + vib * 10.0
        val pluckEnv = (1.0 - exp(-tNote * 110.0)) * exp(-tNote * 3.9) * fadeOut
        val guzheng = (sin(ang) * 0.58 + sin(ang * 2.0) * 0.26 + sin(ang * 3.0) * 0.11 + sin(ang * 4.0) * 0.05) * pluckEnv * 0.24
        val leadPan = if (step64 % 2 == 0) 0.18 else -0.18
        val leadL = guzheng * (1.0 - leadPan)
        val leadR = guzheng * (1.0 + leadPan)

        // 3. Dizi / Bamboo Flute B-Section Counter-Melody (with airy breath overtone)
        var fluteL = 0.0
        var fluteR = 0.0
        if (counterF > 1f) {
            deck.flutePhase = (deck.flutePhase + TWO_PI * counterF / SAMPLE_RATE) % TWO_PI
            val fluteVib = sin(tNote * 31.0) * 0.012
            val fEnv = (1.0 - exp(-tNote * 18.0)) * exp(-tNote * 1.45) * fadeOut
            val fluteTone = (sin(deck.flutePhase + fluteVib * 6.0) * 0.74 + sin(deck.flutePhase * 2.0) * 0.18 + deck.hpState * 0.045) * fEnv * 0.15
            fluteL = fluteTone * 1.18
            fluteR = fluteTone * 0.82
        }

        // 4. Shimmering Pentatonic Chime / Guqin Harmonic on bar downbeats
        var chimeL = 0.0
        var chimeR = 0.0
        if (step64 % 4 == 0) {
            val chimeFreq = noteF * 2.0
            deck.harmPhase = (deck.harmPhase + TWO_PI * chimeFreq / SAMPLE_RATE) % TWO_PI
            val chimeEnv = (1.0 - exp(-tNote * 140.0)) * exp(-tNote * 5.2) * fadeOut
            val chimeSig = (sin(deck.harmPhase) * 0.7 + sin(deck.harmPhase * 2.5) * 0.25) * chimeEnv * 0.095
            chimeL = chimeSig * 0.78
            chimeR = chimeSig * 1.22
        }

        // 5. Layered Percussion (Woodblock in Explore; Taiko + Rim + 16th Hat + Gong in Combat/Boss)
        var drumL = 0.0
        var drumR = 0.0
        when (mood) {
            BgmMood.EXPLORE -> {
                if (step64 % 2 == 1 && tNote < 0.045) {
                    val wood = sin(TWO_PI * 740.0 * tNote) * exp(-tNote * 62.0) * 0.07
                    drumL += wood * 0.85
                    drumR += wood * 1.15
                }
            }
            BgmMood.COMBAT, BgmMood.BOSS_EPIC -> {
                val isKickBeat = (step64 % 2 == 0) || (mood == BgmMood.BOSS_EPIC && step64 % 4 == 3)
                if (isKickBeat && tNote < 0.18) {
                    val kickEnv = exp(-tNote * 22.0) * (if (tNote > 0.16) ((0.18 - tNote) / 0.02) else 1.0)
                    val kickPhase = TWO_PI * (50.0 * tNote + (82.0 / 36.0) * (1.0 - exp(-36.0 * tNote)))
                    val k = sin(kickPhase) * kickEnv * (if (mood == BgmMood.BOSS_EPIC) 0.28 else 0.20)
                    drumL += k
                    drumR += k
                }
                // Crisp rim/snare on backbeats
                if (step64 % 4 == 2 && tNote < 0.10) {
                    val rimTail = if (tNote > 0.085) ((0.10 - tNote) / 0.015) else 1.0
                    val rim = (deck.hpState * 0.65 + sin(TWO_PI * 210.0 * tNote) * 0.35) * exp(-tNote * 34.0) * rimTail * 0.12
                    drumL += rim * 1.12
                    drumR += rim * 0.88
                }
                // Subtle 8th-note metallic hi-hat texture
                if (beatPos in 0.50f..0.64f) {
                    val ht = (beatPos - 0.50f) * beatDurSec.toDouble()
                    val hatTail = if (beatPos > 0.61f) ((0.64f - beatPos) / 0.03f).toDouble() else 1.0
                    val hat = deck.hpState * exp(-ht * 55.0) * hatTail * (if (mood == BgmMood.BOSS_EPIC) 0.065 else 0.042)
                    drumL += hat * 0.80
                    drumR += hat * 1.20
                }
                // Ceremonial gong shimmer at start of B-section (step 32) with smooth 30ms fade-out
                if (mood == BgmMood.BOSS_EPIC && step64 == 32 && tNote < 0.22) {
                    val gongAtt = (1.0 - exp(-tNote * 180.0))
                    val gongTail = if (tNote > 0.18) ((0.22 - tNote) / 0.04) else 1.0
                    val gong = (sin(TWO_PI * 146.83 * tNote) * 0.5 + sin(TWO_PI * 214.0 * tNote) * 0.3 + deck.hpState * 0.2) *
                        gongAtt * exp(-tNote * 6.5) * gongTail * 0.14
                    drumL += gong
                    drumR += gong
                }
            }
            else -> {}
        }

        val outL = (padL + leadL + fluteL + chimeL + drumL + tensionPulse).toFloat()
        val outR = (padR + leadR + fluteR + chimeR + drumR + tensionPulse).toFloat()
        return outL to outR
    }

    // =========================================================================
    // 5. SYNTHESIS ENGINES: POLYPHONIC VOICE + JSFXR 8-BIT + OPTIONAL RAW LAYER
    // =========================================================================

    internal enum class Wave {
        SINE,
        TRIANGLE,
        SQUARE,
        SAW,
        FM_BELL,
        LP_NOISE,
        BITCRUSH_NOISE,
        PLUCK_STRING,
        BREATH_FLUTE,
        BP_NOISE,
        SOFT_SAT_SAW
    }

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
        val cutoff: Float = 0.25f,
        val pan: Float = 0f,
        val decayRate: Float = 3.4f,
        val expSweep: Boolean = false,
        val vibratoHz: Float = 0f,
        val vibratoDepth: Float = 0f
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

    private fun getOrCreateSoundPool(): SoundPool {
        return soundPool ?: synchronized(this) {
            soundPool ?: SoundPool.Builder()
                .setMaxStreams(10)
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
    }

    private fun tryPlayRawAsset(cueKey: String): Boolean {
        if (audioStyle != AudioStyle.SYMPHONIC_CINEMATIC) return false
        val ctx = context ?: return false
        if (isMuted || isBackgrounded) return true

        // 1. Check assets/audio/sfx/<cueKey>[_01..03].ogg multi-variant bank
        val variants = assetSfxCache.getOrPut(cueKey) {
            val all = runCatching { ctx.assets.list("audio/sfx").orEmpty() }.getOrDefault(emptyArray())
            val matched = all.filter { fname ->
                val lower = fname.lowercase()
                lower.endsWith(".ogg") && (lower == "sfx_$cueKey.ogg" || lower == "$cueKey.ogg" ||
                    lower.startsWith("sfx_${cueKey}_") || lower.startsWith("${cueKey}_"))
            }.map { "audio/sfx/$it" }
            matched
        }
        if (variants.isNotEmpty()) {
            val chosenPath = variants[Random.nextInt(variants.size)]
            val sp = getOrCreateSoundPool()
            val soundId = soundPoolIds.getOrPut(chosenPath) {
                runCatching {
                    ctx.assets.openFd(chosenPath).use { afd -> sp.load(afd, 1) }
                }.getOrDefault(0)
            }
            if (soundId > 0 && soundId in loadedSoundIds) {
                val rate = 0.95f + Random.nextFloat() * 0.10f
                val vol = (sfxVolume * EXTERNAL_SFX_BUS_TRIM * (if (focusDucked) 0.50f else 1f)).coerceIn(0f, 1f)
                sp.play(soundId, vol, vol, 1, 0, rate)
                return true
            }
        }

        // 2. Check optional res/raw/sfx_<cueKey>
        val resId = rawResCache.getOrPut(cueKey) {
            runCatching { ctx.resources.getIdentifier("sfx_$cueKey", "raw", ctx.packageName) }.getOrDefault(0)
        }
        if (resId == 0) return false

        val sp = getOrCreateSoundPool()
        val soundId = soundPoolIds.getOrPut(cueKey) { sp.load(ctx, resId, 1) }
        if (soundId !in loadedSoundIds) return false
        val rate = 0.95f + Random.nextFloat() * 0.10f
        val vol = (sfxVolume * EXTERNAL_SFX_BUS_TRIM * (if (focusDucked) 0.50f else 1f)).coerceIn(0f, 1f)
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
        if (duckBgm) {
            pendingDuckTarget = minOf(pendingDuckTarget, 0.55f)
            triggerExternalDuck()
        }
        synchronized(voicesLock) {
            while (activeVoices.size >= MAX_CONCURRENT_SFX) {
                activeVoices.removeAt(0)
            }
            activeVoices.add(PlayingSfx(stereoPcm, gain))
        }
        ensureMixerRunning()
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
                Wave.SAW, Wave.SOFT_SAT_SAW -> (((phase % 1.0) * 2.0) - 1.0).toFloat() * 0.9f
                Wave.TRIANGLE -> 1f - 4f * abs((phase % 1.0).toFloat() - 0.5f)
                Wave.BITCRUSH_NOISE, Wave.LP_NOISE, Wave.BP_NOISE -> {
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
        val tailSec = if (echoMix > 0.01f) 0.28f else 0.03f
        val totalFrames = ((durationSec + tailSec) * SAMPLE_RATE).toInt().coerceAtLeast(1024)
        val mixL = FloatArray(totalFrames)
        val mixR = FloatArray(totalFrames)

        for ((vIdx, v) in voices.withIndex()) {
            val startIdx = (v.startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
            val len = (v.durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
            val endIdx = (startIdx + len).coerceAtMost(totalFrames)
            if (startIdx >= endIdx) continue

            val attackSamples = (v.attack * SAMPLE_RATE).toInt().coerceAtLeast(1)
            var phase = 0.0
            var modPhase = 0.0
            var lpState = 0f
            var hpState = 0f
            var prevWhite = 0f
            var heldNoise = 0f
            var lfsr = (0xACE1 xor (v.startFreq.toInt() * 31)).coerceAtLeast(1)

            // Combine global pan + explicit voice pan + gentle polyphonic spread
            val vSpread = if (vIdx % 2 == 0) 0.09f else -0.09f
            val effectivePan = (pan + v.pan + vSpread).coerceIn(-0.92f, 0.92f)
            val vPanRad = ((effectivePan + 1f) * 0.25f) * PI
            val vGainL = (cos(vPanRad) * 1.28).toFloat()
            val vGainR = (sin(vPanRad) * 1.28).toFloat()

            val effectiveWave = if (style == AudioStyle.RETRO_8BIT &&
                (v.wave == Wave.FM_BELL || v.wave == Wave.PLUCK_STRING || v.wave == Wave.BREATH_FLUTE)
            ) {
                Wave.SQUARE
            } else {
                v.wave
            }

            val sFreq = v.startFreq.coerceAtLeast(24f)
            val eFreq = v.endFreq.coerceAtLeast(24f)
            val retroGainScale = if (style == AudioStyle.RETRO_8BIT && effectiveWave == Wave.SQUARE) 0.76f else 1f
            val releaseSamples = (0.006f * SAMPLE_RATE).toInt().coerceAtMost(len / 3).coerceAtLeast(1)

            for (idx in startIdx until endIdx) {
                val localI = idx - startIdx
                val t = localI.toFloat() / len
                val sweepF = if (v.expSweep) {
                    (sFreq * Math.pow((eFreq / sFreq).toDouble(), t.toDouble())).toFloat()
                } else {
                    sFreq + (eFreq - sFreq) * t
                }
                val vibMod = if (v.vibratoHz > 0f && v.vibratoDepth > 0f) {
                    1f + sin(TWO_PI * v.vibratoHz * (localI.toDouble() / SAMPLE_RATE)).toFloat() * v.vibratoDepth
                } else 1f
                val curFreq = sweepF * pitchScale * vibMod

                val attEnv = if (localI < attackSamples) localI.toFloat() / attackSamples else 1f
                val relRemain = (endIdx - idx)
                val relEnv = if (relRemain < releaseSamples) relRemain.toFloat() / releaseSamples else 1f
                val decEnv = exp((-t * v.decayRate).toDouble()).toFloat()
                val env = attEnv * decEnv * relEnv * (1f - (t * t * t * 0.22f))

                val dtPhase = curFreq.toDouble() / SAMPLE_RATE
                phase += dtPhase

                val dynCutoff = (v.cutoff * (curFreq / sFreq).coerceIn(0.22f, 2.8f)).coerceIn(0.03f, 0.92f)

                val raw = when (effectiveWave) {
                    Wave.SINE -> sin(TWO_PI * phase).toFloat()
                    Wave.TRIANGLE -> 1f - 4f * abs((phase % 1.0).toFloat() - 0.5f)
                    Wave.SQUARE -> if ((phase % 1.0) < 0.42) 0.88f else -0.88f
                    Wave.SAW -> (((phase % 1.0) * 2.0) - 1.0).toFloat() * 0.88f
                    Wave.SOFT_SAT_SAW -> {
                        val s = (((phase % 1.0) * 2.0) - 1.0) * 1.5
                        tanh(s).toFloat() * 0.86f
                    }
                    Wave.FM_BELL -> {
                        modPhase += dtPhase * v.fmRatio
                        val modIndex = v.fmDepth * (1f - t * 0.65f)
                        sin(TWO_PI * phase + modIndex * sin(TWO_PI * modPhase)).toFloat()
                    }
                    Wave.PLUCK_STRING -> {
                        val bright = (1f - t).coerceAtLeast(0f)
                        val h1 = sin(TWO_PI * phase).toFloat() * 0.62f
                        val h2 = sin(TWO_PI * phase * 2.0).toFloat() * 0.26f * (0.3f + 0.7f * bright)
                        val h3 = sin(TWO_PI * phase * 3.0).toFloat() * 0.14f * bright * bright
                        h1 + h2 + h3
                    }
                    Wave.BREATH_FLUTE -> {
                        val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                        lfsr = (lfsr shr 1) or (bit shl 15)
                        val white = if ((lfsr and 1) == 1) 1f else -1f
                        lpState += 0.25f * (white - lpState)
                        val pure = sin(TWO_PI * phase).toFloat() * 0.78f + sin(TWO_PI * phase * 2.0).toFloat() * 0.16f
                        pure + lpState * 0.14f
                    }
                    Wave.LP_NOISE -> {
                        val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                        lfsr = (lfsr shr 1) or (bit shl 15)
                        val white = if ((lfsr and 1) == 1) 1f else -1f
                        lpState += dynCutoff * (white - lpState)
                        lpState
                    }
                    Wave.BP_NOISE -> {
                        val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                        lfsr = (lfsr shr 1) or (bit shl 15)
                        val white = if ((lfsr and 1) == 1) 1f else -1f
                        val hp = white - prevWhite * 0.85f
                        prevWhite = white
                        hpState += dynCutoff * (hp - hpState)
                        hpState
                    }
                    Wave.BITCRUSH_NOISE -> {
                        val holdStep = (3 + (t * 8).toInt()).coerceAtLeast(2)
                        if (localI % holdStep == 0) {
                            val bit = ((lfsr shr 0) xor (lfsr shr 2) xor (lfsr shr 3) xor (lfsr shr 5)) and 1
                            lfsr = (lfsr shr 1) or (bit shl 15)
                            val white = if ((lfsr and 1) == 1) 1f else -1f
                            lpState += dynCutoff * (white - lpState)
                            heldNoise = round(lpState * 6f) / 6f
                        }
                        heldNoise
                    }
                }

                val sig = raw * v.volume * retroGainScale * env
                mixL[idx] += sig * vGainL
                mixR[idx] += sig * vGainR
            }
        }

        // 3-tap LP-damped spatial stereo room reverb (warm natural tail without harsh ringing)
        if (echoMix > 0.01f) {
            val tap1 = (0.047f * SAMPLE_RATE).toInt()
            val tap2 = (0.097f * SAMPLE_RATE).toInt()
            val tap3 = (0.167f * SAMPLE_RATE).toInt()
            var wetLpL = 0f
            var wetLpR = 0f
            for (i in tap1 until totalFrames) {
                var rawL = mixR[i - tap1] * (echoMix * 0.72f)
                var rawR = mixL[i - tap1] * (echoMix * 0.72f)
                if (i >= tap2) {
                    rawL += mixL[i - tap2] * (echoMix * 0.48f)
                    rawR += mixR[i - tap2] * (echoMix * 0.48f)
                }
                if (i >= tap3) {
                    rawL += mixR[i - tap3] * (echoMix * 0.28f)
                    rawR += mixL[i - tap3] * (echoMix * 0.28f)
                }
                wetLpL += 0.34f * (rawL - wetLpL)
                wetLpR += 0.34f * (rawR - wetLpR)
                mixL[i] += wetLpL
                mixR[i] += wetLpR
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
