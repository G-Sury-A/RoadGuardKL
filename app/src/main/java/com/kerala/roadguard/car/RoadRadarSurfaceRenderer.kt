package com.kerala.roadguard.car

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.view.Surface
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import com.kerala.roadguard.radar.RadarUiState
import com.kerala.roadguard.ui.DashboardFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * Renders a smooth ~30fps dark automotive perspective road animation directly onto
 * the Android Auto head-unit Surface:
 *  - Scrolling lane dashes & roadside posts scaled by live speed
 *  - Minimalist dark vehicle silhouette with soft alabaster headlights & tail lights
 *  - Forward ±25° terracotta radar cone while armed
 *  - Approaching MVD camera gantry + sweeping glowing road light beam + pulsing asphalt zone
 *    whenever a camera enters the forward cone.
 */
class RoadRadarSurfaceRenderer : SurfaceCallback {

    private val renderScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val surfaceLock = Any()

    private var surface: Surface? = null
    private var width: Int = 0
    private var height: Int = 0
    private var visibleArea: Rect? = null
    private var renderJob: Job? = null
    private var isLifecycleActive: Boolean = false

    @Volatile
    private var radarState: RadarUiState = RadarUiState()

    private var roadPhase: Float = 0f
    private var animTimeSec: Float = 0f

    // Reusable paints & paths (zero per-frame allocations in the hot draw loop)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_ALABASTER
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val path = Path()
    private val clipAuxPath = Path()
    private val rectF = RectF()

    fun updateRadarState(state: RadarUiState) {
        radarState = state
    }

    fun setLifecycleActive(active: Boolean) {
        isLifecycleActive = active
        syncRenderLoop()
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        synchronized(surfaceLock) {
            surface = surfaceContainer.surface
            width = surfaceContainer.width
            height = surfaceContainer.height
        }
        syncRenderLoop()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        synchronized(surfaceLock) {
            this.visibleArea = Rect(visibleArea)
        }
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        synchronized(surfaceLock) {
            surface = null
        }
        syncRenderLoop()
    }

    private fun syncRenderLoop() {
        val shouldRun = isLifecycleActive && synchronized(surfaceLock) {
            surface != null && surface!!.isValid && width > 0 && height > 0
        }
        if (shouldRun && renderJob?.isActive != true) {
            renderJob = renderScope.launch {
                var lastNanos = System.nanoTime()
                while (isActive) {
                    val nowNanos = System.nanoTime()
                    val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                    lastNanos = nowNanos

                    val state = radarState
                    animTimeSec += dt
                    val speedFactor = RoadSceneMath.scrollSpeedFactor(state.currentSpeedKmh, state.isArmed)
                    roadPhase = (roadPhase + dt * speedFactor * 1.15f) % 1f

                    drawFrame(state)
                    delay(FRAME_DELAY_MS)
                }
            }
        } else if (!shouldRun) {
            renderJob?.cancel()
            renderJob = null
        }
    }

    private fun drawFrame(state: RadarUiState) {
        val currentSurface: Surface
        val w: Int
        val h: Int
        val safeRect: Rect
        synchronized(surfaceLock) {
            currentSurface = surface ?: return
            if (!currentSurface.isValid || width <= 0 || height <= 0) return
            w = width
            h = height
            safeRect = visibleArea?.takeIf { it.width() > 60 && it.height() > 60 } ?: Rect(0, 0, w, h)
        }

        val canvas: Canvas = try {
            currentSurface.lockCanvas(null)
        } catch (_: Throwable) {
            return
        }

        try {
            renderScene(canvas, w, h, safeRect, state)
        } finally {
            try {
                currentSurface.unlockCanvasAndPost(canvas)
            } catch (_: Throwable) {
                // Surface may have been destroyed concurrently.
            }
        }
    }

