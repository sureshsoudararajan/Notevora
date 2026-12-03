package com.notevora.notely.domain.repository

import com.notevora.notely.core.common.AppResult
import com.notevora.notely.domain.model.AttachmentItem
import com.notevora.notely.domain.model.DrawingDocument
import com.notevora.notely.domain.model.OcrScanResult
import kotlinx.coroutines.flow.Flow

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
    suspend fun renameAttachment(attachmentId: String, newName: String): AppResult<Unit>
    suspend fun deleteAttachment(attachmentId: String): AppResult<Unit>
    suspend fun exportAttachmentToUri(attachmentId: String, targetUriString: String): AppResult<Unit>
}
