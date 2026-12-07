package com.bachtiyar.tunertone

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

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
    val shadowStrength: Float,
    val shadowDirection: ThemeShadowDirection = ThemeShadowDirection.TOP_LEFT,
    val playButtonColor: Color = Color(0xFF43D9FF),
    val nextButtonColor: Color = Color(0xFF43D9FF),
    val prevButtonColor: Color = Color(0xFF43D9FF),
    val shuffleButtonColor: Color = Color(0xFFC9A7FF),
    val repeatButtonColor: Color = Color(0xFFC9A7FF),
    val playButtonRadius: Dp = 50.dp,
    val nextButtonRadius: Dp = 50.dp,
    val prevButtonRadius: Dp = 50.dp
)

val LocalThemeRuntimeTokens = staticCompositionLocalOf {
    ThemeRuntimeTokens(
        backgroundGradient = listOf(Color(0xFF102849), Color(0xFF141B3A), Color(0xFF29183F)),
        buttonCornerRadius = 50.dp,
        cardCornerRadius = 24.dp,
        shadowStrength = 1f,
        shadowDirection = ThemeShadowDirection.TOP_LEFT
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
fun tunerBackground(): Brush = Brush.verticalGradient(LocalThemeRuntimeTokens.current.backgroundGradient)

@Composable
fun Modifier.neumorphic(radius: Dp? = null): Modifier {
    val token = LocalThemeRuntimeTokens.current
    val effectiveRadius = radius ?: token.cardCornerRadius
    val surface = MaterialTheme.colorScheme.surface
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val highlight = if (dark) Color(0xFF344C7B) else Color.White
    val shade = if (dark) Color(0xFF080E20) else Color(0xFFB4C0D4)
    return this.drawBehind {
        val corner = effectiveRadius.toPx().coerceAtMost(size.minDimension / 2f)
        val blur = (7.dp * token.shadowStrength.coerceIn(0.2f, 1.6f)).toPx()
        val baseOffset = (3.dp * token.shadowStrength.coerceIn(0.2f, 1.6f)).toPx()
        val (highlightOffset, shadeOffset) = when (token.shadowDirection) {
            ThemeShadowDirection.TOP_LEFT -> Pair(Pair(-baseOffset, -baseOffset), Pair(baseOffset, baseOffset))
            ThemeShadowDirection.TOP_RIGHT -> Pair(Pair(baseOffset, -baseOffset), Pair(-baseOffset, baseOffset))
            ThemeShadowDirection.BOTTOM_LEFT -> Pair(Pair(-baseOffset, baseOffset), Pair(baseOffset, -baseOffset))
            ThemeShadowDirection.BOTTOM_RIGHT -> Pair(Pair(baseOffset, baseOffset), Pair(-baseOffset, -baseOffset))
            ThemeShadowDirection.CENTER -> Pair(Pair(0f, 0f), Pair(0f, 0f))
        }
        drawIntoCanvas { canvas ->
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = surface.toArgb()
            }
            paint.setShadowLayer(blur, highlightOffset.first, highlightOffset.second, highlight.copy(alpha = 0.65f).toArgb())
            canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, corner, corner, paint)
            paint.setShadowLayer(blur, shadeOffset.first, shadeOffset.second, shade.copy(alpha = 0.75f).toArgb())
            canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, corner, corner, paint)
            paint.clearShadowLayer()
        }
    }.border(
        width = 1.dp,
        brush = Brush.linearGradient(
            when (token.shadowDirection) {
                ThemeShadowDirection.TOP_LEFT -> listOf(highlight.copy(alpha = 0.48f), shade.copy(alpha = 0.35f))
                ThemeShadowDirection.TOP_RIGHT -> listOf(highlight.copy(alpha = 0.48f), shade.copy(alpha = 0.35f))
                ThemeShadowDirection.BOTTOM_LEFT -> listOf(shade.copy(alpha = 0.35f), highlight.copy(alpha = 0.48f))
                ThemeShadowDirection.BOTTOM_RIGHT -> listOf(shade.copy(alpha = 0.35f), highlight.copy(alpha = 0.48f))
                ThemeShadowDirection.CENTER -> listOf(highlight.copy(alpha = 0.4f), shade.copy(alpha = 0.3f), highlight.copy(alpha = 0.4f))
            }
        ),
        shape = RoundedCornerShape(effectiveRadius)
    )
}

