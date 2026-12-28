package com.latch.btguard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Headphones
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
import com.latch.btguard.ui.components.LatchCard
import com.latch.btguard.ui.components.LatchMechanicalSwitch
import com.latch.btguard.ui.components.LatchPillButton
import com.latch.btguard.ui.components.LatchProgressBar
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.components.LatchTag
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors

@Composable
fun GuardScreen(
    settings: LatchSettingsState,
    busState: BusModeRuntimeState,
    shizukuStatus: ShizukuStatus,
    health: SystemHealthState,
    primaryDevice: BtDeviceItem?,
    onToggleBusMode: () -> Unit,
    onToggleGuard: (Boolean) -> Unit,
    onOpenDevices: () -> Unit,
    onOpenLogs: () -> Unit,
    onRequestPermissions: () -> Unit,
    onFixBatteryOptimization: () -> Unit
) {
    val colors = LocalLatchColors.current
    val autoKickEffective = settings.preferShizuku && shizukuStatus.isReady

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Inline Permission Warning Chip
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

        // Inline Battery Optimization Warning Chip (ColorOS / Realme UI)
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

        // Hero Primary Target Card
        item(key = "primary_target") {
            LatchCard(
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PRIMARY TARGET · FAST-CLAIM",
                            style = LatchTypography.microHeader,
                            color = colors.inkSecondary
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
                            primaryDevice?.isConnected == true || busState.targetConnected -> "CONNECTED"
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
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.bgRecessed)
                            .border(1.dp, colors.borderHairline, RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenDevices),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Headphones,
                            contentDescription = "Select primary earbuds",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Recessed Bus Meter
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.bgRecessed)
                        .border(1.dp, colors.borderHairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val timerText = when {
                            busState.isArmed -> "${busState.remainingSec}s"
                            primaryDevice?.isConnected == true || busState.targetConnected -> "LOCKED"
                            else -> "${settings.busModeTimeoutSec}s"
                        }
                        val statusText = when {
                            busState.isArmed -> "HUNTING TARGET · 800MS POLL"
                            primaryDevice?.isConnected == true || busState.targetConnected -> "CLAIMED · AUDIO SECURE"
                            else -> "READY FOR BUS"
                        }
                        Text(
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
                        primaryDevice?.isConnected == true || busState.targetConnected -> 1f
                        else -> 0f
                    }
                    LatchProgressBar(progress = progress, armed = busState.isArmed)
                }

                Spacer(modifier = Modifier.height(14.dp))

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
                    }
                )
            }
        }

        // KPI Strip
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
                    Text(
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
                    Text(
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

        // Latest Event Card (Compact Activity Preview)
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
                    Text(
                        text = "No Bluetooth events logged yet. Star your earbuds in Devices and arm Bus Mode before opening the case.",
                        style = LatchTypography.body,
                        color = colors.inkMuted
                    )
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
        cornerRadius = 16.dp,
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
