package com.notevora.notely.domain.model

import kotlinx.serialization.Serializable

enum class NoteType {
    TEXT,
    CHECKLIST,
    VOICE,
    DRAWING,
    SCAN,
}

enum class NoteSortOrder {
    UPDATED_DESC,
    UPDATED_ASC,
    CREATED_DESC,
    CREATED_ASC,
    TITLE_ASC,
    TITLE_DESC,
}

@Serializable
data class ChecklistItem(
    val id: String,
    val text: String,
    val isChecked: Boolean = false,
    val sortOrder: Int = 0,
)

enum class RichSpanType {
    BOLD,
    ITALIC,
    UNDERLINE,
    STRIKETHROUGH,
    HEADING_1,
    HEADING_2,
    HEADING_3,
    CODE_BLOCK,
    BLOCKQUOTE,
    LINK,
    TEXT_COLOR,
    HIGHLIGHT,
    FONT_SIZE,
}

@Serializable
data class RichTextSpan(
    val start: Int,
    val end: Int,
    val type: RichSpanType,
    val value: String? = null,
)

data class Note(
    val id: String,
    val title: String,
    val content: String,
    val richSpans: List<RichTextSpan> = emptyList(),
    val checklistItems: List<ChecklistItem> = emptyList(),
    val noteColorArgb: Long? = null,
    val folderId: String? = null,
    val tagIds: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAtMs: Long? = null,
    val noteType: NoteType = NoteType.TEXT,
    val wordCount: Int = 0,
    val characterCount: Int = 0,
    val readingTimeMinutes: Int = 0,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val hasAudio: Boolean = false,
    val hasDrawing: Boolean = false,
    val hasOcr: Boolean = false,
    val hasAttachments: Boolean = false,
) {
    val checklistCompletionPercent: Int
        get() = if (checklistItems.isEmpty()) 0
        else ((checklistItems.count { it.isChecked } * 100f) / checklistItems.size).toInt()
}

data class NoteRevision(
    val id: String,
    val noteId: String,
    val titleSnapshot: String,
    val contentSnapshot: String,
    val richSpansSnapshot: List<RichTextSpan>,
    val checklistSnapshot: List<ChecklistItem>,
    val createdAtMs: Long,
    val changeSummary: String,
)

data class Folder(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val colorArgb: Long? = null,
    val iconName: String = "folder",
    val sortOrder: Int = 0,
    val createdAtMs: Long,
    val noteCount: Int = 0,
    val isTrashed: Boolean = false,
    val trashedAtMs: Long? = null,
)

data class Tag(
    val id: String,
    val name: String,
    val colorArgb: Long? = null,
    val createdAtMs: Long,
    val noteCount: Int = 0,
)
