package io.github.davidbouyssel.gratitude.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.davidbouyssel.gratitude.settings.ThemeChoice

// Paper notebook palette: cream, terracotta, sage, with a touch of ochre.
internal val LightColors = lightColorScheme(
    primary = Color(0xFFA0472B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFADCCF),
    onPrimaryContainer = Color(0xFF4A1A0A),
    inversePrimary = Color(0xFFF2B49E),
    secondary = Color(0xFF52664A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDBE6D1),
    onSecondaryContainer = Color(0xFF1C2B16),
    tertiary = Color(0xFF7A5916),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF7E1B5),
    onTertiaryContainer = Color(0xFF3A2800),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFBF5EC),
    onBackground = Color(0xFF2B211B),
    surface = Color(0xFFFBF5EC),
    onSurface = Color(0xFF2B211B),
    surfaceVariant = Color(0xFFEFE3D4),
    onSurfaceVariant = Color(0xFF5B4D42),
    surfaceTint = Color(0xFFA0472B),
    inverseSurface = Color(0xFF3A302A),
    inverseOnSurface = Color(0xFFFBF0E4),
    outline = Color(0xFF76675A),
    outlineVariant = Color(0xFFDACBBA),
    surfaceBright = Color(0xFFFFFBF4),
    surfaceDim = Color(0xFFE6DACA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFBF4),
    surfaceContainer = Color(0xFFF5EBDD),
    surfaceContainerHigh = Color(0xFFF0E4D4),
    surfaceContainerHighest = Color(0xFFEADDCB),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFF2B49E),
    onPrimary = Color(0xFF55200E),
    primaryContainer = Color(0xFF7A3520),
    onPrimaryContainer = Color(0xFFFFDBCF),
    inversePrimary = Color(0xFFA0472B),
    secondary = Color(0xFFBBCDAF),
    onSecondary = Color(0xFF26361F),
    secondaryContainer = Color(0xFF3C4D34),
    onSecondaryContainer = Color(0xFFD7E9CA),
    tertiary = Color(0xFFE6C27A),
    onTertiary = Color(0xFF402D00),
    tertiaryContainer = Color(0xFF5B4205),
    onTertiaryContainer = Color(0xFFFFDF9F),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF1C1815),
    onBackground = Color(0xFFEDE0D4),
    surface = Color(0xFF1C1815),
    onSurface = Color(0xFFEDE0D4),
    surfaceVariant = Color(0xFF4A3F37),
    onSurfaceVariant = Color(0xFFD3C3B4),
    surfaceTint = Color(0xFFF2B49E),
    inverseSurface = Color(0xFFEDE0D4),
    inverseOnSurface = Color(0xFF332B25),
    outline = Color(0xFF9C8D7F),
    outlineVariant = Color(0xFF4A3F37),
    surfaceBright = Color(0xFF433B35),
    surfaceDim = Color(0xFF1C1815),
    surfaceContainerLowest = Color(0xFF16120F),
    surfaceContainerLow = Color(0xFF241F1B),
    surfaceContainer = Color(0xFF292320),
    surfaceContainerHigh = Color(0xFF342D28),
    surfaceContainerHighest = Color(0xFF3F3732),
)

private val AppTypography = Typography().run {
    fun TextStyle.serif() = copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium)
    copy(
        displaySmall = displaySmall.serif(),
        headlineLarge = headlineLarge.serif(),
        headlineMedium = headlineMedium.serif(),
        headlineSmall = headlineSmall.serif(),
        titleLarge = titleLarge.serif(),
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun ThemeChoice.isDark(): Boolean = when (this) {
    ThemeChoice.SYSTEM -> isSystemInDarkTheme()
    ThemeChoice.LIGHT -> false
    ThemeChoice.DARK -> true
}

@Composable
fun GratitudeTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
