package com.maxility.cards.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.maxility.cards.R
import com.maxility.cards.data.ThemeMode

/**
 * Design direction "Image-led, quiet frame": card photos are the hero; the app steps back on warm
 * neutral greys with one deep emerald colour for actions. Values mirror design-system/styles.css
 * (every text/background pair there was checked for WCAG contrast, light and dark).
 */
object Brand {
    val Primary = Color(0xFF0B6E4F)
    /** Favourite star / highlights (the "warning" amber of the palette). */
    val Accent = Color(0xFFF0A646)
    /** Flat fill (no gradients in this design). Kept as a Brush so existing call sites don't change. */
    val HeaderGradient: Brush = SolidColor(Primary)

    /** Initials backgrounds: muted tones from the palette, picked by name so each person keeps "their" colour. */
    val AvatarColors = listOf(
        Color(0xFF0B6E4F), Color(0xFF2F617D), Color(0xFF4B6057), Color(0xFF8A5A1E),
        Color(0xFF6B4E71), Color(0xFF7A4B3A), Color(0xFF3D5A80), Color(0xFF5B6B2F),
    )
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B6E4F), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC3F1DC), onPrimaryContainer = Color(0xFF002F1F),
    inversePrimary = Color(0xFF7CD2AE),
    secondary = Color(0xFF4B6057), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8EAE1), onSecondaryContainer = Color(0xFF1B2A23),
    tertiary = Color(0xFF2F617D), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD2ECFC), onTertiaryContainer = Color(0xFF002A3E),
    error = Color(0xFFBA2B28), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE0DC), onErrorContainer = Color(0xFF55110F),
    background = Color(0xFFF8F6F4), onBackground = Color(0xFF1A1815),
    surface = Color(0xFFF8F6F4), onSurface = Color(0xFF1A1815),
    surfaceVariant = Color(0xFFE8E4DF), onSurfaceVariant = Color(0xFF534F4A),
    surfaceTint = Color(0xFF0B6E4F),
    inverseSurface = Color(0xFF302D2B), inverseOnSurface = Color(0xFFF0EEEB),
    outline = Color(0xFF7E7A74), outlineVariant = Color(0xFFD6D2CD),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFBFAF8), surfaceDim = Color(0xFFDAD7D3),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF4F2EF),
    surfaceContainer = Color(0xFFF0EDE9), surfaceContainerHigh = Color(0xFFECE9E5),
    surfaceContainerHighest = Color(0xFFE7E4DF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF73D4AC), onPrimary = Color(0xFF003726),
    primaryContainer = Color(0xFF05523A), onPrimaryContainer = Color(0xFFC3F1DC),
    inversePrimary = Color(0xFF0B6E4F),
    secondary = Color(0xFFADC4B9), onSecondary = Color(0xFF22322B),
    secondaryContainer = Color(0xFF34443C), onSecondaryContainer = Color(0xFFD8EAE1),
    tertiary = Color(0xFF92C6E5), onTertiary = Color(0xFF043247),
    tertiaryContainer = Color(0xFF1E475E), onTertiaryContainer = Color(0xFFD2ECFC),
    error = Color(0xFFF8A59B), onError = Color(0xFF5F1210),
    errorContainer = Color(0xFF862723), onErrorContainer = Color(0xFFFEE0DC),
    background = Color(0xFF13110F), onBackground = Color(0xFFE6E4E1),
    surface = Color(0xFF13110F), onSurface = Color(0xFFE6E4E1),
    surfaceVariant = Color(0xFF383531), onSurfaceVariant = Color(0xFFC1BDB8),
    surfaceTint = Color(0xFF73D4AC),
    inverseSurface = Color(0xFFE6E4E1), inverseOnSurface = Color(0xFF302D2B),
    outline = Color(0xFF8A8580), outlineVariant = Color(0xFF45423E),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF373532), surfaceDim = Color(0xFF13110F),
    surfaceContainerLowest = Color(0xFF0B0A08), surfaceContainerLow = Color(0xFF191715),
    surfaceContainer = Color(0xFF1D1B19), surfaceContainerHigh = Color(0xFF252220),
    surfaceContainerHighest = Color(0xFF2C2A27),
)

/** Squarer, quiet shapes: the cards' own shapes lead. */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

/** IBM Plex Sans, bundled (res/font). Missing glyphs (CJK, etc.) fall back to the system font. */
val PlexSans = FontFamily(
    Font(R.font.plex_sans_regular, FontWeight.Normal),
    Font(R.font.plex_sans_medium, FontWeight.Medium),
    Font(R.font.plex_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plex_sans_bold, FontWeight.Bold),
)

private fun style(weight: FontWeight, size: Int, line: Int, tracking: Double) =
    TextStyle(fontFamily = PlexSans, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em)

