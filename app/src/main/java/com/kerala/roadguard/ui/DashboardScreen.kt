package com.kerala.roadguard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kerala.roadguard.data.local.CameraEntity
import com.kerala.roadguard.data.local.PassLogEntity
import com.kerala.roadguard.radar.RadarUiState
import com.kerala.roadguard.ui.components.InstrumentCard
import com.kerala.roadguard.ui.components.KeralaMapProjection
import com.kerala.roadguard.ui.components.KeralaRadarMapGraphic
import com.kerala.roadguard.ui.components.LiveRadarScope
import com.kerala.roadguard.ui.components.PulsingStatusDot
import com.kerala.roadguard.ui.components.RadarRingVignette
import com.kerala.roadguard.ui.components.SpeedArcGauge
import com.kerala.roadguard.ui.components.SurfaceTextureCache
import com.kerala.roadguard.ui.motion.RoadGuardMotion
import com.kerala.roadguard.ui.motion.RollingHeroCurrencyText
import com.kerala.roadguard.ui.motion.StaggeredEntrance
import com.kerala.roadguard.ui.motion.pressScaleClickable
import com.kerala.roadguard.ui.motion.rememberRollingInt
import com.kerala.roadguard.ui.theme.RoadGuardColors
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

data class DashboardUiState(
    val totalSavedInr: Int = 0,
    val totalCamerasSkipped: Int = 0,
    val todayCamerasSkipped: Int = 0,
    val monthSavedInr: Int = 0,
    val mostPassedCamera: String? = null,
    val recentPasses: List<PassLogEntity> = emptyList(),
    val radarState: RadarUiState = RadarUiState(),
    val cameraDatasetCount: Int = 0,
    val mapCameras: List<CameraEntity> = emptyList(),
    val hasFineLocation: Boolean = false,
    val hasBackgroundLocation: Boolean = false
)

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    revealActive: Boolean,
    snackbarHostState: SnackbarHostState,
    onToggleArmed: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPermissionSheet: () -> Unit,
    onSelectPass: (PassLogEntity) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    // Full-screen terracotta aperture transition wave anchored at the slide knob release point
    var armWaveToken by remember { mutableIntStateOf(0) }
    var armWaveOrigin by remember { mutableStateOf<Offset?>(null) }
    val scopeLockPop = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(revealActive) {
        if (revealActive && listState.firstVisibleItemIndex > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val isProximityHot = state.radarState.isArmed &&
        state.radarState.nearestCameraAhead != null &&
        (state.radarState.distanceMeters ?: Double.MAX_VALUE) <= 450.0

    // Ambient armed edge tint breathing calmly behind the UI while armed
    val ambientWashAlpha by animateFloatAsState(
        targetValue = when {
            isProximityHot -> 0.22f
            state.radarState.isArmed -> 0.13f
            else -> 0.04f
        },
        animationSpec = tween(durationMillis = 560, easing = RoadGuardMotion.ExpoOut),
        label = "ambient_armed_wash"
    )
    val grainBrush = remember {
        androidx.compose.ui.graphics.ShaderBrush(
            androidx.compose.ui.graphics.ImageShader(
                image = SurfaceTextureCache.grainBitmap(),
                tileModeX = androidx.compose.ui.graphics.TileMode.Repeated,
                tileModeY = androidx.compose.ui.graphics.TileMode.Repeated
            )
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = RoadGuardColors.Basalt,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                // Multi-zone backlit chassis studio lighting + fine bead-blasted matte grain (zero gradient banding!)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Cool-warm overhead zenith rim light grazing the top wordmark area
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                RoadGuardColors.Alabaster.copy(alpha = 0.055f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = size.width * 0.85f
                        )
                    )
                    // Deep velvety terracotta backlight radiating behind the radar scope fixture
                    drawRect(
                        brush = Brush.radialGradient(
                            0.0f to RoadGuardColors.Terracotta.copy(alpha = ambientWashAlpha),
                            0.45f to RoadGuardColors.Terracotta.copy(alpha = ambientWashAlpha * 0.36f),
                            1.0f to Color.Transparent,
                            center = Offset(size.width * 0.5f, size.height * 0.20f),
                            radius = size.height * 0.56f
                        )
                    )
                    // Soft subtle lower warmth grounding the bottom feed & Kerala map
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                RoadGuardColors.Terracotta.copy(alpha = ambientWashAlpha * 0.20f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.78f, size.height * 0.78f),
                            radius = size.width * 0.72f
                        )
                    )
                    // Fine matte anodized micro-grain texture binding light and dark surfaces physically together
                    drawRect(brush = grainBrush, alpha = 0.055f)
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 6.dp,
                        bottom = innerPadding.calculateBottomPadding() + 34.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Minimal instrument header directly on basalt canvas
                    item(key = "header") {
                        StaggeredEntrance(visible = revealActive, delayMillis = 0, offsetYPx = 20f) {
                            DashboardHeader(
                                isArmed = state.radarState.isArmed,
                                onOpenSettings = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenSettings()
                                }
                            )
                        }
                    }

                    // 2. Non-nagging permission nudge only when fine or background location isn't ready
                    if (!state.hasFineLocation || !state.hasBackgroundLocation) {
                        item(key = "permission_banner") {
                            StaggeredEntrance(visible = revealActive, delayMillis = 50, offsetYPx = 22f) {
                                PermissionStatusBanner(
                                    hasFineLocation = state.hasFineLocation,
                                    onClick = onOpenPermissionSheet
                                )
                            }
                        }
                    }

                    // 3. Centerpiece Live Radar Instrument Stage + Hero ₹ Saved Readout (milestone removed for calm focus)
                    item(key = "hero_stage") {
                        StaggeredEntrance(visible = revealActive, delayMillis = 80, offsetYPx = 40f) {
                            HeroRadarInstrumentStage(
                                totalSavedInr = state.totalSavedInr,
                                totalCamerasSkipped = state.totalCamerasSkipped,
                                radarState = state.radarState,
                                isProximityHot = isProximityHot,
                                revealActive = revealActive,
                                scopeScale = scopeLockPop.value,
                                onCountComplete = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            )
                        }
                    }

                    // 4. Physical Slide-to-Arm / Slide-to-Standby Console
                    item(key = "arm_console") {
                        StaggeredEntrance(visible = revealActive, delayMillis = 135, offsetYPx = 28f) {
                            SlideToArmConsole(
                                isArmed = state.radarState.isArmed,
                                isProximityHot = isProximityHot,
                                onArmTriggered = { originInRoot ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    armWaveOrigin = originInRoot
                                    armWaveToken++
                                    scope.launch {
                                        scopeLockPop.snapTo(1.045f)
                                        scopeLockPop.animateTo(1f, RoadGuardMotion.BouncePillSpring)
                                    }
                                    onToggleArmed()
                                },
                                onDisarmTriggered = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleArmed()
                                }
                            )
                        }
                    }

                    // 5. Dual-Gauge Live Telemetry Deck (smoothly morphs open when Armed)
                    item(key = "telemetry") {
                        AnimatedVisibility(
                            visible = state.radarState.isArmed,
                            enter = fadeIn(tween(300, easing = RoadGuardMotion.ExpoOut)) +
                                expandVertically(tween(360, easing = RoadGuardMotion.ExpoOut)),
                            exit = fadeOut(tween(180)) + shrinkVertically(tween(240))
                        ) {
                            LiveTelemetryDeck(
                                radarState = state.radarState,
                                isProximityHot = isProximityHot,
                                onToggleMute = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleMute()
                                }
                            )
                        }
                    }

                    // 6. Unified Hairline Instrument Metric Strip (TODAY | THIS MONTH | HOTSPOT)
                    item(key = "metrics_strip") {
                        StaggeredEntrance(visible = revealActive, delayMillis = 190, offsetYPx = 30f) {
                            UnifiedMetricsStrip(
                                todayCamerasSkipped = state.todayCamerasSkipped,
                                monthSavedInr = state.monthSavedInr,
                                mostPassedCamera = state.mostPassedCamera,
                                revealActive = revealActive
                            )
                        }
                    }

                    // 7. Interactive 100% Offline Kerala Camera Corridor Radar Map (all real 695 coordinates!)
                    if (state.mapCameras.isNotEmpty()) {
                        item(key = "kerala_map") {
                            StaggeredEntrance(visible = revealActive, delayMillis = 240, offsetYPx = 34f) {
                                KeralaCorridorCard(
                                    cameras = state.mapCameras,
                                    isArmed = state.radarState.isArmed,
                                    indexedCount = state.cameraDatasetCount
                                )
                            }
                        }
                    }

                    // 8. Recent Passes Section Header
                    item(key = "recent_header") {
                        StaggeredEntrance(visible = revealActive, delayMillis = 280, offsetYPx = 20f) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 2.dp, end = 2.dp, top = 8.dp, bottom = 0.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PASS LOG",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 1.8.sp
                                    ),
                                    color = RoadGuardColors.Stone
                                )
                                if (state.recentPasses.isNotEmpty()) {
                                    Text(
                                        text = "Tap row to flag",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = RoadGuardColors.StoneMuted
                                    )
                                }
                            }
                        }
                    }

                    // 9. Vertical Radar Timeline of Recent Passes (or calm instrument empty state)
                    if (state.recentPasses.isEmpty()) {
                        item(key = "empty_passes") {
                            StaggeredEntrance(visible = revealActive, delayMillis = 320, offsetYPx = 28f) {
                                EmptyPassesCard(isArmed = state.radarState.isArmed)
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = state.recentPasses,
                            key = { _, pass -> pass.id }
                        ) { index, pass ->
                            val isFirst = index == 0
                            val isLast = index == state.recentPasses.lastIndex
                            StaggeredEntrance(
                                visible = revealActive,
                                delayMillis = (310 + index * 40).coerceAtMost(540),
                                offsetYPx = 22f,
                                modifier = Modifier.animateItem()
                            ) {
                                PassTimelineRow(
                                    pass = pass,
                                    isFirst = isFirst,
                                    isLast = isLast,
                                    onClick = { onSelectPass(pass) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Signature full-screen terracotta radial aperture wave triggered right when Slide-to-Arm completes
        ArmedApertureWaveOverlay(
            triggerToken = armWaveToken,
            originInRoot = armWaveOrigin,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun DashboardHeader(
    isArmed: Boolean,
    onOpenSettings: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "ROADGUARD",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 13.sp,
                        letterSpacing = 2.6.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = RoadGuardColors.Alabaster
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = RoadGuardColors.SmokedElevated,
                    border = BorderStroke(0.8.dp, RoadGuardColors.HairlineStrong)
                ) {
                    Text(
                        text = "KL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            letterSpacing = 1.0.sp
                        ),
                        color = RoadGuardColors.Terracotta,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isArmed) RoadGuardColors.TerracottaTint else Color.Transparent,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isArmed) {
                            RoadGuardColors.Terracotta.copy(alpha = 0.45f)
                        } else {
                            RoadGuardColors.HairlineStrong
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PulsingStatusDot(isActive = isArmed, size = 6.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        AnimatedContent(
                            targetState = if (isArmed) "ARMED" else "STANDBY",
                            transitionSpec = {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                            },
                            label = "header_status_label"
                        ) { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 1.4.sp
                                ),
                                color = if (isArmed) RoadGuardColors.Terracotta else RoadGuardColors.Stone
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(2.dp))
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Radar settings",
                        tint = RoadGuardColors.Stone,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = RoadGuardColors.Divider)
    }
}

@Composable
private fun PermissionStatusBanner(
    hasFineLocation: Boolean,
    onClick: () -> Unit
) {
    InstrumentCard(
        cornerRadius = 14.dp,
        containerColor = if (!hasFineLocation) RoadGuardColors.TerracottaTint else RoadGuardColors.Smoked,
        borderColor = if (!hasFineLocation) {
            RoadGuardColors.Terracotta.copy(alpha = 0.40f)
        } else {
            RoadGuardColors.Hairline
        },
        modifier = Modifier
            .fillMaxWidth()
            .pressScaleClickable(pressedScale = 0.98f, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.MyLocation,
                contentDescription = null,
                tint = if (!hasFineLocation) RoadGuardColors.Terracotta else RoadGuardColors.Stone,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (!hasFineLocation) {
                    "Enable precise location to arm camera radar"
                } else {
                    "Allow all the time for background alerts"
                },
                style = MaterialTheme.typography.bodySmall,
                color = RoadGuardColors.Alabaster,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = RoadGuardColors.StoneMuted,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * Restrained, cinematic radial terracotta aperture wave originating from the exact
 * release coordinate of the Slide-to-Arm detent knob. Renders purely on GPU Canvas
 * with zero pointer interception.
 */
@Composable
private fun ArmedApertureWaveOverlay(
    triggerToken: Int,
    originInRoot: Offset?,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(triggerToken) {
        if (triggerToken <= 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1100, easing = RoadGuardMotion.ExpoOut)
        )
    }

    val p = progress.value
    if (triggerToken <= 0 || p >= 0.999f) return

    Canvas(modifier = modifier) {
        val origin = originInRoot ?: Offset(size.width * 0.85f, size.height * 0.50f)
        val maxDiag = maxOf(
            hypot(origin.x, origin.y),
            hypot(size.width - origin.x, origin.y),
            hypot(origin.x, size.height - origin.y),
            hypot(size.width - origin.x, size.height - origin.y)
        ) * 1.18f

        // Smooth envelope: quick graceful rise, calm prolonged exhale
        val washOpacity = when {
            p < 0.28f -> (p / 0.28f) * 0.34f
            else -> ((1f - p) / 0.72f) * 0.34f
        }.coerceIn(0f, 0.34f)

        val mainRadius = (0.04f + p * 1.0f) * maxDiag

        // 1. Atmospheric translucent terracotta aperture wash (never obscures UI readability)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to RoadGuardColors.Terracotta.copy(alpha = washOpacity * 0.14f),
                0.62f to RoadGuardColors.Terracotta.copy(alpha = washOpacity * 0.42f),
                0.88f to RoadGuardColors.Terracotta.copy(alpha = washOpacity * 0.95f),
                0.96f to RoadGuardColors.Terracotta.copy(alpha = washOpacity * 0.30f),
                1.0f to Color.Transparent,
                center = origin,
                radius = mainRadius.coerceAtLeast(1f)
            ),
            radius = mainRadius,
            center = origin
        )

        // 2. Razor-thin precision leading shockwave ring
        val ringAlpha = ((1f - p) * 0.82f).coerceIn(0f, 0.82f)
        drawCircle(
            color = Color(0xFFF09A7A).copy(alpha = ringAlpha),
            radius = mainRadius * 0.88f,
            center = origin,
            style = Stroke(width = (2.2f * (1f - p * 0.65f)).dp.toPx())
        )

        // 3. Soft trailing echo ring for dimensional depth
        if (p > 0.08f) {
            val echoP = ((p - 0.08f) / 0.92f).coerceIn(0f, 1f)
            drawCircle(
                color = RoadGuardColors.Terracotta.copy(alpha = (1f - echoP) * 0.36f),
                radius = echoP * maxDiag * 0.78f,
                center = origin,
                style = Stroke(width = 1.0.dp.toPx())
            )
        }
    }
}

@Composable
private fun HeroRadarInstrumentStage(
    totalSavedInr: Int,
    totalCamerasSkipped: Int,
    radarState: RadarUiState,
    isProximityHot: Boolean,
    revealActive: Boolean,
    scopeScale: Float,
    onCountComplete: () -> Unit
) {
    val skippedPillScale by animateFloatAsState(
        targetValue = if (revealActive) 1f else 0.86f,
        animationSpec = RoadGuardMotion.BouncePillSpring,
        label = "skipped_pill_scale"
    )
    val rolledSkipped = rememberRollingInt(
        target = totalCamerasSkipped,
        active = revealActive,
        durationMillis = 760,
        delayMillis = 120
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Centerpiece Precision Live Radar Dial directly on the dark canvas
        Box(
            modifier = Modifier
                .size(214.dp)
                .graphicsLayer {
                    scaleX = scopeScale
                    scaleY = scopeScale
                },
            contentAlignment = Alignment.Center
        ) {
            LiveRadarScope(
                isArmed = radarState.isArmed,
                isProximityHot = isProximityHot,
                distanceMeters = radarState.distanceMeters,
                modifier = Modifier.fillMaxSize()
            )
            // Compact center telemetry pill floating inside the instrument scope when a camera locks on
            if (isProximityHot && radarState.distanceMeters != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = RoadGuardColors.Basalt.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, RoadGuardColors.Terracotta.copy(alpha = 0.6f)),
                    modifier = Modifier.offset(y = 38.dp)
                ) {
                    Text(
                        text = DashboardFormatter.formatDistanceMeters(radarState.distanceMeters),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.0.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = RoadGuardColors.Terracotta,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = when {
                isProximityHot -> "CAMERA LOCKED IN CONE"
                radarState.isArmed -> "TOTAL SAVED · ACTIVE"
                else -> "TOTAL SAVED"
            },
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 1.8.sp
            ),
            color = if (isProximityHot) RoadGuardColors.Terracotta else RoadGuardColors.StoneMuted
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Architectural oversized rolling ₹ counter
        RollingHeroCurrencyText(
            targetInr = totalSavedInr,
            revealActive = revealActive,
            onCountComplete = onCountComplete
        )

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(50),
            color = RoadGuardColors.Smoked,
            border = BorderStroke(1.dp, RoadGuardColors.HairlineStrong),
            modifier = Modifier.graphicsLayer {
                scaleX = skippedPillScale
                scaleY = skippedPillScale
            }
        ) {
            Text(
                text = "$rolledSkipped ${if (totalCamerasSkipped == 1) "CAMERA" else "CAMERAS"} SKIPPED",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = RoadGuardColors.Alabaster,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
    }
}

/**
 * Physical mechanical Slide-to-Arm / Slide-to-Standby console with real-time progress tint,
 * directional guide chevrons, velocity-aware spring snap-back, haptic detent ticks,
 * and exact release-coordinate handoff to [ArmedApertureWaveOverlay].
 */
@Composable
private fun SlideToArmConsole(
    isArmed: Boolean,
    isProximityHot: Boolean,
    onArmTriggered: (Offset) -> Unit,
    onDisarmTriggered: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val knobSize = 48.dp
    val pad = 5.dp
    val trackHeight = knobSize + pad * 2

    val dragFraction = remember { Animatable(if (isArmed) 1f else 0f) }
    var isDragging by remember { mutableStateOf(false) }
    var crossedDetent by remember { mutableStateOf(false) }
    var trackOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var travelPx by remember { mutableFloatStateOf(1f) }

    // Keep knob synced whenever external state changes (e.g., Android Auto / notification disarm)
    LaunchedEffect(isArmed) {
        if (!isDragging) {
            dragFraction.animateTo(
                targetValue = if (isArmed) 1f else 0f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val frac = dragFraction.value.coerceIn(0f, 1f)
    val knobScale by animateFloatAsState(
        targetValue = if (isDragging) 1.07f else 1f,
        animationSpec = RoadGuardMotion.TactileSpring,
        label = "slide_knob_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isProximityHot -> RoadGuardColors.Terracotta
            frac > 0.55f || isArmed -> RoadGuardColors.Terracotta.copy(alpha = 0.45f + frac * 0.35f)
            else -> RoadGuardColors.HairlineStrong
        },
        animationSpec = tween(180),
        label = "slide_track_border"
    )
    val knobColor = androidx.compose.ui.graphics.lerp(
        RoadGuardColors.SmokedElevated,
        RoadGuardColors.Terracotta,
        frac
    )

    // Subtle sheen traveling across armed rail
    val shimmer = rememberInfiniteTransition(label = "arm_console_sheen")
    val sheenOffset by shimmer.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen_x"
    )

    // Subtle animated directional chevron shimmer while Standby inviting the slide gesture
    val hintShift by shimmer.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chevron_hint"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                trackOriginInRoot = coords.positionInRoot()
            }
            .semantics {
                role = Role.Switch
                contentDescription = if (isArmed) "Slide left to set radar to standby" else "Slide right to arm radar"
                onClick {
                    if (isArmed) {
                        onDisarmTriggered()
                    } else {
                        val knobCenter = Offset(
                            x = trackOriginInRoot.x + with(density) { (pad + knobSize / 2).toPx() } + travelPx,
                            y = trackOriginInRoot.y + with(density) { (trackHeight / 2).toPx() }
                        )
                        onArmTriggered(knobCenter)
                    }
                    true
                }
            }
    ) {
        val computedTravelPx = with(density) { (maxWidth - knobSize - pad * 2).coerceAtLeast(1.dp).toPx() }
        travelPx = computedTravelPx
        val knobCenterYOffsetPx = with(density) { (trackHeight / 2).toPx() }
        val knobStartCenterXOffsetPx = with(density) { (pad + knobSize / 2).toPx() }

        Surface(
            shape = RoundedCornerShape(50),
            color = RoadGuardColors.RecessedWell,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(RoundedCornerShape(50))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0E0D0D), // carved inner top shadow
                                Color(0xFF171615), // mid machined trough
                                Color(0xFF1F1D1C)  // soft bottom catch-light
                            )
                        )
                    )
                    .pointerInput(isArmed, computedTravelPx) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDragging = true
                                crossedDetent = false
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val deltaFrac = dragAmount / computedTravelPx
                                val next = (dragFraction.value + deltaFrac).coerceIn(0f, 1f)
                                if (!isArmed && next >= 0.72f && !crossedDetent) {
                                    crossedDetent = true
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (isArmed && next <= 0.28f && !crossedDetent) {
                                    crossedDetent = true
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if ((!isArmed && next < 0.65f) || (isArmed && next > 0.35f)) {
                                    crossedDetent = false
                                }
                                scope.launch { dragFraction.snapTo(next) }
                            },
                            onDragCancel = {
                                isDragging = false
                                scope.launch {
                                    dragFraction.animateTo(
                                        if (isArmed) 1f else 0f,
                                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            },
                            onDragEnd = {
                                isDragging = false
                                val endFrac = dragFraction.value
                                if (!isArmed && endFrac >= 0.72f) {
                                    scope.launch {
                                        dragFraction.animateTo(1f, tween(110, easing = RoadGuardMotion.ExpoOut))
                                    }
                                    val knobCenter = Offset(
                                        x = trackOriginInRoot.x + knobStartCenterXOffsetPx + computedTravelPx,
                                        y = trackOriginInRoot.y + knobCenterYOffsetPx
                                    )
                                    onArmTriggered(knobCenter)
                                } else if (isArmed && endFrac <= 0.28f) {
                                    scope.launch {
                                        dragFraction.animateTo(0f, tween(160, easing = RoadGuardMotion.ExpoOut))
                                    }
                                    onDisarmTriggered()
                                } else {
                                    scope.launch {
                                        dragFraction.animateTo(
                                            if (isArmed) 1f else 0f,
                                            spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMediumLow)
                                        )
                                    }
                                }
                            }
                        )
                    }
            ) {
                // Subtle brushed horizontal rail micro-grooves inside machined trough
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val grooveAlpha = 0.032f
                    val cy = size.height / 2f
                    for (offsetDp in floatArrayOf(-12f, -6f, 0f, 6f, 12f)) {
                        val y = cy + offsetDp.dp.toPx()
                        drawLine(
                            color = RoadGuardColors.Alabaster.copy(alpha = grooveAlpha),
                            start = Offset(24.dp.toPx(), y),
                            end = Offset(size.width - 24.dp.toPx(), y),
                            strokeWidth = 0.6.dp.toPx()
                        )
                    }
                    // Warm backlit glow spilling directly onto the rail beneath the knob as it slides
                    val knobCenterX = (pad + knobSize / 2).toPx() + frac * computedTravelPx
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                RoadGuardColors.Terracotta.copy(alpha = 0.14f + frac * 0.34f),
                                Color.Transparent
                            ),
                            center = Offset(knobCenterX, cy),
                            radius = 52.dp.toPx()
                        ),
                        radius = 52.dp.toPx(),
                        center = Offset(knobCenterX, cy)
                    )
                }

                // Live terracotta progress wash filling smoothly behind the dragged knob
                if (frac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (isArmed && !isDragging) 1f else (0.12f + frac * 0.88f).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        RoadGuardColors.Terracotta.copy(alpha = 0.06f + frac * 0.14f),
                                        RoadGuardColors.Terracotta.copy(alpha = 0.14f + frac * 0.20f)
                                    )
                                )
                            )
                    )
                }

                // Ambient light sheen when resting Armed
                if (isArmed && !isDragging) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        RoadGuardColors.Terracotta.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    start = Offset(sheenOffset * 900f - 220f, 0f),
                                    end = Offset(sheenOffset * 900f, 120f)
                                )
                            )
                    )
                }

                // Centered state label with generous clearance away from knob on both ends
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 60.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val labelAlpha = when {
                        !isArmed -> (1f - frac * 1.15f).coerceIn(0f, 1f)
                        else -> (frac * 1.15f - 0.15f).coerceIn(0f, 1f)
                    }
                    if (!isArmed) {
                        Text(
                            text = "SLIDE TO ARM RADAR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = RoadGuardColors.Stone.copy(alpha = labelAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        // Subtle pulsing directional chevrons guiding thumb right
                        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                            for (i in 0..1) {
                                val phase = ((hintShift * 2f) - i * 0.45f).coerceIn(0f, 1f)
                                val chevronAlpha = (0.22f + (1f - kotlin.math.abs(phase * 2f - 1f)) * 0.55f) * labelAlpha
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = RoadGuardColors.Terracotta.copy(alpha = chevronAlpha),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "‹  SLIDE TO STANDBY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = RoadGuardColors.Alabaster.copy(alpha = labelAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Machined knurled detent knob with radial metallic cap gradient & top specular bevel
                Box(
                    modifier = Modifier
                        .padding(pad)
                        .offset { IntOffset((frac * computedTravelPx).roundToInt(), 0) }
                        .size(knobSize)
                        .graphicsLayer {
                            scaleX = knobScale
                            scaleY = knobScale
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    androidx.compose.ui.graphics.lerp(Color(0xFF423F3C), Color(0xFFE98868), frac),
                                    knobColor,
                                    androidx.compose.ui.graphics.lerp(Color(0xFF191817), Color(0xFF9F4229), frac)
                                ),
                                center = Offset(30f, 24f),
                                radius = 92f
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f - 0.8.dp.toPx()
                        // Subtle micro-knurled rim ticks evoking physical rotary/slide hardware
                        for (deg in 0 until 360 step 15) {
                            val rad = Math.toRadians(deg.toDouble())
                            drawLine(
                                color = RoadGuardColors.Alabaster.copy(alpha = 0.13f),
                                start = Offset(c.x + (kotlin.math.cos(rad) * (r - 2.6.dp.toPx())).toFloat(), c.y + (kotlin.math.sin(rad) * (r - 2.6.dp.toPx())).toFloat()),
                                end = Offset(c.x + (kotlin.math.cos(rad) * (r - 0.6.dp.toPx())).toFloat(), c.y + (kotlin.math.sin(rad) * (r - 0.6.dp.toPx())).toFloat()),
                                strokeWidth = 0.7.dp.toPx()
                            )
                        }
                        // Overhead chamfered specular rim highlight
                        drawCircle(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    RoadGuardColors.Alabaster.copy(alpha = if (frac > 0.5f) 0.48f else 0.28f),
                                    RoadGuardColors.Stone.copy(alpha = 0.08f),
                                    Color.Black.copy(alpha = 0.45f)
                                )
                            ),
                            radius = r,
                            center = c,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }
                    Icon(
                        imageVector = if (isArmed || frac >= 0.72f) Icons.Rounded.Radar else Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = RoadGuardColors.Alabaster,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveTelemetryDeck(
    radarState: RadarUiState,
    isProximityHot: Boolean,
    onToggleMute: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isProximityHot) {
            RoadGuardColors.Terracotta.copy(alpha = 0.65f)
        } else {
            RoadGuardColors.HairlineStrong
        },
        animationSpec = tween(260),
        label = "deck_border"
    )
    val approachFraction = remember(radarState.distanceMeters, radarState.nearestCameraAhead) {
        val d = radarState.distanceMeters
        if (radarState.nearestCameraAhead == null || d == null || !d.isFinite()) {
            0f
        } else {
            (1.0 - (d / 1000.0)).toFloat().coerceIn(0f, 1f)
        }
    }
    val animatedApproach by animateFloatAsState(
        targetValue = approachFraction,
        animationSpec = RoadGuardMotion.TactileSpring,
        label = "approach_bar"
    )

    InstrumentCard(
        cornerRadius = 20.dp,
        borderColor = borderColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Precision 240° speedometer arc with outer instrument ticks
            Box(
                modifier = Modifier.size(66.dp),
                contentAlignment = Alignment.Center
            ) {
                SpeedArcGauge(
                    speedKmh = radarState.currentSpeedKmh,
                    modifier = Modifier.fillMaxSize()
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = radarState.currentSpeedKmh.toInt().toString(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = RoadGuardColors.Alabaster
                    )
                    Text(
                        text = "KM/H",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 7.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = RoadGuardColors.StoneMuted
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isProximityHot) "LOCKED AHEAD" else "FORWARD CONE · ±25°",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 1.3.sp
                    ),
                    color = if (isProximityHot) RoadGuardColors.Terracotta else RoadGuardColors.StoneMuted
                )
                Spacer(modifier = Modifier.height(3.dp))
                val nearest = radarState.nearestCameraAhead
                Text(
                    text = nearest?.name ?: "Clear ahead",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (nearest != null) RoadGuardColors.Alabaster else RoadGuardColors.Stone,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (nearest != null) {
                        "${DashboardFormatter.formatDistanceMeters(radarState.distanceMeters)} · ${nearest.district}"
                    } else {
                        "Scanning offline camera database"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (nearest != null) RoadGuardColors.Terracotta else RoadGuardColors.StoneMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (nearest != null) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(RoadGuardColors.RecessedWell)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedApproach)
                                .fillMaxHeight()
                                .background(RoadGuardColors.Terracotta)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Surface(
                shape = CircleShape,
                color = if (radarState.isMuted) RoadGuardColors.TerracottaTint else RoadGuardColors.RecessedWell,
                border = BorderStroke(
                    1.dp,
                    if (radarState.isMuted) {
                        RoadGuardColors.Terracotta.copy(alpha = 0.45f)
                    } else {
                        RoadGuardColors.Hairline
                    }
                ),
                modifier = Modifier
                    .size(44.dp)
                    .pressScaleClickable(pressedScale = 0.88f, onClick = onToggleMute)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (radarState.isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = if (radarState.isMuted) "Unmute voice alerts" else "Mute voice alerts",
                        tint = if (radarState.isMuted) RoadGuardColors.Terracotta else RoadGuardColors.Alabaster,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun UnifiedMetricsStrip(
    todayCamerasSkipped: Int,
    monthSavedInr: Int,
    mostPassedCamera: String?,
    revealActive: Boolean
) {
    val rolledToday = rememberRollingInt(
        target = todayCamerasSkipped,
        active = revealActive,
        durationMillis = 700,
        delayMillis = 190
    )
    val rolledMonth = rememberRollingInt(
        target = monthSavedInr,
        active = revealActive,
        durationMillis = 900,
        delayMillis = 220
    )

    InstrumentCard(
        cornerRadius = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(0.85f)) {
                    Text(
                        text = "TODAY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            letterSpacing = 1.4.sp
                        ),
                        color = RoadGuardColors.StoneMuted
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = RoadGuardColors.Alabaster,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                )
                            ) {
                                append(rolledToday.toString())
                            }
                            withStyle(
                                SpanStyle(
                                    color = RoadGuardColors.StoneMuted,
                                    fontSize = 11.sp
                                )
                            ) {
                                append(" skipped")
                            }
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .width(0.6.dp)
                        .height(38.dp)
                        .background(RoadGuardColors.Divider)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "THIS MONTH",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            letterSpacing = 1.4.sp
                        ),
                        color = RoadGuardColors.StoneMuted
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = RoadGuardColors.Stone,
                                    fontSize = 15.sp
                                )
                            ) {
                                append("₹ ")
                            }
                            withStyle(
                                SpanStyle(
                                    color = RoadGuardColors.Alabaster,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                )
                            ) {
                                append(DashboardFormatter.formatInrNumber(rolledMonth))
                            }
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                thickness = 0.5.dp,
                color = RoadGuardColors.Divider
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "HOTSPOT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 1.4.sp
                    ),
                    color = RoadGuardColors.StoneMuted
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = mostPassedCamera ?: "No frequent camera yet",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (mostPassedCamera != null) FontWeight.Medium else FontWeight.Normal
                    ),
                    color = if (mostPassedCamera != null) RoadGuardColors.Alabaster else RoadGuardColors.StoneMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@Composable
private fun KeralaCorridorCard(
    cameras: List<CameraEntity>,
    isArmed: Boolean,
    indexedCount: Int
) {
    val breakdown = remember(cameras) { KeralaMapProjection.summarizeTypes(cameras) }
    InstrumentCard(
        cornerRadius = 20.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "KERALA GRID · OFFLINE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 1.5.sp
                    ),
                    color = RoadGuardColors.Terracotta
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${if (indexedCount > 0) indexedCount else breakdown.total}",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 38.sp,
                        lineHeight = 40.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = RoadGuardColors.Alabaster
                )
                Text(
                    text = "Active MVD cameras",
                    style = MaterialTheme.typography.bodySmall,
                    color = RoadGuardColors.Stone
                )
                Spacer(modifier = Modifier.height(12.dp))
                MapLegendRow("AI", breakdown.aiCount, RoadGuardColors.Alabaster.copy(alpha = 0.72f))
                Spacer(modifier = Modifier.height(4.dp))
                MapLegendRow("SPEED", breakdown.speedCount, RoadGuardColors.Terracotta)
                Spacer(modifier = Modifier.height(4.dp))
                MapLegendRow("LEGACY", breakdown.otherCount, RoadGuardColors.StoneMuted)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Tap map to ping",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = RoadGuardColors.StoneMuted
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Real 695 Kerala camera plot with gliding scanline & tap ripple
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = RoadGuardColors.Basalt,
                border = BorderStroke(0.8.dp, RoadGuardColors.Hairline),
                modifier = Modifier
                    .width(126.dp)
                    .height(190.dp)
            ) {
                KeralaRadarMapGraphic(
                    cameras = cameras,
                    isArmed = isArmed,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun MapLegendRow(
    label: String,
    count: Int,
    dotColor: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = "$label",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                letterSpacing = 1.0.sp
            ),
            color = RoadGuardColors.StoneMuted,
            modifier = Modifier.width(48.dp)
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = RoadGuardColors.Alabaster
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PassTimelineRow(
    pass: PassLogEntity,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = RoadGuardMotion.TactileSpring,
        label = "timeline_row_scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
            )
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Vertical radar timeline spine
        Box(
            modifier = Modifier
                .width(20.dp)
                .height(64.dp),
            contentAlignment = Alignment.Center
        ) {
            if (!isFirst) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .width(1.dp)
                        .height(28.dp)
                        .background(RoadGuardColors.HairlineStrong)
                )
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(1.dp)
                        .height(28.dp)
                        .background(RoadGuardColors.HairlineStrong)
                )
            }
            Box(
                modifier = Modifier
                    .size(if (isFirst) 9.dp else 7.dp)
                    .clip(CircleShape)
                    .background(if (isFirst) RoadGuardColors.Terracotta else RoadGuardColors.StoneMuted)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = RoadGuardColors.Smoked,
            border = BorderStroke(
                0.8.dp,
                if (isFirst) RoadGuardColors.Terracotta.copy(alpha = 0.25f) else RoadGuardColors.Hairline
            ),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pass.cameraName,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                        color = RoadGuardColors.Alabaster,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${DashboardFormatter.formatPassTimestamp(pass.passedAtEpochMs)} · ${
                            DashboardFormatter.formatSpeedKmh(pass.passSpeedKmh)
                        }",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                            fontSize = 11.sp
                        ),
                        color = RoadGuardColors.StoneMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = RoadGuardColors.TerracottaTint
                ) {
                    Text(
                        text = "+₹${DashboardFormatter.formatInrNumber(pass.savedInr)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                            fontSize = 10.sp,
                            letterSpacing = 0.4.sp
                        ),
                        color = RoadGuardColors.Terracotta,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPassesCard(isArmed: Boolean) {
    InstrumentCard(
        cornerRadius = 20.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RadarRingVignette(
                isArmed = isArmed,
                modifier = Modifier.size(104.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "NO PASSES LOGGED YET",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 1.6.sp
                ),
                color = RoadGuardColors.Alabaster
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Arm radar before your drive. Each cleared Kerala camera adds +₹1,000 here automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = RoadGuardColors.StoneMuted,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
        }
    }
}
