package com.notevora.notely.data.repository

import com.notevora.notely.core.common.AppError
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.common.TextMetricsCalculator
import com.notevora.notely.core.database.dao.MediaAndProductivityDao
import com.notevora.notely.core.database.dao.NoteDao
import com.notevora.notely.core.database.dao.VoiceAndSpeechDao
import com.notevora.notely.core.database.entity.FolderEntity
import com.notevora.notely.core.database.entity.NoteEntity
import com.notevora.notely.core.database.entity.NoteRevisionEntity
import com.notevora.notely.core.database.entity.TagEntity
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.domain.model.ChecklistItem
import com.notevora.notely.domain.model.Folder
import com.notevora.notely.domain.model.Note
import com.notevora.notely.domain.model.NoteRevision
import com.notevora.notely.domain.model.NoteSortOrder
import com.notevora.notely.domain.model.NoteType
import com.notevora.notely.domain.model.RichTextSpan
import com.notevora.notely.domain.model.Tag
import com.notevora.notely.domain.repository.NoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoteRepositoryImpl @Inject constructor(
    private val noteDao: NoteDao,
    private val voiceDao: VoiceAndSpeechDao,
    private val mediaDao: MediaAndProductivityDao,
    private val crypto: VaultCryptoManager,
) : NoteRepository {

    private val json = Json { ignoreUnknownKeys = true }

    private fun decryptNoteFlow(source: Flow<List<NoteEntity>>): Flow<List<Note>> =
        combine(
            source,
            noteDao.observeAllNoteTags(),
            voiceDao.observeAllRecordings(),
            mediaDao.observeAllDrawings(),
            mediaDao.observeAllOcr(),
            mediaDao.observeAllAttachments(),
            crypto.isVaultReady,
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            val entities = arr[0] as List<NoteEntity>
            @Suppress("UNCHECKED_CAST")
            val tagRefs = (arr[1] as List<com.notevora.notely.core.database.entity.NoteTagCrossRef>)
                .groupBy({ it.noteId }, { it.tagId })
            @Suppress("UNCHECKED_CAST")
            val audioNoteIds = (arr[2] as List<com.notevora.notely.core.database.entity.AudioRecordingEntity>)
                .map { it.noteId }.toSet()
            @Suppress("UNCHECKED_CAST")
            val drawingNoteIds = (arr[3] as List<com.notevora.notely.core.database.entity.DrawingEntity>)
                .map { it.noteId }.toSet()
            @Suppress("UNCHECKED_CAST")
            val ocrNoteIds = (arr[4] as List<com.notevora.notely.core.database.entity.OcrResultEntity>)
                .mapNotNull { it.noteId }.toSet()
            @Suppress("UNCHECKED_CAST")
            val attNoteIds = (arr[5] as List<com.notevora.notely.core.database.entity.AttachmentEntity>)
                .map { it.noteId }.toSet()
            val vaultReady = arr[6] as Boolean

            if (!vaultReady) {
                emptyList()
            } else {
                entities.mapNotNull { entity ->
                    runCatching {
                        decryptNoteEntity(
                            entity = entity,
                            tagIds = tagRefs[entity.id].orEmpty(),
                            hasAudio = entity.id in audioNoteIds,
                            hasDrawing = entity.id in drawingNoteIds,
                            hasOcr = entity.id in ocrNoteIds,
                            hasAttachments = entity.id in attNoteIds,
                        )
                    }.getOrNull()
                }
            }
        }.flowOn(Dispatchers.Default)

    override fun observeAllActiveNotes(sortOrder: NoteSortOrder): Flow<List<Note>> =
        decryptNoteFlow(noteDao.observeAllActiveNotes()).map { notes -> sortNotes(notes, sortOrder) }

    override fun observePinnedNotes(): Flow<List<Note>> =
        decryptNoteFlow(noteDao.observePinnedNotes())

    override fun observeFavoriteNotes(): Flow<List<Note>> =
        decryptNoteFlow(noteDao.observeFavoriteNotes())

    override fun observeArchivedNotes(): Flow<List<Note>> =
        decryptNoteFlow(noteDao.observeArchivedNotes())

    override fun observeTrashedNotes(): Flow<List<Note>> =
        decryptNoteFlow(noteDao.observeTrashedNotes())

    override fun observeRecentNotes(limit: Int): Flow<List<Note>> =
        decryptNoteFlow(noteDao.observeRecentNotes(limit))

    override fun observeNotesByFolder(folderId: String?): Flow<List<Note>> =
        observeAllActiveNotes().map { list ->
            if (folderId == null) list.filter { it.folderId == null } else list.filter { it.folderId == folderId }
        }

    override fun observeNotesByTag(tagId: String): Flow<List<Note>> =
        observeAllActiveNotes().map { list -> list.filter { tagId in it.tagIds } }

    override fun observeNoteById(noteId: String): Flow<Note?> =
        combine(noteDao.observeNoteById(noteId), crypto.isVaultReady) { entity, vaultReady ->
            if (entity == null || !vaultReady) null
            else runCatching {
                val tags = noteDao.getTagIdsForNote(noteId)
                decryptNoteEntity(entity, tags, false, false, false, false)
            }.getOrNull()
        }.flowOn(Dispatchers.Default)

    override fun observeRevisionsForNote(noteId: String): Flow<List<NoteRevision>> =
        combine(noteDao.observeRevisions(noteId), crypto.isVaultReady) { list, vaultReady ->
            if (!vaultReady) emptyList()
            else list.mapNotNull { rev ->
                runCatching { decryptRevisionEntity(rev) }.getOrNull()
            }
        }.flowOn(Dispatchers.Default)

    override suspend fun getNoteById(noteId: String): Note? = withContext(Dispatchers.IO) {
        if (crypto.isLocked.value) return@withContext null
        val entity = noteDao.getNoteById(noteId) ?: return@withContext null
        val tags = noteDao.getTagIdsForNote(noteId)
        runCatching { decryptNoteEntity(entity, tags, false, false, false, false) }.getOrNull()
    }

    override suspend fun saveNote(
        note: Note,
        recordRevision: Boolean,
        revisionSummary: String,
    ): AppResult<Note> = withContext(Dispatchers.IO) {
        runCatching {
            val combinedText = buildString {
                append(note.content)
                if (note.checklistItems.isNotEmpty()) {
                    append('\n')
                    append(note.checklistItems.joinToString("\n") { it.text })
                }
            }
            val metrics = TextMetricsCalculator.compute(combinedText)
            val updatedNote = note.copy(
                wordCount = metrics.wordCount,
                characterCount = metrics.characterCount,
                readingTimeMinutes = metrics.readingTimeMinutes,
            )
            val aad = "notes:${updatedNote.id}"
            val spansJson = json.encodeToString(updatedNote.richSpans)
            val checklistJson = json.encodeToString(updatedNote.checklistItems)
            val entity = NoteEntity(
                id = updatedNote.id,
                encryptedTitle = crypto.encryptField(updatedNote.title, aad),
                encryptedContent = crypto.encryptField(updatedNote.content, aad),
                encryptedRichSpansJson = crypto.encryptField(spansJson, aad),
                encryptedChecklistJson = crypto.encryptField(checklistJson, aad),
                noteColorArgb = updatedNote.noteColorArgb,
                folderId = updatedNote.folderId,
                isPinned = updatedNote.isPinned,
                isFavorite = updatedNote.isFavorite,
                isArchived = updatedNote.isArchived,
                isTrashed = updatedNote.isTrashed,
                trashedAtMs = updatedNote.trashedAtMs,
                noteType = updatedNote.noteType.name,
                wordCount = updatedNote.wordCount,
                characterCount = updatedNote.characterCount,
                readingTimeMinutes = updatedNote.readingTimeMinutes,
                createdAtMs = updatedNote.createdAtMs,
                updatedAtMs = updatedNote.updatedAtMs,
            )
            noteDao.upsertNote(entity)
            noteDao.replaceTagsForNote(updatedNote.id, updatedNote.tagIds)

            if (recordRevision && (updatedNote.title.isNotBlank() || updatedNote.content.isNotBlank() || updatedNote.checklistItems.isNotEmpty())) {
                val revId = UUID.randomUUID().toString()
                val revAad = "note_revisions:$revId"
                noteDao.insertRevision(
                    NoteRevisionEntity(
                        id = revId,
                        noteId = updatedNote.id,
                        encryptedTitleSnapshot = crypto.encryptField(updatedNote.title, revAad),
                        encryptedContentSnapshot = crypto.encryptField(updatedNote.content, revAad),
                        encryptedRichSpansSnapshot = crypto.encryptField(spansJson, revAad),
                        encryptedChecklistSnapshot = crypto.encryptField(checklistJson, revAad),
                        encryptedChangeSummary = crypto.encryptField(revisionSummary, revAad),
                        createdAtMs = updatedNote.updatedAtMs,
                    ),
                )
            }
            AppResult.Success(updatedNote)
        }.getOrElse {
            AppResult.Error(AppError.EncryptionError("Failed to encrypt and save note", it))
        }
    }

    override suspend fun duplicateNote(noteId: String): AppResult<Note> = withContext(Dispatchers.IO) {
        val original = getNoteById(noteId)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Note not found"))
        val now = System.currentTimeMillis()
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            title = if (original.title.isBlank()) "Copy of Untitled" else "${original.title} (Copy)",
            isPinned = false,
            createdAtMs = now,
            updatedAtMs = now,
        )
        saveNote(copy, recordRevision = true, revisionSummary = "Duplicated note")
    }

    override suspend fun setPinned(noteIds: Set<String>, pinned: Boolean): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            noteDao.setPinned(noteIds, pinned, System.currentTimeMillis())
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Pin update failed", it)) }
    }

    override suspend fun setFavorite(noteIds: Set<String>, favorite: Boolean): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            noteDao.setFavorite(noteIds, favorite, System.currentTimeMillis())
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Favorite update failed", it)) }
    }

    override suspend fun setArchived(noteIds: Set<String>, archived: Boolean): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            noteDao.setArchived(noteIds, archived, System.currentTimeMillis())
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Archive update failed", it)) }
    }

    override suspend fun moveToTrash(noteIds: Set<String>): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            noteDao.moveToTrash(noteIds, System.currentTimeMillis())
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Move to trash failed", it)) }
    }

    override suspend fun restoreFromTrash(noteIds: Set<String>): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            noteDao.restoreFromTrash(noteIds)
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Restore failed", it)) }
    }

    override suspend fun deletePermanently(noteIds: Set<String>): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            noteDao.deleteRevisionsForNotes(noteIds)
            noteDao.deleteNotesByIds(noteIds)
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Delete failed", it)) }
    }

    override suspend fun emptyTrash(): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            noteDao.emptyTrash()
            noteDao.emptyTrashedFolders()
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Empty trash failed", it)) }
    }

    override suspend fun moveNotesToFolder(noteIds: Set<String>, folderId: String?): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            noteDao.moveNotesToFolder(noteIds, folderId, System.currentTimeMillis())
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Move to folder failed", it)) }
    }

    override suspend fun restoreRevision(noteId: String, revisionId: String): AppResult<Note> = withContext(Dispatchers.IO) {
        val note = getNoteById(noteId) ?: return@withContext AppResult.Error(AppError.NotFoundError("Note missing"))
        val revEntity = noteDao.getRevisionById(revisionId)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Revision missing"))
        val rev = decryptRevisionEntity(revEntity)
        val restored = note.copy(
            title = rev.titleSnapshot,
            content = rev.contentSnapshot,
            richSpans = rev.richSpansSnapshot,
            checklistItems = rev.checklistSnapshot,
            updatedAtMs = System.currentTimeMillis(),
        )
        saveNote(restored, recordRevision = true, revisionSummary = "Restored revision")
    }

    override fun observeFolders(): Flow<List<Folder>> =
        combine(noteDao.observeFolders(), noteDao.observeAllActiveNotes(), crypto.isVaultReady) { folders, activeNotes, vaultReady ->
            if (!vaultReady) {
                emptyList()
            } else {
                val directCounts = activeNotes.groupingBy { it.folderId }.eachCount()
                folders.mapNotNull { entity ->
                    runCatching {
                        val aad = "folders:${entity.id}"
                        Folder(
                            id = entity.id,
                            name = crypto.decryptField(entity.encryptedName, aad),
                            parentId = entity.parentId,
                            colorArgb = entity.colorArgb,
                            iconName = entity.iconName,
                            sortOrder = entity.sortOrder,
                            createdAtMs = entity.createdAtMs,
                            noteCount = directCounts[entity.id] ?: 0,
                            isTrashed = entity.isTrashed,
                            trashedAtMs = entity.trashedAtMs,
                        )
                    }.getOrNull()
                }
            }
        }.flowOn(Dispatchers.Default)

    override fun observeTrashedFolders(): Flow<List<Folder>> =
        combine(noteDao.observeTrashedFolders(), noteDao.observeTrashedNotes(), crypto.isVaultReady) { folders, trashedNotes, vaultReady ->
            if (!vaultReady) {
                emptyList()
            } else {
                val trashedCounts = trashedNotes.groupingBy { it.folderId }.eachCount()
                folders.mapNotNull { entity ->
                    runCatching {
                        val aad = "folders:${entity.id}"
                        Folder(
                            id = entity.id,
                            name = crypto.decryptField(entity.encryptedName, aad),
                            parentId = entity.parentId,
                            colorArgb = entity.colorArgb,
                            iconName = entity.iconName,
                            sortOrder = entity.sortOrder,
                            createdAtMs = entity.createdAtMs,
                            noteCount = trashedCounts[entity.id] ?: 0,
                            isTrashed = entity.isTrashed,
                            trashedAtMs = entity.trashedAtMs,
                        )
                    }.getOrNull()
                }
            }
        }.flowOn(Dispatchers.Default)

    override suspend fun saveFolder(folder: Folder): AppResult<Folder> = withContext(Dispatchers.IO) {
        runCatching {
            val aad = "folders:${folder.id}"
            noteDao.upsertFolder(
                FolderEntity(
                    id = folder.id,
                    encryptedName = crypto.encryptField(folder.name, aad),
                    parentId = folder.parentId,
                    colorArgb = folder.colorArgb,
                    iconName = folder.iconName,
                    sortOrder = folder.sortOrder,
                    createdAtMs = folder.createdAtMs,
                    isTrashed = folder.isTrashed,
                    trashedAtMs = folder.trashedAtMs,
                ),
            )
            AppResult.Success(folder)
        }.getOrElse { AppResult.Error(AppError.EncryptionError("Save folder failed", it)) }
    }

    override suspend fun deleteFolder(folderId: String, moveNotesToRoot: Boolean): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val allFolders = noteDao.getAllFoldersRaw()
            val subtreeIds = collectSubtreeFolderIds(folderId, allFolders)
            if (moveNotesToRoot) {
                subtreeIds.forEach { noteDao.clearFolderFromNotes(it) }
                noteDao.deleteFoldersByIds(subtreeIds)
            } else {
                val now = System.currentTimeMillis()
                noteDao.trashFolders(subtreeIds, now)
                noteDao.moveNotesInFoldersToTrash(subtreeIds, now)
            }
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Delete folder failed", it)) }
    }

    override suspend fun restoreFolderFromTrash(folderId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val allFolders = noteDao.getAllFoldersRaw()
            val target = allFolders.firstOrNull { it.id == folderId }
            val parentIsStillTrashed = target?.parentId != null &&
                allFolders.firstOrNull { it.id == target.parentId }?.isTrashed == true
            if (parentIsStillTrashed) {
                noteDao.clearFolderParent(folderId)
            }
            val subtreeIds = collectSubtreeFolderIds(folderId, allFolders)
            noteDao.restoreFolders(subtreeIds)
            noteDao.restoreNotesInFoldersFromTrash(subtreeIds)
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Restore folder failed", it)) }
    }

    override suspend fun deleteFolderPermanently(folderId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val allFolders = noteDao.getAllFoldersRaw()
            val subtreeIds = collectSubtreeFolderIds(folderId, allFolders)
            val noteIds = noteDao.getNoteIdsByFolderIds(subtreeIds).toSet()
            if (noteIds.isNotEmpty()) {
                noteDao.deleteRevisionsForNotes(noteIds)
                noteDao.deleteNotesByIds(noteIds)
            }
            noteDao.deleteFoldersByIds(subtreeIds)
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Permanent folder delete failed", it)) }
    }

    private fun collectSubtreeFolderIds(rootId: String, allFolders: List<FolderEntity>): Set<String> {
        val result = linkedSetOf(rootId)
        val queue = ArrayDeque<String>().apply { add(rootId) }
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            allFolders.filter { it.parentId == current }.forEach { child ->
                if (result.add(child.id)) {
                    queue.addLast(child.id)
                }
            }
        }
        return result
    }

    override fun observeTags(): Flow<List<Tag>> =
        combine(noteDao.observeTags(), noteDao.observeAllNoteTags(), crypto.isVaultReady) { tags, refs, vaultReady ->
            if (!vaultReady) {
                emptyList()
            } else {
                val counts = refs.groupingBy { it.tagId }.eachCount()
                tags.mapNotNull { entity ->
                    runCatching {
                        val aad = "tags:${entity.id}"
                        Tag(
                            id = entity.id,
                            name = crypto.decryptField(entity.encryptedName, aad),
                            colorArgb = entity.colorArgb,
                            createdAtMs = entity.createdAtMs,
                            noteCount = counts[entity.id] ?: 0,
                        )
                    }.getOrNull()
                }
            }
        }.flowOn(Dispatchers.Default)

    override suspend fun saveTag(tag: Tag): AppResult<Tag> = withContext(Dispatchers.IO) {
        runCatching {
            val aad = "tags:${tag.id}"
            noteDao.upsertTag(
                TagEntity(
                    id = tag.id,
                    encryptedName = crypto.encryptField(tag.name, aad),
                    colorArgb = tag.colorArgb,
                    createdAtMs = tag.createdAtMs,
                ),
            )
            AppResult.Success(tag)
        }.getOrElse { AppResult.Error(AppError.EncryptionError("Save tag failed", it)) }
    }

    override suspend fun deleteTag(tagId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            noteDao.deleteCrossRefsForTag(tagId)
            noteDao.deleteTagById(tagId)
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Delete tag failed", it)) }
    }

    private fun decryptNoteEntity(
        entity: NoteEntity,
        tagIds: List<String>,
        hasAudio: Boolean,
        hasDrawing: Boolean,
        hasOcr: Boolean,
        hasAttachments: Boolean,
    ): Note {
        val aad = "notes:${entity.id}"
        val spansJson = crypto.decryptField(entity.encryptedRichSpansJson, aad)
        val checklistJson = crypto.decryptField(entity.encryptedChecklistJson, aad)
        return Note(
            id = entity.id,
            title = crypto.decryptField(entity.encryptedTitle, aad),
            content = crypto.decryptField(entity.encryptedContent, aad),
            richSpans = runCatching { json.decodeFromString<List<RichTextSpan>>(spansJson) }.getOrDefault(emptyList()),
            checklistItems = runCatching { json.decodeFromString<List<ChecklistItem>>(checklistJson) }.getOrDefault(emptyList()),
            noteColorArgb = entity.noteColorArgb,
            folderId = entity.folderId,
            tagIds = tagIds,
            isPinned = entity.isPinned,
            isFavorite = entity.isFavorite,
            isArchived = entity.isArchived,
            isTrashed = entity.isTrashed,
            trashedAtMs = entity.trashedAtMs,
            noteType = runCatching { NoteType.valueOf(entity.noteType) }.getOrDefault(NoteType.TEXT),
            wordCount = entity.wordCount,
            characterCount = entity.characterCount,
            readingTimeMinutes = entity.readingTimeMinutes,
            createdAtMs = entity.createdAtMs,
            updatedAtMs = entity.updatedAtMs,
            hasAudio = hasAudio,
            hasDrawing = hasDrawing,
            hasOcr = hasOcr,
            hasAttachments = hasAttachments,
        )
    }

    private fun decryptRevisionEntity(rev: NoteRevisionEntity): NoteRevision {
        val aad = "note_revisions:${rev.id}"
        val spansJson = crypto.decryptField(rev.encryptedRichSpansSnapshot, aad)
        val checklistJson = crypto.decryptField(rev.encryptedChecklistSnapshot, aad)
        return NoteRevision(
            id = rev.id,
            noteId = rev.noteId,
            titleSnapshot = crypto.decryptField(rev.encryptedTitleSnapshot, aad),
            contentSnapshot = crypto.decryptField(rev.encryptedContentSnapshot, aad),
            richSpansSnapshot = runCatching { json.decodeFromString<List<RichTextSpan>>(spansJson) }.getOrDefault(emptyList()),
            checklistSnapshot = runCatching { json.decodeFromString<List<ChecklistItem>>(checklistJson) }.getOrDefault(emptyList()),
            createdAtMs = rev.createdAtMs,
            changeSummary = crypto.decryptField(rev.encryptedChangeSummary, aad),
        )
    }

    private fun sortNotes(notes: List<Note>, order: NoteSortOrder): List<Note> {
        val comparator: Comparator<Note> = when (order) {
            NoteSortOrder.UPDATED_DESC -> compareByDescending<Note> { it.isPinned }.thenByDescending { it.updatedAtMs }
            NoteSortOrder.UPDATED_ASC -> compareByDescending<Note> { it.isPinned }.thenBy { it.updatedAtMs }
            NoteSortOrder.CREATED_DESC -> compareByDescending<Note> { it.isPinned }.thenByDescending { it.createdAtMs }
            NoteSortOrder.CREATED_ASC -> compareByDescending<Note> { it.isPinned }.thenBy { it.createdAtMs }
            NoteSortOrder.TITLE_ASC -> compareByDescending<Note> { it.isPinned }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            NoteSortOrder.TITLE_DESC -> compareByDescending<Note> { it.isPinned }.thenByDescending(String.CASE_INSENSITIVE_ORDER) { it.title }
        }
        return notes.sortedWith(comparator)
    }
}
