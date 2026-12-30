package com.github.musicyou.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A real-time PCM audio processor that runs inside ExoPlayer's audio pipeline.
 *
 * It provides:
 *  - a 10-band graphic equalizer (ISO centre frequencies, peaking biquads)
 *  - a low-shelf bass boost
 *  - a pre-amp stage
 *  - smooth equal-power-safe fades used for track crossfading
 *
 * All processing happens on ExoPlayer's audio thread. Settings are published from other threads
 * through volatile fields, so every value is read once per buffer and never mutated in place while
 * being used.
 */
@OptIn(UnstableApi::class)
class AudioEffectsProcessor : BaseAudioProcessor() {

    companion object {
        val BAND_FREQUENCIES_HZ = intArrayOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
        const val BAND_COUNT = 10
        const val MAX_BAND_GAIN_DB = 12f
        const val MAX_BASS_BOOST_DB = 12f
        const val MAX_PREAMP_DB = 6f

        private const val BAND_Q = 1.41
        private const val BASS_FREQUENCY_HZ = 120.0
        private const val BIQUAD_COEFFICIENTS = 5
        private const val BIQUAD_COUNT = BAND_COUNT + 1 // 10 bands + bass shelf

        private const val FADE_NONE = 0
        private const val FADE_IN = 1
        private const val FADE_OUT = 2
    }

    @Volatile
    private var sampleRate = 0

    @Volatile
    private var channelCount = 0

    @Volatile
    private var equalizerEnabled = false

    @Volatile
    private var bandGainsDb = FloatArray(BAND_COUNT)

    @Volatile
    private var bassBoostDb = 0f

    @Volatile
    private var preampDb = 0f

    @Volatile
    private var coefficients = FloatArray(BIQUAD_COUNT * BIQUAD_COEFFICIENTS)

    /** One delay-line pair per channel per biquad. Only touched on the audio thread. */
    private var channelStates = emptyArray<FloatArray>()

    @Volatile
    private var fadeMode = FADE_NONE

    @Volatile
    private var fadeTotalFrames = 0L

    private var fadeFramesProcessed = 0L

    fun configureEqualizer(
        enabled: Boolean,
        bandsDb: FloatArray,
        bassBoostDb: Float = 0f,
        preampDb: Float = 0f
    ) {
        this.equalizerEnabled = enabled
        this.bandGainsDb = if (bandsDb.size == BAND_COUNT) bandsDb.copyOf() else FloatArray(BAND_COUNT)
        this.bassBoostDb = bassBoostDb.coerceIn(0f, MAX_BASS_BOOST_DB)
        this.preampDb = preampDb.coerceIn(-MAX_PREAMP_DB, MAX_PREAMP_DB)
        recomputeCoefficients()
    }

    fun startFadeIn(durationMs: Long) = armFade(FADE_IN, durationMs)

    fun startFadeOut(durationMs: Long) = armFade(FADE_OUT, durationMs)

    fun cancelFade() {
        fadeMode = FADE_NONE
        fadeFramesProcessed = 0L
    }

    fun isFading(): Boolean = fadeMode != FADE_NONE

    private fun armFade(mode: Int, durationMs: Long) {
        val fs = sampleRate
        fadeTotalFrames = if (fs > 0 && durationMs > 0) {
            max(1L, fs.toLong() * durationMs / 1000L)
        } else {
            0L
        }
        fadeFramesProcessed = 0L
        fadeMode = if (fadeTotalFrames > 0L) mode else FADE_NONE
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        // Only linear 16-bit PCM is routed through the custom processor chain by Media3.
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioFormat.NOT_SET
        if (inputAudioFormat.channelCount <= 0) return AudioFormat.NOT_SET

        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        channelStates = Array(inputAudioFormat.channelCount) { FloatArray(BIQUAD_COUNT * 2) }
        fadeMode = FADE_NONE
        fadeFramesProcessed = 0L
        recomputeCoefficients()

        // Always stay active with the same format so toggling the equalizer at runtime works
        // immediately (a pass-through copy is performed while everything is disabled).
        return inputAudioFormat
    }

    @Deprecated("Deprecated in Java")
    override fun onFlush() {
        // Biquad delay lines persist across a flush: they only hold a few samples and clearing
        // them would introduce a click when the user seeks or the next track starts.
    }

    override fun onReset() {
        channelStates = emptyArray()
        fadeMode = FADE_NONE
        fadeFramesProcessed = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size <= 0) return

        val out = replaceOutputBuffer(size)
        val mode = fadeMode
        val enabled = equalizerEnabled
        val channels = channelCount
        val states = channelStates