@Composable
fun ComponentCard(
    style: ComponentStyle,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val token = LocalThemeRuntimeTokens.current
    val cornerRadius = style.cornerRadiusDp.dp
    val shape = RoundedCornerShape(cornerRadius)
    val shadowStr = style.shadowStrength.coerceIn(0f, 2f)

    val bgColor = when (style.bgStyle) {
        ThemeBackgroundStyle.SOLID -> style.bgColorHex.toComposeColorOr(MaterialTheme.colorScheme.surface)
        ThemeBackgroundStyle.GRADIENT -> style.bgColorHex.toComposeColorOr(MaterialTheme.colorScheme.surface)
        ThemeBackgroundStyle.TRANSPARENT -> style.bgColorHex.toComposeColorOr(MaterialTheme.colorScheme.surface).copy(alpha = 0.25f)
    }

    val bgBrush = if (style.bgStyle == ThemeBackgroundStyle.GRADIENT) {
        Brush.linearGradient(
            listOf(
                style.bgColorHex.toComposeColorOr(MaterialTheme.colorScheme.surface),
                style.bgGradientEndHex.toComposeColorOr(MaterialTheme.colorScheme.surfaceVariant)
            )
        )
    } else {
        Brush.linearGradient(listOf(bgColor, bgColor))
    }

    val textColor = style.textColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurface)
    val subtextColor = style.subtextColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurfaceVariant)
    val accentColor = style.accentColorHex.toComposeColorOr(MaterialTheme.colorScheme.primary)
    val borderColor = style.borderColorHex.toComposeColorOr(MaterialTheme.colorScheme.outlineVariant)
    val borderWidth = style.borderWidthDp.dp

    val paletteOverride = MaterialTheme.colorScheme.copy(
        surface = bgColor,
        surfaceVariant = bgColor,
        onSurface = textColor,
        onSurfaceVariant = subtextColor,
        primary = accentColor
    )

    CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides textColor
    ) {
        MaterialTheme(colorScheme = paletteOverride) {
            androidx.compose.material3.Surface(
                onClick = onClick ?: {},
                enabled = onClick != null,
                modifier = modifier
                    .drawBehind {
                        if (shadowStr > 0.05f) {
                            val cornerPx = cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
                            val blurPx = (7.dp * shadowStr).toPx()
                            val offsetPx = (3.dp * shadowStr).toPx()
                            val (hX, hY, sX, sY) = when (token.shadowDirection) {
                                ThemeShadowDirection.TOP_LEFT -> listOf(-offsetPx, -offsetPx, offsetPx, offsetPx)
                                ThemeShadowDirection.TOP_RIGHT -> listOf(offsetPx, -offsetPx, -offsetPx, offsetPx)
                                ThemeShadowDirection.BOTTOM_LEFT -> listOf(-offsetPx, offsetPx, offsetPx, -offsetPx)
                                ThemeShadowDirection.BOTTOM_RIGHT -> listOf(offsetPx, offsetPx, -offsetPx, -offsetPx)
                                ThemeShadowDirection.CENTER -> listOf(0f, -offsetPx / 2f, 0f, offsetPx / 2f)
                            }
                            val dark = bgColor.luminance() < 0.5f
                            val highlight = if (dark) Color(0xFF344C7B) else Color.White
                            val shade = if (dark) Color(0xFF080E20) else Color(0xFFB4C0D4)

                            drawIntoCanvas { canvas ->
                                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                    color = bgColor.toArgb()
                                }
                                paint.setShadowLayer(blurPx, hX, hY, highlight.copy(alpha = 0.65f).toArgb())
                                canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, cornerPx, cornerPx, paint)
                                paint.setShadowLayer(blurPx, sX, sY, shade.copy(alpha = 0.75f).toArgb())
                                canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, cornerPx, cornerPx, paint)
                                paint.clearShadowLayer()
                            }
                        }
                    }
                    .clip(shape)
                    .background(bgBrush)
                    .then(if (borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, shape) else Modifier),
                shape = shape,
                color = Color.Transparent
            ) {
                content()
            }
        }
    }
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
    val secondary = customization.secondaryHex.toComposeColorOr(if (dark) NightPalette.secondary else DayPalette.secondary)
    val surface = customization.surfaceHex.toComposeColorOr(if (dark) NightPalette.surface else DayPalette.surface)
    val onSurface = customization.onSurfaceHex.toComposeColorOr(if (dark) NightPalette.onSurface else DayPalette.onSurface)
    val backgroundTop = customization.backgroundTopHex.toComposeColorOr(if (dark) Color(0xFF102849) else Color(0xFFE5F3FC))
    val backgroundMid = customization.backgroundMiddleHex.toComposeColorOr(if (dark) Color(0xFF141B3A) else Color(0xFFE6EDF9))
    val backgroundBottom = customization.backgroundBottomHex.toComposeColorOr(if (dark) Color(0xFF29183F) else Color(0xFFEDE5F8))

    val playBtnColor = customization.playButtonHex.toComposeColorOr(accent)
    val nextBtnColor = customization.nextButtonHex.toComposeColorOr(accent)
    val prevBtnColor = customization.prevButtonHex.toComposeColorOr(accent)
    val shuffleBtnColor = customization.shuffleButtonHex.toComposeColorOr(secondary)
    val repeatBtnColor = customization.repeatButtonHex.toComposeColorOr(secondary)

    val base = if (dark) NightPalette else DayPalette
    val isAccentDark = accent.luminance() < 0.5f
    val isSecondaryDark = secondary.luminance() < 0.5f
    val palette = base.copy(
        primary = accent,
        onPrimary = if (isAccentDark) Color.White else Color(0xFF002D42),
        primaryContainer = accent.copy(alpha = if (dark) 0.28f else 0.22f),
        onPrimaryContainer = onSurface,
        secondary = secondary,
        onSecondary = if (isSecondaryDark) Color.White else Color(0xFF24104E),
        secondaryContainer = secondary.copy(alpha = if (dark) 0.28f else 0.22f),
        onSecondaryContainer = onSurface,
        surface = surface,
        surfaceVariant = surface.copy(alpha = 0.90f),
        onSurface = onSurface,
        onSurfaceVariant = onSurface.copy(alpha = 0.72f),
        background = backgroundTop,
        onBackground = onSurface
    )

    val resolvedFontFamily = when (customization.fontFamily) {
        ThemeFontFamily.DEFAULT -> FontFamily.Default
        ThemeFontFamily.SERIF -> FontFamily.Serif
        ThemeFontFamily.MONOSPACE -> FontFamily.Monospace
        ThemeFontFamily.CURSIVE -> FontFamily.Cursive
    }
    val weightDelta = when (customization.fontWeight) {
        ThemeFontWeight.NORMAL -> 0
        ThemeFontWeight.MEDIUM -> 100
        ThemeFontWeight.BOLD -> 300
    }
    val scale = customization.typographyScale.coerceIn(0.85f, 1.25f)
    fun adjustStyle(style: androidx.compose.ui.text.TextStyle): androidx.compose.ui.text.TextStyle {
        val baseWeight = style.fontWeight?.weight ?: FontWeight.Normal.weight
        val targetWeight = FontWeight((baseWeight + weightDelta).coerceIn(100, 900))
        return style.copy(
            fontSize = style.fontSize * scale,
            fontFamily = resolvedFontFamily,
            fontWeight = targetWeight
        )
    }
    val baseTypography = Typography()
    val typography = Typography(
        displayLarge = adjustStyle(baseTypography.displayLarge),
        displayMedium = adjustStyle(baseTypography.displayMedium),
        displaySmall = adjustStyle(baseTypography.displaySmall),
        headlineLarge = adjustStyle(baseTypography.headlineLarge),
        headlineMedium = adjustStyle(baseTypography.headlineMedium),
        headlineSmall = adjustStyle(baseTypography.headlineSmall),
        titleLarge = adjustStyle(baseTypography.titleLarge),
        titleMedium = adjustStyle(baseTypography.titleMedium),
        titleSmall = adjustStyle(baseTypography.titleSmall),
        bodyLarge = adjustStyle(baseTypography.bodyLarge),
        bodyMedium = adjustStyle(baseTypography.bodyMedium),
        bodySmall = adjustStyle(baseTypography.bodySmall),
        labelLarge = adjustStyle(baseTypography.labelLarge),
        labelMedium = adjustStyle(baseTypography.labelMedium),
        labelSmall = adjustStyle(baseTypography.labelSmall)
    )

    val shapeScale = customization.shapeScale.coerceIn(0.8f, 1.35f)
    val btnRadius = (customization.buttonCornerRadiusDp * shapeScale).dp
    val cardRadius = (customization.cardCornerRadiusDp * shapeScale).dp
    val playBtnRadius = (customization.playButtonRadiusDp * shapeScale).dp
    val nextBtnRadius = (customization.nextButtonRadiusDp * shapeScale).dp
    val prevBtnRadius = (customization.prevButtonRadiusDp * shapeScale).dp

    val shapes = Shapes(
        extraSmall = RoundedCornerShape((8f * shapeScale).dp),
        small = RoundedCornerShape((12f * shapeScale).dp),
        medium = RoundedCornerShape((customization.cardCornerRadiusDp * 0.75f * shapeScale).dp),
        large = RoundedCornerShape(cardRadius),
        extraLarge = RoundedCornerShape(btnRadius)
    )
    val runtimeTokens = ThemeRuntimeTokens(
        backgroundGradient = listOf(backgroundTop, backgroundMid, backgroundBottom),
        buttonCornerRadius = btnRadius,
        cardCornerRadius = cardRadius,
        shadowStrength = customization.shadowStrength.coerceIn(0.2f, 1.6f),
        shadowDirection = customization.shadowDirection,
        playButtonColor = playBtnColor,
        nextButtonColor = nextBtnColor,
        prevButtonColor = prevBtnColor,
        shuffleButtonColor = shuffleBtnColor,
        repeatButtonColor = repeatBtnColor,
        playButtonRadius = playBtnRadius,
        nextButtonRadius = nextBtnRadius,
        prevButtonRadius = prevBtnRadius
    )
    val activity = LocalActivity.current
    SideEffect {
        activity?.window?.let { window ->
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(
        LocalThemeRuntimeTokens provides runtimeTokens,
        androidx.compose.material3.LocalContentColor provides palette.onBackground
    ) {
        MaterialTheme(
            colorScheme = palette,
            typography = typography,
            shapes = shapes
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tunerBackground())
            ) {
                content()
            }
        }
    }
}
