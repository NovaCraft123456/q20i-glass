package com.nova.q20iglass.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Original Canvas render of matte-black over-ear headphones in the Q20i spirit.
 * No product photos or third-party art are bundled. Drag horizontally to rotate;
 * on release, angular velocity eases back into the auto-spin.
 */
@Composable
fun HeadphoneRenderer(
    modifier: Modifier = Modifier,
    autoRotate: Boolean,
    fingerRotation: Boolean,
    animationSpeed: Int,
    glowIntensity: Float,
    accent: Color
) {
    val palette = LocalGlassPalette.current
    var rotation by remember { mutableFloatStateOf(-18f) }
    val speed = when (animationSpeed) {
        0 -> 0.55f
        2 -> 1.6f
        else -> 1f
    }
    var angularVelocity by remember { mutableFloatStateOf(if (autoRotate) BASE_AUTO_SPEED * speed else 0f) }
    var dragging by remember { mutableStateOf(false) }
    val tracker = remember { VelocityTracker() }

    LaunchedEffect(autoRotate, speed) {
        var lastFrameNanos = 0L
        while (isActive) {
            withFrameNanos { now ->
                if (lastFrameNanos != 0L) {
                    val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (!dragging) {
                        val target = if (autoRotate) BASE_AUTO_SPEED * speed else 0f
                        val blend = 1f - exp(-dt / RESUME_TIME_CONSTANT)
                        angularVelocity += (target - angularVelocity) * blend
                        if (abs(angularVelocity) < 0.01f) angularVelocity = 0f
                        rotation = (rotation + angularVelocity * dt) % 360f
                    }
                }
                lastFrameNanos = now
            }
        }
    }

    Canvas(
        modifier = modifier
            .semantics {
                contentDescription = "Soundcore Q20i headphones, shown in 3D. Drag horizontally to rotate."
            }
            .pointerInput(fingerRotation) {
                if (!fingerRotation) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragging = true
                    angularVelocity = 0f
                    tracker.resetTracking()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var lastPosition = down.position
                    var moved = false
                    try {
                        drag(down.id) { change ->
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val dx = change.position.x - lastPosition.x
                            lastPosition = change.position
                            rotation = (rotation + dx * ROTATION_DEG_PER_PX) % 360f
                            moved = true
                            change.consume()
                        }
                        if (moved) {
                            val velocity = tracker.calculateVelocity().x * ROTATION_DEG_PER_PX
                            angularVelocity = velocity.coerceIn(-MAX_FLING_DEG_PER_SEC, MAX_FLING_DEG_PER_SEC)
                        }
                    } finally {
                        dragging = false
                    }
                }
            }
    ) {
        drawQ20iScene(
            yawDegrees = rotation,
            accent = accent,
            glowIntensity = glowIntensity,
            isDark = palette.isDark
        )
    }
}

