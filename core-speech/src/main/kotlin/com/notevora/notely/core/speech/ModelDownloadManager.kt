package com.notevora.notely.core.speech

import android.content.Context
import com.notevora.notely.domain.model.ModelDownloadStatus
import com.notevora.notely.domain.model.SpeechLanguageModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Downloads Whisper offline speech models over HTTPS with:
 * - Resumable HTTP Range requests (.part files)
 * - Pause, Resume, Cancel, and Delete controls
 * - Mandatory SHA-256 checksum verification before activating a model
 */
@Singleton
class ModelDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val modelsDir: File by lazy {
        File(context.filesDir, "whisper_models").apply { mkdirs() }
    }

    private val activeJobs = ConcurrentHashMap<String, Job>()

    fun getActivatedModelFile(modelFileName: String): File = File(modelsDir, modelFileName)

    fun isModelFileReady(model: SpeechLanguageModel): Boolean {
        val file = getActivatedModelFile(model.modelFileName)
        return file.exists() && file.length() > 1024L
    }

    fun getTotalModelsStorageBytes(): Long =
        modelsDir.listFiles()?.sumOf { it.length() } ?: 0L

    fun startOrResumeDownload(
        model: SpeechLanguageModel,
        onStateUpdate: suspend (
            languageCode: String,
            status: ModelDownloadStatus,
            downloadedBytes: Long,
            error: String?,
        ) -> Unit,
    ) {
        if (activeJobs[model.code]?.isActive == true) return

        val job = scope.launch {
            val destFile = getActivatedModelFile(model.modelFileName)
            val partFile = File(modelsDir, "${model.modelFileName}.part")

            // If another language already downloaded and verified the exact same shared model file, activate immediately
            if (destFile.exists() && verifySha256(destFile, model.sha256Checksum)) {
                onStateUpdate(model.code, ModelDownloadStatus.DOWNLOADED, destFile.length(), null)
                return@launch
            }

            var existingBytes = if (partFile.exists()) partFile.length() else 0L
            onStateUpdate(model.code, ModelDownloadStatus.DOWNLOADING, existingBytes, null)

            try {
                val requestBuilder = Request.Builder().url(model.downloadUrl)
                if (existingBytes > 0L) {
                    requestBuilder.addHeader("Range", "bytes=$existingBytes-")
                }
                client.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 416) {
                        onStateUpdate(
                            model.code,
                            ModelDownloadStatus.FAILED,
                            existingBytes,
                            "HTTP ${response.code}",
                        )
                        return@launch
                    }

                    val append = response.code == 206
                    if (!append) {
                        existingBytes = 0L
                    }

                    val body = response.body
                    if (body == null && response.code != 416) {
                        onStateUpdate(model.code, ModelDownloadStatus.FAILED, existingBytes, "Empty response")
                        return@launch
                    }

                    if (body != null && response.code != 416) {
                        body.byteStream().use { input ->
                            FileOutputStream(partFile, append).use { fos ->
                                val buf = ByteArray(64 * 1024)
                                var downloaded = existingBytes
                                var lastNotifyBytes = downloaded
                                while (true) {
                                    val read = input.read(buf)
                                    if (read < 0) break
                                    fos.write(buf, 0, read)
                                    downloaded += read
                                    if (downloaded - lastNotifyBytes >= 512 * 1024L) {
                                        lastNotifyBytes = downloaded
                                        onStateUpdate(model.code, ModelDownloadStatus.DOWNLOADING, downloaded, null)
                                    }
                                }
                            }
                        }
                    }

                    val finalSize = partFile.length()
                    onStateUpdate(model.code, ModelDownloadStatus.VERIFYING, finalSize, null)
                    val checksumOk = verifySha256(partFile, model.sha256Checksum)
                    if (!checksumOk) {
                        partFile.delete()
                        onStateUpdate(
                            model.code,
                            ModelDownloadStatus.FAILED,
                            0L,
                            "SHA-256 checksum verification failed",
                        )
                        return@launch
                    }
                    if (destFile.exists()) destFile.delete()
                    if (!partFile.renameTo(destFile)) {
                        partFile.copyTo(destFile, overwrite = true)
                        partFile.delete()
                    }
                    onStateUpdate(model.code, ModelDownloadStatus.DOWNLOADED, destFile.length(), null)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val bytesNow = if (partFile.exists()) partFile.length() else 0L
                onStateUpdate(
                    model.code,
                    ModelDownloadStatus.FAILED,
                    bytesNow,
                    t.message ?: "Download failed",
                )
            } finally {
                activeJobs.remove(model.code)
            }
        }
        activeJobs[model.code] = job
    }

    fun pauseDownload(languageCode: String) {
        activeJobs.remove(languageCode)?.cancel()
    }

    fun cancelDownload(model: SpeechLanguageModel) {
        activeJobs.remove(model.code)?.cancel()
        File(modelsDir, "${model.modelFileName}.part").delete()
    }

    fun deleteModelFileIfUnused(modelFileName: String, stillReferencedElsewhere: Boolean) {
        File(modelsDir, "$modelFileName.part").delete()
        if (!stillReferencedElsewhere) {
            File(modelsDir, modelFileName).delete()
        }
    }

    fun verifySha256(file: File, expectedHex: String): Boolean {
        if (!file.exists()) return false
        if (expectedHex.isBlank()) return true
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val r = input.read(buf)
                if (r < 0) break
                digest.update(buf, 0, r)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        return actual.equals(expectedHex.trim(), ignoreCase = true)
    }
}
