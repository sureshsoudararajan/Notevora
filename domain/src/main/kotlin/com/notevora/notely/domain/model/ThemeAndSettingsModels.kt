package com.notevora.notely.domain.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED_BLACK,
}

enum class ThemeColorPreset(
    val displayName: String,
    val seedColorArgb: Long,
) {
    BLUE("Ocean Blue", 0xFF1E63E9),
    PURPLE("Royal Purple", 0xFF7C4DFF),
    GREEN("Forest Green", 0xFF2E7D32),
    TEAL("Deep Teal", 0xFF00796B),
    ORANGE("Sunset Orange", 0xFFE65100),
    RED("Crimson Red", 0xFFC62828),
    PINK("Rose Pink", 0xFFC2185B),
    INDIGO("Night Indigo", 0xFF3949AB),
    GREY("Slate Grey", 0xFF546E7A),
    BROWN("Warm Espresso", 0xFF6D4C41),
    CUSTOM("Custom Color", 0xFF1E63E9),
}

data class ThemeConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val colorPreset: ThemeColorPreset = ThemeColorPreset.BLUE,
    val customAccentArgb: Long = 0xFF1E63E9,
) {
    val effectiveSeedColorArgb: Long
        get() = if (colorPreset == ThemeColorPreset.CUSTOM) customAccentArgb else colorPreset.seedColorArgb
}

data class AppSettings(
    val autoTranscribeAfterRecording: Boolean = true,
    val defaultSpeechLanguageCode: String = "en",
    val preferOfflineTranscription: Boolean = true,
    val allowOnlineSpeechConsent: Boolean = false,
    val defaultPlaybackSpeed: Float = 1.0f,
    val defaultSortOrder: NoteSortOrder = NoteSortOrder.UPDATED_DESC,
    val confirmBeforeDelete: Boolean = true,
    val showProductivityOverviewOnHome: Boolean = true,
    val autoSaveEnabled: Boolean = true,
)
