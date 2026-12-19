package com.kerala.roadguard.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kerala.roadguard.ui.DashboardFormatter
import com.kerala.roadguard.ui.motion.RoadGuardMotion
import com.kerala.roadguard.ui.theme.RoadGuardColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen 3-act cinematic launch sequence for RoadGuard KL:
 *  - Act I: Precision radar ring draw-in + ±25° terracotta cone lock-on + wordmark rise
 *  - Act II: Personal milestone note revealing how many Kerala cameras the user skipped
 *            (with rolling count-up) or how many cameras are mapped on first launch
 *  - Act III: Smooth vertical veil lift directly onto the Hero Savings Card, handing off
 *             to the rolling ₹ money-saved animation.
 *
 * Tapping anywhere skips immediately into the dashboard.
 */
@Composable
fun LaunchExperienceOverlay(
    totalCamerasSkipped: Int,
    totalSavedInr: Int,
    indexedCameraCount: Int,
    dataReady: Boolean,
    onRevealDashboard: () -> Unit,
    onFinished: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var skipped by remember { mutableStateOf(false) }
    val currentDataReady by rememberUpdatedState(dataReady)
    val currentTotalSkipped by rememberUpdatedState(totalCamerasSkipped)
    val currentTotalSaved by rememberUpdatedState(totalSavedInr)
    val currentIndexedCount by rememberUpdatedState(indexedCameraCount)

    // Act I animatables
    val ringDraw = remember { Animatable(0f) }
    val coneAlpha = remember { Animatable(0f) }
    val pulseRadius = remember { Animatable(0f) }
    val pulseAlpha = remember { Animatable(0f) }
    val logoAlpha = remember { Animatable(0f) }
    val logoOffsetY = remember { Animatable(24f) }

    // Act II animatables
    val logoCollapse = remember { Animatable(0f) } // 0 = centered Act I, 1 = shifted/compact Act II
    val noteAlpha = remember { Animatable(0f) }
    val noteOffsetY = remember { Animatable(32f) }
    val rolledSkipped = remember { Animatable(0f) }
    val flowProgress = remember { Animatable(0f) }

    // Act III exit veil
    val veilExit = remember { Animatable(0f) }

    LaunchedEffect(skipped) {
        if (skipped) {
            onRevealDashboard()
            veilExit.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = RoadGuardMotion.ExpoOut)
            )
            onFinished()
            return@LaunchedEffect
        }

        // Act I: Draw precision instrument rings + cone lock-on
        launch {
            ringDraw.animateTo(1f, tween(durationMillis = 700, easing = RoadGuardMotion.ExpoOut))
        }
        launch {
            delay(200)
            coneAlpha.animateTo(1f, tween(durationMillis = 480, easing = RoadGuardMotion.ExpoOut))
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        launch {
            delay(280)
            pulseAlpha.snapTo(0.6f)
            pulseRadius.snapTo(0.15f)
            launch {
                pulseRadius.animateTo(1.15f, tween(durationMillis = 720, easing = RoadGuardMotion.ExpoOut))
            }
            launch {
                pulseAlpha.animateTo(0f, tween(durationMillis = 720, easing = FastOutSlowInEasing))
            }
        }
        launch {
            delay(180)
            launch { logoAlpha.animateTo(1f, tween(durationMillis = 480, easing = RoadGuardMotion.ExpoOut)) }
            launch { logoOffsetY.animateTo(0f, tween(durationMillis = 520, easing = RoadGuardMotion.ExpoOut)) }
        }

        delay(880)

        // Wait seamlessly if Room hasn't emitted initial totals yet
        if (!currentDataReady) {
            snapshotFlow { currentDataReady }.first { it }
        }

        // Act II: Transition into the personal skipped-cameras note
        launch {
            logoCollapse.animateTo(1f, tween(durationMillis = 520, easing = RoadGuardMotion.ExpoOut))
        }
        launch {
            delay(120)
            launch { noteAlpha.animateTo(1f, tween(durationMillis = 420, easing = RoadGuardMotion.ExpoOut)) }
            launch { noteOffsetY.animateTo(0f, tween(durationMillis = 480, easing = RoadGuardMotion.ExpoOut)) }
        }

        val countTarget = if (currentTotalSkipped > 0) currentTotalSkipped else currentIndexedCount.coerceAtLeast(695)
        launch {
            delay(180)
            rolledSkipped.animateTo(
                targetValue = countTarget.toFloat(),
                animationSpec = tween(
                    durationMillis = if (currentTotalSkipped > 0) 900 else 820,
                    easing = RoadGuardMotion.ExpoOut
                )
            )
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        launch {
            delay(180)
            flowProgress.animateTo(1f, tween(durationMillis = 1280, easing = RoadGuardMotion.CrispInOut))
        }

        delay(1520)

        // Act III: Hand off seamlessly into the Hero Savings Card money-saved animation
        onRevealDashboard()
        veilExit.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = RoadGuardMotion.ExpoOut)
        )
        onFinished()
    }

    val exitProgress = veilExit.value
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = -exitProgress * size.height * 0.22f
                alpha = 1f - exitProgress
            }
            .background(RoadGuardColors.Basalt)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                skipped = true
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Precision animated radar instrument emblem
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val shrink = 1f - (0.38f * logoCollapse.value)
                        scaleX = shrink
                        scaleY = shrink
                        translationY = -28f * logoCollapse.value
                    }
                    .size(164.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxR = size.minDimension * 0.45f
                    val sweep = 360f * ringDraw.value

                    // Three concentric rings drawing themselves clockwise
                    listOf(0.34f to 0.16f, 0.66f to 0.22f, 0.98f to 0.30f).forEach { (factor, alpha) ->
                        val r = maxR * factor
                        drawArc(
                            color = RoadGuardColors.Alabaster.copy(alpha = alpha),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(center.x - r, center.y - r),
                            size = Size(r * 2f, r * 2f),
                            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Precision outer tick marks
                    if (ringDraw.value > 0.3f) {
                        val tickAlpha = ((ringDraw.value - 0.3f) / 0.7f).coerceIn(0f, 1f) * 0.45f
                        for (deg in 0 until 360 step 30) {
                            val rad = Math.toRadians(deg.toDouble())
                            val inner = maxR * 1.03f
                            val outer = maxR * (if (deg % 90 == 0) 1.13f else 1.08f)
                            drawLine(
                                color = RoadGuardColors.Stone.copy(alpha = tickAlpha),
                                start = Offset(
                                    center.x + (cos(rad) * inner).toFloat(),
                                    center.y + (sin(rad) * inner).toFloat()
                                ),
                                end = Offset(
                                    center.x + (cos(rad) * outer).toFloat(),
                                    center.y + (sin(rad) * outer).toFloat()
                                ),
                                strokeWidth = 1.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // ±25° terracotta lock-on cone
                    val cone = coneAlpha.value
                    if (cone > 0f) {
                        val coneR = maxR * 0.98f
                        val arcSize = Size(coneR * 2f, coneR * 2f)
                        val topLeft = Offset(center.x - coneR, center.y - coneR)
                        drawArc(
                            color = RoadGuardColors.Terracotta.copy(alpha = 0.24f * cone),
                            startAngle = -115f,
                            sweepAngle = 50f,
                            useCenter = true,
                            topLeft = topLeft,
                            size = arcSize
                        )
                        drawArc(
                            color = RoadGuardColors.Terracotta.copy(alpha = 0.95f * cone),
                            startAngle = -115f,
                            sweepAngle = 50f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Expanding lock-on ping wave
                    if (pulseAlpha.value > 0f) {
                        drawCircle(
                            color = RoadGuardColors.Terracotta.copy(alpha = pulseAlpha.value),
                            radius = maxR * pulseRadius.value,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    // Center alabaster + terracotta beacon core
                    drawCircle(
                        color = RoadGuardColors.Alabaster,
                        radius = 6.dp.toPx() * ringDraw.value.coerceAtLeast(0.4f),
                        center = center
                    )
                    drawCircle(
                        color = RoadGuardColors.Terracotta,
                        radius = 3.5.dp.toPx() * coneAlpha.value,
                        center = center
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Wordmark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer {
                    alpha = logoAlpha.value
                    translationY = logoOffsetY.value - (18f * logoCollapse.value)
                }
            ) {
                Text(
                    text = "ROADGUARD",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 15.sp,
                        letterSpacing = 3.0.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = RoadGuardColors.Alabaster
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = RoadGuardColors.SmokedElevated
                ) {
                    Text(
                        text = "KL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.0.sp
                        ),
                        color = RoadGuardColors.Terracotta,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            // Act II: Personal Skipped-Cameras Milestone Note
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = noteAlpha.value
                    translationY = noteOffsetY.value
                }
            ) {
                val hasSkips = currentTotalSkipped > 0
                Text(
                    text = if (hasSkips) "YOUR SCORE SO FAR" else "OFFLINE RADAR READY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp
                    ),
                    color = RoadGuardColors.Terracotta
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = RoadGuardColors.Alabaster,
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            )
                        ) {
                            append(rolledSkipped.value.toInt().toString())
                        }
                    },
                    lineHeight = 56.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = when {
                        hasSkips && currentTotalSkipped == 1 -> "Camera skipped cleanly"
                        hasSkips -> "Cameras skipped cleanly"
                        else -> "Kerala MVD cameras indexed"
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp),
                    color = RoadGuardColors.Alabaster,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (hasSkips) {
                        "Rolling into your ${DashboardFormatter.formatInrWithSymbol(currentTotalSaved)} saved…"
                    } else {
                        "Every cleared camera adds +₹1,000 to your savings."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = RoadGuardColors.Stone,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Hairline transition indicator leading into Act III
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(RoadGuardColors.SmokedElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(flowProgress.value)
                            .height(2.dp)
                            .background(RoadGuardColors.Terracotta)
                    )
                }
            }
        }

        // Subtle skip hint anchored bottom
        Text(
            text = "TAP TO SKIP",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                letterSpacing = 1.6.sp
            ),
            color = RoadGuardColors.StoneMuted.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .graphicsLayer { alpha = logoAlpha.value }
        )
    }
}
