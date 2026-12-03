package com.notevora.notely.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.notevora.notely.core.database.entity.AttachmentEntity
import com.notevora.notely.core.database.entity.AudioBookmarkEntity
import com.notevora.notely.core.database.entity.AudioRecordingEntity
import com.notevora.notely.core.database.entity.DrawingEntity
import com.notevora.notely.core.database.entity.OcrResultEntity
import com.notevora.notely.core.database.entity.ReminderEntity
import com.notevora.notely.core.database.entity.SearchHistoryEntity
import com.notevora.notely.core.database.entity.SpeechLanguageModelEntity
import com.notevora.notely.core.database.entity.TranscriptSegmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VoiceAndSpeechDao {
    @Query("SELECT * FROM audio_recordings WHERE noteId = :noteId ORDER BY createdAtMs DESC")
    fun observeRecordingsForNote(noteId: String): Flow<List<AudioRecordingEntity>>

    @Query("SELECT * FROM audio_recordings ORDER BY createdAtMs DESC")
    fun observeAllRecordings(): Flow<List<AudioRecordingEntity>>

    @Query("SELECT * FROM audio_recordings WHERE id = :recordingId")
    fun observeRecordingById(recordingId: String): Flow<AudioRecordingEntity?>

    @Query("SELECT * FROM audio_recordings WHERE id = :recordingId")
    suspend fun getRecordingById(recordingId: String): AudioRecordingEntity?

    @Query("SELECT * FROM audio_recordings")
    suspend fun getAllRecordingsRaw(): List<AudioRecordingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecording(entity: AudioRecordingEntity)

    @Query("DELETE FROM audio_recordings WHERE id = :recordingId")
    suspend fun deleteRecording(recordingId: String)

    @Query("UPDATE audio_recordings SET transcriptionStatus = 'IDLE' WHERE transcriptionStatus = 'PROCESSING'")
    suspend fun resetStaleProcessingRecordings()

    @Query("SELECT * FROM transcript_segments WHERE recordingId = :recordingId ORDER BY sortOrder ASC")
    fun observeSegments(recordingId: String): Flow<List<TranscriptSegmentEntity>>

    @Query("SELECT * FROM transcript_segments WHERE recordingId = :recordingId ORDER BY sortOrder ASC")
    suspend fun getSegmentsRaw(recordingId: String): List<TranscriptSegmentEntity>

    @Query("SELECT * FROM transcript_segments")
    suspend fun getAllSegmentsRaw(): List<TranscriptSegmentEntity>

    @Query("SELECT * FROM transcript_segments WHERE id = :segmentId")
    suspend fun getSegmentById(segmentId: String): TranscriptSegmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSegments(segments: List<TranscriptSegmentEntity>)

    @Query("DELETE FROM transcript_segments WHERE recordingId = :recordingId")
    suspend fun deleteSegmentsForRecording(recordingId: String)

    @Query("SELECT * FROM audio_bookmarks WHERE recordingId = :recordingId ORDER BY timestampMs ASC")
    fun observeBookmarks(recordingId: String): Flow<List<AudioBookmarkEntity>>

    @Query("SELECT * FROM audio_bookmarks")
    suspend fun getAllBookmarksRaw(): List<AudioBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(entity: AudioBookmarkEntity)

    @Query("DELETE FROM audio_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: String)

    @Query("DELETE FROM audio_bookmarks WHERE recordingId = :recordingId")
    suspend fun deleteBookmarksForRecording(recordingId: String)

    @Query("SELECT * FROM speech_language_models ORDER BY isDefault DESC, displayName ASC")
    fun observeLanguageModels(): Flow<List<SpeechLanguageModelEntity>>

    @Query("SELECT * FROM speech_language_models WHERE code = :code")
    suspend fun getLanguageModel(code: String): SpeechLanguageModelEntity?

    @Query("SELECT COUNT(*) FROM speech_language_models")
    suspend fun countLanguageModels(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLanguageModels(models: List<SpeechLanguageModelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLanguageModel(model: SpeechLanguageModelEntity)

    @Query("UPDATE speech_language_models SET isDefault = (code = :languageCode)")
    suspend fun setDefaultLanguage(languageCode: String)
}

@Dao
interface MediaAndProductivityDao {
    // Drawings
    @Query("SELECT * FROM drawings WHERE noteId = :noteId ORDER BY updatedAtMs DESC")
    fun observeDrawingsForNote(noteId: String): Flow<List<DrawingEntity>>

    @Query("SELECT * FROM drawings ORDER BY updatedAtMs DESC")
    fun observeAllDrawings(): Flow<List<DrawingEntity>>

    @Query("SELECT * FROM drawings WHERE id = :drawingId")
    suspend fun getDrawingById(drawingId: String): DrawingEntity?

    @Query("SELECT * FROM drawings")
    suspend fun getAllDrawingsRaw(): List<DrawingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDrawing(entity: DrawingEntity)

    @Query("DELETE FROM drawings WHERE id = :drawingId")
    suspend fun deleteDrawing(drawingId: String)

    // OCR
    @Query("SELECT * FROM ocr_results WHERE noteId = :noteId ORDER BY createdAtMs DESC")
    fun observeOcrForNote(noteId: String): Flow<List<OcrResultEntity>>

    @Query("SELECT * FROM ocr_results ORDER BY createdAtMs DESC")
    fun observeAllOcr(): Flow<List<OcrResultEntity>>

    @Query("SELECT * FROM ocr_results")
    suspend fun getAllOcrRaw(): List<OcrResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOcrResult(entity: OcrResultEntity)

    @Query("DELETE FROM ocr_results WHERE id = :resultId")
    suspend fun deleteOcrResult(resultId: String)

    // Attachments
    @Query("SELECT * FROM attachments WHERE noteId = :noteId ORDER BY createdAtMs DESC")
    fun observeAttachmentsForNote(noteId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments ORDER BY createdAtMs DESC")
    fun observeAllAttachments(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE id = :attachmentId")
    suspend fun getAttachmentById(attachmentId: String): AttachmentEntity?

    @Query("SELECT * FROM attachments")
    suspend fun getAllAttachmentsRaw(): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttachment(entity: AttachmentEntity)

    @Query("DELETE FROM attachments WHERE id = :attachmentId")
    suspend fun deleteAttachment(attachmentId: String)

    // Reminders
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, triggerAtMs ASC")
    fun observeAllReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE noteId = :noteId ORDER BY triggerAtMs ASC")
    fun observeRemindersForNote(noteId: String): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getReminderById(id: String): ReminderEntity?

    @Query("SELECT * FROM reminders")
    suspend fun getAllRemindersRaw(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(entity: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminder(id: String)

    // Search history
    @Query("SELECT * FROM search_history ORDER BY createdAtMs DESC LIMIT 15")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchHistory(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}
