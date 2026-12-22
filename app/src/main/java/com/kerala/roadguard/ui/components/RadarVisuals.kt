package com.kerala.roadguard.ui.components

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kerala.roadguard.data.local.CameraEntity
import com.kerala.roadguard.ui.motion.RoadGuardMotion
import com.kerala.roadguard.ui.theme.RoadGuardColors
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Cached deterministic 128x128 bead-blasted anodized aluminum micro-grain texture.
 * Eliminates 8-bit gradient banding and gives dark fixtures subtle tactile surface depth.
 */
object SurfaceTextureCache {
    private var cachedBitmap: ImageBitmap? = null

    fun grainBitmap(): ImageBitmap {
        cachedBitmap?.let { return it }
        val size = 128
        val pixels = IntArray(size * size)
        val rng = Random(40491)
        for (i in pixels.indices) {
            // Balanced monochrome grain centered softly so alpha blends cleanly over matte dark surfaces
            val bright = rng.nextInt(100) > 48
            val alpha = rng.nextInt(14, 46)
            val luma = if (bright) 0xF2 else 0x05
            val g = if (bright) 0xEF else 0x05
            val b = if (bright) 0xEA else 0x06
            pixels[i] = (alpha shl 24) or (luma shl 16) or (g shl 8) or b
        }
        val bmp = android.graphics.Bitmap.createBitmap(
            pixels,
            size,
            size,
            android.graphics.Bitmap.Config.ARGB_8888
        ).asImageBitmap()
        cachedBitmap = bmp
        return bmp
    }
}

/**
 * Draws the cached bead-blasted matte aluminum noise grain across a composable.
 */
fun Modifier.matteGrainOverlay(alpha: Float = 0.08f): Modifier = this.drawWithCache {
    val brush = ShaderBrush(
        ImageShader(
            image = SurfaceTextureCache.grainBitmap(),
            tileModeX = TileMode.Repeated,
            tileModeY = TileMode.Repeated
        )
    )
    onDrawWithContent {
        drawContent()
        drawRect(brush = brush, alpha = alpha)
    }
}

/**
 * Milled matte-dark smoked fixture card featuring:
 *  - Subtle top-lit directional surface gradient (depth over flat color)
 *  - Cached anodized aluminum micro-grain texture
 *  - Overhead chamfered top-edge specular lip + subtle lower inner shadow crease
 */
@Composable
fun InstrumentCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = RoadGuardColors.Smoked,
    borderColor: Color = RoadGuardColors.Hairline,
    borderWidth: Dp = 1.dp,
    grainAlpha: Float = 0.065f,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .drawWithCache {
                    val topTint = containerColor.copy(
                        red = (containerColor.red + 0.022f).coerceAtMost(1f),
                        green = (containerColor.green + 0.020f).coerceAtMost(1f),
                        blue = (containerColor.blue + 0.018f).coerceAtMost(1f)
                    )
                    val bottomShade = containerColor.copy(
                        red = (containerColor.red - 0.016f).coerceAtLeast(0f),
                        green = (containerColor.green - 0.016f).coerceAtLeast(0f),
                        blue = (containerColor.blue - 0.015f).coerceAtLeast(0f)
                    )
                    val surfaceGrad = Brush.verticalGradient(listOf(topTint, containerColor, bottomShade))
                    val grainBrush = ShaderBrush(
                        ImageShader(
                            image = SurfaceTextureCache.grainBitmap(),
                            tileModeX = TileMode.Repeated,
                            tileModeY = TileMode.Repeated
                        )
                    )
                    val topLipBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            RoadGuardColors.Alabaster.copy(alpha = 0.14f),
                            RoadGuardColors.Alabaster.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                    val bottomCreaseBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.24f)
                        ),
                        startY = (size.height - 16.dp.toPx()).coerceAtLeast(0f),
                        endY = size.height
                    )
                    onDrawBehind {
                        drawRect(brush = surfaceGrad)
                        drawRect(brush = grainBrush, alpha = grainAlpha)
                        drawRect(brush = bottomCreaseBrush)
                        drawLine(
                            brush = topLipBrush,
                            start = Offset(cornerRadius.toPx() * 0.45f, 0.75.dp.toPx()),
                            end = Offset(size.width - cornerRadius.toPx() * 0.45f, 0.75.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                },
            content = content
        )
    }
}

