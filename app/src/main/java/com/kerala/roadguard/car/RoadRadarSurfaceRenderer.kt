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
            COLOR_ROAD_FAR, COLOR_ROAD_NEAR,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, paint)
        paint.shader = null

        // Outer road shoulder hairlines
        strokePaint.color = Color.argb(95, 0xF2, 0xEF, 0xEA)
        strokePaint.strokeWidth = 2.4f
        canvas.drawLine(cx - roadHalfTop, horizonY, cx - roadHalfBottom, bottomY, strokePaint)
        canvas.drawLine(cx + roadHalfTop, horizonY, cx + roadHalfBottom, bottomY, strokePaint)

        // 3. Scrolling center dashed markings & subtle roadside guide ticks
        val dashCount = 7
        for (i in 0 until dashCount) {
            val dStart = ((i + roadPhase) / dashCount).coerceIn(0f, 1f)
            val dEnd = (dStart + 0.068f).coerceIn(0f, 1f)
            val y1 = RoadSceneMath.perspectiveY(dStart, horizonY, bottomY)
            val y2 = RoadSceneMath.perspectiveY(dEnd, horizonY, bottomY)
            val alpha = (28 + dStart * 120).toInt().coerceIn(0, 170)
            strokePaint.color = Color.argb(alpha, 0x9E, 0x98, 0x90)
            strokePaint.strokeWidth = 1.5f + dStart * 4.5f
            canvas.drawLine(cx, y1, cx, y2, strokePaint)

            // Subtle roadside reflector posts for unmistakable motion cues
            val hw = RoadSceneMath.roadHalfWidthAt(dStart, roadHalfTop, roadHalfBottom)
            val postAlpha = (20 + dStart * 130).toInt().coerceIn(0, 160)
            val postRadius = 1.5f + dStart * 3.8f
            paint.color = Color.argb(postAlpha, 0x9E, 0x98, 0x90)
            canvas.drawCircle(cx - hw - 10f * dStart, y1, postRadius, paint)
            canvas.drawCircle(cx + hw + 10f * dStart, y1, postRadius, paint)
        }

        // Car anchor position near bottom center of visible area
        val carBounce = if (state.isArmed) sin(animTimeSec * 8f) * 1.4f else 0f
        val carY = visible.bottom - vh * 0.17f + carBounce
        val carScale = (vw / 420f).coerceIn(0.68f, 1.32f)

        // 4. Soft headlight cones on the asphalt ahead of the car
        val hlTopY = RoadSceneMath.perspectiveY(0.32f, horizonY, bottomY)
        val hlHwTop = RoadSceneMath.roadHalfWidthAt(0.32f, roadHalfTop, roadHalfBottom) * 0.85f
        path.reset()
        path.moveTo(cx - 18f * carScale, carY - 22f * carScale)
        path.lineTo(cx - hlHwTop, hlTopY)
        path.lineTo(cx + hlHwTop, hlTopY)
        path.lineTo(cx + 18f * carScale, carY - 22f * carScale)
        path.close()
        paint.shader = LinearGradient(
            cx, carY - 22f * carScale, cx, hlTopY,
            Color.argb(if (state.isArmed) 52 else 28, 0xF2, 0xEF, 0xEA),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, paint)
        paint.shader = null

        // 5. Forward ±25° terracotta radar cone scanning ahead when armed
        if (state.isArmed) {
            val coneTopY = RoadSceneMath.perspectiveY(0.18f, horizonY, bottomY)
            val coneHw = RoadSceneMath.roadHalfWidthAt(0.18f, roadHalfTop, roadHalfBottom) * 1.15f
            val coneAlpha = (24 + (lightIntensity * 42).toInt()).coerceIn(24, 72)
            path.reset()
            path.moveTo(cx, carY - 28f * carScale)
            path.lineTo(cx - coneHw, coneTopY)
            path.lineTo(cx + coneHw, coneTopY)
            path.close()
            paint.shader = LinearGradient(
                cx, carY - 28f * carScale, cx, coneTopY,
                Color.argb(coneAlpha, 0xD4, 0x6A, 0x4C),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, paint)
            paint.shader = null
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

        // 7. Sleek minimalist vector vehicle cruising in lane
        drawCar(canvas, cx, carY, carScale, state.isArmed, lightIntensity)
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
        val cw = 26f * scale
        val ch = 36f * scale

        // Ground shadow
        paint.color = Color.argb(145, 0, 0, 0)
        rectF.set(cx - cw * 1.18f, cy - ch * 0.55f, cx + cw * 1.18f, cy + ch * 0.72f)
        canvas.drawOval(rectF, paint)

        // Sleek car body silhouette
        rectF.set(cx - cw, cy - ch, cx + cw, cy + ch * 0.55f)
        paint.color = COLOR_CAR_BODY
        canvas.drawRoundRect(rectF, 12f * scale, 12f * scale, paint)
        strokePaint.color = Color.argb(120, 0xF2, 0xEF, 0xEA)
        strokePaint.strokeWidth = 1.6f * scale
        canvas.drawRoundRect(rectF, 12f * scale, 12f * scale, strokePaint)

        // Dark tinted cabin glass / roof
        rectF.set(cx - cw * 0.72f, cy - ch * 0.58f, cx + cw * 0.72f, cy + ch * 0.18f)
        paint.color = COLOR_BASALT
        canvas.drawRoundRect(rectF, 7f * scale, 7f * scale, paint)

        // Glowing rear light bar (brighter when braking / camera approaching)
        val tailAlpha = if (lightIntensity > 0.2f) 255 else (if (isArmed) 220 else 130)
        paint.color = Color.argb(tailAlpha, 0xD4, 0x6A, 0x4C)
        rectF.set(cx - cw * 0.82f, cy + ch * 0.36f, cx + cw * 0.82f, cy + ch * 0.48f)
        canvas.drawRoundRect(rectF, 3f * scale, 3f * scale, paint)

        // Crisp tail-light glow halo
        paint.color = Color.argb((tailAlpha * 0.28f).toInt(), 0xD4, 0x6A, 0x4C)
        rectF.set(cx - cw * 1.05f, cy + ch * 0.28f, cx + cw * 1.05f, cy + ch * 0.62f)
        canvas.drawOval(rectF, paint)

        // Crisp front headlight tips
        paint.color = Color.argb(235, 0xF2, 0xEF, 0xEA)
        canvas.drawCircle(cx - cw * 0.65f, cy - ch * 0.90f, 2.8f * scale, paint)
        canvas.drawCircle(cx + cw * 0.65f, cy - ch * 0.90f, 2.8f * scale, paint)
    }

    companion object {
        private const val FRAME_DELAY_MS = 33L // ~30 fps smooth head-unit animation
        private val COLOR_BASALT = Color.rgb(0x12, 0x11, 0x10)
        private val COLOR_ROAD_FAR = Color.rgb(0x17, 0x16, 0x15)
        private val COLOR_ROAD_NEAR = Color.rgb(0x1E, 0x1C, 0x1A)
        private val COLOR_CAR_BODY = Color.rgb(0x2D, 0x2A, 0x27)
        private val COLOR_ALABASTER = Color.rgb(0xF2, 0xEF, 0xEA)
    }
}
