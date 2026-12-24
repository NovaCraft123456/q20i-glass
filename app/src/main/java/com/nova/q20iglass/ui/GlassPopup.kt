package com.nova.q20iglass.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nova.q20iglass.bluetooth.ConfirmationState
import com.nova.q20iglass.bluetooth.ConnectionPhase
import com.nova.q20iglass.bluetooth.DeviceState
import com.nova.q20iglass.data.AppSettings
import kotlinx.coroutines.delay

/**
 * Root of the Liquid Glass bottom sheet. The compact control panel occupies
 * 58% of usable height; the hidden 7-tap settings view expands to 94%.
 */
@Composable
fun GlassPopup(
    viewModel: Q20iViewModel,
    onFinish: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val state by viewModel.deviceState.collectAsStateWithLifecycle()
    val permissionGranted by viewModel.permissionGranted.collectAsStateWithLifecycle()
    val palette = remember(settings.themeIndex, settings.accentIndex) {
        GlassThemes.palette(settings.themeIndex, settings.accentIndex)
    }
    val context = LocalContext.current
    val haptics = remember(context) { Haptics(context) }

    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val sheetState = remember {
        MutableTransitionState(false).apply { targetState = true }
    }

    // Report completion only after the exit animation has fully finished.
    LaunchedEffect(sheetState.isIdle, sheetState.currentState) {
        if (sheetState.isIdle && !sheetState.currentState) {
            onFinish()
        }
    }

    val dismiss: () -> Unit = {
        if (sheetState.targetState) {
            sheetState.targetState = false
        }
    }

    BackHandler(enabled = true) {
        if (settingsOpen) {
            settingsOpen = false
        } else {
            dismiss()
        }
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (sheetState.targetState) 1f else 0f,
        animationSpec = tween(240),
        label = "scrimAlpha"
    )

    val configuration = LocalConfiguration.current
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val topInset = insets.calculateTopPadding()
    val bottomInset = insets.calculateBottomPadding()
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp
    val usableHeight = PopupMetrics.usableHeight(screenHeight, topInset, bottomInset)
    val sheetWidth = PopupMetrics.sheetWidth(screenWidth)
    val targetHeight = PopupMetrics.sheetHeight(usableHeight, settingsOpen)
    val sheetHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "sheetHeight"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim behind the sheet. Tapping empty space dismisses.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF030916).copy(alpha = 0.62f * scrimAlpha),
                            Color(0xFF08162B).copy(alpha = 0.50f * scrimAlpha),
                            Color(0xFF0D1730).copy(alpha = 0.58f * scrimAlpha)
                        )
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = dismiss
                )
        )

        AnimatedVisibility(
            visibleState = sheetState,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { fullHeight -> fullHeight + 80 }
            ) + fadeIn(animationSpec = tween(180)),
            exit = slideOutVertically(
                animationSpec = tween(230),
                targetOffsetY = { fullHeight -> fullHeight + 80 }
            ) + fadeOut(animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomInset + 8.dp)
                .width(sheetWidth)
                .height(sheetHeight)
        ) {
            val shape = RoundedCornerShape(PopupMetrics.SheetCorner)
            val glow = settings.glowIntensity.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = 26.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = palette.accent.copy(alpha = 0.45f * glow),
                        spotColor = Color(0xFF030916).copy(alpha = 0.55f)
                    )
                    .clip(shape)
                    .background(glassBackgroundBrush(palette, settings.glassOpacity))
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = if (palette.isDark) 0.42f else 0.88f),
                                palette.border.copy(alpha = 0.55f),
                                palette.accent.copy(alpha = 0.22f + 0.38f * glow),
                                Color.White.copy(alpha = if (palette.isDark) 0.20f else 0.55f)
                            ),
                            start = Offset.Zero,
                            end = Offset(900f, 1500f)
                        ),
                        shape = shape
                    )
                    // Consume taps inside the sheet so they never reach the scrim.
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                // Top glass sheen line.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (palette.isDark) 0.38f else 0.82f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                CompositionLocalProvider(LocalGlassPalette provides palette) {
                    AnimatedContent(
                        targetState = settingsOpen,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(190, delayMillis = 60)) togetherWith
                                fadeOut(animationSpec = tween(130))
                        },
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                        label = "sheetContent"
                    ) { showSettings ->
                        if (showSettings) {
                            HiddenSettings(
                                viewModel = viewModel,
                                settings = settings,
                                onBack = {
                                    haptics.tick(settings.hapticFeedback)
                                    settingsOpen = false
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            MainPopupContent(
                                settings = settings,
                                state = state,
                                permissionGranted = permissionGranted,
                                haptics = haptics,
                                onOpenHiddenSettings = {
                                    haptics.heavy(settings.hapticFeedback)
                                    settingsOpen = true
                                },
                                onDismiss = dismiss,
                                onRequestBluetoothPermission = onRequestBluetoothPermission,
                                onModeSelected = { mode -> viewModel.selectAmbientMode(mode) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainPopupContent(
    settings: AppSettings,
    state: DeviceState,
    permissionGranted: Boolean,
    haptics: Haptics,
    onOpenHiddenSettings: () -> Unit,
    onDismiss: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onModeSelected: (com.nova.q20iglass.bluetooth.AmbientMode) -> Unit
) {
    val p = LocalGlassPalette.current
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(3400)
            notice = null
        }
    }

    val selectedMode = state.requestedMode ?: state.confirmedMode
        ?: com.nova.q20iglass.bluetooth.AmbientMode.ANC

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)
    ) {
        // Header: 7-tap headphone icon, title, connection pill, close.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HiddenSettingsTapTarget(
                onSevenTaps = onOpenHiddenSettings,
                hapticEnabled = settings.hapticFeedback,
                haptics = haptics
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.deviceName,
                    color = p.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append(if (permissionGranted) "Q20i Glass" else "Bluetooth access needed")
                    if (settings.batteryDisplay && state.batteryPercent != null) {
                        append(" · Battery ").append(state.batteryPercent).append('%')
                    }
                }
                Text(
                    text = subtitle,
                    color = p.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            ConnectionPill(
                connected = state.isConnected,
                connecting = state.phase == ConnectionPhase.CONNECTING,
                needsPermission = !permissionGranted || state.phase == ConnectionPhase.PERMISSION_REQUIRED
            )
            Spacer(Modifier.width(7.dp))
            GlassCircleButton(
                onClick = onDismiss,
                size = 34.dp,
                contentDescription = "Close Q20i Glass"
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = null,
                    tint = p.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Headphone stage. Weight lets it breathe on tall phones and shrink on small ones.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 88.dp)
        ) {
            HeadphoneRenderer(
                modifier = Modifier.fillMaxSize(),
                autoRotate = settings.autoRotate,
                fingerRotation = settings.fingerRotation,
                animationSpeed = settings.animationSpeed,
                glowIntensity = settings.glowIntensity,
                accent = p.accent
            )
            if (!permissionGranted || state.phase == ConnectionPhase.PERMISSION_REQUIRED) {
                GlassPillButton(
                    text = "Grant Bluetooth",
                    icon = Icons.Rounded.Bluetooth,
                    accent = true,
                    compact = true,
                    onClick = onRequestBluetoothPermission,
                    modifier = Modifier.align(Alignment.TopEnd)
                )
            }
        }

        // Status / inline notice line.
        val statusLine = notice ?: state.statusMessage ?: when {
            state.isConnected -> "Connected. Mode changes are confirmed by the headset."
            state.phase == ConnectionPhase.CONNECTING -> "Opening RFCOMM link…"
            state.phase == ConnectionPhase.TARGET_NOT_FOUND -> "Pair your Q20i in Bluetooth settings first."
            state.phase == ConnectionPhase.FAILED -> "Could not open the Q20i RFCOMM link."
            state.phase == ConnectionPhase.PERMISSION_REQUIRED -> "Allow Nearby devices access to control the Q20i."
            else -> "Not connected. Open while the Q20i is nearby and paired."
        }
        val statusColor = when {
            notice != null -> p.accent
            state.isConnected && state.commandState == ConfirmationState.FAILED -> Color(0xFFB42318)
            state.isConnected -> p.textSecondary
            else -> p.textSecondary
        }
        Text(
            text = statusLine,
            color = statusColor,
            fontSize = 10.sp,
            fontWeight = if (notice != null) FontWeight.SemiBold else FontWeight.Normal,
            lineHeight = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 5.dp)
        )

        AmbientModeScrubber(
            selectedMode = selectedMode,
            onModeSelected = onModeSelected,
            hapticEnabled = settings.hapticFeedback
        )

        Spacer(Modifier.height(9.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EchoMusicPill(
                onMessage = { notice = it },
                modifier = Modifier.width(126.dp)
            )
            Spacer(Modifier.width(8.dp))
            SystemVolumeControl(
                onMessage = { notice = it },
                hapticEnabled = settings.hapticFeedback,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HiddenSettingsTapTarget(
    onSevenTaps: () -> Unit,
    hapticEnabled: Boolean,
    haptics: Haptics
) {
    val p = LocalGlassPalette.current
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapAt by remember { mutableLongStateOf(0L) }
    val latestOnSevenTaps by rememberUpdatedState(onSevenTaps)
    val latestHapticEnabled by rememberUpdatedState(hapticEnabled)

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (p.isDark) 0.13f else 0.48f))
            .border(1.dp, p.border.copy(alpha = 0.72f), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures { _ ->
                    val now = android.os.SystemClock.elapsedRealtime()
                    tapCount = if (now - lastTapAt > 1800L) 1 else tapCount + 1
                    lastTapAt = now
                    if (tapCount >= 7) {
                        tapCount = 0
                        lastTapAt = 0L
                        latestOnSevenTaps()
                    } else {
                        haptics.tick(latestHapticEnabled)
                    }
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = "Soundcore Q20i headphones"
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Headphones,
            contentDescription = null,
            tint = p.accent,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun ConnectionPill(
    connected: Boolean,
    connecting: Boolean,
    needsPermission: Boolean,
    modifier: Modifier = Modifier
) {
    val p = LocalGlassPalette.current
    val background by animateColorAsState(
        targetValue = when {
            connected -> Color(0xFF18A957)
            connecting -> p.accent.copy(alpha = 0.92f)
            needsPermission -> Color(0xFFD97706)
            else -> if (p.isDark) Color.White.copy(alpha = 0.13f) else Color(0xFF48628A).copy(alpha = 0.20f)
        },
        animationSpec = tween(240),
        label = "connectionPillBackground"
    )
    val label = when {
        connected -> "Connected"
        connecting -> "Connecting"
        needsPermission -> "Permission"
        else -> "Not connected"
    }
    val fg = when {
        connected -> Color.White
        connecting -> if (p.accent.luminance() > 0.52f) Color(0xFF06172E) else Color.White
        needsPermission -> Color.White
        else -> p.textSecondary
    }
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.dp, Color.White.copy(alpha = if (connected) 0.38f else 0.24f), shape)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(fg.copy(alpha = 0.95f))
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

