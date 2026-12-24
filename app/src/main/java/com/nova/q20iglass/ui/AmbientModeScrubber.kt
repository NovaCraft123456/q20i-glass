package com.nova.q20iglass.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nova.q20iglass.bluetooth.AmbientMode
import kotlin.math.roundToInt

private fun iconFor(mode: AmbientMode): ImageVector = when (mode) {
    AmbientMode.ANC -> Icons.Rounded.NoiseControlOff
    AmbientMode.NORMAL -> Icons.Rounded.Waves
    AmbientMode.TRANSPARENCY -> Icons.Rounded.Hearing
}

/**
 * Three-stop scrubbable glass slider in UI order: ANC, Normal, Transparency.
 * The highlight follows the finger continuously; a mode command is emitted
 * once on release (and only when the stop changed). Haptic ticks fire when
 * crossing a stop. The protocol/wire codes stay inside AmbientMode.
 */
@Composable
fun AmbientModeScrubber(
    selectedMode: AmbientMode,
    onModeSelected: (AmbientMode) -> Unit,
    modifier: Modifier = Modifier,
    hapticEnabled: Boolean = true
) {
    val p = LocalGlassPalette.current
    val context = LocalContext.current
    val haptics = remember(context) { Haptics(context) }
    val selectedIndex = selectedMode.scrubIndex
    val latestOnModeSelected by rememberUpdatedState(onModeSelected)
    val latestHapticEnabled by rememberUpdatedState(hapticEnabled)
    val latestSelectedMode by rememberUpdatedState(selectedMode)

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var restingTarget by remember { mutableFloatStateOf(selectedIndex.toFloat()) }

    LaunchedEffect(selectedIndex) {
        if (!dragging) restingTarget = selectedIndex.toFloat()
    }

    val animatedFraction by animateFloatAsState(
        targetValue = if (dragging) dragFraction else restingTarget,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ambientScrubber"
    )
    val activeIndex = animatedFraction.roundToInt().coerceIn(0, AmbientMode.SCRUB_ORDER.lastIndex)
    val activeContent = if (p.accent.luminance() > 0.52f) Color(0xFF06172E) else Color.White
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (p.isDark) 0.13f else 0.52f),
                        Color.White.copy(alpha = if (p.isDark) 0.06f else 0.24f)
                    )
                )
            )
            .border(1.dp, p.border.copy(alpha = 0.75f), shape)
            .semantics { contentDescription = "Ambient mode control, currently ${selectedMode.label}" }
            .pointerInput(selectedMode, hapticEnabled) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val padPx = 4.dp.toPx()
                    val cellWidth = (size.width - padPx * 2f).coerceAtLeast(1f) / 3f
                    fun fractionAt(x: Float): Float =
                        ((x - padPx) / cellWidth - 0.5f).coerceIn(0f, 2f)

                    dragging = true
                    dragFraction = fractionAt(down.position.x)
                    var lastTickIndex = dragFraction.roundToInt()
                    haptics.tick(latestHapticEnabled)
                    down.consume()
                    try {
                        drag(down.id) { change ->
                            change.consume()
                            val next = fractionAt(change.position.x)
                            dragFraction = next
                            val tickIndex = next.roundToInt()
                            if (tickIndex != lastTickIndex) {
                                lastTickIndex = tickIndex
                                haptics.tick(latestHapticEnabled)
                            }
                        }
                        val targetIndex = dragFraction.roundToInt().coerceIn(0, 2)
                        restingTarget = targetIndex.toFloat()
                        dragging = false
                        val targetMode = AmbientMode.fromScrubIndex(targetIndex)
                        if (targetMode != latestSelectedMode) {
                            haptics.click(latestHapticEnabled)
                            latestOnModeSelected(targetMode)
                        } else {
                            haptics.tick(latestHapticEnabled)
                        }
                    } finally {
                        dragging = false
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 4.dp.toPx()
            val innerHeight = size.height - pad * 2f
            val cellWidth = (size.width - pad * 2f) / 3f
            // Faint stop dividers.
            for (divider in 1..2) {
                val x = pad + cellWidth * divider
                drawLine(
                    color = p.textSecondary.copy(alpha = 0.20f),
                    start = Offset(x, pad + innerHeight * 0.26f),
                    end = Offset(x, pad + innerHeight * 0.74f),
                    strokeWidth = 1.dp.toPx()
                )
            }
            // Liquid glass selection thumb centred under the active stop.
            val centerX = pad + cellWidth * (animatedFraction + 0.5f)
            val thumbLeft = (centerX - cellWidth / 2f).coerceIn(pad, size.width - pad - cellWidth)
            drawRoundRect(
                color = Color(0xFF0B1B3A).copy(alpha = 0.16f),
                topLeft = Offset(thumbLeft, pad + 2.dp.toPx()),
                size = Size(cellWidth, innerHeight),
                cornerRadius = CornerRadius(innerHeight / 2f)
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        p.accent.copy(alpha = 0.96f),
                        p.accent.copy(alpha = 0.76f)
                    )
                ),
                topLeft = Offset(thumbLeft, pad),
                size = Size(cellWidth, innerHeight),
                cornerRadius = CornerRadius(innerHeight / 2f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.58f),
                topLeft = Offset(thumbLeft, pad),
                size = Size(cellWidth, innerHeight),
                cornerRadius = CornerRadius(innerHeight / 2f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AmbientMode.SCRUB_ORDER.forEachIndexed { index, mode ->
                val active = index == activeIndex
                val contentColor = if (active) activeContent else p.textSecondary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = iconFor(mode),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = mode.label,
                        color = contentColor,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
