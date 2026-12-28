package com.latch.btguard.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.latch.btguard.R
import com.latch.btguard.engine.ShizukuStatus
import com.latch.btguard.ui.SystemHealthState
import com.latch.btguard.ui.components.LatchAmbientBackdrop
import com.latch.btguard.ui.components.LatchCard
import com.latch.btguard.ui.components.LatchLedDot
import com.latch.btguard.ui.components.LatchPillButton
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.components.LatchTag
import com.latch.btguard.ui.components.springClickable
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors
import kotlinx.coroutines.launch

@Composable
fun OnboardingOverlay(
    health: SystemHealthState,
    shizukuStatus: ShizukuStatus,
    onRequestPermissions: () -> Unit,
    onOpenBatteryExemption: () -> Unit,
    onRequestShizuku: () -> Unit,
    onFinish: () -> Unit
) {
    val colors = LocalLatchColors.current
    val pagerState = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
    ) {
        LatchAmbientBackdrop(armed = pagerState.currentPage == 1 || pagerState.currentPage == 2)

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar: Step badge + Skip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LatchTag(text = "GUIDE · 0${pagerState.currentPage + 1} / 04")
                LatchSmallPillButton(
                    text = if (pagerState.currentPage == 3) "Done" else "Skip",
                    onClick = onFinish
                )
            }

            // Visual Pager Content
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { page ->
                when (page) {
                    0 -> WelcomeVisualPage()
                    1 -> BusModeHowToPage()
                    2 -> WhitelistShizukuPage(shizukuStatus = shizukuStatus)
                    3 -> QuickSetupChecklistPage(
                        health = health,
                        shizukuStatus = shizukuStatus,
                        onRequestPermissions = onRequestPermissions,
                        onOpenBatteryExemption = onOpenBatteryExemption,
                        onRequestShizuku = onRequestShizuku
                    )
                }
            }

            // Bottom Liquid Glass Controls + Elastic Page Dots
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) { idx ->
                        val active = idx == pagerState.currentPage
                        val width by animateDpAsState(
                            targetValue = if (active) 28.dp else 8.dp,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
                            label = "pageDotWidth"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (active) colors.invBg else colors.borderStrong,
                            animationSpec = tween(220),
                            label = "pageDotColor"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(width)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (pagerState.currentPage > 0) {
                        LatchPillButton(
                            text = "Back",
                            secondary = true,
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                }
                            },
                            modifier = Modifier.weight(0.36f)
                        )
                    }

                    val isLast = pagerState.currentPage == 3
                    LatchPillButton(
                        text = if (isLast) "ENTER LATCH." else "CONTINUE",
                        accentRed = isLast,
                        onClick = {
                            if (isLast) {
                                onFinish()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            }
                        },
                        modifier = Modifier.weight(0.64f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeVisualPage() {
    val colors = LocalLatchColors.current
    val infinite = rememberInfiniteTransition(label = "heroLogoRings")
    val wave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "heroWave"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // Animated Hero Logo with Liquid Glass Frame & Sonar Rings
        Box(
            modifier = Modifier.size(204.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                for (i in 0..2) {
                    val p = (wave + i * 0.33f) % 1f
                    val radius = 56.dp.toPx() + p * 44.dp.toPx()
                    drawCircle(
                        color = colors.signalRed.copy(alpha = (1f - p) * 0.36f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color.Black)
                    .border(
                        1.5.dp,
                        Brush.linearGradient(listOf(colors.glassRimStart, colors.signalRed.copy(alpha = 0.45f), colors.glassRimEnd)),
                        RoundedCornerShape(30.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_latch_brand),
                    contentDescription = "LATCH Logo",
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "LATCH.",
                style = LatchTypography.heroDisplay,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Own your Bluetooth on crowded buses. Claim your earbuds in under a second and kick unapproved devices automatically.",
                style = LatchTypography.body,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )
        }

        // Two visual feature pillars
        LatchCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            VisualFeatureRow(
                icon = Icons.Outlined.Bolt,
                accentRed = true,
                title = "Sub-Second Bus Mode",
                desc = "Polls your starred earbuds every 800ms before nearby phones can hijack them, then stops automatically."
            )
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.borderHairline.copy(alpha = 0.6f))
            )
            Spacer(modifier = Modifier.height(14.dp))
            VisualFeatureRow(
                icon = Icons.Outlined.Shield,
                accentRed = false,
                title = "MAC Whitelist Firewall",
                desc = "Only trusted devices may stay connected. Unknown connections are auto-kicked via Shizuku or flagged instantly."
            )
        }
    }
}

@Composable
private fun BusModeHowToPage() {
    val colors = LocalLatchColors.current
    val infinite = rememberInfiniteTransition(label = "busDemo")
    val progress by infinite.animateFloat(
        initialValue = 0.12f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "demoBar"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "HOW TO USE BUS MODE",
            style = LatchTypography.microHeader,
            color = colors.signalRed
        )
        Text(
            text = "Tap once before you open your earbud case.",
            style = LatchTypography.screenTitle,
            color = colors.inkPrimary
        )

        // Visual Mini Quick-Settings Tile Preview
        LatchCard(
            cornerRadius = 24.dp,
            highlightArmed = true,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.invBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = colors.invInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "LATCH Bus Mode",
                            style = LatchTypography.itemTitle,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "Quick Settings Tile · Armed · 42s",
                            style = LatchTypography.monoSub,
                            color = colors.signalRed
                        )
                    }
                }
                LatchLedDot(armed = true, connected = false, size = 10.dp)
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(colors.borderHairline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(colors.signalRed)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "HUNTING TARGET · 800MS POLL → HAPTIC TICK ON CLAIM",
                style = LatchTypography.monoBadge,
                color = colors.inkSecondary
            )
        }

        // 3 Step Cards
        StepGuideCard(
            step = "01",
            icon = Icons.Outlined.Star,
            title = "Star Your Earbuds",
            desc = "Go to the Devices tab and tap the ★ Star button next to your primary earbuds. They are auto-trusted."
        )
        StepGuideCard(
            step = "02",
            icon = Icons.Outlined.Lock,
            title = "Arm Before Popping The Lid",
            desc = "Pull down Quick Settings and tap LATCH Bus Mode (or tap Arm Bus Mode in the app) right before opening your case."
        )
        StepGuideCard(
            step = "03",
            icon = Icons.Outlined.Bolt,
            title = "Feel The Tick — You Won",
            desc = "LATCH snaps A2DP/HFP audio to your phone in <1s, fires a crisp haptic tick, and stops itself to save battery."
        )
    }
}