/**
 * Live backlit status indicator dot inspired by automotive instrument clusters.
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
        targetValue = 2.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_scale"
    )
    val ringAlpha by transition.animateFloat(
        initialValue = 0.62f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_alpha"
    )

    Canvas(modifier = modifier.size(size * 2.2f)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val baseRadius = size.toPx() / 2f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    RoadGuardColors.Terracotta.copy(alpha = 0.45f),
                    Color.Transparent
                ),
                center = center,
                radius = baseRadius * 2.1f
            ),
            radius = baseRadius * 2.1f,
            center = center
        )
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
        drawCircle(
            color = Color(0xFFFFD8C8).copy(alpha = 0.72f),
            radius = baseRadius * 0.42f,
            center = Offset(center.x - baseRadius * 0.16f, center.y - baseRadius * 0.16f)
        )
    }
}

/**
 * Centerpiece precision recessed sapphire-glass radar instrument dial echoing [LaunchExperienceOverlay]:
 *  - Chamfered top-lit outer metallic bezel ring
 *  - Recessed smoked glass dial well with subtle grain texture & upper-left lens sheen
 *  - Concentric calibration rings + 360° degree bezel ticks
 *  - Continuous backlit phosphor sweep beam while armed (accelerates when a camera is close)
 *  - Luminous ±25° forward lock-on cone + expanding ping wave
 *  - Live pulsing camera blip with backlit halo positioned dynamically by real [distanceMeters]
 */
