package com.nova.q20iglass.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nova.q20iglass.audio.ReverbPreset
import com.nova.q20iglass.audio.StereoMode
import com.nova.q20iglass.bluetooth.ConnectionPhase
import com.nova.q20iglass.data.AppSettings
import com.nova.q20iglass.data.PresetRepository
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private enum class SettingsTab(val title: String) {
    APPEARANCE("Appearance"),
    AUDIO("Audio"),
    PRESETS("Presets"),
    ADVANCED("Advanced")
}

/**
 * Hidden settings reached only by tapping the headphone icon seven times.
 * There is deliberately no popup-size control and no visible settings button
 * in the main popup.
 */
@Composable
fun HiddenSettings(
    viewModel: Q20iViewModel,
    settings: AppSettings,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalGlassPalette.current
    val context = LocalContext.current
    val haptics = remember(context) { Haptics(context) }
    var selectedTab by rememberSaveable { mutableStateOf(SettingsTab.APPEARANCE) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    val tap: () -> Unit = { haptics.tick(settings.hapticFeedback) }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassCircleButton(
                onClick = {
                    tap()
                    onBack()
                },
                size = 34.dp,
                contentDescription = "Back to Q20i controls"
            ) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Q20i Glass Settings",
                    color = p.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Hidden panel · changes save on this device",
                    color = p.textSecondary,
                    fontSize = 10.sp
                )
            }
            GlassCircleButton(
                onClick = onBack,
                size = 34.dp,
                contentDescription = "Close settings"
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            SettingsTab.entries.forEach { tab ->
                val active = tab == selectedTab
                val shape = RoundedCornerShape(50)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(
                            if (active) p.accent else Color.White.copy(alpha = if (p.isDark) 0.10f else 0.38f)
                        )
                        .border(
                            1.dp,
                            if (active) Color.White.copy(alpha = 0.45f) else p.border.copy(alpha = 0.6f),
                            shape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) {
                            if (!active) tap()
                            selectedTab = tab
                        }
                        .semantics { this.selected = active }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    val fg = if (active) {
                        if (p.accent.luminanceSafe() > 0.52f) Color(0xFF06172E) else Color.White
                    } else p.textSecondary
                    Text(
                        text = tab.title,
                        color = fg,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(top = 8.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                SettingsTab.APPEARANCE -> AppearanceTab(
                    settings = settings,
                    viewModel = viewModel,
                    onTap = tap,
                    onReset = {
                        haptics.heavy(settings.hapticFeedback)
                        viewModel.resetToDefaults()
                    }
                )
                SettingsTab.AUDIO -> AudioTab(
                    settings = settings,
                    viewModel = viewModel,
                    onTap = tap
                )
                SettingsTab.PRESETS -> PresetsTab(
                    settings = settings,
                    viewModel = viewModel,
                    onTap = tap
                )
                SettingsTab.ADVANCED -> AdvancedTab(
                    settings = settings,
                    viewModel = viewModel,
                    onTap = tap,
                    onRequestOverlay = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    },
                    onAbout = { showAbout = true },
                    onDiagnostics = {
                        viewModel.refreshIntegrationStatus()
                        showDiagnostics = true
                    },
                    onReset = {
                        haptics.heavy(settings.hapticFeedback)
                        viewModel.resetToDefaults()
                    }
                )
            }
        }
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
    if (showDiagnostics) {
        DiagnosticsDialog(viewModel = viewModel, onDismiss = { showDiagnostics = false })
    }
}

/* ------------------------------------------------------------------------- */
/* Appearance                                                                 */
/* ------------------------------------------------------------------------- */

