package com.notevora.notely.feature.voice

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.core.audio.player.AudioPlaybackState
import com.notevora.notely.core.audio.player.AudioPlayerController
import com.notevora.notely.core.audio.recorder.ActiveRecordingState
import com.notevora.notely.core.audio.recorder.VoiceRecordingController
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.domain.model.AppSettings
import com.notevora.notely.domain.model.AudioBookmark
import com.notevora.notely.domain.model.AudioRecording
import com.notevora.notely.domain.model.Note
import com.notevora.notely.domain.model.NoteType
import com.notevora.notely.domain.model.SpeechLanguageModel
import com.notevora.notely.domain.model.TranscriptSegment
import com.notevora.notely.domain.model.TranscriptionProgress
import com.notevora.notely.domain.repository.NoteRepository
import com.notevora.notely.domain.repository.PreferencesRepository
import com.notevora.notely.domain.repository.VoiceAndSpeechRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

data class VoiceUiState(
    val activeRecording: ActiveRecordingState = ActiveRecordingState(),
    val playback: AudioPlaybackState = AudioPlaybackState(),
    val noteRecordings: List<AudioRecording> = emptyList(),
    val currentRecording: AudioRecording? = null,
    val bookmarks: List<AudioBookmark> = emptyList(),
    val segments: List<TranscriptSegment> = emptyList(),
    val languages: List<SpeechLanguageModel> = emptyList(),
    val appSettings: AppSettings = AppSettings(),
    val transcriptionProgress: Map<String, TranscriptionProgress> = emptyMap(),
)