private fun DrawScope.drawQ20iScene(
    yawDegrees: Float,
    accent: Color,
    glowIntensity: Float,
    isDark: Boolean
) {
    val w = size.width
    val h = size.height
    val scale = min(w / 320f, h / 226f) * 0.94f
    val ox = w / 2f
    val oy = h * 0.525f
    val glow = glowIntensity.coerceIn(0f, 1f)
    val rad = Math.toRadians(yawDegrees.toDouble()).toFloat()
    val c = cos(rad)
    val sn = sin(rad)
    val absC = abs(c)
    val absS = abs(sn)

    // Ambient glow behind the product.
    val auraCenter = Offset(ox, oy + 4f * scale)
    val auraRadius = 128f * scale
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = (0.16f + 0.30f * glow) * if (isDark) 0.9f else 1f),
                accent.copy(alpha = (0.06f + 0.12f * glow)),
                Color.Transparent
            ),
            center = auraCenter,
            radius = auraRadius
        ),
        radius = auraRadius,
        center = auraCenter
    )

    // Glass stage ring beneath the headphones.
    val floorY = oy + 98f * scale
    drawOval(
        color = Color(0xFF07142C).copy(alpha = 0.18f),
        topLeft = Offset(ox - 92f * scale, floorY - 10f * scale),
        size = Size(184f * scale, 28f * scale)
    )
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = 0.34f + 0.28f * glow),
                accent.copy(alpha = 0.10f),
                Color.Transparent
            ),
            center = Offset(ox, floorY),
            radius = 104f * scale
        ),
        topLeft = Offset(ox - 102f * scale, floorY - 22f * scale),
        size = Size(204f * scale, 44f * scale)
    )
    drawOval(
        color = Color.White.copy(alpha = 0.58f),
        topLeft = Offset(ox - 92f * scale, floorY - 10f * scale),
        size = Size(184f * scale, 22f * scale),
        style = Stroke(width = 1.4f * scale)
    )
    drawOval(
        color = accent.copy(alpha = 0.55f),
        topLeft = Offset(ox - 70f * scale, floorY - 7f * scale),
        size = Size(140f * scale, 15f * scale),
        style = Stroke(width = 1.1f * scale)
    )

    // Projected 3D placement.
    val cupCenterY = oy + 30f * scale
    val cupRy = 56f * scale
    val cupRx = (30f + 25f * absS) * scale
    val leftX = ox - 80f * scale * c
    val rightX = ox + 80f * scale * c
    val leftDepth = sn      // z' = -x*sin(yaw), with x = -80
    val rightDepth = -sn
    val leftNear = leftDepth >= rightDepth
    val leftDir = if (leftX <= ox) 1f else -1f
    val rightDir = if (rightX <= ox) 1f else -1f

    fun drawCup(cx: Float, innerDir: Float, depth: Float, near: Boolean) {
        val farness = if (near) 1f else (0.80f + 0.16f * (1f - abs(depth))).coerceIn(0.78f, 1f)
        drawEarcup(
            cx = cx,
            cy = cupCenterY,
            rx = cupRx,
            ry = cupRy,
            scale = scale,
            alpha = if (near) 1f else 0.82f,
            innerDir = innerDir,
            accent = accent,
            faceVisibility = absS
        )
        // Subtle depth veil for the rear cup; draw after the cup body.
        if (!near) {
            drawOval(
                color = Color(0xFF050912).copy(alpha = 0.20f * farness),
                topLeft = Offset(cx - cupRx, cupCenterY - cupRy),
                size = Size(cupRx * 2f, cupRy * 2f)
            )
        }
    }

    // Far cup -> headband -> near cup gives a convincing turntable occlusion order.
    if (leftNear) {
        drawCup(rightX, rightDir, rightDepth, near = false)
        drawHeadband(lx = leftX, rx = rightX, ox = ox, oy = oy, cupY = cupCenterY, cupRy = cupRy, c = c, scale = scale, accent = accent)
        drawCup(leftX, leftDir, leftDepth, near = true)
        drawHinge(leftX, cupCenterY - cupRy - 4f * scale, cupCenterY - cupRy + 6f * scale, scale)
    } else {
        drawCup(leftX, leftDir, leftDepth, near = false)
        drawHeadband(lx = leftX, rx = rightX, ox = ox, oy = oy, cupY = cupCenterY, cupRy = cupRy, c = c, scale = scale, accent = accent)
        drawCup(rightX, rightDir, rightDepth, near = true)
        drawHinge(rightX, cupCenterY - cupRy - 4f * scale, cupCenterY - cupRy + 6f * scale, scale)
    }
}

