package com.latch.btguard.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.latch.btguard.data.LatchSettingsState
import com.latch.btguard.service.BusModeRuntimeState
import com.latch.btguard.ui.BtDeviceItem
import com.latch.btguard.ui.SystemHealthState
import com.latch.btguard.ui.components.LatchBatteryPill
import com.latch.btguard.ui.components.LatchBusSonarOverlay
import com.latch.btguard.ui.components.LatchCard
import com.latch.btguard.ui.components.LatchLedDot
import com.latch.btguard.ui.components.LatchMechanicalSwitch
import com.latch.btguard.ui.components.LatchPillButton
import com.latch.btguard.ui.components.LatchProgressBar
import com.latch.btguard.ui.components.LatchRadarVisualizer
import com.latch.btguard.ui.components.LatchRollingText
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.components.LatchTag
import com.latch.btguard.ui.components.liquidGlassSurface
import com.latch.btguard.ui.components.springClickable
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors
import com.latch.btguard.util.DeviceVisualMapper

@Composable
fun GuardScreen(
    settings: LatchSettingsState,
    busState: BusModeRuntimeState,
    health: SystemHealthState,
    primaryDevice: BtDeviceItem?,
    connectedFleet: List<BtDeviceItem>,
    onToggleBusMode: () -> Unit,
    onToggleGuard: (Boolean) -> Unit,
    onToggleSingleBud: (Boolean) -> Unit,
    onOpenMonoAccessibility: () -> Unit,
    onSwitchFleetDevice: (String) -> Unit,
    onOpenMediaOutput: () -> Unit,
    onPingBuds: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenTutorial: () -> Unit,
    onRequestPermissions: () -> Unit,
    onFixBatteryOptimization: () -> Unit
) {
    val colors = LocalLatchColors.current
    val isConnected = primaryDevice?.isConnected == true || busState.targetConnected
    val liveBattery = primaryDevice?.batteryLevel ?: busState.targetBatteryPct
    val liveCodec = primaryDevice?.codecLabel ?: busState.targetCodec
    val uptimeLabel = primaryDevice?.uptimeLabel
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
                    subtitle = "Disable optimization so Realme UI / Android keeps the guard receiver alive.",
                    actionLabel = "Exempt",
                    onAction = onFixBatteryOptimization
                )
            }
        }

        // Hero Primary Target Card with Radar Sweep, Floating Hardware Visual, Battery, Single-Bud & Bus Controls
        item(key = "primary_target") {
            LatchCard(
                cornerRadius = 28.dp,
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
                        val connWord = when {
                            busState.isArmed -> "SCANNING"
                            isConnected && !uptimeLabel.isNullOrBlank() -> "CONNECTED · $uptimeLabel"
                            isConnected -> "CONNECTED"
                            else -> "STANDBY"
                        }
                        val macLabel = primaryDevice?.macAddress ?: busState.targetMac
                        Text(
                            text = if (macLabel != null) "$connWord · ${macLabel.takeLast(8)}" else "Tap Devices to star your earbuds",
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
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!liveCodec.isNullOrBlank()) {
                                LatchTag(text = liveCodec)
                            }
                            if (settings.singleBudModeEnabled) {
                                LatchTag(text = "1-BUD MONO", isAlert = true)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LatchRadarVisualizer(
                    hardwareDrawableRes = deviceCategory.drawableRes,
                    armed = busState.isArmed,
                    connected = isConnected,
                    batteryPct = liveBattery
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Recessed Liquid Glass Bus Meter
                val meterShape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(meterShape)
                        .background(colors.glassRecessed)
                        .border(
                            1.dp,
                            if (busState.isArmed) colors.signalRed.copy(alpha = 0.50f) else colors.borderHairline,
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

                // Primary Action Row: Arm Bus Mode + Ping + Media Output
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
                        accentRed = busState.isArmed,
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

                Spacer(modifier = Modifier.height(12.dp))

                // Single-Bud Mono Quick Bar inside Hero Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.glassRecessed)
                        .border(1.dp, colors.borderHairline, RoundedCornerShape(16.dp))
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SINGLE-BUD MONO",
                            style = LatchTypography.monoBadge,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = if (settings.singleBudModeEnabled) {
                                "Safe ${settings.singleBudSafeVolumePct}% cap active" +
                                    if (health.isSystemMonoAudioOn) " · OS Mono ON" else " · Tap for OS Mono"
                            } else {
                                "Safe volume cap + 1-ear mono downmix helper"
                            },
                            style = LatchTypography.monoSub,
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (settings.singleBudModeEnabled && !health.isSystemMonoAudioOn) {
                            LatchSmallPillButton(
                                text = "OS Mono",
                                onClick = onOpenMonoAccessibility
                            )
                        }
                        LatchMechanicalSwitch(
                            checked = settings.singleBudModeEnabled,
                            onCheckedChange = onToggleSingleBud
                        )
                    }
                }
            }
        }

        // Multi-Bud Active Fleet Strip (visible whenever 1+ devices are connected)
        if (connectedFleet.isNotEmpty()) {
            item(key = "active_fleet") {
                LatchCard(
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LatchLedDot(armed = false, connected = true, size = 7.dp)
                            Text(
                                text = "ACTIVE FLEET (${connectedFleet.size} LIVE)",
                                style = LatchTypography.microHeader,
                                color = colors.inkSecondary
                            )
                        }
                        LatchSmallPillButton(
                            text = if (health.isAuracastSupported) "Output / Auracast" else "Audio Output",
                            onClick = onOpenMediaOutput
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        connectedFleet.forEach { dev ->
                            val isActive = dev.isPrimary
                            val pillShape = RoundedCornerShape(18.dp)
                            Row(
                                modifier = Modifier
                                    .liquidGlassSurface(
                                        shape = pillShape,
                                        cornerRadiusDp = 18.dp,
                                        blurRadius = 16.dp,
                                        tintColor = if (isActive) colors.glassSurface else colors.glassRecessed,
                                        borderColor = if (isActive) colors.inkPrimary.copy(alpha = 0.55f) else colors.borderHairline
                                    )
                                    .springClickable(pressedScale = 0.95f) { onSwitchFleetDevice(dev.macAddress) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = dev.category.drawableRes),
                                    contentDescription = dev.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = dev.name,
                                            style = LatchTypography.itemTitle,
                                            color = colors.inkPrimary,
                                            maxLines = 1
                                        )
                                        dev.batteryLevel?.let { pct ->
                                            Text(
                                                text = "$pct%",
                                                style = LatchTypography.monoBadge,
                                                color = if (pct <= 20) colors.signalRed else colors.inkSecondary
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (isActive) "ACTIVE TARGET" else "TAP TO SWITCH",
                                        style = LatchTypography.monoBadge,
                                        color = colors.inkMuted
                                    )
                                }
                            }
                        }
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
                        text = "ALERTED",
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
                val desc = if (!settings.guardEnabled) {
                    "Whitelist Firewall is paused. Any previously paired Bluetooth device can connect silently."
                } else {
                    "Native guard active. Unknown Bluetooth connections fire an instant vibrating alert with 1-tap BT Settings, Approve Once, or Trust Forever."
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
                    LatchSmallPillButton(text = "All Logs", onClick = onOpenLogs)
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
                        LatchSmallPillButton(text = "Guide", solid = true, onClick = onOpenTutorial)
                    }
                } else {
                    val isBlocked = latest.type == "blocked"
                    val tagText = when (latest.type) {
                        "blocked" -> "ALERT"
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
                    Text(text = title, style = LatchTypography.itemTitle, color = colors.inkPrimary)
                    Text(text = subtitle, style = LatchTypography.body, color = colors.inkSecondary)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            LatchSmallPillButton(text = actionLabel, solid = true, onClick = onAction)
        }
    }
}
