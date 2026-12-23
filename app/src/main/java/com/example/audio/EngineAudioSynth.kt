package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.domain.CamProfile
import com.example.domain.ExhaustType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Snapshot of live engine parameters fed to the procedural PCM audio engine.
 */
data class EngineAudioParams(
    val rpm: Int = 2000,
    val rpmLimiter: Int = 9200,
    val compressionRatio: Float = 9.5f,
    val exhaustType: ExhaustType = ExhaustType.STOCK,
    val camProfile: CamProfile = CamProfile.STOCK,
    val isValveFloating: Boolean = false,
    val isRunning: Boolean = true,
    val enabled: Boolean = false
)

/**
 * Procedural 4-stroke single-cylinder exhaust & combustion pulse audio synthesizer.
 *
 * Uses Android [AudioTrack] at 44.1 kHz PCM16 mono with:
 * - Smooth RPM gliding & fade-in/out gating (no clicks on pause, mute, or dyno sweep)
 * - Phase-continuous integer harmonics + smooth attack/tail combustion envelope
 * - 2-pole state-variable exhaust pipe resonator (no non-integer phase wrap discontinuities)
 * - Smoothed rev-limiter ignition cut, cam lope modulation & valve float misfire
 * - DC blocker and `tanh` soft-saturation to prevent digital clipping
 */
class EngineAudioSynth {
    private val sampleRate = 44100
    private val chunkSamples = 1024
    private val sessionMutex = Mutex()

