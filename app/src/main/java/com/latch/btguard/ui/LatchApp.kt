package com.latch.btguard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.latch.btguard.service.IntruderBannerState
import com.latch.btguard.ui.components.LatchLedDot
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.screens.DevicesScreen
import com.latch.btguard.ui.screens.GuardScreen
import com.latch.btguard.ui.screens.LogsScreen
import com.latch.btguard.ui.screens.SettingsScreen
import com.latch.btguard.ui.theme.LatchTheme
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors
import com.latch.btguard.util.OemShortcuts
import kotlinx.coroutines.delay

enum class LatchTab(val label: String, val icon: ImageVector) {
    GUARD("Guard", Icons.Outlined.Shield),
    DEVICES("Devices", Icons.Outlined.Bluetooth),
    LOGS("Logs", Icons.AutoMirrored.Outlined.ListAlt),
    SETUP("Setup", Icons.Outlined.Tune)
}

@Composable
fun LatchApp(
    viewModel: LatchViewModel,
    onRequestPermissions: () -> Unit,
    onThemeChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val busState by viewModel.busState.collectAsState()
    val shizukuStatus by viewModel.shizukuStatus.collectAsState()
    val devices by viewModel.devices.collectAsState()
    val health by viewModel.health.collectAsState()
    val banner by viewModel.intruderBanner.collectAsState()

    var activeTab by remember { mutableStateOf(LatchTab.GUARD) }

    LaunchedEffect(settings.darkOledTheme) {
        onThemeChanged(settings.darkOledTheme)
    }

    // Auto-dismiss transient heads-up banner after 7s
    LaunchedEffect(banner?.timestampMs) {
        if (banner != null) {
            delay(7_000L)
            viewModel.dismissBanner()
        }
    }

    LatchTheme(darkOled = settings.darkOledTheme) {
        val colors = LocalLatchColors.current
        val autoKickActive = settings.preferShizuku && shizukuStatus.isReady
        val primaryDevice = devices.firstOrNull { it.isPrimary }
            ?: devices.firstOrNull { it.macAddress.equals(settings.primaryTargetMac, ignoreCase = true) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bgCanvas)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top App Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LatchLedDot(
                            armed = busState.isArmed,
                            connected = settings.guardEnabled
                        )
                        Text(
                            text = "LATCH.",
                            style = LatchTypography.wordmark,
                            color = colors.inkPrimary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Quick Dark OLED / Light Alabaster toggle
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(colors.bgCard)
                                .border(1.dp, colors.borderHairline, CircleShape)
                                .clickable { viewModel.setDarkOledTheme(!settings.darkOledTheme) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (settings.darkOledTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = "Switch OLED / Light theme",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Shizuku Mode Pill (AUTO-KICK vs ALERT-ONLY)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.bgCard)
                                .border(
                                    1.dp,
                                    if (autoKickActive) colors.borderStrong else colors.borderHairline,
                                    CircleShape
                                )
                                .clickable {
                                    if (!shizukuStatus.isReady) {
                                        viewModel.requestShizukuBinding()
                                        activeTab = LatchTab.SETUP
                                    } else {
                                        viewModel.setPreferShizuku(!settings.preferShizuku)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (autoKickActive) "AUTO-KICK" else "ALERT-ONLY",
                                style = LatchTypography.monoBadge,
                                color = colors.inkPrimary
                            )
                        }
                    }
                }

                // Active Tab Content
                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        LatchTab.GUARD -> GuardScreen(
                            settings = settings,
                            busState = busState,
                            shizukuStatus = shizukuStatus,
                            health = health,
                            primaryDevice = primaryDevice,
                            onToggleBusMode = { viewModel.toggleBusMode() },
                            onToggleGuard = { viewModel.setGuardEnabled(it) },
                            onOpenDevices = { activeTab = LatchTab.DEVICES },
                            onOpenLogs = { activeTab = LatchTab.LOGS },
                            onRequestPermissions = onRequestPermissions,
                            onFixBatteryOptimization = { OemShortcuts.openBatteryOptimizationExemption(context) }
                        )

                        LatchTab.DEVICES -> DevicesScreen(
                            devices = devices,
                            hasBtPermission = health.hasBluetoothPermissions,
                            onStarDevice = { viewModel.setPrimaryTarget(it) },
                            onToggleTrust = { mac, trusted -> viewModel.setDeviceTrusted(mac, trusted) },
                            onAddManualDevice = { name, mac -> viewModel.addManualDevice(name, mac) },
                            onRefresh = { viewModel.refreshAll() },
                            onOpenBtSettings = { OemShortcuts.openBluetoothSettings(context) },
                            onRequestPermission = onRequestPermissions
                        )

                        LatchTab.LOGS -> LogsScreen(
                            logs = settings.logs,
                            trustedMacs = settings.trustedMacs,
                            onTrustFromLog = { name, mac -> viewModel.trustFromLog(name, mac) },
                            onClearLogs = { viewModel.clearLogs() }
                        )

                        LatchTab.SETUP -> SettingsScreen(
                            settings = settings,
                            shizukuStatus = shizukuStatus,
                            health = health,
                            onTimeoutChange = { viewModel.setBusModeTimeout(it) },
                            onPreferShizukuChange = { viewModel.setPreferShizuku(it) },
                            onRequestShizuku = { viewModel.requestShizukuBinding() },
                            onOpenBatteryExemption = { OemShortcuts.openBatteryOptimizationExemption(context) },
                            onOpenAutoLaunch = { OemShortcuts.openRealmeAutoLaunch(context) },
                            onHapticsChange = { viewModel.setHapticsEnabled(it) },
                            onIdleOffChange = { viewModel.setIdleOffMin(it) },
                            onThemeChange = { viewModel.setDarkOledTheme(it) },
                            onTestIntruderAlert = { viewModel.triggerTestIntruderAlert() },
                            onOpenBtSettings = { OemShortcuts.openBluetoothSettings(context) }
                        )
                    }
                }
            }

            // Heads-Up Overlay Banner
            AnimatedVisibility(
                visible = banner != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                banner?.let { currentBanner ->
                    HeadsUpBannerOverlay(
                        banner = currentBanner,
                        onDismiss = { viewModel.dismissBanner() },
                        onApproveOnce = { viewModel.approveOnceBanner(currentBanner.deviceName, currentBanner.macAddress) },
                        onTrustForever = { viewModel.trustForeverBanner(currentBanner.deviceName, currentBanner.macAddress) }
                    )
                }
            }

            // Detached Floating Bottom Dock
            LatchBottomDock(
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }
    }
}

