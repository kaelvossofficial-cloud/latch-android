package com.latch.btguard.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.latch.btguard.data.LatchSettingsState
import com.latch.btguard.engine.ShizukuStatus
import com.latch.btguard.service.BusModeRuntimeState
import com.latch.btguard.ui.BtDeviceItem
import com.latch.btguard.ui.SystemHealthState
import com.latch.btguard.ui.components.LatchBatteryPill
import com.latch.btguard.ui.components.LatchBusSonarOverlay
import com.latch.btguard.ui.components.LatchCard
import com.latch.btguard.ui.components.LatchMechanicalSwitch
import com.latch.btguard.ui.components.LatchPillButton
import com.latch.btguard.ui.components.LatchProgressBar
import com.latch.btguard.ui.components.LatchRadarVisualizer
import com.latch.btguard.ui.components.LatchRollingText
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.components.LatchTag
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors
import com.latch.btguard.util.DeviceCategory
import com.latch.btguard.util.DeviceVisualMapper

@Composable
fun GuardScreen(
    settings: LatchSettingsState,
    busState: BusModeRuntimeState,
    shizukuStatus: ShizukuStatus,
    health: SystemHealthState,
    primaryDevice: BtDeviceItem?,
    onToggleBusMode: () -> Unit,
    onToggleGuard: (Boolean) -> Unit,
    onPingBuds: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenTutorial: () -> Unit,
    onRequestPermissions: () -> Unit,
    onFixBatteryOptimization: () -> Unit
) {
    val colors = LocalLatchColors.current
    val autoKickEffective = settings.preferShizuku && shizukuStatus.isReady
    val isConnected = primaryDevice?.isConnected == true || busState.targetConnected
    val liveBattery = primaryDevice?.batteryLevel ?: busState.targetBatteryPct
    val liveCodec = primaryDevice?.codecLabel ?: busState.targetCodec
    val deviceCategory = primaryDevice?.category
        ?: DeviceVisualMapper.classifyNameOnly(busState.targetName)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!health.hasBluetoothPermissions || !health.hasNotificationPermission) {
            item(key = "perm_warn") {
                WarningChipCard(
                    title = "Permissions Required",
                    subtitle = "Grant Bluetooth & Notification access so Bus Mode and Intruder Alerts work.",
                    actionLabel = "Grant",
                    onAction = onRequestPermissions
                )
            }
        }

        if (!health.isBatteryExempt) {
            item(key = "battery_warn") {
                WarningChipCard(
                    title = "Battery Optimization Active",
                    subtitle = "Disable optimization so Realme UI / Android doesn't kill the guard receiver.",
                    actionLabel = "Exempt",
                    onAction = onFixBatteryOptimization
                )
            }
        }

        // Hero Primary Target Card with Live Radar Sweep, Transparent Hardware Visual & Battery Telemetry
        item(key = "primary_target") {
            LatchCard(
                cornerRadius = 26.dp,
                highlightArmed = busState.isArmed,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PRIMARY TARGET · ${deviceCategory.shortLabel}",
                            style = LatchTypography.microHeader,
                            color = if (busState.isArmed) colors.signalRed else colors.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = primaryDevice?.name ?: busState.targetName ?: "No Target Selected",
                            style = LatchTypography.targetName,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val macLabel = primaryDevice?.macAddress ?: busState.targetMac
                        val connWord = when {
                            busState.isArmed -> "SCANNING"
                            isConnected -> "CONNECTED"
                            else -> "STANDBY"
                        }
                        Text(
                            text = if (macLabel != null) "$macLabel · $connWord" else "Tap Devices to star your earbuds",
                            style = LatchTypography.monoSub,
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (liveBattery != null) {
                            LatchBatteryPill(batteryPct = liveBattery)
                        }
                        if (!liveCodec.isNullOrBlank()) {
                            LatchTag(text = liveCodec)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Interactive Radar Sweep + Floating Transparent Hardware Render
                LatchRadarVisualizer(
                    hardwareDrawableRes = deviceCategory.drawableRes,
                    armed = busState.isArmed,
                    connected = isConnected,
                    batteryPct = liveBattery
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Recessed Liquid Glass Bus Meter + Live Animated Sonar Waves
                val meterShape = RoundedCornerShape(18.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(meterShape)
                        .background(colors.glassRecessed)
                        .border(
                            1.dp,
                            if (busState.isArmed) colors.signalRed.copy(alpha = 0.45f) else colors.borderHairline,
                            meterShape
                        )
                ) {
                    LatchBusSonarOverlay(
                        armed = busState.isArmed,
                        modifier = Modifier.matchParentSize()
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 15.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            val timerText = when {
                                busState.isArmed -> "${busState.remainingSec}s"
                                isConnected && liveBattery != null -> "${liveBattery}%"
                                isConnected -> "LOCKED"
                                else -> "${settings.busModeTimeoutSec}s"
                            }
                            val statusText = when {
                                busState.isArmed -> "HUNTING · 800MS POLL"
                                isConnected -> "CLAIMED · AUDIO SECURE"
                                else -> "READY FOR BUS"
                            }
                            LatchRollingText(
                                text = timerText,
                                style = LatchTypography.timerDigits,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = statusText,
                                style = LatchTypography.monoBadge,
                                color = if (busState.isArmed) colors.signalRed else colors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val progress = when {
                            busState.isArmed -> busState.remainingSec.toFloat() / busState.totalSec.coerceAtLeast(1).toFloat()
                            isConnected && liveBattery != null -> liveBattery / 100f
                            isConnected -> 1f
                            else -> 0f
                        }
                        LatchProgressBar(
                            progress = progress,
                            armed = busState.isArmed || (liveBattery != null && liveBattery <= 20)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LatchPillButton(
                        text = if (busState.isArmed) {
                            "CANCEL BUS MODE"
                        } else {
                            "ARM BUS MODE (${settings.busModeTimeoutSec}s)"
                        },
                        secondary = busState.isArmed,
                        onClick = {
                            if (primaryDevice == null && settings.primaryTargetMac == null) {
                                onOpenDevices()
                            } else {
                                onToggleBusMode()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    if (isConnected) {
                        LatchSmallPillButton(
                            text = "Ping",
                            onClick = onPingBuds
                        )
                    }
                }
            }
        }

        // KPI Strip with Rolling Digits
        item(key = "kpi_strip") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LatchCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "CLAIMED",
                        style = LatchTypography.microHeader,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LatchRollingText(
                        text = settings.claimedCount.toString(),
                        style = LatchTypography.kpiNum,
                        color = colors.inkPrimary
                    )
                }
                LatchCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "BLOCKED",
                        style = LatchTypography.microHeader,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LatchRollingText(
                        text = settings.blockedCount.toString(),
                        style = LatchTypography.kpiNum,
                        color = colors.inkPrimary
                    )
                }
            }
        }

        // Whitelist Firewall Master Card
        item(key = "firewall_card") {
            LatchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "WHITELIST FIREWALL",
                        style = LatchTypography.microHeader,
                        color = colors.inkSecondary
                    )
                    LatchMechanicalSwitch(
                        checked = settings.guardEnabled,
                        onCheckedChange = onToggleGuard
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val desc = when {
                    !settings.guardEnabled ->
                        "Whitelist Firewall is paused. Any previously paired Bluetooth device can connect."
                    autoKickEffective ->
                        "Only trusted MAC addresses may stay connected. Unknown devices are kicked automatically via Shizuku."
                    else ->
                        "Alert-Only mode active. Unknown devices trigger a vibrating heads-up prompt with 1-tap BT Settings."
                }
                Text(
                    text = desc,
                    style = LatchTypography.body,
                    color = colors.inkSecondary
                )
            }
        }

        // Latest Event Card
        item(key = "latest_event") {
            LatchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LATEST EVENT",
                        style = LatchTypography.microHeader,
                        color = colors.inkSecondary
                    )
                    LatchSmallPillButton(
                        text = "All Logs",
                        onClick = onOpenLogs
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                val latest = settings.logs.firstOrNull()
                if (latest == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                contentDescription = null,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "New to LATCH? Tap Guide for the 30-second bus walkthrough.",
                                style = LatchTypography.body,
                                color = colors.inkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LatchSmallPillButton(
                            text = "Guide",
                            solid = true,
                            onClick = onOpenTutorial
                        )
                    }
                } else {
                    val isBlocked = latest.type == "blocked"
                    val tagText = when (latest.type) {
                        "blocked" -> "KICKED"
                        "allowed" -> "ALLOWED"
                        else -> "LATCHED"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LatchTag(text = tagText, isAlert = isBlocked)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = latest.deviceName,
                                style = LatchTypography.itemTitle,
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${latest.timestampLabel} · ${latest.detail}",
                                style = LatchTypography.monoSub,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WarningChipCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = LocalLatchColors.current
    LatchCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        borderColor = colors.signalRed.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = colors.signalRed,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = LatchTypography.itemTitle,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = subtitle,
                        style = LatchTypography.body,
                        color = colors.inkSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            LatchSmallPillButton(
                text = actionLabel,
                solid = true,
                onClick = onAction
            )
        }
    }
}
