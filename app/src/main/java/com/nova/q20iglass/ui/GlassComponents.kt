package com.nova.q20iglass.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import kotlin.math.max
import kotlin.math.roundToInt

fun glassBackgroundBrush(palette: GlassPalette, opacity: Float): Brush {
    val alpha = opacity.coerceIn(0.45f, 1f)
    return Brush.linearGradient(
        colors = listOf(
            palette.glassTop.copy(alpha = (if (palette.isDark) 0.94f else 0.90f) * alpha),
            palette.glassMid.copy(alpha = (if (palette.isDark) 0.92f else 0.82f) * alpha),
            palette.glassBottom.copy(alpha = (if (palette.isDark) 0.96f else 0.88f) * alpha)
        ),
        start = Offset.Zero,
        end = Offset(900f, 1500f)
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 22.dp,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGlassPalette.current
    val shape = RoundedCornerShape(corner)
    val fill = if (p.isDark) Color.White.copy(alpha = 0.075f) else Color.White.copy(alpha = 0.36f)
    Column(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        p.border.copy(alpha = p.border.alpha * 0.9f),
                        Color.White.copy(alpha = if (p.isDark) 0.10f else 0.34f),
                        p.border.copy(alpha = 0.20f)
                    )
                ),
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    contentDescription: String? = null,
    tint: Color = LocalGlassPalette.current.textPrimary,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalGlassPalette.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (p.isDark) 0.12f else 0.46f))
            .border(1.dp, p.border.copy(alpha = 0.7f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides tint
        ) {
            content()
        }
    }
}

@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false
) {
    val p = LocalGlassPalette.current
    val shape = RoundedCornerShape(50)
    val bgBrush = if (accent) {
        Brush.horizontalGradient(
            listOf(p.accent.copy(alpha = 0.94f), p.accent.copy(alpha = 0.76f))
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                Color.White.copy(alpha = if (p.isDark) 0.14f else 0.50f),
                Color.White.copy(alpha = if (p.isDark) 0.08f else 0.30f)
            )
        )
    }
    val fg = if (accent) {
        if (p.accent.luminance() > 0.52f) Color(0xFF06172E) else Color.White
    } else p.textPrimary
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .height(if (compact) 36.dp else 42.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, if (accent) Color.White.copy(alpha = 0.35f) else p.border.copy(alpha = 0.7f), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = if (compact) 12.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (compact) 15.dp else 17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            color = fg,
            fontSize = if (compact) 12.sp else 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val p = LocalGlassPalette.current
    val track by animateColorAsState(
        targetValue = if (checked) p.accent else if (p.isDark) Color.White.copy(alpha = 0.18f) else Color(0xFF87A2C9).copy(alpha = 0.42f),
        animationSpec = tween(180),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = tween(180),
        label = "switchThumb"
    )
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 28.dp)
            .alpha(if (enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(50))
            .background(track)
            .border(1.dp, p.border.copy(alpha = 0.62f), RoundedCornerShape(50))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(2.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
        )
    }
}

/**
 * Scrubbable glass slider. Updates continuously while dragging and reaches
 * both range endpoints thanks to a thumb-radius inset.
 */
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    accent: Color = LocalGlassPalette.current.accent,
    contentDescription: String? = null,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val p = LocalGlassPalette.current
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val latestRange by rememberUpdatedState(valueRange)
    val trackColor = if (p.isDark) Color.White.copy(alpha = 0.18f) else Color(0xFF6D88B2).copy(alpha = 0.28f)

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics(mergeDescendants = true) {
                        this.contentDescription = contentDescription
                        progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
                    }
                } else Modifier
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .pointerInput(enabled, valueRange) {
                    if (!enabled) return@pointerInput
                    val padPx = 10.dp.toPx()
                    fun valueAt(x: Float): Float {
                        val min = latestRange.start
                        val span = latestRange.endInclusive - min
                        val usable = (size.width - padPx * 2f).coerceAtLeast(1f)
                        val fraction = ((x - padPx) / usable).coerceIn(0f, 1f)
                        return min + fraction * span
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        latestOnValueChange(valueAt(down.position.x))
                        down.consume()
                        drag(down.id) { change ->
                            change.consume()
                            latestOnValueChange(valueAt(change.position.x))
                        }
                        latestOnFinished?.invoke()
                    }
                }
        ) {
            val pad = 10.dp.toPx()
            val trackHeight = 8.dp.toPx()
            val usable = (size.width - pad * 2f).coerceAtLeast(1f)
            val span = valueRange.endInclusive - valueRange.start
            val fraction = if (span <= 0f) 0f else ((value - valueRange.start) / span).coerceIn(0f, 1f)
            val centerY = size.height / 2f
            val thumbX = pad + usable * fraction
            val trackTop = centerY - trackHeight / 2f

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(pad, trackTop),
                size = Size(usable, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f)
            )
            if (thumbX > pad + 0.5f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(accent.copy(alpha = 0.72f), accent),
                        startX = pad,
                        endX = max(pad + 1f, thumbX)
                    ),
                    topLeft = Offset(pad, trackTop),
                    size = Size(thumbX - pad, trackHeight),
                    cornerRadius = CornerRadius(trackHeight / 2f)
                )
            }
            // Soft shadow under the glass thumb.
            drawCircle(
                color = Color(0xFF0B1B3A).copy(alpha = 0.20f),
                radius = 11.dp.toPx(),
                center = Offset(thumbX, centerY + 2.dp.toPx())
            )
            drawCircle(
                color = Color.White,
                radius = 10.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = accent.copy(alpha = 0.88f),
                radius = 5.2.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = 9.dp.toPx(),
                center = Offset(thumbX, centerY),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
            )
            // Small specular tick at the end of the track.
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = 2.2.dp.toPx(),
                center = Offset(size.width - pad, centerY),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
            )
        }
    }
}

@Composable
fun LabeledGlassSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val p = LocalGlassPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = p.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        GlassSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            accent = p.accent,
            contentDescription = label,
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    tint: Color = LocalGlassPalette.current.textPrimary,
    contentDescription: String? = null
) {
    val p = LocalGlassPalette.current
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (p.isDark) 0.12f else 0.46f))
            .border(1.dp, p.border.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier, size: Dp = 7.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun SmallLabel(text: String, modifier: Modifier = Modifier, color: Color = LocalGlassPalette.current.textSecondary) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp
    )
}

@Composable
fun GlassDivider(modifier: Modifier = Modifier) {
    val p = LocalGlassPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, p.border.copy(alpha = 0.55f), Color.Transparent)
                )
            )
    )
}

fun Float.asPercent(): String = "${(this.coerceIn(0f, 1f) * 100f).roundToInt()}%"
