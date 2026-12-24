package com.nova.q20iglass.ui

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeMute
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.roundToInt

sealed interface EchoLaunchResult {
    data class Launched(val packageName: String) : EchoLaunchResult
    data object NotInstalled : EchoLaunchResult
}

/** Echo Music first, YouTube Music second; never opens a store page silently. */
fun launchEchoMusic(context: Context): EchoLaunchResult {
    val packageManager = context.packageManager
    val candidates = listOf("com.echo.music", "com.google.android.apps.youtube.music")
    for (pkg in candidates) {
        val launchIntent = runCatching { packageManager.getLaunchIntentForPackage(pkg) }.getOrNull()
            ?: runCatching {
                @Suppress("DEPRECATION")
                packageManager.getLeanbackLaunchIntentForPackage(pkg)
            }.getOrNull()
            ?: continue
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        if (runCatching { context.startActivity(launchIntent) }.isSuccess) {
            return EchoLaunchResult.Launched(pkg)
        }
    }
    return EchoLaunchResult.NotInstalled
}

@Composable
fun EchoMusicPill(
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    GlassPillButton(
        text = "Echo Music",
        icon = Icons.Rounded.MusicNote,
        compact = true,
        modifier = modifier,
        onClick = {
            when (launchEchoMusic(context)) {
                is EchoLaunchResult.Launched -> Unit
                EchoLaunchResult.NotInstalled -> onMessage(context.getString(com.nova.q20iglass.R.string.echo_music_missing))
            }
        }
    )
}

/**
 * Reads and writes the system STREAM_MUSIC volume. No hidden APIs, no custom
 * audio routing: this is the same stream the hardware volume keys control.
 */
@Composable
fun SystemVolumeControl(
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    hapticEnabled: Boolean = true
) {
    val p = LocalGlassPalette.current
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val haptics = remember(context) { Haptics(context) }

    var maxVolume by remember { mutableIntStateOf(audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)) }
    var volumeFraction by remember { mutableFloatStateOf(0f) }

    fun refreshFromSystem() {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        maxVolume = max
        volumeFraction = current.toFloat() / max.toFloat()
    }

    DisposableEffect(audioManager) {
        refreshFromSystem()
        val observer = object : android.database.ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                refreshFromSystem()
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        }
        onDispose {
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, audioManager) {
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshFromSystem()
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose { lifecycleOwner.lifecycle.removeObserver(lifecycleObserver) }
    }

    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(shape)
            .background(
                if (p.isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.44f)
            )
            .border(1.dp, p.border.copy(alpha = 0.7f), shape)
            .padding(start = 10.dp, end = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val volumeIcon = when {
            volumeFraction <= 0.001f -> Icons.Rounded.VolumeMute
            volumeFraction < 0.5f -> Icons.Rounded.VolumeDown
            else -> Icons.Rounded.VolumeUp
        }
        Icon(
            imageVector = volumeIcon,
            contentDescription = "System media volume",
            tint = p.textPrimary,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(4.dp))
        GlassSlider(
            value = volumeFraction,
            onValueChange = { fraction ->
                val clamped = fraction.coerceIn(0f, 1f)
                volumeFraction = clamped
                val target = (clamped * maxVolume).roundToInt().coerceIn(0, maxVolume)
                runCatching {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                }.onFailure {
                    onMessage("System volume could not be changed (blocked by system policy).")
                    refreshFromSystem()
                }
            },
            onValueChangeFinished = { haptics.tick(hapticEnabled) },
            accent = p.accent,
            contentDescription = "System volume ${(volumeFraction * 100).roundToInt()} percent",
            modifier = Modifier.weight(1f)
        )
    }
}
