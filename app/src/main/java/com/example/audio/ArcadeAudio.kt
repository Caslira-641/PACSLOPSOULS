package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.game.GameEvent
import com.example.game.GameSettings
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Low-latency real-time streaming PCM arcade audio mixer:
 * - Seamless 1980s dark-fantasy synth BGM (D minor, 118 BPM, gapless 64-step loop)
 * - Rhythmic polyphonic collectible sequencer (no audio restart / clicking!)
 * - Polyphonic retro SFX voice pool
 * - Independent Master / Music / SFX / Collectible volume controls with soft clipping
 */
class ArcadeAudio(context: Context) {
    private val sampleRate = 22050
    private val chunkSamples = 512

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    @Volatile var soundEnabled: Boolean = true
    @Volatile var hapticsEnabled: Boolean = true
    @Volatile var masterVolume: Float = 0.85f
    @Volatile var musicVolume: Float = 0.50f
    @Volatile var sfxVolume: Float = 0.85f
    @Volatile var collectibleVolume: Float = 0.75f
    @Volatile private var bgmShouldPlay: Boolean = false
    @Volatile private var powerModeActive: Boolean = false
    @Volatile private var released: Boolean = false

    private val lock = Any()
    private val collectibleVoices = ArrayList<ToneVoice>(8)
    private val sfxVoices = ArrayList<ToneVoice>(12)
    private val scheduledNotes = ArrayDeque<ScheduledNote>()

    // Collectible rhythmic sequencer state (audio-thread safe under lock)
    private var dotComboIndex = 0
    private var lastDotSample = -100_000L
    private var nextDotSlotSample = 0L
    private var totalSamplesRendered = 0L

    // Classic dark-fantasy D-minor melodic pickup pattern
    private val dotScaleHz = floatArrayOf(
        587.33f, // D5
        698.46f, // F5
        783.99f, // G5
        880.00f, // A5
        698.46f, // F5
        880.00f, // A5
        932.33f, // Bb5
        880.00f  // A5
    )

    // --- Dark Fantasy 1980s Synth BGM Sequencer (118 BPM, 16th-note steps, 64-step seamless loop) ---
    private val stepLengthSamples = (sampleRate * 60.0 / 118.0 / 4.0).toInt()
    private var bgmSampleInStep = 0
    private var bgmStep = 0
    private var bgmGainSmooth = 0f

    // Bass root frequencies per bar (Dm, Bb, Gm, A7)
    private val bassBarRoots = floatArrayOf(73.42f, 58.27f, 49.00f, 55.00f)
    // Eerie square-triangle arpeggio pattern per bar
    private val arpPatterns = arrayOf(
        floatArrayOf(293.66f, 0f, 349.23f, 0f, 440.00f, 0f, 349.23f, 0f, 293.66f, 0f, 440.00f, 0f, 523.25f, 0f, 440.00f, 0f), // Dm
        floatArrayOf(233.08f, 0f, 293.66f, 0f, 349.23f, 0f, 293.66f, 0f, 233.08f, 0f, 349.23f, 0f, 440.00f, 0f, 349.23f, 0f), // Bb
        floatArrayOf(196.00f, 0f, 233.08f, 0f, 293.66f, 0f, 233.08f, 0f, 196.00f, 0f, 293.66f, 0f, 392.00f, 0f, 293.66f, 0f), // Gm
        floatArrayOf(220.00f, 0f, 277.18f, 0f, 329.63f, 0f, 277.18f, 0f, 220.00f, 0f, 329.63f, 0f, 392.00f, 0f, 329.63f, 0f)  // A7
    )

    // BGM oscillator states
    private var bassPhase = 0.0
    private var bassSubPhase = 0.0
    private var bassEnv = 0f
    private var bassFreq = 73.42f

    private var arpPhase = 0.0
    private var arpEnv = 0f
    private var arpFreq = 293.66f

    private var kickPhase = 0.0
    private var kickEnv = 0f
    private var hatEnv = 0f
    private var snareEnv = 0f

    private val random = Random(1984)
    private var audioThread: Thread? = null

    private data class ToneVoice(
        val startHz: Float,
        val endHz: Float,
        val totalSamples: Int,
        val attackSamples: Int,
        val volume: Float,
        val wave: WaveType,
        var elapsed: Int = 0,
        var phase: Double = 0.0
    )

