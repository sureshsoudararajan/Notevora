package com.notevora.notely.core.audio.recorder

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure PCM/WAV header and RMS amplitude utilities for 16 kHz mono 16-bit audio recordings.
 * Compatible directly with Whisper.cpp and standard Android/Media3 playback.
 */
object WavAudioCodec {

    const val SAMPLE_RATE_HZ = 16000
    const val CHANNELS = 1
    const val BITS_PER_SAMPLE = 16
    const val WAV_HEADER_BYTES = 44

    fun createWavHeader(pcmDataSizeBytes: Long, sampleRate: Int = SAMPLE_RATE_HZ): ByteArray {
        val byteRate = sampleRate * CHANNELS * (BITS_PER_SAMPLE / 8)
        val blockAlign = (CHANNELS * (BITS_PER_SAMPLE / 8)).toShort()
        val chunkSize = (36L + pcmDataSizeBytes).toInt()

        return ByteBuffer.allocate(WAV_HEADER_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray(Charsets.US_ASCII))
            .putInt(chunkSize)
            .put("WAVE".toByteArray(Charsets.US_ASCII))
            .put("fmt ".toByteArray(Charsets.US_ASCII))
            .putInt(16) // PCM fmt subchunk size
            .putShort(1) // PCM format = 1
            .putShort(CHANNELS.toShort())
            .putInt(sampleRate)
            .putInt(byteRate)
            .putShort(blockAlign)
            .putShort(BITS_PER_SAMPLE.toShort())
            .put("data".toByteArray(Charsets.US_ASCII))
            .putInt(pcmDataSizeBytes.toInt())
            .array()
    }

    fun finalizeWavHeaderInPlace(wavFile: File, sampleRate: Int = SAMPLE_RATE_HZ) {
        val totalLen = wavFile.length()
        if (totalLen < WAV_HEADER_BYTES) return
        val pcmBytes = totalLen - WAV_HEADER_BYTES
        RandomAccessFile(wavFile, "rw").use { raf ->
            raf.seek(0)
            raf.write(createWavHeader(pcmBytes, sampleRate))
        }
    }

    fun computeNormalizedAmplitude(pcmSamples: ShortArray, count: Int): Float {
        if (count <= 0) return 0f
        var sumSquares = 0.0
        for (i in 0 until count) {
            val s = pcmSamples[i].toDouble() / 32768.0
            sumSquares += s * s
        }
        val rms = kotlin.math.sqrt(sumSquares / count)
        return (rms * 3.2).toFloat().coerceIn(0f, 1f)
    }

    fun computeDurationMs(pcmDataSizeBytes: Long, sampleRate: Int = SAMPLE_RATE_HZ): Long {
        val bytesPerSecond = sampleRate * CHANNELS * (BITS_PER_SAMPLE / 8)
        if (bytesPerSecond <= 0) return 0L
        return (pcmDataSizeBytes * 1000L) / bytesPerSecond
    }
}
