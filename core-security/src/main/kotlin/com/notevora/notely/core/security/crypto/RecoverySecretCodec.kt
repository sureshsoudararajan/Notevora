package com.notevora.notely.core.security.crypto

import java.security.MessageDigest

/**
 * Generates and validates human-transcribable 256-bit recovery secrets grouped in 4-char blocks
 * with an embedded 2-byte SHA-256 check suffix to catch transcription typos early.
 */
object RecoverySecretCodec {

    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // Crockford-like unambiguous 32-char alphabet

    fun generateRecoverySecret(): String {
        val entropy = CryptoPrimitives.randomBytes(32)
        val digest = MessageDigest.getInstance("SHA-256").digest(entropy)
        val payloadWithCheck = entropy + byteArrayOf(digest[0], digest[1])
        val encoded = encodeBase32(payloadWithCheck)
        CryptoPrimitives.zeroize(entropy)
        return encoded.chunked(4).joinToString("-")
    }

    fun normalizeAndValidate(input: String): String? {
        val cleaned = input.uppercase().filter { it in ALPHABET }
        val decoded = decodeBase32(cleaned) ?: return null
        if (decoded.size != 34) return null
        if (encodeBase32(decoded) != cleaned) {
            CryptoPrimitives.zeroize(decoded)
            return null
        }
        val entropy = decoded.copyOfRange(0, 32)
        val expectedCheck = MessageDigest.getInstance("SHA-256").digest(entropy)
        val valid = expectedCheck[0] == decoded[32] && expectedCheck[1] == decoded[33]
        CryptoPrimitives.zeroize(decoded, entropy)
        return if (valid) cleaned.chunked(4).joinToString("-") else null
    }

    private fun encodeBase32(bytes: ByteArray): String {
        val sb = StringBuilder()
        var buffer = 0
        var bitsLeft = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                sb.append(ALPHABET[index])
                bitsLeft -= 5
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            sb.append(ALPHABET[index])
        }
        return sb.toString()
    }

    private fun decodeBase32(text: String): ByteArray? {
        val out = ArrayList<Byte>(text.length * 5 / 8)
        var buffer = 0
        var bitsLeft = 0
        for (ch in text) {
            val valIdx = ALPHABET.indexOf(ch)
            if (valIdx < 0) return null
            buffer = (buffer shl 5) or valIdx
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }
}