    private data class ScheduledNote(
        val triggerSample: Long,
        val isCollectible: Boolean,
        val startHz: Float,
        val endHz: Float,
        val durationMs: Int,
        val volume: Float,
        val wave: WaveType
    )

    private enum class WaveType {
        SINE,
        TRIANGLE,
        SQUARE_SOFT,
        BELL
    }

    init {
        startMixerThread()
    }

    fun applySettings(settings: GameSettings) {
        soundEnabled = settings.soundEnabled
        hapticsEnabled = settings.hapticsEnabled
        masterVolume = settings.masterVolume.coerceIn(0f, 1f)
        musicVolume = settings.musicVolume.coerceIn(0f, 1f)
        sfxVolume = settings.sfxVolume.coerceIn(0f, 1f)
        collectibleVolume = settings.collectibleVolume.coerceIn(0f, 1f)
    }

    fun setPowerMode(active: Boolean) {
        powerModeActive = active
    }

    fun setMusicActive(active: Boolean) {
        bgmShouldPlay = active
        if (!active) {
            synchronized(lock) {
                scheduledNotes.removeAll { it.isCollectible }
            }
        }
    }

    fun stopCollectiblesAndPause() {
        bgmShouldPlay = false
        synchronized(lock) {
            scheduledNotes.removeAll { it.isCollectible }
            collectibleVoices.clear()
        }
    }

    fun onEvent(event: GameEvent) {
        if (soundEnabled && masterVolume > 0.001f) {
            when (event) {
                GameEvent.DOT_COLLECTED -> enqueueDotPickup()
                GameEvent.EMBER_COLLECTED -> enqueueEmberPickup()
                GameEvent.DODGE -> addSfx(290f, 115f, 105, 0.24f, WaveType.TRIANGLE)
                GameEvent.PARRY_ATTEMPT -> addSfx(440f, 340f, 55, 0.18f, WaveType.SQUARE_SOFT)
                GameEvent.PARRY_SUCCESS -> enqueueSfxSequence(
                    listOf(Triple(659.25f, 659.25f, 55), Triple(987.77f, 1046.5f, 110)),
                    0.26f,
                    WaveType.BELL
                )
                GameEvent.PERFECT_PARRY -> enqueueSfxSequence(
                    listOf(
                        Triple(880f, 880f, 48),
                        Triple(1174.66f, 1174.66f, 60),
                        Triple(1567.98f, 1760f, 145)
                    ),
                    0.30f,
                    WaveType.BELL
                )
                GameEvent.PROJECTILE_REFLECTED -> enqueueSfxSequence(
                    listOf(Triple(740f, 920f, 42), Triple(1108f, 1320f, 95)),
                    0.25f,
                    WaveType.SQUARE_SOFT
                )
                GameEvent.ESTUS_DRINK -> enqueueSfxSequence(
                    listOf(
                        Triple(440f, 440f, 70),
                        Triple(554.37f, 554.37f, 70),
                        Triple(659.25f, 783.99f, 120)
                    ),
                    0.24f,
                    WaveType.BELL
                )
                GameEvent.ENEMY_TELEGRAPH -> addSfx(330f, 494f, 72, 0.17f, WaveType.SQUARE_SOFT)
                GameEvent.ENEMY_BANISHED -> enqueueSfxSequence(
                    listOf(
                        Triple(392f, 440f, 55),
                        Triple(587.33f, 659.25f, 65),
                        Triple(880f, 987.77f, 125)
                    ),
                    0.28f,
                    WaveType.BELL
                )
                GameEvent.PLAYER_HIT -> {
                    addSfx(190f, 68f, 175, 0.36f, WaveType.SQUARE_SOFT)
                    addSfx(110f, 52f, 150, 0.25f, WaveType.TRIANGLE)
                }
                GameEvent.STAGE_CLEAR -> enqueueSfxSequence(
                    listOf(
                        Triple(523.25f, 523.25f, 90),
                        Triple(659.25f, 659.25f, 90),
                        Triple(783.99f, 783.99f, 95),
                        Triple(1046.50f, 1046.50f, 240)
                    ),
                    0.28f,
                    WaveType.BELL
                )
                GameEvent.PLAYER_DEAD -> enqueueSfxSequence(
                    listOf(
                        Triple(293.66f, 277.18f, 150),
                        Triple(261.63f, 246.94f, 150),
                        Triple(220.00f, 196.00f, 190),
                        Triple(146.83f, 123.47f, 340)
                    ),
                    0.30f,
                    WaveType.TRIANGLE
                )
                GameEvent.LEVEL_RETRY -> enqueueSfxSequence(
                    listOf(
                        Triple(293.66f, 293.66f, 65),
                        Triple(392.00f, 440.00f, 110)
                    ),
                    0.24f,
                    WaveType.BELL
                )
            }
        }

        if (hapticsEnabled) {
            when (event) {
                GameEvent.DODGE -> pulse(16L, 80)
                GameEvent.PARRY_SUCCESS, GameEvent.PROJECTILE_REFLECTED -> pulse(32L, 160)
                GameEvent.PERFECT_PARRY -> pulse(50L, 255)
                GameEvent.PLAYER_HIT -> pulse(75L, 255)
                GameEvent.PLAYER_DEAD -> pulse(140L, 255)
                GameEvent.ENEMY_BANISHED -> pulse(28L, 140)
                GameEvent.STAGE_CLEAR -> pulse(60L, 200)
                else -> Unit
            }
        }
    }

