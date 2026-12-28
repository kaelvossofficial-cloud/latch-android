package com.latch.btguard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.latch.btguard.R
import com.latch.btguard.service.IntruderBannerState
import com.latch.btguard.ui.components.LatchAmbientBackdrop
import com.latch.btguard.ui.components.LatchLedDot
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.components.springClickable
import com.latch.btguard.ui.screens.DevicesScreen
import com.latch.btguard.ui.screens.GuardScreen
import com.latch.btguard.ui.screens.LogsScreen
import com.latch.btguard.ui.screens.OnboardingOverlay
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
    val settingsLoaded by viewModel.settingsLoaded.collectAsState()
    val busState by viewModel.busState.collectAsState()
    val shizukuStatus by viewModel.shizukuStatus.collectAsState()
    val devices by viewModel.devices.collectAsState()
    val health by viewModel.health.collectAsState()
    val banner by viewModel.intruderBanner.collectAsState()

    var activeTab by remember { mutableStateOf(LatchTab.GUARD) }
    var manualTutorialOpen by remember { mutableStateOf(false) }

    val showOnboarding = manualTutorialOpen || (settingsLoaded && !settings.onboardingCompleted)

    LaunchedEffect(settings.darkOledTheme) {
        onThemeChanged(settings.darkOledTheme)
    }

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
        ) {
            // Ambient Liquid Glass Light & Dot-Matrix Backdrop
            LatchAmbientBackdrop(armed = busState.isArmed)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                // Top App Header with Custom Twin-Earbud Logo & Liquid Glass Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black)
                                .border(
                                    1.dp,
                                    Brush.linearGradient(listOf(colors.glassRimStart, colors.glassRimEnd)),
                                    RoundedCornerShape(10.dp)
                                )
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_latch_brand),
                                contentDescription = "LATCH",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text(
                            text = "LATCH.",
                            style = LatchTypography.wordmark,
                            color = colors.inkPrimary
                        )
                        LatchLedDot(
                            armed = busState.isArmed,
                            connected = settings.guardEnabled,
                            size = 7.dp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        // Visual How-To Tutorial Trigger
                        GlassHeaderIconButton(
                            icon = Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = "How to use LATCH",
                            onClick = { manualTutorialOpen = true }
                        )

                        // Dark OLED / Light Alabaster toggle
                        GlassHeaderIconButton(
                            icon = if (settings.darkOledTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Switch OLED / Light theme",
                            onClick = { viewModel.setDarkOledTheme(!settings.darkOledTheme) }
                        )

                        // Shizuku Mode Pill (AUTO-KICK vs ALERT-ONLY)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.glassSurface)
                                .border(
                                    1.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            if (autoKickActive) colors.signalRed.copy(alpha = 0.7f) else colors.glassRimStart,
                                            colors.glassRimEnd
                                        )
                                    ),
                                    CircleShape
                                )
                                .springClickable(pressedScale = 0.93f) {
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

                // Fluid Directional Tab Transitions
                Box(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = {
                            val forward = targetState.ordinal > initialState.ordinal
                            val slideIn = slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
                            ) { fullWidth -> if (forward) fullWidth / 5 else -fullWidth / 5 }
                            val slideOut = slideOutHorizontally(
                                animationSpec = tween(180)
                            ) { fullWidth -> if (forward) -fullWidth / 7 else fullWidth / 7 }
                            (slideIn + fadeIn(tween(220))) togetherWith (slideOut + fadeOut(tween(150)))
                        },
                        label = "tabTransition"
                    ) { tab ->
                        when (tab) {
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
                                onOpenTutorial = { manualTutorialOpen = true },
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
                                onStatusBarControlsChange = { viewModel.setStatusBarControlsEnabled(it) },
                                onAddBusTile = { viewModel.addBusTileToTopBar() },
                                onAddGuardTile = { viewModel.addGuardTileToTopBar() },
                                onPinCompactWidget = { viewModel.pinCompactWidget() },
                                onPinControlWidget = { viewModel.pinControlWidget() },
                                onOpenTutorial = { manualTutorialOpen = true },
                                onTestIntruderAlert = { viewModel.triggerTestIntruderAlert() },
                                onOpenBtSettings = { OemShortcuts.openBluetoothSettings(context) }
                            )
                        }
                    }
                }
            }

            // iOS Dynamic Island-style Liquid Glass Heads-Up Overlay
            AnimatedVisibility(
                visible = banner != null && !showOnboarding,
                enter = slideInVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) { -it } + scaleIn(initialScale = 0.92f) + fadeIn(tween(180)),
                exit = slideOutVertically { -it } + scaleOut(targetScale = 0.94f) + fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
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

            // Detached Liquid Glass Floating Bottom Dock with Spring-Gliding Pill
            LatchBottomDock(
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            )

            // Visual Interactive Onboarding Tutorial Overlay
            AnimatedVisibility(
                visible = showOnboarding,
                enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.97f),
                exit = fadeOut(tween(220)) + scaleOut(targetScale = 1.02f)
            ) {
                OnboardingOverlay(
                    health = health,
                    shizukuStatus = shizukuStatus,
                    onRequestPermissions = onRequestPermissions,
                    onOpenBatteryExemption = { OemShortcuts.openBatteryOptimizationExemption(context) },
                    onRequestShizuku = { viewModel.requestShizukuBinding() },
                    onFinish = {
                        manualTutorialOpen = false
                        viewModel.setOnboardingCompleted(true)
                    }
                )
            }
        }
    }
}