@Composable
fun LiveRadarScope(
    isArmed: Boolean,
    isProximityHot: Boolean,
    distanceMeters: Double?,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "live_radar_scope")
    val sweepDuration = when {
        isProximityHot -> 1900
        isArmed -> 3800
        else -> 9000
    }
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = sweepDuration, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )
    val pulseProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isProximityHot) 1300 else 2600,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "ping_progress"
    )
    val blipFrac = remember(distanceMeters, isArmed) {
        if (isArmed) KeralaMapProjection.blipRadiusFraction(distanceMeters) else null
    }
    val animatedBlipFrac by animateFloatAsState(
        targetValue = blipFrac ?: 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "blip_distance"
    )
    val accent = RoadGuardColors.Terracotta
    val grainBrush = remember {
        ShaderBrush(
            ImageShader(
                image = SurfaceTextureCache.grainBitmap(),
                tileModeX = TileMode.Repeated,
                tileModeY = TileMode.Repeated
            )
        )
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxR = size.minDimension * 0.43f

        // 1. Wide velvety rear chassis backlight bloom behind the dial fixture
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to accent.copy(alpha = if (isProximityHot) 0.24f else if (isArmed) 0.14f else 0.03f),
                0.55f to accent.copy(alpha = if (isProximityHot) 0.10f else if (isArmed) 0.055f else 0.01f),
                1.0f to Color.Transparent,
                center = center,
                radius = maxR * 1.38f
            ),
            radius = maxR * 1.38f,
            center = center
        )

        // 2. Recessed dark glass instrument dial well
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFF191716),
                0.78f to Color(0xFF131211),
                1.0f to Color(0xFF0C0B0A),
                center = Offset(center.x, center.y - maxR * 0.12f),
                radius = maxR * 1.02f
            ),
            radius = maxR * 1.01f,
            center = center
        )

        // Fine micro-grain across the recessed glass face so lighting feels physically textured
        drawCircle(
            brush = grainBrush,
            radius = maxR * 1.01f,
            center = center,
            alpha = 0.08f
        )

        // Chamfered top-lit metallic outer bezel rim (bright top lip, shaded bottom)
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(
                    RoadGuardColors.Alabaster.copy(alpha = if (isArmed) 0.28f else 0.16f),
                    RoadGuardColors.Stone.copy(alpha = 0.08f),
                    Color.Black.copy(alpha = 0.55f)
                ),
                startY = center.y - maxR * 1.02f,
                endY = center.y + maxR * 1.02f
            ),
            radius = maxR * 1.015f,
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Subtle crosshair axis lines
        val crossAlpha = if (isArmed) 0.10f else 0.05f
        drawLine(
            color = RoadGuardColors.Alabaster.copy(alpha = crossAlpha),
            start = Offset(center.x - maxR * 0.96f, center.y),
            end = Offset(center.x + maxR * 0.96f, center.y),
            strokeWidth = 0.8.dp.toPx()
        )
        drawLine(
            color = RoadGuardColors.Alabaster.copy(alpha = crossAlpha),
            start = Offset(center.x, center.y - maxR * 0.96f),
            end = Offset(center.x, center.y + maxR * 0.96f),
            strokeWidth = 0.8.dp.toPx()
        )

        // Three precision concentric rings
        listOf(0.34f to 0.11f, 0.66f to 0.15f, 0.98f to 0.24f).forEach { (factor, alpha) ->
            drawCircle(
                color = RoadGuardColors.Alabaster.copy(alpha = if (isArmed) alpha * 1.15f else alpha * 0.72f),
                radius = maxR * factor,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Precision 360° degree tick bezel (every 10°, longer every 30° & cardinal 90°)
        for (deg in 0 until 360 step 10) {
            val rad = Math.toRadians(deg.toDouble())
            val isCardinal = deg % 90 == 0
            val isMajor = deg % 30 == 0
            val inner = maxR * 1.045f
            val outer = maxR * when {
                isCardinal -> 1.15f
                isMajor -> 1.105f
                else -> 1.072f
            }
            val tickAlpha = when {
                isCardinal && isArmed -> 0.76f
                isCardinal -> 0.38f
                isMajor -> 0.32f
                else -> 0.16f
            }
            drawLine(
                color = if (isCardinal && deg == 270 && isArmed) accent else RoadGuardColors.Stone.copy(alpha = tickAlpha),
                start = Offset(
                    center.x + (cos(rad) * inner).toFloat(),
                    center.y + (sin(rad) * inner).toFloat()
                ),
                end = Offset(
                    center.x + (cos(rad) * outer).toFloat(),
                    center.y + (sin(rad) * outer).toFloat()
                ),
                strokeWidth = if (isCardinal) 1.6.dp.toPx() else 0.9.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Rotating backlit phosphor sweep beam gradient (only when armed)
        if (isArmed) {
            rotate(degrees = sweepAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.74f to Color.Transparent,
                        0.94f to accent.copy(alpha = if (isProximityHot) 0.30f else 0.17f),
                        0.992f to accent.copy(alpha = if (isProximityHot) 0.62f else 0.38f),
                        1.0f to Color(0xFFFFD8C4).copy(alpha = if (isProximityHot) 0.45f else 0.25f),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(center.x - maxR * 0.97f, center.y - maxR * 0.97f),
                    size = Size(maxR * 1.94f, maxR * 1.94f)
                )
            }
        }

        // ±25° forward lock-on directional cone
        val coneR = maxR * 0.98f
        val coneArcSize = Size(coneR * 2f, coneR * 2f)
        val coneTopLeft = Offset(center.x - coneR, center.y - coneR)
        drawArc(
            brush = Brush.radialGradient(
                colors = if (isArmed) {
                    listOf(
                        accent.copy(alpha = if (isProximityHot) 0.32f else 0.22f),
                        accent.copy(alpha = if (isProximityHot) 0.16f else 0.08f)
                    )
                } else {
                    listOf(
                        RoadGuardColors.Stone.copy(alpha = 0.08f),
                        RoadGuardColors.Stone.copy(alpha = 0.03f)
                    )
                },
                center = center,
                radius = coneR
            ),
            startAngle = -115f,
            sweepAngle = 50f,
            useCenter = true,
            topLeft = coneTopLeft,
            size = coneArcSize
        )
        drawArc(
            color = if (isArmed) {
                accent.copy(alpha = if (isProximityHot) 0.98f else 0.80f)
            } else {
                RoadGuardColors.Stone.copy(alpha = 0.28f)
            },
            startAngle = -115f,
            sweepAngle = 50f,
            useCenter = false,
            topLeft = coneTopLeft,
            size = coneArcSize,
            style = Stroke(width = if (isArmed) 2.2.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Subtle curved glass lens reflection grazing the upper-left sapphire surface
        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(
                    RoadGuardColors.Alabaster.copy(alpha = 0.09f),
                    Color.Transparent
                ),
                start = Offset(center.x - maxR * 0.7f, center.y - maxR * 0.7f),
                end = Offset(center.x, center.y - maxR * 0.1f)
            ),
            startAngle = 200f,
            sweepAngle = 62f,
            useCenter = false,
            topLeft = Offset(center.x - maxR * 0.88f, center.y - maxR * 0.88f),
            size = Size(maxR * 1.76f, maxR * 1.76f),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        )

        // Expanding ping wave while armed
        if (isArmed) {
            drawCircle(
                color = accent.copy(alpha = (1f - pulseProgress) * (if (isProximityHot) 0.62f else 0.36f)),
                radius = maxR * (0.14f + pulseProgress * 0.84f),
                center = center,
                style = Stroke(width = if (isProximityHot) 2.dp.toPx() else 1.3.dp.toPx())
            )
        }

        // Live approaching camera blip locked inside the ±25° cone with glowing phosphor halo
        if (isArmed && blipFrac != null && animatedBlipFrac > 0.05f) {
            val blipDist = maxR * animatedBlipFrac
            val blipCenter = Offset(center.x, center.y - blipDist)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.65f),
                        Color.Transparent
                    ),
                    center = blipCenter,
                    radius = 18.dp.toPx()
                ),
                radius = 18.dp.toPx(),
                center = blipCenter
            )
            drawCircle(
                color = accent.copy(alpha = (1f - pulseProgress) * 0.65f),
                radius = 5.dp.toPx() + pulseProgress * 12.dp.toPx(),
                center = blipCenter
            )
            drawCircle(
                color = RoadGuardColors.Alabaster,
                radius = 4.2.dp.toPx(),
                center = blipCenter
            )
            drawCircle(
                color = accent,
                radius = 2.4.dp.toPx(),
                center = blipCenter
            )
        }

        // Center alabaster + terracotta backlit jewel core
        if (isArmed) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = 16.dp.toPx()
                ),
                radius = 16.dp.toPx(),
                center = center
            )
        }
        drawCircle(
            color = if (isArmed) RoadGuardColors.Alabaster else RoadGuardColors.StoneMuted,
            radius = 5.2.dp.toPx(),
            center = center
        )
        drawCircle(
            color = if (isArmed) accent else RoadGuardColors.Basalt,
            radius = 2.8.dp.toPx(),
            center = center
        )
    }
}

