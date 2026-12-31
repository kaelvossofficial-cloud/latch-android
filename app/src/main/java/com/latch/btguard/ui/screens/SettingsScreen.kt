package com.latch.btguard.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.latch.btguard.BuildConfig
import com.latch.btguard.R
import com.latch.btguard.data.LatchSettingsState
import com.latch.btguard.data.LatchThemeMode
import com.latch.btguard.ui.SystemHealthState
import com.latch.btguard.ui.components.LatchCard
import com.latch.btguard.ui.components.LatchLedDot
import com.latch.btguard.ui.components.LatchMechanicalSwitch
import com.latch.btguard.ui.components.LatchSegmentedControl
import com.latch.btguard.ui.components.LatchSettingRow
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors

@Composable
fun SettingsScreen(
    settings: LatchSettingsState,
    health: SystemHealthState,
    onTimeoutChange: (Int) -> Unit,
    onOpenBatteryExemption: () -> Unit,
    onOpenAutoLaunch: () -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onIdleOffChange: (Int) -> Unit,
    onThemeModeChange: (LatchThemeMode) -> Unit,
    onWidgetLightModeChange: (Boolean) -> Unit,
    onLowBatteryAlertChange: (Int) -> Unit,
    onVolumeMemoryChange: (Boolean) -> Unit,
    onStatusBarControlsChange: (Boolean) -> Unit,
    onAddBusTile: () -> Unit,
    onAddGuardTile: () -> Unit,
    onAddMonoTile: () -> Unit,
    onPinPodWidget: () -> Unit,
    onPinCompactWidget: () -> Unit,
    onPinControlWidget: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenTutorial: () -> Unit,
    onTestIntruderAlert: () -> Unit,
    onOpenBtSettings: () -> Unit
) {
    val colors = LocalLatchColors.current
    val timeoutOptions = listOf(30, 45, 60)
    val timeoutIndex = timeoutOptions.indexOf(settings.busModeTimeoutSec).let { if (it < 0) 1 else it }

    val idleOptions = listOf(0, 2, 5)
    val idleIndex = idleOptions.indexOf(settings.idleOffMin).let { if (it < 0) 0 else it }

    val lowBatOptions = listOf(0, 10, 20)
    val lowBatIndex = lowBatOptions.indexOf(settings.lowBatteryAlertPct).let { if (it < 0) 2 else it }

    val themeIndex = when (settings.themeMode) {
        LatchThemeMode.DARK_OLED -> 0
        LatchThemeMode.PURE_WHITE -> 1
        LatchThemeMode.SYSTEM_AUTO -> 2
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Settings Top Navbar Tiles (Auto-Synced)
        item(key = "top_bar_controls") {
            LatchCard {
                Text(
                    text = "TOP NAVBAR · AUTO-SYNCED QUICK TILES",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))

                LatchSettingRow(
                    title = "Top Shade Quick Controls",
                    subtitle = "Pin LATCH quick actions in the notification shade",
                    showDivider = true
                ) {
                    LatchMechanicalSwitch(
                        checked = settings.statusBarControlsEnabled,
                        onCheckedChange = onStatusBarControlsChange
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "ADD TO QUICK SETTINGS (AUTO-TURNS OFF WITH APP)",
                    style = LatchTypography.monoBadge,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LatchSmallPillButton(text = "+ Bus", solid = true, onClick = onAddBusTile, modifier = Modifier.weight(1f))
                    LatchSmallPillButton(text = "+ Guard", onClick = onAddGuardTile, modifier = Modifier.weight(1f))
                    LatchSmallPillButton(text = "+ Mono", onClick = onAddMonoTile, modifier = Modifier.weight(1f))
                }
            }
        }

        // DOT.-Style Frosted Glass Home Screen Widgets
        item(key = "dot_widgets") {
            LatchCard {
                Text(
                    text = "DOT. FROSTED GLASS HOME WIDGETS",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                LatchSettingRow(
                    title = "Pure White Widget Surface",
                    subtitle = "Toggle frosted Dark OLED (#1B1B1B) vs Pure White (#FFFFFF) glass widgets",
                    showDivider = true
                ) {
                    LatchMechanicalSwitch(
                        checked = settings.widgetLightMode,
                        onCheckedChange = onWidgetLightModeChange
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LatchSmallPillButton(text = "Pod 2×2", solid = true, onClick = onPinPodWidget, modifier = Modifier.weight(1f))
                    LatchSmallPillButton(text = "Deck 4×2", onClick = onPinControlWidget, modifier = Modifier.weight(1f))
                    LatchSmallPillButton(text = "Pill 3×1", onClick = onPinCompactWidget, modifier = Modifier.weight(1f))
                }
            }
        }

        // Theme Engine (Dark OLED / Pure White / Auto)
        item(key = "appearance") {
            LatchCard {
                Text(
                    text = "SURFACE THEME · LIQUID GLASS",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                LatchSegmentedControl(
                    options = listOf("Dark OLED", "Pure White", "Auto"),
                    selectedIndex = themeIndex,
                    containerColor = colors.glassRecessed,
                    onSelect = { idx ->
                        val next = when (idx) {
                            1 -> LatchThemeMode.PURE_WHITE
                            2 -> LatchThemeMode.SYSTEM_AUTO
                            else -> LatchThemeMode.DARK_OLED
                        }
                        onThemeModeChange(next)
                    }
                )
            }
        }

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
                    containerColor = colors.glassRecessed,
                    onSelect = { idx -> onTimeoutChange(timeoutOptions[idx]) }
                )
            }
        }

        // Consumer Audio & Battery Utilities
        item(key = "consumer_utilities") {
            LatchCard {
                Text(
                    text = "AUDIO & BATTERY UTILITIES",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))

                LatchSettingRow(
                    title = "Per-Device Volume Memory",
                    subtitle = "Automatically restore each device's saved volume when it connects",
                    showDivider = true
                ) {
                    LatchMechanicalSwitch(
                        checked = settings.volumeMemoryEnabled,
                        onCheckedChange = onVolumeMemoryChange
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "LOW-BATTERY ALERT THRESHOLD",
                    style = LatchTypography.monoBadge,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                LatchSegmentedControl(
                    options = listOf("Off", "10%", "20%"),
                    selectedIndex = lowBatIndex,
                    containerColor = colors.glassRecessed,
                    onSelect = { idx -> onLowBatteryAlertChange(lowBatOptions[idx]) }
                )
            }
        }

        // Device Reliability & Haptics (100% Native, Zero Shizuku)
        item(key = "hardware_reliability") {
            LatchCard {
                Text(
                    text = "DEVICE RELIABILITY & HAPTICS",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))

                LatchSettingRow(
                    title = "Battery Exemption",
                    subtitle = if (health.isBatteryExempt) {
                        "Exempt · Realme UI / Android won't kill guard receiver"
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
                    LatchSmallPillButton(text = "Open", onClick = onOpenAutoLaunch)
                }

                LatchSettingRow(
                    title = "Haptic Tick on Claim",
                    subtitle = "Crisp mechanical vibration when earbuds latch",
                    showDivider = false
                ) {
                    LatchMechanicalSwitch(
                        checked = settings.hapticsEnabled,
                        onCheckedChange = onHapticsChange
                    )
                }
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
                    containerColor = colors.glassRecessed,
                    onSelect = { idx -> onIdleOffChange(idleOptions[idx]) }
                )
            }
        }

        // JSON Backup & Restore + Diagnostics
        item(key = "backup_and_tools") {
            LatchCard {
                Text(
                    text = "BACKUP & DIAGNOSTICS",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LatchSmallPillButton(text = "Export JSON", solid = true, onClick = onExportBackup, modifier = Modifier.weight(1f))
                    LatchSmallPillButton(text = "Import JSON", onClick = onImportBackup, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LatchSmallPillButton(text = "Test Alert", onClick = onTestIntruderAlert, modifier = Modifier.weight(1f))
                    LatchSmallPillButton(text = "BT Settings", onClick = onOpenBtSettings, modifier = Modifier.weight(1f))
                    LatchSmallPillButton(text = "Guide", onClick = onOpenTutorial, modifier = Modifier.weight(1f))
                }
            }
        }

        // Brand Hardware Badge Footer
        item(key = "brand_footer") {
            LatchCard(
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_latch_brand),
                        contentDescription = "LATCH Logo",
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, colors.borderHairline, RoundedCornerShape(10.dp))
                    )
                    Column {
                        Text(
                            text = "LATCH. v${BuildConfig.VERSION_NAME}",
                            style = LatchTypography.itemTitle,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "100% Native Android · Liquid Glass Edition",
                            style = LatchTypography.monoSub,
                            color = colors.inkSecondary
                        )
                    }
                }
            }
        }
    }
}