@Composable
private fun WhitelistShizukuPage(shizukuStatus: ShizukuStatus) {
    val colors = LocalLatchColors.current
    var showShizukuSteps by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "WHITELIST FIREWALL",
            style = LatchTypography.microHeader,
            color = colors.inkSecondary
        )
        Text(
            text = "Two defense modes. Zero root required.",
            style = LatchTypography.screenTitle,
            color = colors.inkPrimary
        )

        // Mode A Card
        LatchCard(
            cornerRadius = 22.dp,
            highlightArmed = shizukuStatus.isReady,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LatchTag(text = "MODE A · RECOMMENDED", isAlert = true)
                LatchTag(text = if (shizukuStatus.isReady) "ACTIVE" else "SHIZUKU")
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Auto-Kick via Shizuku (<200ms)",
                style = LatchTypography.targetName,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Silently disconnects unapproved Bluetooth devices in under 200ms and unlocks full privileged Fast-Claim without rooting your phone.",
                style = LatchTypography.body,
                color = colors.inkSecondary
            )
        }

        // Mode B Card
        LatchCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LatchTag(text = "MODE B · BUILT-IN FALLBACK")
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Alert-Only Watchdog",
                style = LatchTypography.targetName,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Works out-of-the-box without Shizuku. Fires a vibrating heads-up alert with one-tap BT Settings, Approve Once (30m), or Trust Forever.",
                style = LatchTypography.body,
                color = colors.inkSecondary
            )
        }

        // Expandable 60-Second Shizuku Setup Guide
        LatchCard(
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.springClickable { showShizukuSteps = !showShizukuSteps }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HOW TO ENABLE SHIZUKU IN 60 SECONDS",
                    style = LatchTypography.monoBadge,
                    color = colors.inkPrimary
                )
                Icon(
                    imageVector = if (showShizukuSteps) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedVisibility(
                visible = showShizukuSteps,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "1. Install Shizuku from Play Store / GitHub.",
                        style = LatchTypography.body,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "2. Open Shizuku → Start via Wireless Debugging (pair once with the 6-digit code).",
                        style = LatchTypography.body,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "3. Return to LATCH → tap Grant on the next screen or in Setup. The badge turns AUTO-KICK.",
                        style = LatchTypography.body,
                        color = colors.inkSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSetupChecklistPage(
    health: SystemHealthState,
    shizukuStatus: ShizukuStatus,
    onRequestPermissions: () -> Unit,
    onOpenBatteryExemption: () -> Unit,
    onRequestShizuku: () -> Unit
) {
    val colors = LocalLatchColors.current
    val permsDone = health.hasBluetoothPermissions && health.hasNotificationPermission

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "PRE-FLIGHT CHECKLIST",
            style = LatchTypography.microHeader,
            color = colors.inkSecondary
        )
        Text(
            text = "Ready your phone in 3 quick taps.",
            style = LatchTypography.screenTitle,
            color = colors.inkPrimary
        )

        ChecklistItemCard(
            icon = Icons.Outlined.Bluetooth,
            title = "Bluetooth & Alerts",
            subtitle = if (permsDone) "Granted — LATCH can see paired buds & alert you." else "Required to read paired devices & fire heads-up alerts.",
            done = permsDone,
            actionLabel = if (permsDone) "Ready" else "Grant",
            onAction = onRequestPermissions
        )

        ChecklistItemCard(
            icon = Icons.Outlined.BatteryChargingFull,
            title = "Disable Battery Optimization",
            subtitle = if (health.isBatteryExempt) "Exempt — Realme UI / Android won't kill guard receiver." else "Recommended so ColorOS / Realme UI keeps Whitelist active.",
            done = health.isBatteryExempt,
            actionLabel = if (health.isBatteryExempt) "Exempt" else "Fix",
            onAction = onOpenBatteryExemption
        )

        ChecklistItemCard(
            icon = Icons.Outlined.Shield,
            title = "Shizuku Auto-Kick (Optional)",
            subtitle = when {
                shizukuStatus.isReady -> "Connected — Auto-Kick & Fast-Claim unlocked."
                shizukuStatus.isRunning -> "Shizuku detected! Tap Grant to authorize LATCH."
                else -> "Optional — skip to use built-in Alert-Only mode."
            },
            done = shizukuStatus.isReady,
            actionLabel = when {
                shizukuStatus.isReady -> "Bound"
                shizukuStatus.isRunning -> "Grant"
                else -> "Check"
            },
            onAction = onRequestShizuku
        )

        LatchCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Text(
                text = "PRO TIP · ADD THE QUICK SETTINGS TILE",
                style = LatchTypography.monoBadge,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Swipe down twice from your status bar → tap Edit tiles → drag \"LATCH Bus Mode\" into your top row for 1-tap bus arming.",
                style = LatchTypography.body,
                color = colors.inkSecondary
            )
        }
    }
}

