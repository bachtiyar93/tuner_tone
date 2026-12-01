package com.bachtiyar.tunertone

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Visualizer style choices for the UltraMP3-inspired player display.
 */
private fun smoothVuGradient(level: Float): Color {
    val stops = listOf(
        0f to Color(0xFF35C9FF),
        0.30f to Color(0xFF32E69A),
        0.58f to Color(0xFFFFE66D),
        0.78f to Color(0xFFFFA447),
        1f to Color(0xFFFF4D67)
    )
    val clamped = level.coerceIn(0f, 1f)
    val rightIndex = stops.indexOfFirst { it.first >= clamped }.let { if (it <= 0) 1 else it }
    val left = stops[(rightIndex - 1).coerceAtLeast(0)]
    val right = stops[rightIndex.coerceAtMost(stops.lastIndex)]
    val fraction = if (right.first == left.first) 1f else ((clamped - left.first) / (right.first - left.first)).coerceIn(0f, 1f)
    return lerp(left.second, right.second, fraction)
}

enum class UltraMp3Style {
    BAR,
    WAVE,
    WAVE_STACK,
    WAVE_MIRROR,
    WAVE_RIBBON,
    WAVE_LINE,
    WAVE_DOTTED,
    WAVE_PARTICLE,
    WAVE_FILL,
    VU;

    fun next(): UltraMp3Style = when (this) {
        BAR -> WAVE
        WAVE -> WAVE_STACK
        WAVE_STACK -> WAVE_MIRROR
        WAVE_MIRROR -> WAVE_RIBBON
        WAVE_RIBBON -> WAVE_LINE
        WAVE_LINE -> WAVE_DOTTED
        WAVE_DOTTED -> WAVE_PARTICLE
        WAVE_PARTICLE -> WAVE_FILL
        WAVE_FILL -> VU
        VU -> BAR
    }

    fun previous(): UltraMp3Style = when (this) {
        BAR -> VU
        WAVE -> BAR
        WAVE_STACK -> WAVE
        WAVE_MIRROR -> WAVE_STACK
        WAVE_RIBBON -> WAVE_MIRROR
        WAVE_LINE -> WAVE_RIBBON
        WAVE_DOTTED -> WAVE_LINE
        WAVE_PARTICLE -> WAVE_DOTTED
        WAVE_FILL -> WAVE_PARTICLE
        VU -> WAVE_FILL
    }
}

/**
 * Visualizer function inspired by the classic Symbian UltraMP3 player.
 * Uses the project's existing MaterialTheme and ThemeRuntimeTokens without creating new themes.
 *
 * Supported styles (selected via player swipe at the same level as the album card):
 * - BAR: Segmented LED matrix bars with unlit ghosting and gravity-accelerated peak caps.
 * - WAVE: CRT phosphor oscilloscope waveform trace.
 * - VU: Dual-channel stereo VU meters with overload clip indicators.
 */
