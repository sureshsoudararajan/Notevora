package com.notevora.notely.domain.repository

import com.notevora.notely.core.common.AppResult
import com.notevora.notely.domain.model.Folder
import com.notevora.notely.domain.model.Note
import com.notevora.notely.domain.model.NoteRevision
import com.notevora.notely.domain.model.NoteSortOrder
import com.notevora.notely.domain.model.Tag
import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun observeAllActiveNotes(sortOrder: NoteSortOrder = NoteSortOrder.UPDATED_DESC): Flow<List<Note>>
    fun observePinnedNotes(): Flow<List<Note>>
    fun observeFavoriteNotes(): Flow<List<Note>>
    fun observeArchivedNotes(): Flow<List<Note>>
    fun observeTrashedNotes(): Flow<List<Note>>
    fun observeRecentNotes(limit: Int = 20): Flow<List<Note>>
    fun observeNotesByFolder(folderId: String?): Flow<List<Note>>
    fun observeNotesByTag(tagId: String): Flow<List<Note>>
    fun observeNoteById(noteId: String): Flow<Note?>
    fun observeRevisionsForNote(noteId: String): Flow<List<NoteRevision>>

    suspend fun getNoteById(noteId: String): Note?
    suspend fun saveNote(note: Note, recordRevision: Boolean = true, revisionSummary: String = "Edited"): AppResult<Note>
    suspend fun duplicateNote(noteId: String): AppResult<Note>
    suspend fun setPinned(noteIds: Set<String>, pinned: Boolean): AppResult<Unit>
    suspend fun setFavorite(noteIds: Set<String>, favorite: Boolean): AppResult<Unit>
    suspend fun setArchived(noteIds: Set<String>, archived: Boolean): AppResult<Unit>
    suspend fun moveToTrash(noteIds: Set<String>): AppResult<Unit>
    suspend fun restoreFromTrash(noteIds: Set<String>): AppResult<Unit>
    suspend fun deletePermanently(noteIds: Set<String>): AppResult<Unit>
    suspend fun emptyTrash(): AppResult<Unit>
    suspend fun moveNotesToFolder(noteIds: Set<String>, folderId: String?): AppResult<Unit>
    suspend fun restoreRevision(noteId: String, revisionId: String): AppResult<Note>

    fun observeFolders(): Flow<List<Folder>>
    fun observeTrashedFolders(): Flow<List<Folder>>
    suspend fun saveFolder(folder: Folder): AppResult<Folder>
    suspend fun deleteFolder(folderId: String, moveNotesToRoot: Boolean = false): AppResult<Unit>
    suspend fun restoreFolderFromTrash(folderId: String): AppResult<Unit>
    suspend fun deleteFolderPermanently(folderId: String): AppResult<Unit>

    fun observeTags(): Flow<List<Tag>>
    suspend fun saveTag(tag: Tag): AppResult<Tag>
    suspend fun deleteTag(tagId: String): AppResult<Unit>
}