@Composable
private fun AppearanceTab(
    settings: AppSettings,
    viewModel: Q20iViewModel,
    onTap: () -> Unit,
    onReset: () -> Unit
) {
    val p = LocalGlassPalette.current
    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(13.dp)) {
        SmallLabel("Glass theme")
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassThemes.themeNames.forEachIndexed { index, name ->
                val selected = settings.themeIndex == index
                val preview = GlassThemes.palette(index, settings.accentIndex)
                val shape = RoundedCornerShape(15.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(Color.White.copy(alpha = if (p.isDark) 0.06f else 0.28f))
                        .border(
                            if (selected) 2.dp else 1.dp,
                            if (selected) p.accent else p.border.copy(alpha = 0.45f),
                            shape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.RadioButton
                        ) {
                            onTap()
                            viewModel.updateSettings { it.copy(themeIndex = index) }
                        }
                        .semantics {
                            this.role = Role.RadioButton
                            this.selected = selected
                        }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(preview.backgroundTop, preview.backgroundBottom)
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 34.dp, height = 15.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(preview.glassTop, preview.glassBottom)
                                    )
                                )
                        )
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(3.dp)
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(p.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = name,
                        color = if (selected) p.textPrimary else p.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        SmallLabel("Accent color")
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassThemes.accents.forEachIndexed { index, option ->
                val selected = settings.accentIndex == index
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(
                            if (selected) 2.dp else 1.dp,
                            if (selected) p.textPrimary else Color.Transparent,
                            CircleShape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.RadioButton
                        ) {
                            onTap()
                            viewModel.updateSettings { it.copy(accentIndex = index) }
                        }
                        .semantics {
                            contentDescription = "${option.name} accent"
                            this.selected = selected
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(option.color)
                            .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(13.dp)) {
        SmallLabel("Glass surface")
        Spacer(Modifier.height(8.dp))
        LabeledGlassSlider(
            label = "Glass opacity",
            valueText = settings.glassOpacity.asPercent(),
            value = settings.glassOpacity,
            valueRange = 0.45f..1f,
            onValueChange = { v -> viewModel.updateSettings { it.copy(glassOpacity = v) } }
        )
        Spacer(Modifier.height(6.dp))
        LabeledGlassSlider(
            label = "Glow intensity",
            valueText = settings.glowIntensity.asPercent(),
            value = settings.glowIntensity,
            valueRange = 0f..1f,
            onValueChange = { v -> viewModel.updateSettings { it.copy(glowIntensity = v) } }
        )
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(13.dp)) {
        SmallLabel("Motion")
        Spacer(Modifier.height(9.dp))
        Text("Animation speed", color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(7.dp))
        SegmentedChips(
            options = listOf(0, 1, 2),
            selected = settings.animationSpeed,
            label = { speed -> when (speed) { 0 -> "Slow"; 2 -> "Fast"; else -> "Normal" } },
            onSelect = { speed ->
                onTap()
                viewModel.updateSettings { it.copy(animationSpeed = speed) }
            }
        )
        Spacer(Modifier.height(8.dp))
        ToggleRow(
            title = "Auto-rotate",
            subtitle = "Gently spin the headphone render when idle.",
            checked = settings.autoRotate,
            onCheckedChange = { checked ->
                onTap()
                viewModel.updateSettings { it.copy(autoRotate = checked) }
            }
        )
        ToggleRow(
            title = "Finger rotation",
            subtitle = "Drag horizontally on the headphones to turn them.",
            checked = settings.fingerRotation,
            onCheckedChange = { checked ->
                onTap()
                viewModel.updateSettings { it.copy(fingerRotation = checked) }
            }
        )
    }

    GlassPillButton(
        text = "Restore defaults",
        icon = Icons.Rounded.Refresh,
        onClick = onReset,
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = "Restores every appearance, audio, preset and advanced setting on this device. Headset firmware is never changed.",
        color = p.textSecondary,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

/* ------------------------------------------------------------------------- */
/* Audio                                                                      */
/* ------------------------------------------------------------------------- */

@Composable
private fun AudioTab(
    settings: AppSettings,
    viewModel: Q20iViewModel,
    onTap: () -> Unit
) {
    val p = LocalGlassPalette.current
    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 20.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        Text(
            text = "Local DSP preview",
            color = p.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "These controls shape the in-app DSP rack and are not written into the Q20i's firmware or factory EQ slots. No spatial audio, HRTF or listening-room simulation is used.",
            color = p.textSecondary,
            fontSize = 10.sp,
            lineHeight = 14.sp
        )
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(13.dp)) {
        SmallLabel("Stereo image")
        Spacer(Modifier.height(9.dp))
        SegmentedChips(
            options = StereoMode.entries.toList(),
            selected = settings.stereoMode,
            label = {
                when (it) {
                    StereoMode.MONO -> "Mono"
                    StereoMode.STEREO -> "Stereo"
                    StereoMode.WIDEN_STEREO -> "Widen Stereo"
                }
            },
            onSelect = { mode ->
                onTap()
                viewModel.setStereoMode(mode)
            }
        )
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(13.dp)) {
        ToggleRow(
            title = "Reverb",
            subtitle = "Algorithmic room tail after stereo processing.",
            checked = settings.reverbEnabled,
            onCheckedChange = { checked ->
                onTap()
                viewModel.updateSettings { it.copy(reverbEnabled = checked) }
            },
            modifier = Modifier.padding(bottom = 6.dp)
        )
        SmallLabel("Reverb presets")
        Spacer(Modifier.height(8.dp))
        val presets = ReverbPreset.entries
        presets.chunked(3).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowPresets.forEach { preset ->
                    val active = settings.reverbPreset == preset
                    val shape = RoundedCornerShape(50)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(
                                if (active) p.accent else Color.White.copy(alpha = if (p.isDark) 0.09f else 0.36f)
                            )
                            .border(1.dp, if (active) Color.White.copy(alpha = 0.4f) else p.border.copy(alpha = 0.55f), shape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.RadioButton
                            ) {
                                onTap()
                                viewModel.applyReverbPreset(preset)
                            }
                            .semantics { this.selected = active }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = preset.displayName,
                            color = if (active) {
                                if (p.accent.luminanceSafe() > 0.52f) Color(0xFF06172E) else Color.White
                            } else p.textPrimary,
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(3 - rowPresets.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(6.dp))
        }

        Spacer(Modifier.height(2.dp))
        LabeledGlassSlider(
            label = "Room size",
            valueText = settings.roomSize.asPercent(),
            value = settings.roomSize,
            onValueChange = { v -> viewModel.updateSettings { it.copy(roomSize = v) } }
        )
        LabeledGlassSlider(
            label = "Wet mix",
            valueText = settings.wetMix.asPercent(),
            value = settings.wetMix,
            onValueChange = { v -> viewModel.updateSettings { it.copy(wetMix = v) } }
        )
        LabeledGlassSlider(
            label = "Dry mix",
            valueText = settings.dryMix.asPercent(),
            value = settings.dryMix,
            onValueChange = { v -> viewModel.updateSettings { it.copy(dryMix = v) } }
        )
        LabeledGlassSlider(
            label = "Decay",
            valueText = settings.decay.asPercent(),
            value = settings.decay,
            valueRange = 0.05f..0.98f,
            onValueChange = { v -> viewModel.updateSettings { it.copy(decay = v) } }
        )
        LabeledGlassSlider(
            label = "Damping",
            valueText = settings.damping.asPercent(),
            value = settings.damping,
            onValueChange = { v -> viewModel.updateSettings { it.copy(damping = v) } }
        )
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(13.dp)) {
        SmallLabel("Output stage")
        Spacer(Modifier.height(8.dp))
        LabeledGlassSlider(
            label = "Sound booster",
            valueText = String.format(Locale.US, "%+.1f dB", settings.soundBoosterDb),
            value = settings.soundBoosterDb,
            valueRange = -6f..6f,
            onValueChange = { v -> viewModel.updateSettings { it.copy(soundBoosterDb = v) } }
        )
        ToggleRow(
            title = "Peak limiter",
            subtitle = "Soft tanh ceiling keeps boosted peaks below clipping.",
            checked = settings.limiterEnabled,
            onCheckedChange = { checked ->
                onTap()
                viewModel.updateSettings { it.copy(limiterEnabled = checked) }
            }
        )
    }
}

/* ------------------------------------------------------------------------- */
/* Presets                                                                    */
/* ------------------------------------------------------------------------- */

@Composable
private fun PresetsTab(
    settings: AppSettings,
    viewModel: Q20iViewModel,
    onTap: () -> Unit
) {
    val p = LocalGlassPalette.current
    val currentBands = remember(settings.eqPresetName, settings.customEqBands) {
        PresetRepository.bandsFor(settings.eqPresetName, settings.customEqBands).toList()
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(13.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SmallLabel("Equalizer curve")
                Spacer(Modifier.height(3.dp))
                Text(
                    text = settings.eqPresetName,
                    color = p.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(p.accent.copy(alpha = 0.16f))
                    .border(1.dp, p.accent.copy(alpha = 0.38f), RoundedCornerShape(50))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text("LOCAL PREVIEW", color = p.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        EqCurveGraph(
            bandsDb = currentBands,
            accent = p.accent,
            grid = p.textSecondary.copy(alpha = 0.22f),
            zeroLine = p.textSecondary.copy(alpha = 0.42f),
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
        )
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PresetRepository.bandLabels.forEach { label ->
                Text(
                    text = label,
                    color = p.textSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = "Q20i Glass preview curves · saved only in this app · never written to headset EQ slots.",
            color = p.textSecondary,
            fontSize = 9.sp,
            lineHeight = 12.sp
        )
    }

    // Custom EQ
    val customSelected = settings.eqPresetName == PresetRepository.CUSTOM_NAME
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                if (customSelected) 1.5.dp else 1.dp,
                if (customSelected) p.accent.copy(alpha = 0.8f) else p.border.copy(alpha = 0.5f),
                RoundedCornerShape(22.dp)
            ),
        corner = 22.dp,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(13.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.RadioButton
                ) {
                    onTap()
                    viewModel.selectEqPreset(PresetRepository.CUSTOM_NAME)
                }
                .semantics { this.selected = customSelected },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Custom EQ",
                    color = p.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Drag any band (±12 dB, 8 bands). Editing selects this curve.",
                    color = p.textSecondary,
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
            }
            if (customSelected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = p.accent, modifier = Modifier.size(19.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        val bands = List(8) { i ->
            settings.customEqBands.getOrNull(i)?.coerceIn(-12f, 12f) ?: 0f
        }
        for (row in 0 until 4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (col in 0 until 2) {
                    val index = row * 2 + col
                    val gain = bands[index]
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${PresetRepository.bandLabels[index]} Hz",
                                color = p.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = String.format(Locale.US, "%+.1f dB", gain),
                                color = p.textSecondary,
                                fontSize = 10.sp
                            )
                        }
                        GlassSlider(
                            value = gain,
                            valueRange = -12f..12f,
                            onValueChange = { value ->
                                val next = bands.toMutableList()
                                next[index] = value.coerceIn(-12f, 12f)
                                viewModel.setCustomEqBands(next)
                            },
                            contentDescription = "Custom EQ ${PresetRepository.bandLabels[index]} hertz",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    SmallLabel("Preset tiles · 20 local curves", modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
    PresetRepository.presets.chunked(2).forEach { rowPresets ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rowPresets.forEach { preset ->
                val selected = settings.eqPresetName == preset.name
                val shape = RoundedCornerShape(17.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(
                            if (selected) p.accent.copy(alpha = if (p.isDark) 0.25f else 0.20f)
                            else Color.White.copy(alpha = if (p.isDark) 0.075f else 0.34f)
                        )
                        .border(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) p.accent else p.border.copy(alpha = 0.48f),
                            shape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.RadioButton
                        ) {
                            onTap()
                            viewModel.selectEqPreset(preset.name)
                        }
                        .semantics { this.selected = selected }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = preset.name,
                            color = p.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = p.accent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Text(
                        text = preset.subtitle,
                        color = p.textSecondary,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Sparkline(
                        bandsDb = preset.bandsDb,
                        accent = if (selected) p.accent else p.textSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                    )
                }
            }
            if (rowPresets.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun EqCurveGraph(
    bandsDb: List<Float>,
    accent: Color,
    grid: Color,
    zeroLine: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val topPad = 8f
        val bottomPad = 8f
        val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)
        val zeroY = topPad + plotH * 0.5f
        val maxDb = 12f

        // Horizontal grid at +12, +6, 0, -6, -12 dB.
        for (line in 0..4) {
            val y = topPad + plotH * (line / 4f)
            drawLine(
                color = if (line == 2) zeroLine else grid,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (line == 2) 1.3f else 0.8f
            )
        }
        // Vertical grid aligned with the 8 bands.
        for (i in 0 until 8) {
            val x = w * (i / 7f)
            drawLine(
                color = grid,
                start = Offset(x, topPad),
                end = Offset(x, h - bottomPad),
                strokeWidth = 0.8f
            )
        }

        val safeBands = List(8) { i -> (bandsDb.getOrNull(i) ?: 0f).coerceIn(-maxDb, maxDb) }
        val points = safeBands.mapIndexed { i, db ->
            Offset(
                x = w * (i / 7f),
                y = zeroY - (db / maxDb) * (plotH * 0.46f)
            )
        }
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val current = points[i]
                val next = points[i + 1]
                val mid = Offset((current.x + next.x) / 2f, (current.y + next.y) / 2f)
                quadraticBezierTo(current.x, current.y, mid.x, mid.y)
            }
            val last = points.last()
            lineTo(last.x, last.y)
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(points.last().x, zeroY)
            lineTo(points.first().x, zeroY)
            close()
        }
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.03f)),
                startY = topPad,
                endY = h - bottomPad
            )
        )
        drawPath(
            path = line,
            color = accent,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        points.forEach { point ->
            drawCircle(color = Color.White, radius = 3.4.dp.toPx(), center = point)
            drawCircle(color = accent, radius = 2.1.dp.toPx(), center = point)
        }
    }
}

@Composable
private fun Sparkline(
    bandsDb: List<Float>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val mid = h / 2f
        val values = List(8) { i -> (bandsDb.getOrNull(i) ?: 0f).coerceIn(-8f, 8f) }
        val path = Path().apply {
            values.forEachIndexed { i, db ->
                val x = w * (i / 7f)
                val y = mid - (db / 12f) * (h * 0.78f)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        drawLine(
            color = accent.copy(alpha = 0.16f),
            start = Offset(0f, mid),
            end = Offset(w, mid),
            strokeWidth = 0.8f
        )
        drawPath(
            path = path,
            color = accent,
            style = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/* ------------------------------------------------------------------------- */
/* Advanced                                                                   */
/* ------------------------------------------------------------------------- */

@Composable
private fun AdvancedTab(
    settings: AppSettings,
    viewModel: Q20iViewModel,
    onTap: () -> Unit,
    onRequestOverlay: () -> Unit,
    onAbout: () -> Unit,
    onDiagnostics: () -> Unit,
    onReset: () -> Unit
) {
    val p = LocalGlassPalette.current
    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(13.dp)) {
        SmallLabel("Connection")
        Spacer(Modifier.height(5.dp))
        ToggleRow(
            title = "Connection popup",
            subtitle = "Show the glass popup when the Q20i connects. If overlay permission is missing, a notification is posted instead.",
            checked = settings.connectionPopup,
            onCheckedChange = { checked ->
                onTap()
                viewModel.updateSettings { it.copy(connectionPopup = checked) }
            }
        )
        GlassPillButton(
            text = "Allow display over other apps",
            icon = Icons.Rounded.Tune,
            compact = true,
            onClick = onRequestOverlay,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        ToggleRow(
            title = "Low Idle Activity",
            subtitle = "No automatic popup and no background monitor service. The Q20i link opens only while this popup is open and closes with it.",
            checked = settings.lowIdleActivity,
            onCheckedChange = { checked ->
                onTap()
                viewModel.updateSettings { it.copy(lowIdleActivity = checked) }
            }
        )
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(13.dp)) {
        SmallLabel("Controls")
        Spacer(Modifier.height(5.dp))
        ToggleRow(
            title = "Haptic feedback",
            subtitle = "Vibration ticks on scrubber stops, buttons and switches.",
            checked = settings.hapticFeedback,
            onCheckedChange = { checked ->
                viewModel.updateSettings { it.copy(hapticFeedback = checked) }
            }
        )
        ToggleRow(
            title = "Battery display",
            subtitle = "Show battery only when the Q20i reports it. No percentage is estimated or fabricated.",
            checked = settings.batteryDisplay,
            onCheckedChange = { checked ->
                onTap()
                viewModel.updateSettings { it.copy(batteryDisplay = checked) }
            }
        )
        ToggleRow(
            title = "Mic mute",
            subtitle = "Unsupported by the Q20i over the documented RFCOMM protocol. Left off rather than pretending to mute.",
            checked = false,
            enabled = false,
            onCheckedChange = {},
            leadingIcon = Icons.Rounded.MicOff
        )
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = if (p.isDark) 0.08f else 0.32f))
                .border(1.dp, p.border.copy(alpha = 0.45f), RoundedCornerShape(50))
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Mic mute disabled · not supported on Q20i",
                color = p.textSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth(), corner = 22.dp, contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) {
        SettingsLinkRow(
            title = "About Q20i Glass",
            subtitle = "Version, scope and independence notice",
            icon = Icons.Rounded.Info,
            onClick = {
                onTap()
                onAbout()
            }
        )
        GlassDivider(modifier = Modifier.padding(horizontal = 8.dp))
        SettingsLinkRow(
            title = "Diagnostics",
            subtitle = "Link, SDP UUIDs, raw frames and read-only integration checks",
            icon = Icons.Rounded.MonitorHeart,
            onClick = {
                onTap()
                onDiagnostics()
            }
        )
    }

    GlassPillButton(
        text = "Reset to Defaults",
        icon = Icons.Rounded.Refresh,
        onClick = onReset,
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = "Clears saved appearance, audio DSP, preset and advanced preferences on this device. It does not send any command to the Q20i.",
        color = p.textSecondary,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

/* ------------------------------------------------------------------------- */
/* Shared rows & dialogs                                                      */
/* ------------------------------------------------------------------------- */

@Composable
private fun <T> SegmentedChips(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalGlassPalette.current
    val outer = RoundedCornerShape(15.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outer)
            .background(Color.White.copy(alpha = if (p.isDark) 0.07f else 0.26f))
            .border(1.dp, p.border.copy(alpha = 0.55f), outer)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { option ->
            val active = option == selected
            val shape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (active) p.accent else Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton
                    ) { onSelect(option) }
                    .semantics { this.selected = active }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label(option),
                    color = if (active) {
                        if (p.accent.luminanceSafe() > 0.52f) Color(0xFF06172E) else Color.White
                    } else p.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val p = LocalGlassPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            IconBadge(
                icon = leadingIcon,
                size = 30.dp,
                tint = p.textSecondary,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) p.textPrimary else p.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = p.textSecondary,
                fontSize = 10.sp,
                lineHeight = 13.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        GlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun SettingsLinkRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val p = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, size = 30.dp, tint = p.accent)
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = p.textSecondary, fontSize = 10.sp, lineHeight = 13.sp)
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = p.textSecondary,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val p = LocalGlassPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(p.glassTop, p.glassMid, p.glassBottom)))
                .border(1.dp, p.border, RoundedCornerShape(26.dp))
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon = Icons.Rounded.Info, size = 34.dp, tint = p.accent)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Q20i Glass", color = p.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Version 1.0.0 · com.nova.q20iglass", color = p.textSecondary, fontSize = 10.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "A compact Liquid Glass companion for the Anker Soundcore Q20i. It sends documented Soundcore RFCOMM frames from the phone and shows only what the headset confirms.",
                color = p.textPrimary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Independent project — not affiliated with, endorsed by, or connected to Anker or Soundcore. Product names identify the supported headset only.",
                color = p.textSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Audio controls are a local DSP preview. Magisk, LSPosed and Vector checks are read-only detection; no root commands are run and no modules are modified. No spatial audio, HRTF or head tracking is included.",
                color = p.textSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
            Spacer(Modifier.height(14.dp))
            GlassPillButton(
                text = "Close",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DiagnosticsDialog(
    viewModel: Q20iViewModel,
    onDismiss: () -> Unit
) {
    val p = LocalGlassPalette.current
    val state by viewModel.deviceState.collectAsState()
    val integration by viewModel.integration.collectAsState()
    var rebuildTick by remember { mutableIntStateOf(0) }
    val snapshot = buildString {
        appendLine("snapshot revision: $rebuildTick")
        appendLine("DEVICE")
        appendLine("phase: ${state.phase}")
        appendLine("connected: ${state.isConnected}")
        appendLine("name: ${state.deviceName}")
        appendLine("target bonded: ${state.targetBonded}")
        appendLine("confirmed mode: ${state.confirmedMode?.label ?: "—"}")
        appendLine("requested mode: ${state.requestedMode?.label ?: "—"}")
        appendLine("command state: ${state.commandState}")
        appendLine("battery: ${state.batteryPercent?.let { "$it%" } ?: "not reported"}")
        appendLine("estimated remaining: ${state.estimatedMinutesRemaining?.let { "$it min" } ?: "not reported"}")
        appendLine("firmware: ${state.firmwareInfo ?: "not reported"}")
        appendLine("SDP UUIDs: ${if (state.sdpUuids.isEmpty()) "none collected" else state.sdpUuids.joinToString()}")
        appendLine("last RX frame: ${state.lastRawResponseHex ?: "none"}")
        appendLine("status: ${state.statusMessage ?: "—"}")
        appendLine()
        appendLine("READ-ONLY INTEGRATIONS")
        val integ = integration
        if (integ == null) {
            appendLine("checking…")
        } else {
            appendLine("root/Magisk paths: ${if (integ.rootAvailable) "present" else "not accessible"}")
            appendLine("LSPosed: ${if (integ.lsposedDetected) "present" else "not accessible"}")
            appendLine("Vector: ${if (integ.vectorDetected) "present" else "not accessible"}")
            appendLine(integ.details)
        }
        appendLine()
        appendLine("LOCAL DSP")
        appendLine("chain: 8-band EQ → stereo image → reverb → limiter")
        appendLine("state: mirrored from saved settings")
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(p.glassTop, p.glassMid, p.glassBottom)))
                .border(1.dp, p.border, RoundedCornerShape(26.dp))
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon = Icons.Rounded.MonitorHeart, size = 34.dp, tint = p.accent)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Diagnostics", color = p.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Read-only snapshot · no root commands", color = p.textSecondary, fontSize = 10.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF08142C).copy(alpha = 0.88f))
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp)
            ) {
                Text(
                    text = snapshot,
                    color = Color(0xFFD5E7FF),
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "RFCOMM/SDP behaviour on physical Q20i hardware can only be confirmed on a real paired headset. Missing values are shown as “not reported”.",
                color = p.textSecondary,
                fontSize = 10.sp,
                lineHeight = 13.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassPillButton(
                    text = "Refresh",
                    icon = Icons.Rounded.Refresh,
                    compact = true,
                    onClick = {
                        viewModel.refreshIntegrationStatus()
                        rebuildTick++
                    },
                    modifier = Modifier.weight(1f)
                )
                GlassPillButton(
                    text = "Close",
                    accent = true,
                    compact = true,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun Color.luminanceSafe(): Float {
    val r = red
    val g = green
    val b = blue
    return 0.2126f * r + 0.7152f * g + 0.0722f * b
}