    private fun renderScene(
        canvas: Canvas,
        fullW: Int,
        fullH: Int,
        visible: Rect,
        state: RadarUiState
    ) {
        val vw = visible.width().toFloat()
        val vh = visible.height().toFloat()
        val cx = visible.centerX().toFloat()
        val horizonY = visible.top + vh * 0.24f
        val bottomY = visible.bottom.toFloat()
        val roadHalfTop = (vw * 0.055f).coerceAtLeast(18f)
        val roadHalfBottom = (vw * 0.44f).coerceAtLeast(110f)

        val camDepth = if (state.isArmed) RoadSceneMath.cameraDepthProgress(state.distanceMeters) else null
        val lightIntensity = if (state.isArmed && state.nearestCameraAhead != null) {
            RoadSceneMath.cameraLightIntensity(state.distanceMeters, animTimeSec)
        } else {
            0f
        }

        // 1. Matte dark basalt background across full surface
        canvas.drawColor(COLOR_BASALT)

        // Subtle warm horizon atmosphere (warms softly as a camera gets close)
        val glowAlpha = (28 + (lightIntensity * 58).toInt()).coerceIn(0, 110)
        paint.shader = RadialGradient(
            cx, horizonY, vw * 0.65f,
            Color.argb(glowAlpha, 0xD4, 0x6A, 0x4C),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, fullW.toFloat(), fullH.toFloat(), paint)
        paint.shader = null

        // Crisp hairline horizon rule
        strokePaint.color = Color.argb(24, 0xF2, 0xEF, 0xEA)
        strokePaint.strokeWidth = 1.5f
        canvas.drawLine(0f, horizonY, fullW.toFloat(), horizonY, strokePaint)

        // 2. Perspective asphalt highway surface
        path.reset()
        path.moveTo(cx - roadHalfTop, horizonY)
        path.lineTo(cx + roadHalfTop, horizonY)
        path.lineTo(cx + roadHalfBottom, bottomY)
        path.lineTo(cx - roadHalfBottom, bottomY)
        path.close()
        paint.shader = LinearGradient(
            cx, horizonY, cx, bottomY,
            Color.argb(0, 0x17, 0x16, 0x15),
            COLOR_ROAD_NEAR,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, paint)
        paint.shader = null

        // Subtle soft radial road sheen down center lane (no hard polygon edges)
        paint.shader = RadialGradient(
            cx, bottomY - vh * 0.08f, roadHalfBottom * 0.95f,
            Color.argb(24, 0xF2, 0xEF, 0xEA),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, horizonY, fullW.toFloat(), bottomY, paint)
        paint.shader = null

        // Outer road shoulder hairlines fading smoothly into horizon fog
        strokePaint.shader = LinearGradient(
            cx, horizonY, cx, bottomY,
            Color.argb(0, 0xF2, 0xEF, 0xEA),
            Color.argb(120, 0xF2, 0xEF, 0xEA),
            Shader.TileMode.CLAMP
        )
        strokePaint.strokeWidth = 2.2f
        canvas.drawLine(cx - roadHalfTop, horizonY, cx - roadHalfBottom, bottomY, strokePaint)
        canvas.drawLine(cx + roadHalfTop, horizonY, cx + roadHalfBottom, bottomY, strokePaint)
        strokePaint.shader = null

        // Subtle outer curb edge ticks (left & right shoulder depth lines)
        strokePaint.shader = LinearGradient(
            cx, horizonY, cx, bottomY,
            Color.TRANSPARENT,
            Color.argb(46, 0xD4, 0x6A, 0x4C),
            Shader.TileMode.CLAMP
        )
        strokePaint.strokeWidth = 1.4f
        canvas.drawLine(cx - roadHalfTop * 1.12f, horizonY, cx - roadHalfBottom * 1.07f, bottomY, strokePaint)
        canvas.drawLine(cx + roadHalfTop * 1.12f, horizonY, cx + roadHalfBottom * 1.07f, bottomY, strokePaint)
        strokePaint.shader = null

        // 3. Scrolling center dashed markings & roadside guide beacons
        val dashCount = 7
        for (i in 0 until dashCount) {
            val dStart = ((i + roadPhase) / dashCount).coerceIn(0f, 1f)
            val dEnd = (dStart + 0.068f).coerceIn(0f, 1f)
            val y1 = RoadSceneMath.perspectiveY(dStart, horizonY, bottomY)
            val y2 = RoadSceneMath.perspectiveY(dEnd, horizonY, bottomY)
            val fogFade = (dStart * 1.35f).coerceIn(0f, 1f)
            val alpha = (fogFade * 155).toInt().coerceIn(0, 165)
            strokePaint.color = Color.argb(alpha, 0xA8, 0xA1, 0x97)
            strokePaint.strokeWidth = 1.2f + dStart * 4.4f
            canvas.drawLine(cx, y1, cx, y2, strokePaint)

            // Sleek roadside reflector markers tapering into the horizon
            val hw = RoadSceneMath.roadHalfWidthAt(dStart, roadHalfTop, roadHalfBottom)
            val postAlpha = (fogFade * 140).toInt().coerceIn(0, 150)
            val postW = 1.8f + dStart * 3.0f
            val postH = 2.8f + dStart * 7.5f
            paint.color = Color.argb(postAlpha, 0x9E, 0x98, 0x90)
            rectF.set(cx - hw - 12f * dStart - postW * 0.5f, y1 - postH, cx - hw - 12f * dStart + postW * 0.5f, y1)
            canvas.drawRoundRect(rectF, 1.5f, 1.5f, paint)
            rectF.set(cx + hw + 12f * dStart - postW * 0.5f, y1 - postH, cx + hw + 12f * dStart + postW * 0.5f, y1)
            canvas.drawRoundRect(rectF, 1.5f, 1.5f, paint)
        }

        // Car anchor position near bottom center of visible area (larger, confident rear-chase stance)
        val carBounce = if (state.isArmed) sin(animTimeSec * 7.5f) * 1.1f else 0f
        val carY = visible.bottom - vh * 0.165f + carBounce
        val carScale = (vw / 305f).coerceIn(0.95f, 1.75f)

        // 4. Dual feathered LED headlight beams fanning outward down the night lane
        val hlFarY = RoadSceneMath.perspectiveY(0.32f, horizonY, bottomY)
        val hlOriginY = carY - 36f * carScale
        val hlAlpha = if (state.isArmed) 38 else 22
        val hlFarSpread = RoadSceneMath.roadHalfWidthAt(0.32f, roadHalfTop, roadHalfBottom) * 1.45f + 56f * carScale
        for (side in -1..1 step 2) {
            val s = side.toFloat()
            val innerStartX = cx + s * 20f * carScale
            val outerStartX = cx + s * 38f * carScale
            val innerFarX = cx + s * 2f * carScale
            val outerFarX = cx + s * hlFarSpread
            path.reset()
            path.moveTo(innerStartX, hlOriginY)
            path.lineTo(innerFarX, hlFarY)
            path.lineTo(outerFarX, hlFarY)
            path.lineTo(outerStartX, hlOriginY)
            path.close()
            paint.shader = LinearGradient(
                (innerStartX + outerStartX) * 0.5f, hlOriginY,
                cx + s * hlFarSpread * 0.55f, hlFarY,
                Color.argb(hlAlpha, 0xF5, 0xF2, 0xEC),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, paint)
            paint.shader = null
        }

        // 5. Forward ±25° terracotta radar cone scanning ahead when armed
        if (state.isArmed) {
            val coneTopY = RoadSceneMath.perspectiveY(0.18f, horizonY, bottomY)
            val coneHw = RoadSceneMath.roadHalfWidthAt(0.18f, roadHalfTop, roadHalfBottom) * 1.15f
            val coneAlpha = (26 + (lightIntensity * 42).toInt()).coerceIn(26, 72)
            path.reset()
            path.moveTo(cx, carY - 38f * carScale)
            path.lineTo(cx - coneHw, coneTopY)
            path.lineTo(cx + coneHw, coneTopY)
            path.close()
            paint.shader = LinearGradient(
                cx, carY - 38f * carScale, cx, coneTopY,
                Color.argb(coneAlpha, 0xD4, 0x6A, 0x4C),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, paint)
            paint.shader = null

            // Subtle sweeping scanline arc traveling up the lane so radar feels alive even when stopped
            val scanPhase = (animTimeSec * 0.62f) % 1f
            val scanDepth = (0.72f - scanPhase * 0.56f).coerceIn(0.16f, 0.72f)
            val scanY = RoadSceneMath.perspectiveY(scanDepth, horizonY, bottomY)
            val scanHw = RoadSceneMath.roadHalfWidthAt(scanDepth, roadHalfTop, roadHalfBottom) * 0.88f
            val scanFade = sin(scanPhase * Math.PI).toFloat().coerceIn(0f, 1f)
            val scanAlpha = (scanFade * (if (camDepth != null) 105 else 78)).toInt()
            if (scanAlpha > 4 && scanY < carY - 40f * carScale) {
                strokePaint.color = Color.argb(scanAlpha, 0xEE, 0x8E, 0x6C)
                strokePaint.strokeWidth = 1.6f + scanDepth * 2.2f
                rectF.set(cx - scanHw, scanY - 8f * scanDepth, cx + scanHw, scanY + 12f * scanDepth)
                canvas.drawArc(rectF, 192f, 156f, false, strokePaint)
            }
        }

        // 6. Camera gantry + THE LIGHT BEAM ON THE ROAD when a camera is approaching!
        if (camDepth != null && state.nearestCameraAhead != null) {
            drawApproachingCameraWithRoadLight(
                canvas = canvas,
                cx = cx,
                horizonY = horizonY,
                bottomY = bottomY,
                roadHalfTop = roadHalfTop,
                roadHalfBottom = roadHalfBottom,
                depth = camDepth,
                intensity = lightIntensity,
                distanceMeters = state.distanceMeters
            )
        }

        // 7. Sculpted rear-chase fastback EV/coupe with LED blade tail light & asphalt bounce
        drawCar(canvas, cx, carY, carScale, state.isArmed, lightIntensity)

        // 8. Soft horizon fog veil across top road cut-off for seamless atmospheric fade
        paint.shader = LinearGradient(
            cx, horizonY - 2f, cx, horizonY + vh * 0.12f,
            COLOR_BASALT,
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, horizonY - 2f, fullW.toFloat(), horizonY + vh * 0.12f, paint)
        paint.shader = null
    }

