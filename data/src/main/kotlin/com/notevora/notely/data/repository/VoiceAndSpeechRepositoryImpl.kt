package com.notevora.notely.data.repository

import android.content.Context
import com.notevora.notely.core.audio.recorder.VoiceRecordingController
import com.notevora.notely.core.common.AppError
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.database.dao.VoiceAndSpeechDao
import com.notevora.notely.core.database.entity.AudioBookmarkEntity
import com.notevora.notely.core.database.entity.AudioRecordingEntity
import com.notevora.notely.core.database.entity.SpeechLanguageModelEntity
import com.notevora.notely.core.database.entity.TranscriptSegmentEntity
import com.notevora.notely.core.security.vault.VaultCryptoManager
import com.notevora.notely.core.speech.LanguageModelCatalog
import com.notevora.notely.core.speech.ModelDownloadManager
import com.notevora.notely.core.speech.SpeechTranscriptionCoordinator
import com.notevora.notely.domain.model.AudioBookmark
import com.notevora.notely.domain.model.AudioRecording
import com.notevora.notely.domain.model.ModelDownloadStatus
import com.notevora.notely.domain.model.SpeechLanguageModel
import com.notevora.notely.domain.model.TranscriptSegment
import com.notevora.notely.domain.model.TranscriptionEngineType
import com.notevora.notely.domain.model.TranscriptionProgress
import com.notevora.notely.domain.model.TranscriptionStatus
import com.notevora.notely.domain.repository.VoiceAndSpeechRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VoiceAndSpeechRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val voiceDao: VoiceAndSpeechDao,
    private val crypto: VaultCryptoManager,
    private val recordingController: VoiceRecordingController,
    private val modelDownloadManager: ModelDownloadManager,
    private val speechCoordinator: SpeechTranscriptionCoordinator,
) : VoiceAndSpeechRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val _transcriptionProgress = MutableStateFlow<Map<String, TranscriptionProgress>>(emptyMap())

    override fun observeTranscriptionProgress(): Flow<Map<String, TranscriptionProgress>> =
        _transcriptionProgress.asStateFlow()

    init {
        scope.launch {
            voiceDao.resetStaleProcessingRecordings()
            seedDefaultLanguageModelsIfNeeded()
        }
    }

    private suspend fun seedDefaultLanguageModelsIfNeeded() {
        if (voiceDao.countLanguageModels() == 0) {
            val entities = LanguageModelCatalog.defaultCatalog().map { model ->
                val ready = modelDownloadManager.isModelFileReady(model)
                model.copy(
                    status = if (ready) ModelDownloadStatus.DOWNLOADED else ModelDownloadStatus.NOT_DOWNLOADED,
                    downloadedBytes = if (ready) model.sizeBytes else 0L,
                ).toEntity()
            }
            voiceDao.upsertLanguageModels(entities)
        }
    }

    override fun observeRecordingsForNote(noteId: String): Flow<List<AudioRecording>> =
        combine(voiceDao.observeRecordingsForNote(noteId), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList() else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override fun observeAllRecordings(): Flow<List<AudioRecording>> =
        combine(voiceDao.observeAllRecordings(), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList() else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override fun observeRecordingById(recordingId: String): Flow<AudioRecording?> =
        combine(voiceDao.observeRecordingById(recordingId), crypto.isVaultReady) { entity, ready ->
            if (entity == null || !ready) null else runCatching { entity.toDomain() }.getOrNull()
        }.flowOn(Dispatchers.Default)

    override fun observeTranscriptSegments(recordingId: String): Flow<List<TranscriptSegment>> =
        combine(voiceDao.observeSegments(recordingId), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList() else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override fun observeBookmarks(recordingId: String): Flow<List<AudioBookmark>> =
        combine(voiceDao.observeBookmarks(recordingId), crypto.isVaultReady) { list, ready ->
            if (!ready) emptyList() else list.mapNotNull { runCatching { it.toDomain() }.getOrNull() }
        }.flowOn(Dispatchers.Default)

    override suspend fun saveRecording(recording: AudioRecording): AppResult<AudioRecording> = withContext(Dispatchers.IO) {
        runCatching {
            voiceDao.upsertRecording(recording.toEntity())
            AppResult.Success(recording)
        }.getOrElse { AppResult.Error(AppError.EncryptionError("Save recording failed", it)) }
    }

    override suspend fun renameRecording(recordingId: String, newTitle: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = voiceDao.getRecordingById(recordingId)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Recording not found"))
        val aad = "audio_recordings:$recordingId"
        voiceDao.upsertRecording(
            existing.copy(
                encryptedTitle = crypto.encryptField(newTitle, aad),
                updatedAtMs = System.currentTimeMillis(),
            ),
        )
        AppResult.Success(Unit)
    }

    override suspend fun deleteRecording(recordingId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = voiceDao.getRecordingById(recordingId)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Recording not found"))
        runCatching {
            val encFileName = crypto.decryptField(existing.encryptedFileName, "audio_recordings:$recordingId")
            recordingController.getEncryptedAudioFile(encFileName).delete()
        }
        voiceDao.deleteSegmentsForRecording(recordingId)
        voiceDao.deleteBookmarksForRecording(recordingId)
        voiceDao.deleteRecording(recordingId)
        AppResult.Success(Unit)
    }

    override suspend fun updateRecordingLanguage(recordingId: String, languageCode: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = voiceDao.getRecordingById(recordingId)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Recording not found"))
        voiceDao.upsertRecording(existing.copy(languageCode = languageCode, updatedAtMs = System.currentTimeMillis()))
        AppResult.Success(Unit)
    }

    override suspend fun replaceTranscriptSegments(recordingId: String, segments: List<TranscriptSegment>): AppResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            voiceDao.deleteSegmentsForRecording(recordingId)
            if (segments.isNotEmpty()) {
                voiceDao.insertSegments(segments.map { it.toEntity() })
            }
            AppResult.Success(Unit)
        }.getOrElse { AppResult.Error(AppError.EncryptionError("Failed to save transcript segments", it)) }
    }

    override suspend fun updateTranscriptSegmentText(segmentId: String, newText: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = voiceDao.getSegmentById(segmentId)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Segment not found"))
        val aad = "transcript_segments:$segmentId"
        voiceDao.insertSegments(
            listOf(
                existing.copy(
                    encryptedText = crypto.encryptField(newText, aad),
                    isEdited = true,
                ),
            ),
        )
        AppResult.Success(Unit)
    }

    override suspend fun transcribeRecording(
        recordingId: String,
        languageCode: String,
        preferredEngine: TranscriptionEngineType?,
    ): AppResult<List<TranscriptSegment>> {
        // Execute on repository application scope so navigating away does not cancel transcription
        // mid-flight and leave the recording stuck in PROCESSING.
        return scope.async {
            val recEntity = voiceDao.getRecordingById(recordingId)
                ?: return@async AppResult.Error(AppError.NotFoundError("Recording not found"))
            val rec = recEntity.toDomain()

            voiceDao.upsertRecording(
                recEntity.copy(
                    languageCode = languageCode,
                    transcriptionStatus = TranscriptionStatus.PROCESSING.name,
                    updatedAtMs = System.currentTimeMillis(),
                ),
            )
            _transcriptionProgress.update {
                it + (recordingId to TranscriptionProgress(recordingId, 0.02f, "Starting transcription…"))
            }

            try {
                seedDefaultLanguageModelsIfNeeded()
                val model = voiceDao.getLanguageModel(languageCode)?.toDomain()
                    ?: LanguageModelCatalog.defaultCatalog().firstOrNull { it.code == languageCode }
                    ?: LanguageModelCatalog.defaultCatalog().first()

                val encryptedAudioFile = recordingController.getEncryptedAudioFile(rec.encryptedFileName)
                val result = speechCoordinator.transcribeWithWhisperOffline(
                    recordingId = recordingId,
                    encryptedAudioFile = encryptedAudioFile,
                    model = model,
                    languageCode = languageCode,
                    onProgress = { frac, label ->
                        _transcriptionProgress.update {
                            it + (recordingId to TranscriptionProgress(recordingId, frac, label))
                        }
                    },
                )

                withContext(NonCancellable) {
                    voiceDao.deleteSegmentsForRecording(recordingId)
                    if (result.segments.isNotEmpty()) {
                        voiceDao.insertSegments(result.segments.map { it.toEntity() })
                    }
                    voiceDao.upsertRecording(
                        recEntity.copy(
                            languageCode = languageCode,
                            transcriptionStatus = TranscriptionStatus.COMPLETED.name,
                            transcriptionEngine = result.engineUsed.name,
                            isOfflineTranscription = result.isOffline,
                            updatedAtMs = System.currentTimeMillis(),
                        ),
                    )
                }
                AppResult.Success(result.segments)
            } catch (t: Throwable) {
                withContext(NonCancellable) {
                    voiceDao.upsertRecording(
                        recEntity.copy(
                            transcriptionStatus = TranscriptionStatus.FAILED.name,
                            updatedAtMs = System.currentTimeMillis(),
                        ),
                    )
                }
                AppResult.Error(AppError.UnknownError(t.message ?: "Transcription failed", t))
            } finally {
                _transcriptionProgress.update { it - recordingId }
            }
        }.await()
    }

    override suspend fun saveBookmark(bookmark: AudioBookmark): AppResult<AudioBookmark> = withContext(Dispatchers.IO) {
        runCatching {
            voiceDao.upsertBookmark(bookmark.toEntity())
            AppResult.Success(bookmark)
        }.getOrElse { AppResult.Error(AppError.EncryptionError("Save bookmark failed", it)) }
    }

    override suspend fun deleteBookmark(bookmarkId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        voiceDao.deleteBookmark(bookmarkId)
        AppResult.Success(Unit)
    }

    override fun observeLanguageModels(): Flow<List<SpeechLanguageModel>> =
        voiceDao.observeLanguageModels().map { list ->
            val models = if (list.isEmpty()) LanguageModelCatalog.defaultCatalog() else list.map { it.toDomain() }
            models.map { m ->
                val ready = modelDownloadManager.isModelFileReady(m)
                if (ready && m.status == ModelDownloadStatus.NOT_DOWNLOADED) {
                    m.copy(status = ModelDownloadStatus.DOWNLOADED, downloadedBytes = m.sizeBytes)
                } else {
                    m
                }
            }
        }

    override suspend fun downloadLanguageModel(languageCode: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        seedDefaultLanguageModelsIfNeeded()
        val entity = voiceDao.getLanguageModel(languageCode)
            ?: return@withContext AppResult.Error(AppError.NotFoundError("Language model not found"))
        val model = entity.toDomain()
        modelDownloadManager.startOrResumeDownload(model) { code, status, downloadedBytes, error ->
            val latest = voiceDao.getLanguageModel(code) ?: return@startOrResumeDownload
            voiceDao.upsertLanguageModel(
                latest.copy(
                    status = status.name,
                    downloadedBytes = downloadedBytes,
                    errorMessage = error,
                ),
            )
            // Sync any sibling languages that share the exact same model file upon completion
            if (status == ModelDownloadStatus.DOWNLOADED) {
                LanguageModelCatalog.defaultCatalog()
                    .filter { it.modelFileName == latest.modelFileName && it.code != code }
                    .forEach { sibling ->
                        val sibEntity = voiceDao.getLanguageModel(sibling.code)
                        if (sibEntity != null && sibEntity.status != ModelDownloadStatus.DOWNLOADED.name) {
                            voiceDao.upsertLanguageModel(
                                sibEntity.copy(
                                    status = ModelDownloadStatus.DOWNLOADED.name,
                                    downloadedBytes = sibEntity.sizeBytes,
                                    errorMessage = null,
                                ),
                            )
                        }
                    }
            }
        }
        AppResult.Success(Unit)
    }

    override suspend fun pauseLanguageModelDownload(languageCode: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        modelDownloadManager.pauseDownload(languageCode)
        val existing = voiceDao.getLanguageModel(languageCode) ?: return@withContext AppResult.Success(Unit)
        voiceDao.upsertLanguageModel(existing.copy(status = ModelDownloadStatus.PAUSED.name))
        AppResult.Success(Unit)
    }

    override suspend fun cancelLanguageModelDownload(languageCode: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = voiceDao.getLanguageModel(languageCode) ?: return@withContext AppResult.Success(Unit)
        modelDownloadManager.cancelDownload(existing.toDomain())
        voiceDao.upsertLanguageModel(
            existing.copy(
                status = ModelDownloadStatus.NOT_DOWNLOADED.name,
                downloadedBytes = 0L,
                errorMessage = null,
            ),
        )
        AppResult.Success(Unit)
    }

    override suspend fun deleteLanguageModel(languageCode: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val existing = voiceDao.getLanguageModel(languageCode) ?: return@withContext AppResult.Success(Unit)
        voiceDao.upsertLanguageModel(
            existing.copy(
                status = ModelDownloadStatus.NOT_DOWNLOADED.name,
                downloadedBytes = 0L,
                errorMessage = null,
            ),
        )
        val stillUsedByOther = LanguageModelCatalog.defaultCatalog()
            .filter { it.code != languageCode && it.modelFileName == existing.modelFileName }
            .any { sib ->
                voiceDao.getLanguageModel(sib.code)?.status == ModelDownloadStatus.DOWNLOADED.name
            }
        modelDownloadManager.deleteModelFileIfUnused(existing.modelFileName, stillUsedByOther)
        AppResult.Success(Unit)
    }

    override suspend fun setDefaultLanguage(languageCode: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        seedDefaultLanguageModelsIfNeeded()
        voiceDao.setDefaultLanguage(languageCode)
        AppResult.Success(Unit)
    }

    override suspend fun addCustomLanguageModel(model: SpeechLanguageModel): AppResult<Unit> = withContext(Dispatchers.IO) {
        voiceDao.upsertLanguageModel(model.toEntity())
        AppResult.Success(Unit)
    }

    private fun AudioRecording.toEntity(): AudioRecordingEntity {
        val aad = "audio_recordings:$id"
        return AudioRecordingEntity(
            id = id,
            noteId = noteId,
            encryptedTitle = crypto.encryptField(title, aad),
            encryptedFileName = crypto.encryptField(encryptedFileName, aad),
            mimeType = mimeType,
            durationMs = durationMs,
            fileSizeBytes = fileSizeBytes,
            sampleRateHz = sampleRateHz,
            encryptedWaveformJson = crypto.encryptField(json.encodeToString(waveformAmplitudes), aad),
            languageCode = languageCode,
            transcriptionStatus = transcriptionStatus.name,
            transcriptionEngine = transcriptionEngine?.name,
            isOfflineTranscription = isOfflineTranscription,
            createdAtMs = createdAtMs,
            updatedAtMs = updatedAtMs,
        )
    }

    private fun AudioRecordingEntity.toDomain(): AudioRecording {
        val aad = "audio_recordings:$id"
        val waveJson = crypto.decryptField(encryptedWaveformJson, aad)
        return AudioRecording(
            id = id,
            noteId = noteId,
            title = crypto.decryptField(encryptedTitle, aad),
            encryptedFileName = crypto.decryptField(encryptedFileName, aad),
            mimeType = mimeType,
            durationMs = durationMs,
            fileSizeBytes = fileSizeBytes,
            sampleRateHz = sampleRateHz,
            waveformAmplitudes = runCatching { json.decodeFromString<List<Float>>(waveJson) }.getOrDefault(emptyList()),
            languageCode = languageCode,
            transcriptionStatus = runCatching { TranscriptionStatus.valueOf(transcriptionStatus) }.getOrDefault(TranscriptionStatus.IDLE),
            transcriptionEngine = transcriptionEngine?.let { runCatching { TranscriptionEngineType.valueOf(it) }.getOrNull() },
            isOfflineTranscription = isOfflineTranscription,
            createdAtMs = createdAtMs,
            updatedAtMs = updatedAtMs,
        )
    }

    private fun TranscriptSegment.toEntity(): TranscriptSegmentEntity {
        val aad = "transcript_segments:$id"
        return TranscriptSegmentEntity(
            id = id,
            recordingId = recordingId,
            startMs = startMs,
            endMs = endMs,
            encryptedText = crypto.encryptField(text, aad),
            sortOrder = sortOrder,
            isEdited = isEdited,
        )
    }

    private fun TranscriptSegmentEntity.toDomain(): TranscriptSegment {
        val aad = "transcript_segments:$id"
        return TranscriptSegment(
            id = id,
            recordingId = recordingId,
            startMs = startMs,
            endMs = endMs,
            text = crypto.decryptField(encryptedText, aad),
            sortOrder = sortOrder,
            isEdited = isEdited,
        )
    }

    private fun AudioBookmark.toEntity(): AudioBookmarkEntity {
        val aad = "audio_bookmarks:$id"
        return AudioBookmarkEntity(
            id = id,
            recordingId = recordingId,
            timestampMs = timestampMs,
            encryptedTitle = crypto.encryptField(title, aad),
            encryptedDescription = crypto.encryptField(description, aad),
            linkedSegmentId = linkedSegmentId,
            createdAtMs = createdAtMs,
        )
    }

    private fun AudioBookmarkEntity.toDomain(): AudioBookmark {
        val aad = "audio_bookmarks:$id"
        return AudioBookmark(
            id = id,
            recordingId = recordingId,
            timestampMs = timestampMs,
            title = crypto.decryptField(encryptedTitle, aad),
            description = crypto.decryptField(encryptedDescription, aad),
            linkedSegmentId = linkedSegmentId,
            createdAtMs = createdAtMs,
        )
    }

    private fun SpeechLanguageModel.toEntity() = SpeechLanguageModelEntity(
        code = code,
        displayName = displayName,
        nativeName = nativeName,
        modelTierName = modelTierName,
        modelFileName = modelFileName,
        downloadUrl = downloadUrl,
        sha256Checksum = sha256Checksum,
        sizeBytes = sizeBytes,
        downloadedBytes = downloadedBytes,
        status = status.name,
        supportsOfflineWhisper = supportsOfflineWhisper,
        supportsSystemRecognizer = supportsSystemRecognizer,
        isDefault = isDefault,
        errorMessage = errorMessage,
    )

    private fun SpeechLanguageModelEntity.toDomain() = SpeechLanguageModel(
        code = code,
        displayName = displayName,
        nativeName = nativeName,
        modelTierName = modelTierName,
        modelFileName = modelFileName,
        downloadUrl = downloadUrl,
        sha256Checksum = sha256Checksum,
        sizeBytes = sizeBytes,
        downloadedBytes = downloadedBytes,
        status = runCatching { ModelDownloadStatus.valueOf(status) }.getOrDefault(ModelDownloadStatus.NOT_DOWNLOADED),
        supportsOfflineWhisper = supportsOfflineWhisper,
        supportsSystemRecognizer = supportsSystemRecognizer,
        isDefault = isDefault,
        errorMessage = errorMessage,
    )
}
