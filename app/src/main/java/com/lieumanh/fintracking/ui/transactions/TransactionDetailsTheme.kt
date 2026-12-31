package com.lieumanh.fintracking.ui.transactions

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lieumanh.fintracking.R

private val lightDetailsColors = lightColorScheme(
    surface = Color(0xFFF7FAF6),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F5F0),
    surfaceContainerHigh = Color(0xFFE5E9E5),
    onSurface = Color(0xFF181D1A),
    onSurfaceVariant = Color(0xFF3F4944),
    primary = Color(0xFF00543D),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFC6E7D6),
    onSecondaryContainer = Color(0xFF4B695B),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outlineVariant = Color(0xFFBEC9C2),
)

private val darkDetailsColors = darkColorScheme(
    surface = Color(0xFF101412),
    surfaceContainerLowest = Color(0xFF0B0F0D),
    surfaceContainerLow = Color(0xFF181D1A),
    surfaceContainerHigh = Color(0xFF262B28),
    onSurface = Color(0xFFE0E3DF),
    onSurfaceVariant = Color(0xFFBEC9C2),
    primary = Color(0xFF83D7B5),
    onPrimary = Color(0xFF003828),
    secondaryContainer = Color(0xFF2F4D40),
    onSecondaryContainer = Color(0xFF9CBCAC),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outlineVariant = Color(0xFF3F4944),
)

private val displayFont = FontFamily(
    Font(R.font.red_hat_display, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.red_hat_display, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private val bodyFont = FontFamily(
    Font(R.font.commissioner, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.commissioner, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)

@Composable
internal fun TransactionDetailsTheme(content: @Composable () -> Unit) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val typography = MaterialTheme.typography
    MaterialTheme(
        colorScheme = if (isDark) darkDetailsColors else lightDetailsColors,
        typography = typography.copy(
            titleLarge = typography.titleLarge.copy(
                fontFamily = displayFont, fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.15).sp,
            ),
            headlineSmall = typography.headlineSmall.copy(
                fontFamily = displayFont, fontWeight = FontWeight.Bold,
                fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.25).sp,
            ),
            displaySmall = typography.displaySmall.copy(
                fontFamily = displayFont, fontWeight = FontWeight.Bold,
                fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp, fontFeatureSettings = "tnum",
            ),
            bodyLarge = typography.bodyLarge.copy(
                fontFamily = bodyFont, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp,
            ),
            labelMedium = typography.labelMedium.copy(
                fontFamily = bodyFont, fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp,
            ),
            labelLarge = typography.labelLarge.copy(
                fontFamily = bodyFont, fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp,
            ),
        ),
        content = content,
    )
}
