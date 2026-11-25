package com.maxility.cards.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Maxility brand colours. Change these to re-brand the whole app.
 * Brand: strong blue, accent: amber (favourites, highlights).
 */
object Brand {
    val Primary = Color(0xFF2457F5)
    val PrimaryDark = Color(0xFF1638A8)
    val Accent = Color(0xFFFFB300)
    val HeaderGradient = Brush.linearGradient(listOf(Color(0xFF2457F5), Color(0xFF6A3DF0)))

    /** Avatar background colours, picked by name so each person keeps "their" colour. */
    val AvatarColors = listOf(
        Color(0xFF2457F5), Color(0xFF00A88E), Color(0xFFE65100), Color(0xFF8E24AA),
        Color(0xFFD81B60), Color(0xFF3949AB), Color(0xFF00897B), Color(0xFFF4511E),
    )
}

private val LightColors = lightColorScheme(
    primary = Brand.Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE4FF),
    onPrimaryContainer = Color(0xFF001A5E),
    secondary = Color(0xFF00A88E),
    tertiary = Brand.Accent,
    background = Color(0xFFF6F7FB),
    surface = Color.White,
    surfaceVariant = Color(0xFFEEF1F8),
    surfaceContainerLow = Color(0xFFF7F8FC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAFC2FF),
    onPrimary = Color(0xFF002A8C),
    primaryContainer = Color(0xFF1638A8),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = Color(0xFF5FDDC4),
    tertiary = Color(0xFFFFD166),
    background = Color(0xFF0F1117),
    surface = Color(0xFF171A22),
    surfaceVariant = Color(0xFF242833),
    surfaceContainerLow = Color(0xFF1B1E27),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val base = Typography()
    val typography = base.copy(
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        shapes = AppShapes,
        typography = typography,
        content = content,
    )
}
