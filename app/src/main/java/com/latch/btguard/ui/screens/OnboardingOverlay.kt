package com.latch.btguard.ui.screens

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
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import com.latch.btguard.ui.SystemHealthState
import com.latch.btguard.ui.components.LatchAmbientBackdrop
import com.latch.btguard.ui.components.LatchCard
import com.latch.btguard.ui.components.LatchLedDot
import com.latch.btguard.ui.components.LatchPillButton
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.components.LatchTag
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors
import kotlinx.coroutines.launch

@Composable
fun OnboardingOverlay(
    health: SystemHealthState,
    onRequestPermissions: () -> Unit,
    onOpenBatteryExemption: () -> Unit,
    onFinish: () -> Unit
) {
    val colors = LocalLatchColors.current
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
    ) {
        LatchAmbientBackdrop(armed = pagerState.currentPage == 1)

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LatchTag(text = "GUIDE · 0${pagerState.currentPage + 1} / 03")
                LatchSmallPillButton(
                    text = if (pagerState.currentPage == 2) "Done" else "Skip",
                    onClick = onFinish
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { page ->
                when (page) {
                    0 -> WelcomeVisualPage()
                    1 -> BusModeHowToPage()
                    2 -> QuickSetupChecklistPage(
                        health = health,
                        onRequestPermissions = onRequestPermissions,
                        onOpenBatteryExemption = onOpenBatteryExemption
                    )
                }
            }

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
                    repeat(3) { idx ->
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
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            },
                            modifier = Modifier.weight(0.36f)
                        )
                    }

                    val isLast = pagerState.currentPage == 2
                    LatchPillButton(
                        text = if (isLast) "ENTER LATCH." else "CONTINUE",
                        accentRed = isLast,
                        onClick = {
                            if (isLast) onFinish()
                            else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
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
            Text(text = "LATCH.", style = LatchTypography.heroDisplay, color = colors.inkPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "100% native Bluetooth control. Claim your earbuds in under a second, manage multiple buds, and stay protected with zero root or Shizuku.",
                style = LatchTypography.body,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )
        }

        LatchCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            VisualFeatureRow(
                icon = Icons.Outlined.Bolt,
                accentRed = true,
                title = "Multi-Bud Bus Mode & Single-Bud Mono",
                desc = "Star up to 3 priority devices, switch active audio in one tap, or toggle safe Single-Bud Mono mode."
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
                title = "Native Whitelist Guard & Auto-Synced Tiles",
                desc = "Instant vibrating alerts for unknown connections, plus top-navbar Quick Settings tiles that stay synced."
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
        Text(text = "HOW TO USE BUS MODE", style = LatchTypography.microHeader, color = colors.signalRed)
        Text(text = "Tap once before you open your earbud case.", style = LatchTypography.screenTitle, color = colors.inkPrimary)

        LatchCard(cornerRadius = 24.dp, highlightArmed = true, contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(colors.invBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Outlined.Lock, contentDescription = null, tint = colors.invInk, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text(text = "LATCH Bus", style = LatchTypography.itemTitle, color = colors.inkPrimary)
                        Text(text = "Quick Settings Tile · 42s · Daily Buds", style = LatchTypography.monoSub, color = colors.signalRed)
                    }
                }
                LatchLedDot(armed = true, connected = false, size = 10.dp)
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(colors.borderHairline)) {
                Box(modifier = Modifier.fillMaxWidth(progress).height(6.dp).clip(CircleShape).background(colors.signalRed))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = "HUNTING TARGET · 800MS POLL → HAPTIC TICK ON CLAIM", style = LatchTypography.monoBadge, color = colors.inkSecondary)
        }

        StepGuideCard("01", Icons.Outlined.Star, "Star & Rename Your Buds", "Open Devices, star up to 3 priority buds, and tap the pencil icon to customize their names and volume memory.")
        StepGuideCard("02", Icons.Outlined.Lock, "Arm From Top Bar or Widget", "Tap LATCH Bus in Quick Settings or your frosted DOT home widget right before opening your case.")
        StepGuideCard("03", Icons.Outlined.Bolt, "Instant Claim & Auto-Off", "LATCH locks audio to your phone, fires a crisp haptic tick, and turns the Bus Mode tile off automatically.")
    }
}

@Composable
private fun QuickSetupChecklistPage(
    health: SystemHealthState,
    onRequestPermissions: () -> Unit,
    onOpenBatteryExemption: () -> Unit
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
        Text(text = "PRE-FLIGHT CHECKLIST", style = LatchTypography.microHeader, color = colors.inkSecondary)
        Text(text = "Ready your phone in 2 quick taps.", style = LatchTypography.screenTitle, color = colors.inkPrimary)

        ChecklistItemCard(
            icon = Icons.Outlined.Bluetooth,
            title = "Bluetooth & Alerts",
            subtitle = if (permsDone) "Granted — LATCH can see paired buds & fire alerts." else "Required to read paired devices & fire heads-up alerts.",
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

        LatchCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
            Text(text = "PRO TIP · ADD DOT WIDGETS & QUICK TILES", style = LatchTypography.monoBadge, color = colors.inkPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Open Setup anytime to pin frosted DOT home widgets (2×2 Pod, 4×2 Fleet Deck, 3×1 Capsule) or add LATCH Bus, Guard, and Mono tiles to your top bar.",
                style = LatchTypography.body,
                color = colors.inkSecondary
            )
        }
    }
}

@Composable
private fun VisualFeatureRow(icon: ImageVector, accentRed: Boolean, title: String, desc: String) {
    val colors = LocalLatchColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (accentRed) colors.signalRed.copy(alpha = 0.14f) else colors.glassRecessed)
                .border(1.dp, if (accentRed) colors.signalRed.copy(alpha = 0.55f) else colors.borderHairline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = if (accentRed) colors.signalRed else colors.inkPrimary, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = LatchTypography.itemTitle, color = colors.inkPrimary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = desc, style = LatchTypography.body, color = colors.inkSecondary)
        }
    }
}

@Composable
private fun StepGuideCard(step: String, icon: ImageVector, title: String, desc: String) {
    val colors = LocalLatchColors.current
    LatchCard(cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(colors.glassRecessed).border(1.dp, colors.borderHairline, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = step, style = LatchTypography.monoBadge, color = colors.signalRed)
                    Text(text = title, style = LatchTypography.itemTitle, color = colors.inkPrimary)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = desc, style = LatchTypography.body, color = colors.inkSecondary)
            }
        }
    }
}

@Composable
private fun ChecklistItemCard(icon: ImageVector, title: String, subtitle: String, done: Boolean, actionLabel: String, onAction: () -> Unit) {
    val colors = LocalLatchColors.current
    LatchCard(cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (done) colors.invBg else colors.glassRecessed)
                        .border(1.dp, if (done) colors.invBg else colors.borderHairline, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = if (done) Icons.Outlined.CheckCircle else icon, contentDescription = null, tint = if (done) colors.invInk else colors.inkPrimary, modifier = Modifier.size(19.dp))
                }
                Column {
                    Text(text = title, style = LatchTypography.itemTitle, color = colors.inkPrimary)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = subtitle, style = LatchTypography.body, color = colors.inkSecondary)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            LatchSmallPillButton(text = actionLabel, solid = !done, onClick = onAction)
        }
    }
}
