@file:OptIn(ExperimentalTextApi::class)

package com.egreen.biblereader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.egreen.biblereader.R

// ------------------------------------------------------------------ colours

data class Pal(
    val id: String,
    val name: String,
    val bg: Color,
    val surface: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val gold: Color,
    val line: Color,
    val hl: Color,
    val onAccent: Color,
    val dark: Boolean,
    /** Highlighter colours: gold, green, blue, rose. */
    val marks: List<Color>,
)

val PALETTES = listOf(
    Pal(
        "manuscript", "Illuminated Manuscript",
        bg = Color(0xFFF1E6CF), surface = Color(0xFFE8D9B8), text = Color(0xFF2B1D12), muted = Color(0xFF6B5641),
        accent = Color(0xFF8C1C13), gold = Color(0xFFA97C2B), line = Color(0xFFC4AD82), hl = Color(0xFFE9D4A4),
        onAccent = Color(0xFFF6EBD3), dark = false,
        marks = listOf(Color(0x66E8B83A), Color(0x5584B068), Color(0x557FA6D6), Color(0x55D9828F)),
    ),
    Pal(
        "catacomb", "Catacomb Night",
        bg = Color(0xFF0B0906), surface = Color(0xFF17130D), text = Color(0xFFECE2CC), muted = Color(0xFFA39478),
        accent = Color(0xFFD2A64F), gold = Color(0xFFD2A64F), line = Color(0xFF3A3122), hl = Color(0xFF2A2012),
        onAccent = Color(0xFF0B0906), dark = true,
        marks = listOf(Color(0x55D2A64F), Color(0x5568A060), Color(0x55607FB8), Color(0x55B8606E)),
    ),
    Pal(
        "stainedglass", "Stained Glass",
        bg = Color(0xFF0C1326), surface = Color(0xFF16213F), text = Color(0xFFEEF0F6), muted = Color(0xFFA7B0C8),
        accent = Color(0xFFE0B34A), gold = Color(0xFFB8323F), line = Color(0xFF2C3A63), hl = Color(0xFF1E2A4F),
        onAccent = Color(0xFF0C1326), dark = true,
        marks = listOf(Color(0x55E0B34A), Color(0x5560A878), Color(0x556A9AE0), Color(0x55C8404F)),
    ),
    Pal(
        "olivewood", "Olive Wood",
        bg = Color(0xFF271F16), surface = Color(0xFF33291D), text = Color(0xFFF1E7D3), muted = Color(0xFFB9AA8D),
        accent = Color(0xFFB5C27A), gold = Color(0xFFC79A55), line = Color(0xFF4C3E2C), hl = Color(0xFF3A3020),
        onAccent = Color(0xFF271F16), dark = true,
        marks = listOf(Color(0x55C79A55), Color(0x55B5C27A), Color(0x55789CC0), Color(0x55C07878)),
    ),
)

val OLED = Pal(
    "oled", "OLED Black",
    bg = Color(0xFF000000), surface = Color(0xFF0B0B0B), text = Color(0xFFE9E3D7), muted = Color(0xFF9C9385),
    accent = Color(0xFFD4A64A), gold = Color(0xFFD4A64A), line = Color(0xFF2A2620), hl = Color(0xFF1C170E),
    onAccent = Color(0xFF000000), dark = true,
    marks = listOf(Color(0x55D4A64A), Color(0x5568A060), Color(0x55607FB8), Color(0x55B8606E)),
)

/** Accent and ornament colours offered in the custom theme builder. */
val ACCENT_CHOICES = listOf(
    0xFFD4A64A, 0xFF8C1C13, 0xFFB8323F, 0xFF3C6FB4, 0xFF6A4C9C, 0xFF2F7D5B, 0xFFB5C27A, 0xFFC0703A, 0xFFE9E3D7,
).map { it.toInt() }

/** Colours for highlighting a pressed word. */
val WORD_HIGHLIGHTS = listOf(
    0xFFFFD54F, 0xFFFFB74D, 0xFFA5D6A7, 0xFF81D4FA, 0xFFF48FB1, 0xFFCE93D8, 0xFFD4A64A, 0xFFE57373,
).map { it.toInt() }

fun customPalette(base: String, accent: Int, gold: Int): Pal {
    val a = Color(accent)
    val g = Color(gold)
    fun onColor(c: Color) = if (c.luminance() > 0.45f) Color(0xFF111111) else Color(0xFFF6EBD3)
    return when (base) {
        "light" -> Pal(
            "custom", "Custom", bg = Color(0xFFF4EEE2), surface = Color(0xFFE9E0CE), text = Color(0xFF22190F),
            muted = Color(0xFF6B5D4B), accent = a, gold = g, line = Color(0xFFCDBB98), hl = a.copy(alpha = 0.16f),
            onAccent = onColor(a), dark = false, marks = PALETTES[0].marks,
        )
        "dark" -> Pal(
            "custom", "Custom", bg = Color(0xFF15161A), surface = Color(0xFF202228), text = Color(0xFFE8E6E1),
            muted = Color(0xFFA4A09A), accent = a, gold = g, line = Color(0xFF34363D), hl = a.copy(alpha = 0.18f),
            onAccent = onColor(a), dark = true, marks = OLED.marks,
        )
        else -> OLED.copy(id = "custom", name = "Custom", accent = a, gold = g, hl = a.copy(alpha = 0.16f), onAccent = onColor(a))
    }
}

