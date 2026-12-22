@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.nazzemli.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.nazzemli.app.R
import com.nazzemli.app.data.ItemType

/** ألوان نظّملي: الدهبي (الأساسي، غامق) أو الوردي (فاتح)، بيتبدلوا من الإعدادات */
object C {
    /** true = الثيم الوردي. حالة Compose لحتى كل الشاشات تتلون فوراً لما يتغير */
    var rose by mutableStateOf(false)

    private fun p(gold: Long, pink: Long) = Color(if (rose) pink else gold)

    /** لون ثابت بالكود حسب الثيم */
    fun pick(gold: Long, pink: Long): Color = p(gold, pink)

    val bg get() = p(0xFF0B0D12, 0xFFFAF7F8)
    val scrim get() = p(0xFF050608, 0xFF2B1B24)
    val surface get() = p(0xFF13161D, 0xFFFFFFFF)
    val surfaceHi get() = p(0xFF1A1E27, 0xFFF6EEF1)
    val surfaceLow get() = p(0xFF0F1218, 0xFFFCF9FA)
    val chip get() = p(0xFF232836, 0xFFF2E6EB)
    val line get() = p(0xFF20242E, 0xFFEFE4E8)
    val lineHi get() = p(0xFF262B37, 0xFFE6D6DD)
    val text get() = p(0xFFF2EFE8, 0xFF2B1B24)
    val textSoft get() = p(0xFFC9CDD6, 0xFF55424C)
    val muted get() = p(0xFF8E95A5, 0xFF7E6A74)
    val faint get() = p(0xFF5C6373, 0xFFB8A7AF)
    val gold get() = p(0xFFD9B26A, 0xFFB8476F)
    val onGold get() = p(0xFF17130A, 0xFFFFFFFF)
    val idea get() = p(0xFFE6C37A, 0xFF8A64B8)
    val task get() = p(0xFF8FB3F7, 0xFF4F6FB8)
    val bug get() = p(0xFFF2937A, 0xFFC9485B)
    val follow get() = p(0xFF74D4C4, 0xFF2E8C7E)

    fun type(t: ItemType) = when (t) {
        ItemType.IDEA -> idea
        ItemType.TASK -> task
        ItemType.BUG -> bug
        ItemType.FOLLOW_UP -> follow
    }
}

private fun cairo(w: FontWeight) = Font(
    R.font.cairo,
    weight = w,
    variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)),
)

val Cairo = FontFamily(
    cairo(FontWeight.Normal),
    cairo(FontWeight.Medium),
    cairo(FontWeight.SemiBold),
    cairo(FontWeight.Bold),
    cairo(FontWeight.ExtraBold),
)

private fun ts(size: Int, w: FontWeight, lh: Float = 1.5f) =
    TextStyle(fontFamily = Cairo, fontSize = size.sp, fontWeight = w, lineHeight = (size * lh).sp, fontFeatureSettings = "tnum")

object T {
    val display = ts(40, FontWeight.ExtraBold, 1.3f)
    val title = ts(27, FontWeight.ExtraBold, 1.3f)
    val h2 = ts(20, FontWeight.ExtraBold, 1.35f)
    val h3 = ts(17, FontWeight.Bold)
    val body = ts(16, FontWeight.Medium)
    val bodyBold = ts(16, FontWeight.Bold)
    val small = ts(14, FontWeight.Medium)
    val smallBold = ts(14, FontWeight.SemiBold)
    val caption = ts(13, FontWeight.Medium)
    val tiny = ts(12, FontWeight.Medium)
    val tinyBold = ts(12, FontWeight.Bold)
}

@Composable
fun NazzemliTheme(content: @Composable () -> Unit) {
    val scheme = if (C.rose) lightColorScheme(
        primary = C.gold, onPrimary = C.onGold,
        secondary = C.follow, onSecondary = Color.White,
        background = C.bg, onBackground = C.text,
        surface = C.surface, onSurface = C.text,
        surfaceVariant = C.surfaceHi, onSurfaceVariant = C.muted,
        surfaceContainer = C.surface, surfaceContainerHigh = C.surfaceHi, surfaceContainerHighest = C.chip,
        surfaceContainerLow = C.surfaceLow,
        outline = C.lineHi, outlineVariant = C.line,
        error = C.bug, onError = Color.White,
    ) else darkColorScheme(
        primary = C.gold, onPrimary = C.onGold,
        secondary = C.follow, onSecondary = C.bg,
        background = C.bg, onBackground = C.text,
        surface = C.surface, onSurface = C.text,
        surfaceVariant = C.surfaceHi, onSurfaceVariant = C.muted,
        surfaceContainer = C.surface, surfaceContainerHigh = C.surfaceHi, surfaceContainerHighest = C.chip,
        surfaceContainerLow = C.surfaceLow,
        outline = C.lineHi, outlineVariant = C.line,
        error = C.bug, onError = C.bg,
    )

    val base = Typography()
    val typography = Typography(
        displayLarge = base.displayLarge.copy(fontFamily = Cairo),
        displayMedium = base.displayMedium.copy(fontFamily = Cairo),
        displaySmall = base.displaySmall.copy(fontFamily = Cairo),
        headlineLarge = base.headlineLarge.copy(fontFamily = Cairo),
        headlineMedium = base.headlineMedium.copy(fontFamily = Cairo),
        headlineSmall = base.headlineSmall.copy(fontFamily = Cairo),
        titleLarge = base.titleLarge.copy(fontFamily = Cairo),
        titleMedium = base.titleMedium.copy(fontFamily = Cairo),
        titleSmall = base.titleSmall.copy(fontFamily = Cairo),
        bodyLarge = base.bodyLarge.copy(fontFamily = Cairo),
        bodyMedium = base.bodyMedium.copy(fontFamily = Cairo),
        bodySmall = base.bodySmall.copy(fontFamily = Cairo),
        labelLarge = base.labelLarge.copy(fontFamily = Cairo),
        labelMedium = base.labelMedium.copy(fontFamily = Cairo),
        labelSmall = base.labelSmall.copy(fontFamily = Cairo),
    )
    // العربية من اليمين إلى اليسار، والإنجليزية من اليسار إلى اليمين
    CompositionLocalProvider(LocalLayoutDirection provides if (com.nazzemli.app.util.Messages.english) LayoutDirection.Ltr else LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