    fun release() {
        released = true
        bgmShouldPlay = false
        try {
            audioThread?.interrupt()
        } catch (_: Exception) {
        }
    }

    // --- Rhythmic Collectible Sequencer ---

    private fun enqueueDotPickup() {
        if (collectibleVolume <= 0.001f) return
        synchronized(lock) {
            val now = totalSamplesRendered
            // Reset melodic phrase after a quiet corridor pause (> 1.4s)
            if (now - lastDotSample > (sampleRate * 1.4f).toLong()) {
                dotComboIndex = 0
                nextDotSlotSample = now
            }

            // Cap queued rhythmic steps to keep pickups tight & responsive
            val queuedDots = scheduledNotes.count { it.isCollectible }
            if (queuedDots >= 3) return

            val minStepGap = (sampleRate * 0.095f).toLong() // ~95ms rhythmic flow
            val triggerAt = maxOf(now, nextDotSlotSample)
            val freq = dotScaleHz[dotComboIndex % dotScaleHz.size]
            val slideUp = freq * 1.06f

            dotComboIndex = (dotComboIndex + 1) % dotScaleHz.size
            lastDotSample = triggerAt
            nextDotSlotSample = triggerAt + minStepGap

            scheduledNotes.addLast(
                ScheduledNote(
                    triggerSample = triggerAt,
                    isCollectible = true,
                    startHz = freq,
                    endHz = slideUp,
                    durationMs = 115,
                    volume = 0.23f,
                    wave = WaveType.BELL
                )
            )
        }
    }

    private fun enqueueEmberPickup() {
        if (collectibleVolume <= 0.001f) return
        synchronized(lock) {
            val now = totalSamplesRendered
            val chord = listOf(293.66f, 440.00f, 587.33f, 880.00f)
            chord.forEachIndexed { idx, hz ->
                scheduledNotes.addLast(
                    ScheduledNote(
                        triggerSample = now + (idx * sampleRate * 0.032f).toLong(),
                        isCollectible = true,
                        startHz = hz,
                        endHz = hz * 1.03f,
                        durationMs = 260,
                        volume = 0.22f,
                        wave = WaveType.BELL
                    )
                )
            }
        }
    }

    private fun addSfx(
        startHz: Float,
        endHz: Float,
        durationMs: Int,
        volume: Float,
        wave: WaveType
    ) {
        if (sfxVolume <= 0.001f) return
        synchronized(lock) {
            if (sfxVoices.size >= 10) sfxVoices.removeAt(0)
            sfxVoices.add(createVoice(startHz, endHz, durationMs, volume, wave))
        }
    }

    private fun enqueueSfxSequence(
        notes: List<Triple<Float, Float, Int>>,
        volume: Float,
        wave: WaveType
    ) {
        if (sfxVolume <= 0.001f) return
        synchronized(lock) {
            var cursor = totalSamplesRendered
            for ((startHz, endHz, ms) in notes) {
                scheduledNotes.addLast(
                    ScheduledNote(
                        triggerSample = cursor,
                        isCollectible = false,
                        startHz = startHz,
                        endHz = endHz,
                        durationMs = ms,
                        volume = volume,
                        wave = wave
                    )
                )
                cursor += (sampleRate * ms / 1000.0).toLong()
            }
        }
    }

