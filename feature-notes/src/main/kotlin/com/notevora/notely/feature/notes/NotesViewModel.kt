package com.notevora.notely.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.domain.model.AttachmentItem
import com.notevora.notely.domain.model.Folder
import com.notevora.notely.domain.model.Note
import com.notevora.notely.domain.model.NoteReminder
import com.notevora.notely.domain.model.NoteSortOrder
import com.notevora.notely.domain.model.NoteType
import com.notevora.notely.domain.model.RepeatInterval
import com.notevora.notely.domain.model.Tag
import com.notevora.notely.domain.repository.DrawingOcrAttachmentRepository
import com.notevora.notely.domain.repository.NoteRepository
import com.notevora.notely.domain.repository.PreferencesRepository
import com.notevora.notely.domain.repository.ProductivityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID
import javax.inject.Inject

data class NotesUiState(
    val activeNotes: List<Note> = emptyList(),
    val pinnedNotes: List<Note> = emptyList(),
    val recentNotes: List<Note> = emptyList(),
    val favoriteNotes: List<Note> = emptyList(),
    val archivedNotes: List<Note> = emptyList(),
    val trashedNotes: List<Note> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val trashedFolders: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val reminders: List<NoteReminder> = emptyList(),
    val attachments: List<AttachmentItem> = emptyList(),
    val sortOrder: NoteSortOrder = NoteSortOrder.UPDATED_DESC,
    val selectedNoteIds: Set<String> = emptySet(),
    val showProductivityOverview: Boolean = true,
)

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val productivityRepository: ProductivityRepository,
    private val mediaRepository: DrawingOcrAttachmentRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _sortOrder = MutableStateFlow(NoteSortOrder.UPDATED_DESC)
    private val _selectedNoteIds = MutableStateFlow<Set<String>>(emptySet())
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeNotesFlow = _sortOrder.flatMapLatest { order ->
        noteRepository.observeAllActiveNotes(order)
    }

    val uiState: StateFlow<NotesUiState> = combine(
        activeNotesFlow,
        noteRepository.observePinnedNotes(),
        noteRepository.observeRecentNotes(10),
        noteRepository.observeFavoriteNotes(),
        noteRepository.observeArchivedNotes(),
        noteRepository.observeTrashedNotes(),
        noteRepository.observeFolders(),
        noteRepository.observeTrashedFolders(),
        noteRepository.observeTags(),
        productivityRepository.observeReminders(includeCompleted = true),
        mediaRepository.observeAllAttachments(),
        preferencesRepository.observeAppSettings(),
        _sortOrder,
        _selectedNoteIds,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        NotesUiState(
            activeNotes = arr[0] as List<Note>,
            pinnedNotes = arr[1] as List<Note>,
            recentNotes = arr[2] as List<Note>,
            favoriteNotes = arr[3] as List<Note>,
            archivedNotes = arr[4] as List<Note>,
            trashedNotes = arr[5] as List<Note>,
            folders = arr[6] as List<Folder>,
            trashedFolders = arr[7] as List<Folder>,
            tags = arr[8] as List<Tag>,
            reminders = arr[9] as List<NoteReminder>,
            attachments = arr[10] as List<AttachmentItem>,
            showProductivityOverview = (arr[11] as com.notevora.notely.domain.model.AppSettings).showProductivityOverviewOnHome,
            sortOrder = arr[12] as NoteSortOrder,
            selectedNoteIds = arr[13] as Set<String>,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotesUiState())

    fun setSortOrder(order: NoteSortOrder) {
        _sortOrder.value = order
    }

    fun toggleSelection(noteId: String) {
        _selectedNoteIds.update { current ->
            if (noteId in current) current - noteId else current + noteId
        }
    }

    fun clearSelection() {
        _selectedNoteIds.value = emptySet()
    }

    fun bulkPin(pinned: Boolean) = viewModelScope.launch {
        val ids = _selectedNoteIds.value
        if (ids.isEmpty()) return@launch
        noteRepository.setPinned(ids, pinned)
        clearSelection()
    }

    fun bulkFavorite(favorite: Boolean) = viewModelScope.launch {
        val ids = _selectedNoteIds.value
        if (ids.isEmpty()) return@launch
        noteRepository.setFavorite(ids, favorite)
        clearSelection()
    }

    fun bulkArchive(archived: Boolean) = viewModelScope.launch {
        val ids = _selectedNoteIds.value
        if (ids.isEmpty()) return@launch
        noteRepository.setArchived(ids, archived)
        clearSelection()
        _statusMessage.value = if (archived) "Archived ${ids.size} note(s)" else "Unarchived ${ids.size} note(s)"
    }

    fun bulkMoveToFolder(folderId: String?) = viewModelScope.launch {
        val ids = _selectedNoteIds.value
        if (ids.isEmpty()) return@launch
        noteRepository.moveNotesToFolder(ids, folderId)
        clearSelection()
        _statusMessage.value = "Moved ${ids.size} note(s)"
    }

    fun bulkTrash() = viewModelScope.launch {
        val ids = _selectedNoteIds.value
        if (ids.isEmpty()) return@launch
        noteRepository.moveToTrash(ids)
        clearSelection()
        _statusMessage.value = "Moved ${ids.size} note(s) to Trash"
    }

    fun restoreFromTrash(noteIds: Set<String>) = viewModelScope.launch {
        noteRepository.restoreFromTrash(noteIds)
        _statusMessage.value = "Restored ${noteIds.size} note(s)"
    }

    fun deletePermanently(noteIds: Set<String>) = viewModelScope.launch {
        noteRepository.deletePermanently(noteIds)
        _statusMessage.value = "Permanently deleted ${noteIds.size} note(s)"
    }

    fun emptyTrash() = viewModelScope.launch {
        noteRepository.emptyTrash()
        _statusMessage.value = "Trash emptied"
    }

    fun unarchiveNote(noteId: String) = viewModelScope.launch {
        noteRepository.setArchived(setOf(noteId), false)
    }

    fun createFolder(name: String, parentId: String? = null, colorArgb: Long? = null) = viewModelScope.launch {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@launch
        val folder = Folder(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            parentId = parentId,
            colorArgb = colorArgb,
            createdAtMs = System.currentTimeMillis(),
        )
        noteRepository.saveFolder(folder)
    }

    fun deleteFolder(folderId: String) = viewModelScope.launch {
        noteRepository.deleteFolder(folderId, moveNotesToRoot = false)
        _statusMessage.value = "Folder and its contents moved to Recycle Bin"
    }

    fun restoreFolderFromTrash(folderId: String) = viewModelScope.launch {
        noteRepository.restoreFolderFromTrash(folderId)
        _statusMessage.value = "Folder and contents restored"
    }

    fun deleteFolderPermanently(folderId: String) = viewModelScope.launch {
        noteRepository.deleteFolderPermanently(folderId)
        _statusMessage.value = "Folder permanently deleted"
    }

    fun createTag(name: String, colorArgb: Long? = null) = viewModelScope.launch {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@launch
        noteRepository.saveTag(
            Tag(
                id = UUID.randomUUID().toString(),
                name = trimmed,
                colorArgb = colorArgb,
                createdAtMs = System.currentTimeMillis(),
            ),
        )
    }

    fun deleteTag(tagId: String) = viewModelScope.launch {
        noteRepository.deleteTag(tagId)
    }

    fun createOrOpenDailyNote(onNoteReady: (String) -> Unit) = viewModelScope.launch {
        val todayKey = Formatters.formatDayKey(System.currentTimeMillis())
        val expectedTitle = "Daily Note · $todayKey"
        val existing = uiState.value.activeNotes.firstOrNull { it.title == expectedTitle }
        if (existing != null) {
            onNoteReady(existing.id)
            return@launch
        }
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        noteRepository.saveNote(
            Note(
                id = id,
                title = expectedTitle,
                content = "## Focus for $todayKey\n\n- \n\n## Notes\n",
                noteType = NoteType.TEXT,
                createdAtMs = now,
                updatedAtMs = now,
            ),
            recordRevision = false,
        )
        onNoteReady(id)
    }

    fun createOrOpenWeeklyNote(onNoteReady: (String) -> Unit) = viewModelScope.launch {
        val cal = Calendar.getInstance()
        val weekNum = cal.get(Calendar.WEEK_OF_YEAR)
        val year = cal.get(Calendar.YEAR)
        val expectedTitle = "Weekly Review · $year-W$weekNum"
        val existing = uiState.value.activeNotes.firstOrNull { it.title == expectedTitle }
        if (existing != null) {
            onNoteReady(existing.id)
            return@launch
        }
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        noteRepository.saveNote(
            Note(
                id = id,
                title = expectedTitle,
                content = "## Week $weekNum Goals\n\n## Highlights\n\n## Next Week\n",
                noteType = NoteType.TEXT,
                createdAtMs = now,
                updatedAtMs = now,
            ),
            recordRevision = false,
        )
        onNoteReady(id)
    }

    fun createReminder(noteId: String, title: String, triggerAtMs: Long, repeat: RepeatInterval) = viewModelScope.launch {
        productivityRepository.saveReminder(
            NoteReminder(
                id = UUID.randomUUID().toString(),
                noteId = noteId,
                title = title,
                triggerAtMs = triggerAtMs,
                repeatInterval = repeat,
                isCompleted = false,
                createdAtMs = System.currentTimeMillis(),
            ),
        )
        _statusMessage.value = "Reminder scheduled"
    }

    fun toggleReminderCompleted(reminderId: String, completed: Boolean) = viewModelScope.launch {
        productivityRepository.markReminderCompleted(reminderId, completed)
    }

    fun deleteReminder(reminderId: String) = viewModelScope.launch {
        productivityRepository.deleteReminder(reminderId)
    }

    fun importAttachment(noteId: String, uriString: String) = viewModelScope.launch {
        mediaRepository.importAttachmentFromUri(noteId, uriString)
        _statusMessage.value = "Encrypted attachment saved"
    }

    fun renameAttachment(attachmentId: String, newName: String) = viewModelScope.launch {
        mediaRepository.renameAttachment(attachmentId, newName)
    }

    fun deleteAttachment(attachmentId: String) = viewModelScope.launch {
        mediaRepository.deleteAttachment(attachmentId)
    }

    fun exportAttachment(attachmentId: String, targetUriString: String) = viewModelScope.launch {
        mediaRepository.exportAttachmentToUri(attachmentId, targetUriString)
        _statusMessage.value = "Attachment exported"
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
