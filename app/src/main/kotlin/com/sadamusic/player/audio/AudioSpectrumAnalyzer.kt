package com.sadamusic.player.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Immutable snapshot of real-time audio spectrum bands (all normalized 0f..1f).
 * Read lock-free by the 30 FPS OpenGL render thread with zero Compose recompositions.
 */
data class AudioBands(
    val rms: Float = 0f,
    val bass: Float = 0f,
    val mid: Float = 0f,
    val high: Float = 0f,
    val flux: Float = 0f,
    val isSilent: Boolean = true
) {
    companion object {
        val SILENT = AudioBands()
    }
}

/**
 * Pure Kotlin, zero-allocation real-time PCM FFT analyzer (N = 512, Radix-2 Cooley-Tukey + Hann window).
 * Extracts smooth, continuous loudness (RMS), Bass (20-250 Hz), Mid (250-2500 Hz),
 * High (2500-14000 Hz), and Spectral Flux directly from decoded audio samples.
 */
class AudioSpectrumAnalyzer {

    companion object {
        const val FFT_SIZE = 512
        const val SILENCE_RMS_THRESHOLD = 0.011f
        private const val STALE_AUDIO_MS = 220L
    }

    private val ringBuffer = FloatArray(FFT_SIZE)
    private var ringWritePos = 0
    private var sampleRateHz = 44100
    private var lastSampleTimeMs = 0L

    // Preallocated FFT scratch buffers (zero GC allocations per frame)
    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val real = FloatArray(FFT_SIZE)
    private val imag = FloatArray(FFT_SIZE)
    private val prevMagnitudes = FloatArray(FFT_SIZE / 2)

    private val lock = Any()

    // Smoothed envelope states
    private var smoothRms = 0f
    private var smoothBass = 0f
    private var smoothMid = 0f
    private var smoothHigh = 0f
    private var smoothFlux = 0f

    @Volatile
    private var isPlayingFlag = false

    @Volatile
    var latestBands: AudioBands = AudioBands.SILENT
        private set

    fun setSampleRate(rateHz: Int) {
        if (rateHz in 8000..192000) {
            sampleRateHz = rateHz
        }
    }

    fun setPlaying(playing: Boolean) {
        isPlayingFlag = playing
        if (!playing) {
            resetToSilence()
        }
    }

    fun resetToSilence() {
        synchronized(lock) {
            ringBuffer.fill(0f)
            prevMagnitudes.fill(0f)
            smoothRms = 0f
            smoothBass = 0f
            smoothMid = 0f
            smoothHigh = 0f
            smoothFlux = 0f
            latestBands = AudioBands.SILENT
        }
    }

    /**
     * Pushes a single mono sample in [-1f, 1f] from the ExoPlayer audio thread.
     * Must remain allocation-free and O(1).
     */
    fun pushMonoSample(sample: Float) {
        ringBuffer[ringWritePos] = sample
        ringWritePos = (ringWritePos + 1) and (FFT_SIZE - 1)
    }

    fun markSamplesUpdated(nowMs: Long = System.currentTimeMillis()) {
        lastSampleTimeMs = nowMs
    }

    /**
     * Bulk ingest helper (used both by AudioSpectrumProcessor and DSP unit tests).
     */
    fun pushMonoSamples(samples: FloatArray, count: Int = samples.size, nowMs: Long = System.currentTimeMillis()) {
        val n = min(count, samples.size)
        synchronized(lock) {
            var pos = ringWritePos
            for (i in 0 until n) {
                ringBuffer[pos] = samples[i]
                pos = (pos + 1) and (FFT_SIZE - 1)
            }
            ringWritePos = pos
            lastSampleTimeMs = nowMs
        }
    }

