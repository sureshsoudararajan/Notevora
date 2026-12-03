package com.notevora.notely.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * All user-readable fields (title, content, rich spans, checklists) are stored exclusively as
 * AES-256-GCM ciphertext strings encrypted with the vault DEK and bound by AAD = "notes:$id".
 */
@Entity(
    tableName = "notes",
    indices = [
        Index("folderId"),
        Index("updatedAtMs"),
        Index("isTrashed"),
        Index("isArchived"),
    ],
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val encryptedTitle: String,
    val encryptedContent: String,
    val encryptedRichSpansJson: String,
    val encryptedChecklistJson: String,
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

@Entity(
    tableName = "note_revisions",
    indices = [Index("noteId"), Index("createdAtMs")],
)
data class NoteRevisionEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val encryptedTitleSnapshot: String,
    val encryptedContentSnapshot: String,
    val encryptedRichSpansSnapshot: String,
    val encryptedChecklistSnapshot: String,
    val encryptedChangeSummary: String,
    val createdAtMs: Long,
)

@Entity(
    tableName = "folders",
    indices = [Index("parentId"), Index("isTrashed")],
)
data class FolderEntity(
    @PrimaryKey val id: String,
    val encryptedName: String,
    val parentId: String?,
    val colorArgb: Long?,
    val iconName: String,
    val sortOrder: Int,
    val createdAtMs: Long,
    val isTrashed: Boolean = false,
    val trashedAtMs: Long? = null,
)

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey val id: String,
    val encryptedName: String,
    val colorArgb: Long?,
    val createdAtMs: Long,
)

@Entity(
    tableName = "note_tags",
    primaryKeys = ["noteId", "tagId"],
    indices = [Index("tagId")],
)
data class NoteTagCrossRef(
    val noteId: String,
    val tagId: String,
)

@Entity(
    tableName = "audio_recordings",
    indices = [Index("noteId")],
)
data class AudioRecordingEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val encryptedTitle: String,
    val encryptedFileName: String,
    val mimeType: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val sampleRateHz: Int,
    val encryptedWaveformJson: String,
    val languageCode: String,
    val transcriptionStatus: String,
    val transcriptionEngine: String?,
    val isOfflineTranscription: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(
    tableName = "transcript_segments",
    indices = [Index("recordingId")],
)
data class TranscriptSegmentEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val startMs: Long,
    val endMs: Long,
    val encryptedText: String,
    val sortOrder: Int,
    val isEdited: Boolean,
)

@Entity(
    tableName = "audio_bookmarks",
    indices = [Index("recordingId")],
)
data class AudioBookmarkEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val timestampMs: Long,
    val encryptedTitle: String,
    val encryptedDescription: String,
    val linkedSegmentId: String?,
    val createdAtMs: Long,
)

@Entity(
    tableName = "drawings",
    indices = [Index("noteId")],
)
data class DrawingEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val encryptedTitle: String,
    val encryptedPagesFileName: String,
    val encryptedThumbnailFileName: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(
    tableName = "ocr_results",
    indices = [Index("noteId")],
)
data class OcrResultEntity(
    @PrimaryKey val id: String,
    val noteId: String?,
    val encryptedTitle: String,
    val encryptedPagesMetaJson: String,
    val encryptedCombinedText: String,
    val languageCode: String,
    val createdAtMs: Long,
)

@Entity(
    tableName = "attachments",
    indices = [Index("noteId")],
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val encryptedDisplayName: String,
    val encryptedFileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val category: String,
    val createdAtMs: Long,
)

@Entity(
    tableName = "reminders",
    indices = [Index("noteId"), Index("triggerAtMs")],
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val encryptedTitle: String,
    val triggerAtMs: Long,
    val repeatInterval: String,
    val isCompleted: Boolean,
    val completedAtMs: Long?,
    val createdAtMs: Long,
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val id: String,
    val encryptedQuery: String,
    val createdAtMs: Long,
)

@Entity(tableName = "speech_language_models")
data class SpeechLanguageModelEntity(
    @PrimaryKey val code: String,
    val displayName: String,
    val nativeName: String,
    val modelTierName: String,
    val modelFileName: String,
    val downloadUrl: String,
    val sha256Checksum: String,
    val sizeBytes: Long,
    val downloadedBytes: Long,
    val status: String,
    val supportsOfflineWhisper: Boolean,
    val supportsSystemRecognizer: Boolean,
    val isDefault: Boolean,
    val errorMessage: String?,
)