    private fun drawApproachingCameraWithRoadLight(
        canvas: Canvas,
        cx: Float,
        horizonY: Float,
        bottomY: Float,
        roadHalfTop: Float,
        roadHalfBottom: Float,
        depth: Float,
        intensity: Float,
        distanceMeters: Double?
    ) {
        val camGroundY = RoadSceneMath.perspectiveY(depth, horizonY, bottomY)
        val hw = RoadSceneMath.roadHalfWidthAt(depth, roadHalfTop, roadHalfBottom)
        val sizeFactor = (0.35f + depth * 0.95f).coerceIn(0.35f, 1.3f)
        val gantryHeight = 46f * sizeFactor
        val gantryY = camGroundY - gantryHeight

        // A. Glowing light pool laid flat on the asphalt under the camera ("light thing in the road")
        val poolHeight = 20f * sizeFactor + intensity * 26f * sizeFactor
        paint.shader = RadialGradient(
            cx, camGroundY, hw * 1.25f,
            Color.argb((120 * intensity + 65).toInt().coerceIn(0, 225), 0xD4, 0x6A, 0x4C),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        rectF.set(cx - hw * 1.15f, camGroundY - poolHeight, cx + hw * 1.15f, camGroundY + poolHeight * 0.7f)
        canvas.drawOval(rectF, paint)
        paint.shader = null

        // B. Expanding concentric alert ripple strip across the road
        val ripplePhase = (animTimeSec * (1.2f + depth * 1.4f)) % 1f
        val rippleW = hw * (0.45f + ripplePhase * 0.78f)
        val rippleH = (8f + ripplePhase * 22f) * sizeFactor
        strokePaint.color = Color.argb(((1f - ripplePhase) * 210 * intensity).toInt().coerceIn(0, 220), 0xF2, 0xA2, 0x7A)
        strokePaint.strokeWidth = 2.0f + sizeFactor * 1.6f
        rectF.set(cx - rippleW, camGroundY - rippleH * 0.45f, cx + rippleW, camGroundY + rippleH * 0.45f)
        canvas.drawOval(rectF, strokePaint)

        // C. Crisp bright laser/detection line painted straight across the asphalt lane
        strokePaint.color = Color.argb((160 + 90 * intensity).toInt().coerceIn(0, 255), 0xFF, 0xB8, 0x99)
        strokePaint.strokeWidth = 2.5f + sizeFactor * 2.2f
        canvas.drawLine(cx - hw * 0.96f, camGroundY, cx + hw * 0.96f, camGroundY, strokePaint)

        // D. Downward volumetric strobe light cone from camera lens onto road asphalt
        path.reset()
        path.moveTo(cx - 5f * sizeFactor, gantryY + 4f * sizeFactor)
        path.lineTo(cx + 5f * sizeFactor, gantryY + 4f * sizeFactor)
        path.lineTo(cx + hw * 0.96f, camGroundY)
        path.lineTo(cx - hw * 0.96f, camGroundY)
        path.close()
        paint.shader = LinearGradient(
            cx, gantryY, cx, camGroundY,
            Color.argb((140 * intensity + 35).toInt().coerceIn(0, 200), 0xF2, 0x9B, 0x72),
            Color.argb((65 * intensity).toInt().coerceIn(0, 95), 0xD4, 0x6A, 0x4C),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, paint)
        paint.shader = null

        // E. Minimalist camera gantry pole + crossbar + glowing lens beacon
        strokePaint.color = Color.argb(200, 0x9E, 0x98, 0x90)
        strokePaint.strokeWidth = 2.2f * sizeFactor
        canvas.drawLine(cx + hw + 6f * sizeFactor, camGroundY, cx + hw + 6f * sizeFactor, gantryY, strokePaint)
        canvas.drawLine(cx - hw * 0.2f, gantryY, cx + hw + 6f * sizeFactor, gantryY, strokePaint)

        // Outer lens halo flash
        paint.color = Color.argb((130 * intensity + 45).toInt().coerceIn(0, 200), 0xD4, 0x6A, 0x4C)
        canvas.drawCircle(cx, gantryY, (11f + intensity * 7f) * sizeFactor, paint)
        // Bright lens core
        paint.color = Color.rgb(0xFF, 0xD4, 0xB8)
        canvas.drawCircle(cx, gantryY, 4.5f * sizeFactor, paint)

        // F. Clean floating distance label right above the gantry
        if (depth >= 0.14f && distanceMeters != null) {
            textPaint.textSize = (14f + sizeFactor * 8f).coerceIn(14f, 24f)
            textPaint.color = COLOR_ALABASTER
            canvas.drawText(
                DashboardFormatter.formatDistanceMeters(distanceMeters),
                cx,
                gantryY - 12f * sizeFactor,
                textPaint
            )
        }
    }

    private fun drawCar(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        scale: Float,
        isArmed: Boolean,
        lightIntensity: Float
    ) {
        val s = scale
        val halfW = 46f * s
        val braking = lightIntensity > 0.15f
        val tailStrength = when {
            braking -> 1.0f
            isArmed -> 0.85f
            else -> 0.45f
        }

        // 1. Multi-layer ambient occlusion & soft asphalt ground shadow (drawn unclipped so radius fades to 0 seamlessly)
        paint.shader = RadialGradient(
            cx, cy + 31f * s, halfW * 1.48f,
            Color.argb(215, 0, 0, 0),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(cx - halfW * 1.6f, cy - 10f * s, cx + halfW * 1.6f, cy + 85f * s, paint)
        paint.shader = null

        // Subtle warm LED bounce cast directly onto the asphalt behind the rear bumper (zero hard edge)
        paint.shader = RadialGradient(
            cx, cy + 32f * s, halfW * 1.32f,
            Color.argb((tailStrength * 105).toInt(), 0xE0, 0x52, 0x36),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(cx - halfW * 1.5f, cy - 4f * s, cx + halfW * 1.5f, cy + 92f * s, paint)
        paint.shader = null

        // 2. Wide grounded rear tires tucked beneath the flared rear fenders
        paint.color = Color.rgb(0x0A, 0x0A, 0x0B)
        // Left rear tire
        rectF.set(cx - halfW * 0.96f, cy + 14f * s, cx - halfW * 0.62f, cy + 37f * s)
        canvas.drawRoundRect(rectF, 5f * s, 5f * s, paint)
        // Right rear tire
        rectF.set(cx + halfW * 0.62f, cy + 14f * s, cx + halfW * 0.96f, cy + 37f * s)
        canvas.drawRoundRect(rectF, 5f * s, 5f * s, paint)

        // Subtle rim-edge rubber sheen on tires
        strokePaint.color = Color.argb(38, 0x9E, 0x98, 0x90)
        strokePaint.strokeWidth = 1.2f * s
        canvas.drawLine(cx - halfW * 0.92f, cy + 35.5f * s, cx - halfW * 0.66f, cy + 35.5f * s, strokePaint)
        canvas.drawLine(cx + halfW * 0.66f, cy + 35.5f * s, cx + halfW * 0.92f, cy + 35.5f * s, strokePaint)

        // 3. Sleek tapered aero side mirrors protruding cleanly off the front doors
        paint.color = Color.rgb(0x2B, 0x2A, 0x2B)
        path.reset()
        path.moveTo(cx - 33f * s, cy - 23f * s)
        path.lineTo(cx - 46f * s, cy - 25f * s)
        path.quadTo(cx - 48f * s, cy - 21f * s, cx - 44f * s, cy - 18f * s)
        path.lineTo(cx - 34f * s, cy - 17f * s)
        path.close()
        canvas.drawPath(path, paint)

        path.reset()
        path.moveTo(cx + 33f * s, cy - 23f * s)
        path.lineTo(cx + 46f * s, cy - 25f * s)
        path.quadTo(cx + 48f * s, cy - 21f * s, cx + 44f * s, cy - 18f * s)
        path.lineTo(cx + 34f * s, cy - 17f * s)
        path.close()
        canvas.drawPath(path, paint)

        // 4. Sculpted wide-stance rear-chase fastback body shell (flared haunches + pinched waist)
        path.reset()
        path.moveTo(cx - halfW * 0.92f, cy + 26f * s) // lower left bumper corner
        path.cubicTo(
            cx - halfW * 1.04f, cy + 16f * s,
            cx - halfW * 1.05f, cy - 2f * s,
            cx - halfW * 0.86f, cy - 13f * s // wide rear haunch curve into shoulder
        )
        path.cubicTo(
            cx - halfW * 0.78f, cy - 26f * s,
            cx - halfW * 0.64f, cy - 38f * s,
            cx - halfW * 0.50f, cy - 41f * s // sleek fastback roofline left edge
        )
        path.quadTo(cx, cy - 45f * s, cx + halfW * 0.50f, cy - 41f * s) // crowned roof arch
        path.cubicTo(
            cx + halfW * 0.64f, cy - 38f * s,
            cx + halfW * 0.78f, cy - 26f * s,
            cx + halfW * 0.86f, cy - 13f * s // right shoulder
        )
        path.cubicTo(
            cx + halfW * 1.05f, cy - 2f * s,
            cx + halfW * 1.04f, cy + 16f * s,
            cx + halfW * 0.92f, cy + 26f * s // lower right bumper corner
        )
        path.quadTo(cx, cy + 31f * s, cx - halfW * 0.92f, cy + 26f * s)
        path.close()

        // Rich satin obsidian-graphite metallic paint gradient (top-lit showroom depth)
        paint.shader = LinearGradient(
            cx, cy - 45f * s, cx, cy + 30f * s,
            intArrayOf(
                Color.rgb(0x48, 0x45, 0x43), // overhead rim sheen
                Color.rgb(0x2F, 0x2D, 0x2C), // mid-body satin basalt
                Color.rgb(0x1E, 0x1D, 0x1D), // lower bumper
                Color.rgb(0x11, 0x10, 0x11)  // carbon under-edge
            ),
            floatArrayOf(0f, 0.36f, 0.74f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, paint)
        paint.shader = null

        // Subtle left/right sculptural shoulder rim reflections (gives instant 3D fender volume)
        strokePaint.shader = LinearGradient(
            cx - halfW, cy, cx + halfW, cy,
            intArrayOf(
                Color.argb(72, 0xF2, 0xEF, 0xEA),
                Color.argb(12, 0xF2, 0xEF, 0xEA),
                Color.argb(12, 0xF2, 0xEF, 0xEA),
                Color.argb(72, 0xF2, 0xEF, 0xEA)
            ),
            floatArrayOf(0f, 0.25f, 0.75f, 1f),
            Shader.TileMode.CLAMP
        )
        strokePaint.strokeWidth = 1.2f * s
        canvas.drawPath(path, strokePaint)
        strokePaint.shader = null

        // 5. Lower rear carbon diffuser apron + subtle twin fin slats
        path.reset()
        path.moveTo(cx - halfW * 0.76f, cy + 20f * s)
        path.lineTo(cx + halfW * 0.76f, cy + 20f * s)
        path.lineTo(cx + halfW * 0.68f, cy + 28.5f * s)
        path.quadTo(cx, cy + 31.5f * s, cx - halfW * 0.68f, cy + 28.5f * s)
        path.close()
        paint.color = Color.rgb(0x0F, 0x0E, 0x0F)
        canvas.drawPath(path, paint)

        strokePaint.color = Color.argb(65, 0x9E, 0x98, 0x90)
        strokePaint.strokeWidth = 1.2f * s
        for (finX in floatArrayOf(-20f, -10f, 0f, 10f, 20f)) {
            canvas.drawLine(cx + finX * s, cy + 21f * s, cx + finX * 0.92f * s, cy + 28.5f * s, strokePaint)
        }

        // 6. Recessed license plate alcove (adds unmistakable real-car rear fascia detail)
        rectF.set(cx - 12f * s, cy + 9.5f * s, cx + 12f * s, cy + 17.5f * s)
        paint.color = Color.rgb(0x14, 0x13, 0x14)
        canvas.drawRoundRect(rectF, 2f * s, 2f * s, paint)
        paint.color = Color.argb(170, 0xE8, 0xE2, 0xD8)
        rectF.set(cx - 8.5f * s, cy + 11.4f * s, cx + 8.5f * s, cy + 15.6f * s)
        canvas.drawRoundRect(rectF, 1.2f * s, 1.2f * s, paint)

        // 7. Swept rear glasshouse / panoramic fastback window with diagonal sky reflections
        path.reset()
        path.moveTo(cx - halfW * 0.66f, cy - 8f * s)  // rear glass bottom-left
        path.cubicTo(
            cx - halfW * 0.56f, cy - 23f * s,
            cx - halfW * 0.48f, cy - 33f * s,
            cx - halfW * 0.40f, cy - 36.5f * s       // roof top-left
        )
        path.quadTo(cx, cy - 39.5f * s, cx + halfW * 0.40f, cy - 36.5f * s)
        path.cubicTo(
            cx + halfW * 0.48f, cy - 33f * s,
            cx + halfW * 0.56f, cy - 23f * s,
            cx + halfW * 0.66f, cy - 8f * s          // rear glass bottom-right
        )
        path.quadTo(cx, cy - 4.5f * s, cx - halfW * 0.66f, cy - 8f * s)
        path.close()
        paint.shader = LinearGradient(
            cx, cy - 39f * s, cx, cy - 5f * s,
            intArrayOf(
                Color.rgb(0x18, 0x1B, 0x20),
                Color.rgb(0x0D, 0x0E, 0x11),
                Color.rgb(0x1A, 0x18, 0x19)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, paint)
        paint.shader = null

        // Crisp subtle diagonal glass sheen streaks (reads immediately as glossy curved automotive glass)
        canvas.save()
        canvas.clipPath(path)
        paint.color = Color.argb(38, 0xF2, 0xEF, 0xEA)
        clipAuxPath.reset()
        clipAuxPath.moveTo(cx - 24f * s, cy - 42f * s)
        clipAuxPath.lineTo(cx - 10f * s, cy - 42f * s)
        clipAuxPath.lineTo(cx - 2f * s, cy - 2f * s)
        clipAuxPath.lineTo(cx - 12f * s, cy - 2f * s)
        clipAuxPath.close()
        canvas.drawPath(clipAuxPath, paint)

        paint.color = Color.argb(24, 0xF2, 0xEF, 0xEA)
        clipAuxPath.reset()
        clipAuxPath.moveTo(cx + 2f * s, cy - 42f * s)
        clipAuxPath.lineTo(cx + 7f * s, cy - 42f * s)
        clipAuxPath.lineTo(cx + 12f * s, cy - 2f * s)
        clipAuxPath.lineTo(cx + 8f * s, cy - 2f * s)
        clipAuxPath.close()
        canvas.drawPath(clipAuxPath, paint)

        // Subtle roof-arch highlight bisecting panoramic roof from rear window
        strokePaint.color = Color.argb(72, 0x9E, 0x98, 0x90)
        strokePaint.strokeWidth = 1.6f * s
        canvas.drawLine(cx - 28f * s, cy - 25f * s, cx + 28f * s, cy - 25f * s, strokePaint)
        canvas.restore()

        // 8. Razor-sharp ducktail trunk spoiler highlight right above tail-light channel
        strokePaint.shader = LinearGradient(
            cx - halfW * 0.84f, cy - 3.5f * s, cx + halfW * 0.84f, cy - 3.5f * s,
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb(150, 0xF2, 0xEF, 0xEA),
                Color.argb(150, 0xF2, 0xEF, 0xEA),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.25f, 0.75f, 1f),
            Shader.TileMode.CLAMP
        )
        strokePaint.strokeWidth = 1.6f * s
        canvas.drawLine(cx - halfW * 0.84f, cy - 3.2f * s, cx + halfW * 0.84f, cy - 3.2f * s, strokePaint)
        strokePaint.shader = null

        // 9. Smoked recessed tail-light channel housing
        rectF.set(cx - halfW * 0.90f, cy - 0.8f * s, cx + halfW * 0.90f, cy + 5.8f * s)
        paint.color = Color.rgb(0x09, 0x08, 0x09)
        canvas.drawRoundRect(rectF, 3.2f * s, 3.2f * s, paint)

        // 10. Signature full-width glowing LED tail-light blade + outer corner fangs
        // Outer volumetric glow halo (drawn inside generous rect so radial gradient fades cleanly to 0)
        paint.shader = RadialGradient(
            cx, cy + 2.6f * s, halfW * 1.18f,
            Color.argb((tailStrength * 140).toInt(), 0xE8, 0x5A, 0x3A),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(cx - halfW * 1.4f, cy - halfW * 1.2f, cx + halfW * 1.4f, cy + halfW * 1.25f, paint)
        paint.shader = null

        // Continuous glowing crimson-terracotta LED bar
        paint.color = Color.argb((170 + tailStrength * 85).toInt().coerceIn(0, 255), 0xF0, 0x5A, 0x3C)
        rectF.set(cx - halfW * 0.87f, cy + 1.1f * s, cx + halfW * 0.87f, cy + 4.1f * s)
        canvas.drawRoundRect(rectF, 1.8f * s, 1.8f * s, paint)

        // Flared outer signature light blades (left & right corners — Porsche/Taycan look)
        rectF.set(cx - halfW * 0.87f, cy + 0.0f * s, cx - halfW * 0.56f, cy + 5.0f * s)
        canvas.drawRoundRect(rectF, 2.2f * s, 2.2f * s, paint)
        rectF.set(cx + halfW * 0.56f, cy + 0.0f * s, cx + halfW * 0.87f, cy + 5.0f * s)
        canvas.drawRoundRect(rectF, 2.2f * s, 2.2f * s, paint)

        // Hot incandescent core filament across LED blade
        paint.color = Color.argb((195 + tailStrength * 60).toInt().coerceIn(0, 255), 0xFF, 0xE2, 0xD2)
        rectF.set(cx - halfW * 0.82f, cy + 1.9f * s, cx + halfW * 0.82f, cy + 3.2f * s)
        canvas.drawRoundRect(rectF, 1f * s, 1f * s, paint)

        // Subtle high-mount center brake strip under rear glass top edge (lights up brightly on approach!)
        paint.color = Color.argb(if (braking) 245 else (if (isArmed) 130 else 55), 0xFF, 0x7A, 0x58)
        rectF.set(cx - 10.5f * s, cy - 36.2f * s, cx + 10.5f * s, cy - 34.4f * s)
        canvas.drawRoundRect(rectF, 1f * s, 1f * s, paint)

        // 11. Subtle glowing alabaster side headlight wraps peeking past front corners
        paint.color = Color.argb(if (isArmed) 210 else 120, 0xF5, 0xF2, 0xEC)
        canvas.drawCircle(cx - halfW * 0.64f, cy - 37.8f * s, 2.0f * s, paint)
        canvas.drawCircle(cx + halfW * 0.64f, cy - 37.8f * s, 2.0f * s, paint)
    }

    companion object {
        private const val FRAME_DELAY_MS = 33L // ~30 fps smooth head-unit animation
        private val COLOR_BASALT = Color.rgb(0x12, 0x11, 0x10)
        private val COLOR_ROAD_NEAR = Color.rgb(0x1E, 0x1C, 0x1A)
        private val COLOR_ALABASTER = Color.rgb(0xF2, 0xEF, 0xEA)
    }
}
