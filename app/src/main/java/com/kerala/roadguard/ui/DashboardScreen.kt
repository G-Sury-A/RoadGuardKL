package com.kerala.roadguard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import com.kerala.roadguard.data.local.PassLogEntity
import com.kerala.roadguard.radar.RadarUiState
import com.kerala.roadguard.ui.components.InstrumentCard
import com.kerala.roadguard.ui.components.PulsingStatusDot
import com.kerala.roadguard.ui.components.RadarRingVignette
import com.kerala.roadguard.ui.components.SpeedArcGauge
import com.kerala.roadguard.ui.motion.RoadGuardMotion
import com.kerala.roadguard.ui.motion.RollingHeroCurrencyText
import com.kerala.roadguard.ui.motion.SavingsMilestoneBar
import com.kerala.roadguard.ui.motion.StaggeredEntrance
import com.kerala.roadguard.ui.motion.pressScaleClickable
import com.kerala.roadguard.ui.motion.rememberRollingInt
import com.kerala.roadguard.ui.theme.RoadGuardColors

data class DashboardUiState(
    val totalSavedInr: Int = 0,
    val totalCamerasSkipped: Int = 0,
    val todayCamerasSkipped: Int = 0,
    val monthSavedInr: Int = 0,
    val mostPassedCamera: String? = null,
    val recentPasses: List<PassLogEntity> = emptyList(),
    val radarState: RadarUiState = RadarUiState(),
    val cameraDatasetCount: Int = 0,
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

    // Smoothly focus/settle the Hero Savings Card when transitioning from the launch overlay
    LaunchedEffect(revealActive) {
        if (revealActive && listState.firstVisibleItemIndex > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val isProximityHot = state.radarState.isArmed &&
        state.radarState.nearestCameraAhead != null &&
        (state.radarState.distanceMeters ?: Double.MAX_VALUE) <= 400.0

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = RoadGuardColors.Basalt,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Minimal instrument top bar
            item(key = "header") {
                StaggeredEntrance(visible = revealActive, delayMillis = 0, offsetYPx = 24f) {
                    DashboardHeader(
                        isArmed = state.radarState.isArmed,
                        onOpenSettings = onOpenSettings
                    )
                }
            }

            // 2. Non-nagging permission nudge only when fine or background location isn't ready
            if (!state.hasFineLocation || !state.hasBackgroundLocation) {
                item(key = "permission_banner") {
                    StaggeredEntrance(visible = revealActive, delayMillis = 55, offsetYPx = 28f) {
                        PermissionStatusBanner(
                            hasFineLocation = state.hasFineLocation,
                            onClick = onOpenPermissionSheet
                        )
                    }
                }
            }

            // 3. Hero Savings Card with rolling ₹ money counter, milestone bar & tactile Arm/Standby control
            item(key = "hero") {
                StaggeredEntrance(visible = revealActive, delayMillis = 90, offsetYPx = 46f) {
                    HeroSavingsCard(
                        totalSavedInr = state.totalSavedInr,
                        totalCamerasSkipped = state.totalCamerasSkipped,
                        isArmed = state.radarState.isArmed,
                        isProximityHot = isProximityHot,
                        cameraDatasetCount = state.cameraDatasetCount,
                        revealActive = revealActive,
                        onCountComplete = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onToggleArmed = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleArmed()
                        }
                    )
                }
            }

            // 4. Live Telemetry Strip (animated in when Armed)
            item(key = "telemetry") {
                AnimatedVisibility(
                    visible = state.radarState.isArmed,
                    enter = fadeIn(tween(260, easing = RoadGuardMotion.ExpoOut)) +
                        expandVertically(tween(300, easing = RoadGuardMotion.ExpoOut)),
                    exit = fadeOut(tween(180)) + shrinkVertically(tween(220))
                ) {
                    LiveTelemetryStrip(
                        radarState = state.radarState,
                        isProximityHot = isProximityHot,
                        onToggleMute = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleMute()
                        }
                    )
                }
            }

            // 5. Stats Bento Grid with rolling counters
            item(key = "bento") {
                StaggeredEntrance(visible = revealActive, delayMillis = 175, offsetYPx = 40f) {
                    StatsBentoGrid(
                        todayCamerasSkipped = state.todayCamerasSkipped,
                        monthSavedInr = state.monthSavedInr,
                        mostPassedCamera = state.mostPassedCamera,
                        revealActive = revealActive
                    )
                }
            }

            // 6. Recent Passes Header
            item(key = "recent_header") {
                StaggeredEntrance(visible = revealActive, delayMillis = 250, offsetYPx = 24f) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RECENT PASSES",
                            style = MaterialTheme.typography.labelSmall,
                            color = RoadGuardColors.Stone
                        )
                        if (state.recentPasses.isNotEmpty()) {
                            Text(
                                text = "Tap row to flag",
                                style = MaterialTheme.typography.bodySmall,
                                color = RoadGuardColors.StoneMuted
                            )
                        }
                    }
                }
            }

            // 7. Recent Passes List or Calm Empty State
            if (state.recentPasses.isEmpty()) {
                item(key = "empty_passes") {
                    StaggeredEntrance(visible = revealActive, delayMillis = 300, offsetYPx = 32f) {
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
                    val shape = RoundedCornerShape(
                        topStart = if (isFirst) 20.dp else 0.dp,
                        topEnd = if (isFirst) 20.dp else 0.dp,
                        bottomStart = if (isLast) 20.dp else 0.dp,
                        bottomEnd = if (isLast) 20.dp else 0.dp
                    )
                    StaggeredEntrance(
                        visible = revealActive,
                        delayMillis = (290 + index * 45).coerceAtMost(560),
                        offsetYPx = 26f,
                        modifier = Modifier.animateItem()
                    ) {
                        Surface(
                            color = RoadGuardColors.Smoked,
                            shape = shape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                PassLogRow(
                                    pass = pass,
                                    onClick = { onSelectPass(pass) }
                                )
                                if (!isLast) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                                        thickness = 0.5.dp,
                                        color = RoadGuardColors.Divider
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeader(
    isArmed: Boolean,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "ROADGUARD",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 13.sp,
                    letterSpacing = 2.0.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = RoadGuardColors.Alabaster
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = RoadGuardColors.SmokedElevated,
                border = BorderStroke(1.dp, RoadGuardColors.Hairline)
            ) {
                Text(
                    text = "KL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = RoadGuardColors.Stone,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(50),
                color = RoadGuardColors.Smoked,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isArmed) {
                        RoadGuardColors.Terracotta.copy(alpha = 0.38f)
                    } else {
                        RoadGuardColors.Hairline
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PulsingStatusDot(isActive = isArmed, size = 6.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isArmed) "ARMED" else "STANDBY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.0.sp
                        ),
                        color = if (isArmed) RoadGuardColors.Terracotta else RoadGuardColors.Stone
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Radar settings",
                    tint = RoadGuardColors.Stone,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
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
            RoadGuardColors.Terracotta.copy(alpha = 0.35f)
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
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (!hasFineLocation) {
                    "Enable location to arm offline camera radar"
                } else {
                    "Allow all the time for Google Maps background alerts"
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
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HeroSavingsCard(
    totalSavedInr: Int,
    totalCamerasSkipped: Int,
    isArmed: Boolean,
    isProximityHot: Boolean,
    cameraDatasetCount: Int,
    revealActive: Boolean,
    onCountComplete: () -> Unit,
    onToggleArmed: () -> Unit
) {
    val toggleBg by animateColorAsState(
        targetValue = if (isArmed) RoadGuardColors.Terracotta else RoadGuardColors.SmokedElevated,
        animationSpec = tween(260, easing = RoadGuardMotion.ExpoOut),
        label = "toggle_bg"
    )
    val toggleBorder by animateColorAsState(
        targetValue = if (isArmed) RoadGuardColors.Terracotta else RoadGuardColors.HairlineStrong,
        animationSpec = tween(260, easing = RoadGuardMotion.ExpoOut),
        label = "toggle_border"
    )

    // Subtle sweeping sheen while Armed
    val shimmerTransition = rememberInfiniteTransition(label = "arm_sheen")
    val sheenOffset by shimmerTransition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen_offset"
    )

    val skippedPillScale by animateFloatAsState(
        targetValue = if (revealActive) 1f else 0.85f,
        animationSpec = RoadGuardMotion.BouncePillSpring,
        label = "pill_scale"
    )
    val rolledSkipped = rememberRollingInt(
        target = totalCamerasSkipped,
        active = revealActive,
        durationMillis = 750,
        delayMillis = 120
    )

    InstrumentCard(
        cornerRadius = 24.dp,
        borderColor = if (isProximityHot) {
            RoadGuardColors.Terracotta.copy(alpha = 0.45f)
        } else {
            RoadGuardColors.Hairline
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        // Ambient instrument radar ring anchored top-right (energizes on proximity)
        RadarRingVignette(
            isArmed = isArmed,
            isProximityHot = isProximityHot,
            showCone = true,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 34.dp, y = (-26).dp)
                .size(182.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TOTAL SAVED",
                    style = MaterialTheme.typography.labelSmall,
                    color = RoadGuardColors.Stone
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = RoadGuardColors.RecessedWell,
                    border = BorderStroke(1.dp, RoadGuardColors.Hairline),
                    modifier = Modifier.graphicsLayer {
                        scaleX = skippedPillScale
                        scaleY = skippedPillScale
                    }
                ) {
                    Text(
                        text = "$rolledSkipped ${if (totalCamerasSkipped == 1) "Camera" else "Cameras"} Skipped",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                            fontSize = 11.sp
                        ),
                        color = RoadGuardColors.Alabaster,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mechanical rolling ₹ Total Saved hero figure
            RollingHeroCurrencyText(
                targetInr = totalSavedInr,
                revealActive = revealActive,
                onCountComplete = onCountComplete
            )

            Text(
                text = if (cameraDatasetCount > 0) {
                    "$cameraDatasetCount Kerala MVD cameras indexed offline"
                } else {
                    "Offline Kerala MVD camera database ready"
                },
                style = MaterialTheme.typography.bodySmall,
                color = RoadGuardColors.StoneMuted,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Restraint hairline milestone progress toward next ₹5,000
            SavingsMilestoneBar(
                totalSavedInr = totalSavedInr,
                revealActive = revealActive
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Tactile primary Radar Armed / Standby button with spring press & ambient armed sheen
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val buttonScale by animateFloatAsState(
                targetValue = if (isPressed) 0.965f else 1f,
                animationSpec = RoadGuardMotion.TactileSpring,
                label = "arm_btn_scale"
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = toggleBg,
                border = BorderStroke(1.dp, toggleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .graphicsLayer {
                        scaleX = buttonScale
                        scaleY = buttonScale
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onToggleArmed
                    )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isArmed) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.14f),
                                            Color.Transparent
                                        ),
                                        start = Offset(sheenOffset * 900f - 220f, 0f),
                                        end = Offset(sheenOffset * 900f, 180f)
                                    )
                                )
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isArmed) Icons.Rounded.Radar else Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = RoadGuardColors.Alabaster,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isArmed) "Radar Armed" else "Standby — Tap to Arm",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = RoadGuardColors.Alabaster
                            )
                        }
                        Text(
                            text = if (isArmed) "DISARM" else "ARM",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.2.sp
                            ),
                            color = if (isArmed) {
                                RoadGuardColors.Alabaster.copy(alpha = 0.88f)
                            } else {
                                RoadGuardColors.Stone
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTelemetryStrip(
    radarState: RadarUiState,
    isProximityHot: Boolean,
    onToggleMute: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isProximityHot) {
            RoadGuardColors.Terracotta.copy(alpha = 0.65f)
        } else {
            RoadGuardColors.Terracotta.copy(alpha = 0.28f)
        },
        animationSpec = tween(250),
        label = "telemetry_border"
    )

    InstrumentCard(
        cornerRadius = 20.dp,
        borderColor = borderColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Smooth spring radial speed arc gauge
            Box(
                modifier = Modifier.size(58.dp),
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
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = RoadGuardColors.Alabaster
                    )
                    Text(
                        text = "km/h",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                        color = RoadGuardColors.StoneMuted
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isProximityHot) "CAMERA APPROACHING" else "AHEAD IN CONE",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (isProximityHot) RoadGuardColors.Terracotta else RoadGuardColors.Stone
                )
                Spacer(modifier = Modifier.height(2.dp))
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
                        "Scanning ±25° forward heading"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (nearest != null) RoadGuardColors.Terracotta else RoadGuardColors.StoneMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Quick Mute / Unmute toggle with tactile spring
            Surface(
                shape = CircleShape,
                color = if (radarState.isMuted) RoadGuardColors.TerracottaTint else RoadGuardColors.RecessedWell,
                border = BorderStroke(
                    1.dp,
                    if (radarState.isMuted) {
                        RoadGuardColors.Terracotta.copy(alpha = 0.4f)
                    } else {
                        RoadGuardColors.Hairline
                    }
                ),
                modifier = Modifier
                    .size(42.dp)
                    .pressScaleClickable(pressedScale = 0.90f, onClick = onToggleMute)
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
private fun StatsBentoGrid(
    todayCamerasSkipped: Int,
    monthSavedInr: Int,
    mostPassedCamera: String?,
    revealActive: Boolean
) {
    val rolledToday = rememberRollingInt(
        target = todayCamerasSkipped,
        active = revealActive,
        durationMillis = 720,
        delayMillis = 200
    )
    val rolledMonth = rememberRollingInt(
        target = monthSavedInr,
        active = revealActive,
        durationMillis = 920,
        delayMillis = 240
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InstrumentCard(
                cornerRadius = 18.dp,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "TODAY",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = RoadGuardColors.Stone
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = RoadGuardColors.Alabaster,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                )
                            ) {
                                append(rolledToday.toString())
                            }
                            withStyle(
                                SpanStyle(
                                    color = RoadGuardColors.StoneMuted,
                                    fontSize = 13.sp
                                )
                            ) {
                                append(" skipped")
                            }
                        }
                    )
                }
            }

            InstrumentCard(
                cornerRadius = 18.dp,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "THIS MONTH",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = RoadGuardColors.Stone
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = RoadGuardColors.Stone,
                                    fontSize = 16.sp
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
        }

        InstrumentCard(
            cornerRadius = 18.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MOST-PASSED CAMERA",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = RoadGuardColors.Stone
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = mostPassedCamera ?: "No frequent spot yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (mostPassedCamera != null) {
                            RoadGuardColors.Alabaster
                        } else {
                            RoadGuardColors.StoneMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = RoadGuardColors.StoneMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PassLogRow(
    pass: PassLogEntity,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = RoadGuardMotion.TactileSpring,
        label = "pass_row_scale"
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
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(RoadGuardColors.RecessedWell),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Radar,
                contentDescription = null,
                tint = RoadGuardColors.Stone,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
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
                    fontFeatureSettings = "tnum"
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
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    fontSize = 11.sp
                ),
                color = RoadGuardColors.Terracotta,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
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
                showCone = true,
                modifier = Modifier.size(96.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "No passes logged yet",
                style = MaterialTheme.typography.titleMedium,
                color = RoadGuardColors.Alabaster
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Arm radar before your drive. Each cleared Kerala camera adds +₹1,000 here automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = RoadGuardColors.StoneMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
