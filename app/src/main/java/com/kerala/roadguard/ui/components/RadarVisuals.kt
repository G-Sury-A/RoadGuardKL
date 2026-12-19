package com.kerala.roadguard.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kerala.roadguard.ui.theme.RoadGuardColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Matte-dark smoked card elevated with a subtle 1dp alabaster hairline stroke (no drop shadow).
 */
@Composable
fun InstrumentCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = RoadGuardColors.Smoked,
    borderColor: Color = RoadGuardColors.Hairline,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Box(content = content)
    }
}

/**
 * Live status indicator dot inspired by automotive instrument clusters.
 * Pulses softly in terracotta while radar is armed.
 */
@Composable
fun PulsingStatusDot(
    isActive: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp
) {
    if (!isActive) {
        Box(
            modifier = modifier
                .size(size)
                .background(RoadGuardColors.StoneMuted, CircleShape)
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "status_pulse")
    val ringScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_scale"
    )
    val ringAlpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_alpha"
    )

    Canvas(modifier = modifier.size(size * 2.2f)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val baseRadius = size.toPx() / 2f
        drawCircle(
            color = RoadGuardColors.Terracotta.copy(alpha = ringAlpha),
            radius = baseRadius * ringScale,
            center = center
        )
        drawCircle(
            color = RoadGuardColors.Terracotta,
            radius = baseRadius,
            center = center
        )
    }
}

/**
 * Subtle concentric radar rings with precision tick marks inspired by
 * automotive instrument gauges and matte dark map radar vignettes.
 */
@Composable
fun RadarRingVignette(
    isArmed: Boolean,
    modifier: Modifier = Modifier,
    showCone: Boolean = true,
    isProximityHot: Boolean = false,
    accentColor: Color = RoadGuardColors.Terracotta
) {
    val transition = rememberInfiniteTransition(label = "radar_ring")
    val pulseDuration = if (isProximityHot) 1400 else 2800
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = pulseDuration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_sweep"
    )

    Canvas(modifier = modifier) {
        val radiusMax = minOf(size.width, size.height) * 0.48f
        val center = Offset(size.width / 2f, size.height / 2f)
        val strokeColor = RoadGuardColors.Alabaster.copy(alpha = if (isArmed) 0.11f else 0.07f)

        // Concentric rings
        listOf(0.32f, 0.62f, 0.92f).forEach { factor ->
            drawCircle(
                color = strokeColor,
                radius = radiusMax * factor,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Subtle outer instrument tick marks (every 30 deg)
        val tickInner = radiusMax * 0.94f
        val tickOuter = radiusMax * 1.01f
        for (deg in 0 until 360 step 30) {
            val rad = Math.toRadians(deg.toDouble())
            val start = Offset(
                x = center.x + (cos(rad) * tickInner).toFloat(),
                y = center.y + (sin(rad) * tickInner).toFloat()
            )
            val end = Offset(
                x = center.x + (cos(rad) * tickOuter).toFloat(),
                y = center.y + (sin(rad) * tickOuter).toFloat()
            )
            drawLine(
                color = RoadGuardColors.Stone.copy(alpha = 0.25f),
                start = start,
                end = end,
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Forward ±25° directional cone
        if (showCone) {
            val coneColor = if (isArmed) accentColor.copy(alpha = 0.16f) else RoadGuardColors.Stone.copy(alpha = 0.08f)
            val coneEdge = if (isArmed) accentColor.copy(alpha = 0.42f) else RoadGuardColors.Stone.copy(alpha = 0.20f)
            val arcSize = Size(radiusMax * 1.84f, radiusMax * 1.84f)
            val topLeft = Offset(center.x - arcSize.width / 2f, center.y - arcSize.height / 2f)
            drawArc(
                color = coneColor,
                startAngle = -115f,
                sweepAngle = 50f,
                useCenter = true,
                topLeft = topLeft,
                size = arcSize
            )
            drawArc(
                color = coneEdge,
                startAngle = -115f,
                sweepAngle = 50f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Expanding radar wave while armed
        if (isArmed) {
            val pulseRadius = radiusMax * (0.12f + sweep * 0.80f)
            val pulseAlpha = (1f - sweep) * (if (isProximityHot) 0.58f else 0.35f)
            drawCircle(
                color = accentColor.copy(alpha = pulseAlpha),
                radius = pulseRadius,
                center = center,
                style = Stroke(width = if (isProximityHot) 2.2.dp.toPx() else 1.5.dp.toPx())
            )
        }

        // Center anchor dot
        drawCircle(
            color = if (isArmed) accentColor else RoadGuardColors.StoneMuted,
            radius = 3.5.dp.toPx(),
            center = center
        )
    }
}

/**
 * Compact 240° speedometer arc inspired by minimalist dark EV clusters.
 */
@Composable
fun SpeedArcGauge(
    speedKmh: Float,
    modifier: Modifier = Modifier,
    maxSpeedKmh: Float = 120f
) {
    val targetProgress = (speedKmh / maxSpeedKmh).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessLow
        ),
        label = "speed_arc_progress"
    )
    Canvas(modifier = modifier) {
        val strokeWidth = 4.dp.toPx()
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = RoadGuardColors.HairlineStrong,
            startAngle = 150f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        if (animatedProgress > 0f) {
            drawArc(
                color = RoadGuardColors.Terracotta,
                startAngle = 150f,
                sweepAngle = 240f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
    }
}