/**
 * Compact concentric radar ring vignette used inside permission sheet & empty states.
 */
@Composable
fun RadarRingVignette(
    isArmed: Boolean,
    modifier: Modifier = Modifier,
    showCone: Boolean = true,
    isProximityHot: Boolean = false,
    accentColor: Color = RoadGuardColors.Terracotta
) {
    LiveRadarScope(
        isArmed = isArmed,
        isProximityHot = isProximityHot,
        distanceMeters = null,
        modifier = modifier
    )
}

/**
 * Precision 240° backlit radial speedometer arc with instrument tick marks and soft phosphor under-glow.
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
        val inset = strokeWidth / 2f + 2.dp.toPx()
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)
        val center = Offset(size.width / 2f, size.height / 2f)
        val tickOuter = size.minDimension / 2f
        val tickInner = tickOuter - 2.6.dp.toPx()

        // Outer hairline gauge ticks (13 divisions across 240°)
        for (i in 0..12) {
            val angleDeg = 150f + (i / 12f) * 240f
            val rad = Math.toRadians(angleDeg.toDouble())
            val isActive = (i / 12f) <= animatedProgress + 0.01f && animatedProgress > 0.01f
            drawLine(
                color = if (isActive) {
                    RoadGuardColors.Terracotta.copy(alpha = 0.90f)
                } else {
                    RoadGuardColors.StoneMuted.copy(alpha = 0.25f)
                },
                start = Offset(center.x + (cos(rad) * tickInner).toFloat(), center.y + (sin(rad) * tickInner).toFloat()),
                end = Offset(center.x + (cos(rad) * tickOuter).toFloat(), center.y + (sin(rad) * tickOuter).toFloat()),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Recessed dark track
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
            // Soft backlit terracotta phosphor under-glow arc
            drawArc(
                color = RoadGuardColors.Terracotta.copy(alpha = 0.28f),
                startAngle = 150f,
                sweepAngle = 240f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 9.5.dp.toPx(), cap = StrokeCap.Round)
            )
            // Crisp illuminated core arc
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

/**
 * Interactive 100% offline Kerala MVD camera corridor map rendered directly on a recessed
 * matte-glass Canvas with anodized grain, subtle corner reticles, crisp phosphor camera dots,
 * a tight vertical scanline, and tap-to-ping ripple feedback.
 */
