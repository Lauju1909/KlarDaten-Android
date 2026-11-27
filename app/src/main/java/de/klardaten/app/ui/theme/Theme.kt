package de.klardaten.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

// Ruhige, kontrastreiche Farbpalette (WCAG AAA optimiert)
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B4F6C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3ECFA),
    onPrimaryContainer = Color(0xFF042636),
    secondary = Color(0xFF2B593F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD4EFE0),
    onSecondaryContainer = Color(0xFF0A2B19),
    tertiary = Color(0xFF7A4400),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE4C2),
    onTertiaryContainer = Color(0xFF331A00),
    error = Color(0xFFA61C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7F9FB),
    onBackground = Color(0xFF121619),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121619),
    surfaceVariant = Color(0xFFE6ECF0),
    onSurfaceVariant = Color(0xFF2E3840),
    outline = Color(0xFF5A6772)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8CD4F5),
    onPrimary = Color(0xFF002636),
    primaryContainer = Color(0xFF104057),
    onPrimaryContainer = Color(0xFFE0F4FF),
    secondary = Color(0xFF8BE0B0),
    onSecondary = Color(0xFF002B16),
    secondaryContainer = Color(0xFF15472D),
    onSecondaryContainer = Color(0xFFD8F7E5),
    tertiary = Color(0xFFFFCA80),
    onTertiary = Color(0xFF381D00),
    tertiaryContainer = Color(0xFF593100),
    onTertiaryContainer = Color(0xFFFFE8CC),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF7D1414),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1418),
    onBackground = Color(0xFFF0F4F8),
    surface = Color(0xFF171E24),
    onSurface = Color(0xFFF0F4F8),
    surfaceVariant = Color(0xFF242E36),
    onSurfaceVariant = Color(0xFFD2DCE4),
    outline = Color(0xFF8B9AA6)
)

// Maximaler Kontrast für Sehbehinderungen (reines Schwarz/Weiß + Gelb/Cyan)
private val HighContrastColors = darkColorScheme(
    primary = Color(0xFFFFE600),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF262200),
    onPrimaryContainer = Color(0xFFFFF59D),
    secondary = Color(0xFF00F0FF),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF00292D),
    onSecondaryContainer = Color(0xFFB2FCFF),
    tertiary = Color(0xFFFFA726),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF331E00),
    onTertiaryContainer = Color(0xFFFFE0B2),
    error = Color(0xFFFF5252),
    onError = Color(0xFF000000),
    errorContainer = Color(0xFF3D0000),
    onErrorContainer = Color(0xFFFFCDD2),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF0A0A0A),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFFFFFFFF),
    outline = Color(0xFFFFFFFF)
)

private val AccessibleTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 18.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    )
)

@Composable
fun KlarDatenTheme(
    highContrastMode: Boolean = false,
    largeTextMode: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        highContrastMode -> HighContrastColors
        darkTheme -> DarkColors
        else -> LightColors
    }

    val currentDensity = LocalDensity.current
    val effectiveDensity = if (largeTextMode) {
        Density(
            density = currentDensity.density,
            fontScale = (currentDensity.fontScale * 1.25f).coerceAtMost(2.2f)
        )
    } else {
        currentDensity
    }

    CompositionLocalProvider(LocalDensity provides effectiveDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AccessibleTypography,
            content = content
        )
    }
}
