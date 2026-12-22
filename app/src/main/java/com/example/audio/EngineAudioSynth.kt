package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.domain.CamProfile
import com.example.domain.ExhaustType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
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
 * Uses Android [AudioTrack] streaming PCM16 mono on a background dispatcher.
 * Safely no-ops if audio hardware is unavailable.
 */
class EngineAudioSynth {
    private val sampleRate = 22050
    private val chunkSamples = 512

    suspend fun run(paramsProvider: () -> EngineAudioParams) = withContext(Dispatchers.Default) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkSamples * 4)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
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
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return@withContext

        try {
            track.play()
            val pcm = ShortArray(chunkSamples)
            var cyclePhase = 0.0 // 0..1 per 720° 4-stroke cycle (1 firing event per cycle)
            var lopePhase = 0.0
            var filterState = 0.0
            var popTimer = 0f
            var limiterPhase = 0f
            val rng = Random(42)

            while (paramsProvider().enabled) {
                val p = paramsProvider()
                if (!p.isRunning) {
                    pcm.fill(0)
                    track.write(pcm, 0, pcm.size)
                    continue
                }

                // Exhaust acoustic profile
                val (gain, brightness, barkMix, rumbleFreq) = when (p.exhaustType) {
                    ExhaustType.STOCK -> ExhaustVoice(0.28, 0.16, 0.08, 62.0)
                    ExhaustType.MUFFLER_MOD -> ExhaustVoice(0.38, 0.30, 0.24, 78.0)
                    ExhaustType.OPEN_RACE -> ExhaustVoice(0.46, 0.48, 0.45, 96.0)
                    ExhaustType.TITANIUM_FULL -> ExhaustVoice(0.50, 0.62, 0.56, 112.0)
                }

                // Cam lope factor: radical race/drag cams chop aggressively at lower RPM
                val camLope = when (p.camProfile) {
                    CamProfile.STOCK -> 0.0
                    CamProfile.STREET -> 0.08
                    CamProfile.TOURING -> 0.16
                    CamProfile.RACE -> 0.30
                    CamProfile.DRAG -> 0.42
                }
                val lowRpmBlend = (1.0 - ((p.rpm - 1200.0) / 3600.0)).coerceIn(0.0, 1.0)
                val compPunch = ((p.compressionRatio - 9.0) / 6.0).coerceIn(0.0, 1.0) * 0.45 + 0.85

                // Redline rev-limiter bounce cut
                val atLimiter = p.rpm >= p.rpmLimiter - 120

                for (i in pcm.indices) {
                    lopePhase += 1.0 / sampleRate
                    val lopeMod = 1.0 + sin(lopePhase * 2.0 * PI * 3.8) * camLope * lowRpmBlend * 0.22
                    val firingHz = ((p.rpm.coerceIn(900, 15000) / 60.0) / 2.0) * lopeMod // 1 fire per 2 crank revs
                    val prevPhase = cyclePhase
                    cyclePhase = (cyclePhase + firingHz / sampleRate) % 1.0

                    // Track limiter ignition cut cycle (~16 Hz rhythmic braap-braap cut)
                    var cutMult = 1.0
                    if (atLimiter) {
                        limiterPhase = (limiterPhase + 16.5f / sampleRate) % 1f
                        if (limiterPhase > 0.62f) cutMult = 0.08
                    } else if (p.isValveFloating) {
                        popTimer -= 1f / sampleRate
                        if (popTimer <= 0f) {
                            popTimer = 0.025f + rng.nextFloat() * 0.045f
                        }
                        if (rng.nextFloat() < 0.06f) cutMult = 0.35
                    }

                    // Smooth combustion thump envelope decaying quickly after each ignition pulse
                    val env = exp(-cyclePhase * (5.2 - brightness * 1.4))
                    val fundamental = sin(cyclePhase * 2.0 * PI) * 0.72
                    val secondHarm = sin(cyclePhase * 4.0 * PI) * (0.28 + barkMix * 0.34)
                    val exhaustBark = sin(cyclePhase * 2.0 * PI * (rumbleFreq / (firingHz.coerceAtLeast(10.0)))) * barkMix * 0.32
                    val intakeSuck = if (cyclePhase in 0.50..0.78) {
                        sin((cyclePhase - 0.50) / 0.28 * PI) * (rng.nextDouble() - 0.5) * 0.14
                    } else 0.0

                    // Crisp metallic exhaust pop crackle right at ignition spark edge
                    val crack = if (prevPhase > cyclePhase) (rng.nextDouble() - 0.5) * (0.35 + barkMix * 0.45) else 0.0
                    val noise = (rng.nextDouble() - 0.5) * (0.12 + brightness * 0.20) * env

                    val raw = ((fundamental + secondHarm + exhaustBark) * env * compPunch + noise + crack + intakeSuck) * cutMult
                    // One-pole low-pass tone shaping matching muffler damping vs open titanium pipe
                    val alpha = (0.14 + brightness * 0.58).coerceIn(0.10, 0.85)
                    filterState += alpha * (raw - filterState)

                    val sample = (filterState * gain * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    pcm[i] = sample.toShort()
                }

                track.write(pcm, 0, pcm.size)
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

    private data class ExhaustVoice(
        val gain: Double,
        val brightness: Double,
        val barkMix: Double,
        val rumbleFreq: Double
    )
}