@Composable
private fun HeadsUpBannerOverlay(
    banner: IntruderBannerState,
    onDismiss: () -> Unit,
    onApproveOnce: () -> Unit,
    onTrustForever: () -> Unit
) {
    val colors = LocalLatchColors.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.bgElevated)
            .border(1.dp, colors.borderStrong, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                LatchLedDot(armed = banner.showActions, connected = !banner.showActions)
                Text(
                    text = banner.title,
                    style = LatchTypography.itemTitle,
                    color = colors.inkPrimary
                )
            }
            LatchSmallPillButton(text = "Close", onClick = onDismiss)
        }

        Text(
            text = banner.description,
            style = LatchTypography.monoSub,
            color = colors.inkSecondary
        )

        if (banner.showActions) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LatchSmallPillButton(
                    text = "Approve Once",
                    solid = true,
                    onClick = onApproveOnce
                )
                LatchSmallPillButton(
                    text = "Trust Forever",
                    onClick = onTrustForever
                )
            }
        }
    }
}

@Composable
private fun LatchBottomDock(
    activeTab: LatchTab,
    onSelectTab: (LatchTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLatchColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(CircleShape)
            .background(colors.bgCard)
            .border(1.dp, colors.borderHairline, CircleShape)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LatchTab.entries.forEach { tab ->
            val selected = tab == activeTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(if (selected) colors.invBg else Color.Transparent)
                    .clickable { onSelectTab(tab) },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) colors.invInk else colors.inkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tab.label.uppercase(),
                        style = LatchTypography.monoBadge,
                        color = if (selected) colors.invInk else colors.inkSecondary
                    )
                }
            }
        }
    }
}
