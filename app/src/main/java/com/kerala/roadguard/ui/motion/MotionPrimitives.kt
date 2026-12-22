package com.kerala.roadguard.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kerala.roadguard.ui.DashboardFormatter
import com.kerala.roadguard.ui.theme.RoadGuardColors
import kotlinx.coroutines.delay

object RoadGuardMotion {
    // Precision deceleration inspired by mechanical gauges & linear automotive UI
    val ExpoOut: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val CrispInOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    val TactileSpring = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = Spring.StiffnessMedium
    )

    val BouncePillSpring = spring<Float>(
        dampingRatio = 0.56f,
        stiffness = Spring.StiffnessMediumLow
    )
}

data class SavingsMilestone(
    val currentInr: Int,
    val nextTargetInr: Int,
    val progress: Float,
    val remainingInr: Int
)

object MilestoneCalculator {
    const val STEP_INR = 5_000

    fun compute(totalSavedInr: Int): SavingsMilestone {
        val safe = totalSavedInr.coerceAtLeast(0)
        val completedSteps = safe / STEP_INR
        val nextTarget = (completedSteps + 1) * STEP_INR
        val progress = if (safe == 0) 0f else (safe % STEP_INR).toFloat() / STEP_INR.toFloat()
        return SavingsMilestone(
            currentInr = safe,
            nextTargetInr = nextTarget,
            progress = progress.coerceIn(0f, 1f),
            remainingInr = (nextTarget - safe).coerceAtLeast(0)
        )
    }
}

/**
 * Choreographed entrance wrapper that slides and fades content into place
 * only once [visible] flips to true (GPU-only graphicsLayer properties).
 */
@Composable
fun StaggeredEntrance(
    visible: Boolean,
    delayMillis: Int,
    offsetYPx: Float = 44f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isPreview = LocalInspectionMode.current
    val progress = remember { Animatable(if (isPreview) 1f else 0f) }

    LaunchedEffect(visible, isPreview) {
        if (isPreview) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (visible) {
            delay(delayMillis.toLong())
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = RoadGuardMotion.ExpoOut)
            )
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p
            translationY = (1f - p) * offsetYPx
            val scale = 0.975f + (0.025f * p)
            scaleX = scale
            scaleY = scale
        }
    ) {
        content()
    }
}

/**
 * Tactile spring press scale applied cleanly to buttons, cards, and chips.
 */
fun Modifier.pressScaleClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = RoadGuardMotion.TactileSpring,
        label = "press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Smooth mechanical odometer-style count-up for the Hero ₹ Total Saved readout.
 * Animates from 0 -> target once [revealActive] becomes true, and smoothly rolls
 * up again whenever [targetInr] changes live (e.g., after clearing a camera).
 */
@Composable
fun RollingHeroCurrencyText(
    targetInr: Int,
    revealActive: Boolean,
    modifier: Modifier = Modifier,
    onCountComplete: () -> Unit = {}
) {
    val isPreview = LocalInspectionMode.current
    val animValue = remember { Animatable(if (isPreview) targetInr.toFloat() else 0f) }
    val popScale = remember { Animatable(1f) }
    var lastSettled by remember { mutableIntStateOf(if (isPreview) targetInr else 0) }

    LaunchedEffect(revealActive, targetInr, isPreview) {
        if (isPreview) {
            animValue.snapTo(targetInr.toFloat())
            return@LaunchedEffect
        }
        if (!revealActive) {
            animValue.snapTo(0f)
            return@LaunchedEffect
        }
        if (targetInr == lastSettled && animValue.value.toInt() == targetInr) {
            return@LaunchedEffect
        }
        val duration = when {
            targetInr == 0 -> 260
            targetInr - lastSettled <= 1000 -> 650
            else -> 1100
        }
        animValue.animateTo(
            targetValue = targetInr.toFloat(),
            animationSpec = tween(durationMillis = duration, easing = RoadGuardMotion.ExpoOut)
        )
        lastSettled = targetInr
        if (targetInr > 0) {
            popScale.snapTo(1.035f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = RoadGuardMotion.BouncePillSpring
            )
            onCountComplete()
        }
    }

    val displayInt = animValue.value.toInt().coerceAtLeast(0)
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = RoadGuardColors.Stone,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Normal
                )
            ) {
                append("₹ ")
            }
            withStyle(
                SpanStyle(
                    color = RoadGuardColors.Alabaster,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                )
            ) {
                append(DashboardFormatter.formatInrNumber(displayInt))
            }
        },
        lineHeight = 56.sp,
        modifier = modifier.graphicsLayer {
            scaleX = popScale.value
            scaleY = popScale.value
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.6f)
        }
    )
}

