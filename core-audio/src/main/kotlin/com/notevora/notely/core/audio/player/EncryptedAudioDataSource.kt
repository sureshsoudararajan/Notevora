package com.notevora.notely.core.audio.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.notevora.notely.core.security.vault.VaultCryptoManager
import java.io.File
import java.io.IOException

/**
 * Custom Media3 DataSource that decrypts Chunked AES-256-GCM audio recordings on the fly
 * in memory using O(1) random-access chunk decryption. Never writes plaintext audio to disk.
 */
@OptIn(UnstableApi::class)
class EncryptedAudioDataSource(
    private val vaultCryptoManager: VaultCryptoManager,
    private val resolveFileByUri: (Uri) -> File,
) : BaseDataSource(/* isNetwork = */ false) {

    class Factory(
        private val vaultCryptoManager: VaultCryptoManager,
        private val resolveFileByUri: (Uri) -> File,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            EncryptedAudioDataSource(vaultCryptoManager, resolveFileByUri)
    }

    private var currentUri: Uri? = null
    private var encryptedFile: File? = null
    private var bytesRemaining: Long = 0L
    private var readPosition: Long = 0L
    private var opened: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        currentUri = uri
        transferInitializing(dataSpec)
        val file = resolveFileByUri(uri)
        if (!file.exists()) {
            throw IOException("Encrypted audio file missing: ${file.name}")
        }
        encryptedFile = file
        val totalLength = vaultCryptoManager.readEncryptedFileLength(file)
        if (dataSpec.position > totalLength) {
            throw IOException("Seek position out of range")
        }
        readPosition = dataSpec.position
        bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            minOf(dataSpec.length, totalLength - readPosition)
        } else {
            totalLength - readPosition
        }
        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val file = encryptedFile ?: return C.RESULT_END_OF_INPUT

        val toRead = minOf(length.toLong(), bytesRemaining).toInt()
        val bytesRead = try {
            vaultCryptoManager.readEncryptedFileRange(
                encryptedFile = file,
                offset = readPosition,
                dest = buffer,
                destOffset = offset,
                length = toRead,
            )
        } catch (t: Throwable) {
            throw IOException("Encrypted audio decryption failed", t)
        }
        if (bytesRead <= 0) return C.RESULT_END_OF_INPUT

        readPosition += bytesRead
        bytesRemaining -= bytesRead
        bytesTransferred(bytesRead)
        return bytesRead
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        currentUri = null
        encryptedFile = null
        if (opened) {
            opened = false
            transferEnded()
        }
    }
}