@Composable
private fun VisualFeatureRow(
    icon: ImageVector,
    accentRed: Boolean,
    title: String,
    desc: String
) {
    val colors = LocalLatchColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (accentRed) colors.signalRed.copy(alpha = 0.14f) else colors.glassRecessed)
                .border(
                    1.dp,
                    if (accentRed) colors.signalRed.copy(alpha = 0.55f) else colors.borderHairline,
                    RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accentRed) colors.signalRed else colors.inkPrimary,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = LatchTypography.itemTitle, color = colors.inkPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = desc, style = LatchTypography.body, color = colors.inkSecondary)
        }
    }
}

@Composable
private fun StepGuideCard(
    step: String,
    icon: ImageVector,
    title: String,
    desc: String
) {
    val colors = LocalLatchColors.current
    LatchCard(cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.glassRecessed)
                    .border(1.dp, colors.borderHairline, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = step,
                        style = LatchTypography.monoBadge,
                        color = colors.signalRed
                    )
                    Text(
                        text = title,
                        style = LatchTypography.itemTitle,
                        color = colors.inkPrimary
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = desc,
                    style = LatchTypography.body,
                    color = colors.inkSecondary
                )
            }
        }
    }
}

@Composable
private fun ChecklistItemCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    done: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = LocalLatchColors.current
    LatchCard(cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (done) colors.invBg else colors.glassRecessed)
                        .border(1.dp, if (done) colors.invBg else colors.borderHairline, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (done) Icons.Outlined.CheckCircle else icon,
                        contentDescription = null,
                        tint = if (done) colors.invInk else colors.inkPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Text(text = title, style = LatchTypography.itemTitle, color = colors.inkPrimary)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = subtitle, style = LatchTypography.body, color = colors.inkSecondary)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            LatchSmallPillButton(
                text = actionLabel,
                solid = !done,
                onClick = onAction
            )
        }
    }
}
