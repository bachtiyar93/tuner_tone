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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Visualizer style choices for the UltraMP3-inspired player display.
 */
enum class UltraMp3Style {
    BAR,
    WAVE,
    VU;

    fun next(): UltraMp3Style = when (this) {
        BAR -> WAVE
        WAVE -> VU
        VU -> BAR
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

    val barCount = 20
    val segmentCount = 14

    val smoothedLevels = remember { FloatArray(barCount) { 0f } }
    val peakLevels = remember { FloatArray(barCount) { 0f } }
    val peakHoldTimes = remember { LongArray(barCount) { 0L } }
    val peakVelocities = remember { FloatArray(barCount) { 0f } }

    var idlePhase by remember { mutableFloatStateOf(0f) }
    var lastFrameNano by remember { mutableLongStateOf(0L) }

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

                val hasData = available && isPlaying && spectrum.isNotEmpty()

                for (i in 0 until barCount) {
                    val rawTarget = if (hasData) {
                        val specIndex = ((i.toFloat() / barCount) * spectrum.size).toInt().coerceIn(0, spectrum.lastIndex)
                        spectrum[specIndex].coerceIn(0f, 1f)
                    } else if (isPlaying) {
                        (0.04f + 0.03f * sin(idlePhase + i * 0.4f)).coerceIn(0f, 0.12f)
                    } else {
                        0f
                    }

                    val current = smoothedLevels[i]
                    val updated = if (rawTarget >= current) {
                        current + (rawTarget - current) * (dt * 50f).coerceAtMost(1f)
                    } else {
                        current - (current - rawTarget) * (dt * 16f).coerceAtMost(1f)
                    }
                    smoothedLevels[i] = updated.coerceIn(0f, 1f)

                    val peak = peakLevels[i]
                    if (updated >= peak) {
                        peakLevels[i] = updated
                        peakHoldTimes[i] = nowMs
                        peakVelocities[i] = 0f
                    } else {
                        val timeSincePeak = nowMs - peakHoldTimes[i]
                        if (timeSincePeak > 120L) {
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
                    .padding(horizontal = 8.dp, vertical = 6.dp)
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
                            peakCap = peakCapColor
                        )
                    }
                    UltraMp3Style.WAVE -> {
                        drawOscilloscope(
                            waveform = waveform,
                            isPlaying = isPlaying,
                            idlePhase = idlePhase,
                            waveColor = waveColor,
                            waveGlowColor = waveGlowColor,
                            gridColor = gridColor
                        )
                    }
                    UltraMp3Style.VU -> {
                        drawStereoVuMeter(
                            levels = smoothedLevels,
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
    peakCap: Color
) {
    val barCount = levels.size
    val totalWidth = size.width
    val totalHeight = size.height

    val columnGap = totalWidth * 0.018f
    val barWidth = (totalWidth - (barCount - 1) * columnGap) / barCount

    val segmentGap = 1.8f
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

            val color = when {
                isPeak -> peakCap
                isLit && segIdx >= (segmentCount * 0.82f) -> litPeak
                isLit && segIdx >= (segmentCount * 0.58f) -> litMid
                isLit -> litBase
                else -> unlit
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(barLeft, segTop),
                size = Size(barWidth, segmentHeight),
                cornerRadius = CornerRadius(1.2f, 1.2f)
            )
        }
    }
}

private fun DrawScope.drawOscilloscope(
    waveform: List<Float>,
    isPlaying: Boolean,
    idlePhase: Float,
    waveColor: Color,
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

    val path = Path()
    val pointCount = if (waveform.isNotEmpty()) waveform.size else 64

    for (i in 0 until pointCount) {
        val x = (i.toFloat() / (pointCount - 1)) * w
        val amplitude = if (waveform.isNotEmpty()) {
            waveform[i].coerceIn(-1f, 1f)
        } else if (isPlaying) {
            (sin(i * 0.2f + idlePhase) * 0.22f + cos(i * 0.08f - idlePhase * 1.5f) * 0.12f)
        } else {
            0f
        }
        val y = centerY - amplitude * (h * 0.42f)

        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }

    drawPath(
        path = path,
        color = waveGlowColor,
        style = Stroke(width = 5.5f, cap = StrokeCap.Round)
    )
    drawPath(
        path = path,
        color = waveColor,
        style = Stroke(width = 2.2f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawStereoVuMeter(
    levels: FloatArray,
    litBase: Color,
    litMid: Color,
    litPeak: Color,
    unlit: Color
) {
    val w = size.width
    val h = size.height

    val midIndex = levels.size / 2
    var leftEnergy = 0f
    for (i in 0 until midIndex) leftEnergy += levels[i]
    leftEnergy = (leftEnergy / max(1, midIndex)).coerceIn(0f, 1f)

    var rightEnergy = 0f
    for (i in midIndex until levels.size) rightEnergy += levels[i]
    rightEnergy = (rightEnergy / max(1, levels.size - midIndex)).coerceIn(0f, 1f)

    val channelHeight = h * 0.32f
    val gap = h * 0.16f
    val segmentCount = 20
    val segGap = 2f

    val startX = w * 0.10f
    val meterWidth = w * 0.88f
    val segWidth = (meterWidth - (segmentCount - 1) * segGap) / segmentCount

    val channels = listOf("L" to leftEnergy, "R" to rightEnergy)

    channels.forEachIndexed { chIdx, (_, energy) ->
        val topY = if (chIdx == 0) (h * 0.18f) else (h * 0.18f + channelHeight + gap)
        val litSegs = (energy * segmentCount).toInt().coerceIn(0, segmentCount)

        for (s in 0 until segmentCount) {
            val segLeft = startX + s * (segWidth + segGap)
            val isLit = s < litSegs

            val color = when {
                isLit && s >= (segmentCount - 2) -> litPeak
                isLit && s >= (segmentCount * 0.65f) -> litMid
                isLit -> litBase
                else -> unlit
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(segLeft, topY),
                size = Size(segWidth, channelHeight),
                cornerRadius = CornerRadius(1.5f, 1.5f)
            )
        }

        val clipLedRadius = channelHeight * 0.28f
        val clipLedColor = if (energy > 0.90f) litPeak else unlit
        drawCircle(
            color = clipLedColor,
            radius = clipLedRadius,
            center = Offset(w - clipLedRadius - 2f, topY + channelHeight / 2f)
        )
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