private fun DrawScope.drawHeadband(
    lx: Float,
    rx: Float,
    ox: Float,
    oy: Float,
    cupY: Float,
    cupRy: Float,
    c: Float,
    scale: Float,
    accent: Color
) {
    val endY = cupY - cupRy - 4f * scale
    val topY = oy - 112f * scale
    val path = Path().apply {
        moveTo(lx, endY)
        cubicTo(
            lx, endY - 62f * scale,
            ox - 42f * scale * c, topY,
            ox, topY
        )
        cubicTo(
            ox + 42f * scale * c, topY,
            rx, endY - 62f * scale,
            rx, endY
        )
    }
    // Soft shadow below the band.
    drawPath(
        path = path,
        color = Color(0xFF07142C).copy(alpha = 0.16f),
        style = Stroke(width = 28f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Outer matte shell.
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF465066), Color(0xFF1A1F2A), Color(0xFF090B10)),
            startY = topY,
            endY = endY
        ),
        style = Stroke(width = 25f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Inner cushion band.
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF3B455A), Color(0xFF202633), Color(0xFF0D1016)),
            startY = topY,
            endY = endY
        ),
        style = Stroke(width = 15f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Specular ridge.
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.30f),
        style = Stroke(width = 1.8f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Accent rim bounce near the crown.
    drawPath(
        path = Path().apply {
            moveTo(ox - 30f * scale * abs(c.coerceAtLeast(0f)), topY + 13f * scale)
            quadraticBezierTo(
                ox, topY + 18f * scale,
                ox + 30f * scale * abs(c.coerceAtLeast(0f)), topY + 13f * scale
            )
        },
        color = accent.copy(alpha = 0.24f),
        style = Stroke(width = 1.4f * scale, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawHinge(x: Float, fromY: Float, toY: Float, scale: Float) {
    drawLine(
        color = Color(0xFF11141C),
        start = Offset(x, fromY),
        end = Offset(x, toY + 4f * scale),
        strokeWidth = 9f * scale,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xFF566176).copy(alpha = 0.65f),
        start = Offset(x - 1.6f * scale, fromY + 1f * scale),
        end = Offset(x - 1.6f * scale, toY + 1f * scale),
        strokeWidth = 2f * scale,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color(0xFF232936),
        radius = 5.4f * scale,
        center = Offset(x, toY + 1f * scale)
    )
    drawCircle(
        color = Color(0xFF7B879D).copy(alpha = 0.55f),
        radius = 5.4f * scale,
        center = Offset(x, toY + 1f * scale),
        style = Stroke(width = 1.4f * scale)
    )
}

private fun DrawScope.drawEarcup(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    scale: Float,
    alpha: Float,
    innerDir: Float,
    accent: Color,
    faceVisibility: Float
) {
    // Contact shadow.
    drawOval(
        color = Color(0xFF04070E).copy(alpha = 0.26f * alpha),
        topLeft = Offset(cx - rx * 1.02f + 3f * scale, cy - ry * 1.02f + 6f * scale),
        size = Size(rx * 2.06f, ry * 2.08f)
    )

    // Outer shell.
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF485369).copy(alpha = alpha),
                Color(0xFF232936).copy(alpha = alpha),
                Color(0xFF0A0C11).copy(alpha = alpha)
            ),
            startY = cy - ry,
            endY = cy + ry
        ),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f)
    )
    // Shell edge highlight with a hint of theme accent.
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.42f * alpha),
                Color.White.copy(alpha = 0.05f * alpha),
                accent.copy(alpha = 0.30f * alpha)
            ),
            start = Offset(cx - rx, cy - ry),
            end = Offset(cx + rx, cy + ry)
        ),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(width = 2.2f * scale)
    )

    // Recessed outer face plate.
    val faceRx = rx * 0.68f
    val faceRy = ry * 0.77f
    val faceCx = cx - innerDir * rx * 0.07f
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF333B4C).copy(alpha = alpha),
                Color(0xFF171B25).copy(alpha = alpha),
                Color(0xFF0B0D13).copy(alpha = alpha)
            ),
            startY = cy - faceRy,
            endY = cy + faceRy
        ),
        topLeft = Offset(faceCx - faceRx, cy - faceRy),
        size = Size(faceRx * 2f, faceRy * 2f)
    )
    drawOval(
        color = Color(0xFF8491AA).copy(alpha = 0.26f * alpha),
        topLeft = Offset(faceCx - faceRx, cy - faceRy),
        size = Size(faceRx * 2f, faceRy * 2f),
        style = Stroke(width = 1.3f * scale)
    )

    // Ear cushion on the inward-facing side. It protrudes slightly beyond the shell.
    val cushionAlpha = (0.25f + 0.75f * faceVisibility).coerceIn(0f, 1f) * alpha
    val cushionCx = cx + innerDir * rx * 0.40f
    val cushionRx = rx * 0.58f
    val cushionRy = ry * 0.94f
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF272D3A).copy(alpha = 0.96f * cushionAlpha),
                Color(0xFF0C0F16).copy(alpha = 0.98f * cushionAlpha),
                Color(0xFF040609).copy(alpha = 0.99f * cushionAlpha)
            ),
            startY = cy - cushionRy,
            endY = cy + cushionRy
        ),
        topLeft = Offset(cushionCx - cushionRx, cy + 1.5f * scale - cushionRy),
        size = Size(cushionRx * 2f, cushionRy * 2f)
    )
    drawOval(
        color = Color(0xFF606D84).copy(alpha = 0.44f * cushionAlpha),
        topLeft = Offset(cushionCx - cushionRx, cy + 1.5f * scale - cushionRy),
        size = Size(cushionRx * 2f, cushionRy * 2f),
        style = Stroke(width = 1.8f * scale)
    )
    drawOval(
        color = Color(0xFF020306).copy(alpha = 0.72f * cushionAlpha),
        topLeft = Offset(cushionCx - cushionRx * 0.58f, cy + 2f * scale - cushionRy * 0.70f),
        size = Size(cushionRx * 1.16f, cushionRy * 1.40f)
    )

    // Soundcore-style "d" monogram, visible on the exposed face plate.
    val logoAlpha = (0.20f + 0.62f * faceVisibility) * alpha
    val logoX = faceCx - innerDir * rx * 0.04f
    val logoY = cy + 2f * scale
    val logoStroke = Stroke(width = 2.1f * scale, cap = StrokeCap.Round)
    drawCircle(
        color = Color(0xFFD6DEEC).copy(alpha = logoAlpha),
        radius = 6f * scale,
        center = Offset(logoX - 1.5f * scale, logoY),
        style = logoStroke
    )
    drawLine(
        color = Color(0xFFD6DEEC).copy(alpha = logoAlpha),
        start = Offset(logoX + 4.5f * scale, logoY - 10f * scale),
        end = Offset(logoX + 4.5f * scale, logoY + 6.5f * scale),
        strokeWidth = 2.1f * scale,
        cap = StrokeCap.Round
    )

    // Tiny soft rim reflection on the top-left of the cup.
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.24f * alpha), Color.Transparent),
            center = Offset(cx - rx * 0.34f, cy - ry * 0.55f),
            radius = rx * 0.75f
        ),
        topLeft = Offset(cx - rx * 0.82f, cy - ry * 0.86f),
        size = Size(rx * 0.9f, ry * 0.62f)
    )
}

private const val BASE_AUTO_SPEED = 22f
private const val ROTATION_DEG_PER_PX = 0.55f
private const val MAX_FLING_DEG_PER_SEC = 760f
private const val RESUME_TIME_CONSTANT = 0.55f
