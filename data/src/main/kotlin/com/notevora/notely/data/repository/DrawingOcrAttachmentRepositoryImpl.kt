package com.notevora.notely.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.notevora.notely.core.common.AppError
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.database.dao.MediaAndProductivityDao
import com.notevora.notely.core.database.entity.AttachmentEntity
import com.notevora.notely.core.database.entity.DrawingEntity
import com.notevora.notely.core.database.entity.OcrResultEntity
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.domain.model.AttachmentCategory
import com.notevora.notely.domain.model.AttachmentItem
import com.notevora.notely.domain.model.DrawingDocument
import com.notevora.notely.domain.model.DrawingPage
import com.notevora.notely.domain.model.OcrPage
import com.notevora.notely.domain.model.OcrScanResult
import com.notevora.notely.domain.repository.DrawingOcrAttachmentRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class OcrPageMetaDto(
    val id: String,
    val pageIndex: Int,
    val encryptedImageFileName: String,
    val extractedText: String,
    val rotationDegrees: Int,
    val contrastEnhanced: Boolean,
)

@Singleton
class DrawingOcrAttachmentRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaDao: MediaAndProductivityDao,
    private val crypto: VaultCryptoManager,
) : DrawingOcrAttachmentRepository {

    private val json = Json { ignoreUnknownKeys = true }

    private val drawingsDir: File by lazy { File(context.filesDir, "vault_drawings").apply { mkdirs() } }
    private val ocrDir: File by lazy { File(context.filesDir, "vault_ocr").apply { mkdirs() } }
    private val attachmentsDir: File by lazy { File(context.filesDir, "vault_attachments").apply { mkdirs() } }

    fun getEncryptedOcrImageFile(encryptedFileName: String): File = File(ocrDir, encryptedFileName)
    fun getEncryptedAttachmentFile(encryptedFileName: String): File = File(attachmentsDir, encryptedFileName)

    override fun observeDrawingsForNote(noteId: String): Flow<List<DrawingDocument>> =
        combine(mediaDao.observeDrawingsForNote(noteId), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList() else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override fun observeAllDrawings(): Flow<List<DrawingDocument>> =
        combine(mediaDao.observeAllDrawings(), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList() else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override suspend fun getDrawingById(drawingId: String): DrawingDocument? = withContext(Dispatchers.IO) {
        if (crypto.isLocked.value) return@withContext null
        mediaDao.getDrawingById(drawingId)?.let { runCatching { it.toDomain() }.getOrNull() }
    }

    override suspend fun saveDrawing(drawing: DrawingDocument): AppResult<DrawingDocument> = withContext(Dispatchers.IO) {
        runCatching {
            val pagesFileName = "drw_${drawing.id}.nvec"
            val pagesJson = json.encodeToString(drawing.pages).toByteArray(Charsets.UTF_8)
            crypto.encryptBytesToFile(pagesJson, File(drawingsDir, pagesFileName))

            val aad = "drawings:${drawing.id}"
            mediaDao.upsertDrawing(
                DrawingEntity(
                    id = drawing.id,
                    noteId = drawing.noteId,
                    encryptedTitle = crypto.encryptField(drawing.title, aad),
                    encryptedPagesFileName = crypto.encryptField(pagesFileName, aad),
                    encryptedThumbnailFileName = drawing.encryptedThumbnailFileName?.let { crypto.encryptField(it, aad) },
                    createdAtMs = drawing.createdAtMs,
                    updatedAtMs = drawing.updatedAtMs,
                ),
            )
            AppResult.Success(drawing)
        }.getOrElse { AppResult.Error(AppError.EncryptionError("Failed to encrypt drawing", it)) }
    }

    override suspend fun deleteDrawing(drawingId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = mediaDao.getDrawingById(drawingId)
        if (existing != null) {
            runCatching {
                val fileName = crypto.decryptField(existing.encryptedPagesFileName, "drawings:$drawingId")
                File(drawingsDir, fileName).delete()
            }
        }
        mediaDao.deleteDrawing(drawingId)
        AppResult.Success(Unit)
    }

    override fun observeOcrResultsForNote(noteId: String): Flow<List<OcrScanResult>> =
        combine(mediaDao.observeOcrForNote(noteId), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList() else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override fun observeAllOcrResults(): Flow<List<OcrScanResult>> =
        combine(mediaDao.observeAllOcr(), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList() else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override suspend fun saveOcrResult(result: OcrScanResult): AppResult<OcrScanResult> = withContext(Dispatchers.IO) {
        runCatching {
            val aad = "ocr_results:${result.id}"
            val pageDtos = result.pages.map {
                OcrPageMetaDto(
                    id = it.id,
                    pageIndex = it.pageIndex,
                    encryptedImageFileName = it.encryptedImageFileName,
                    extractedText = it.extractedText,
                    rotationDegrees = it.rotationDegrees,
                    contrastEnhanced = it.contrastEnhanced,
                )
            }
            mediaDao.upsertOcrResult(
                OcrResultEntity(
                    id = result.id,
                    noteId = result.noteId,
                    encryptedTitle = crypto.encryptField(result.title, aad),
                    encryptedPagesMetaJson = crypto.encryptField(json.encodeToString(pageDtos), aad),
                    encryptedCombinedText = crypto.encryptField(result.combinedText, aad),
                    languageCode = result.languageCode,
                    createdAtMs = result.createdAtMs,
                ),
            )
            AppResult.Success(result)
        }.getOrElse { AppResult.Error(AppError.EncryptionError("Failed to save OCR result", it)) }
    }

    override suspend fun deleteOcrResult(resultId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        mediaDao.deleteOcrResult(resultId)
        AppResult.Success(Unit)
    }

    override fun observeAttachmentsForNote(noteId: String): Flow<List<AttachmentItem>> =
        combine(mediaDao.observeAttachmentsForNote(noteId), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList() else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override fun observeAllAttachments(): Flow<List<AttachmentItem>> =
        combine(mediaDao.observeAllAttachments(), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList() else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override suspend fun importAttachmentFromUri(noteId: String, sourceUriString: String): AppResult<AttachmentItem> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(sourceUriString)
            val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val displayName = resolveDisplayName(uri) ?: "attachment_${System.currentTimeMillis()}"
            val attachmentId = UUID.randomUUID().toString()
            val encFileName = "att_${attachmentId}.nvec"
            val destFile = File(attachmentsDir, encFileName)

            val plainSize = context.contentResolver.openInputStream(uri)?.use { input ->
                crypto.encryptStreamToFile(input, destFile)
            } ?: error("Cannot open selected attachment")

            val category = when {
                mimeType.startsWith("image/") -> AttachmentCategory.IMAGE
                mimeType == "application/pdf" -> AttachmentCategory.PDF
                mimeType.startsWith("audio/") -> AttachmentCategory.AUDIO
                mimeType.startsWith("text/") || mimeType.contains("document") || mimeType.contains("word") -> AttachmentCategory.DOCUMENT
                else -> AttachmentCategory.OTHER
            }
            val item = AttachmentItem(
                id = attachmentId,
                noteId = noteId,
                displayName = displayName,
                encryptedFileName = encFileName,
                mimeType = mimeType,
                sizeBytes = plainSize,
                category = category,
                createdAtMs = System.currentTimeMillis(),
            )
            val aad = "attachments:$attachmentId"
            mediaDao.upsertAttachment(
                AttachmentEntity(
                    id = item.id,
                    noteId = item.noteId,
                    encryptedDisplayName = crypto.encryptField(item.displayName, aad),
                    encryptedFileName = crypto.encryptField(item.encryptedFileName, aad),
                    mimeType = item.mimeType,
                    sizeBytes = item.sizeBytes,
                    category = item.category.name,
                    createdAtMs = item.createdAtMs,
                ),
            )
            AppResult.Success(item)
        }.getOrElse { AppResult.Error(AppError.StorageError("Attachment import failed", it)) }
    }

    override suspend fun renameAttachment(attachmentId: String, newName: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = mediaDao.getAttachmentById(attachmentId)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Attachment not found"))
        val aad = "attachments:$attachmentId"
        mediaDao.upsertAttachment(existing.copy(encryptedDisplayName = crypto.encryptField(newName, aad)))
        AppResult.Success(Unit)
    }

    override suspend fun deleteAttachment(attachmentId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = mediaDao.getAttachmentById(attachmentId)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Attachment not found"))
        runCatching {
            val fileName = crypto.decryptField(existing.encryptedFileName, "attachments:$attachmentId")
            File(attachmentsDir, fileName).delete()
        }
        mediaDao.deleteAttachment(attachmentId)
        AppResult.Success(Unit)
    }

    override suspend fun exportAttachmentToUri(attachmentId: String, targetUriString: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = mediaDao.getAttachmentById(attachmentId)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Attachment not found"))
        runCatching {
            val fileName = crypto.decryptField(existing.encryptedFileName, "attachments:$attachmentId")
            val encFile = File(attachmentsDir, fileName)
            val uri = Uri.parse(targetUriString)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                crypto.decryptFileToStream(encFile, out)
            } ?: error("Cannot open destination URI")
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.StorageError("Attachment export failed", it)) }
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

    private fun DrawingEntity.toDomain(): DrawingDocument {
        val aad = "drawings:$id"
        val pagesFileName = crypto.decryptField(encryptedPagesFileName, aad)
        val pagesBytes = crypto.decryptFileToBytes(File(drawingsDir, pagesFileName))
        val pages = json.decodeFromString<List<DrawingPage>>(String(pagesBytes, Charsets.UTF_8))
        pagesBytes.fill(0)
        return DrawingDocument(
            id = id,
            noteId = noteId,
            title = crypto.decryptField(encryptedTitle, aad),
            pages = pages,
            encryptedThumbnailFileName = encryptedThumbnailFileName?.let { crypto.decryptField(it, aad) },
            createdAtMs = createdAtMs,
            updatedAtMs = updatedAtMs,
        )
    }

    private fun OcrResultEntity.toDomain(): OcrScanResult {
        val aad = "ocr_results:$id"
        val pagesJson = crypto.decryptField(encryptedPagesMetaJson, aad)
        val dtos = runCatching { json.decodeFromString<List<OcrPageMetaDto>>(pagesJson) }.getOrDefault(emptyList())
        return OcrScanResult(
            id = id,
            noteId = noteId,
            title = crypto.decryptField(encryptedTitle, aad),
            pages = dtos.map {
                OcrPage(
                    id = it.id,
                    pageIndex = it.pageIndex,
                    encryptedImageFileName = it.encryptedImageFileName,
                    extractedText = it.extractedText,
                    rotationDegrees = it.rotationDegrees,
                    contrastEnhanced = it.contrastEnhanced,
                )
            },
            combinedText = crypto.decryptField(encryptedCombinedText, aad),
            languageCode = languageCode,
            createdAtMs = createdAtMs,
        )
    }

    private fun AttachmentEntity.toDomain(): AttachmentItem {
        val aad = "attachments:$id"
        return AttachmentItem(
            id = id,
            noteId = noteId,
            displayName = crypto.decryptField(encryptedDisplayName, aad),
            encryptedFileName = crypto.decryptField(encryptedFileName, aad),
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            category = runCatching { AttachmentCategory.valueOf(category) }.getOrDefault(AttachmentCategory.OTHER),
            createdAtMs = createdAtMs,
        )
    }
}
