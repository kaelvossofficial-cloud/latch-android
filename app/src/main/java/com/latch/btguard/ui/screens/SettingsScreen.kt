package com.latch.btguard.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.latch.btguard.data.LatchSettingsState
import com.latch.btguard.engine.ShizukuStatus
import com.latch.btguard.ui.SystemHealthState
import com.latch.btguard.ui.components.LatchCard
import com.latch.btguard.ui.components.LatchMechanicalSwitch
import com.latch.btguard.ui.components.LatchSegmentedControl
import com.latch.btguard.ui.components.LatchSettingRow
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors

@Composable
fun SettingsScreen(
    settings: LatchSettingsState,
    shizukuStatus: ShizukuStatus,
    health: SystemHealthState,
    onTimeoutChange: (Int) -> Unit,
    onPreferShizukuChange: (Boolean) -> Unit,
    onRequestShizuku: () -> Unit,
    onOpenBatteryExemption: () -> Unit,
    onOpenAutoLaunch: () -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onIdleOffChange: (Int) -> Unit,
    onThemeChange: (Boolean) -> Unit,
    onTestIntruderAlert: () -> Unit,
    onOpenBtSettings: () -> Unit
) {
    val colors = LocalLatchColors.current
    val timeoutOptions = listOf(30, 45, 60)
    val timeoutIndex = timeoutOptions.indexOf(settings.busModeTimeoutSec).let { if (it < 0) 1 else it }

    val idleOptions = listOf(0, 2, 5)
    val idleIndex = idleOptions.indexOf(settings.idleOffMin).let { if (it < 0) 0 else it }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Bus Mode Window
        item(key = "bus_window") {
            LatchCard {
                Text(
                    text = "BUS MODE WINDOW",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                LatchSegmentedControl(
                    options = listOf("30s", "45s", "60s"),
                    selectedIndex = timeoutIndex,
                    containerColor = colors.bgRecessed,
                    onSelect = { idx -> onTimeoutChange(timeoutOptions[idx]) }
                )
            }
        }

        // Enforcement & Hardware
        item(key = "hardware_enforcement") {
            LatchCard {
                Text(
                    text = "ENFORCEMENT & HARDWARE",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))

                val shizukuSub = when {
                    shizukuStatus.isServiceBound -> "Shizuku active · Shell UID auto-kick (<200ms)"
                    shizukuStatus.isReady -> "Shizuku granted · Binding privileged service"
                    shizukuStatus.isRunning -> "Shizuku running · Tap Grant to enable Auto-Kick"
                    else -> "Shizuku not running · Running in Alert-Only fallback"
                }

                LatchSettingRow(
                    title = "Shizuku Auto-Kick",
                    subtitle = shizukuSub
                ) {
                    if (shizukuStatus.isRunning && !shizukuStatus.isPermissionGranted) {
                        LatchSmallPillButton(
                            text = "Grant",
                            solid = true,
                            onClick = onRequestShizuku
                        )
                    } else {
                        LatchMechanicalSwitch(
                            checked = settings.preferShizuku,
                            onCheckedChange = onPreferShizukuChange
                        )
                    }
                }

                LatchSettingRow(
                    title = "Realme Battery Exemption",
                    subtitle = if (health.isBatteryExempt) {
                        "Exempt · ColorOS won't kill guard receiver"
                    } else {
                        "Not exempt · Tap to disable optimization"
                    }
                ) {
                    LatchSmallPillButton(
                        text = if (health.isBatteryExempt) "Done" else "Fix",
                        solid = !health.isBatteryExempt,
                        onClick = onOpenBatteryExemption
                    )
                }

                LatchSettingRow(
                    title = "ColorOS / Realme Auto-Launch",
                    subtitle = "Allow LATCH to stay alive across reboots"
                ) {
                    LatchSmallPillButton(
                        text = "Open",
                        onClick = onOpenAutoLaunch
                    )
                }

                LatchSettingRow(
                    title = "Haptic Tick on Claim",
                    subtitle = "Crisp vibration when earbuds latch",
                    showDivider = false
                ) {
                    LatchMechanicalSwitch(
                        checked = settings.hapticsEnabled,
                        onCheckedChange = onHapticsChange
                    )
                }
            }
        }

        // Theme Switcher (Dark OLED / Light Alabaster)
        item(key = "appearance") {
            LatchCard {
                Text(
                    text = "SURFACE THEME",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                LatchSegmentedControl(
                    options = listOf("Dark OLED", "Light Alabaster"),
                    selectedIndex = if (settings.darkOledTheme) 0 else 1,
                    containerColor = colors.bgRecessed,
                    onSelect = { idx -> onThemeChange(idx == 0) }
                )
            }
        }

        // Idle Auto-BT Off
        item(key = "idle_bt_off") {
            LatchCard {
                Text(
                    text = "IDLE AUTO-BT OFF",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                LatchSegmentedControl(
                    options = listOf("Off", "2 Min", "5 Min"),
                    selectedIndex = idleIndex,
                    containerColor = colors.bgRecessed,
                    onSelect = { idx -> onIdleOffChange(idleOptions[idx]) }
                )
            }
        }

        // Diagnostics & Quick Tools
        item(key = "diagnostics") {
            LatchCard {
                Text(
                    text = "DIAGNOSTICS & QUICK TOOLS",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LatchSmallPillButton(
                        text = "Test Intruder Alert",
                        solid = true,
                        onClick = onTestIntruderAlert,
                        modifier = Modifier.weight(1f)
                    )
                    LatchSmallPillButton(
                        text = "BT Settings",
                        onClick = onOpenBtSettings,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
