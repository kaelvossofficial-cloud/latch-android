package com.latch.btguard.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.latch.btguard.R

@Immutable
data class LatchColors(
    val isDark: Boolean,
    val bgCanvas: Color,
    val bgRecessed: Color,
    val bgCard: Color,
    val bgElevated: Color,
    val borderHairline: Color,
    val borderStrong: Color,
    val inkPrimary: Color,
    val inkBody: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val invBg: Color,
    val invInk: Color,
    val signalRed: Color
)

val DarkOledColors = LatchColors(
    isDark = true,
    bgCanvas = Color(0xFF000000),
    bgRecessed = Color(0xFF0E0E0E),
    bgCard = Color(0xFF161616),
    bgElevated = Color(0xFF222222),
    borderHairline = Color(0xFF262626),
    borderStrong = Color(0xFF3D3D3D),
    inkPrimary = Color(0xFFFFFFFF),
    inkBody = Color(0xFFE5E5E5),
    inkSecondary = Color(0xFFA0A0A0),
    inkMuted = Color(0xFF666666),
    invBg = Color(0xFFFFFFFF),
    invInk = Color(0xFF000000),
    signalRed = Color(0xFFD71921)
)

val LightAlabasterColors = LatchColors(
    isDark = false,
    bgCanvas = Color(0xFFF4F4F2),
    bgRecessed = Color(0xFFEAEAE6),
    bgCard = Color(0xFFFFFFFF),
    bgElevated = Color(0xFFF9F9F7),
    borderHairline = Color(0xFFDFDFDA),
    borderStrong = Color(0xFFC4C4BE),
    inkPrimary = Color(0xFF0A0A0A),
    inkBody = Color(0xFF1E1E1E),
    inkSecondary = Color(0xFF555555),
    inkMuted = Color(0xFF8E8E8E),
    invBg = Color(0xFF0A0A0A),
    invInk = Color(0xFFFFFFFF),
    signalRed = Color(0xFFD71921)
)

val DotoFontFamily = FontFamily(
    Font(R.font.doto_bold, FontWeight.Bold),
    Font(R.font.doto_extrabold, FontWeight.ExtraBold)
)

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk_regular, FontWeight.Normal),
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_bold, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_semibold, FontWeight.SemiBold)
)

object LatchTypography {
    val wordmark = TextStyle(
        fontFamily = DotoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        letterSpacing = 1.4.sp
    )
    val timerDigits = TextStyle(
        fontFamily = DotoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        fontFeatureSettings = "tnum"
    )
    val kpiNum = TextStyle(
        fontFamily = DotoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        fontFeatureSettings = "tnum"
    )
    val microHeader = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 1.3.sp
    )
    val monoBadge = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        letterSpacing = 1.0.sp,
        fontFeatureSettings = "tnum"
    )
    val monoSub = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        fontFeatureSettings = "tnum"
    )
    val targetName = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 24.sp
    )
    val itemTitle = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp
    )
    val body = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    )
    val button = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.4.sp
    )
}

val LocalLatchColors = staticCompositionLocalOf { DarkOledColors }

@Composable
fun LatchTheme(
    darkOled: Boolean,
    content: @Composable () -> Unit
) {
    val palette = if (darkOled) DarkOledColors else LightAlabasterColors
    CompositionLocalProvider(LocalLatchColors provides palette) {
        content()
    }
}