    suspend fun run(paramsProvider: () -> EngineAudioParams) = withContext(Dispatchers.Default) {
        sessionMutex.withLock {
            if (!currentCoroutineContext().isActive || !paramsProvider().enabled) return@withLock

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@withLock
            val bufferSizeBytes = maxOf(minBuf * 2, chunkSamples * 6 * 2)

            val track = runCatching {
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
                    .setBufferSizeInBytes(bufferSizeBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@withLock

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track.release() }
                return@withLock
            }

            try {
                track.play()
                val pcm = ShortArray(chunkSamples)
                val rng = Random(42)

                var cyclePhase = 0.0 // 0..1 per 720° 4-stroke cycle (1 fire per 2 crank revs)
                var lopePhase = 0.0
                var smoothedRpm = paramsProvider().rpm.coerceIn(900, 15000).toDouble()
                var activeGain = 0.0 // smooth fade envelope for play/pause/mute
                var limiterPhase = 0.0
                var cutGain = 1.0
                var misfireHoldSamples = 0
                var targetCutGain = 1.0
                var cycleJitter = 1.0

                // State-variable filter (exhaust pipe body resonance)
                var svfLow = 0.0
                var svfBand = 0.0
                // Output one-pole low-pass + DC blocker
                var lpState = 0.0
                var dcPrevIn = 0.0
                var dcPrevOut = 0.0
                // Smoothed noise state (avoids harsh white-noise fizz)
                var pinkNoiseState = 0.0

                val dt = 1.0 / sampleRate
                val rpmGlide = 1.0 - exp(-dt / 0.045) // ~45ms pitch glide
                val gainFade = 1.0 - exp(-dt / 0.018) // ~18ms fade-in/out
                val cutFade = 1.0 - exp(-dt / 0.004)  // ~4ms limiter cut edge (punchy, click-free)
                val noiseLp = 1.0 - exp(-2.0 * PI * 1400.0 * dt)

                while (currentCoroutineContext().isActive && paramsProvider().enabled) {
                    val p = paramsProvider()
                    val targetRpm = p.rpm.coerceIn(900, 15000).toDouble()
                    val targetActiveGain = if (p.isRunning) 1.0 else 0.0

                    val voice = voiceFor(p.exhaustType)
                    val camLope = when (p.camProfile) {
                        CamProfile.STOCK -> 0.0
                        CamProfile.STREET -> 0.07
                        CamProfile.TOURING -> 0.14
                        CamProfile.RACE -> 0.25
                        CamProfile.DRAG -> 0.36
                    }
                    val compPunch = ((p.compressionRatio - 9.0) / 6.0).coerceIn(0.0, 1.0) * 0.35 + 0.85
                    val atLimiter = targetRpm >= p.rpmLimiter - 120

                    // Dynamic tone opens up subtly with RPM so redline sings cleanly
                    val rpmBrightNorm = ((smoothedRpm - 1500.0) / 9500.0).coerceIn(0.0, 1.0)
                    val cutoffHz = (voice.baseCutoffHz + rpmBrightNorm * voice.rpmCutoffBoostHz)
                        .coerceIn(220.0, 4200.0)
                    val lpAlpha = 1.0 - exp(-2.0 * PI * cutoffHz * dt)

                    // SVF pipe resonator coefficients (clamped for guaranteed numerical stability)
                    val resFreqHz = (voice.pipeFreqHz * (0.92 + rpmBrightNorm * 0.28)).coerceIn(55.0, 420.0)
                    val svfF = (2.0 * sin(PI * resFreqHz * dt)).coerceIn(0.01, 0.55)
                    val svfQ = voice.pipeDamping.coerceIn(0.28, 0.85)

                    for (i in pcm.indices) {
                        smoothedRpm += (targetRpm - smoothedRpm) * rpmGlide
                        activeGain += (targetActiveGain - activeGain) * gainFade

                        val lowRpmBlend = (1.0 - ((smoothedRpm - 1200.0) / 3400.0)).coerceIn(0.0, 1.0)
                        lopePhase += dt
                        if (lopePhase >= 1.0) lopePhase -= 1.0

                        val lopeMod = 1.0 + sin(lopePhase * 2.0 * PI * 3.4) * camLope * lowRpmBlend * 0.14
                        val firingHz = ((smoothedRpm / 60.0) / 2.0) * lopeMod * cycleJitter

                        val prevPhase = cyclePhase
                        cyclePhase += firingHz * dt
                        if (cyclePhase >= 1.0) {
                            cyclePhase -= 1.0
                            // Subtle organic cycle-to-cycle variation (stronger on wild cams at idle)
                            val jitterSpan = 0.015 + camLope * lowRpmBlend * 0.08
                            cycleJitter = (1.0 + (rng.nextDouble() - 0.5) * jitterSpan).coerceIn(0.90, 1.10)

                            if (p.isValveFloating && !atLimiter) {
                                // Occasional brief misfire dip during valve float
                                targetCutGain = if (rng.nextDouble() < 0.24) 0.28 else 1.0
                                misfireHoldSamples = (sampleRate * 0.016).toInt()
                            }
                        }

                        // Rhythmic rev-limiter ignition cut (~14 Hz bounce)
                        if (atLimiter) {
                            limiterPhase += 14.0 * dt
                            if (limiterPhase >= 1.0) limiterPhase -= 1.0
                            targetCutGain = if (limiterPhase > 0.60) 0.10 else 1.0
                        } else if (p.isValveFloating) {
                            if (misfireHoldSamples > 0) {
                                misfireHoldSamples--
                            } else {
                                targetCutGain = 1.0
                            }
                        } else {
                            targetCutGain = 1.0
                        }
                        cutGain += (targetCutGain - cutGain) * cutFade

                        // Smooth combustion pressure envelope: continuous at 0 and 1 (no clicks!)
                        val attack = (cyclePhase / 0.035).coerceIn(0.0, 1.0)
                        val smoothAttack = 0.5 - 0.5 * cos(attack * PI)
                        val tailTaper = (1.0 - cyclePhase).coerceIn(0.0, 1.0).pow(0.9)
                        val env = smoothAttack * exp(-cyclePhase * (4.4 - voice.brightness * 1.1)) * tailTaper

                        // Smooth filtered noise for exhaust gas flow & blowdown burst
                        val white = rng.nextDouble() * 2.0 - 1.0
                        pinkNoiseState += noiseLp * (white - pinkNoiseState)
                        val burstEnv = smoothAttack * exp(-cyclePhase * 11.0) * tailTaper
                        val intakeWindow = if (cyclePhase in 0.48..0.82) {
                            val u = (cyclePhase - 0.48) / 0.34
                            sin(u * PI).let { it * it }
                        } else 0.0

                        // Phase-continuous integer harmonics of the firing cycle
                        val twoPiP = cyclePhase * 2.0 * PI
                        val fundamental = sin(twoPiP) * 0.65
                        val secondHarm = sin(twoPiP * 2.0) * (0.24 + voice.barkMix * 0.24)
                        val thirdHarm = sin(twoPiP * 3.0) * (0.08 + voice.barkMix * 0.18)
                        val harmonicBody = (fundamental + secondHarm + thirdHarm) * env

                        // Feed smooth pulse + blowdown gas burst into SVF exhaust pipe resonator
                        val excitation = (env * 0.90 + pinkNoiseState * burstEnv * (0.35 + voice.barkMix * 0.55)) * cutGain
                        val svfHigh = excitation - svfLow - svfQ * svfBand
                        svfBand += svfF * svfHigh
                        svfLow += svfF * svfBand
                        // Guard against numerical blow-up in case of extreme params
                        if (!svfLow.isFinite() || !svfBand.isFinite()) {
                            svfLow = 0.0
                            svfBand = 0.0
                        }
                        val pipeResonance = (svfBand * 0.65 + svfLow * 0.40) * (0.35 + voice.barkMix * 0.65)

                        val intakeWhoosh = pinkNoiseState * intakeWindow * 0.08
                        val raw = (harmonicBody * compPunch * cutGain + pipeResonance + intakeWhoosh) * activeGain

                        // Muffler damping low-pass
                        lpState += lpAlpha * (raw - lpState)

                        // Gentle DC blocker (prevents low-end offset thump)
                        val dcOut = lpState - dcPrevIn + 0.995 * dcPrevOut
                        dcPrevIn = lpState
                        dcPrevOut = dcOut

                        // Soft saturation (tanh) for punchy, clip-free output on phone speakers
                        val saturated = tanh(dcOut * voice.drive) / tanh(voice.drive)
                        val sample = (saturated * voice.gain * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[i] = sample.toShort()

                        // Silence check avoids writing tiny denormals
                        if (prevPhase > cyclePhase && !p.isRunning && activeGain < 0.001) {
                            activeGain = 0.0
                        }
                    }

                    val written = track.write(pcm, 0, pcm.size)
                    if (written < 0) break
                }
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.stop()
                    track.release()
                }
            }
        }
    }