@Composable
fun UltraMp3Visualizer(
    style: UltraMp3Style = UltraMp3Style.BAR,
    spectrum: List<Float> = emptyList(),
    waveform: List<Float> = emptyList(),
    available: Boolean = true,
    isPlaying: Boolean = true,
    audioFormatLabel: String? = null,
    modifier: Modifier = Modifier
) {
    // Theme colors sourced directly from the project's existing theme structure
    val colorScheme = MaterialTheme.colorScheme
    val cardRadius = LocalThemeRuntimeTokens.current.cardCornerRadius

    val litBaseColor = colorScheme.primary
    val litMidColor = colorScheme.secondary
    val litPeakColor = colorScheme.error
    val unlitSegmentColor = colorScheme.onSurfaceVariant.copy(alpha = 0.12f)
    val peakCapColor = colorScheme.primary
    val waveColor = colorScheme.primary
    val waveGlowColor = colorScheme.primary.copy(alpha = 0.35f)
    val screenBg = colorScheme.surfaceVariant
    val gridColor = colorScheme.outlineVariant.copy(alpha = 0.45f)
    val textPrimary = colorScheme.primary
    val textSecondary = colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()

    val barCount = 64
    val segmentCount = 24

    val smoothedLevels = remember { FloatArray(barCount) { 0f } }
    val peakLevels = remember { FloatArray(barCount) { 0f } }
    val peakHoldTimes = remember { LongArray(barCount) { 0L } }
    val peakVelocities = remember { FloatArray(barCount) { 0f } }

    var idlePhase by remember { mutableFloatStateOf(0f) }
    var lastFrameNano by remember { mutableLongStateOf(0L) }
    var latestSpectrum by remember { mutableStateOf(spectrum) }

    LaunchedEffect(spectrum) {
        latestSpectrum = spectrum
    }

    // Ballistics physics loop
    LaunchedEffect(isPlaying, available) {
        lastFrameNano = 0L
        while (isActive) {
            withFrameNanos { frameTimeNanos ->
                val dt = if (lastFrameNano == 0L) 0.016f else ((frameTimeNanos - lastFrameNano) / 1_000_000_000f).coerceIn(0.005f, 0.05f)
                lastFrameNano = frameTimeNanos
                val nowMs = frameTimeNanos / 1_000_000L

                if (isPlaying) {
                    idlePhase = (idlePhase + dt * 2.5f) % (2f * Math.PI.toFloat())
                }

                val hasData = available && isPlaying && latestSpectrum.isNotEmpty()

                for (i in 0 until barCount) {
                    val rawTarget = if (hasData) {
                        val specIndex = ((i.toFloat() / barCount) * latestSpectrum.size).toInt().coerceIn(0, latestSpectrum.lastIndex)
                        latestSpectrum[specIndex].coerceIn(0f, 1f)
                    } else if (isPlaying) {
                        (0.04f + 0.03f * sin(idlePhase + i * 0.4f)).coerceIn(0f, 0.12f)
                    } else {
                        0f
                    }

                    val current = smoothedLevels[i]
                    val riseSpeed = if (style == UltraMp3Style.BAR) 72f else 50f
                    val fallSpeed = if (style == UltraMp3Style.BAR) 24f else 16f
                    val updated = if (rawTarget >= current) {
                        current + (rawTarget - current) * (dt * riseSpeed).coerceAtMost(1f)
                    } else {
                        current - (current - rawTarget) * (dt * fallSpeed).coerceAtMost(1f)
                    }
                    smoothedLevels[i] = updated.coerceIn(0f, 1f)

                    val peak = peakLevels[i]
                    if (updated >= peak) {
                        peakLevels[i] = updated
                        peakHoldTimes[i] = nowMs
                        peakVelocities[i] = 0f
                    } else {
                        val timeSincePeak = nowMs - peakHoldTimes[i]
                        val peakHoldMs = if (style == UltraMp3Style.BAR) 70L else 120L
                        if (timeSincePeak > peakHoldMs) {
                            peakVelocities[i] += 2.5f * dt
                            val newPeak = peak - peakVelocities[i] * dt
                            peakLevels[i] = max(updated, newPeak).coerceIn(0f, 1f)
                        }
                    }
                }
            }
        }
    }

    Surface(
        modifier = modifier.clip(RoundedCornerShape(cardRadius)),
        color = colorScheme.surfaceVariant,
        shape = RoundedCornerShape(cardRadius)
    ) {
        if (!available) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.ultramp3_standby),
                    color = textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.visualizer_unavailable),
                    color = textSecondary.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                when (style) {
                    UltraMp3Style.BAR -> {
                        drawSegmentedSpectrum(
                            levels = smoothedLevels,
                            peaks = peakLevels,
                            segmentCount = segmentCount,
                            litBase = litBaseColor,
                            litMid = litMidColor,
                            litPeak = litPeakColor,
                            unlit = unlitSegmentColor,
                            peakCap = peakCapColor,
                            idlePhase = idlePhase,
                            isPlaying = isPlaying
                        )
                    }
                    UltraMp3Style.WAVE,
                    UltraMp3Style.WAVE_STACK,
                    UltraMp3Style.WAVE_MIRROR,
                    UltraMp3Style.WAVE_RIBBON,
                    UltraMp3Style.WAVE_LINE,
                    UltraMp3Style.WAVE_DOTTED,
                    UltraMp3Style.WAVE_PARTICLE,
                    UltraMp3Style.WAVE_FILL -> {
                        drawOscilloscope(
                            waveform = waveform,
                            isPlaying = isPlaying,
                            idlePhase = idlePhase,
                            style = style,
                            waveColor = waveColor,
                            waveMidColor = litMidColor,
                            wavePeakColor = litPeakColor,
                            waveGlowColor = waveGlowColor,
                            gridColor = gridColor
                        )
                    }
                    UltraMp3Style.VU -> {
                        drawStereoVuMeter(
                            levels = smoothedLevels,
                            waveform = waveform,
                            textMeasurer = textMeasurer,
                            litBase = litBaseColor,
                            litMid = litMidColor,
                            litPeak = litPeakColor,
                            unlit = unlitSegmentColor
                        )
                    }
                }

                // Retro CRT scanlines overlay
                drawScanlines()
            }
        }
    }
}

