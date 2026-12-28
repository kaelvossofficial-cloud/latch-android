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
import com.latch.btguard.engine.ShizukuStatus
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
    onStatusBarControlsChange: (Boolean) -> Unit,
    onAddBusTile: () -> Unit,
    onAddGuardTile: () -> Unit,
    onPinCompactWidget: () -> Unit,
    onPinControlWidget: () -> Unit,
    onOpenTutorial: () -> Unit,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Phone Top Bar (Status Bar & Quick Settings)
        item(key = "top_bar_controls") {
            LatchCard {
                Text(
                    text = "PHONE TOP BAR · STATUS & QUICK SETTINGS",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))

                LatchSettingRow(
                    title = "Top Shade Quick Controls",
                    subtitle = "Pin monochrome LATCH icon in top bar with 1-tap Arm Bus & Pause Guard buttons",
                    showDivider = true
                ) {
                    LatchMechanicalSwitch(
                        checked = settings.statusBarControlsEnabled,
                        onCheckedChange = onStatusBarControlsChange
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "ADD TO QUICK SETTINGS TOP BAR (1-TAP)",
                    style = LatchTypography.monoBadge,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LatchSmallPillButton(
                        text = "+ Bus Mode Tile",
                        solid = true,
                        onClick = onAddBusTile,
                        modifier = Modifier.weight(1f)
                    )
                    LatchSmallPillButton(
                        text = "+ Guard Tile",
                        onClick = onAddGuardTile,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Nothing-Style Home Screen Widgets
        item(key = "nothing_widgets") {
            LatchCard {
                Text(
                    text = "NOTHING-STYLE HOME WIDGETS",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Miniature Nothing-Style Widget Visual Preview Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0A0A0C))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LatchLedDot(armed = true, connected = true, size = 7.dp)
                            Text(
                                text = "LATCH.",
                                style = LatchTypography.wordmark,
                                color = Color.White
                            )
                        }
                        Text(
                            text = "DOT-MATRIX BUS PILL & CONTROL DECK",
                            style = LatchTypography.monoBadge,
                            color = Color(0xFFA2A2AA)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "ARM ${settings.busModeTimeoutSec}S",
                            style = LatchTypography.monoBadge,
                            color = Color.Black
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LatchSmallPillButton(
                        text = "Pin Bus Pill (3×1)",
                        solid = true,
                        onClick = onPinCompactWidget,
                        modifier = Modifier.weight(1f)
                    )
                    LatchSmallPillButton(
                        text = "Pin Control (4×2)",
                        onClick = onPinControlWidget,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Visual Guide & Walkthrough Card
        item(key = "guide_card") {
            LatchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HOW TO USE LATCH",
                            style = LatchTypography.microHeader,
                            color = colors.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Visual Walkthrough & Setup Guide",
                            style = LatchTypography.itemTitle,
                            color = colors.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Bus Mode flow, Quick Settings tile, and 60s Shizuku guide.",
                            style = LatchTypography.body,
                            color = colors.inkSecondary
                        )
                    }
                    LatchSmallPillButton(
                        text = "Open Guide",
                        solid = true,
                        onClick = onOpenTutorial
                    )
                }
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
                    text = "SURFACE THEME · LIQUID GLASS",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                LatchSegmentedControl(
                    options = listOf("Dark OLED", "Light Alabaster"),
                    selectedIndex = if (settings.darkOledTheme) 0 else 1,
                    containerColor = colors.glassRecessed,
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
                    containerColor = colors.glassRecessed,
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
                            text = "Bluetooth Bus Mode & Whitelist Guard",
                            style = LatchTypography.monoSub,
                            color = colors.inkSecondary
                        )
                    }
                }
            }
        }
    }
}
