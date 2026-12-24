package com.nova.q20iglass

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.nova.q20iglass.services.Q20iNotifications
import com.nova.q20iglass.ui.GlassPillButton
import com.nova.q20iglass.ui.GlassThemes
import com.nova.q20iglass.ui.LocalGlassPalette
import com.nova.q20iglass.ui.Q20iGlassTheme

/**
 * Launcher entry. Requests Bluetooth (and optionally notification) permission,
 * then opens the floating PopupActivity. No settings are exposed here; the
 * hidden settings live behind seven taps on the popup's headphone icon.
 */
class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        openPopup()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            Q20iGlassTheme {
                CompositionLocalProvider(LocalGlassPalette provides GlassThemes.palette(0, 0)) {
                    MainScreen(onOpen = ::requestPermissionsAndOpen)
                }
            }
        }
    }

    private fun requestPermissionsAndOpen() {
        val missing = buildList {
            if (ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (missing.isEmpty()) {
            openPopup()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun openPopup() {
        runCatching { startActivity(Q20iNotifications.popupIntent(this)) }
    }
}

@Composable
private fun MainScreen(onOpen: () -> Unit) {
    val p = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF07142E), Color(0xFF1B2260), Color(0xFF0B1B36))
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        // Soft accent bloom behind the landing card.
        Box(
            modifier = Modifier
                .size(300.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFF2BB8FF).copy(alpha = 0.28f),
                            Color(0xFF7C5CE6).copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.42f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = Color(0xFF9BDCFF),
                    modifier = Modifier.size(42.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Q20i Glass",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "A Liquid Glass companion for Anker Soundcore Q20i",
                color = Color(0xFFC6D8F6),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.18f),
                                Color.White.copy(alpha = 0.08f)
                            ),
                            start = Offset.Zero,
                            end = Offset(900f, 900f)
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(28.dp))
                    .padding(18.dp)
            ) {
                Text(
                    text = "One glass panel for noise mode, Echo Music and media volume. Mode changes are shown as confirmed only after the Q20i replies.",
                    color = Color(0xFFE7F1FF),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Spacer(Modifier.height(14.dp))
                GlassPillButton(
                    text = "Open Q20i Glass",
                    icon = Icons.Rounded.Headphones,
                    accent = true,
                    onClick = onOpen,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Nearby devices access is requested when you open the panel. Notifications are optional.",
                    color = Color(0xFFB7CCEC),
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
        }
    }
}
