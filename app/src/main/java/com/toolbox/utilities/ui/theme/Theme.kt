package com.toolbox.utilities.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.utilities.R
import com.toolbox.utilities.data.AppPrefs

// Brand palette (mirrors the green reference design)
val Green = Color(0xFF0E8B4A)
val GreenDark = Color(0xFF0A6B38)
val GreenDeep = Color(0xFF075A2F)
val Mint = Color(0xFFE3F5EA)
val MintSoft = Color(0xFFF0FAF3)
val Lime = Color(0xFF9BD45A)
val Gold = Color(0xFFF5B400)
val Surface = Color(0xFFF3F6F4)
val Ink = Color(0xFF17201B)
val InkMuted = Color(0xFF6C7A72)
val Line = Color(0xFFE2E8E4)
val Danger = Color(0xFFE5484D)

private val LightColors = lightColorScheme(
    primary = Green, onPrimary = Color.White, primaryContainer = Mint, onPrimaryContainer = GreenDeep,
    secondary = Lime, onSecondary = Ink, secondaryContainer = MintSoft, onSecondaryContainer = GreenDeep,
    tertiary = Gold, onTertiary = Ink, background = Surface, onBackground = Ink,
    surface = Color.White, onSurface = Ink, surfaceVariant = Color(0xFFEDF2EE), onSurfaceVariant = InkMuted,
    outline = Line, outlineVariant = Line, error = Danger, onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4CCB84), onPrimary = Color(0xFF00391B), primaryContainer = Color(0xFF0B4A29), onPrimaryContainer = Mint,
    secondary = Lime, onSecondary = Ink, secondaryContainer = Color(0xFF1B3A28), onSecondaryContainer = Mint,
    tertiary = Gold, onTertiary = Ink, background = Color(0xFF0F1512), onBackground = Color(0xFFE6EEE9),
    surface = Color(0xFF161E1A), onSurface = Color(0xFFE6EEE9), surfaceVariant = Color(0xFF1F2924), onSurfaceVariant = Color(0xFFA5B3AB),
    outline = Color(0xFF2B3630), outlineVariant = Color(0xFF2B3630), error = Color(0xFFFF6B6B), onError = Color(0xFF3B0000),
)

val ToolboxShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp), extraLarge = RoundedCornerShape(28.dp),
)

/** Plus Jakarta Sans (variable font, SIL OFL) — one file, every weight the typography uses. */
@OptIn(ExperimentalTextApi::class)
private val Rounded = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { w ->
        Font(R.font.plus_jakarta_sans, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
    }
)

val ToolboxTypography = Typography(
    headlineMedium = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Medium, fontSize = 11.sp),
)

@Composable
fun ToolboxTheme(themeMode: AppPrefs.ThemeMode = AppPrefs.ThemeMode.SYSTEM, dynamicColor: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        AppPrefs.ThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppPrefs.ThemeMode.LIGHT -> false
        AppPrefs.ThemeMode.DARK -> true
    }
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, typography = ToolboxTypography, shapes = ToolboxShapes, content = content)
}
