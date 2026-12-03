package com.notevora.notely.core.audio.recorder

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.notevora.notely.core.common.SafeLogger
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.domain.model.RecordingStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveRecordingState(
    val sessionId: String? = null,
    val noteId: String? = null,
    val status: RecordingStatus = RecordingStatus.IDLE,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val hasRecoverableInterruptedRecording: Boolean = false,
)

data class CompletedRecordingOutput(
    val recordingId: String,
    val noteId: String,
    val encryptedFileName: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val waveformAmplitudes: List<Float>,
)

/**
 * Manages live 16 kHz PCM voice recording with pause/resume, real-time waveform capture,
 * foreground service lifecycle, crash/interruption recovery, and immediate AES-256-GCM
 * encryption upon completion (wiping staging data afterward).
 */
@Singleton
class VoiceRecordingController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vaultCryptoManager: VaultCryptoManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ActiveRecordingState())
    val state: StateFlow<ActiveRecordingState> = _state.asStateFlow()

    private val stagingDir: File by lazy {
        File(context.filesDir, "vault_recording_staging").apply { mkdirs() }
    }
    private val encryptedAudioDir: File by lazy {
        File(context.filesDir, "vault_audio").apply { mkdirs() }
    }

    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null
    private var activeStagingFile: File? = null
    private var activeNoteId: String? = null
    private var activeSessionId: String? = null
    private var accumulatedPcmBytes: Long = 0L
    private val waveformHistory = mutableListOf<Float>()

    init {
        checkRecoverableStagingFile()
    }

    fun checkRecoverableStagingFile() {
        val pending = stagingDir.listFiles()?.firstOrNull { it.name.endsWith(".wav.part") && it.length() > WavAudioCodec.WAV_HEADER_BYTES }
        _state.update { it.copy(hasRecoverableInterruptedRecording = pending != null) }
    }

    fun getEncryptedAudioFile(encryptedFileName: String): File = File(encryptedAudioDir, encryptedFileName)

    @SuppressLint("MissingPermission")
    fun startRecording(noteId: String) {
        if (_state.value.status == RecordingStatus.RECORDING) return

        val sessionId = UUID.randomUUID().toString()
        val stagingFile = File(stagingDir, "${noteId}__${sessionId}.wav.part")
        FileOutputStream(stagingFile, false).use { fos ->
            fos.write(WavAudioCodec.createWavHeader(0L))
        }

        activeNoteId = noteId
        activeSessionId = sessionId
        activeStagingFile = stagingFile
        accumulatedPcmBytes = 0L
        waveformHistory.clear()

        startForegroundService()
        beginAudioCaptureLoop(stagingFile)
        _state.value = ActiveRecordingState(
            sessionId = sessionId,
            noteId = noteId,
            status = RecordingStatus.RECORDING,
            elapsedMs = 0L,
            amplitudes = emptyList(),
            hasRecoverableInterruptedRecording = false,
        )
    }

    fun pauseRecording() {
        if (_state.value.status != RecordingStatus.RECORDING) return
        stopAudioRecordHardware()
        _state.update { it.copy(status = RecordingStatus.PAUSED) }
    }

    @SuppressLint("MissingPermission")
    fun resumeRecording() {
        val staging = activeStagingFile ?: return
        if (_state.value.status != RecordingStatus.PAUSED) return
        beginAudioCaptureLoop(staging)
        _state.update { it.copy(status = RecordingStatus.RECORDING) }
    }

    suspend fun stopAndEncryptRecording(): CompletedRecordingOutput? = withContext(Dispatchers.IO) {
        stopAudioRecordHardware()
        stopForegroundService()
        val staging = activeStagingFile ?: return@withContext null
        val noteId = activeNoteId ?: return@withContext null
        val sessionId = activeSessionId ?: UUID.randomUUID().toString()

        val result = encryptStagingWavToVault(staging, noteId, sessionId, waveformHistory.toList())
        activeStagingFile = null
        activeNoteId = null
        activeSessionId = null
        accumulatedPcmBytes = 0L
        waveformHistory.clear()
        _state.value = ActiveRecordingState()
        checkRecoverableStagingFile()
        result
    }

    suspend fun recoverInterruptedRecording(fallbackNoteId: String): CompletedRecordingOutput? = withContext(Dispatchers.IO) {
        val pending = stagingDir.listFiles()?.firstOrNull {
            it.name.endsWith(".wav.part") && it.length() > WavAudioCodec.WAV_HEADER_BYTES
        } ?: return@withContext null

        val parts = pending.name.removeSuffix(".wav.part").split("__")
        val noteId = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: fallbackNoteId
        val sessionId = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val output = encryptStagingWavToVault(pending, noteId, sessionId, emptyList())
        checkRecoverableStagingFile()
        output
    }

    fun discardInterruptedRecording() {
        stagingDir.listFiles()?.forEach { it.delete() }
        checkRecoverableStagingFile()
    }

    private fun encryptStagingWavToVault(
        staging: File,
        noteId: String,
        recordingId: String,
        amplitudes: List<Float>,
    ): CompletedRecordingOutput {
        WavAudioCodec.finalizeWavHeaderInPlace(staging)
        val pcmBytes = (staging.length() - WavAudioCodec.WAV_HEADER_BYTES).coerceAtLeast(0L)
        val durationMs = WavAudioCodec.computeDurationMs(pcmBytes)
        val encFileName = "rec_${recordingId}.nvec"
        val destFile = File(encryptedAudioDir, encFileName)
        staging.inputStream().use { input ->
            vaultCryptoManager.encryptStreamToFile(input, destFile)
        }
        // Wipe staging file safely
        staging.delete()
        val downsampledWave = if (amplitudes.size > 120) {
            val step = amplitudes.size / 120f
            List(120) { i -> amplitudes[(i * step).toInt().coerceAtMost(amplitudes.lastIndex)] }
        } else {
            amplitudes
        }
        return CompletedRecordingOutput(
            recordingId = recordingId,
            noteId = noteId,
            encryptedFileName = encFileName,
            durationMs = durationMs,
            fileSizeBytes = destFile.length(),
            waveformAmplitudes = downsampledWave,
        )
    }

    @SuppressLint("MissingPermission")
    private fun beginAudioCaptureLoop(stagingFile: File) {
        val minBuf = AudioRecord.getMinBufferSize(
            WavAudioCodec.SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            WavAudioCodec.SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2,
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            SafeLogger.error("VoiceRecorder", "AudioRecord initialization failed")
            recorder.release()
            _state.update { it.copy(status = RecordingStatus.INTERRUPTED) }
            return
        }

        audioRecord = recorder
        recorder.startRecording()

        captureJob = scope.launch {
            val sampleBuf = ShortArray(minBuf / 2)
            val byteBuf = ByteBuffer.allocate(sampleBuf.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            FileOutputStream(stagingFile, true).use { fos ->
                var sampleCounter = 0L
                while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val readCount = recorder.read(sampleBuf, 0, sampleBuf.size)
                    if (readCount > 0) {
                        byteBuf.clear()
                        for (i in 0 until readCount) {
                            byteBuf.putShort(sampleBuf[i])
                        }
                        val bytesWritten = readCount * 2
                        fos.write(byteBuf.array(), 0, bytesWritten)
                        accumulatedPcmBytes += bytesWritten
                        sampleCounter += readCount

                        if (sampleCounter >= 800) { // ~20 waveform samples per second
                            sampleCounter = 0L
                            val amp = WavAudioCodec.computeNormalizedAmplitude(sampleBuf, readCount)
                            waveformHistory.add(amp)
                            val elapsed = WavAudioCodec.computeDurationMs(accumulatedPcmBytes)
                            _state.update {
                                it.copy(
                                    elapsedMs = elapsed,
                                    amplitudes = waveformHistory.takeLast(80),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun stopAudioRecordHardware() {
        captureJob?.cancel()
        captureJob = null
        audioRecord?.let { rec ->
            runCatching {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
                rec.release()
            }
        }
        audioRecord = null
    }

    private fun startForegroundService() {
        val intent = Intent(context, VoiceRecordingService::class.java).apply {
            action = VoiceRecordingService.ACTION_START
        }
        ContextCompat.startForegroundService(context, intent)
    }

    private fun stopForegroundService() {
        val intent = Intent(context, VoiceRecordingService::class.java).apply {
            action = VoiceRecordingService.ACTION_STOP
        }
        context.startService(intent)
    }
}
