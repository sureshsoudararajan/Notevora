package com.notevora.notely.feature.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.common.TextMetricsCalculator
import com.notevora.notely.domain.model.AttachmentItem
import com.notevora.notely.domain.model.AudioRecording
import com.notevora.notely.domain.model.ChecklistItem
import com.notevora.notely.domain.model.DrawingDocument
import com.notevora.notely.domain.model.Folder
import com.notevora.notely.domain.model.Note
import com.notevora.notely.domain.model.NoteRevision
import com.notevora.notely.domain.model.NoteType
import com.notevora.notely.domain.model.OcrScanResult
import com.notevora.notely.domain.model.RichSpanType
import com.notevora.notely.domain.model.RichTextSpan
import com.notevora.notely.domain.model.Tag
import com.notevora.notely.domain.repository.DrawingOcrAttachmentRepository
import com.notevora.notely.domain.repository.NoteRepository
import com.notevora.notely.domain.repository.VoiceAndSpeechRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

private data class EditorSnapshot(
    val title: String,
    val content: String,
    val richSpans: List<RichTextSpan>,
    val checklistItems: List<ChecklistItem>,
)

data class NoteEditorUiState(
    val noteId: String = "",
    val title: String = "",
    val content: String = "",
    val richSpans: List<RichTextSpan> = emptyList(),
    val checklistItems: List<ChecklistItem> = emptyList(),
    val noteColorArgb: Long? = null,
    val folderId: String? = null,
    val tagIds: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val noteType: NoteType = NoteType.TEXT,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val wordCount: Int = 0,
    val characterCount: Int = 0,
    val readingTimeMinutes: Int = 0,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isSaving: Boolean = false,
    val lastSavedLabel: String = "Saved",
    val folders: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val revisions: List<NoteRevision> = emptyList(),
    val recordings: List<AudioRecording> = emptyList(),
    val drawings: List<DrawingDocument> = emptyList(),
    val ocrResults: List<OcrScanResult> = emptyList(),
    val attachments: List<AttachmentItem> = emptyList(),
)

