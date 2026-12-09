package com.hamzacode.gigwake.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object GigWakeColors {
    val GroupedBackground = Color(0xFFF2F2F7)
    val CardSurface = Color(0xFFFFFFFF)
    val HairlineBorder = Color(0x14000000)
    val TextPrimary = Color(0xFF1C1C1E)
    val TextSecondary = Color(0xFF636366)
    val TextMuted = Color(0xFF8E8E93)
    val Blue = Color(0xFF007AFF)
    val Green = Color(0xFF34C759)
    val GreenText = Color(0xFF1B7F37)
    val Red = Color(0xFFFF3B30)
    val RedText = Color(0xFFD70015)
}

private val LightColorScheme = lightColorScheme(
    primary = GigWakeColors.Blue,
    onPrimary = Color.White,
    background = GigWakeColors.GroupedBackground,
    onBackground = GigWakeColors.TextPrimary,
    surface = GigWakeColors.CardSurface,
    onSurface = GigWakeColors.TextPrimary,
    surfaceVariant = GigWakeColors.GroupedBackground,
    onSurfaceVariant = GigWakeColors.TextSecondary,
    error = GigWakeColors.Red,
    onError = Color.White,
    outline = GigWakeColors.HairlineBorder
)

private val GigWakeTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = GigWakeColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = GigWakeColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        color = GigWakeColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp
    )
)

@Composable
fun GigWakeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = GigWakeTypography,
        content = content
    )
}
