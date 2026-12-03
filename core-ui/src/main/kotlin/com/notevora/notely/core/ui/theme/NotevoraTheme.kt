package com.notevora.notely.core.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.notevora.notely.domain.model.ThemeConfig
import com.notevora.notely.domain.model.ThemeMode

object NoteColorPalette {
    val noteColors: List<Pair<String, Long>> = listOf(
        "Default" to 0L,
        "Sky" to 0xFFD7E8FF,
        "Mint" to 0xFFD4F5E2,
        "Amber" to 0xFFFFE8B8,
        "Coral" to 0xFFFFDAD6,
        "Lavender" to 0xFFEADDFF,
        "Rose" to 0xFFFFD8E4,
        "Teal" to 0xFFC7F0EC,
        "Sand" to 0xFFF3E5D8,
        "Sage" to 0xFFE2EAD5,
        "Slate" to 0xFFDFE4EA,
        "Indigo" to 0xFFDEE1FF,
    )

    fun resolveCardColor(rawArgb: Long?, isDark: Boolean): Color? {
        if (rawArgb == null || rawArgb == 0L) return null
        val base = Color(rawArgb)
        if (!isDark) return base
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(base.toArgb(), hsl)
        // Shift pastel note colors to rich low-luminance tones in dark/AMOLED themes
        hsl[1] = (hsl[1] * 0.65f).coerceIn(0.15f, 0.55f)
        hsl[2] = 0.22f
        return Color(ColorUtils.HSLToColor(hsl))
    }
}

object TonalPaletteBuilder {
    fun buildColorScheme(
        seedColorArgb: Long,
        isDark: Boolean,
        isAmoledBlack: Boolean,
    ): ColorScheme {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seedColorArgb.toInt(), hsl)
        val hue = hsl[0]
        val sat = hsl[1].coerceIn(0.25f, 0.90f)

        fun tone(h: Float, s: Float, l: Float): Color =
            Color(ColorUtils.HSLToColor(floatArrayOf((h + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))

        val secHue = (hue + 28f) % 360f
        val terHue = (hue + 64f) % 360f

        return if (!isDark) {
            val primary = tone(hue, sat, 0.42f)
            val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF101318) else Color.White
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = tone(hue, sat * 0.85f, 0.90f),
                onPrimaryContainer = tone(hue, sat, 0.14f),
                secondary = tone(secHue, sat * 0.55f, 0.42f),
                onSecondary = Color.White,
                secondaryContainer = tone(secHue, sat * 0.50f, 0.90f),
                onSecondaryContainer = tone(secHue, sat * 0.60f, 0.16f),
                tertiary = tone(terHue, sat * 0.65f, 0.42f),
                onTertiary = Color.White,
                tertiaryContainer = tone(terHue, sat * 0.60f, 0.90f),
                onTertiaryContainer = tone(terHue, sat * 0.65f, 0.16f),
                background = tone(hue, 0.14f, 0.985f),
                onBackground = Color(0xFF181A1F),
                surface = tone(hue, 0.14f, 0.985f),
                onSurface = Color(0xFF181A1F),
                surfaceVariant = tone(hue, 0.16f, 0.92f),
                onSurfaceVariant = Color(0xFF44474F),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = tone(hue, 0.14f, 0.96f),
                surfaceContainer = tone(hue, 0.14f, 0.94f),
                surfaceContainerHigh = tone(hue, 0.14f, 0.91f),
                surfaceContainerHighest = tone(hue, 0.15f, 0.88f),
                outline = tone(hue, 0.14f, 0.52f),
                outlineVariant = tone(hue, 0.14f, 0.80f),
                error = Color(0xFFBA1A1A),
                onError = Color.White,
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF410002),
            )
        } else {
            val bg = if (isAmoledBlack) Color.Black else tone(hue, 0.14f, 0.08f)
            val surfLow = if (isAmoledBlack) Color(0xFF090A0D) else tone(hue, 0.14f, 0.11f)
            val surf = if (isAmoledBlack) Color(0xFF111216) else tone(hue, 0.14f, 0.14f)
            val surfHigh = if (isAmoledBlack) Color(0xFF181A20) else tone(hue, 0.14f, 0.18f)
            val surfHighest = if (isAmoledBlack) Color(0xFF21242B) else tone(hue, 0.14f, 0.22f)
            darkColorScheme(
                primary = tone(hue, sat * 0.85f, 0.72f),
                onPrimary = tone(hue, sat, 0.14f),
                primaryContainer = tone(hue, sat * 0.75f, 0.28f),
                onPrimaryContainer = tone(hue, sat * 0.85f, 0.90f),
                secondary = tone(secHue, sat * 0.55f, 0.72f),
                onSecondary = tone(secHue, sat * 0.65f, 0.14f),
                secondaryContainer = tone(secHue, sat * 0.45f, 0.26f),
                onSecondaryContainer = tone(secHue, sat * 0.55f, 0.90f),
                tertiary = tone(terHue, sat * 0.60f, 0.72f),
                onTertiary = tone(terHue, sat * 0.65f, 0.14f),
                tertiaryContainer = tone(terHue, sat * 0.50f, 0.26f),
                onTertiaryContainer = tone(terHue, sat * 0.60f, 0.90f),
                background = bg,
                onBackground = Color(0xFFE6E8EE),
                surface = bg,
                onSurface = Color(0xFFE6E8EE),
                surfaceVariant = surfHigh,
                onSurfaceVariant = Color(0xFFC2C6D0),
                surfaceContainerLowest = bg,
                surfaceContainerLow = surfLow,
                surfaceContainer = surf,
                surfaceContainerHigh = surfHigh,
                surfaceContainerHighest = surfHighest,
                outline = tone(hue, 0.14f, 0.56f),
                outlineVariant = tone(hue, 0.14f, 0.28f),
                error = Color(0xFFFFB4AB),
                onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A),
                onErrorContainer = Color(0xFFFFDAD6),
            )
        }
    }
}

val NotevoraTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

val NotevoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NotevoraTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeConfig.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED_BLACK -> true
    }
    val isAmoled = themeConfig.themeMode == ThemeMode.AMOLED_BLACK

    val context = LocalContext.current
    val baseScheme = if (themeConfig.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamic = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        if (isAmoled) {
            dynamic.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF090A0D),
                surfaceContainer = Color(0xFF111216),
            )
        } else {
            dynamic
        }
    } else {
        TonalPaletteBuilder.buildColorScheme(
            seedColorArgb = themeConfig.effectiveSeedColorArgb,
            isDark = isDark,
            isAmoledBlack = isAmoled,
        )
    }

    val animatedScheme = baseScheme.copy(
        primary = animateColorAsState(baseScheme.primary, tween(250), label = "primary").value,
        primaryContainer = animateColorAsState(baseScheme.primaryContainer, tween(250), label = "primaryC").value,
        background = animateColorAsState(baseScheme.background, tween(250), label = "bg").value,
        surface = animateColorAsState(baseScheme.surface, tween(250), label = "surface").value,
    )

    MaterialTheme(
        colorScheme = animatedScheme,
        typography = NotevoraTypography,
        shapes = NotevoraShapes,
        content = content,
    )
}