private fun DrawScope.drawSegmentedSpectrum(
    levels: FloatArray,
    peaks: FloatArray,
    segmentCount: Int,
    litBase: Color,
    litMid: Color,
    litPeak: Color,
    unlit: Color,
    peakCap: Color,
    idlePhase: Float,
    isPlaying: Boolean
) {
    val barCount = levels.size
    val totalWidth = size.width
    val totalHeight = size.height

    val columnGap = (totalWidth / barCount) * 0.18f
    val barWidth = (totalWidth - (barCount - 1) * columnGap) / barCount

    val segmentGap = 0.7f
    val segmentHeight = (totalHeight - (segmentCount - 1) * segmentGap) / segmentCount

    for (barIdx in 0 until barCount) {
        val barLeft = barIdx * (barWidth + columnGap)
        val level = levels[barIdx]
        val peak = peaks[barIdx]

        val litCount = (level * segmentCount).toInt().coerceIn(0, segmentCount)
        val peakSegment = (peak * segmentCount).toInt().coerceIn(0, segmentCount - 1)

        for (segIdx in 0 until segmentCount) {
            val segTop = totalHeight - (segIdx + 1) * (segmentHeight + segmentGap)
            val isLit = segIdx < litCount
            val isPeak = segIdx == peakSegment && peak > 0.05f

            val gradientLevel = 1f - segIdx.toFloat() / (segmentCount - 1)
            val color = when {
                isPeak -> peakCap
                isLit -> smoothVuGradient(gradientLevel)
                else -> unlit.copy(alpha = 0.36f)
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(barLeft, segTop),
                size = Size(barWidth, segmentHeight),
                cornerRadius = CornerRadius(0.35f, 0.35f)
            )
        }

        if (isPlaying && peak > 0.18f) {
            val peakY = totalHeight - peakSegment * (segmentHeight + segmentGap)
            val particleRadius = (barWidth * 0.16f).coerceIn(1f, 2.2f)
            for (particle in 0 until 3) {
                val fall = ((idlePhase * 38f + barIdx * 7f + particle * 9f) % 18f)
                val side = sin(idlePhase * 1.7f + barIdx * 0.5f + particle).coerceIn(-1f, 1f)
                drawCircle(
                    color = peakCap.copy(alpha = (0.35f - particle * 0.08f).coerceAtLeast(0.12f)),
                    radius = particleRadius,
                    center = Offset(barLeft + barWidth / 2f + side * barWidth * 0.35f, peakY - 4f - fall)
                )
            }
        }
    }
}

