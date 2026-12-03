package com.notevora.notely.core.audio.recorder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WavAudioCodecTest {

    @Test
    fun createsValidRiffWaveHeaderAndComputesDuration() {
        val pcmBytes = 32_000L * 5L // 5 seconds of 16kHz 16-bit mono
        val header = WavAudioCodec.createWavHeader(pcmBytes)
        assertEquals(WavAudioCodec.WAV_HEADER_BYTES, header.size)
        assertEquals("RIFF", String(header, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(header, 8, 4, Charsets.US_ASCII))
        assertEquals(5000L, WavAudioCodec.computeDurationMs(pcmBytes))
    }

    @Test
    fun computesNormalizedAmplitudeWithinUnitBounds() {
        val silent = ShortArray(100) { 0 }
        assertEquals(0f, WavAudioCodec.computeNormalizedAmplitude(silent, silent.size), 0.001f)

        val loud = ShortArray(100) { 30000 }
        val amp = WavAudioCodec.computeNormalizedAmplitude(loud, loud.size)
        assertTrue(amp in 0.9f..1.0f)
    }
}