    private fun createVoice(
        startHz: Float,
        endHz: Float,
        durationMs: Int,
        volume: Float,
        wave: WaveType
    ): ToneVoice {
        val total = (sampleRate * durationMs / 1000f).toInt().coerceAtLeast(32)
        val attack = (sampleRate * 0.005f).toInt().coerceIn(8, total / 3)
        return ToneVoice(
            startHz = startHz,
            endHz = endHz,
            totalSamples = total,
            attackSamples = attack,
            volume = volume,
            wave = wave
        )
    }

    // --- Real-Time Mixing Thread ---

    private fun startMixerThread() {
        val thread = Thread({
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            } catch (_: Exception) {
            }

            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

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
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf, chunkSamples * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()
                val outBuffer = ShortArray(chunkSamples)

                while (!released) {
                    renderChunk(outBuffer)
                    track.write(outBuffer, 0, outBuffer.size)
                }
            } catch (_: InterruptedException) {
            } catch (_: Exception) {
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
            }
        }, "PacSoulsAudioMixer").apply { isDaemon = true }

        audioThread = thread
        thread.start()
    }

    private fun renderChunk(out: ShortArray) {
        val master = if (soundEnabled) masterVolume else 0f
        val bgmVol = musicVolume * 0.42f // tasteful atmospheric bed
        val sfxVol = sfxVolume
        val dotVol = collectibleVolume
        val targetBgmGain = if (bgmShouldPlay && soundEnabled && master > 0.001f && musicVolume > 0.001f) 1f else 0f

        for (i in out.indices) {
            // Smooth gain ramp avoids clicks when pausing/resuming BGM
            val gainStep = 0.0028f
            bgmGainSmooth = when {
                bgmGainSmooth < targetBgmGain -> (bgmGainSmooth + gainStep).coerceAtMost(targetBgmGain)
                bgmGainSmooth > targetBgmGain -> (bgmGainSmooth - gainStep).coerceAtLeast(targetBgmGain)
                else -> bgmGainSmooth
            }

            var bgmSample = 0f
            if (bgmGainSmooth > 0.0005f) {
                bgmSample = renderBgmSample() * bgmVol * bgmGainSmooth
            }

            var dotSample = 0f
            var sfxSample = 0f

            synchronized(lock) {
                // Promote scheduled notes due on this exact sample
                val now = totalSamplesRendered
                val schedIt = scheduledNotes.iterator()
                while (schedIt.hasNext()) {
                    val n = schedIt.next()
                    if (n.triggerSample <= now) {
                        val voice = createVoice(n.startHz, n.endHz, n.durationMs, n.volume, n.wave)
                        if (n.isCollectible) {
                            if (collectibleVoices.size >= 6) collectibleVoices.removeAt(0)
                            collectibleVoices.add(voice)
                        } else {
                            if (sfxVoices.size >= 10) sfxVoices.removeAt(0)
                            sfxVoices.add(voice)
                        }
                        schedIt.remove()
                    }
                }

                // Mix collectible voices (smooth overlapping tails — never cut off!)
                dotSample = mixVoiceList(collectibleVoices) * dotVol
                // Mix SFX voices
                sfxSample = mixVoiceList(sfxVoices) * sfxVol

                totalSamplesRendered++
            }

            val mixed = (bgmSample + dotSample + sfxSample) * master
            // Gentle tanh soft limiter guarantees zero harsh clipping
            val limited = tanh(mixed.toDouble() * 1.15).toFloat()
            out[i] = (limited * Short.MAX_VALUE * 0.90f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun mixVoiceList(voices: ArrayList<ToneVoice>): Float {
        var sum = 0f
        var idx = voices.size - 1
        while (idx >= 0) {
            val v = voices[idx]
            val t = v.elapsed.toFloat() / v.totalSamples
            if (t >= 1f) {
                voices.removeAt(idx)
                idx--
                continue
            }
            val freq = v.startHz + (v.endHz - v.startHz) * t
            v.phase += (2.0 * PI * freq / sampleRate)
            if (v.phase > 2.0 * PI * 1000.0) v.phase -= 2.0 * PI * 1000.0

            val attackEnv = if (v.elapsed < v.attackSamples) {
                v.elapsed.toFloat() / v.attackSamples
            } else 1f
            val decayEnv = exp(-t * 3.1).toFloat()
            val env = attackEnv * decayEnv

            val wave = when (v.wave) {
                WaveType.SINE -> sin(v.phase).toFloat()
                WaveType.TRIANGLE -> {
                    val norm = ((v.phase / (2.0 * PI)) % 1.0).toFloat()
                    if (norm < 0.5f) -1f + 4f * norm else 3f - 4f * norm
                }
                WaveType.SQUARE_SOFT -> {
                    // Band-softened square (fundamental + gentle 3rd harmonic) for warm 80s arcade tone
                    (sin(v.phase) + 0.28 * sin(v.phase * 3.0) + 0.12 * sin(v.phase * 5.0)).toFloat() * 0.78f
                }
                WaveType.BELL -> {
                    // Warm crystal-arcade chime: sine + soft octave + subtle triangle shimmer
                    (0.72 * sin(v.phase) + 0.20 * sin(v.phase * 2.0) + 0.08 * sin(v.phase * 3.0)).toFloat()
                }
            }

            sum += wave * env * v.volume
            v.elapsed++
            idx--
        }
        return sum
    }

    private fun renderBgmSample(): Float {
        // Trigger events cleanly at step boundaries (64-step seamless 4-bar loop)
        if (bgmSampleInStep == 0) {
            val bar = (bgmStep / 16) % 4
            val stepInBar = bgmStep % 16

            // Pulsing eighth-note dark synth bassline with octave step on off-beats
            if (stepInBar % 2 == 0) {
                val root = bassBarRoots[bar]
                bassFreq = if (stepInBar == 6 || stepInBar == 14) root * 1.5f
                else if (stepInBar % 4 == 2) root * 2f
                else root
                bassEnv = 0.9f
            }

            // Mysterious gothic synth arpeggio (shifts brighter & double-time during Power Pellet!)
            val arpNote = arpPatterns[bar][stepInBar]
            if (arpNote > 0f) {
                arpFreq = if (powerModeActive) arpNote * 1.25f else arpNote
                arpEnv = if (powerModeActive) 0.65f else 0.52f
            }

            // Subtle retro electronic drum kit
            if (stepInBar == 0 || stepInBar == 8 || stepInBar == 10) {
                kickEnv = 1.0f
                kickPhase = 0.0
            }
            if (stepInBar == 4 || stepInBar == 12) {
                snareEnv = 0.65f
            }
            if (stepInBar % 2 == 0 || stepInBar == 15) {
                hatEnv = if (stepInBar % 4 == 2) 0.34f else 0.16f
            }
        }

        // Advance step counter
        bgmSampleInStep++
        if (bgmSampleInStep >= stepLengthSamples) {
            bgmSampleInStep = 0
            bgmStep = (bgmStep + 1) % 64
        }

        // Synthesize bass (sub sine + soft saw-like harmonic)
        bassPhase += 2.0 * PI * bassFreq / sampleRate
        bassSubPhase += 2.0 * PI * (bassFreq * 0.5) / sampleRate
        val bassWave = (0.55 * sin(bassPhase) + 0.25 * sin(bassPhase * 2.0) + 0.20 * sin(bassSubPhase)).toFloat()
        val bassOut = bassWave * bassEnv * 0.42f
        bassEnv *= 0.99935f

        // Synthesize eerie dark-arcade arpeggio
        arpPhase += 2.0 * PI * arpFreq / sampleRate
        val arpWave = (0.68 * sin(arpPhase) + 0.22 * sin(arpPhase * 2.0) + 0.10 * sin(arpPhase * 3.0)).toFloat()
        val arpOut = arpWave * arpEnv * 0.22f
        arpEnv *= 0.99915f

        // Synthesize muted kick drum
        val kickHz = 44.0 + 95.0 * kickEnv * kickEnv
        kickPhase += 2.0 * PI * kickHz / sampleRate
        val kickOut = sin(kickPhase).toFloat() * kickEnv * 0.38f
        kickEnv *= 0.9985f

        // Synthesize soft hi-hat / snare noise bursts
        val noise = (random.nextFloat() * 2f - 1f)
        val hatOut = noise * hatEnv * 0.12f
        hatEnv *= 0.9960f

        val snareOut = noise * snareEnv * 0.18f
        snareEnv *= 0.9978f

        return bassOut + arpOut + kickOut + hatOut + snareOut
    }

    private fun pulse(durationMs: Long, amplitude: Int) {
        val v = vibrator ?: return
        try {
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }
}
