package com.toquetraduz.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.toquetraduz.app.data.ReadingTheme

object AppColors {
    val PrimaryBlue = Color(0xFF1E40AF)
    val AccentBlue = Color(0xFF2563EB)
    val TealAudio = Color(0xFF0D9488)
    val TealContainer = Color(0xFFCCFBF1)
    val OnTealContainer = Color(0xFF115E59)
    val AmberHighlight = Color(0xFFFEF08A)
    val AmberBorder = Color(0xFFEAB308)
    val AmberDark = Color(0xFF713F12)
    val SurfaceSlate = Color(0xFFF8FAFC)
    val SurfaceDark = Color(0xFF0F172A)
    val CardDark = Color(0xFF1E293B)
    val SepiaBg = Color(0xFFF6EFE0)
    val SepiaText = Color(0xFF3E2F1C)
    val SepiaSentence = Color(0xFFEDE1C8)
}

data class ReaderPalette(
    val background: Color,
    val surface: Color,
    val text: Color,
    val secondaryText: Color,
    val activeSentenceBg: Color,
    val activeWordBg: Color,
    val activeWordBorder: Color,
    val activeWordText: Color,
    val phraseWordBg: Color,
    val divider: Color
)

fun readerPaletteFor(theme: ReadingTheme): ReaderPalette = when (theme) {
    ReadingTheme.LIGHT -> ReaderPalette(
        background = Color(0xFFFDFDFE),
        surface = Color(0xFFFFFFFF),
        text = Color(0xFF0F172A),
        secondaryText = Color(0xFF64748B),
        activeSentenceBg = Color(0xFFEFF6FF),
        activeWordBg = Color(0xFFFEF08A),
        activeWordBorder = Color(0xFFEAB308),
        activeWordText = Color(0xFF1E293B),
        phraseWordBg = Color(0xFFDBEAFE),
        divider = Color(0xFFE2E8F0)
    )
    ReadingTheme.SEPIA -> ReaderPalette(
        background = AppColors.SepiaBg,
        surface = Color(0xFFFBF5E8),
        text = AppColors.SepiaText,
        secondaryText = Color(0xFF786348),
        activeSentenceBg = AppColors.SepiaSentence,
        activeWordBg = Color(0xFFFCD34D),
        activeWordBorder = Color(0xFFD97706),
        activeWordText = Color(0xFF2E1F0F),
        phraseWordBg = Color(0xFFE7D3B0),
        divider = Color(0xFFDFD2B8)
    )
    ReadingTheme.DARK -> ReaderPalette(
        background = Color(0xFF0F172A),
        surface = Color(0xFF1E293B),
        text = Color(0xFFF1F5F9),
        secondaryText = Color(0xFF94A3B8),
        activeSentenceBg = Color(0xFF1E293B),
        activeWordBg = Color(0xFFCA8A04),
        activeWordBorder = Color(0xFFFACC15),
        activeWordText = Color(0xFFFFFFFF),
        phraseWordBg = Color(0xFF1D4ED8),
        divider = Color(0xFF334155)
    )
}

private val LightColorScheme = lightColorScheme(
    primary = AppColors.PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = AppColors.TealAudio,
    onSecondary = Color.White,
    secondaryContainer = AppColors.TealContainer,
    onSecondaryContainer = AppColors.OnTealContainer,
    background = AppColors.SurfaceSlate,
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0F172A),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    background = AppColors.SurfaceDark,
    onBackground = Color(0xFFF1F5F9),
    surface = AppColors.CardDark,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF475569)
)

@Composable
fun ToqueTraduzTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content
    )
}