@HiltViewModel
class NoteEditorViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val voiceRepository: VoiceAndSpeechRepository,
    private val mediaRepository: DrawingOcrAttachmentRepository,
) : ViewModel() {

    private val _editorState = MutableStateFlow(NoteEditorUiState())
    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()
    private var autoSaveJob: Job? = null
    private var currentNoteId: String = ""

    private val _folders = noteRepository.observeFolders()
    private val _tags = noteRepository.observeTags()
    private val _revisions = MutableStateFlow<List<NoteRevision>>(emptyList())
    private val _recordings = MutableStateFlow<List<AudioRecording>>(emptyList())
    private val _drawings = MutableStateFlow<List<DrawingDocument>>(emptyList())
    private val _ocrResults = MutableStateFlow<List<OcrScanResult>>(emptyList())
    private val _attachments = MutableStateFlow<List<AttachmentItem>>(emptyList())

    val uiState: StateFlow<NoteEditorUiState> = combine(
        _editorState,
        _folders,
        _tags,
        _revisions,
        _recordings,
        _drawings,
        _ocrResults,
        _attachments,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        (arr[0] as NoteEditorUiState).copy(
            folders = arr[1] as List<Folder>,
            tags = arr[2] as List<Tag>,
            revisions = arr[3] as List<NoteRevision>,
            recordings = arr[4] as List<AudioRecording>,
            drawings = arr[5] as List<DrawingDocument>,
            ocrResults = arr[6] as List<OcrScanResult>,
            attachments = arr[7] as List<AttachmentItem>,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NoteEditorUiState())

    fun loadNote(noteId: String?, initialType: NoteType = NoteType.TEXT) {
        if (noteId != null && noteId == currentNoteId) return
        if (noteId == null && currentNoteId.isNotBlank() && _editorState.value.title.isEmpty() && _editorState.value.content.isEmpty()) return
        undoStack.clear()
        redoStack.clear()

        viewModelScope.launch {
            val existing = noteId?.let { noteRepository.getNoteById(it) }
            val now = System.currentTimeMillis()
            val note = existing ?: Note(
                id = noteId ?: UUID.randomUUID().toString(),
                title = "",
                content = "",
                checklistItems = if (initialType == NoteType.CHECKLIST) listOf(ChecklistItem(UUID.randomUUID().toString(), "", false, 0)) else emptyList(),
                noteType = initialType,
                createdAtMs = now,
                updatedAtMs = now,
            )
            currentNoteId = note.id
            if (existing == null) {
                noteRepository.saveNote(note, recordRevision = false)
            }
            applyNoteToEditorState(note)

            launch { noteRepository.observeRevisionsForNote(note.id).collect { _revisions.value = it } }
            launch { voiceRepository.observeRecordingsForNote(note.id).collect { _recordings.value = it } }
            launch { mediaRepository.observeDrawingsForNote(note.id).collect { _drawings.value = it } }
            launch { mediaRepository.observeOcrResultsForNote(note.id).collect { _ocrResults.value = it } }
            launch { mediaRepository.observeAttachmentsForNote(note.id).collect { _attachments.value = it } }
        }
    }

    private fun applyNoteToEditorState(note: Note) {
        val metrics = TextMetricsCalculator.compute(note.content + "\n" + note.checklistItems.joinToString("\n") { it.text })
        _editorState.update {
            it.copy(
                noteId = note.id,
                title = note.title,
                content = note.content,
                richSpans = note.richSpans,
                checklistItems = note.checklistItems,
                noteColorArgb = note.noteColorArgb,
                folderId = note.folderId,
                tagIds = note.tagIds,
                isPinned = note.isPinned,
                isFavorite = note.isFavorite,
                isArchived = note.isArchived,
                isTrashed = note.isTrashed,
                noteType = note.noteType,
                createdAtMs = note.createdAtMs,
                updatedAtMs = note.updatedAtMs,
                wordCount = metrics.wordCount,
                characterCount = metrics.characterCount,
                readingTimeMinutes = metrics.readingTimeMinutes,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
    }

    private fun pushUndoSnapshot() {
        val cur = _editorState.value
        undoStack.addLast(EditorSnapshot(cur.title, cur.content, cur.richSpans, cur.checklistItems))
        if (undoStack.size > 50) undoStack.removeFirst()
        redoStack.clear()
    }

    fun onTitleChanged(newTitle: String) {
        pushUndoSnapshot()
        _editorState.update { it.copy(title = newTitle, canUndo = true, canRedo = false, lastSavedLabel = "Editing…") }
        scheduleAutoSave()
    }

    fun onContentChanged(newContent: String, updatedSpans: List<RichTextSpan>? = null) {
        pushUndoSnapshot()
        val finalSpans = updatedSpans ?: adjustSpansForTextEdit(_editorState.value.content, newContent, _editorState.value.richSpans)
        val metrics = TextMetricsCalculator.compute(newContent + "\n" + _editorState.value.checklistItems.joinToString("\n") { it.text })
        _editorState.update {
            it.copy(
                content = newContent,
                richSpans = finalSpans,
                wordCount = metrics.wordCount,
                characterCount = metrics.characterCount,
                readingTimeMinutes = metrics.readingTimeMinutes,
                canUndo = true,
                canRedo = false,
                lastSavedLabel = "Editing…",
            )
        }
        scheduleAutoSave()
    }

    private fun adjustSpansForTextEdit(
        oldText: String,
        newText: String,
        spans: List<RichTextSpan>,
    ): List<RichTextSpan> {
        if (spans.isEmpty() || oldText == newText) return spans
        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
        val delta = newText.length - oldText.length
        return spans.mapNotNull { span ->
            when {
                span.end <= prefix -> span
                span.start >= prefix -> {
                    val ns = (span.start + delta).coerceIn(0, newText.length)
                    val ne = (span.end + delta).coerceIn(ns, newText.length)
                    if (ns < ne) span.copy(start = ns, end = ne) else null
                }
                else -> {
                    val ne = (span.end + delta).coerceIn(span.start, newText.length)
                    if (span.start < ne) span.copy(end = ne) else null
                }
            }
        }
    }

    fun applyRichSpan(start: Int, end: Int, type: RichSpanType, value: String? = null) {
        val text = _editorState.value.content
        val s = minOf(start, end).coerceIn(0, text.length)
        val e = maxOf(start, end).coerceIn(s, text.length)
        if (s == e) return
        pushUndoSnapshot()
        val updated = _editorState.value.richSpans.toMutableList()
        val existingIdx = updated.indexOfFirst { it.start == s && it.end == e && it.type == type }
        if (existingIdx >= 0 && value == null) {
            updated.removeAt(existingIdx)
        } else {
            updated.add(RichTextSpan(s, e, type, value))
        }
        _editorState.update { it.copy(richSpans = updated, canUndo = true, canRedo = false) }
        scheduleAutoSave()
    }

    fun insertMarkdownSnippet(snippet: String) {
        val current = _editorState.value.content
        val next = if (current.isEmpty() || current.endsWith('\n')) current + snippet else "$current\n$snippet"
        onContentChanged(next)
    }

    fun undo() {
        val snap = undoStack.removeLastOrNull() ?: return
        val cur = _editorState.value
        redoStack.addLast(EditorSnapshot(cur.title, cur.content, cur.richSpans, cur.checklistItems))
        val metrics = TextMetricsCalculator.compute(snap.content)
        _editorState.update {
            it.copy(
                title = snap.title,
                content = snap.content,
                richSpans = snap.richSpans,
                checklistItems = snap.checklistItems,
                wordCount = metrics.wordCount,
                characterCount = metrics.characterCount,
                readingTimeMinutes = metrics.readingTimeMinutes,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        val snap = redoStack.removeLastOrNull() ?: return
        val cur = _editorState.value
        undoStack.addLast(EditorSnapshot(cur.title, cur.content, cur.richSpans, cur.checklistItems))
        val metrics = TextMetricsCalculator.compute(snap.content)
        _editorState.update {
            it.copy(
                title = snap.title,
                content = snap.content,
                richSpans = snap.richSpans,
                checklistItems = snap.checklistItems,
                wordCount = metrics.wordCount,
                characterCount = metrics.characterCount,
                readingTimeMinutes = metrics.readingTimeMinutes,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        scheduleAutoSave()
    }

    fun addChecklistItem(text: String = "") {
        pushUndoSnapshot()
        val list = _editorState.value.checklistItems.toMutableList()
        list.add(ChecklistItem(UUID.randomUUID().toString(), text, false, list.size))
        _editorState.update { it.copy(checklistItems = list, canUndo = true) }
        scheduleAutoSave()
    }

    fun updateChecklistItem(itemId: String, text: String? = null, checked: Boolean? = null) {
        pushUndoSnapshot()
        val updated = _editorState.value.checklistItems.map { item ->
            if (item.id == itemId) {
                item.copy(
                    text = text ?: item.text,
                    isChecked = checked ?: item.isChecked,
                )
            } else {
                item
            }
        }
        _editorState.update { it.copy(checklistItems = updated, canUndo = true) }
        scheduleAutoSave()
    }

    fun removeChecklistItem(itemId: String) {
        pushUndoSnapshot()
        val updated = _editorState.value.checklistItems.filterNot { it.id == itemId }
        _editorState.update { it.copy(checklistItems = updated, canUndo = true) }
        scheduleAutoSave()
    }

    fun setNoteColor(colorArgb: Long?) {
        _editorState.update { it.copy(noteColorArgb = colorArgb) }
        saveImmediately(recordRevision = false)
    }

    fun setFolder(folderId: String?) {
        _editorState.update { it.copy(folderId = folderId) }
        saveImmediately(recordRevision = false)
    }

    fun toggleTag(tagId: String) {
        val current = _editorState.value.tagIds
        val updated = if (tagId in current) current - tagId else current + tagId
        _editorState.update { it.copy(tagIds = updated) }
        saveImmediately(recordRevision = false)
    }

    fun togglePinned() {
        _editorState.update { it.copy(isPinned = !it.isPinned) }
        saveImmediately(recordRevision = false)
    }

    fun toggleFavorite() {
        _editorState.update { it.copy(isFavorite = !it.isFavorite) }
        saveImmediately(recordRevision = false)
    }

    fun toggleArchived() {
        _editorState.update { it.copy(isArchived = !it.isArchived) }
        saveImmediately(recordRevision = false)
    }

    fun duplicateNote(onCreated: (String) -> Unit) = viewModelScope.launch {
        saveImmediatelyInternal(recordRevision = true)
        val res = noteRepository.duplicateNote(_editorState.value.noteId)
        if (res is AppResult.Success) {
            onCreated(res.data.id)
        }
    }

    fun moveToTrash(onDone: () -> Unit) = viewModelScope.launch {
        noteRepository.moveToTrash(setOf(_editorState.value.noteId))
        onDone()
    }

    fun restoreRevision(revisionId: String) = viewModelScope.launch {
        val res = noteRepository.restoreRevision(_editorState.value.noteId, revisionId)
        if (res is AppResult.Success) {
            applyNoteToEditorState(res.data)
        }
    }

    fun importAttachment(uriString: String) = viewModelScope.launch {
        mediaRepository.importAttachmentFromUri(_editorState.value.noteId, uriString)
    }

    fun saveImmediately(recordRevision: Boolean = true) {
        autoSaveJob?.cancel()
        viewModelScope.launch { saveImmediatelyInternal(recordRevision) }
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(500L)
            saveImmediatelyInternal(recordRevision = false)
        }
    }

    private suspend fun saveImmediatelyInternal(recordRevision: Boolean) {
        val s = _editorState.value
        if (s.noteId.isBlank()) return
        _editorState.update { it.copy(isSaving = true) }
        val now = System.currentTimeMillis()
        val note = Note(
            id = s.noteId,
            title = s.title,
            content = s.content,
            richSpans = s.richSpans,
            checklistItems = s.checklistItems,
            noteColorArgb = s.noteColorArgb,
            folderId = s.folderId,
            tagIds = s.tagIds,
            isPinned = s.isPinned,
            isFavorite = s.isFavorite,
            isArchived = s.isArchived,
            isTrashed = s.isTrashed,
            noteType = s.noteType,
            wordCount = s.wordCount,
            characterCount = s.characterCount,
            readingTimeMinutes = s.readingTimeMinutes,
            createdAtMs = s.createdAtMs,
            updatedAtMs = now,
        )
        noteRepository.saveNote(note, recordRevision = recordRevision, revisionSummary = "Manual / checkpoint save")
        _editorState.update { it.copy(isSaving = false, updatedAtMs = now, lastSavedLabel = "Encrypted & Saved") }
    }

    override fun onCleared() {
        super.onCleared()
        autoSaveJob?.cancel()
    }
}