    /**
     * Called at render cadence (~30 FPS) to compute real-time smoothed bands from the latest PCM window.
     */
    fun sampleAndUpdate(nowMs: Long = System.currentTimeMillis()): AudioBands {
        val isStale = !isPlayingFlag || (nowMs - lastSampleTimeMs > STALE_AUDIO_MS)
        if (isStale) {
            return decayTowardsSilence()
        }

        val currentRate: Int
        synchronized(lock) {
            currentRate = sampleRateHz
            val start = ringWritePos
            for (i in 0 until FFT_SIZE) {
                val idx = (start + i) and (FFT_SIZE - 1)
                val s = ringBuffer[idx]
                real[i] = s
                imag[i] = 0f
            }
        }

        // 1. Compute raw time-domain RMS before windowing
        var sumSq = 0f
        for (i in 0 until FFT_SIZE) {
            val v = real[i]
            sumSq += v * v
        }
        val rawRms = sqrt(sumSq / FFT_SIZE)

        // Explicit silence gate: below threshold -> treat as true silence
        if (rawRms < SILENCE_RMS_THRESHOLD) {
            return decayTowardsSilence()
        }

        // 2. Apply Hann window & run in-place Radix-2 FFT
        for (i in 0 until FFT_SIZE) {
            real[i] *= hannWindow[i]
        }
        fftInPlace(real, imag)

        // 3. Aggregate frequency bins accurately using the live track's sampleRate
        val half = FFT_SIZE / 2
        val binHz = currentRate.toFloat() / FFT_SIZE.toFloat()
        val normScale = 2.0f / FFT_SIZE.toFloat()

        var bassEnergy = 0f
        var bassBins = 0
        var midEnergy = 0f
        var midBins = 0
        var highEnergy = 0f
        var highBins = 0
        var fluxSum = 0f

        for (bin in 1 until half) {
            val re = real[bin]
            val im = imag[bin]
            val mag = sqrt(re * re + im * im) * normScale
            val diff = mag - prevMagnitudes[bin]
            if (diff > 0f) fluxSum += diff
            prevMagnitudes[bin] = mag

            val freq = bin * binHz
            when {
                freq in 20f..250f -> {
                    bassEnergy += mag * mag
                    bassBins++
                }
                freq > 250f && freq <= 2500f -> {
                    midEnergy += mag * mag
                    midBins++
                }
                freq > 2500f && freq <= 14000f -> {
                    highEnergy += mag * mag
                    highBins++
                }
            }
        }

        // Perceptual logarithmic compression (natural musical dynamic range, never jumpy)
        val targetRms = compress((rawRms - SILENCE_RMS_THRESHOLD) * 3.2f)
        val bassRms = if (bassBins > 0) sqrt(bassEnergy / bassBins) else 0f
        val midRms = if (midBins > 0) sqrt(midEnergy / midBins) else 0f
        val highRms = if (highBins > 0) sqrt(highEnergy / highBins) else 0f

        val targetBass = compress(bassRms * 5.2f)
        val targetMid = compress(midRms * 7.8f)
        val targetHigh = compress(highRms * 13.5f)
        val targetFlux = compress(fluxSum * 2.8f)

        // Asymmetric smoothing: responsive attack, silky continuous decay
        smoothRms = smoothEnvelope(smoothRms, targetRms, attack = 0.42f, release = 0.16f)
        smoothBass = smoothEnvelope(smoothBass, targetBass, attack = 0.50f, release = 0.15f)
        smoothMid = smoothEnvelope(smoothMid, targetMid, attack = 0.36f, release = 0.14f)
        smoothHigh = smoothEnvelope(smoothHigh, targetHigh, attack = 0.58f, release = 0.22f)
        smoothFlux = smoothEnvelope(smoothFlux, targetFlux, attack = 0.48f, release = 0.18f)

        val bands = AudioBands(
            rms = smoothRms,
            bass = smoothBass,
            mid = smoothMid,
            high = smoothHigh,
            flux = smoothFlux,
            isSilent = false
        )
        latestBands = bands
        return bands
    }

    private fun decayTowardsSilence(): AudioBands {
        val decay = 0.72f
        smoothRms *= decay
        smoothBass *= decay
        smoothMid *= decay
        smoothHigh *= decay
        smoothFlux *= decay

        val dead = smoothRms < 0.004f && smoothBass < 0.004f && smoothMid < 0.004f && smoothHigh < 0.004f
        if (dead) {
            smoothRms = 0f
            smoothBass = 0f
            smoothMid = 0f
            smoothHigh = 0f
            smoothFlux = 0f
            latestBands = AudioBands.SILENT
            return AudioBands.SILENT
        }
        val bands = AudioBands(
            rms = smoothRms,
            bass = smoothBass,
            mid = smoothMid,
            high = smoothHigh,
            flux = smoothFlux,
            isSilent = false
        )
        latestBands = bands
        return bands
    }

    private fun compress(linear: Float): Float {
        if (linear <= 0f) return 0f
        // Smooth log curve mapping musical dynamics cleanly into [0, 1]
        val v = (ln(1.0 + linear * 4.5) / ln(5.5)).toFloat()
        return v.coerceIn(0f, 1f)
    }

    private fun smoothEnvelope(current: Float, target: Float, attack: Float, release: Float): Float {
        val alpha = if (target > current) attack else release
        return current + (target - current) * alpha
    }

    private fun fftInPlace(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val halfLen = len shr 1
            val ang = (-2.0 * PI / len)
            val wLenRe = cos(ang).toFloat()
            val wLenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                for (k in 0 until halfLen) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vIdx = i + k + halfLen
                    val vRe = re[vIdx] * wRe - im[vIdx] * wIm
                    val vIm = re[vIdx] * wIm + im[vIdx] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[vIdx] = uRe - vRe
                    im[vIdx] = uIm - vIm

                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }
}
