package com.latch.btguard.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.latch.btguard.data.CustomDeviceProfile
import com.latch.btguard.ui.BtDeviceItem
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors
import com.latch.btguard.util.DeviceCategory
import kotlin.math.roundToInt

/**
 * Frosted Liquid Glass modal sheet for renaming any Bluetooth device, overriding its
 * Nano Banana hardware icon category, and setting per-device volume memory.
 */
@Composable
fun DeviceCustomizeSheet(
    device: BtDeviceItem,
    existingProfile: CustomDeviceProfile?,
    onDismiss: () -> Unit,
    onSave: (CustomDeviceProfile) -> Unit
) {
    val colors = LocalLatchColors.current
    var nameText by remember(device.macAddress) {
        mutableStateOf(existingProfile?.customName ?: device.name)
    }
    var selectedCategory by remember(device.macAddress) {
        mutableStateOf(
            existingProfile?.iconCategoryName
                ?.let { runCatching { DeviceCategory.valueOf(it) }.getOrNull() }
                ?: device.category
        )
    }
    var volumeMemoryOn by remember(device.macAddress) {
        mutableStateOf(existingProfile?.savedVolumePct != null)
    }
    var volumePct by remember(device.macAddress) {
        mutableIntStateOf(existingProfile?.savedVolumePct ?: 60)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.56f else 0.28f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .liquidGlassSurface(
                    shape = sheetShape,
                    cornerRadiusDp = 28.dp,
                    blurRadius = 28.dp,
                    tintColor = colors.glassDock
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Drag handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.borderStrong)
            )

            // Title Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CUSTOMIZE DEVICE",
                        style = LatchTypography.itemTitle,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = device.macAddress,
                        style = LatchTypography.monoSub,
                        color = colors.inkSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.glassRecessed)
                        .border(1.dp, colors.borderHairline, CircleShape)
                        .springClickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Custom Name Input
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "NAME",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                val fieldShape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(fieldShape)
                        .background(colors.glassRecessed)
                        .border(1.dp, colors.borderStrong, fieldShape)
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                ) {
                    if (nameText.isEmpty()) {
                        Text(
                            text = device.name,
                            style = LatchTypography.body,
                            color = colors.inkMuted
                        )
                    }
                    BasicTextField(
                        value = nameText,
                        onValueChange = { nameText = it },
                        singleLine = true,
                        textStyle = LatchTypography.itemTitle.copy(color = colors.inkPrimary),
                        cursorBrush = SolidColor(colors.inkPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Hardware Icon Type Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "DEVICE TYPE",
                    style = LatchTypography.microHeader,
                    color = colors.inkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeviceCategory.entries.forEach { cat ->
                        val selected = cat == selectedCategory
                        val tileShape = RoundedCornerShape(16.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(tileShape)
                                .background(if (selected) colors.invBg.copy(alpha = 0.12f) else colors.glassRecessed)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) colors.inkPrimary else colors.borderHairline,
                                    shape = tileShape
                                )
                                .springClickable(pressedScale = 0.94f) { selectedCategory = cat }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Image(
                                painter = painterResource(id = cat.drawableRes),
                                contentDescription = cat.shortLabel,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = cat.shortLabel,
                                style = LatchTypography.monoBadge,
                                color = if (selected) colors.inkPrimary else colors.inkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Per-Device Volume Memory
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (volumeMemoryOn) "VOLUME MEMORY · ${volumePct}%" else "VOLUME MEMORY · OFF",
                        style = LatchTypography.microHeader,
                        color = colors.inkSecondary
                    )
                    LatchMechanicalSwitch(
                        checked = volumeMemoryOn,
                        onCheckedChange = { volumeMemoryOn = it }
                    )
                }

                if (volumeMemoryOn) {
                    Slider(
                        value = volumePct.toFloat(),
                        onValueChange = { volumePct = it.roundToInt().coerceIn(5, 100) },
                        valueRange = 5f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.inkPrimary,
                            activeTrackColor = colors.inkPrimary,
                            inactiveTrackColor = colors.borderHairline
                        )
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LatchPillButton(
                    text = "RESET",
                    secondary = true,
                    onClick = {
                        onSave(CustomDeviceProfile(macAddress = device.macAddress))
                    },
                    modifier = Modifier.weight(0.35f)
                )
                LatchPillButton(
                    text = "SAVE",
                    onClick = {
                        onSave(
                            CustomDeviceProfile(
                                macAddress = device.macAddress,
                                customName = nameText.trim().takeIf { it.isNotBlank() },
                                iconCategoryName = selectedCategory.name,
                                savedVolumePct = if (volumeMemoryOn) volumePct else null
                            )
                        )
                    },
                    modifier = Modifier.weight(0.65f)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
