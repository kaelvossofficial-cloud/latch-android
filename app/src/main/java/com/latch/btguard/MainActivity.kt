package com.latch.btguard

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.latch.btguard.ui.LatchApp
import com.latch.btguard.ui.LatchViewModel
import com.latch.btguard.util.PermissionHelper

class MainActivity : ComponentActivity() {

    private val viewModel: LatchViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshAll()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySystemBars(darkOled = true)

        // Prompt for required runtime permissions cleanly on first launch if missing
        val required = PermissionHelper.requiredPermissions()
        if (required.isNotEmpty() && !PermissionHelper.hasAllCorePermissions(this)) {
            permissionLauncher.launch(required)
        }

        setContent {
            LatchApp(
                viewModel = viewModel,
                onRequestPermissions = {
                    val perms = PermissionHelper.requiredPermissions()
                    if (perms.isNotEmpty()) {
                        permissionLauncher.launch(perms)
                    }
                },
                onThemeChanged = { dark ->
                    applySystemBars(darkOled = dark)
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAll()
    }

    private fun applySystemBars(darkOled: Boolean) {
        if (darkOled) {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
            )
        } else {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            )
        }
    }
}
