package com.notevora.notely.core.speech

import android.content.Context
import android.os.Build
import android.speech.SpeechRecognizer
import com.notevora.notely.core.audio.recorder.WavAudioCodec
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.domain.model.SpeechLanguageModel
import com.notevora.notely.domain.model.TranscriptSegment
import com.notevora.notely.domain.model.TranscriptionEngineType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

data class TranscriptionResult(
    val segments: List<TranscriptSegment>,
    val engineUsed: TranscriptionEngineType,
    val isOffline: Boolean,
)

/**
 * Modular speech-to-text orchestrator supporting:
 * 1. Local offline Whisper.cpp transcription directly from AES-256-GCM decrypted PCM in RAM
 *    (no plaintext audio temp files written to disk).
 * 2. Capability inspection for Android system SpeechRecognizer (never uploading audio without explicit consent).
 */
@Singleton
class SpeechTranscriptionCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vaultCryptoManager: VaultCryptoManager,
    private val modelDownloadManager: ModelDownloadManager,
) {

    fun isSystemOnDeviceRecognizerAvailable(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        } else {
            false
        }

    fun isSystemNetworkRecognizerAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    /**
     * Transcribes an encrypted 16 kHz mono WAV recording using the selected Whisper offline model.
     * Supports long recordings by processing PCM windows sequentially and offsetting timestamps.
     */
    suspend fun transcribeWithWhisperOffline(
        recordingId: String,
        encryptedAudioFile: File,
        model: SpeechLanguageModel,
        languageCode: String,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): TranscriptionResult = withContext(Dispatchers.Default) {
        check(WhisperNativeBridge.isNativeLoaded) {
            "Native Whisper engine library is unavailable on this ABI"
        }
        val modelFile = modelDownloadManager.getActivatedModelFile(model.modelFileName)
        check(modelFile.exists()) {
            "Offline speech model for ${model.displayName} is not downloaded. Please download it in Language Manager."
        }
        onProgress(0.02f, "Verifying speech model…")
        check(modelDownloadManager.verifySha256(modelFile, model.sha256Checksum)) {
            "Downloaded model integrity check failed. Please re-download ${model.displayName}."
        }

        onProgress(0.05f, "Decrypting audio in memory…")
        val wavBytes = vaultCryptoManager.decryptFileToBytes(encryptedAudioFile)
        val pcmSamples = try {
            decodeWav16BitMonoToFloat(wavBytes)
        } finally {
            wavBytes.fill(0)
        }

        require(pcmSamples.isNotEmpty()) { "Audio recording contains no speech samples" }

        onProgress(0.08f, "Loading Whisper engine…")
        val ctxPtr = WhisperNativeBridge.nativeInitContext(modelFile.absolutePath)
        check(ctxPtr != 0L) { "Failed to load Whisper model into memory" }

        try {
            // Process in 5-minute chunks (4,800,000 samples @ 16 kHz) to bound RAM on long recordings
            val windowSamples = WavAudioCodec.SAMPLE_RATE_HZ * 300
            val totalSamples = pcmSamples.size.toFloat()
            val allSegments = mutableListOf<TranscriptSegment>()
            var offsetSamples = 0
            var sortIdx = 0

            while (offsetSamples < pcmSamples.size) {
                val endSamples = minOf(offsetSamples + windowSamples, pcmSamples.size)
                val slice = pcmSamples.copyOfRange(offsetSamples, endSamples)
                val timeOffsetMs = (offsetSamples.toLong() * 1000L) / WavAudioCodec.SAMPLE_RATE_HZ
                val chunkStartFrac = offsetSamples / totalSamples
                val chunkEndFrac = endSamples / totalSamples
                val chunkAudioSec = (endSamples - offsetSamples).toFloat() / WavAudioCodec.SAMPLE_RATE_HZ
                val estimatedMs = (chunkAudioSec * 1200f).coerceIn(2500f, 35_000f)

                val latestNativePct = AtomicInteger(0)
                val nativeSegs = coroutineScope {
                    val startTimeMs = System.currentTimeMillis()
                    val tickerJob = launch(Dispatchers.Default) {
                        while (isActive) {
                            val elapsedMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
                            val t = elapsedMs / estimatedMs
                            val timeRamp = (t / (1f + 0.35f * t)).coerceIn(0f, 0.94f)
                            val withinChunk = maxOf(latestNativePct.get() / 100f, timeRamp).coerceIn(0f, 0.95f)
                            val overall = (0.08f + (chunkStartFrac + (chunkEndFrac - chunkStartFrac) * withinChunk) * 0.90f)
                                .coerceIn(0.08f, 0.98f)
                            onProgress(overall, "Transcribing offline…")
                            delay(150L)
                        }
                    }
                    try {
                        WhisperNativeBridge.nativeTranscribeFloatPcm(
                            contextPtr = ctxPtr,
                            pcmData = slice,
                            languageCode = languageCode,
                            numThreads = 0,
                            progressCallback = WhisperProgressCallback { pct ->
                                val clamped = pct.coerceIn(0, 100)
                                latestNativePct.set(clamped)
                                val withinChunk = (clamped / 100f).coerceIn(0f, 0.96f)
                                val overall = (0.08f + (chunkStartFrac + (chunkEndFrac - chunkStartFrac) * withinChunk) * 0.90f)
                                    .coerceIn(0.08f, 0.98f)
                                onProgress(overall, "Transcribing offline…")
                            },
                        ) ?: emptyArray()
                    } finally {
                        tickerJob.cancel()
                    }
                }

                for (seg in nativeSegs) {
                    val cleaned = seg.text.trim()
                    if (cleaned.isNotEmpty()) {
                        allSegments.add(
                            TranscriptSegment(
                                id = UUID.randomUUID().toString(),
                                recordingId = recordingId,
                                startMs = timeOffsetMs + seg.startMs.coerceAtLeast(0L),
                                endMs = timeOffsetMs + seg.endMs.coerceAtLeast(seg.startMs + 200L),
                                text = cleaned,
                                sortOrder = sortIdx++,
                                isEdited = false,
                            ),
                        )
                    }
                }
                offsetSamples = endSamples
            }

            onProgress(1.0f, "Saving encrypted transcript…")
            TranscriptionResult(
                segments = allSegments,
                engineUsed = TranscriptionEngineType.WHISPER_OFFLINE,
                isOffline = true,
            )
        } finally {
            WhisperNativeBridge.nativeFreeContext(ctxPtr)
            pcmSamples.fill(0f)
        }
    }

    internal fun decodeWav16BitMonoToFloat(wavBytes: ByteArray): FloatArray {
        val headerOffset = findDataChunkOffset(wavBytes)
        val pcmByteCount = wavBytes.size - headerOffset
        val sampleCount = pcmByteCount / 2
        if (sampleCount <= 0) return FloatArray(0)
        val floats = FloatArray(sampleCount)
        val bb = ByteBuffer.wrap(wavBytes, headerOffset, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            floats[i] = bb.short / 32768.0f
        }
        return floats
    }

    private fun findDataChunkOffset(wavBytes: ByteArray): Int {
        if (wavBytes.size < 44) return 0
        // Scan RIFF chunks cleanly for "data"
        if (wavBytes[0] == 'R'.code.toByte() && wavBytes[1] == 'I'.code.toByte()) {
            var pos = 12
            while (pos + 8 <= wavBytes.size) {
                val id = String(wavBytes, pos, 4, Charsets.US_ASCII)
                val size = ByteBuffer.wrap(wavBytes, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                if (id == "data") {
                    return pos + 8
                }
                pos += 8 + size.coerceAtLeast(0)
            }
            return 44
        }
        return 0
    }
}
