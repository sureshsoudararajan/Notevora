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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    val palmRejectionEnabled: Boolean = true,
    val stylusOnlyMode: Boolean = false,
    val canvasWidthPx: Int = 1080,
    val canvasHeightPx: Int = 1920,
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

    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()
    private val redoStacksByPage = mutableMapOf<Int, ArrayDeque<DrawingStroke>>()
    private var loadedKey: String? = null

    fun load(noteId: String?, drawingId: String?) {
        val key = "${noteId.orEmpty()}_${drawingId.orEmpty()}"
        if (loadedKey == key) return
        loadedKey = key

        val now = System.currentTimeMillis()
        val initialNoteId = noteId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val initialDrawingId = drawingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val defaultTitle = "Drawing ${Formatters.formatDateShort(now)}"
        _uiState.update { cur ->
            cur.copy(
                drawingId = cur.drawingId.ifBlank { initialDrawingId },
                noteId = cur.noteId.ifBlank { initialNoteId },
                title = if (cur.title == "Handwriting Note") defaultTitle else cur.title,
            )
        }

        viewModelScope.launch {
            if (noteId.isNullOrBlank()) {
                withContext(NonCancellable) {
                    saveMutex.withLock {
                        if (noteRepository.getNoteById(initialNoteId) == null) {
                            noteRepository.saveNote(
                                Note(
                                    id = initialNoteId,
                                    title = "Sketch · ${Formatters.formatDateShort(now)}",
                                    content = "",
                                    noteType = NoteType.DRAWING,
                                    createdAtMs = now,
                                    updatedAtMs = now,
                                ),
                                recordRevision = false,
                            )
                        }
                    }
                }
            }

            val existing = drawingId?.let { mediaRepository.getDrawingById(it) }
            if (existing != null) {
                _uiState.update { cur ->
                    cur.copy(
                        drawingId = existing.id,
                        noteId = existing.noteId,
                        title = existing.title,
                        pages = existing.pages.ifEmpty { listOf(DrawingPage(UUID.randomUUID().toString(), 0)) },
                        currentPageIndex = 0,
                        canUndo = existing.pages.firstOrNull()?.strokes?.isNotEmpty() == true,
                    )
                }
            }
        }
    }

    fun selectTool(tool: DrawingTool) = _uiState.update { it.copy(selectedTool = tool) }
    fun selectColor(argb: Long) = _uiState.update { it.copy(selectedColorArgb = argb) }
    fun selectStrokeWidth(width: Float) = _uiState.update { it.copy(strokeWidth = width) }
    fun togglePalmRejection() {
        _uiState.update {
            val next = !it.palmRejectionEnabled
            it.copy(
                palmRejectionEnabled = next,
                stylusOnlyMode = if (!next) false else it.stylusOnlyMode,
                statusMessage = if (next) "Smart Palm Rejection enabled (palms & multi-touch blocked)" else "Palm Rejection disabled",
            )
        }
    }

    fun toggleStylusOnlyMode() {
        _uiState.update {
            val next = !it.stylusOnlyMode
            it.copy(
                stylusOnlyMode = next,
                palmRejectionEnabled = if (next) true else it.palmRejectionEnabled,
                statusMessage = if (next) "Stylus-Only mode ON (finger touch disabled)" else "Finger & stylus drawing enabled",
            )
        }
    }

    fun updateCanvasSize(widthPx: Int, heightPx: Int) {
        if (widthPx <= 0 || heightPx <= 0) return
        _uiState.update { it.copy(canvasWidthPx = widthPx, canvasHeightPx = heightPx) }
    }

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

    fun saveToVault(showNotice: Boolean = false) = saveScope.launch {
        val s = _uiState.value
        val noteId = s.noteId.ifBlank { UUID.randomUUID().toString() }
        val drawingId = s.drawingId.ifBlank { UUID.randomUUID().toString() }
        if (s.noteId.isBlank() || s.drawingId.isBlank()) {
            _uiState.update { it.copy(noteId = noteId, drawingId = drawingId) }
        }
        val now = System.currentTimeMillis()
        withContext(NonCancellable) {
            saveMutex.withLock {
                val parentNote = noteRepository.getNoteById(noteId)
                if (parentNote == null) {
                    noteRepository.saveNote(
                        Note(
                            id = noteId,
                            title = "Sketch · ${Formatters.formatDateShort(now)}",
                            content = "",
                            noteType = NoteType.DRAWING,
                            createdAtMs = now,
                            updatedAtMs = now,
                        ),
                        recordRevision = false,
                    )
                } else {
                    noteRepository.saveNote(
                        parentNote.copy(updatedAtMs = now),
                        recordRevision = false,
                    )
                }
                val saveRes = mediaRepository.saveDrawing(
                    DrawingDocument(
                        id = drawingId,
                        noteId = noteId,
                        title = s.title.ifBlank { "Drawing" },
                        pages = s.pages,
                        createdAtMs = now,
                        updatedAtMs = now,
                    ),
                )
                if (showNotice) {
                    _uiState.update {
                        it.copy(
                            statusMessage = if (saveRes is com.notevora.notely.core.common.AppResult.Success) {
                                "Encrypted drawing saved into note"
                            } else {
                                (saveRes as com.notevora.notely.core.common.AppResult.Error).error.message
                            },
                        )
                    }
                }
            }
        }
    }

    fun exportAsPng(targetUriString: String) = viewModelScope.launch(Dispatchers.IO) {
        val state = _uiState.value
        val pages = state.pages
        if (pages.isEmpty()) return@launch
        runCatching {
            val bitmaps = pages.map { page ->
                renderPageBitmap(page, state.canvasWidthPx, state.canvasHeightPx)
            }
            val combined = if (bitmaps.size == 1) {
                bitmaps.first()
            } else {
                combinePageBitmapsVertically(bitmaps)
            }
            try {
                context.contentResolver.openOutputStream(Uri.parse(targetUriString))?.use { out ->
                    combined.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: error("Cannot open destination URI")
            } finally {
                bitmaps.forEach { if (!it.isRecycled && it !== combined) it.recycle() }
                if (!combined.isRecycled) combined.recycle()
            }
            _uiState.update {
                it.copy(statusMessage = "Exported ${pages.size}-page full PNG drawing")
            }
        }.onFailure { err ->
            _uiState.update { it.copy(statusMessage = err.message ?: "PNG export failed") }
        }
    }

    fun exportAsPdf(targetUriString: String) = viewModelScope.launch(Dispatchers.IO) {
        val state = _uiState.value
        val pages = state.pages
        if (pages.isEmpty()) return@launch
        runCatching {
            val pdf = PdfDocument()
            try {
                pages.forEachIndexed { idx, page ->
                    val bmp = renderPageBitmap(page, state.canvasWidthPx, state.canvasHeightPx)
                    try {
                        val info = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, idx + 1).create()
                        val pdfPage = pdf.startPage(info)
                        pdfPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                        pdf.finishPage(pdfPage)
                    } finally {
                        bmp.recycle()
                    }
                }
                context.contentResolver.openOutputStream(Uri.parse(targetUriString))?.use { out ->
                    pdf.writeTo(out)
                } ?: error("Cannot write PDF")
            } finally {
                pdf.close()
            }
            _uiState.update { it.copy(statusMessage = "Exported ${pages.size}-page full PDF") }
        }.onFailure { err ->
            _uiState.update { it.copy(statusMessage = err.message ?: "PDF export failed") }
        }
    }

    internal fun computePageBounds(
        page: DrawingPage,
        canvasWidthPx: Int,
        canvasHeightPx: Int,
    ): PageExportBounds {
        val baseW = canvasWidthPx.coerceAtLeast(1080).toFloat()
        val baseH = canvasHeightPx.coerceAtLeast(1440).toFloat()
        if (page.strokes.isEmpty()) {
            return PageExportBounds(0f, 0f, baseW.toInt(), baseH.toInt())
        }
        var minX = 0f
        var minY = 0f
        var maxX = baseW
        var maxY = baseH
        page.strokes.forEach { stroke ->
            val pad = (stroke.strokeWidth / 2f) + 16f
            stroke.points.forEach { pt ->
                if (pt.x - pad < minX) minX = pt.x - pad
                if (pt.y - pad < minY) minY = pt.y - pad
                if (pt.x + pad > maxX) maxX = pt.x + pad
                if (pt.y + pad > maxY) maxY = pt.y + pad
            }
        }
        val rawW = (maxX - minX).coerceAtLeast(baseW)
        val rawH = (maxY - minY).coerceAtLeast(baseH)
        return PageExportBounds(
            offsetX = minX,
            offsetY = minY,
            width = kotlin.math.ceil(rawW).toInt(),
            height = kotlin.math.ceil(rawH).toInt(),
        )
    }

    private fun combinePageBitmapsVertically(bitmaps: List<Bitmap>): Bitmap {
        val dividerPx = 6
        val maxTotalHeight = 12_000f
        val maxWidth = bitmaps.maxOf { it.width }.coerceAtLeast(1)
        val rawTotalHeight = bitmaps.sumOf { it.height } + dividerPx * (bitmaps.size - 1)
        val scale = if (rawTotalHeight > maxTotalHeight) maxTotalHeight / rawTotalHeight.toFloat() else 1f
        val outWidth = kotlin.math.ceil(maxWidth * scale).toInt().coerceAtLeast(1)
        val outHeight = kotlin.math.ceil(rawTotalHeight * scale).toInt().coerceAtLeast(1)
        val combined = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(combined)
        canvas.drawColor(android.graphics.Color.WHITE)
        val dividerPaint = Paint().apply { color = 0xFFE0E0E0.toInt() }
        var curY = 0f
        bitmaps.forEachIndexed { idx, bmp ->
            val dstW = bmp.width * scale
            val dstH = bmp.height * scale
            val dst = android.graphics.RectF(0f, curY, dstW, curY + dstH)
            canvas.drawBitmap(bmp, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            curY += dstH
            if (idx < bitmaps.lastIndex) {
                canvas.drawRect(0f, curY, outWidth.toFloat(), curY + dividerPx * scale, dividerPaint)
                curY += dividerPx * scale
            }
        }
        return combined
    }

    private fun renderPageBitmap(page: DrawingPage, canvasWidthPx: Int, canvasHeightPx: Int): Bitmap {
        val bounds = computePageBounds(page, canvasWidthPx, canvasHeightPx)
        val maxDim = 4096f
        val scale = if (bounds.width > maxDim || bounds.height > maxDim) {
            minOf(maxDim / bounds.width, maxDim / bounds.height)
        } else {
            1f
        }
        val bmpW = kotlin.math.ceil(bounds.width * scale).toInt().coerceAtLeast(1)
        val bmpH = kotlin.math.ceil(bounds.height * scale).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(page.backgroundColorArgb.toInt())
        canvas.save()
        canvas.scale(scale, scale)
        canvas.translate(-bounds.offsetX, -bounds.offsetY)

        page.strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            val baseColor = if (stroke.tool == DrawingTool.ERASER) page.backgroundColorArgb.toInt() else stroke.colorArgb.toInt()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = baseColor
                strokeWidth = stroke.strokeWidth
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                alpha = (stroke.alpha * 255).toInt().coerceIn(20, 255)
            }
            if (stroke.points.size == 1) {
                val dotPaint = Paint(paint).apply { style = Paint.Style.FILL }
                canvas.drawCircle(stroke.points[0].x, stroke.points[0].y, stroke.strokeWidth / 2f, dotPaint)
            } else {
                val path = android.graphics.Path()
                path.moveTo(stroke.points[0].x, stroke.points[0].y)
                for (i in 1 until stroke.points.size) {
                    val prev = stroke.points[i - 1]
                    val cur = stroke.points[i]
                    path.quadTo(prev.x, prev.y, (prev.x + cur.x) / 2f, (prev.y + cur.y) / 2f)
                }
                path.lineTo(stroke.points.last().x, stroke.points.last().y)
                canvas.drawPath(path, paint)
            }
        }
        canvas.restore()
        return bmp
    }

    data class PageExportBounds(
        val offsetX: Float,
        val offsetY: Float,
        val width: Int,
        val height: Int,
    )

    fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }
}
