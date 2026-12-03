package com.notevora.notely.feature.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.domain.model.Note
import com.notevora.notely.domain.model.NoteType
import com.notevora.notely.domain.model.OcrPage
import com.notevora.notely.domain.model.OcrScanResult
import com.notevora.notely.domain.repository.DrawingOcrAttachmentRepository
import com.notevora.notely.domain.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ScannedPageDraft(
    val id: String = UUID.randomUUID().toString(),
    val bitmap: Bitmap,
    val rotationDegrees: Int = 0,
    val cropInsetFraction: Float = 0f,
    val contrastEnhanced: Boolean = false,
    val extractedText: String = "",
)

data class OcrUiState(
    val targetNoteId: String? = null,
    val pages: List<ScannedPageDraft> = emptyList(),
    val selectedPageIndex: Int = 0,
    val combinedExtractedText: String = "",
    val isProcessing: Boolean = false,
    val notes: List<Note> = emptyList(),
    val statusMessage: String? = null,
)

@HiltViewModel
class OcrViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaRepository: DrawingOcrAttachmentRepository,
    private val noteRepository: NoteRepository,
    private val vaultCryptoManager: VaultCryptoManager,
) : ViewModel() {

    private val _state = MutableStateFlow(OcrUiState())
    val uiState: StateFlow<OcrUiState> = combine(
        _state,
        noteRepository.observeAllActiveNotes(),
    ) { s, notes ->
        s.copy(notes = notes)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OcrUiState())

    private val ocrDir: File by lazy { File(context.filesDir, "vault_ocr").apply { mkdirs() } }
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    fun setTargetNoteId(noteId: String?) {
        _state.update { it.copy(targetNoteId = noteId) }
    }

    fun addImageFromUri(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        runCatching {
            val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: error("Cannot decode selected image")
            val scaled = scaleDownIfHuge(bmp, maxDim = 2048)
            _state.update { s ->
                val updated = s.pages + ScannedPageDraft(bitmap = scaled)
                s.copy(pages = updated, selectedPageIndex = updated.lastIndex)
            }
        }.onFailure { err ->
            _state.update { it.copy(statusMessage = err.message ?: "Image load failed") }
        }
    }

    fun addCapturedBitmap(bmp: Bitmap) {
        val scaled = scaleDownIfHuge(bmp, maxDim = 2048)
        _state.update { s ->
            val updated = s.pages + ScannedPageDraft(bitmap = scaled)
            s.copy(pages = updated, selectedPageIndex = updated.lastIndex)
        }
    }

    fun selectPage(index: Int) {
        if (index in _state.value.pages.indices) {
            _state.update { it.copy(selectedPageIndex = index) }
        }
    }

    fun rotateSelected90() {
        updateSelectedPage { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) }
    }

    fun setSelectedCropInset(fraction: Float) {
        updateSelectedPage { it.copy(cropInsetFraction = fraction.coerceIn(0f, 0.25f)) }
    }

    fun toggleSelectedContrastBoost() {
        updateSelectedPage { it.copy(contrastEnhanced = !it.contrastEnhanced) }
    }

    fun removeSelectedPage() {
        _state.update { s ->
            if (s.pages.isEmpty()) return@update s
            val remaining = s.pages.filterIndexed { idx, _ -> idx != s.selectedPageIndex }
            s.copy(
                pages = remaining,
                selectedPageIndex = (s.selectedPageIndex).coerceAtMost((remaining.size - 1).coerceAtLeast(0)),
            )
        }
    }

    fun updateCombinedText(text: String) {
        _state.update { it.copy(combinedExtractedText = text) }
    }

    fun runOnDeviceOcr(onCompleted: () -> Unit) = viewModelScope.launch {
        val currentPages = _state.value.pages
        if (currentPages.isEmpty()) return@launch
        _state.update { it.copy(isProcessing = true, statusMessage = null) }

        runCatching {
            val processedPages = mutableListOf<ScannedPageDraft>()
            val encryptedOcrPages = mutableListOf<OcrPage>()

            for ((idx, page) in currentPages.withIndex()) {
                val preparedBmp = withContext(Dispatchers.Default) {
                    applyTransformations(page)
                }
                val text = recognizeBitmapText(preparedBmp)
                val encFileName = "ocr_${page.id}.nvec"
                withContext(Dispatchers.IO) {
                    val baos = ByteArrayOutputStream()
                    preparedBmp.compress(Bitmap.CompressFormat.JPEG, 88, baos)
                    val bytes = baos.toByteArray()
                    vaultCryptoManager.encryptBytesToFile(bytes, File(ocrDir, encFileName))
                    bytes.fill(0)
                }
                if (preparedBmp !== page.bitmap) preparedBmp.recycle()

                processedPages.add(page.copy(extractedText = text))
                encryptedOcrPages.add(
                    OcrPage(
                        id = page.id,
                        pageIndex = idx,
                        encryptedImageFileName = encFileName,
                        extractedText = text,
                        rotationDegrees = page.rotationDegrees,
                        contrastEnhanced = page.contrastEnhanced,
                    ),
                )
            }

            val combined = processedPages.mapIndexed { idx, p ->
                if (processedPages.size > 1) "--- Page ${idx + 1} ---\n${p.extractedText}" else p.extractedText
            }.joinToString("\n\n").trim()

            mediaRepository.saveOcrResult(
                OcrScanResult(
                    id = UUID.randomUUID().toString(),
                    noteId = _state.value.targetNoteId,
                    title = "OCR Scan · ${Formatters.formatDateTime(System.currentTimeMillis())}",
                    pages = encryptedOcrPages,
                    combinedText = combined,
                    languageCode = "en",
                    createdAtMs = System.currentTimeMillis(),
                ),
            )

            _state.update {
                it.copy(
                    pages = processedPages,
                    combinedExtractedText = combined,
                    isProcessing = false,
                    statusMessage = "Extracted text from ${processedPages.size} page(s) on-device",
                )
            }
            onCompleted()
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isProcessing = false,
                    statusMessage = err.message ?: "On-device OCR failed",
                )
            }
        }
    }

    fun insertIntoNote(noteId: String, onInserted: (String) -> Unit) = viewModelScope.launch {
        val text = _state.value.combinedExtractedText.trim()
        if (text.isEmpty()) return@launch
        val existing = noteRepository.getNoteById(noteId) ?: return@launch
        val updated = if (existing.content.isBlank()) text else "${existing.content}\n\n$text"
        noteRepository.saveNote(
            existing.copy(content = updated, updatedAtMs = System.currentTimeMillis()),
            recordRevision = true,
            revisionSummary = "Inserted OCR scanned text",
        )
        _state.update { it.copy(statusMessage = "Inserted text into note") }
        onInserted(noteId)
    }

    fun createNewNoteFromScan(onCreated: (String) -> Unit) = viewModelScope.launch {
        val text = _state.value.combinedExtractedText.trim()
        if (text.isEmpty()) return@launch
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val firstLine = text.lines().firstOrNull { it.isNotBlank() }?.take(48) ?: "Scanned Document"
        noteRepository.saveNote(
            Note(
                id = id,
                title = firstLine,
                content = text,
                noteType = NoteType.SCAN,
                createdAtMs = now,
                updatedAtMs = now,
            ),
            recordRevision = true,
            revisionSummary = "Created from OCR scan",
        )
        onCreated(id)
    }

    private suspend fun recognizeBitmapText(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val input = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(input)
            .addOnSuccessListener { visionText ->
                // Preserve paragraph structure block-by-block
                val formatted = visionText.textBlocks.joinToString("\n\n") { block ->
                    block.lines.joinToString("\n") { it.text }
                }
                cont.resume(formatted)
            }
            .addOnFailureListener { exc ->
                cont.resumeWithException(exc)
            }
    }

    internal fun applyTransformations(page: ScannedPageDraft): Bitmap {
        var bmp = page.bitmap
        if (page.rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(page.rotationDegrees.toFloat()) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
        }
        if (page.cropInsetFraction > 0.01f) {
            val dx = (bmp.width * page.cropInsetFraction).toInt()
            val dy = (bmp.height * page.cropInsetFraction).toInt()
            val cw = (bmp.width - dx * 2).coerceAtLeast(32)
            val ch = (bmp.height - dy * 2).coerceAtLeast(32)
            val cropped = Bitmap.createBitmap(bmp, dx, dy, cw, ch)
            if (bmp !== page.bitmap) bmp.recycle()
            bmp = cropped
        }
        if (page.contrastEnhanced) {
            val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val cm = ColorMatrix().apply {
                setSaturation(0f)
                val c = 1.6f
                val t = (-0.5f * c + 0.5f) * 255f
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            c, 0f, 0f, 0f, t,
                            0f, c, 0f, 0f, t,
                            0f, 0f, c, 0f, t,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    ),
                )
            }
            val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
            canvas.drawBitmap(bmp, 0f, 0f, paint)
            if (bmp !== page.bitmap) bmp.recycle()
            bmp = out
        }
        return bmp
    }

    private fun scaleDownIfHuge(bmp: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(bmp.width, bmp.height)
        if (largest <= maxDim) return bmp
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (bmp.width * ratio).toInt().coerceAtLeast(1)
        val h = (bmp.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, w, h, true)
    }

    private fun updateSelectedPage(transform: (ScannedPageDraft) -> ScannedPageDraft) {
        _state.update { s ->
            val updated = s.pages.mapIndexed { idx, p -> if (idx == s.selectedPageIndex) transform(p) else p }
            s.copy(pages = updated)
        }
    }

    fun clearStatusMessage() = _state.update { it.copy(statusMessage = null) }
}
