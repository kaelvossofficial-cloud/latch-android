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
    val glassSurface: Color,
    val glassRecessed: Color,
    val glassDock: Color,
    val glassRimStart: Color,
    val glassRimMid: Color,
    val glassRimEnd: Color,
    val glassSheenTop: Color,
    val ambientGlowIdle: Color,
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
    bgRecessed = Color(0xFF0D0D0F),
    bgCard = Color(0xFF151517),
    bgElevated = Color(0xFF1F1F22),
    glassSurface = Color(0xC217171A),
    glassRecessed = Color(0xB30B0B0D),
    glassDock = Color(0xD9141417),
    glassRimStart = Color(0x47FFFFFF),
    glassRimMid = Color(0x14FFFFFF),
    glassRimEnd = Color(0x29FFFFFF),
    glassSheenTop = Color(0x16FFFFFF),
    ambientGlowIdle = Color(0x1EFFFFFF),
    borderHairline = Color(0xFF28282C),
    borderStrong = Color(0xFF424248),
    inkPrimary = Color(0xFFFFFFFF),
    inkBody = Color(0xFFE7E7EA),
    inkSecondary = Color(0xFFA2A2AA),
    inkMuted = Color(0xFF686870),
    invBg = Color(0xFFFFFFFF),
    invInk = Color(0xFF050506),
    signalRed = Color(0xFFD71921)
)

val LightAlabasterColors = LatchColors(
    isDark = false,
    bgCanvas = Color(0xFFF3F3F0),
    bgRecessed = Color(0xFFE7E7E2),
    bgCard = Color(0xFFFFFFFF),
    bgElevated = Color(0xFFFAF9F6),
    glassSurface = Color(0xCCFFFFFF),
    glassRecessed = Color(0xB8ECECE7),
    glassDock = Color(0xE0FFFFFF),
    glassRimStart = Color(0xFFFFFFFF),
    glassRimMid = Color(0x1C000000),
    glassRimEnd = Color(0x30000000),
    glassSheenTop = Color(0x80FFFFFF),
    ambientGlowIdle = Color(0x14000000),
    borderHairline = Color(0xFFDDDDD8),
    borderStrong = Color(0xFFC2C2BC),
    inkPrimary = Color(0xFF0A0A0C),
    inkBody = Color(0xFF1E1E22),
    inkSecondary = Color(0xFF55555C),
    inkMuted = Color(0xFF8B8B92),
    invBg = Color(0xFF0A0A0C),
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
    val heroDisplay = TextStyle(
        fontFamily = DotoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 36.sp,
        letterSpacing = 1.8.sp
    )
    val wordmark = TextStyle(
        fontFamily = DotoFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        letterSpacing = 1.4.sp
    )
    val timerDigits = TextStyle(
        fontFamily = DotoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        fontFeatureSettings = "tnum"
    )
    val kpiNum = TextStyle(
        fontFamily = DotoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        fontFeatureSettings = "tnum"
    )
    val microHeader = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        letterSpacing = 1.3.sp
    )
    val monoBadge = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        letterSpacing = 0.9.sp,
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
        lineHeight = 25.sp
    )
    val screenTitle = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    )
    val itemTitle = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp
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
