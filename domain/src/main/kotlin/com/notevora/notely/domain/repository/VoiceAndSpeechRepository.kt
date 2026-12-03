package com.notevora.notely.domain.repository

import com.notevora.notely.core.common.AppResult
import com.notevora.notely.domain.model.AudioBookmark
import com.notevora.notely.domain.model.AudioRecording
import com.notevora.notely.domain.model.SpeechLanguageModel
import com.notevora.notely.domain.model.TranscriptSegment
import com.notevora.notely.domain.model.TranscriptionEngineType
import com.notevora.notely.domain.model.TranscriptionProgress
import kotlinx.coroutines.flow.Flow

interface VoiceAndSpeechRepository {
    fun observeRecordingsForNote(noteId: String): Flow<List<AudioRecording>>
    fun observeAllRecordings(): Flow<List<AudioRecording>>
    fun observeRecordingById(recordingId: String): Flow<AudioRecording?>
    fun observeTranscriptSegments(recordingId: String): Flow<List<TranscriptSegment>>
    fun observeBookmarks(recordingId: String): Flow<List<AudioBookmark>>

    suspend fun saveRecording(recording: AudioRecording): AppResult<AudioRecording>
    suspend fun renameRecording(recordingId: String, newTitle: String): AppResult<Unit>
    suspend fun deleteRecording(recordingId: String): AppResult<Unit>
    suspend fun updateRecordingLanguage(recordingId: String, languageCode: String): AppResult<Unit>

    suspend fun replaceTranscriptSegments(recordingId: String, segments: List<TranscriptSegment>): AppResult<Unit>
    suspend fun updateTranscriptSegmentText(segmentId: String, newText: String): AppResult<Unit>
    fun observeTranscriptionProgress(): Flow<Map<String, TranscriptionProgress>>
    suspend fun transcribeRecording(
        recordingId: String,
        languageCode: String,
        preferredEngine: TranscriptionEngineType? = null,
    ): AppResult<List<TranscriptSegment>>

    suspend fun saveBookmark(bookmark: AudioBookmark): AppResult<AudioBookmark>
    suspend fun deleteBookmark(bookmarkId: String): AppResult<Unit>

    fun observeLanguageModels(): Flow<List<SpeechLanguageModel>>
    suspend fun downloadLanguageModel(languageCode: String): AppResult<Unit>
    suspend fun pauseLanguageModelDownload(languageCode: String): AppResult<Unit>
    suspend fun cancelLanguageModelDownload(languageCode: String): AppResult<Unit>
    suspend fun deleteLanguageModel(languageCode: String): AppResult<Unit>
    suspend fun setDefaultLanguage(languageCode: String): AppResult<Unit>
    suspend fun addCustomLanguageModel(model: SpeechLanguageModel): AppResult<Unit>
}
