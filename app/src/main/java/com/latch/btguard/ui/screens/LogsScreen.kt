package com.latch.btguard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.latch.btguard.data.ActivityLogEntry
import com.latch.btguard.ui.components.LatchCard
import com.latch.btguard.ui.components.LatchSegmentedControl
import com.latch.btguard.ui.components.LatchSmallPillButton
import com.latch.btguard.ui.components.LatchTag
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors

@Composable
fun LogsScreen(
    logs: List<ActivityLogEntry>,
    trustedMacs: Set<String>,
    onTrustFromLog: (String, String) -> Unit,
    onClearLogs: () -> Unit
) {
    val colors = LocalLatchColors.current
    var filterIndex by remember { mutableIntStateOf(0) }

    val filtered = remember(logs, filterIndex) {
        when (filterIndex) {
            1 -> logs.filter { it.type == "blocked" }
            2 -> logs.filter { it.type == "claimed" || it.type == "allowed" }
            else -> logs
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "log_filter") {
            LatchSegmentedControl(
                options = listOf("All", "Blocked", "Claimed"),
                selectedIndex = filterIndex,
                onSelect = { filterIndex = it }
            )
        }

        if (logs.isNotEmpty()) {
            item(key = "log_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LAST ${logs.size} EVENTS (MAX 20)",
                        style = LatchTypography.monoBadge,
                        color = colors.inkSecondary
                    )
                    LatchSmallPillButton(
                        text = "Clear",
                        onClick = onClearLogs
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty_logs") {
                LatchCard {
                    Text(
                        text = "No matching events yet. Bus Mode latches and blocked Bluetooth devices appear here in real time.",
                        style = LatchTypography.body,
                        color = colors.inkSecondary
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val isBlocked = item.type == "blocked"
                val isAlreadyTrusted = trustedMacs.any { it.equals(item.macAddress, ignoreCase = true) }
                val tagLabel = when (item.type) {
                    "blocked" -> "KICKED"
                    "allowed" -> "ALLOWED"
                    else -> "LATCHED"
                }

                val shape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(colors.bgCard)
                        .border(1.dp, colors.borderHairline, shape)
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LatchTag(text = tagLabel, isAlert = isBlocked)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.deviceName,
                                style = LatchTypography.itemTitle,
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.timestampLabel} · ${item.detail}",
                                style = LatchTypography.monoSub,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (isBlocked && !isAlreadyTrusted && item.macAddress.contains(":")) {
                        Spacer(modifier = Modifier.width(8.dp))
                        LatchSmallPillButton(
                            text = "Trust",
                            onClick = { onTrustFromLog(item.deviceName, item.macAddress) }
                        )
                    }
                }
            }
        }
    }
}
