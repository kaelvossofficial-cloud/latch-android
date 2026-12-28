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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.latch.btguard.ui.BtDeviceItem
import com.latch.btguard.ui.LatchViewModel
import com.latch.btguard.ui.components.LatchCard
import com.latch.btguard.ui.components.LatchLedDot
import com.latch.btguard.ui.components.LatchMechanicalSwitch
import com.latch.btguard.ui.components.LatchSegmentedControl
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.components.LatchTag
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors

@Composable
fun DevicesScreen(
    devices: List<BtDeviceItem>,
    hasBtPermission: Boolean,
    onStarDevice: (String) -> Unit,
    onToggleTrust: (String, Boolean) -> Unit,
    onAddManualDevice: (String, String) -> Unit,
    onRefresh: () -> Unit,
    onOpenBtSettings: () -> Unit,
    onRequestPermission: () -> Unit
) {
    val colors = LocalLatchColors.current
    var filterIndex by remember { mutableIntStateOf(0) }
    var showAddForm by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    var macInput by remember { mutableStateOf("") }
    var macError by remember { mutableStateOf(false) }

    val filtered = remember(devices, filterIndex) {
        if (filterIndex == 1) devices.filter { it.isTrusted } else devices
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "filter_bar") {
            LatchSegmentedControl(
                options = listOf("All Paired", "Trusted Only"),
                selectedIndex = filterIndex,
                onSelect = { filterIndex = it }
            )
        }

        item(key = "device_toolbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STAR = BUS TARGET · SWITCH = TRUSTED",
                    style = LatchTypography.monoBadge,
                    color = colors.inkSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colors.bgCard)
                            .border(1.dp, colors.borderHairline, CircleShape)
                            .clickable(onClick = onRefresh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh paired devices",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    LatchSmallPillButton(
                        text = if (showAddForm) "Close" else "+ MAC",
                        solid = showAddForm,
                        onClick = { showAddForm = !showAddForm }
                    )
                }
            }
        }

        if (showAddForm) {
            item(key = "manual_add_card") {
                LatchCard(cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "PRE-TRUST BY MAC ADDRESS",
                        style = LatchTypography.microHeader,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MonoTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        placeholder = "Device name (e.g. Realme Buds T300)"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MonoTextField(
                        value = macInput,
                        onValueChange = {
                            macInput = it.uppercase()
                            macError = false
                        },
                        placeholder = "MAC (AA:BB:CC:DD:EE:FF)"
                    )
                    if (macError) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Enter a valid 6-byte MAC address like A4:C1:38:9F:20:1E",
                            style = LatchTypography.monoSub,
                            color = colors.signalRed
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        LatchSmallPillButton(
                            text = "Add & Trust",
                            solid = true,
                            onClick = {
                                val cleanMac = macInput.trim().uppercase()
                                if (nameInput.isBlank() || !LatchViewModel.MAC_REGEX.matches(cleanMac)) {
                                    macError = true
                                } else {
                                    onAddManualDevice(nameInput.trim(), cleanMac)
                                    nameInput = ""
                                    macInput = ""
                                    showAddForm = false
                                }
                            }
                        )
                    }
                }
            }
        }

        if (!hasBtPermission) {
            item(key = "no_bt_perm") {
                LatchCard {
                    Text(
                        text = "Bluetooth permission is needed to read your paired devices from Android.",
                        style = LatchTypography.body,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LatchSmallPillButton(
                        text = "Grant Bluetooth Access",
                        solid = true,
                        onClick = onRequestPermission
                    )
                }
            }
        } else if (filtered.isEmpty()) {
            item(key = "empty_devices") {
                LatchCard {
                    Text(
                        text = if (filterIndex == 1) {
                            "No trusted devices yet. Switch to All Paired and toggle trust on your earbuds."
                        } else {
                            "No paired Bluetooth devices found on this phone."
                        },
                        style = LatchTypography.body,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LatchSmallPillButton(
                        text = "Open BT Settings",
                        onClick = onOpenBtSettings
                    )
                }
            }
        } else {
            items(filtered, key = { it.macAddress }) { dev ->
                DeviceRowCard(
                    device = dev,
                    onStar = { onStarDevice(dev.macAddress) },
                    onToggleTrust = { onToggleTrust(dev.macAddress, it) }
                )
            }
        }
    }
}

@Composable
private fun DeviceRowCard(
    device: BtDeviceItem,
    onStar: () -> Unit,
    onToggleTrust: (Boolean) -> Unit
) {
    val colors = LocalLatchColors.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.bgCard)
            .border(1.dp, colors.borderHairline, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LatchLedDot(armed = false, connected = device.isConnected, size = 7.dp)
                Text(
                    text = device.name,
                    style = LatchTypography.itemTitle,
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (device.isPrimary) {
                    LatchTag(text = "TARGET")
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(device.macAddress)
                    if (device.isConnected) append(" · LIVE")
                    if (!device.isBonded) append(" · MANUAL")
                },
                style = LatchTypography.monoSub,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (device.isPrimary) colors.invBg else colors.bgRecessed)
                    .border(
                        1.dp,
                        if (device.isPrimary) colors.invBg else colors.borderHairline,
                        CircleShape
                    )
                    .clickable(onClick = onStar),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (device.isPrimary) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = "Set as primary Bus Mode target",
                    tint = if (device.isPrimary) colors.invInk else colors.inkMuted,
                    modifier = Modifier.size(16.dp)
                )
            }

            LatchMechanicalSwitch(
                checked = device.isTrusted,
                onCheckedChange = onToggleTrust
            )
        }
    }
}

@Composable
private fun MonoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    val colors = LocalLatchColors.current
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.bgRecessed)
            .border(1.dp, colors.borderHairline, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = LatchTypography.body,
                color = colors.inkMuted
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = LatchTypography.body.copy(color = colors.inkPrimary),
            cursorBrush = SolidColor(colors.inkPrimary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
