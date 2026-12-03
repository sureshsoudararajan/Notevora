package com.notevora.notely.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeGeneratorTest {

    @Test
    fun buildsValidUpiUriAndEncodesQrMatrix() {
        val uri = QrCodeGenerator.buildUpiPaymentUri("sureshsoundararajan18@ptyes", "Suresh Soundararajan")
        assertTrue(uri.startsWith("upi://pay?pa="))
        assertTrue(uri.contains("Suresh%20Soundararajan"))
        assertTrue(uri.endsWith("&cu=INR"))

        val matrix = QrCodeGenerator.encodeUtf8(uri)
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size * matrix.size, matrix.modules.size)
        // Top-left finder corner (0,0) must be dark
        assertTrue(matrix[0, 0])
    }
}
