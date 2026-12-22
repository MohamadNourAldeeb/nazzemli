package com.nazzemli.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.sp

/** Colors taken from the desktop design (Desk-Today). Gold is the default accent; rose is the alternative theme. */
data class Palette(
    val bg: Color = Color(0xFF0B0D12),
    val panel: Color = Color(0xFF0F1218),
    val card: Color = Color(0xFF13161D),
    val raised: Color = Color(0xFF1A1E27),
    val selected: Color = Color(0xFF232836),
    val line: Color = Color(0xFF2A2F3A),
    val border: Color = Color(0xFF343A48),
    val text: Color = Color(0xFFF2EFE8),
    val text2: Color = Color(0xFFC9CDD6),
    val muted: Color = Color(0xFF8E95A5),
    val faint: Color = Color(0xFF5E6678),
    val accent: Color = Color(0xFFD9B26A),
    val accentInk: Color = Color(0xFF17130A),
    val coral: Color = Color(0xFFF2937A),
    val teal: Color = Color(0xFF74D4C4),
    val green: Color = Color(0xFF5FC7A8),
    val blue: Color = Color(0xFF8FB3F7),
    val violet: Color = Color(0xFFB49CF5),
    val orange: Color = Color(0xFFF2A65A),
)

val Gold = Palette()
val Rose = Palette(accent = Color(0xFFE8A0B4), accentInk = Color(0xFF1C0E13))

val LocalPalette = staticCompositionLocalOf { Gold }
val C: Palette @Composable get() = LocalPalette.current

val Cairo = FontFamily(
    Font("font/cairo.ttf", FontWeight.Normal),
    Font("font/cairo.ttf", FontWeight.Medium),
    Font("font/cairo.ttf", FontWeight.SemiBold),
    Font("font/cairo.ttf", FontWeight.Bold),
    Font("font/cairo.ttf", FontWeight.ExtraBold),
    Font("font/cairo.ttf", FontWeight.Black),
)

object T {
    val h1 = TextStyle(fontFamily = Cairo, fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 38.sp)
    val h2 = TextStyle(fontFamily = Cairo, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 28.sp)
    val h3 = TextStyle(fontFamily = Cairo, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 24.sp)
    val body = TextStyle(fontFamily = Cairo, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp)
    val bodyB = TextStyle(fontFamily = Cairo, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
    val small = TextStyle(fontFamily = Cairo, fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp)
    val smallB = TextStyle(fontFamily = Cairo, fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
    val tiny = TextStyle(fontFamily = Cairo, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
}

@Composable
fun NazzemliTheme(rose: Boolean, content: @Composable () -> Unit) {
    val p = if (rose) Rose else Gold
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = p.accent, onPrimary = p.accentInk, background = p.bg, surface = p.card, onSurface = p.text,
                onBackground = p.text, surfaceVariant = p.raised, outline = p.border, error = p.coral,
            ),
            typography = Typography(
                bodyLarge = T.body, bodyMedium = T.body, bodySmall = T.small, labelLarge = T.bodyB, labelMedium = T.small,
                titleMedium = T.h3, titleLarge = T.h2, headlineSmall = T.h2,
            ),
            content = content,
        )
    }
}

fun tr(ar: String, en: String) = if (S.isAr) ar else en
