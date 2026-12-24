package com.nova.q20iglass

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import com.nova.q20iglass.ui.GlassPopup
import com.nova.q20iglass.ui.Q20iGlassTheme
import com.nova.q20iglass.ui.Q20iViewModel

/**
 * Transparent, single-instance popup host. The window itself stays clear so the
 * sheet's Liquid Glass layers and optional platform blur-behind can show the
 * screen underneath. Insets are handled inside GlassPopup.
 */
class PopupActivity : ComponentActivity() {
    private val viewModel: Q20iViewModel by viewModels {
        Q20iViewModel.factory(application)
    }

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissionState()
        viewModel.onPopupResumed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setDimAmount(0f)
        // Platform blur-behind is best-effort; unsupported devices keep the in-sheet glass gradients.
        runCatching {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.setBackgroundBlurRadius(56)
        }
        setContent {
            Q20iGlassTheme {
                GlassPopup(
                    viewModel = viewModel,
                    onFinish = {
                        viewModel.onPopupClosed()
                        finish()
                    },
                    onRequestBluetoothPermission = {
                        bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.refreshPermissionState()
        viewModel.onPopupResumed()
    }

    override fun onResume() {
        super.onResume()
        viewModel.onPopupResumed()
    }

    override fun onDestroy() {
        if (isFinishing) {
            viewModel.onPopupClosed()
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_FROM_CONNECT = "from_connect"
    }
}
