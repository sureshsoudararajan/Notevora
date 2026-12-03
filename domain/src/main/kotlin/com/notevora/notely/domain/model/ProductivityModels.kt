package com.notevora.notely.domain.model

enum class RepeatInterval {
    NONE,
    DAILY,
    WEEKLY,
    MONTHLY,
}

data class NoteReminder(
    val id: String,
    val noteId: String,
    val title: String,
    val triggerAtMs: Long,
    val repeatInterval: RepeatInterval = RepeatInterval.NONE,
    val isCompleted: Boolean = false,
    val completedAtMs: Long? = null,
    val createdAtMs: Long,
)

data class SearchQuery(
    val text: String = "",
    val folderId: String? = null,
    val tagIds: Set<String> = emptySet(),
    val noteColorArgb: Long? = null,
    val onlyFavorites: Boolean = false,
    val onlyPinned: Boolean = false,
    val hasAudio: Boolean = false,
    val hasDrawing: Boolean = false,
    val hasOcr: Boolean = false,
    val dateFromMs: Long? = null,
    val dateToMs: Long? = null,
    val sortOrder: NoteSortOrder = NoteSortOrder.UPDATED_DESC,
)

data class SearchResultItem(
    val note: Note,
    val matchedInTitle: Boolean = false,
    val matchedInContent: Boolean = false,
    val matchedInTranscript: Boolean = false,
    val matchedInOcr: Boolean = false,
    val matchedInChecklist: Boolean = false,
    val matchedInTagsOrFolder: Boolean = false,
    val snippet: String = "",
)

data class StorageBreakdown(
    val notesDbBytes: Long = 0L,
    val audioBytes: Long = 0L,
    val attachmentsBytes: Long = 0L,
    val drawingsBytes: Long = 0L,
    val ocrImagesBytes: Long = 0L,
    val speechModelsBytes: Long = 0L,
    val backupsBytes: Long = 0L,
    val cacheBytes: Long = 0L,
) {
    val totalBytes: Long
        get() = notesDbBytes + audioBytes + attachmentsBytes + drawingsBytes +
            ocrImagesBytes + speechModelsBytes + backupsBytes + cacheBytes
}
