package com.notevora.notely.core.speech

import com.notevora.notely.domain.model.ModelDownloadStatus
import com.notevora.notely.domain.model.SpeechLanguageModel

/**
 * Extensible catalog of downloadable Whisper GGML offline speech models
 * paired with verified SHA-256 checksums from ggerganov/whisper.cpp.
 */
object LanguageModelCatalog {

    private const val BASE_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main"

    private const val TINY_EN_FILE = "ggml-tiny.en.bin"
    private const val TINY_EN_SIZE = 77_704_715L
    private const val TINY_EN_SHA = "921e4cf8686fdd993dcd081a5da5b6c365bfde1162e72b08d75ac75289920b1f"

    private const val BASE_MULTI_FILE = "ggml-base.bin"
    private const val BASE_MULTI_SIZE = 147_951_465L
    private const val BASE_MULTI_SHA = "60ed5bc3dd14eea856493d334349b405782ddcaf0028d4b5df4088345fba2efe"

    private const val SMALL_MULTI_FILE = "ggml-small.bin"
    private const val SMALL_MULTI_SIZE = 487_601_967L
    private const val SMALL_MULTI_SHA = "1be3a9b2063867b937e64e2ec7483364a79917e157fa98c5d94b5c1fffea987b"

    fun defaultCatalog(): List<SpeechLanguageModel> = listOf(
        SpeechLanguageModel(
            code = "en",
            displayName = "English",
            nativeName = "English",
            modelTierName = "Whisper Tiny EN (Fast Offline)",
            modelFileName = TINY_EN_FILE,
            downloadUrl = "$BASE_URL/$TINY_EN_FILE",
            sha256Checksum = TINY_EN_SHA,
            sizeBytes = TINY_EN_SIZE,
            isDefault = true,
        ),
        multiModel("ta", "Tamil", "தமிழ்", useSmall = true),
        multiModel("hi", "Hindi", "हिन्दी", useSmall = false),
        multiModel("te", "Telugu", "తెలుగు", useSmall = true),
        multiModel("ml", "Malayalam", "മലയാളം", useSmall = true),
        multiModel("kn", "Kannada", "ಕನ್ನಡ", useSmall = true),
        multiModel("bn", "Bengali", "বাংলা", useSmall = false),
        multiModel("mr", "Marathi", "मराठी", useSmall = false),
        multiModel("fr", "French", "Français", useSmall = false),
        multiModel("de", "German", "Deutsch", useSmall = false),
        multiModel("es", "Spanish", "Español", useSmall = false),
        multiModel("ja", "Japanese", "日本語", useSmall = false),
        multiModel("zh", "Chinese", "中文", useSmall = false),
    )

    private fun multiModel(
        code: String,
        displayName: String,
        nativeName: String,
        useSmall: Boolean,
    ): SpeechLanguageModel = SpeechLanguageModel(
        code = code,
        displayName = displayName,
        nativeName = nativeName,
        modelTierName = if (useSmall) "Whisper Small Multilingual" else "Whisper Base Multilingual",
        modelFileName = if (useSmall) SMALL_MULTI_FILE else BASE_MULTI_FILE,
        downloadUrl = if (useSmall) "$BASE_URL/$SMALL_MULTI_FILE" else "$BASE_URL/$BASE_MULTI_FILE",
        sha256Checksum = if (useSmall) SMALL_MULTI_SHA else BASE_MULTI_SHA,
        sizeBytes = if (useSmall) SMALL_MULTI_SIZE else BASE_MULTI_SIZE,
        status = ModelDownloadStatus.NOT_DOWNLOADED,
        supportsOfflineWhisper = true,
        supportsSystemRecognizer = true,
        isDefault = false,
    )
}