@Composable
private fun GlassHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val colors = LocalLatchColors.current
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(colors.glassSurface)
            .border(
                1.dp,
                Brush.linearGradient(listOf(colors.glassRimStart, colors.glassRimEnd)),
                CircleShape
            )
            .springClickable(pressedScale = 0.90f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.inkPrimary,
            modifier = Modifier.size(16.dp)
        )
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
    val shape = RoundedCornerShape(24.dp)
    val rim = if (banner.showActions) {
        Brush.linearGradient(listOf(colors.signalRed.copy(alpha = 0.9f), colors.glassRimMid, colors.signalRed.copy(alpha = 0.45f)))
    } else {
        Brush.linearGradient(listOf(colors.glassRimStart, colors.glassRimMid, colors.glassRimEnd))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.glassDock)
            .background(Brush.verticalGradient(listOf(colors.glassSheenTop, Color.Transparent)))
            .border(1.dp, rim, shape)
            .padding(15.dp),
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
                LatchLedDot(armed = banner.showActions, connected = !banner.showActions, size = 9.dp)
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
    val tabs = LatchTab.entries

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(CircleShape)
            .background(colors.glassDock)
            .background(Brush.verticalGradient(listOf(colors.glassSheenTop, Color.Transparent)))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(colors.glassRimStart, colors.glassRimMid, colors.glassRimEnd)
                ),
                shape = CircleShape
            )
            .padding(5.dp)
    ) {
        val tabWidth = maxWidth / tabs.size
        val pillOffset by animateDpAsState(
            targetValue = tabWidth * activeTab.ordinal,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = 380f
            ),
            label = "dockLiquidPillOffset"
        )

        // Gliding Liquid Glass Active Pill
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(tabWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(colors.invBg)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEach { tab ->
                val selected = tab == activeTab
                val fg by animateColorAsState(
                    targetValue = if (selected) colors.invInk else colors.inkSecondary,
                    animationSpec = tween(200),
                    label = "dockItemFg"
                )
                val iconLift by animateDpAsState(
                    targetValue = if (selected) (-1).dp else 0.dp,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "dockIconLift"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.offset(y = iconLift)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = fg,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = tab.label.uppercase(),
                            style = LatchTypography.monoBadge,
                            color = fg
                        )
                    }
                }
            }
        }
    }
}
