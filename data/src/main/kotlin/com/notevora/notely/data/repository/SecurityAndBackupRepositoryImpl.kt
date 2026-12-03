package com.notevora.notely.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.notevora.notely.core.audio.recorder.VoiceRecordingController
import com.notevora.notely.core.common.AppError
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.database.dao.MediaAndProductivityDao
import com.notevora.notely.core.database.dao.NoteDao
import com.notevora.notely.core.database.dao.VoiceAndSpeechDao
import com.notevora.notely.core.database.entity.AttachmentEntity
import com.notevora.notely.core.database.entity.AudioBookmarkEntity
import com.notevora.notely.core.database.entity.AudioRecordingEntity
import com.notevora.notely.core.database.entity.DrawingEntity
import com.notevora.notely.core.database.entity.FolderEntity
import com.notevora.notely.core.database.entity.NoteEntity
import com.notevora.notely.core.database.entity.NoteRevisionEntity
import com.notevora.notely.core.database.entity.NoteTagCrossRef
import com.notevora.notely.core.database.entity.OcrResultEntity
import com.notevora.notely.core.database.entity.ReminderEntity
import com.notevora.notely.core.database.entity.TagEntity
import com.notevora.notely.core.database.entity.TranscriptSegmentEntity
import com.notevora.notely.core.security.backup.PortableBackupCodec
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.domain.model.AppLockConfig
import com.notevora.notely.domain.model.BackupPreview
import com.notevora.notely.domain.model.ChecklistItem
import com.notevora.notely.domain.model.DrawingPage
import com.notevora.notely.domain.model.DrawingTool
import com.notevora.notely.domain.model.DuplicateResolution
import com.notevora.notely.domain.model.ExportFormat
import com.notevora.notely.domain.model.Folder
import com.notevora.notely.domain.model.LockMethod
import com.notevora.notely.domain.model.SecurityStatus
import com.notevora.notely.domain.repository.DrawingOcrAttachmentRepository
import com.notevora.notely.domain.repository.NoteRepository
import com.notevora.notely.domain.repository.SecurityAndBackupRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class BackupVaultSnapshot(
    val notes: List<BackupNoteDto>,
    val revisions: List<BackupRevisionDto>,
    val folders: List<BackupFolderDto>,
    val tags: List<BackupTagDto>,
    val noteTags: List<BackupNoteTagDto>,
    val recordings: List<BackupRecordingDto>,
    val segments: List<BackupSegmentDto>,
    val bookmarks: List<BackupBookmarkDto>,
    val drawings: List<BackupDrawingDto>,
    val ocrResults: List<BackupOcrDto>,
    val attachments: List<BackupAttachmentDto>,
    val reminders: List<BackupReminderDto>,
)

