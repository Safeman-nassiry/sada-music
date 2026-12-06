package com.sadamusic.player.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Zero-allocation, pure pass-through ExoPlayer AudioProcessor.
 * Taps live decoded PCM frames straight from ExoPlayer's AudioSink without modifying
 * a single audio byte and without requiring RECORD_AUDIO permission.
 */
@OptIn(UnstableApi::class)
class AudioSpectrumProcessor(
    private val analyzer: AudioSpectrumAnalyzer
) : BaseAudioProcessor() {

    private var scratchMono = FloatArray(2048)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_24BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_32BIT
        if (!supported || inputAudioFormat.channelCount <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        analyzer.setSampleRate(inputAudioFormat.sampleRate)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val startPos = inputBuffer.position()
        val limit = inputBuffer.limit()

        // 1. Tap real PCM frames for spectrum analysis (read-only)
        tapPcmFrames(inputBuffer, startPos, remaining)

        // 2. Pass original bytes straight through unmodified
        inputBuffer.position(startPos)
        inputBuffer.limit(limit)
        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()
    }

    override fun onFlush() {
        analyzer.resetToSilence()
    }

    override fun onReset() {
        analyzer.resetToSilence()
    }

    private fun tapPcmFrames(buffer: ByteBuffer, startPos: Int, byteCount: Int) {
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val encoding = inputAudioFormat.encoding
        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
            else -> return
        }
        val frameSize = channels * bytesPerSample
        if (frameSize <= 0) return

        val totalFrames = byteCount / frameSize
        if (totalFrames <= 0) return

        // Only need up to the most recent FFT_SIZE * 2 frames in this chunk
        val framesToRead = totalFrames.coerceAtMost(scratchMono.size)
        val skipFrames = totalFrames - framesToRead
        var offset = startPos + skipFrames * frameSize
        val invChannels = 1f / channels.toFloat()

        for (f in 0 until framesToRead) {
            var mono = 0f
            for (c in 0 until channels) {
                val sample = when (encoding) {
                    C.ENCODING_PCM_16BIT -> {
                        val lo = buffer.get(offset).toInt() and 0xFF
                        val hi = buffer.get(offset + 1).toInt()
                        val s16 = (hi shl 8) or lo
                        s16 / 32768f
                    }
                    C.ENCODING_PCM_FLOAT -> {
                        buffer.getFloat(offset).coerceIn(-1f, 1f)
                    }
                    C.ENCODING_PCM_24BIT -> {
                        val b0 = buffer.get(offset).toInt() and 0xFF
                        val b1 = buffer.get(offset + 1).toInt() and 0xFF
                        val b2 = buffer.get(offset + 2).toInt()
                        val s24 = (b2 shl 16) or (b1 shl 8) or b0
                        s24 / 8388608f
                    }
                    C.ENCODING_PCM_32BIT -> {
                        buffer.getInt(offset) / 2147483648f
                    }
                    else -> 0f
                }
                mono += sample
                offset += bytesPerSample
            }
            scratchMono[f] = mono * invChannels
        }

        analyzer.pushMonoSamples(scratchMono, framesToRead)
    }
}
