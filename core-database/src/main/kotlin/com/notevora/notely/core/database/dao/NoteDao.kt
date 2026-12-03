package com.notevora.notely.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.notevora.notely.core.database.entity.FolderEntity
import com.notevora.notely.core.database.entity.NoteEntity
import com.notevora.notely.core.database.entity.NoteRevisionEntity
import com.notevora.notely.core.database.entity.NoteTagCrossRef
import com.notevora.notely.core.database.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE isTrashed = 0 AND isArchived = 0 ORDER BY isPinned DESC, updatedAtMs DESC")
    fun observeAllActiveNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isTrashed = 0 AND isArchived = 0 AND isPinned = 1 ORDER BY updatedAtMs DESC")
    fun observePinnedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isTrashed = 0 AND isArchived = 0 AND isFavorite = 1 ORDER BY updatedAtMs DESC")
    fun observeFavoriteNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isTrashed = 0 AND isArchived = 1 ORDER BY updatedAtMs DESC")
    fun observeArchivedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isTrashed = 1 ORDER BY trashedAtMs DESC")
    fun observeTrashedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isTrashed = 0 AND isArchived = 0 ORDER BY updatedAtMs DESC LIMIT :limit")
    fun observeRecentNotes(limit: Int): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :noteId")
    fun observeNoteById(noteId: String): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :noteId")
    suspend fun getNoteById(noteId: String): NoteEntity?

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesRaw(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Query("UPDATE notes SET isPinned = :pinned, updatedAtMs = :updatedAtMs WHERE id IN (:noteIds)")
    suspend fun setPinned(noteIds: Set<String>, pinned: Boolean, updatedAtMs: Long)

    @Query("UPDATE notes SET isFavorite = :favorite, updatedAtMs = :updatedAtMs WHERE id IN (:noteIds)")
    suspend fun setFavorite(noteIds: Set<String>, favorite: Boolean, updatedAtMs: Long)

    @Query("UPDATE notes SET isArchived = :archived, updatedAtMs = :updatedAtMs WHERE id IN (:noteIds)")
    suspend fun setArchived(noteIds: Set<String>, archived: Boolean, updatedAtMs: Long)

    @Query("UPDATE notes SET isTrashed = 1, trashedAtMs = :trashedAtMs, isPinned = 0 WHERE id IN (:noteIds)")
    suspend fun moveToTrash(noteIds: Set<String>, trashedAtMs: Long)

    @Query("UPDATE notes SET isTrashed = 0, trashedAtMs = NULL WHERE id IN (:noteIds)")
    suspend fun restoreFromTrash(noteIds: Set<String>)

    @Query("UPDATE notes SET folderId = :folderId, updatedAtMs = :updatedAtMs WHERE id IN (:noteIds)")
    suspend fun moveNotesToFolder(noteIds: Set<String>, folderId: String?, updatedAtMs: Long)

    @Query("UPDATE notes SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromNotes(folderId: String)

    @Query("DELETE FROM notes WHERE id IN (:noteIds)")
    suspend fun deleteNotesByIds(noteIds: Set<String>)

    @Query("DELETE FROM notes WHERE isTrashed = 1")
    suspend fun emptyTrash()

    @Query("SELECT id FROM notes WHERE folderId IN (:folderIds)")
    suspend fun getNoteIdsByFolderIds(folderIds: Set<String>): List<String>

    @Query("UPDATE notes SET isTrashed = 1, trashedAtMs = :trashedAtMs, isPinned = 0 WHERE folderId IN (:folderIds) AND isTrashed = 0")
    suspend fun moveNotesInFoldersToTrash(folderIds: Set<String>, trashedAtMs: Long)

    @Query("UPDATE notes SET isTrashed = 0, trashedAtMs = NULL WHERE folderId IN (:folderIds) AND isTrashed = 1")
    suspend fun restoreNotesInFoldersFromTrash(folderIds: Set<String>)

    @Query("DELETE FROM notes WHERE folderId IN (:folderIds)")
    suspend fun deleteNotesByFolderIds(folderIds: Set<String>)

    // Revisions
    @Query("SELECT * FROM note_revisions WHERE noteId = :noteId ORDER BY createdAtMs DESC")
    fun observeRevisions(noteId: String): Flow<List<NoteRevisionEntity>>

    @Query("SELECT * FROM note_revisions WHERE id = :revisionId")
    suspend fun getRevisionById(revisionId: String): NoteRevisionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevision(revision: NoteRevisionEntity)

    @Query("DELETE FROM note_revisions WHERE noteId IN (:noteIds)")
    suspend fun deleteRevisionsForNotes(noteIds: Set<String>)

    // Folders
    @Query("SELECT * FROM folders WHERE isTrashed = 0 ORDER BY sortOrder ASC, createdAtMs ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE isTrashed = 1 ORDER BY trashedAtMs DESC")
    fun observeTrashedFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getAllFoldersRaw(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Query("UPDATE folders SET isTrashed = 1, trashedAtMs = :trashedAtMs WHERE id IN (:folderIds)")
    suspend fun trashFolders(folderIds: Set<String>, trashedAtMs: Long)

    @Query("UPDATE folders SET isTrashed = 0, trashedAtMs = NULL WHERE id IN (:folderIds)")
    suspend fun restoreFolders(folderIds: Set<String>)

    @Query("UPDATE folders SET parentId = NULL WHERE id = :folderId")
    suspend fun clearFolderParent(folderId: String)

    @Query("DELETE FROM folders WHERE id IN (:folderIds)")
    suspend fun deleteFoldersByIds(folderIds: Set<String>)

    @Query("DELETE FROM folders WHERE isTrashed = 1")
    suspend fun emptyTrashedFolders()

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolderById(folderId: String)

    // Tags
    @Query("SELECT * FROM tags ORDER BY createdAtMs ASC")
    fun observeTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags")
    suspend fun getAllTagsRaw(): List<TagEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTag(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTagById(tagId: String)

    @Query("SELECT * FROM note_tags")
    fun observeAllNoteTags(): Flow<List<NoteTagCrossRef>>

    @Query("SELECT tagId FROM note_tags WHERE noteId = :noteId")
    suspend fun getTagIdsForNote(noteId: String): List<String>

    @Query("SELECT * FROM note_tags")
    suspend fun getAllNoteTagsRaw(): List<NoteTagCrossRef>

    @Query("DELETE FROM note_tags WHERE noteId = :noteId")
    suspend fun clearTagsForNote(noteId: String)

    @Query("DELETE FROM note_tags WHERE tagId = :tagId")
    suspend fun deleteCrossRefsForTag(tagId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNoteTags(refs: List<NoteTagCrossRef>)

    @Transaction
    suspend fun replaceTagsForNote(noteId: String, tagIds: List<String>) {
        clearTagsForNote(noteId)
        if (tagIds.isNotEmpty()) {
            insertNoteTags(tagIds.distinct().map { NoteTagCrossRef(noteId, it) })
        }
    }
}
