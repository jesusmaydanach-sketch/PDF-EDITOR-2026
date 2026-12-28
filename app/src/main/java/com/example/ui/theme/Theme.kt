package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

object PliegoColors {
    val White = Color(0xFFFFFFFF)
    val CanvasBg = Color(0xFFEDF0F5)
    val ToolbarBg = Color(0xFFF8FAFF)
    val SubtleBg = Color(0xFFF4F6FB)
    val Line = Color(0xFFE3E6EC)
    val LineStrong = Color(0xFFD8DEE8)
    val Ink = Color(0xFF182235)
    val InkBody = Color(0xFF1C2639)
    val Muted = Color(0xFF667185)
    val MutedDark = Color(0xFF364256)
    val Blue = Color(0xFF235FEE)
    val BluePressed = Color(0xFF174ED3)
    val BlueLight = Color(0xFFEDF3FF)
    val BlueSelected = Color(0xFFE9F0FF)
    val BlueAction = Color(0xFF235BD3)
    val AiPurple = Color(0xFF6443CB)
    val AiPurpleDark = Color(0xFF5133B4)
    val AiPurpleBg = Color(0xFFF2EFFF)
    val AiPurpleBorder = Color(0xFFDFD8FB)
    val AiPurpleSelected = Color(0xFFEAE4FF)
    val StampPurple = Color(0xFF7050BF)
    val FileTeal = Color(0xFF0C786C)
    val ReadSlate = Color(0xFF405B86)
    val Success = Color(0xFF156C54)
    val SuccessBg = Color(0xFFE6F8F0)
    val ShieldGreen = Color(0xFF298969)
    val Warn = Color(0xFF8B5A17)
    val WarnBg = Color(0xFFFFF5DF)
    val CloudBg = Color(0xFFFFF0D4)
    val CloudInk = Color(0xFF835006)
    val Danger = Color(0xFFD23F4B)
    val DangerBg = Color(0xFFFFF2F2)
    val ToastBg = Color(0xFF1B2941)
    val MatchFill = Color(0x55FFD353)
    val MatchStroke = Color(0xFFEFBD36)
    val HighlightDefault = Color(0x61FFE234)
}

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

private val PliegoColorScheme = lightColorScheme(
    primary = PliegoColors.Blue,
    onPrimary = Color.White,
    primaryContainer = PliegoColors.BlueLight,
    onPrimaryContainer = PliegoColors.Blue,
    secondary = PliegoColors.AiPurple,
    onSecondary = Color.White,
    secondaryContainer = PliegoColors.AiPurpleBg,
    onSecondaryContainer = PliegoColors.AiPurple,
    tertiary = PliegoColors.FileTeal,
    background = PliegoColors.White,
    onBackground = PliegoColors.InkBody,
    surface = PliegoColors.White,
    onSurface = PliegoColors.InkBody,
    surfaceVariant = PliegoColors.ToolbarBg,
    onSurfaceVariant = PliegoColors.Muted,
    outline = PliegoColors.LineStrong,
    outlineVariant = PliegoColors.Line,
    error = PliegoColors.Danger,
    onError = Color.White,
    errorContainer = PliegoColors.DangerBg,
    onErrorContainer = PliegoColors.Danger
)

val PliegoTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.2).sp
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun PliegoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PliegoColorScheme,
        typography = PliegoTypography,
        content = content
    )
}
