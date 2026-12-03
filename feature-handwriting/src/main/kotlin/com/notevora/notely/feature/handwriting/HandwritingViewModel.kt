package com.notevora.notely.feature.handwriting

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.domain.model.DrawingDocument
import com.notevora.notely.domain.model.DrawingPage
import com.notevora.notely.domain.model.DrawingStroke
import com.notevora.notely.domain.model.DrawingTool
import com.notevora.notely.domain.model.Note
import com.notevora.notely.domain.model.NoteType
import com.notevora.notely.domain.repository.DrawingOcrAttachmentRepository
import com.notevora.notely.domain.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

data class HandwritingUiState(
    val drawingId: String = "",
    val noteId: String = "",
    val title: String = "Handwriting Note",
    val pages: List<DrawingPage> = listOf(DrawingPage(id = UUID.randomUUID().toString(), pageIndex = 0)),
    val currentPageIndex: Int = 0,
    val selectedTool: DrawingTool = DrawingTool.PEN,
    val selectedColorArgb: Long = 0xFF1E1E1E,
    val strokeWidth: Float = 8f,
    val stylusOnlyPalmRejection: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class HandwritingViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaRepository: DrawingOcrAttachmentRepository,
    private val noteRepository: NoteRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HandwritingUiState())
    val uiState: StateFlow<HandwritingUiState> = _uiState.asStateFlow()

    private val redoStacksByPage = mutableMapOf<Int, ArrayDeque<DrawingStroke>>()
    private var loadedKey: String? = null

    fun load(noteId: String?, drawingId: String?) {
        val key = "${noteId.orEmpty()}_${drawingId.orEmpty()}"
        if (loadedKey == key) return
        loadedKey = key

        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val resolvedNoteId = if (noteId.isNullOrBlank()) {
                val id = UUID.randomUUID().toString()
                noteRepository.saveNote(
                    Note(
                        id = id,
                        title = "Sketch · ${Formatters.formatDateShort(now)}",
                        content = "",
                        noteType = NoteType.DRAWING,
                        createdAtMs = now,
                        updatedAtMs = now,
                    ),
                    recordRevision = false,
                )
                id
            } else {
                noteId
            }

            val existing = drawingId?.let { mediaRepository.getDrawingById(it) }
            if (existing != null) {
                _uiState.value = HandwritingUiState(
                    drawingId = existing.id,
                    noteId = existing.noteId,
                    title = existing.title,
                    pages = existing.pages.ifEmpty { listOf(DrawingPage(UUID.randomUUID().toString(), 0)) },
                    currentPageIndex = 0,
                    canUndo = existing.pages.firstOrNull()?.strokes?.isNotEmpty() == true,
                )
            } else {
                _uiState.value = HandwritingUiState(
                    drawingId = UUID.randomUUID().toString(),
                    noteId = resolvedNoteId,
                    title = "Drawing ${Formatters.formatDateShort(now)}",
                )
            }
        }
    }

    fun selectTool(tool: DrawingTool) = _uiState.update { it.copy(selectedTool = tool) }
    fun selectColor(argb: Long) = _uiState.update { it.copy(selectedColorArgb = argb) }
    fun selectStrokeWidth(width: Float) = _uiState.update { it.copy(strokeWidth = width) }
    fun toggleStylusPalmRejection() = _uiState.update { it.copy(stylusOnlyPalmRejection = !it.stylusOnlyPalmRejection) }
    fun updateTitle(title: String) = _uiState.update { it.copy(title = title) }

    fun addStroke(stroke: DrawingStroke) {
        val s = _uiState.value
        val pageIdx = s.currentPageIndex
        redoStacksByPage[pageIdx]?.clear()
        val updatedPages = s.pages.mapIndexed { idx, page ->
            if (idx == pageIdx) page.copy(strokes = page.strokes + stroke) else page
        }
        _uiState.update {
            it.copy(
                pages = updatedPages,
                canUndo = true,
                canRedo = false,
            )
        }
        saveToVault()
    }

    fun undo() {
        val s = _uiState.value
        val pageIdx = s.currentPageIndex
        val page = s.pages.getOrNull(pageIdx) ?: return
        val last = page.strokes.lastOrNull() ?: return
        redoStacksByPage.getOrPut(pageIdx) { ArrayDeque() }.addLast(last)
        val updatedPages = s.pages.mapIndexed { idx, p ->
            if (idx == pageIdx) p.copy(strokes = p.strokes.dropLast(1)) else p
        }
        _uiState.update {
            it.copy(
                pages = updatedPages,
                canUndo = updatedPages[pageIdx].strokes.isNotEmpty(),
                canRedo = true,
            )
        }
        saveToVault()
    }

    fun redo() {
        val s = _uiState.value
        val pageIdx = s.currentPageIndex
        val stack = redoStacksByPage[pageIdx] ?: return
        val restored = stack.removeLastOrNull() ?: return
        val updatedPages = s.pages.mapIndexed { idx, p ->
            if (idx == pageIdx) p.copy(strokes = p.strokes + restored) else p
        }
        _uiState.update {
            it.copy(
                pages = updatedPages,
                canUndo = true,
                canRedo = stack.isNotEmpty(),
            )
        }
        saveToVault()
    }

    fun clearCurrentPage() {
        val s = _uiState.value
        val pageIdx = s.currentPageIndex
        redoStacksByPage[pageIdx]?.clear()
        val updatedPages = s.pages.mapIndexed { idx, p ->
            if (idx == pageIdx) p.copy(strokes = emptyList()) else p
        }
        _uiState.update { it.copy(pages = updatedPages, canUndo = false, canRedo = false) }
        saveToVault()
    }

    fun addPage() {
        val s = _uiState.value
        val newPage = DrawingPage(id = UUID.randomUUID().toString(), pageIndex = s.pages.size)
        val nextPages = s.pages + newPage
        _uiState.update {
            it.copy(
                pages = nextPages,
                currentPageIndex = nextPages.lastIndex,
                canUndo = false,
                canRedo = false,
            )
        }
        saveToVault()
    }

    fun goToPage(index: Int) {
        val s = _uiState.value
        if (index !in s.pages.indices) return
        _uiState.update {
            it.copy(
                currentPageIndex = index,
                canUndo = s.pages[index].strokes.isNotEmpty(),
                canRedo = redoStacksByPage[index]?.isNotEmpty() == true,
            )
        }
    }

    fun saveToVault(showNotice: Boolean = false) = viewModelScope.launch {
        val s = _uiState.value
        if (s.drawingId.isBlank() || s.noteId.isBlank()) return@launch
        val now = System.currentTimeMillis()
        mediaRepository.saveDrawing(
            DrawingDocument(
                id = s.drawingId,
                noteId = s.noteId,
                title = s.title.ifBlank { "Drawing" },
                pages = s.pages,
                createdAtMs = now,
                updatedAtMs = now,
            ),
        )
        if (showNotice) {
            _uiState.update { it.copy(statusMessage = "Encrypted drawing saved into note") }
        }
    }

    fun exportAsPng(targetUriString: String, widthPx: Int = 1080, heightPx: Int = 1440) = viewModelScope.launch(Dispatchers.IO) {
        val page = _uiState.value.pages.getOrNull(_uiState.value.currentPageIndex) ?: return@launch
        runCatching {
            val bmp = renderPageBitmap(page, widthPx, heightPx)
            context.contentResolver.openOutputStream(Uri.parse(targetUriString))?.use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: error("Cannot open destination URI")
            bmp.recycle()
            _uiState.update { it.copy(statusMessage = "Exported PNG drawing") }
        }.onFailure { err ->
            _uiState.update { it.copy(statusMessage = err.message ?: "PNG export failed") }
        }
    }

    fun exportAsPdf(targetUriString: String, widthPx: Int = 1080, heightPx: Int = 1440) = viewModelScope.launch(Dispatchers.IO) {
        val pages = _uiState.value.pages
        runCatching {
            val pdf = PdfDocument()
            pages.forEachIndexed { idx, page ->
                val bmp = renderPageBitmap(page, widthPx, heightPx)
                val info = PdfDocument.PageInfo.Builder(widthPx, heightPx, idx + 1).create()
                val pdfPage = pdf.startPage(info)
                pdfPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                pdf.finishPage(pdfPage)
                bmp.recycle()
            }
            context.contentResolver.openOutputStream(Uri.parse(targetUriString))?.use { out ->
                pdf.writeTo(out)
            } ?: error("Cannot write PDF")
            pdf.close()
            _uiState.update { it.copy(statusMessage = "Exported ${pages.size}-page PDF") }
        }.onFailure { err ->
            _uiState.update { it.copy(statusMessage = err.message ?: "PDF export failed") }
        }
    }

    private fun renderPageBitmap(page: DrawingPage, width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(page.backgroundColorArgb.toInt())
        page.strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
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

    fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }
}
