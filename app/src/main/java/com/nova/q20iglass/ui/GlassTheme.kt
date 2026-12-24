package com.nova.q20iglass.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class GlassPalette(
    val name: String,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val glassTop: Color,
    val glassMid: Color,
    val glassBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val accent: Color,
    val isDark: Boolean
)

data class AccentOption(val name: String, val color: Color)

object GlassThemes {
    val themeNames: List<String> = listOf("Arctic", "Ocean", "Violet", "Midnight")
    val accents: List<AccentOption> = listOf(
        AccentOption("Cyan", Color(0xFF22B8FF)),
        AccentOption("Azure", Color(0xFF3B82F6)),
        AccentOption("Violet", Color(0xFF8B5CF6)),
        AccentOption("Rose", Color(0xFFEC4899)),
        AccentOption("Teal", Color(0xFF14B8A6)),
        AccentOption("Amber", Color(0xFFF59E0B))
    )

    fun palette(themeIndex: Int, accentIndex: Int): GlassPalette {
        val accent = accents[accentIndex.coerceIn(0, accents.lastIndex)].color
        return when (themeIndex.coerceIn(0, 3)) {
            0 -> GlassPalette(
                name = "Arctic",
                backgroundTop = Color(0xFF0C1735),
                backgroundBottom = Color(0xFF3B2F76),
                glassTop = Color(0xFFF4F9FF),
                glassMid = Color(0xFFC9DEFF),
                glassBottom = Color(0xFFB2A4F4),
                textPrimary = Color(0xFF0A1937),
                textSecondary = Color(0xFF34486C),
                border = Color.White.copy(alpha = 0.66f),
                accent = accent,
                isDark = false
            )
            1 -> GlassPalette(
                name = "Ocean",
                backgroundTop = Color(0xFF041B33),
                backgroundBottom = Color(0xFF0B557C),
                glassTop = Color(0xFFF0FBFF),
                glassMid = Color(0xFFB7E2FF),
                glassBottom = Color(0xFF86B8F7),
                textPrimary = Color(0xFF061D33),
                textSecondary = Color(0xFF2C4D69),
                border = Color.White.copy(alpha = 0.64f),
                accent = accent,
                isDark = false
            )
            2 -> GlassPalette(
                name = "Violet",
                backgroundTop = Color(0xFF170A36),
                backgroundBottom = Color(0xFF57308F),
                glassTop = Color(0xFFF8F1FF),
                glassMid = Color(0xFFDCC8FF),
                glassBottom = Color(0xFFB99DF5),
                textPrimary = Color(0xFF190B39),
                textSecondary = Color(0xFF4A3A6E),
                border = Color.White.copy(alpha = 0.62f),
                accent = accent,
                isDark = false
            )
            else -> GlassPalette(
                name = "Midnight",
                backgroundTop = Color(0xFF060A16),
                backgroundBottom = Color(0xFF1B2550),
                glassTop = Color(0xFF303D68),
                glassMid = Color(0xFF1C274A),
                glassBottom = Color(0xFF141A37),
                textPrimary = Color(0xFFF4F8FF),
                textSecondary = Color(0xFFB6C5E7),
                border = Color.White.copy(alpha = 0.28f),
                accent = accent,
                isDark = true
            )
        }
    }
}

val LocalGlassPalette = staticCompositionLocalOf { GlassThemes.palette(0, 0) }

private val Q20iTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 17.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp
    )
)

@Composable
fun Q20iGlassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF1F7AE0),
            secondary = Color(0xFF7C5CE6),
            surface = Color(0xFFEAF3FF),
            onSurface = Color(0xFF0A1937)
        ),
        typography = Q20iTypography,
        content = content
    )
}