fun palette(id: String): Pal = if (id == "oled") OLED else PALETTES.firstOrNull { it.id == id } ?: PALETTES[0]

val LocalPal = staticCompositionLocalOf { PALETTES[0] }

// ------------------------------------------------------------------- fonts

val Cinzel = FontFamily(
    Font(R.font.cinzel, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.cinzel, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

val Garamond = FontFamily(
    Font(R.font.ebgaramond, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.ebgaramond, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.ebgaramond_italic, FontWeight.Normal, FontStyle.Italic, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
)

val Decorative = FontFamily(Font(R.font.cinzel_decorative_bold, FontWeight.Bold))

@Composable
fun BibleTheme(pal: Pal, content: @Composable () -> Unit) {
    val scheme = if (pal.dark) {
        darkColorScheme(
            primary = pal.accent, onPrimary = pal.onAccent, background = pal.bg, onBackground = pal.text,
            surface = pal.surface, onSurface = pal.text, surfaceVariant = pal.surface, onSurfaceVariant = pal.muted,
            outline = pal.line, secondary = pal.gold,
        )
    } else {
        lightColorScheme(
            primary = pal.accent, onPrimary = pal.onAccent, background = pal.bg, onBackground = pal.text,
            surface = pal.surface, onSurface = pal.text, surfaceVariant = pal.surface, onSurfaceVariant = pal.muted,
            outline = pal.line, secondary = pal.gold,
        )
    }
    CompositionLocalProvider(LocalPal provides pal) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

// ------------------------------------------------------------------- icons

object Ic {
    const val BACK = "M15 5l-7 7 7 7"
    const val NEXT = "M9 5l7 7-7 7"
    const val DOWN = "M6 9l6 6 6-6"
    const val PLAY = "M7 4l13 8-13 8z"
    const val PAUSE = "M6 4h4v16H6zM14 4h4v16h-4z"
    const val COMPARE = "M4.5 4h4A1.5 1.5 0 0 1 10 5.5v13A1.5 1.5 0 0 1 8.5 20h-4A1.5 1.5 0 0 1 3 18.5v-13A1.5 1.5 0 0 1 4.5 4zM15.5 4h4A1.5 1.5 0 0 1 21 5.5v13a1.5 1.5 0 0 1-1.5 1.5h-4a1.5 1.5 0 0 1-1.5-1.5v-13A1.5 1.5 0 0 1 15.5 4z"
    const val SPEAKER = "M4 10v4h4l5 4V6L8 10H4zM16 9a4 4 0 0 1 0 6"
    const val PEN = "M4 20h6l10-10-6-6L4 14v6z"
    const val BOOKMARK = "M5 4h14v16l-7-4-7 4V4z"
    const val SHARE = "M4 12v7h16v-7M12 3v12M8 7l4-4 4 4"
    const val BOOK = "M4 5c3-1 6-1 8 1 2-2 5-2 8-1v14c-3-1-6-1-8 1-2-2-5-2-8-1V5zM12 6v14"
    const val SUN = "M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M5 19l2-2M17 7l2-2M8 12a4 4 0 1 0 8 0a4 4 0 1 0-8 0"
    const val SLIDERS = "M4 6h9M17 6h3M4 12h3M11 12h9M4 18h11M19 18h1M15 4v4M9 10v4M17 16v4"
    const val CLOSE = "M6 6l12 12M18 6L6 18"
    const val CHECK = "M5 12l5 5 9-10"
    const val NOTE = "M5 4h14v16H5zM8 9h8M8 13h8M8 17h5"
    const val COPY = "M9 9h11v11H9zM5 15V4h11"
}

val CROSSES = listOf(
    Triple("latin", "Latin", "M12 2v20M6 8h12"),
    Triple("chirho", "Chi-Rho", "M12 3v18M12 3h3a3 3 0 0 1 0 6h-3M6 10l12 8M18 10L6 18"),
    Triple("celtic", "Celtic", "M12 2v20M5 9h14M8 9a4 4 0 1 0 8 0a4 4 0 1 0-8 0"),
    Triple("jerusalem", "Jerusalem", "M12 4v12M6 10h12M6 4v3M4.5 5.5h3M18 4v3M16.5 5.5h3M6 14v3M4.5 15.5h3M18 14v3M16.5 15.5h3"),
    Triple("ichthys", "Ichthys", "M2 12c4-6 11-6 16 1M2 12c4 6 11 6 16-1M18 13l4-4M18 11l4 4"),
)

fun crossPath(id: String): String = CROSSES.firstOrNull { it.first == id }?.third ?: CROSSES[0].third

@Composable
fun SvgIcon(
    d: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    filled: Boolean = false,
    strokeWidth: Float = 1.8f,
) {
    val path = remember(d) { PathParser().parsePathString(d).toPath() }
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 24f
        withTransform({ scale(s, s, pivot = Offset.Zero) }) {
            if (filled) {
                drawPath(path, tint)
            } else {
                drawPath(path, tint, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