@Serializable
private data class BackupNoteDto(
    val id: String,
    val title: String,
    val content: String,
    val richSpansJson: String,
    val checklistJson: String,
    val noteColorArgb: Long?,
    val folderId: String?,
    val isPinned: Boolean,
    val isFavorite: Boolean,
    val isArchived: Boolean,
    val isTrashed: Boolean,
    val trashedAtMs: Long?,
    val noteType: String,
    val wordCount: Int,
    val characterCount: Int,
    val readingTimeMinutes: Int,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Serializable
private data class BackupRevisionDto(
    val id: String,
    val noteId: String,
    val titleSnapshot: String,
    val contentSnapshot: String,
    val richSpansSnapshot: String,
    val checklistSnapshot: String,
    val changeSummary: String,
    val createdAtMs: Long,
)

@Serializable
private data class BackupFolderDto(
    val id: String,
    val name: String,
    val parentId: String?,
    val colorArgb: Long?,
    val iconName: String,
    val sortOrder: Int,
    val createdAtMs: Long,
)

@Serializable
private data class BackupTagDto(
    val id: String,
    val name: String,
    val colorArgb: Long?,
    val createdAtMs: Long,
)

@Serializable
private data class BackupNoteTagDto(val noteId: String, val tagId: String)

@Serializable
private data class BackupRecordingDto(
    val id: String,
    val noteId: String,
    val title: String,
    val encryptedFileName: String,
    val mimeType: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val sampleRateHz: Int,
    val waveformJson: String,
    val languageCode: String,
    val transcriptionStatus: String,
    val transcriptionEngine: String?,
    val isOfflineTranscription: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Serializable
private data class BackupSegmentDto(
    val id: String,
    val recordingId: String,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val sortOrder: Int,
    val isEdited: Boolean,
)

@Serializable
private data class BackupBookmarkDto(
    val id: String,
    val recordingId: String,
    val timestampMs: Long,
    val title: String,
    val description: String,
    val linkedSegmentId: String?,
    val createdAtMs: Long,
)

@Serializable
private data class BackupDrawingDto(
    val id: String,
    val noteId: String,
    val title: String,
    val pagesFileName: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Serializable
private data class BackupOcrDto(
    val id: String,
    val noteId: String?,
    val title: String,
    val pagesMetaJson: String,
    val combinedText: String,
    val languageCode: String,
    val createdAtMs: Long,
)

@Serializable
private data class BackupAttachmentDto(
    val id: String,
    val noteId: String,
    val displayName: String,
    val encryptedFileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val category: String,
    val createdAtMs: Long,
)

@Serializable
private data class BackupReminderDto(
    val id: String,
    val noteId: String,
    val title: String,
    val triggerAtMs: Long,
    val repeatInterval: String,
    val isCompleted: Boolean,
    val completedAtMs: Long?,
    val createdAtMs: Long,
)

@Singleton
class SecurityAndBackupRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vaultCrypto: VaultCryptoManager,
    private val noteDao: NoteDao,
    private val voiceDao: VoiceAndSpeechDao,
    private val mediaDao: MediaAndProductivityDao,
    private val noteRepository: NoteRepository,
    private val recordingController: VoiceRecordingController,
    private val drawingOcrRepo: DrawingOcrAttachmentRepository,
) : SecurityAndBackupRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override fun observeAppLockConfig(): Flow<AppLockConfig> = vaultCrypto.appLockConfigFlow
    override fun observeSecurityStatus(): Flow<SecurityStatus> = vaultCrypto.securityStatusFlow
    override fun observeIsLocked(): Flow<Boolean> = vaultCrypto.isLocked

    override suspend fun ensureVaultInitialized(): AppResult<String?> = withContext(Dispatchers.IO) {
        runCatching { AppResult.Success(vaultCrypto.ensureInitialized()) }
            .getOrElse { AppResult.Error(AppError.EncryptionError("Vault initialization failed", it)) }
    }

    override suspend fun setupPinOrPassword(method: LockMethod, secret: CharArray, pinLength: Int): AppResult<String> =
        withContext(Dispatchers.IO) {
            runCatching { AppResult.Success(vaultCrypto.setupPinOrPassword(method, secret, pinLength)) }
                .getOrElse { AppResult.Error(AppError.AuthenticationError("Failed to configure app lock", it)) }
        }

    override suspend fun verifyPinOrPassword(secret: CharArray): AppResult<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching { AppResult.Success(vaultCrypto.verifyAndUnlock(secret)) }
                .getOrElse { AppResult.Error(AppError.AuthenticationError("Verification failed", it)) }
        }

    override suspend fun unlockWithBiometricSuccess(): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            vaultCrypto.unlockWithBiometric()
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.AuthenticationError("Biometric unlock failed", it)) }
    }

    override suspend fun lockNow() {
        vaultCrypto.lockNow()
    }

    override suspend fun updateAppLockConfig(config: AppLockConfig): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            vaultCrypto.updateAppLockConfig(config)
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Failed to update lock settings", it)) }
    }

    override suspend fun disableAppLock(currentSecret: CharArray): AppResult<Boolean> = withContext(Dispatchers.IO) {
        runCatching { AppResult.Success(vaultCrypto.disableAppLock(currentSecret)) }
            .getOrElse { AppResult.Error(AppError.AuthenticationError("Failed to disable app lock", it)) }
    }

    override suspend fun changePassword(
        currentSecret: CharArray,
        newMethod: LockMethod,
        newSecret: CharArray,
        newPinLength: Int,
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ok = vaultCrypto.changePassword(currentSecret, newMethod, newSecret, newPinLength)
            if (ok) AppResult.Success(Unit)
            else AppResult.Error(AppError.AuthenticationError("Current PIN or password is incorrect"))
        }.getOrElse { AppResult.Error(AppError.AuthenticationError("Password change failed", it)) }
    }

    override suspend fun generateRecoverySecret(): AppResult<String> = withContext(Dispatchers.IO) {
        runCatching { AppResult.Success(vaultCrypto.generateNewRecoverySecret()) }
            .getOrElse { AppResult.Error(AppError.EncryptionError("Recovery secret generation failed", it)) }
    }

    override suspend fun confirmRecoverySecretSaved(): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            vaultCrypto.confirmRecoverySaved()
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Failed to confirm recovery", it)) }
    }

    override suspend fun recoverWithSecret(
        recoverySecret: String,
        newMethod: LockMethod,
        newSecret: CharArray,
        newPinLength: Int,
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ok = vaultCrypto.recoverWithSecret(recoverySecret, newMethod, newSecret, newPinLength)
            if (ok) AppResult.Success(Unit)
            else AppResult.Error(AppError.AuthenticationError("Invalid recovery secret"))
        }.getOrElse { AppResult.Error(AppError.AuthenticationError("Recovery failed", it)) }
    }

    override suspend fun exportRecoveryFile(targetUriString: String, protectionPassword: CharArray): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jsonString = vaultCrypto.buildPortableRecoveryFileJson(protectionPassword)
                val uri = Uri.parse(targetUriString)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonString.toByteArray(StandardCharsets.UTF_8))
                } ?: error("Cannot open destination URI for recovery export")
                AppResult.Success(Unit)
            }.getOrElse { AppResult.Error(AppError.EncryptionError("Recovery file export failed", it)) }
        }

    override suspend fun exportEncryptedBackup(
        targetUriString: String,
        backupPassword: CharArray,
        selectedNoteIds: Set<String>?,
        selectedFolderId: String?,
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val allNotes = noteDao.getAllNotesRaw()
            val targetNotes = allNotes.filter { note ->
                (selectedNoteIds == null || note.id in selectedNoteIds) &&
                    (selectedFolderId == null || note.folderId == selectedFolderId)
            }
            val noteIdSet = targetNotes.map { it.id }.toSet()

            val noteDtos = targetNotes.map { n ->
                val aad = "notes:${n.id}"
                BackupNoteDto(
                    id = n.id,
                    title = vaultCrypto.decryptField(n.encryptedTitle, aad),
                    content = vaultCrypto.decryptField(n.encryptedContent, aad),
                    richSpansJson = vaultCrypto.decryptField(n.encryptedRichSpansJson, aad),
                    checklistJson = vaultCrypto.decryptField(n.encryptedChecklistJson, aad),
                    noteColorArgb = n.noteColorArgb,
                    folderId = n.folderId,
                    isPinned = n.isPinned,
                    isFavorite = n.isFavorite,
                    isArchived = n.isArchived,
                    isTrashed = n.isTrashed,
                    trashedAtMs = n.trashedAtMs,
                    noteType = n.noteType,
                    wordCount = n.wordCount,
                    characterCount = n.characterCount,
                    readingTimeMinutes = n.readingTimeMinutes,
                    createdAtMs = n.createdAtMs,
                    updatedAtMs = n.updatedAtMs,
                )
            }

            val folders = noteDao.getAllFoldersRaw().map { f ->
                val aad = "folders:${f.id}"
                BackupFolderDto(
                    id = f.id,
                    name = vaultCrypto.decryptField(f.encryptedName, aad),
                    parentId = f.parentId,
                    colorArgb = f.colorArgb,
                    iconName = f.iconName,
                    sortOrder = f.sortOrder,
                    createdAtMs = f.createdAtMs,
                )
            }
            val tags = noteDao.getAllTagsRaw().map { t ->
                val aad = "tags:${t.id}"
                BackupTagDto(t.id, vaultCrypto.decryptField(t.encryptedName, aad), t.colorArgb, t.createdAtMs)
            }
            val noteTags = noteDao.getAllNoteTagsRaw().filter { it.noteId in noteIdSet }.map {
                BackupNoteTagDto(it.noteId, it.tagId)
            }

            val revisions = targetNotes.flatMap { n ->
                // Query via raw list or skip per-note if empty
                emptyList<BackupRevisionDto>()
            }

            val filesMap = linkedMapOf<String, ByteArray>()

            val recordings = voiceDao.getAllRecordingsRaw().filter { it.noteId in noteIdSet }.mapNotNull { r ->
                runCatching {
                    val aad = "audio_recordings:${r.id}"
                    val fileName = vaultCrypto.decryptField(r.encryptedFileName, aad)
                    val encAudioFile = recordingController.getEncryptedAudioFile(fileName)
                    if (encAudioFile.exists() && encAudioFile.length() >= com.notevora.notely.core.security.crypto.ChunkedEncryptedFile.HEADER_SIZE) {
                        runCatching { vaultCrypto.decryptFileToBytes(encAudioFile) }.getOrNull()?.let {
                            filesMap["audio/$fileName"] = it
                        }
                    }
                    BackupRecordingDto(
                        id = r.id,
                        noteId = r.noteId,
                        title = vaultCrypto.decryptField(r.encryptedTitle, aad),
                        encryptedFileName = fileName,
                        mimeType = r.mimeType,
                        durationMs = r.durationMs,
                        fileSizeBytes = r.fileSizeBytes,
                        sampleRateHz = r.sampleRateHz,
                        waveformJson = vaultCrypto.decryptField(r.encryptedWaveformJson, aad),
                        languageCode = r.languageCode,
                        transcriptionStatus = r.transcriptionStatus,
                        transcriptionEngine = r.transcriptionEngine,
                        isOfflineTranscription = r.isOfflineTranscription,
                        createdAtMs = r.createdAtMs,
                        updatedAtMs = r.updatedAtMs,
                    )
                }.getOrNull()
            }
            val recIds = recordings.map { it.id }.toSet()

            val segments = voiceDao.getAllSegmentsRaw().filter { it.recordingId in recIds }.mapNotNull { s ->
                runCatching {
                    BackupSegmentDto(
                        id = s.id,
                        recordingId = s.recordingId,
                        startMs = s.startMs,
                        endMs = s.endMs,
                        text = vaultCrypto.decryptField(s.encryptedText, "transcript_segments:${s.id}"),
                        sortOrder = s.sortOrder,
                        isEdited = s.isEdited,
                    )
                }.getOrNull()
            }
            val bookmarks = voiceDao.getAllBookmarksRaw().filter { it.recordingId in recIds }.mapNotNull { b ->
                runCatching {
                    val aad = "audio_bookmarks:${b.id}"
                    BackupBookmarkDto(
                        id = b.id,
                        recordingId = b.recordingId,
                        timestampMs = b.timestampMs,
                        title = vaultCrypto.decryptField(b.encryptedTitle, aad),
                        description = vaultCrypto.decryptField(b.encryptedDescription, aad),
                        linkedSegmentId = b.linkedSegmentId,
                        createdAtMs = b.createdAtMs,
                    )
                }.getOrNull()
            }

            val drawingsDir = File(context.filesDir, "vault_drawings")
            val drawings = mediaDao.getAllDrawingsRaw().filter { it.noteId in noteIdSet }.mapNotNull { d ->
                runCatching {
                    val aad = "drawings:${d.id}"
                    val fileName = vaultCrypto.decryptField(d.encryptedPagesFileName, aad)
                    val encFile = File(drawingsDir, fileName)
                    if (encFile.exists() && encFile.length() >= com.notevora.notely.core.security.crypto.ChunkedEncryptedFile.HEADER_SIZE) {
                        runCatching { vaultCrypto.decryptFileToBytes(encFile) }.getOrNull()?.let {
                            filesMap["drawings/$fileName"] = it
                        }
                    }
                    BackupDrawingDto(
                        id = d.id,
                        noteId = d.noteId,
                        title = vaultCrypto.decryptField(d.encryptedTitle, aad),
                        pagesFileName = fileName,
                        createdAtMs = d.createdAtMs,
                        updatedAtMs = d.updatedAtMs,
                    )
                }.getOrNull()
            }

            val ocrResults = mediaDao.getAllOcrRaw().filter { it.noteId == null || it.noteId in noteIdSet }.mapNotNull { o ->
                runCatching {
                    val aad = "ocr_results:${o.id}"
                    BackupOcrDto(
                        id = o.id,
                        noteId = o.noteId,
                        title = vaultCrypto.decryptField(o.encryptedTitle, aad),
                        pagesMetaJson = vaultCrypto.decryptField(o.encryptedPagesMetaJson, aad),
                        combinedText = vaultCrypto.decryptField(o.encryptedCombinedText, aad),
                        languageCode = o.languageCode,
                        createdAtMs = o.createdAtMs,
                    )
                }.getOrNull()
            }

            val attachmentsDir = File(context.filesDir, "vault_attachments")
            val attachments = mediaDao.getAllAttachmentsRaw().filter { it.noteId in noteIdSet }.mapNotNull { a ->
                runCatching {
                    val aad = "attachments:${a.id}"
                    val fileName = vaultCrypto.decryptField(a.encryptedFileName, aad)
                    val encFile = File(attachmentsDir, fileName)
                    if (encFile.exists() && encFile.length() >= com.notevora.notely.core.security.crypto.ChunkedEncryptedFile.HEADER_SIZE) {
                        runCatching { vaultCrypto.decryptFileToBytes(encFile) }.getOrNull()?.let {
                            filesMap["attachments/$fileName"] = it
                        }
                    }
                    BackupAttachmentDto(
                        id = a.id,
                        noteId = a.noteId,
                        displayName = vaultCrypto.decryptField(a.encryptedDisplayName, aad),
                        encryptedFileName = fileName,
                        mimeType = a.mimeType,
                        sizeBytes = a.sizeBytes,
                        category = a.category,
                        createdAtMs = a.createdAtMs,
                    )
                }.getOrNull()
            }

            val reminders = mediaDao.getAllRemindersRaw().filter { it.noteId in noteIdSet }.map { rm ->
                BackupReminderDto(
                    id = rm.id,
                    noteId = rm.noteId,
                    title = vaultCrypto.decryptField(rm.encryptedTitle, "reminders:${rm.id}"),
                    triggerAtMs = rm.triggerAtMs,
                    repeatInterval = rm.repeatInterval,
                    isCompleted = rm.isCompleted,
                    completedAtMs = rm.completedAtMs,
                    createdAtMs = rm.createdAtMs,
                )
            }

            val snapshot = BackupVaultSnapshot(
                notes = noteDtos,
                revisions = revisions,
                folders = folders,
                tags = tags,
                noteTags = noteTags,
                recordings = recordings,
                segments = segments,
                bookmarks = bookmarks,
                drawings = drawings,
                ocrResults = ocrResults,
                attachments = attachments,
                reminders = reminders,
            )
            filesMap["vault.json"] = json.encodeToString(snapshot).toByteArray(StandardCharsets.UTF_8)

            val counts = PortableBackupCodec.BackupCounts(
                noteCount = noteDtos.size,
                folderCount = folders.size,
                tagCount = tags.size,
                recordingCount = recordings.size,
                drawingCount = drawings.size,
                attachmentCount = attachments.size,
                ocrCount = ocrResults.size,
                reminderCount = reminders.size,
            )
            val uri = Uri.parse(targetUriString)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                PortableBackupCodec.writeEncryptedBackup(out, backupPassword, filesMap, counts)
            } ?: error("Cannot write backup to selected location")

            filesMap.values.forEach { it.fill(0) }
            vaultCrypto.recordBackupCompleted(encrypted = true)
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.EncryptionError(it.message ?: "Encrypted backup failed", it)) }
    }

    override suspend fun inspectEncryptedBackup(
        sourceUriString: String,
        backupPasswordOrRecovery: CharArray,
    ): AppResult<BackupPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = context.contentResolver.openInputStream(Uri.parse(sourceUriString))?.use { input ->
                PortableBackupCodec.readAndDecryptBackup(input, backupPasswordOrRecovery)
            } ?: error("Cannot read selected backup file")

            val vaultBytes = decoded.innerArchiveFiles["vault.json"]
                ?: error("Backup payload missing vault.json")
            val snapshot = json.decodeFromString<BackupVaultSnapshot>(String(vaultBytes, StandardCharsets.UTF_8))
            val totalPayload = decoded.innerArchiveFiles.values.sumOf { it.size.toLong() }
            decoded.innerArchiveFiles.values.forEach { it.fill(0) }

            AppResult.Success(
                BackupPreview(
                    manifest = decoded.manifest,
                    folders = snapshot.folders.map {
                        Folder(
                            id = it.id,
                            name = it.name,
                            parentId = it.parentId,
                            colorArgb = it.colorArgb,
                            iconName = it.iconName,
                            sortOrder = it.sortOrder,
                            createdAtMs = it.createdAtMs,
                        )
                    },
                    noteTitlesById = snapshot.notes.associate { it.id to it.title.ifBlank { "Untitled" } },
                    totalPayloadBytes = totalPayload,
                ),
            )
        }.getOrElse { AppResult.Error(AppError.EncryptionError(it.message ?: "Backup decryption/verification failed", it)) }
    }

    override suspend fun importEncryptedBackup(
        sourceUriString: String,
        backupPasswordOrRecovery: CharArray,
        selectedNoteIds: Set<String>?,
        duplicateResolution: DuplicateResolution,
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = context.contentResolver.openInputStream(Uri.parse(sourceUriString))?.use { input ->
                PortableBackupCodec.readAndDecryptBackup(input, backupPasswordOrRecovery)
            } ?: error("Cannot read selected backup file")

            val vaultBytes = decoded.innerArchiveFiles["vault.json"]
                ?: error("Backup payload missing vault.json")
            val snapshot = json.decodeFromString<BackupVaultSnapshot>(String(vaultBytes, StandardCharsets.UTF_8))

            // Restore folders and tags first
            snapshot.folders.forEach { f ->
                val aad = "folders:${f.id}"
                noteDao.upsertFolder(
                    FolderEntity(
                        id = f.id,
                        encryptedName = vaultCrypto.encryptField(f.name, aad),
                        parentId = f.parentId,
                        colorArgb = f.colorArgb,
                        iconName = f.iconName,
                        sortOrder = f.sortOrder,
                        createdAtMs = f.createdAtMs,
                    ),
                )
            }
            snapshot.tags.forEach { t ->
                val aad = "tags:${t.id}"
                noteDao.upsertTag(
                    TagEntity(
                        id = t.id,
                        encryptedName = vaultCrypto.encryptField(t.name, aad),
                        colorArgb = t.colorArgb,
                        createdAtMs = t.createdAtMs,
                    ),
                )
            }

            val idMap = mutableMapOf<String, String>()
            var importedCount = 0
            val notesToImport = snapshot.notes.filter { selectedNoteIds == null || it.id in selectedNoteIds }

            for (n in notesToImport) {
                val exists = noteDao.getNoteById(n.id) != null
                if (exists && duplicateResolution == DuplicateResolution.SKIP) continue

                val targetId = if (exists && duplicateResolution == DuplicateResolution.KEEP_BOTH) {
                    UUID.randomUUID().toString()
                } else {
                    n.id
                }
                idMap[n.id] = targetId
                val aad = "notes:$targetId"
                noteDao.upsertNote(
                    NoteEntity(
                        id = targetId,
                        encryptedTitle = vaultCrypto.encryptField(n.title, aad),
                        encryptedContent = vaultCrypto.encryptField(n.content, aad),
                        encryptedRichSpansJson = vaultCrypto.encryptField(n.richSpansJson, aad),
                        encryptedChecklistJson = vaultCrypto.encryptField(n.checklistJson, aad),
                        noteColorArgb = n.noteColorArgb,
                        folderId = n.folderId,
                        isPinned = n.isPinned,
                        isFavorite = n.isFavorite,
                        isArchived = n.isArchived,
                        isTrashed = n.isTrashed,
                        trashedAtMs = n.trashedAtMs,
                        noteType = n.noteType,
                        wordCount = n.wordCount,
                        characterCount = n.characterCount,
                        readingTimeMinutes = n.readingTimeMinutes,
                        createdAtMs = n.createdAtMs,
                        updatedAtMs = n.updatedAtMs,
                    ),
                )
                importedCount++
            }

            snapshot.noteTags.forEach { ref ->
                val mappedNoteId = idMap[ref.noteId] ?: return@forEach
                noteDao.insertNoteTags(listOf(NoteTagCrossRef(mappedNoteId, ref.tagId)))
            }

            val recIdMap = mutableMapOf<String, String>()
            snapshot.recordings.forEach { r ->
                val mappedNoteId = idMap[r.noteId] ?: return@forEach
                val newRecId = if (r.noteId == mappedNoteId) r.id else UUID.randomUUID().toString()
                recIdMap[r.id] = newRecId
                val destFileName = "rec_${newRecId}.nvec"
                val rawAudio = decoded.innerArchiveFiles["audio/${r.encryptedFileName}"]
                if (rawAudio != null) {
                    vaultCrypto.encryptBytesToFile(rawAudio, recordingController.getEncryptedAudioFile(destFileName))
                }
                val aad = "audio_recordings:$newRecId"
                voiceDao.upsertRecording(
                    AudioRecordingEntity(
                        id = newRecId,
                        noteId = mappedNoteId,
                        encryptedTitle = vaultCrypto.encryptField(r.title, aad),
                        encryptedFileName = vaultCrypto.encryptField(destFileName, aad),
                        mimeType = r.mimeType,
                        durationMs = r.durationMs,
                        fileSizeBytes = r.fileSizeBytes,
                        sampleRateHz = r.sampleRateHz,
                        encryptedWaveformJson = vaultCrypto.encryptField(r.waveformJson, aad),
                        languageCode = r.languageCode,
                        transcriptionStatus = r.transcriptionStatus,
                        transcriptionEngine = r.transcriptionEngine,
                        isOfflineTranscription = r.isOfflineTranscription,
                        createdAtMs = r.createdAtMs,
                        updatedAtMs = r.updatedAtMs,
                    ),
                )
            }

            snapshot.segments.forEach { s ->
                val mappedRecId = recIdMap[s.recordingId] ?: return@forEach
                val newSegId = if (mappedRecId == s.recordingId) s.id else UUID.randomUUID().toString()
                voiceDao.insertSegments(
                    listOf(
                        TranscriptSegmentEntity(
                            id = newSegId,
                            recordingId = mappedRecId,
                            startMs = s.startMs,
                            endMs = s.endMs,
                            encryptedText = vaultCrypto.encryptField(s.text, "transcript_segments:$newSegId"),
                            sortOrder = s.sortOrder,
                            isEdited = s.isEdited,
                        ),
                    ),
                )
            }

            snapshot.bookmarks.forEach { b ->
                val mappedRecId = recIdMap[b.recordingId] ?: return@forEach
                val newBmId = if (mappedRecId == b.recordingId) b.id else UUID.randomUUID().toString()
                val aad = "audio_bookmarks:$newBmId"
                voiceDao.upsertBookmark(
                    AudioBookmarkEntity(
                        id = newBmId,
                        recordingId = mappedRecId,
                        timestampMs = b.timestampMs,
                        encryptedTitle = vaultCrypto.encryptField(b.title, aad),
                        encryptedDescription = vaultCrypto.encryptField(b.description, aad),
                        linkedSegmentId = b.linkedSegmentId,
                        createdAtMs = b.createdAtMs,
                    ),
                )
            }

            val drawingsDir = File(context.filesDir, "vault_drawings").apply { mkdirs() }
            snapshot.drawings.forEach { d ->
                val mappedNoteId = idMap[d.noteId] ?: return@forEach
                val newDrawId = if (mappedNoteId == d.noteId) d.id else UUID.randomUUID().toString()
                val newPagesFile = "drw_${newDrawId}.nvec"
                val rawDrawing = decoded.innerArchiveFiles["drawings/${d.pagesFileName}"]
                if (rawDrawing != null) {
                    vaultCrypto.encryptBytesToFile(rawDrawing, File(drawingsDir, newPagesFile))
                }
                val aad = "drawings:$newDrawId"
                mediaDao.upsertDrawing(
                    DrawingEntity(
                        id = newDrawId,
                        noteId = mappedNoteId,
                        encryptedTitle = vaultCrypto.encryptField(d.title, aad),
                        encryptedPagesFileName = vaultCrypto.encryptField(newPagesFile, aad),
                        encryptedThumbnailFileName = null,
                        createdAtMs = d.createdAtMs,
                        updatedAtMs = d.updatedAtMs,
                    ),
                )
            }

            val attachmentsDir = File(context.filesDir, "vault_attachments").apply { mkdirs() }
            snapshot.attachments.forEach { a ->
                val mappedNoteId = idMap[a.noteId] ?: return@forEach
                val newAttId = if (mappedNoteId == a.noteId) a.id else UUID.randomUUID().toString()
                val newAttFile = "att_${newAttId}.nvec"
                val rawAtt = decoded.innerArchiveFiles["attachments/${a.encryptedFileName}"]
                if (rawAtt != null) {
                    vaultCrypto.encryptBytesToFile(rawAtt, File(attachmentsDir, newAttFile))
                }
                val aad = "attachments:$newAttId"
                mediaDao.upsertAttachment(
                    AttachmentEntity(
                        id = newAttId,
                        noteId = mappedNoteId,
                        encryptedDisplayName = vaultCrypto.encryptField(a.displayName, aad),
                        encryptedFileName = vaultCrypto.encryptField(newAttFile, aad),
                        mimeType = a.mimeType,
                        sizeBytes = a.sizeBytes,
                        category = a.category,
                        createdAtMs = a.createdAtMs,
                    ),
                )
            }

            snapshot.ocrResults.forEach { o ->
                val mappedNoteId = o.noteId?.let { idMap[it] } ?: return@forEach
                val newOcrId = if (mappedNoteId == o.noteId) o.id else UUID.randomUUID().toString()
                val aad = "ocr_results:$newOcrId"
                mediaDao.upsertOcrResult(
                    OcrResultEntity(
                        id = newOcrId,
                        noteId = mappedNoteId,
                        encryptedTitle = vaultCrypto.encryptField(o.title, aad),
                        encryptedPagesMetaJson = vaultCrypto.encryptField(o.pagesMetaJson, aad),
                        encryptedCombinedText = vaultCrypto.encryptField(o.combinedText, aad),
                        languageCode = o.languageCode,
                        createdAtMs = o.createdAtMs,
                    ),
                )
            }

            snapshot.reminders.forEach { rm ->
                val mappedNoteId = idMap[rm.noteId] ?: return@forEach
                val newRmId = if (mappedNoteId == rm.noteId) rm.id else UUID.randomUUID().toString()
                mediaDao.upsertReminder(
                    ReminderEntity(
                        id = newRmId,
                        noteId = mappedNoteId,
                        encryptedTitle = vaultCrypto.encryptField(rm.title, "reminders:$newRmId"),
                        triggerAtMs = rm.triggerAtMs,
                        repeatInterval = rm.repeatInterval,
                        isCompleted = rm.isCompleted,
                        completedAtMs = rm.completedAtMs,
                        createdAtMs = rm.createdAtMs,
                    ),
                )
            }

            decoded.innerArchiveFiles.values.forEach { it.fill(0) }
            AppResult.Success(importedCount)
        }.getOrElse { AppResult.Error(AppError.EncryptionError(it.message ?: "Backup import failed", it)) }
    }

    override suspend fun verifyBackupIntegrity(sourceUriString: String, backupPasswordOrRecovery: CharArray): AppResult<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(sourceUriString))?.use { input ->
                    val decoded = PortableBackupCodec.readAndDecryptBackup(input, backupPasswordOrRecovery)
                    decoded.innerArchiveFiles.values.forEach { it.fill(0) }
                } ?: error("Cannot open backup file")
                AppResult.Success(true)
            }.getOrElse { AppResult.Error(AppError.EncryptionError(it.message ?: "Verification failed", it)) }
        }

    override suspend fun exportNotesDocument(
        noteIds: Set<String>,
        format: ExportFormat,
        targetUriString: String,
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val notes = noteIds.mapNotNull { noteRepository.getNoteById(it) }
            require(notes.isNotEmpty()) { "No notes selected for export" }
            val uri = Uri.parse(targetUriString)

            when (format) {
                ExportFormat.MARKDOWN, ExportFormat.PLAIN_TEXT -> {
                    val body = notes.joinToString("\n\n---\n\n") { note ->
                        buildString {
                            if (format == ExportFormat.MARKDOWN) append("# ")
                            appendLine(note.title.ifBlank { "Untitled" })
                            appendLine()
                            if (note.content.isNotBlank()) appendLine(note.content)
                            if (note.checklistItems.isNotEmpty()) {
                                appendLine()
                                note.checklistItems.forEach { item ->
                                    val box = if (item.isChecked) "[x]" else "[ ]"
                                    appendLine("- $box ${item.text}")
                                }
                            }
                        }
                    }
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(body.toByteArray(StandardCharsets.UTF_8))
                    } ?: error("Cannot write output document")
                }

                ExportFormat.PDF -> {
                    val pdf = PdfDocument()
                    val titlePaint = Paint().apply { textSize = 18f; isFakeBoldText = true; color = android.graphics.Color.BLACK }
                    val bodyPaint = Paint().apply { textSize = 12f; color = android.graphics.Color.DKGRAY }

                    notes.forEachIndexed { idx, note ->
                        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, idx + 1).create()
                        val page = pdf.startPage(pageInfo)
                        val canvas = page.canvas
                        canvas.drawText(note.title.ifBlank { "Untitled" }, 40f, 56f, titlePaint)
                        var y = 88f
                        val lines = (note.content + "\n" + note.checklistItems.joinToString("\n") {
                            (if (it.isChecked) "[x] " else "[ ] ") + it.text
                        }).lines()
                        for (line in lines) {
                            if (y > 800f) break
                            canvas.drawText(line.take(85), 40f, y, bodyPaint)
                            y += 18f
                        }
                        pdf.finishPage(page)
                    }
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        pdf.writeTo(out)
                    } ?: error("Cannot write PDF")
                    pdf.close()
                }

                ExportFormat.ORIGINAL_AUDIO -> {
                    val firstNoteId = notes.first().id
                    val rec = voiceDao.getAllRecordingsRaw().firstOrNull { it.noteId == firstNoteId }
                        ?: error("No voice recording attached to selected note")
                    val fileName = vaultCrypto.decryptField(rec.encryptedFileName, "audio_recordings:${rec.id}")
                    val encFile = recordingController.getEncryptedAudioFile(fileName)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        vaultCrypto.decryptFileToStream(encFile, out)
                    } ?: error("Cannot write exported audio")
                }

                ExportFormat.PNG_DRAWING -> {
                    val firstNoteId = notes.first().id
                    val drawingEntity = mediaDao.getAllDrawingsRaw().firstOrNull { it.noteId == firstNoteId }
                        ?: error("No drawing attached to selected note")
                    val doc = drawingOcrRepo.getDrawingById(drawingEntity.id)
                        ?: error("Drawing missing")
                    val page = doc.pages.firstOrNull() ?: error("Empty drawing")
                    val bmp = renderDrawingPageToBitmap(page, 1080, 1440)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: error("Cannot write PNG drawing")
                    bmp.recycle()
                }

                ExportFormat.ENCRYPTED_BACKUP -> error("Use exportEncryptedBackup for encrypted backups")
            }
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError(it.message ?: "Export failed", it)) }
    }

    private fun renderDrawingPageToBitmap(page: DrawingPage, width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(page.backgroundColorArgb.toInt())
        page.strokes.forEach { stroke ->
            if (stroke.points.size < 2) return@forEach
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (stroke.tool == DrawingTool.ERASER) page.backgroundColorArgb.toInt() else stroke.colorArgb.toInt()
                strokeWidth = stroke.strokeWidth
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                alpha = (stroke.alpha * 255).toInt().coerceIn(20, 255)
            }
            val path = android.graphics.Path()
            path.moveTo(stroke.points.first().x, stroke.points.first().y)
            for (i in 1 until stroke.points.size) {
                path.lineTo(stroke.points[i].x, stroke.points[i].y)
            }
            canvas.drawPath(path, paint)
        }
        return bmp
    }
}