@HiltViewModel
class VoiceViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val recordingController: VoiceRecordingController,
    private val playerController: AudioPlayerController,
    private val voiceRepository: VoiceAndSpeechRepository,
    private val noteRepository: NoteRepository,
    private val preferencesRepository: PreferencesRepository,
    private val vaultCryptoManager: VaultCryptoManager,
) : ViewModel() {

    private val appWorkScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _noteId = MutableStateFlow<String?>(null)
    private val _recordingId = MutableStateFlow<String?>(null)
    private val _noteRecordings = MutableStateFlow<List<AudioRecording>>(emptyList())
    private val _currentRecording = MutableStateFlow<AudioRecording?>(null)
    private val _bookmarks = MutableStateFlow<List<AudioBookmark>>(emptyList())
    private val _segments = MutableStateFlow<List<TranscriptSegment>>(emptyList())
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val uiState: StateFlow<VoiceUiState> = combine(
        recordingController.state,
        playerController.state,
        _noteRecordings,
        _currentRecording,
        _bookmarks,
        _segments,
        voiceRepository.observeLanguageModels(),
        preferencesRepository.observeAppSettings(),
        voiceRepository.observeTranscriptionProgress(),
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        VoiceUiState(
            activeRecording = arr[0] as ActiveRecordingState,
            playback = arr[1] as AudioPlaybackState,
            noteRecordings = arr[2] as List<AudioRecording>,
            currentRecording = arr[3] as AudioRecording?,
            bookmarks = arr[4] as List<AudioBookmark>,
            segments = arr[5] as List<TranscriptSegment>,
            languages = arr[6] as List<SpeechLanguageModel>,
            appSettings = arr[7] as AppSettings,
            transcriptionProgress = arr[8] as Map<String, TranscriptionProgress>,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VoiceUiState())

    fun bindNote(noteId: String?) {
        viewModelScope.launch {
            val resolvedId = if (noteId.isNullOrBlank()) {
                val now = System.currentTimeMillis()
                val newId = UUID.randomUUID().toString()
                noteRepository.saveNote(
                    Note(
                        id = newId,
                        title = "Voice Note · ${Formatters.formatDateShort(now)}",
                        content = "",
                        noteType = NoteType.VOICE,
                        createdAtMs = now,
                        updatedAtMs = now,
                    ),
                    recordRevision = false,
                )
                newId
            } else {
                noteId
            }
            if (_noteId.value == resolvedId) return@launch
            _noteId.value = resolvedId
            launch {
                voiceRepository.observeRecordingsForNote(resolvedId).collect { _noteRecordings.value = it }
            }
        }
    }

    fun bindRecording(recordingId: String) {
        if (_recordingId.value == recordingId) return
        _recordingId.value = recordingId
        viewModelScope.launch {
            launch {
                voiceRepository.observeRecordingById(recordingId).collect { rec ->
                    _currentRecording.value = rec
                }
            }
            launch {
                voiceRepository.observeBookmarks(recordingId).collect { _bookmarks.value = it }
            }
            launch {
                voiceRepository.observeTranscriptSegments(recordingId).collect { _segments.value = it }
            }
        }
    }

    fun startRecording() {
        val noteId = _noteId.value ?: return
        recordingController.startRecording(noteId)
    }

    fun pauseRecording() = recordingController.pauseRecording()
    fun resumeRecording() = recordingController.resumeRecording()

    fun stopRecording(selectedLanguageCode: String) = viewModelScope.launch {
        val output = recordingController.stopAndEncryptRecording() ?: return@launch
        val now = System.currentTimeMillis()
        val rec = AudioRecording(
            id = output.recordingId,
            noteId = output.noteId,
            title = "Voice ${Formatters.formatDateTime(now)}",
            encryptedFileName = output.encryptedFileName,
            mimeType = "audio/wav",
            durationMs = output.durationMs,
            fileSizeBytes = output.fileSizeBytes,
            waveformAmplitudes = output.waveformAmplitudes,
            languageCode = selectedLanguageCode,
            createdAtMs = now,
            updatedAtMs = now,
        )
        voiceRepository.saveRecording(rec)
        _statusMessage.value = "Encrypted recording saved (${Formatters.formatDurationMs(output.durationMs)})"

        if (uiState.value.appSettings.autoTranscribeAfterRecording) {
            val langModel = uiState.value.languages.firstOrNull { it.code == selectedLanguageCode }
            if (langModel?.status == com.notevora.notely.domain.model.ModelDownloadStatus.DOWNLOADED) {
                _statusMessage.value = "Transcribing offline with Whisper…"
                appWorkScope.launch {
                    val res = voiceRepository.transcribeRecording(rec.id, selectedLanguageCode)
                    if (res is AppResult.Error) {
                        _statusMessage.value = res.error.message
                    } else if (res is AppResult.Success) {
                        withContext(NonCancellable) {
                            appendTranscriptToNote(rec.noteId, res.data)
                        }
                        _statusMessage.value = "Offline transcription completed (${res.data.size} segments)"
                    }
                }
            } else {
                _statusMessage.value = "Recording saved. Download ${langModel?.displayName ?: selectedLanguageCode.uppercase()} model in Speech Language Manager to transcribe offline."
            }
        }
    }

    fun recoverInterruptedRecording() = viewModelScope.launch {
        val fallbackNote = _noteId.value ?: return@launch
        val output = recordingController.recoverInterruptedRecording(fallbackNote) ?: return@launch
        val now = System.currentTimeMillis()
        voiceRepository.saveRecording(
            AudioRecording(
                id = output.recordingId,
                noteId = output.noteId,
                title = "Recovered ${Formatters.formatDateTime(now)}",
                encryptedFileName = output.encryptedFileName,
                mimeType = "audio/wav",
                durationMs = output.durationMs,
                fileSizeBytes = output.fileSizeBytes,
                waveformAmplitudes = output.waveformAmplitudes,
                languageCode = uiState.value.appSettings.defaultSpeechLanguageCode,
                createdAtMs = now,
                updatedAtMs = now,
            ),
        )
        _statusMessage.value = "Recovered interrupted recording!"
    }

    fun discardInterruptedRecording() = recordingController.discardInterruptedRecording()

    fun attachExternalAudio(uriString: String) = viewModelScope.launch {
        val noteId = _noteId.value ?: return@launch
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                val recId = UUID.randomUUID().toString()
                val encFileName = "rec_${recId}.nvec"
                val destFile = recordingController.getEncryptedAudioFile(encFileName)
                val mime = context.contentResolver.getType(uri) ?: "audio/*"
                val name = resolveDisplayName(uri) ?: "Imported Audio"
                context.contentResolver.openInputStream(uri)?.use { input ->
                    vaultCryptoManager.encryptStreamToFile(input, destFile)
                } ?: error("Cannot read audio URI")

                val now = System.currentTimeMillis()
                voiceRepository.saveRecording(
                    AudioRecording(
                        id = recId,
                        noteId = noteId,
                        title = name,
                        encryptedFileName = encFileName,
                        mimeType = mime,
                        durationMs = 0L,
                        fileSizeBytes = destFile.length(),
                        languageCode = uiState.value.appSettings.defaultSpeechLanguageCode,
                        createdAtMs = now,
                        updatedAtMs = now,
                    ),
                )
                _statusMessage.value = "Encrypted audio attached"
            }.onFailure {
                _statusMessage.value = it.message ?: "Failed to attach audio"
            }
        }
    }

    fun renameRecording(recordingId: String, newTitle: String) = viewModelScope.launch {
        voiceRepository.renameRecording(recordingId, newTitle)
    }

    fun deleteRecording(recordingId: String) = viewModelScope.launch {
        voiceRepository.deleteRecording(recordingId)
    }

    fun playCurrentRecording() {
        val rec = _currentRecording.value ?: return
        playerController.playRecording(
            recordingId = rec.id,
            encryptedFileName = rec.encryptedFileName,
            title = rec.title,
            knownDurationMs = rec.durationMs,
            hideSensitiveMetadata = true,
        )
    }

    fun togglePlayPause() = playerController.togglePlayPause()
    fun seekTo(ms: Long) = playerController.seekTo(ms)
    fun skipBy(deltaMs: Long) = playerController.skipBy(deltaMs)
    fun setSpeed(speed: Float) = playerController.setPlaybackSpeed(speed)

    fun addBookmark(title: String, description: String) = viewModelScope.launch {
        val rec = _currentRecording.value ?: return@launch
        val posMs = playerController.state.value.positionMs
        val linkedSeg = _segments.value.firstOrNull { posMs in it.startMs..it.endMs }
        voiceRepository.saveBookmark(
            AudioBookmark(
                id = UUID.randomUUID().toString(),
                recordingId = rec.id,
                timestampMs = posMs,
                title = title.ifBlank { "Bookmark @ ${Formatters.formatDurationMs(posMs)}" },
                description = description,
                linkedSegmentId = linkedSeg?.id,
                createdAtMs = System.currentTimeMillis(),
            ),
        )
        _statusMessage.value = "Bookmark added at ${Formatters.formatDurationMs(posMs)}"
    }

    fun deleteBookmark(bookmarkId: String) = viewModelScope.launch {
        voiceRepository.deleteBookmark(bookmarkId)
    }

    fun exportDecryptedAudio(targetUriString: String) = viewModelScope.launch(Dispatchers.IO) {
        val rec = _currentRecording.value ?: return@launch
        runCatching {
            val encFile = recordingController.getEncryptedAudioFile(rec.encryptedFileName)
            context.contentResolver.openOutputStream(Uri.parse(targetUriString))?.use { out ->
                vaultCryptoManager.decryptFileToStream(encFile, out)
            } ?: error("Cannot open destination")
            _statusMessage.value = "Audio exported"
        }.onFailure {
            _statusMessage.value = it.message ?: "Export failed"
        }
    }

    private suspend fun appendTranscriptToNote(noteId: String, segments: List<TranscriptSegment>) {
        if (segments.isEmpty()) return
        val note = noteRepository.getNoteById(noteId) ?: return
        val transcriptText = segments.joinToString("\n") { it.text }
        val updatedContent = if (note.content.isBlank()) transcriptText else "${note.content}\n\n$transcriptText"
        noteRepository.saveNote(
            note.copy(content = updatedContent, updatedAtMs = System.currentTimeMillis()),
            recordRevision = true,
            revisionSummary = "Added voice transcript",
        )
    }

    private fun resolveDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