private fun DrawScope.drawOscilloscope(
    waveform: List<Float>,
    isPlaying: Boolean,
    idlePhase: Float,
    style: UltraMp3Style,
    waveColor: Color,
    waveMidColor: Color,
    wavePeakColor: Color,
    waveGlowColor: Color,
    gridColor: Color
) {
    val w = size.width
    val h = size.height
    val centerY = h / 2f

    val gridLinesY = 4
    for (i in 1..gridLinesY) {
        val y = h * (i.toFloat() / (gridLinesY + 1))
        drawLine(
            color = gridColor.copy(alpha = 0.5f),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1f
        )
    }

    val gridLinesX = 6
    for (i in 1..gridLinesX) {
        val x = w * (i.toFloat() / (gridLinesX + 1))
        drawLine(
            color = gridColor.copy(alpha = 0.5f),
            start = Offset(x, 0f),
            end = Offset(x, h),
            strokeWidth = 1f
        )
    }

    drawLine(
        color = gridColor,
        start = Offset(0f, centerY),
        end = Offset(w, centerY),
        strokeWidth = 1.5f
    )

    val pointCount = if (waveform.isNotEmpty()) waveform.size else 64
    val points = mutableListOf<Offset>()

    for (i in 0 until pointCount) {
        val x = (i.toFloat() / (pointCount - 1).coerceAtLeast(1)) * w
        val amplitude = if (waveform.isNotEmpty()) {
            waveform[i].coerceIn(-1f, 1f)
        } else if (isPlaying) {
            sin(i * 0.2f + idlePhase) * 0.22f + cos(i * 0.08f - idlePhase * 1.5f) * 0.12f
        } else {
            0f
        }
        points += Offset(x, centerY - amplitude * h * 0.42f)
    }

    fun makePath(offsetY: Float = 0f, mirror: Boolean = false): Path {
        val result = Path()
        points.forEachIndexed { i, point ->
            val y = if (mirror) centerY + (centerY - point.y) + offsetY else point.y + offsetY
            if (i == 0) result.moveTo(point.x, y) else result.lineTo(point.x, y)
        }
        return result
    }

    val mainPath = makePath()
    when (style) {
        UltraMp3Style.WAVE, UltraMp3Style.WAVE_LINE -> {
            val glowWidth = if (style == UltraMp3Style.WAVE_LINE) 2f else 5.5f
            val lineWidth = if (style == UltraMp3Style.WAVE_LINE) 1.2f else 2.2f
            val waveGradient = Brush.verticalGradient(
                colors = listOf(Color(0xFFFF4D67), Color(0xFFFFE66D), Color(0xFF32E69A), Color(0xFF35C9FF)),
                startY = 0f,
                endY = h
            )
            drawPath(mainPath, waveGlowColor, style = Stroke(width = glowWidth, cap = StrokeCap.Round))
            drawPath(mainPath, waveGradient, style = Stroke(width = lineWidth, cap = StrokeCap.Round))
        }
        UltraMp3Style.WAVE_STACK -> {
            listOf(-h * 0.12f, 0f, h * 0.12f).forEachIndexed { index, offset ->
                val path = makePath(offset)
                val stackColor = smoothVuGradient(index / 2f)
                drawPath(path, stackColor.copy(alpha = 0.55f + index * 0.12f), style = Stroke(width = 2.8f, cap = StrokeCap.Round))
            }
        }
        UltraMp3Style.WAVE_MIRROR -> {
            val mirrorPath = makePath(mirror = true)
            val mirrorGradient = Brush.verticalGradient(
                colors = listOf(Color(0xFF35C9FF), Color(0xFF32E69A), Color(0xFFFFE66D), Color(0xFFFF4D67)),
                startY = 0f,
                endY = h
            )
            drawPath(mainPath, waveGlowColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
            drawPath(mirrorPath, mirrorGradient, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
        }
        UltraMp3Style.WAVE_RIBBON -> {
            for (layer in 0 until 5) {
                val ribbonPath = makePath((layer - 2) * h * 0.055f)
                val ribbonColor = smoothVuGradient(layer / 4f)
                drawPath(ribbonPath, ribbonColor.copy(alpha = 0.35f + layer * 0.11f), style = Stroke(width = 3.5f, cap = StrokeCap.Round))
            }
        }
        UltraMp3Style.WAVE_DOTTED -> points.forEachIndexed { index, point ->
            if (index % 2 == 0) {
                val dotColor = smoothVuGradient(index.toFloat() / pointCount.coerceAtLeast(1))
                drawCircle(dotColor, 2.2f, point)
            }
        }
        UltraMp3Style.WAVE_PARTICLE -> points.forEachIndexed { index, point ->
            val amplitude = (centerY - point.y).coerceIn(-h * 0.42f, h * 0.42f)
            val radius = (2f + (kotlin.math.abs(amplitude) / h) * 9f).coerceAtMost(7f)
            val amplitudeLevel = ((centerY - point.y) / h + 0.5f).coerceIn(0f, 1f)
            val particleColor = smoothVuGradient(amplitudeLevel)
            drawCircle(particleColor.copy(alpha = 0.72f), radius, point)
        }
        UltraMp3Style.WAVE_FILL -> {
            val fillPath = Path()
            fillPath.addPath(mainPath)
            fillPath.lineTo(w, h)
            fillPath.lineTo(0f, h)
            fillPath.close()
            val fillGradient = Brush.verticalGradient(
                colors = listOf(Color(0xFFFF4D67).copy(alpha = 0.58f), Color(0xFFFFE66D).copy(alpha = 0.58f), Color(0xFF32E69A).copy(alpha = 0.58f), Color(0xFF35C9FF).copy(alpha = 0.58f)),
                startY = 0f,
                endY = h
            )
            drawPath(fillPath, fillGradient)
            drawPath(mainPath, Brush.verticalGradient(listOf(Color(0xFFFF4D67), Color(0xFFFFE66D), Color(0xFF32E69A), Color(0xFF35C9FF))), style = Stroke(width = 2.2f, cap = StrokeCap.Round))
        }
        UltraMp3Style.BAR, UltraMp3Style.VU -> Unit
    }
}

private fun DrawScope.drawStereoVuMeter(
    levels: FloatArray,
    waveform: List<Float>,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    litBase: Color,
    litMid: Color,
    litPeak: Color,
    unlit: Color
) {
    val w = size.width
    val h = size.height
    val midIndex = levels.size / 2
    var leftEnergy = 0f
    var rightEnergy = 0f

    if (waveform.isNotEmpty()) {
        val split = waveform.size / 2
        leftEnergy = waveform.take(split).fold(0f) { sum, sample -> sum + sample * sample }
            .let { rms -> sqrt(rms / max(1, split).toFloat()) * 3.2f }
        rightEnergy = waveform.drop(split).fold(0f) { sum, sample -> sum + sample * sample }
            .let { rms -> sqrt(rms / max(1, waveform.size - split).toFloat()) * 3.2f }
    } else {
        for (i in 0 until midIndex) leftEnergy += levels[i]
        leftEnergy /= max(1, midIndex)
        for (i in midIndex until levels.size) rightEnergy += levels[i]
        rightEnergy /= max(1, levels.size - midIndex)
    }

    leftEnergy = leftEnergy.coerceIn(0f, 1f)
    rightEnergy = rightEnergy.coerceIn(0f, 1f)

    val segmentCount = 34
    val segmentGap = 0.65f
    val channelWidth = w * 0.17f
    val channelGap = w * 0.075f
    val groupWidth = channelWidth * 2f + channelGap
    val groupLeft = (w - groupWidth) / 2f
    val labelArea = h * 0.12f
    val meterTop = labelArea
    val meterHeight = h - labelArea * 1.45f
    val segmentHeight = (meterHeight - (segmentCount - 1) * segmentGap) / segmentCount

    fun vuGradient(level: Float): Color {
        val stops = listOf(
            0f to Color(0xFF35C9FF),
            0.30f to Color(0xFF32E69A),
            0.58f to Color(0xFFFFE66D),
            0.78f to Color(0xFFFFA447),
            1f to Color(0xFFFF4D67)
        )
        val rightIndex = stops.indexOfFirst { it.first >= level }.let { if (it <= 0) 1 else it }
        val left = stops[(rightIndex - 1).coerceAtLeast(0)]
        val right = stops[rightIndex.coerceAtMost(stops.lastIndex)]
        val fraction = if (right.first == left.first) 1f else ((level - left.first) / (right.first - left.first)).coerceIn(0f, 1f)
        return Color(
            red = left.second.red + (right.second.red - left.second.red) * fraction,
            green = left.second.green + (right.second.green - left.second.green) * fraction,
            blue = left.second.blue + (right.second.blue - left.second.blue) * fraction,
            alpha = 1f
        )
    }

    val channels = listOf("L" to leftEnergy, "R" to rightEnergy)
    channels.forEachIndexed { channelIndex, (label, energy) ->
        val left = groupLeft + channelIndex * (channelWidth + channelGap)
        val litSegments = (energy * segmentCount).toInt().coerceIn(0, segmentCount)

        for (segment in 0 until segmentCount) {
            val bottomToTop = segmentCount - 1 - segment
            val isLit = bottomToTop < litSegments
            val gradientLevel = 1f - segment.toFloat() / (segmentCount - 1)
            val color = if (isLit) vuGradient(gradientLevel) else unlit.copy(alpha = 0.28f)

            drawRoundRect(
                color = color,
                topLeft = Offset(left, meterTop + segment * (segmentHeight + segmentGap)),
                size = Size(channelWidth, segmentHeight),
                cornerRadius = CornerRadius(0.8f, 0.8f)
            )
        }

        val labelWidth = textMeasurer.measure(label, style = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)).size.width
        drawText(
            textMeasurer = textMeasurer,
            text = label,
            topLeft = Offset(left + channelWidth / 2f - labelWidth / 2f, h - h * 0.105f),
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (energy > 0.90f) litPeak else litBase
            )
        )

        val clipColor = if (energy > 0.90f) litPeak else unlit
        drawCircle(clipColor, channelWidth * 0.09f, Offset(left + channelWidth / 2f, meterTop - h * 0.035f))
    }
}

private fun DrawScope.drawScanlines() {
    val h = size.height
    val w = size.width
    val scanlineStep = 3.5f

    var y = 0f
    while (y < h) {
        drawLine(
            color = Color(0x1A000000),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1f
        )
        y += scanlineStep
    }
}