        if ((!enabled && mode == FADE_NONE) || channels <= 0 || states.size < channels || size % (channels * 2) != 0) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        val inShorts = inputBuffer.order(ByteOrder.nativeOrder()).asShortBuffer()
        val outShorts = out.order(ByteOrder.nativeOrder()).asShortBuffer()
        val frames = inShorts.remaining() / channels
        val coeffs = coefficients
        val linearGain = 10f.pow(preampDb / 20f)
        val biquadCount = BIQUAD_COUNT

        for (frame in 0 until frames) {
            var fadeGain = 1f
            if (mode != FADE_NONE) {
                val progress = if (fadeTotalFrames <= 0L) {
                    1f
                } else {
                    (fadeFramesProcessed.toFloat() / fadeTotalFrames.toFloat()).coerceIn(0f, 1f)
                }
                // Smoothstep curve: zero slope at both ends, constant perceived power in between.
                val smoothed = progress * progress * (3f - 2f * progress)
                fadeGain = if (mode == FADE_IN) smoothed else 1f - smoothed
                fadeFramesProcessed++
            }

            val base = frame * channels
            for (channel in 0 until channels) {
                var sample = inShorts.get(base + channel).toFloat()

                if (enabled) {
                    val state = states[channel]
                    for (biquad in 0 until biquadCount) {
                        val c = biquad * BIQUAD_COEFFICIENTS
                        val x = sample
                        val y = coeffs[c] * x + state[biquad * 2]
                        state[biquad * 2] = coeffs[c + 1] * x - coeffs[c + 3] * y + state[biquad * 2 + 1]
                        state[biquad * 2 + 1] = coeffs[c + 2] * x - coeffs[c + 4] * y
                        sample = y
                    }
                    sample *= linearGain
                }

                if (mode != FADE_NONE) sample *= fadeGain

                outShorts.put(base + channel, sample.toPcm16())
            }
        }

        inputBuffer.position(inputBuffer.position() + size)
        out.position(0)
        out.limit(size)

        if (mode != FADE_NONE && fadeFramesProcessed >= fadeTotalFrames) {
            fadeMode = FADE_NONE
        }
    }

    private fun recomputeCoefficients() {
        val fs = sampleRate
        if (fs <= 0) return

        val result = FloatArray(BIQUAD_COUNT * BIQUAD_COEFFICIENTS)
        val gains = bandGainsDb

        for (band in 0 until BAND_COUNT) {
            writePeaking(
                destination = result,
                index = band,
                frequencyHz = BAND_FREQUENCIES_HZ[band].toDouble(),
                gainDb = gains[band].toDouble(),
                sampleRate = fs
            )
        }

        writeLowShelf(
            destination = result,
            index = BAND_COUNT,
            frequencyHz = BASS_FREQUENCY_HZ,
            gainDb = bassBoostDb.toDouble(),
            sampleRate = fs
        )

        coefficients = result
    }

    private fun writePeaking(
        destination: FloatArray,
        index: Int,
        frequencyHz: Double,
        gainDb: Double,
        sampleRate: Int
    ) {
        val frequency = min(frequencyHz, sampleRate * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * frequency / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * BAND_Q)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a

        writeNormalized(destination, index, b0, b1, b2, a0, a1, a2)
    }

    private fun writeLowShelf(
        destination: FloatArray,
        index: Int,
        frequencyHz: Double,
        gainDb: Double,
        sampleRate: Int
    ) {
        val frequency = min(frequencyHz, sampleRate * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * frequency / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt(2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1) - (a - 1) * cosW0 + twoSqrtAAlpha)
        val b1 = 2 * a * ((a - 1) - (a + 1) * cosW0)
        val b2 = a * ((a + 1) - (a - 1) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1) + (a - 1) * cosW0 + twoSqrtAAlpha
        val a1 = -2.0 * ((a - 1) + (a + 1) * cosW0)
        val a2 = (a + 1) + (a - 1) * cosW0 - twoSqrtAAlpha

        writeNormalized(destination, index, b0, b1, b2, a0, a1, a2)
    }

    private fun writeNormalized(
        destination: FloatArray,
        index: Int,
        b0: Double,
        b1: Double,
        b2: Double,
        a0: Double,
        a1: Double,
        a2: Double
    ) {
        val offset = index * BIQUAD_COEFFICIENTS
        destination[offset] = (b0 / a0).toFloat()
        destination[offset + 1] = (b1 / a0).toFloat()
        destination[offset + 2] = (b2 / a0).toFloat()
        destination[offset + 3] = (a1 / a0).toFloat()
        destination[offset + 4] = (a2 / a0).toFloat()
    }

    private fun Float.toPcm16(): Short = when {
        this >= Short.MAX_VALUE -> Short.MAX_VALUE
        this <= Short.MIN_VALUE -> Short.MIN_VALUE
        else -> roundToInt().toShort()
    }
}