    private fun voiceFor(exhaustType: ExhaustType): ExhaustVoice = when (exhaustType) {
        ExhaustType.STOCK -> ExhaustVoice(
            gain = 0.34,
            brightness = 0.14,
            barkMix = 0.14,
            pipeFreqHz = 92.0,
            pipeDamping = 0.68,
            baseCutoffHz = 360.0,
            rpmCutoffBoostHz = 420.0,
            drive = 1.25
        )
        ExhaustType.MUFFLER_MOD -> ExhaustVoice(
            gain = 0.44,
            brightness = 0.30,
            barkMix = 0.34,
            pipeFreqHz = 122.0,
            pipeDamping = 0.56,
            baseCutoffHz = 560.0,
            rpmCutoffBoostHz = 820.0,
            drive = 1.50
        )
        ExhaustType.OPEN_RACE -> ExhaustVoice(
            gain = 0.52,
            brightness = 0.50,
            barkMix = 0.56,
            pipeFreqHz = 162.0,
            pipeDamping = 0.44,
            baseCutoffHz = 820.0,
            rpmCutoffBoostHz = 1480.0,
            drive = 1.85
        )
        ExhaustType.TITANIUM_FULL -> ExhaustVoice(
            gain = 0.56,
            brightness = 0.66,
            barkMix = 0.68,
            pipeFreqHz = 205.0,
            pipeDamping = 0.38,
            baseCutoffHz = 1040.0,
            rpmCutoffBoostHz = 1950.0,
            drive = 2.05
        )
    }

    private data class ExhaustVoice(
        val gain: Double,
        val brightness: Double,
        val barkMix: Double,
        val pipeFreqHz: Double,
        val pipeDamping: Double,
        val baseCutoffHz: Double,
        val rpmCutoffBoostHz: Double,
        val drive: Double
    )
}
