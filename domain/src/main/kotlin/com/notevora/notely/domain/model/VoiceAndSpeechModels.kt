package com.notevora.notely.domain.model

enum class TranscriptionEngineType {
    WHISPER_OFFLINE,
    ANDROID_SPEECH_RECOGNIZER,
}

enum class TranscriptionStatus {
    IDLE,
    QUEUED,
    PROCESSING,
    COMPLETED,
    FAILED,
}

enum class RecordingStatus {
    IDLE,
    RECORDING,
    PAUSED,
    INTERRUPTED,
}

data class AudioRecording(
    val id: String,
    val noteId: String,
    val title: String,
    val encryptedFileName: String,
    val mimeType: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val sampleRateHz: Int = 16000,
    val waveformAmplitudes: List<Float> = emptyList(),
    val languageCode: String = "en",
    val transcriptionStatus: TranscriptionStatus = TranscriptionStatus.IDLE,
    val transcriptionEngine: TranscriptionEngineType? = null,
    val isOfflineTranscription: Boolean = true,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

data class TranscriptSegment(
    val id: String,
    val recordingId: String,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val sortOrder: Int,
    val isEdited: Boolean = false,
)

data class AudioBookmark(
    val id: String,
    val recordingId: String,
    val timestampMs: Long,
    val title: String,
    val description: String = "",
    val linkedSegmentId: String? = null,
    val createdAtMs: Long,
)

enum class ModelDownloadStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    DOWNLOADED,
    FAILED,
}

data class SpeechLanguageModel(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val modelTierName: String,
    val modelFileName: String,
    val downloadUrl: String,
    val sha256Checksum: String,
    val sizeBytes: Long,
    val downloadedBytes: Long = 0L,
    val status: ModelDownloadStatus = ModelDownloadStatus.NOT_DOWNLOADED,
    val supportsOfflineWhisper: Boolean = true,
    val supportsSystemRecognizer: Boolean = true,
    val isDefault: Boolean = false,
    val errorMessage: String? = null,
) {
    val progressFraction: Float
        get() = if (sizeBytes <= 0L) 0f else (downloadedBytes.toFloat() / sizeBytes.toFloat()).coerceIn(0f, 1f)
}

data class TranscriptionProgress(
    val recordingId: String,
    val fraction: Float = 0f,
    val stageLabel: String = "Preparing…",
)
