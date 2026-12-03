package com.notevora.notely.core.security.crypto

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

/**
 * Chunked authenticated AES-256-GCM file cipher supporting streaming encryption/decryption
 * and O(1) random-access byte-range reads (used for encrypted voice playback seeking
 * without writing plaintext temporary files to disk).
 *
 * File layout:
 * - Header (33 bytes):
 *   - Magic: "NVEC" (4 bytes)
 *   - Version: 1 (1 byte)
 *   - PlaintextChunkSize: int32 BE (4 bytes, default 65536)
 *   - PlaintextTotalLength: int64 BE (8 bytes)
 *   - FileId: 16 random bytes (bound into every chunk's AAD)
 * - Chunks 0..N-1:
 *   - Each chunk: [12-byte IV | ciphertext (plainChunkLen bytes) | 16-byte GCM tag]
 */
object ChunkedEncryptedFile {

    private val MAGIC = byteArrayOf('N'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte(), 'C'.code.toByte())
    private const val VERSION: Byte = 1
    const val HEADER_SIZE = 33
    const val DEFAULT_CHUNK_SIZE = 65536

    data class FileHeader(
        val chunkSize: Int,
        val plaintextLength: Long,
        val fileId: ByteArray,
    )

    fun encryptStream(
        keyBytes: ByteArray,
        input: InputStream,
        outputFile: File,
        chunkSize: Int = DEFAULT_CHUNK_SIZE,
    ): Long {
        val tempFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
        outputFile.parentFile?.mkdirs()
        val fileId = CryptoPrimitives.randomBytes(16)
        var totalPlaintext = 0L

        RandomAccessFile(tempFile, "rw").use { raf ->
            raf.setLength(0)
            // Reserve header space
            raf.write(ByteArray(HEADER_SIZE))

            val buffer = ByteArray(chunkSize)
            var chunkIndex = 0L
            while (true) {
                val read = readFullyChunk(input, buffer)
                if (read <= 0) break
                val plainSlice = if (read == buffer.size) buffer else buffer.copyOf(read)
                val aad = buildChunkAad(fileId, chunkIndex)
                val encryptedChunk = CryptoPrimitives.encryptAesGcm(keyBytes, plainSlice, aad)
                raf.write(encryptedChunk)
                totalPlaintext += read
                chunkIndex++
            }
            // Write finalized header with exact plaintextLength
            raf.seek(0)
            val header = ByteBuffer.allocate(HEADER_SIZE)
                .put(MAGIC)
                .put(VERSION)
                .putInt(chunkSize)
                .putLong(totalPlaintext)
                .put(fileId)
                .array()
            raf.write(header)
        }
        if (outputFile.exists()) outputFile.delete()
        if (!tempFile.renameTo(outputFile)) {
            tempFile.copyTo(outputFile, overwrite = true)
            tempFile.delete()
        }
        return totalPlaintext
    }

    fun encryptBytes(keyBytes: ByteArray, plaintext: ByteArray, outputFile: File): Long {
        return plaintext.inputStream().use { encryptStream(keyBytes, it, outputFile) }
    }

    fun decryptToStream(keyBytes: ByteArray, encryptedFile: File, output: OutputStream) {
        RandomAccessFile(encryptedFile, "r").use { raf ->
            val header = readHeader(raf)
            if (header.plaintextLength == 0L) return
            val chunkCount = ((header.plaintextLength + header.chunkSize - 1) / header.chunkSize).toInt()
            for (i in 0 until chunkCount) {
                val plainChunk = readAndDecryptChunk(raf, header, keyBytes, i.toLong())
                output.write(plainChunk)
            }
        }
    }

    fun decryptAllBytes(keyBytes: ByteArray, encryptedFile: File): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        decryptToStream(keyBytes, encryptedFile, out)
        return out.toByteArray()
    }

    fun readPlaintextLength(encryptedFile: File): Long {
        if (!encryptedFile.exists() || encryptedFile.length() < HEADER_SIZE) return 0L
        RandomAccessFile(encryptedFile, "r").use { raf ->
            return readHeader(raf).plaintextLength
        }
    }

    /**
     * Reads [length] decrypted bytes starting at plaintext [offset] in O(1) chunk seeks.
     * Returns number of bytes read, or -1 at EOF.
     */
    fun readRange(
        keyBytes: ByteArray,
        encryptedFile: File,
        offset: Long,
        dest: ByteArray,
        destOffset: Int,
        length: Int,
    ): Int {
        if (length == 0) return 0
        RandomAccessFile(encryptedFile, "r").use { raf ->
            val header = readHeader(raf)
            if (offset >= header.plaintextLength) return -1
            val toRead = minOf(length.toLong(), header.plaintextLength - offset).toInt()
            var remaining = toRead
            var curPlainPos = offset
            var curDestPos = destOffset

            while (remaining > 0) {
                val chunkIndex = curPlainPos / header.chunkSize
                val offsetInChunk = (curPlainPos % header.chunkSize).toInt()
                val plainChunk = readAndDecryptChunk(raf, header, keyBytes, chunkIndex)
                val copyLen = minOf(remaining, plainChunk.size - offsetInChunk)
                System.arraycopy(plainChunk, offsetInChunk, dest, curDestPos, copyLen)
                plainChunk.fill(0)
                curPlainPos += copyLen
                curDestPos += copyLen
                remaining -= copyLen
            }
            return toRead
        }
    }

    private fun readHeader(raf: RandomAccessFile): FileHeader {
        require(raf.length() >= HEADER_SIZE) { "Encrypted file header missing" }
        raf.seek(0)
        val headerBytes = ByteArray(HEADER_SIZE)
        raf.readFully(headerBytes)
        val buf = ByteBuffer.wrap(headerBytes)
        val magic = ByteArray(4)
        buf.get(magic)
        require(magic.contentEquals(MAGIC)) { "Invalid encrypted file magic" }
        val version = buf.get()
        require(version == VERSION) { "Unsupported encrypted file version: $version" }
        val chunkSize = buf.getInt()
        val plaintextLength = buf.getLong()
        val fileId = ByteArray(16)
        buf.get(fileId)
        return FileHeader(chunkSize, plaintextLength, fileId)
    }

    private fun readAndDecryptChunk(
        raf: RandomAccessFile,
        header: FileHeader,
        keyBytes: ByteArray,
        chunkIndex: Long,
    ): ByteArray {
        val chunkStartPlain = chunkIndex * header.chunkSize
        val expectedPlainLen = minOf(header.chunkSize.toLong(), header.plaintextLength - chunkStartPlain).toInt()
        val encryptedChunkRecordLen = CryptoPrimitives.GCM_IV_BYTES + expectedPlainLen + CryptoPrimitives.GCM_TAG_BYTES
        val fullEncChunkStride = CryptoPrimitives.GCM_IV_BYTES + header.chunkSize + CryptoPrimitives.GCM_TAG_BYTES
        val fileOffset = HEADER_SIZE.toLong() + chunkIndex * fullEncChunkStride.toLong()
        raf.seek(fileOffset)
        val encRecord = ByteArray(encryptedChunkRecordLen)
        raf.readFully(encRecord)
        val aad = buildChunkAad(header.fileId, chunkIndex)
        return CryptoPrimitives.decryptAesGcm(keyBytes, encRecord, aad)
    }

    private fun buildChunkAad(fileId: ByteArray, chunkIndex: Long): ByteArray =
        ByteBuffer.allocate(16 + 8).put(fileId).putLong(chunkIndex).array()

    private fun readFullyChunk(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val r = input.read(buffer, total, buffer.size - total)
            if (r < 0) break
            total += r
        }
        return total
    }
}
