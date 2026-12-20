package com.example.jarvisai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.jarvisai.domain.model.AppThemeMode

/**
 * Bundled Google Fonts for JarvisAI 3.0:
 * - Space Grotesk: crisp geometric display typography for headings and brand identity.
 * - Inter: highly legible humanist sans-serif for body copy, controls, and descriptions.
 * - JetBrains Mono: precision monospace strictly reserved for code, model IDs, and metrics.
 */
val JarvisDisplayFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val JarvisBodyFont = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val JarvisMonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private val JarvisDarkColorScheme = darkColorScheme(
    primary = JarvisPrimary,
    onPrimary = JarvisOnPrimary,
    primaryContainer = JarvisPrimaryContainer,
    onPrimaryContainer = JarvisPrimaryLight,
    secondary = JarvisPrimaryDark,
    onSecondary = Color.White,
    secondaryContainer = JarvisSurfaceVariant,
    onSecondaryContainer = JarvisTextPrimary,
    tertiary = JarvisAccentGreen,
    onTertiary = Color.Black,
    background = JarvisBackground,
    onBackground = JarvisTextPrimary,
    surface = JarvisSurface,
    onSurface = JarvisTextPrimary,
    surfaceVariant = JarvisSurfaceVariant,
    onSurfaceVariant = JarvisTextSecondary,
    surfaceContainerLowest = JarvisBlack,
    surfaceContainerLow = JarvisBackground,
    surfaceContainer = JarvisSurface,
    surfaceContainerHigh = JarvisSurfaceElevated,
    surfaceContainerHighest = JarvisSurfaceVariant,
    surfaceTint = JarvisPrimary,
    outline = JarvisBorder,
    outlineVariant = JarvisBorderSubtle,
    error = JarvisAccentRed,
    onError = Color.White,
    errorContainer = JarvisErrorContainer,
    onErrorContainer = JarvisAccentRed
)

val JarvisTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = JarvisDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
        color = JarvisTextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = JarvisDisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
        color = JarvisTextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = JarvisDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
        color = JarvisTextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = JarvisDisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = JarvisTextPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = JarvisBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = JarvisTextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = JarvisBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = JarvisTextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = JarvisBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = JarvisTextSecondary
    ),
    bodySmall = TextStyle(
        fontFamily = JarvisBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = JarvisTextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = JarvisBodyFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
        color = JarvisTextPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = JarvisBodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp,
        color = JarvisTextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = JarvisMonoFont,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
        color = JarvisTextTertiary
    )
)

val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(JarvisRadii.xs),
    small = RoundedCornerShape(JarvisRadii.sm),
    medium = RoundedCornerShape(JarvisRadii.md),
    large = RoundedCornerShape(JarvisRadii.lg),
    extraLarge = RoundedCornerShape(JarvisRadii.xl)
)

@Composable
fun JarvisAiTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_JARVIS,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
