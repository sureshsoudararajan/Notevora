package com.notevora.notely.feature.transcription

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.core.audio.player.AudioPlaybackState
import com.notevora.notely.core.audio.player.AudioPlayerController
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.speech.SpeechTranscriptionCoordinator
import com.notevora.notely.domain.model.AudioBookmark
import com.notevora.notely.domain.model.AudioRecording
import com.notevora.notely.domain.model.Note
import com.notevora.notely.domain.model.NoteType
import com.notevora.notely.domain.model.SpeechLanguageModel
import com.notevora.notely.domain.model.TranscriptSegment
import com.notevora.notely.domain.model.TranscriptionProgress
import com.notevora.notely.domain.model.TranscriptionStatus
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
import java.util.UUID
import javax.inject.Inject

data class TranscriptionUiState(
    val recording: AudioRecording? = null,
    val segments: List<TranscriptSegment> = emptyList(),
    val bookmarks: List<AudioBookmark> = emptyList(),
    val languages: List<SpeechLanguageModel> = emptyList(),
    val playback: AudioPlaybackState = AudioPlaybackState(),
    val isTranscribing: Boolean = false,
    val transcriptionProgress: TranscriptionProgress? = null,
    val hasInsertedIntoNote: Boolean = false,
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
    private val _hasInsertedIntoNote = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val uiState: StateFlow<TranscriptionUiState> = combine(
        _recording,
        _segments,
        _bookmarks,
        voiceRepository.observeLanguageModels(),
        playerController.state,
        _isTranscribing,
        voiceRepository.observeTranscriptionProgress(),
        _hasInsertedIntoNote,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val rec = arr[0] as AudioRecording?
        @Suppress("UNCHECKED_CAST")
        val progressMap = arr[6] as Map<String, TranscriptionProgress>
        val activeProgress = rec?.id?.let { progressMap[it] } ?: _recordingId.value?.let { progressMap[it] }
        val localFlag = arr[5] as Boolean
        TranscriptionUiState(
            recording = rec,
            segments = arr[1] as List<TranscriptSegment>,
            bookmarks = arr[2] as List<AudioBookmark>,
            languages = arr[3] as List<SpeechLanguageModel>,
            playback = arr[4] as AudioPlaybackState,
            isTranscribing = localFlag || activeProgress != null || rec?.transcriptionStatus == TranscriptionStatus.PROCESSING,
            transcriptionProgress = activeProgress,
            hasInsertedIntoNote = arr[7] as Boolean,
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
        _hasInsertedIntoNote.value = false
        when (val res = voiceRepository.transcribeRecording(recId, languageCode)) {
            is AppResult.Success -> _statusMessage.value = "Transcribed ${res.data.size} segment(s) offline"
            is AppResult.Error -> _statusMessage.value = res.error.message
        }
        _isTranscribing.value = false
    }

    fun updateSegmentText(segmentId: String, newText: String) = viewModelScope.launch {
        _hasInsertedIntoNote.value = false
        voiceRepository.updateTranscriptSegmentText(segmentId, newText)
    }

    fun saveTranscriptIntoNote(onSaved: ((String) -> Unit)? = null) = viewModelScope.launch {
        val rec = _recording.value ?: run {
            _statusMessage.value = "Recording details are still loading"
            return@launch
        }
        val segs = _segments.value
        if (segs.isEmpty()) {
            _statusMessage.value = "Transcribe the recording first before inserting into a note"
            return@launch
        }
        val targetNoteId = rec.noteId.ifBlank { UUID.randomUUID().toString() }
        val existing = noteRepository.getNoteById(targetNoteId)
        val now = System.currentTimeMillis()
        val transcriptBlock = segs.joinToString("\n") { it.text }
        val baseNote = existing ?: Note(
            id = targetNoteId,
            title = rec.title.ifBlank { "Voice Transcript" },
            content = "",
            noteType = NoteType.VOICE,
            createdAtMs = now,
            updatedAtMs = now,
        )
        val updated = if (baseNote.content.isBlank()) {
            transcriptBlock
        } else {
            "${baseNote.content}\n\n## Transcript (${rec.title})\n$transcriptBlock"
        }
        when (
            val saveRes = noteRepository.saveNote(
                baseNote.copy(content = updated, updatedAtMs = now),
                recordRevision = true,
                revisionSummary = "Inserted voice transcript into note",
            )
        ) {
            is AppResult.Success -> {
                _hasInsertedIntoNote.value = true
                _statusMessage.value = "Transcript inserted into note"
                onSaved?.invoke(saveRes.data.id)
            }
            is AppResult.Error -> {
                _statusMessage.value = saveRes.error.message
            }
        }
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