@Composable
fun KeralaRadarMapGraphic(
    cameras: List<CameraEntity>,
    isArmed: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "kerala_scan")
    val scanYFraction by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isArmed) 3600 else 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_y"
    )
    val scope = rememberCoroutineScope()
    var tapPoint by remember { mutableStateOf<Offset?>(null) }
    val ripple = remember { Animatable(0f) }
    val grainBrush = remember {
        ShaderBrush(
            ImageShader(
                image = SurfaceTextureCache.grainBitmap(),
                tileModeX = TileMode.Repeated,
                tileModeY = TileMode.Repeated
            )
        )
    }

    Box(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { offset ->
                tapPoint = offset
                scope.launch {
                    ripple.snapTo(0f)
                    ripple.animateTo(1f, tween(durationMillis = 680, easing = RoadGuardMotion.ExpoOut))
                }
            }
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Recessed smoked glass gradient + fine matte grain
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E0D0C), Color(0xFF141312), Color(0xFF0E0D0C))
                )
            )
            drawRect(brush = grainBrush, alpha = 0.07f)

            // Subtle architectural instrument grid
            val gridStep = 28.dp.toPx()
            var gx = gridStep
            while (gx < size.width) {
                drawLine(
                    color = RoadGuardColors.Alabaster.copy(alpha = 0.032f),
                    start = Offset(gx, 0f),
                    end = Offset(gx, size.height),
                    strokeWidth = 0.6.dp.toPx()
                )
                gx += gridStep
            }
            var gy = gridStep
            while (gy < size.height) {
                drawLine(
                    color = RoadGuardColors.Alabaster.copy(alpha = 0.032f),
                    start = Offset(0f, gy),
                    end = Offset(size.width, gy),
                    strokeWidth = 0.6.dp.toPx()
                )
                gy += gridStep
            }

            // Delicate corner reticle L-brackets framing the recessed viewport
            val retLen = 8.dp.toPx()
            val retInset = 7.dp.toPx()
            val retColor = RoadGuardColors.Stone.copy(alpha = 0.30f)
            val retStroke = 0.9.dp.toPx()
            drawLine(retColor, Offset(retInset, retInset), Offset(retInset + retLen, retInset), retStroke)
            drawLine(retColor, Offset(retInset, retInset), Offset(retInset, retInset + retLen), retStroke)
            drawLine(retColor, Offset(size.width - retInset, retInset), Offset(size.width - retInset - retLen, retInset), retStroke)
            drawLine(retColor, Offset(size.width - retInset, retInset), Offset(size.width - retInset, retInset + retLen), retStroke)
            drawLine(retColor, Offset(retInset, size.height - retInset), Offset(retInset + retLen, size.height - retInset), retStroke)
            drawLine(retColor, Offset(retInset, size.height - retInset), Offset(retInset, size.height - retInset - retLen), retStroke)
            drawLine(retColor, Offset(size.width - retInset, size.height - retInset), Offset(size.width - retInset - retLen, size.height - retInset), retStroke)
            drawLine(retColor, Offset(size.width - retInset, size.height - retInset), Offset(size.width - retInset, size.height - retInset - retLen), retStroke)

            val projected = KeralaMapProjection.projectCameras(
                cameras = cameras,
                canvasWidth = size.width,
                canvasHeight = size.height,
                padding = 14.dp.toPx()
            )

            // Tight razor-crisp backlit radar scanline band across Kerala
            val scanY = scanYFraction * size.height
            val bandHalf = 14.dp.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        RoadGuardColors.Terracotta.copy(alpha = if (isArmed) 0.16f else 0.08f),
                        Color.Transparent
                    ),
                    startY = (scanY - bandHalf).coerceAtLeast(0f),
                    endY = (scanY + bandHalf).coerceAtMost(size.height)
                ),
                topLeft = Offset(0f, (scanY - bandHalf).coerceAtLeast(0f)),
                size = Size(size.width, bandHalf * 2f)
            )
            drawLine(
                color = RoadGuardColors.Terracotta.copy(alpha = if (isArmed) 0.52f else 0.24f),
                start = Offset(0f, scanY),
                end = Offset(size.width, scanY),
                strokeWidth = 0.75.dp.toPx()
            )

            // Plot every real Kerala MVD camera coordinate (razor-crisp phosphor dots)
            for (pt in projected) {
                val distToScan = kotlin.math.abs(pt.y - scanY)
                val lit = (1f - (distToScan / bandHalf)).coerceIn(0f, 1f)
                val dotColor = when {
                    lit > 0.35f -> RoadGuardColors.Terracotta.copy(alpha = 0.52f + lit * 0.46f)
                    pt.isSpeedCamera -> RoadGuardColors.Terracotta.copy(alpha = 0.85f)
                    pt.isAiCamera -> RoadGuardColors.Alabaster.copy(alpha = 0.62f)
                    else -> RoadGuardColors.StoneMuted.copy(alpha = 0.46f)
                }
                val radius = when {
                    lit > 0.35f -> 1.25f + lit * 0.70f
                    pt.isSpeedCamera -> 1.65f
                    else -> 1.15f
                }.dp.toPx()
                if (lit > 0.55f || pt.isSpeedCamera) {
                    drawCircle(
                        color = RoadGuardColors.Terracotta.copy(alpha = if (pt.isSpeedCamera) 0.26f else lit * 0.22f),
                        radius = radius * 2.5f,
                        center = Offset(pt.x, pt.y)
                    )
                }
                drawCircle(
                    color = dotColor,
                    radius = radius,
                    center = Offset(pt.x, pt.y)
                )
            }

            // Subtle inner glass edge shadow framing the map viewport
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.25f))
                ),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(width = 4.dp.toPx())
            )

            // Interactive tap-to-ping ripple
            tapPoint?.let { center ->
                val p = ripple.value
                if (p > 0f && p < 1f) {
                    drawCircle(
                        color = RoadGuardColors.Terracotta.copy(alpha = (1f - p) * 0.65f),
                        radius = p * 54.dp.toPx(),
                        center = center,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
            }
        }
    }
}
