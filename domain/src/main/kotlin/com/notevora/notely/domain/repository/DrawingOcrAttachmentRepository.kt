package com.notevora.notely.domain.repository

import com.notevora.notely.core.common.AppResult
import com.notevora.notely.domain.model.AttachmentItem
import com.notevora.notely.domain.model.DrawingDocument
import com.notevora.notely.domain.model.OcrScanResult
import com.notevora.notely.domain.model.UrlPreviewMetadata
import kotlinx.coroutines.flow.Flow
import java.io.File

interface DrawingOcrAttachmentRepository {
    fun observeDrawingsForNote(noteId: String): Flow<List<DrawingDocument>>
    fun observeAllDrawings(): Flow<List<DrawingDocument>>
    suspend fun getDrawingById(drawingId: String): DrawingDocument?
    suspend fun saveDrawing(drawing: DrawingDocument): AppResult<DrawingDocument>
    suspend fun deleteDrawing(drawingId: String): AppResult<Unit>

    fun observeOcrResultsForNote(noteId: String): Flow<List<OcrScanResult>>
    fun observeAllOcrResults(): Flow<List<OcrScanResult>>
    suspend fun saveOcrResult(result: OcrScanResult): AppResult<OcrScanResult>
    suspend fun deleteOcrResult(resultId: String): AppResult<Unit>

    fun observeAttachmentsForNote(noteId: String): Flow<List<AttachmentItem>>
    fun observeAllAttachments(): Flow<List<AttachmentItem>>
    suspend fun importAttachmentFromUri(noteId: String, sourceUriString: String): AppResult<AttachmentItem>
    suspend fun importAttachmentBytes(
        noteId: String,
        displayName: String,
        mimeType: String,
        bytes: ByteArray,
    ): AppResult<AttachmentItem>
    suspend fun fetchUrlMetadata(url: String): AppResult<UrlPreviewMetadata>
    suspend fun getEncryptedAttachmentFile(encryptedFileName: String): File
    suspend fun decryptAttachmentToBytes(attachmentId: String): AppResult<ByteArray>
    suspend fun decryptAttachmentToTempFile(attachmentId: String): AppResult<File>
    suspend fun renameAttachment(attachmentId: String, newName: String): AppResult<Unit>
    suspend fun deleteAttachment(attachmentId: String): AppResult<Unit>
    suspend fun exportAttachmentToUri(attachmentId: String, targetUriString: String): AppResult<Unit>
}
