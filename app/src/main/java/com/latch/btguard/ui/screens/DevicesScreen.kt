package com.latch.btguard.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.latch.btguard.ui.BtDeviceItem
import com.latch.btguard.ui.LatchViewModel
import com.latch.btguard.ui.components.LatchBatteryPill
import com.latch.btguard.ui.components.LatchCard
import com.latch.btguard.ui.components.LatchLedDot
import com.latch.btguard.ui.components.LatchMechanicalSwitch
import com.latch.btguard.ui.components.LatchSegmentedControl
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.components.LatchTag
import com.latch.btguard.ui.components.springClickable
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors

@Composable
fun DevicesScreen(
    devices: List<BtDeviceItem>,
    busyMac: String?,
    hasBtPermission: Boolean,
    onStarDevice: (String) -> Unit,
    onToggleTrust: (String, Boolean) -> Unit,
    onConnectDevice: (String) -> Unit,
    onDisconnectDevice: (String) -> Unit,
    onEditDevice: (BtDeviceItem) -> Unit,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "filter_bar") {
            LatchSegmentedControl(
                options = listOf("All Paired", "Trusted"),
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
                    text = "STAR UP TO 3 · TAP PENCIL TO RENAME",
                    style = LatchTypography.monoBadge,
                    color = colors.inkSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.glassSurface)
                            .border(
                                1.dp,
                                Brush.linearGradient(listOf(colors.glassRimStart, colors.glassRimEnd)),
                                CircleShape
                            )
                            .springClickable(pressedScale = 0.88f, onClick = onRefresh),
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

        item(key = "manual_add_wrapper") {
            AnimatedVisibility(
                visible = showAddForm,
                enter = expandVertically(spring(dampingRatio = 0.82f)) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                LatchCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "PRE-TRUST BY MAC ADDRESS",
                        style = LatchTypography.microHeader,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MonoTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        placeholder = "Device name (e.g. Daily Bus Buds)"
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
                    LatchSmallPillButton(text = "Open BT Settings", onClick = onOpenBtSettings)
                }
            }
        } else {
            items(filtered, key = { it.macAddress }) { dev ->
                DeviceRowCard(
                    device = dev,
                    isBusy = busyMac.equals(dev.macAddress, ignoreCase = true),
                    onStar = { onStarDevice(dev.macAddress) },
                    onToggleTrust = { onToggleTrust(dev.macAddress, it) },
                    onConnect = { onConnectDevice(dev.macAddress) },
                    onDisconnect = { onDisconnectDevice(dev.macAddress) },
                    onEdit = { onEditDevice(dev) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun DeviceRowCard(
    device: BtDeviceItem,
    isBusy: Boolean,
    onStar: () -> Unit,
    onToggleTrust: (Boolean) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLatchColors.current
    val isStarred = device.priorityRank != null
    val starScale by animateFloatAsState(
        targetValue = if (isStarred) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "starScale"
    )
    val starBg by animateColorAsState(
        targetValue = if (isStarred) colors.invBg else colors.glassRecessed,
        label = "starBg"
    )
    val starTint by animateColorAsState(
        targetValue = if (isStarred) colors.invInk else colors.inkMuted,
        label = "starTint"
    )

    LatchCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Transparent Nano Banana Hardware Thumbnail
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(colors.glassRecessed)
                    .border(
                        1.dp,
                        if (device.isConnected) colors.inkPrimary.copy(alpha = 0.45f) else colors.borderHairline,
                        RoundedCornerShape(15.dp)
                    )
                    .padding(5.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = device.category.drawableRes),
                    contentDescription = device.category.shortLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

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
                    // Rename / Customize pencil button
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(colors.glassRecessed)
                            .springClickable(pressedScale = 0.85f, onClick = onEdit),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Rename or customize device",
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (device.priorityRank != null) {
                        LatchTag(text = if (device.priorityRank == 1) "TARGET #1" else "FLEET #${device.priorityRank}")
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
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

                if (device.batteryLevel != null || !device.codecLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        device.batteryLevel?.let { pct -> LatchBatteryPill(batteryPct = pct) }
                        device.codecLabel?.let { codec -> LatchTag(text = codec) }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (device.isBonded) {
                LatchSmallPillButton(
                    text = when {
                        isBusy -> "Working..."
                        device.isConnected -> "Disconnect"
                        else -> "Connect"
                    },
                    solid = !device.isConnected && !isBusy,
                    accentRed = device.isConnected && !isBusy,
                    onClick = {
                        if (!isBusy) {
                            if (device.isConnected) onDisconnect() else onConnect()
                        }
                    }
                )
            } else {
                LatchTag(text = "PRE-TRUSTED")
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .graphicsLayer {
                            scaleX = starScale
                            scaleY = starScale
                        }
                        .clip(CircleShape)
                        .background(starBg)
                        .border(
                            1.dp,
                            if (isStarred) colors.invBg else colors.borderHairline,
                            CircleShape
                        )
                        .springClickable(pressedScale = 0.86f, onClick = onStar),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isStarred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Add to Priority Bus Mode Fleet",
                        tint = starTint,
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
            .background(colors.glassRecessed)
            .border(1.dp, colors.borderHairline, shape)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, style = LatchTypography.body, color = colors.inkMuted)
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
