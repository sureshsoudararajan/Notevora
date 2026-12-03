package com.notevora.notely.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class DrawingTool {
    PEN,
    PENCIL,
    HIGHLIGHTER,
    ERASER,
}

@Serializable
data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
)

@Serializable
data class DrawingStroke(
    val id: String,
    val tool: DrawingTool,
    val colorArgb: Long,
    val strokeWidth: Float,
    val alpha: Float = 1f,
    val points: List<StrokePoint>,
)

@Serializable
data class DrawingPage(
    val id: String,
    val pageIndex: Int,
    val backgroundColorArgb: Long = 0xFFFFFFFF,
    val strokes: List<DrawingStroke> = emptyList(),
)

data class DrawingDocument(
    val id: String,
    val noteId: String,
    val title: String,
    val pages: List<DrawingPage>,
    val encryptedThumbnailFileName: String? = null,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

data class OcrPage(
    val id: String,
    val pageIndex: Int,
    val encryptedImageFileName: String,
    val extractedText: String,
    val rotationDegrees: Int = 0,
    val contrastEnhanced: Boolean = false,
)

data class OcrScanResult(
    val id: String,
    val noteId: String?,
    val title: String,
    val pages: List<OcrPage>,
    val combinedText: String,
    val languageCode: String = "en",
    val createdAtMs: Long,
)

enum class AttachmentCategory {
    IMAGE,
    VIDEO,
    PDF,
    DOCUMENT,
    AUDIO,
    OTHER,
}

data class AttachmentItem(
    val id: String,
    val noteId: String,
    val displayName: String,
    val encryptedFileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val category: AttachmentCategory,
    val createdAtMs: Long,
)

data class UrlPreviewMetadata(
    val requestedUrl: String,
    val resolvedUrl: String,
    val title: String,
    val description: String,
    val siteName: String,
    val imageUrl: String?,
    val thumbnailBytes: ByteArray? = null,
    val thumbnailMimeType: String? = null,
)
