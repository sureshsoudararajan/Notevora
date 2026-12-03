package com.notevora.notely.data.repository

import android.content.Context
import com.notevora.notely.core.common.AppError
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.database.dao.MediaAndProductivityDao
import com.notevora.notely.core.database.dao.VoiceAndSpeechDao
import com.notevora.notely.core.database.entity.ReminderEntity
import com.notevora.notely.core.database.entity.SearchHistoryEntity
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.core.speech.ModelDownloadManager
import com.notevora.notely.domain.model.NoteReminder
import com.notevora.notely.domain.model.NoteSortOrder
import com.notevora.notely.domain.model.RepeatInterval
import com.notevora.notely.domain.model.SearchQuery
import com.notevora.notely.domain.model.SearchResultItem
import com.notevora.notely.domain.model.StorageBreakdown
import com.notevora.notely.domain.repository.NoteRepository
import com.notevora.notely.domain.repository.ProductivityRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProductivityRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaDao: MediaAndProductivityDao,
    private val voiceDao: VoiceAndSpeechDao,
    private val noteRepository: NoteRepository,
    private val crypto: VaultCryptoManager,
    private val modelDownloadManager: ModelDownloadManager,
) : ProductivityRepository {

    override fun observeReminders(includeCompleted: Boolean): Flow<List<NoteReminder>> =
        combine(mediaDao.observeAllReminders(), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList()
            else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
                .filter { includeCompleted || !it.isCompleted }
        }.flowOn(Dispatchers.Default)

    override fun observeRemindersForNote(noteId: String): Flow<List<NoteReminder>> =
        combine(mediaDao.observeRemindersForNote(noteId), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList()
            else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override suspend fun saveReminder(reminder: NoteReminder): AppResult<NoteReminder> = withContext(Dispatchers.IO) {
        runCatching {
            val aad = "reminders:${reminder.id}"
            mediaDao.upsertReminder(
                ReminderEntity(
                    id = reminder.id,
                    noteId = reminder.noteId,
                    encryptedTitle = crypto.encryptField(reminder.title, aad),
                    triggerAtMs = reminder.triggerAtMs,
                    repeatInterval = reminder.repeatInterval.name,
                    isCompleted = reminder.isCompleted,
                    completedAtMs = reminder.completedAtMs,
                    createdAtMs = reminder.createdAtMs,
                ),
            )
            AppResult.Success(reminder)
        }.getOrElse { AppResult.Error(AppError.EncryptionError("Save reminder failed", it)) }
    }

    override suspend fun markReminderCompleted(reminderId: String, completed: Boolean): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = mediaDao.getReminderById(reminderId)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Reminder not found"))
        mediaDao.upsertReminder(
            existing.copy(
                isCompleted = completed,
                completedAtMs = if (completed) System.currentTimeMillis() else null,
            ),
        )
        AppResult.Success(Unit)
    }

    override suspend fun deleteReminder(reminderId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        mediaDao.deleteReminder(reminderId)
        AppResult.Success(Unit)
    }

    /**
     * Full-text search evaluated exclusively over decrypted data in volatile memory while
     * the vault is unlocked. No plaintext search index is persisted to disk.
     */
    override suspend fun search(query: SearchQuery): List<SearchResultItem> = withContext(Dispatchers.Default) {
        if (crypto.isLocked.value) return@withContext emptyList()

        val notes = noteRepository.observeAllActiveNotes(query.sortOrder).first()
        val foldersById = noteRepository.observeFolders().first().associateBy { it.id }
        val tagsById = noteRepository.observeTags().first().associateBy { it.id }

        // Decrypt transcripts & OCR text per noteId for deep search
        val recordings = voiceDao.getAllRecordingsRaw()
        val recIdToNoteId = recordings.associate { it.id to it.noteId }
        val segmentsByNoteId = mutableMapOf<String, MutableList<String>>()
        voiceDao.getAllSegmentsRaw().forEach { seg ->
            val noteId = recIdToNoteId[seg.recordingId] ?: return@forEach
            val text = runCatching { crypto.decryptField(seg.encryptedText, "transcript_segments:${seg.id}") }.getOrNull()
            if (!text.isNullOrBlank()) {
                segmentsByNoteId.getOrPut(noteId) { mutableListOf() }.add(text)
            }
        }

        val ocrByNoteId = mutableMapOf<String, MutableList<String>>()
        mediaDao.getAllOcrRaw().forEach { ocr ->
            val noteId = ocr.noteId ?: return@forEach
            val text = runCatching { crypto.decryptField(ocr.encryptedCombinedText, "ocr_results:${ocr.id}") }.getOrNull()
            if (!text.isNullOrBlank()) {
                ocrByNoteId.getOrPut(noteId) { mutableListOf() }.add(text)
            }
        }

        val term = query.text.trim()
        val results = notes.mapNotNull { note ->
            if (query.folderId != null && note.folderId != query.folderId) return@mapNotNull null
            if (query.tagIds.isNotEmpty() && !query.tagIds.all { it in note.tagIds }) return@mapNotNull null
            if (query.noteColorArgb != null && note.noteColorArgb != query.noteColorArgb) return@mapNotNull null
            if (query.onlyFavorites && !note.isFavorite) return@mapNotNull null
            if (query.onlyPinned && !note.isPinned) return@mapNotNull null
            if (query.hasAudio && !note.hasAudio) return@mapNotNull null
            if (query.hasDrawing && !note.hasDrawing) return@mapNotNull null
            if (query.hasOcr && !note.hasOcr) return@mapNotNull null
            if (query.dateFromMs != null && note.updatedAtMs < query.dateFromMs!!) return@mapNotNull null
            if (query.dateToMs != null && note.updatedAtMs > query.dateToMs!!) return@mapNotNull null

            if (term.isEmpty()) {
                return@mapNotNull SearchResultItem(
                    note = note,
                    snippet = note.content.take(120),
                )
            }

            val inTitle = note.title.contains(term, ignoreCase = true)
            val inContent = note.content.contains(term, ignoreCase = true)
            val checklistHit = note.checklistItems.firstOrNull { it.text.contains(term, ignoreCase = true) }
            val transcriptHit = segmentsByNoteId[note.id]?.firstOrNull { it.contains(term, ignoreCase = true) }
            val ocrHit = ocrByNoteId[note.id]?.firstOrNull { it.contains(term, ignoreCase = true) }
            val folderHit = note.folderId?.let { foldersById[it]?.name?.contains(term, ignoreCase = true) } == true
            val tagHit = note.tagIds.any { tagsById[it]?.name?.contains(term, ignoreCase = true) == true }

            if (!inTitle && !inContent && checklistHit == null && transcriptHit == null && ocrHit == null && !folderHit && !tagHit) {
                return@mapNotNull null
            }

            val snippet = when {
                inContent -> extractSnippet(note.content, term)
                transcriptHit != null -> "Transcript: " + extractSnippet(transcriptHit, term)
                ocrHit != null -> "OCR: " + extractSnippet(ocrHit, term)
                checklistHit != null -> "Task: ${checklistHit.text}"
                else -> note.content.take(120)
            }
            SearchResultItem(
                note = note,
                matchedInTitle = inTitle,
                matchedInContent = inContent,
                matchedInTranscript = transcriptHit != null,
                matchedInOcr = ocrHit != null,
                matchedInChecklist = checklistHit != null,
                matchedInTagsOrFolder = folderHit || tagHit,
                snippet = snippet,
            )
        }

        when (query.sortOrder) {
            NoteSortOrder.UPDATED_DESC -> results.sortedByDescending { it.note.updatedAtMs }
            NoteSortOrder.UPDATED_ASC -> results.sortedBy { it.note.updatedAtMs }
            NoteSortOrder.CREATED_DESC -> results.sortedByDescending { it.note.createdAtMs }
            NoteSortOrder.CREATED_ASC -> results.sortedBy { it.note.createdAtMs }
            NoteSortOrder.TITLE_ASC -> results.sortedBy { it.note.title.lowercase() }
            NoteSortOrder.TITLE_DESC -> results.sortedByDescending { it.note.title.lowercase() }
        }
    }

    override fun observeRecentSearches(): Flow<List<String>> =
        mediaDao.observeSearchHistory().map { list ->
            if (crypto.isLocked.value) emptyList()
            else list.mapNotNull { entry ->
                runCatching { crypto.decryptField(entry.encryptedQuery, "search_history:${entry.id}") }.getOrNull()
            }.distinct()
        }

    override suspend fun recordSearchQuery(queryText: String) = withContext(Dispatchers.IO) {
        val trimmed = queryText.trim()
        if (trimmed.isEmpty() || crypto.isLocked.value) return@withContext
        val id = UUID.randomUUID().toString()
        mediaDao.insertSearchHistory(
            SearchHistoryEntity(
                id = id,
                encryptedQuery = crypto.encryptField(trimmed, "search_history:$id"),
                createdAtMs = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        mediaDao.clearSearchHistory()
    }

    override suspend fun getStorageBreakdown(): StorageBreakdown = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath("notely_encrypted_vault.db")
        val dbWal = context.getDatabasePath("notely_encrypted_vault.db-wal")
        val dbShm = context.getDatabasePath("notely_encrypted_vault.db-shm")
        val notesDbBytes = listOf(dbFile, dbWal, dbShm).sumOf { if (it.exists()) it.length() else 0L }

        StorageBreakdown(
            notesDbBytes = notesDbBytes,
            audioBytes = dirSize(File(context.filesDir, "vault_audio")),
            attachmentsBytes = dirSize(File(context.filesDir, "vault_attachments")),
            drawingsBytes = dirSize(File(context.filesDir, "vault_drawings")),
            ocrImagesBytes = dirSize(File(context.filesDir, "vault_ocr")),
            speechModelsBytes = modelDownloadManager.getTotalModelsStorageBytes(),
            backupsBytes = dirSize(File(context.filesDir, "local_backups")),
            cacheBytes = dirSize(context.cacheDir),
        )
    }

    override suspend fun clearSafeCache(): AppResult<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val before = dirSize(context.cacheDir)
            context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            val after = dirSize(context.cacheDir)
            AppResult.Success((before - after).coerceAtLeast(0L))
        }.getOrElse { AppResult.Error(AppError.StorageError("Cache cleanup failed", it)) }
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun extractSnippet(text: String, term: String): String {
        val idx = text.indexOf(term, ignoreCase = true)
        if (idx < 0) return text.take(120)
        val start = (idx - 35).coerceAtLeast(0)
        val end = (idx + term.length + 65).coerceAtMost(text.length)
        return (if (start > 0) "…" else "") + text.substring(start, end).replace('\n', ' ') + (if (end < text.length) "…" else "")
    }

    private fun ReminderEntity.toDomain(): NoteReminder {
        val aad = "reminders:$id"
        return NoteReminder(
            id = id,
            noteId = noteId,
            title = crypto.decryptField(encryptedTitle, aad),
            triggerAtMs = triggerAtMs,
            repeatInterval = runCatching { RepeatInterval.valueOf(repeatInterval) }.getOrDefault(RepeatInterval.NONE),
            isCompleted = isCompleted,
            completedAtMs = completedAtMs,
            createdAtMs = createdAtMs,
        )
    }
}
