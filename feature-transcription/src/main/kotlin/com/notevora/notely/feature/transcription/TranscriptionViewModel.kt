package com.notevora.notely.feature.transcription

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.core.audio.player.AudioPlaybackState
import com.notevora.notely.core.audio.player.AudioPlayerController
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.speech.SpeechTranscriptionCoordinator
import com.notevora.notely.domain.model.AudioBookmark
import com.notevora.notely.domain.model.AudioRecording
import com.notevora.notely.domain.model.SpeechLanguageModel
import com.notevora.notely.domain.model.TranscriptSegment
import com.notevora.notely.domain.repository.NoteRepository
import com.notevora.notely.domain.repository.VoiceAndSpeechRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TranscriptionUiState(
    val recording: AudioRecording? = null,
    val segments: List<TranscriptSegment> = emptyList(),
    val bookmarks: List<AudioBookmark> = emptyList(),
    val languages: List<SpeechLanguageModel> = emptyList(),
    val playback: AudioPlaybackState = AudioPlaybackState(),
    val isTranscribing: Boolean = false,
    val systemOnDeviceAvailable: Boolean = false,
    val systemNetworkAvailable: Boolean = false,
)

@HiltViewModel
class TranscriptionViewModel @Inject constructor(
    private val voiceRepository: VoiceAndSpeechRepository,
    private val noteRepository: NoteRepository,
    private val playerController: AudioPlayerController,
    private val speechCoordinator: SpeechTranscriptionCoordinator,
) : ViewModel() {

    private val _recordingId = MutableStateFlow<String?>(null)
    private val _recording = MutableStateFlow<AudioRecording?>(null)
    private val _segments = MutableStateFlow<List<TranscriptSegment>>(emptyList())
    private val _bookmarks = MutableStateFlow<List<AudioBookmark>>(emptyList())
    private val _isTranscribing = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val uiState: StateFlow<TranscriptionUiState> = combine(
        _recording,
        _segments,
        _bookmarks,
        voiceRepository.observeLanguageModels(),
        playerController.state,
        _isTranscribing,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        TranscriptionUiState(
            recording = arr[0] as AudioRecording?,
            segments = arr[1] as List<TranscriptSegment>,
            bookmarks = arr[2] as List<AudioBookmark>,
            languages = arr[3] as List<SpeechLanguageModel>,
            playback = arr[4] as AudioPlaybackState,
            isTranscribing = arr[5] as Boolean,
            systemOnDeviceAvailable = speechCoordinator.isSystemOnDeviceRecognizerAvailable(),
            systemNetworkAvailable = speechCoordinator.isSystemNetworkRecognizerAvailable(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TranscriptionUiState())

    fun bindRecording(recordingId: String) {
        if (_recordingId.value == recordingId) return
        _recordingId.value = recordingId
        viewModelScope.launch {
            launch { voiceRepository.observeRecordingById(recordingId).collect { _recording.value = it } }
            launch { voiceRepository.observeTranscriptSegments(recordingId).collect { _segments.value = it } }
            launch { voiceRepository.observeBookmarks(recordingId).collect { _bookmarks.value = it } }
        }
    }

    fun transcribe(languageCode: String) = viewModelScope.launch {
        val recId = _recordingId.value ?: return@launch
        _isTranscribing.value = true
        when (val res = voiceRepository.transcribeRecording(recId, languageCode)) {
            is AppResult.Success -> _statusMessage.value = "Transcribed ${res.data.size} segment(s) offline"
            is AppResult.Error -> _statusMessage.value = res.error.message
        }
        _isTranscribing.value = false
    }

    fun updateSegmentText(segmentId: String, newText: String) = viewModelScope.launch {
        voiceRepository.updateTranscriptSegmentText(segmentId, newText)
    }

    fun saveTranscriptIntoNote() = viewModelScope.launch {
        val rec = _recording.value ?: return@launch
        val segs = _segments.value
        if (segs.isEmpty()) return@launch
        val note = noteRepository.getNoteById(rec.noteId) ?: return@launch
        val transcriptBlock = segs.joinToString("\n") { it.text }
        val updated = if (note.content.isBlank()) transcriptBlock else "${note.content}\n\n## Transcript (${rec.title})\n$transcriptBlock"
        noteRepository.saveNote(
            note.copy(content = updated, updatedAtMs = System.currentTimeMillis()),
            recordRevision = true,
            revisionSummary = "Saved voice transcript into note",
        )
        _statusMessage.value = "Transcript saved into note"
    }

    fun togglePlayOrLoad() {
        val rec = _recording.value ?: return
        if (uiState.value.playback.recordingId == rec.id) {
            playerController.togglePlayPause()
        } else {
            playerController.playRecording(
                recordingId = rec.id,
                encryptedFileName = rec.encryptedFileName,
                title = rec.title,
                knownDurationMs = rec.durationMs,
                hideSensitiveMetadata = true,
            )
        }
    }

    fun seekTo(ms: Long) {
        val rec = _recording.value ?: return
        if (uiState.value.playback.recordingId != rec.id) {
            playerController.playRecording(rec.id, rec.encryptedFileName, rec.title, rec.durationMs, true)
        }
        playerController.seekTo(ms)
    }

    fun setSpeed(speed: Float) = playerController.setPlaybackSpeed(speed)

    fun downloadLanguage(code: String) = viewModelScope.launch {
        voiceRepository.downloadLanguageModel(code)
    }

    fun pauseDownload(code: String) = viewModelScope.launch {
        voiceRepository.pauseLanguageModelDownload(code)
    }

    fun cancelDownload(code: String) = viewModelScope.launch {
        voiceRepository.cancelLanguageModelDownload(code)
    }

    fun deleteModel(code: String) = viewModelScope.launch {
        voiceRepository.deleteLanguageModel(code)
        _statusMessage.value = "Deleted speech model"
    }

    fun setDefaultLanguage(code: String) = viewModelScope.launch {
        voiceRepository.setDefaultLanguage(code)
        _statusMessage.value = "Default language set to ${code.uppercase()}"
    }

    fun addCustomLanguage(
        code: String,
        displayName: String,
        nativeName: String,
        modelFileName: String,
        downloadUrl: String,
        sha256: String,
        sizeBytes: Long,
    ) = viewModelScope.launch {
        voiceRepository.addCustomLanguageModel(
            SpeechLanguageModel(
                code = code.lowercase().trim(),
                displayName = displayName.trim(),
                nativeName = nativeName.trim().ifEmpty { displayName.trim() },
                modelTierName = "Custom Whisper GGML",
                modelFileName = modelFileName.trim(),
                downloadUrl = downloadUrl.trim(),
                sha256Checksum = sha256.trim(),
                sizeBytes = sizeBytes,
            ),
        )
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
