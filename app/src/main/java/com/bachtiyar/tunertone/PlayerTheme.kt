package com.bachtiyar.tunertone

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class PlayerSlot {
    ARTWORK,
    TRACK_INFO,
    SEEK_BAR,
    PLAYBACK_CONTROLS,
    PLAYBACK_OPTIONS
}

data class PlayerLayoutConfig(
    val slots: List<PlayerSlot> = PlayerSlot.entries
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class ThemeRuntimeTokens(
    val backgroundGradient: List<Color>,
    val buttonCornerRadius: Dp,
    val cardCornerRadius: Dp,
    val shadowStrength: Float
)

val LocalThemeRuntimeTokens = staticCompositionLocalOf {
    ThemeRuntimeTokens(
        backgroundGradient = listOf(Color(0xFF102849), Color(0xFF141B3A), Color(0xFF29183F)),
        buttonCornerRadius = 50.dp,
        cardCornerRadius = 24.dp,
        shadowStrength = 1f
    )
}

private val NightPalette = darkColorScheme(
    primary = Color(0xFF43D9FF),
    onPrimary = Color(0xFF002D42),
    primaryContainer = Color(0xFF204E77),
    onPrimaryContainer = Color(0xFFE1F4FF),
    secondary = Color(0xFFC9A7FF),
    onSecondary = Color(0xFF35165E),
    secondaryContainer = Color(0xFF443263),
    onSecondaryContainer = Color(0xFFEEDCFF),
    background = Color(0xFF101A38),
    surface = Color(0xFF182446),
    surfaceVariant = Color(0xFF263354),
    onBackground = Color(0xFFEAF1FF),
    onSurface = Color(0xFFEAF1FF),
    onSurfaceVariant = Color(0xFFBAC9E6),
    outline = Color(0xFF8194BA),
    outlineVariant = Color(0xFF3A4B70)
)

private val DayPalette = lightColorScheme(
    primary = Color(0xFF006F99),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7EAFF),
    onPrimaryContainer = Color(0xFF002D46),
    secondary = Color(0xFF634597),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9DCFF),
    onSecondaryContainer = Color(0xFF24104E),
    background = Color(0xFFE6EDF9),
    surface = Color(0xFFEDF1FC),
    surfaceVariant = Color(0xFFD9E2F4),
    onBackground = Color(0xFF17233A),
    onSurface = Color(0xFF17233A),
    onSurfaceVariant = Color(0xFF42536D),
    outline = Color(0xFF70809A),
    outlineVariant = Color(0xFFBAC9DF)
)

@Composable
fun tunerBackground(): Brush = Brush.linearGradient(LocalThemeRuntimeTokens.current.backgroundGradient)

@Composable
fun Modifier.neumorphic(radius: Dp = 18.dp): Modifier {
    val token = LocalThemeRuntimeTokens.current
    val surface = MaterialTheme.colorScheme.surface
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val highlight = if (dark) Color(0xFF344C7B) else Color.White
    val shade = if (dark) Color(0xFF080E20) else Color(0xFFB4C0D4)
    return this.drawBehind {
        val corner = radius.toPx().coerceAtMost(size.minDimension / 2f)
        val blur = (7.dp * token.shadowStrength.coerceIn(0.2f, 1.6f)).toPx()
        val offset = (3.dp * token.shadowStrength.coerceIn(0.2f, 1.6f)).toPx()
        drawIntoCanvas { canvas ->
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = surface.toArgb()
            }
            paint.setShadowLayer(blur, -offset, -offset, highlight.copy(alpha = 0.65f).toArgb())
            canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, corner, corner, paint)
            paint.setShadowLayer(blur, offset, offset, shade.copy(alpha = 0.75f).toArgb())
            canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, corner, corner, paint)
            paint.clearShadowLayer()
        }
    }.border(
        width = 1.dp,
        brush = Brush.linearGradient(listOf(highlight.copy(alpha = 0.48f), shade.copy(alpha = 0.35f))),
        shape = RoundedCornerShape(radius)
    )
}

@Composable
fun TunerToneTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    customization: ThemeCustomization = ThemeCustomization(),
    content: @Composable () -> Unit
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accent = customization.accentHex.toComposeColorOr(if (dark) NightPalette.primary else DayPalette.primary)
    val backgroundTop = customization.backgroundTopHex.toComposeColorOr(if (dark) Color(0xFF102849) else Color(0xFFE5F3FC))
    val backgroundMid = customization.backgroundMiddleHex.toComposeColorOr(if (dark) Color(0xFF141B3A) else Color(0xFFE6EDF9))
    val backgroundBottom = customization.backgroundBottomHex.toComposeColorOr(if (dark) Color(0xFF29183F) else Color(0xFFEDE5F8))
    val base = if (dark) NightPalette else DayPalette
    val palette = base.copy(
        primary = accent,
        primaryContainer = accent.copy(alpha = if (dark) 0.28f else 0.22f)
    )
    val scale = customization.typographyScale.coerceIn(0.85f, 1.25f)
    val typography = Typography().let { type ->
        type.copy(
            displayLarge = type.displayLarge.copy(fontSize = type.displayLarge.fontSize * scale),
            displayMedium = type.displayMedium.copy(fontSize = type.displayMedium.fontSize * scale),
            displaySmall = type.displaySmall.copy(fontSize = type.displaySmall.fontSize * scale),
            headlineLarge = type.headlineLarge.copy(fontSize = type.headlineLarge.fontSize * scale),
            headlineMedium = type.headlineMedium.copy(fontSize = type.headlineMedium.fontSize * scale),
            headlineSmall = type.headlineSmall.copy(fontSize = type.headlineSmall.fontSize * scale),
            titleLarge = type.titleLarge.copy(fontSize = type.titleLarge.fontSize * scale),
            titleMedium = type.titleMedium.copy(fontSize = type.titleMedium.fontSize * scale),
            titleSmall = type.titleSmall.copy(fontSize = type.titleSmall.fontSize * scale),
            bodyLarge = type.bodyLarge.copy(fontSize = type.bodyLarge.fontSize * scale),
            bodyMedium = type.bodyMedium.copy(fontSize = type.bodyMedium.fontSize * scale),
            bodySmall = type.bodySmall.copy(fontSize = type.bodySmall.fontSize * scale),
            labelLarge = type.labelLarge.copy(fontSize = type.labelLarge.fontSize * scale),
            labelMedium = type.labelMedium.copy(fontSize = type.labelMedium.fontSize * scale),
            labelSmall = type.labelSmall.copy(fontSize = type.labelSmall.fontSize * scale)
        )
    }
    val shapeScale = customization.shapeScale.coerceIn(0.8f, 1.35f)
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp * shapeScale),
        small = RoundedCornerShape(12.dp * shapeScale),
        medium = RoundedCornerShape(18.dp * shapeScale),
        large = RoundedCornerShape(24.dp * shapeScale),
        extraLarge = RoundedCornerShape(32.dp * shapeScale)
    )
    val runtimeTokens = ThemeRuntimeTokens(
        backgroundGradient = listOf(backgroundTop, backgroundMid, backgroundBottom),
        buttonCornerRadius = 50.dp * shapeScale,
        cardCornerRadius = 24.dp * shapeScale,
        shadowStrength = customization.shadowStrength.coerceIn(0.2f, 1.4f)
    )
    val activity = LocalContext.current as? Activity
    SideEffect {
        activity?.window?.let { window ->
            window.statusBarColor = palette.background.toArgb()
            window.navigationBarColor = palette.background.toArgb()
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalThemeRuntimeTokens provides runtimeTokens) {
        MaterialTheme(
            colorScheme = palette,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
