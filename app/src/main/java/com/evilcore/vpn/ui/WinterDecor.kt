package com.evilcore.vpn.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class Snowflake(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val speedPerSec: Float,
    val swayAmplitudeDp: Float,
    val swayFreq: Float,
    val phase: Float,
    val alpha: Float
)

@Composable
fun SnowfallBackground(
    modifier: Modifier = Modifier,
    flakeCount: Int = 46
) {
    val flakeColor = AppText
    val flakes = remember(flakeCount) {
        val rnd = Random(2026)
        List(flakeCount) {
            Snowflake(
                xFraction = rnd.nextFloat(),
                yFraction = rnd.nextFloat(),
                radiusDp = 1.2f + rnd.nextFloat() * 2.4f,
                speedPerSec = 0.045f + rnd.nextFloat() * 0.075f,
                swayAmplitudeDp = 6f + rnd.nextFloat() * 14f,
                swayFreq = 0.7f + rnd.nextFloat() * 1.1f,
                phase = rnd.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.14f + rnd.nextFloat() * 0.34f
            )
        }
    }

    var elapsedSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val startNs = withFrameNanos { it }
        while (true) {
            withFrameNanos { nowNs ->
                elapsedSec = (nowNs - startNs) / 1_000_000_000f
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        for (f in flakes) {
            val yNorm = (f.yFraction + elapsedSec * f.speedPerSec) % 1f
            val y = yNorm * h
            val swayPx = sin(elapsedSec * f.swayFreq + f.phase) * f.swayAmplitudeDp * density
            val x = ((f.xFraction * w + swayPx) % w + w) % w
            drawCircle(
                color = flakeColor.copy(alpha = f.alpha),
                radius = f.radiusDp * density,
                center = Offset(x, y)
            )
        }
    }
}

private val GARLAND_COLORS = listOf(
    Color(0xFFFF6B6B),
    Color(0xFFFFD166),
    Color(0xFF4ECDC4),
    Color(0xFF70A1FF),
    Color(0xFF7BED9F)
)

@Composable
fun FestiveGarland(
    modifier: Modifier = Modifier,
    bulbCount: Int = 11
) {
    val wireColor = AppBorderStrong
    val capColor = AppTextMuted
    val transition = rememberInfiniteTransition(label = "garland")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "twinkle"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || bulbCount < 2) return@Canvas

        val wirePath = Path()
        val topY = 2.dp.toPx()
        val sagY = 10.dp.toPx()
        val step = w / (bulbCount + 1)

        wirePath.moveTo(0f, topY)
        for (i in 0..bulbCount) {
            val startX = i * step
            val endX = (i + 1) * step
            val midX = (startX + endX) * 0.5f
            wirePath.quadraticTo(midX, sagY, endX, topY)
        }
        drawPath(
            path = wirePath,
            color = wireColor,
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        )

        val bulbRadius = 3.6.dp.toPx()
        val capW = 3.2.dp.toPx()
        val capH = 2.8.dp.toPx()

        for (i in 1..bulbCount) {
            val x = i * step
            val y = topY + 2.dp.toPx()
            val color = GARLAND_COLORS[(i - 1) % GARLAND_COLORS.size]
            val pulse = 0.45f + 0.55f * ((cos(phase + i * 1.15f) + 1f) * 0.5f)
            val bulbCenter = Offset(x, y + capH + bulbRadius * 0.9f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = 0.48f * pulse),
                        color.copy(alpha = 0f)
                    ),
                    center = bulbCenter,
                    radius = bulbRadius * 3.8f
                ),
                radius = bulbRadius * 3.8f,
                center = bulbCenter
            )

            drawRect(
                color = capColor,
                topLeft = Offset(x - capW * 0.5f, y),
                size = androidx.compose.ui.geometry.Size(capW, capH)
            )

            drawCircle(
                color = color.copy(alpha = 0.35f + 0.65f * pulse),
                radius = bulbRadius,
                center = bulbCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f * pulse),
                radius = bulbRadius * 0.36f,
                center = Offset(bulbCenter.x - bulbRadius * 0.25f, bulbCenter.y - bulbRadius * 0.25f)
            )
        }
    }
}