/** Material 3 type scale in Plex Sans (matches styles.css). */
private val AppTypography = Typography(
    displayLarge = style(FontWeight.Normal, 44, 52, -0.02),
    displayMedium = style(FontWeight.Normal, 36, 44, -0.015),
    displaySmall = style(FontWeight.Normal, 30, 38, -0.01),
    headlineLarge = style(FontWeight.Medium, 28, 36, -0.01),
    headlineMedium = style(FontWeight.Medium, 24, 32, -0.005),
    headlineSmall = style(FontWeight.Medium, 22, 28, 0.0),
    titleLarge = style(FontWeight.Medium, 20, 28, 0.0),
    titleMedium = style(FontWeight.SemiBold, 16, 24, 0.005),
    titleSmall = style(FontWeight.SemiBold, 14, 20, 0.005),
    bodyLarge = style(FontWeight.Normal, 16, 24, 0.005),
    bodyMedium = style(FontWeight.Normal, 14, 20, 0.01),
    bodySmall = style(FontWeight.Normal, 12, 16, 0.02),
    labelLarge = style(FontWeight.Medium, 14, 20, 0.01),
    labelMedium = style(FontWeight.Medium, 12, 16, 0.03),
    labelSmall = style(FontWeight.Medium, 11, 16, 0.04),
)

/** Lead-stage colours from the palette (meaning only). */
object StageColors {
    val Lead = Color(0xFF2F617D)
    val Prospect = Color(0xFF8A5A1E)
    val Customer = Color(0xFF0B6E4F)
    val Partner = Color(0xFF6B4E71)
    val Inactive = Color(0xFF7E7A74)
}

/** App colour presets (Settings → General → App colour). Blue is the default. */
object AppColors {
    const val DEFAULT = 0xFF1F5FBFL
    /** Not a colour: use the phone's wallpaper colours (Android 12+). */
    const val WALLPAPER = 1L
    val presets = listOf(
        DEFAULT,        // Blue
        0xFF0B6E4FL,    // Emerald green (the first colour)
        0xFF00796BL,    // Teal
        0xFF6A3FB5L,    // Purple
        0xFFC62828L,    // Red
        0xFFE65100L,    // Orange
        0xFF4A4F57L,    // Grey
    )
    val wallpaperAvailable get() = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
}

private fun mix(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)
private fun contrast(a: Color, b: Color): Float {
    val l1 = a.luminance(); val l2 = b.luminance()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

/** Darkens (or lightens) [c] step by step until it reaches [min] contrast against [bg]: pale colours stay readable. */
private fun readable(c: Color, bg: Color, min: Float, toward: Color): Color {
    var x = c; var i = 0
    while (contrast(x, bg) < min && i < 20) { x = mix(x, toward, 0.1f); i++ }
    return x
}

/** The full set of shades from one chosen colour, light or dark, on the app's own neutral greys. */
private fun schemeFrom(seed: Color, dark: Boolean): ColorScheme {
    val grey = Color(0xFF5F6368)
    return if (!dark) {
        val p = readable(seed, Color.White, 4.8f, Color.Black)
        val s = mix(p, grey, 0.55f)
        LightColors.copy(
            primary = p, onPrimary = Color.White,
            primaryContainer = mix(p, Color.White, 0.82f), onPrimaryContainer = mix(p, Color.Black, 0.65f),
            inversePrimary = mix(p, Color.White, 0.5f), surfaceTint = p,
            secondary = s, onSecondary = Color.White,
            secondaryContainer = mix(s, Color.White, 0.84f), onSecondaryContainer = mix(s, Color.Black, 0.65f),
        )
    } else {
        val bg = DarkColors.background
        val p = readable(mix(seed, Color.White, 0.35f), bg, 7f, Color.White)
        val s = mix(p, Color(0xFFB0B4BA), 0.55f)
        DarkColors.copy(
            primary = p, onPrimary = mix(seed, Color.Black, 0.7f),
            primaryContainer = mix(seed, Color.Black, 0.5f), onPrimaryContainer = mix(p, Color.White, 0.6f),
            inversePrimary = readable(seed, Color.White, 4.5f, Color.Black), surfaceTint = p,
            secondary = s, onSecondary = mix(s, Color.Black, 0.75f),
            secondaryContainer = mix(s, Color.Black, 0.65f), onSecondaryContainer = mix(s, Color.White, 0.6f),
        )
    }
}

@Composable
fun AppTheme(mode: ThemeMode = ThemeMode.System, appColor: Long = AppColors.DEFAULT, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    // Status / navigation bar icons follow the app's theme, not the phone's (they differ when forced).
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(
        colorScheme = when {
            appColor == AppColors.WALLPAPER && AppColors.wallpaperAvailable -> {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                if (dark) androidx.compose.material3.dynamicDarkColorScheme(ctx) else androidx.compose.material3.dynamicLightColorScheme(ctx)
            }
            appColor == 0xFF0B6E4FL -> if (dark) DarkColors else LightColors // the hand-tuned original green
            else -> schemeFrom(Color(appColor.toInt()), dark)
        },
        shapes = AppShapes,
        typography = AppTypography,
        content = content,
    )
}
