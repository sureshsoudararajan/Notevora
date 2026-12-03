package com.notevora.notely.core.speech

data class NativeTranscriptSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

fun interface WhisperProgressCallback {
    fun onProgress(percent: Int)
}

/**
 * JNI bridge to native whisper.cpp (libnotely_whisper.so).
 */
object WhisperNativeBridge {
    val isNativeLoaded: Boolean = try {
        System.loadLibrary("notely_whisper")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    external fun nativeInitContext(modelPath: String): Long
    external fun nativeFreeContext(contextPtr: Long)
    external fun nativeTranscribeFloatPcm(
        contextPtr: Long,
        pcmData: FloatArray,
        languageCode: String,
        numThreads: Int,
        progressCallback: WhisperProgressCallback?,
    ): Array<NativeTranscriptSegment>?
}