/**
 * Animated integer counter for bento tiles and launch milestone notes.
 */
@Composable
fun rememberRollingInt(
    target: Int,
    active: Boolean,
    durationMillis: Int = 900,
    delayMillis: Int = 0
): Int {
    val isPreview = LocalInspectionMode.current
    val anim = remember { Animatable(if (isPreview) target.toFloat() else 0f) }
    LaunchedEffect(active, target, isPreview) {
        if (isPreview) {
            anim.snapTo(target.toFloat())
            return@LaunchedEffect
        }
        if (!active) {
            anim.snapTo(0f)
            return@LaunchedEffect
        }
        if (delayMillis > 0) delay(delayMillis.toLong())
        anim.animateTo(
            targetValue = target.toFloat(),
            animationSpec = tween(durationMillis = durationMillis, easing = RoadGuardMotion.ExpoOut)
        )
    }
    return anim.value.toInt().coerceAtLeast(0)
}

/**
 * Precision 20-segment tick-matrix milestone gauge inspired by Teenage Engineering &
 * Nothing OS hardware meters — tracks progress toward the next ₹5,000 milestone.
 */
@Composable
fun SavingsMilestoneBar(
    totalSavedInr: Int,
    revealActive: Boolean,
    modifier: Modifier = Modifier,
    segmentCount: Int = 20
) {
    val isPreview = LocalInspectionMode.current
    val milestone = remember(totalSavedInr) { MilestoneCalculator.compute(totalSavedInr) }
    val animatedFill by animateFloatAsState(
        targetValue = if (revealActive || isPreview) milestone.progress else 0f,
        animationSpec = tween(durationMillis = 1050, delayMillis = 240, easing = RoadGuardMotion.ExpoOut),
        label = "milestone_fill"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "NEXT MILESTONE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    letterSpacing = 1.4.sp
                ),
                color = RoadGuardColors.StoneMuted
            )
            Text(
                text = if (milestone.currentInr == 0) {
                    "₹ ${DashboardFormatter.formatInrNumber(milestone.nextTargetInr)}"
                } else {
                    "₹ ${DashboardFormatter.formatInrNumber(milestone.remainingInr)} TO ₹ ${
                        DashboardFormatter.formatInrNumber(milestone.nextTargetInr)
                    }"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = RoadGuardColors.Stone
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            for (i in 0 until segmentCount) {
                val threshold = (i + 1).toFloat() / segmentCount.toFloat()
                val prevThreshold = i.toFloat() / segmentCount.toFloat()
                val segFill = ((animatedFill - prevThreshold) / (threshold - prevThreshold))
                    .coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(
                            if (segFill > 0.05f) {
                                RoadGuardColors.Terracotta.copy(alpha = 0.35f + 0.65f * segFill)
                            } else {
                                RoadGuardColors.HairlineStrong
                            }
                        )
                )
            }
        }
    }
}

/**
 * Compact 5-bar animated audio equalizer used when previewing ElevenLabs voice alerts.
 */
@Composable
fun AudioWaveformIndicator(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val heights = listOf(0.45f, 0.92f, 0.68f, 1.0f, 0.52f)
    val transition = rememberInfiniteTransition(label = "voice_wave")
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        heights.forEachIndexed { index, peak ->
            val phase by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = peak,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 360 + index * 70,
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "wave_bar_$index"
            )
            val fraction = if (isPlaying) phase else 0.25f + (peak * 0.22f)
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(fraction.coerceIn(0.2f, 1f))
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (isPlaying) RoadGuardColors.Terracotta else RoadGuardColors.Terracotta.copy(alpha = 0.6f)
                    )
            )
        }
    }
}
