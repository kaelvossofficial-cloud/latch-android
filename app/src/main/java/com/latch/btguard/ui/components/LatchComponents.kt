package com.latch.btguard.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors

@Composable
fun LatchLedDot(
    armed: Boolean,
    connected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp
) {
    val colors = LocalLatchColors.current
    val infinite = rememberInfiniteTransition(label = "ledPulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val dotColor = when {
        armed -> colors.signalRed
        connected -> colors.inkPrimary
        else -> colors.inkMuted
    }

    Box(
        modifier = modifier
            .size(size)
            .alpha(if (armed) pulseAlpha else 1f)
            .clip(CircleShape)
            .background(dotColor)
    )
}

@Composable
fun LatchCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalLatchColors.current
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor ?: colors.bgCard)
            .border(1.dp, borderColor ?: colors.borderHairline, shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun LatchMechanicalSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLatchColors.current
    val trackBg by animateColorAsState(
        targetValue = if (checked) colors.invBg else colors.bgRecessed,
        animationSpec = tween(180),
        label = "switchTrackBg"
    )
    val trackBorder by animateColorAsState(
        targetValue = if (checked) colors.invBg else colors.borderStrong,
        animationSpec = tween(180),
        label = "switchTrackBorder"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colors.invInk else colors.inkSecondary,
        animationSpec = tween(180),
        label = "switchThumbColor"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "switchThumbOffset"
    )

    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(CircleShape)
            .background(trackBg)
            .border(1.dp, trackBorder, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch
            ) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(18.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

@Composable
fun LatchSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color? = null
) {
    val colors = LocalLatchColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(containerColor ?: colors.bgCard)
            .border(1.dp, colors.borderHairline, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) colors.invBg else Color.Transparent,
                animationSpec = tween(180),
                label = "segBg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) colors.invInk else colors.inkSecondary,
                animationSpec = tween(180),
                label = "segFg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onSelect(index) }
                    .padding(vertical = 9.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label.uppercase(),
                    style = LatchTypography.monoBadge,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun LatchPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondary: Boolean = false
) {
    val colors = LocalLatchColors.current
    val bg = if (secondary) Color.Transparent else colors.invBg
    val fg = if (secondary) colors.inkPrimary else colors.invInk
    val border = if (secondary) colors.borderStrong else colors.invBg

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = LatchTypography.button,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LatchSmallPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
    accentRed: Boolean = false
) {
    val colors = LocalLatchColors.current
    val bg = when {
        solid -> colors.invBg
        else -> Color.Transparent
    }
    val fg = when {
        solid -> colors.invInk
        accentRed -> colors.signalRed
        else -> colors.inkPrimary
    }
    val border = when {
        solid -> colors.invBg
        accentRed -> colors.signalRed
        else -> colors.borderStrong
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.uppercase(),
            style = LatchTypography.monoBadge,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun LatchTag(
    text: String,
    isAlert: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalLatchColors.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.bgRecessed)
            .border(1.dp, if (isAlert) colors.signalRed else colors.borderHairline, shape)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text.uppercase(),
            style = LatchTypography.monoBadge,
            color = if (isAlert) colors.signalRed else colors.inkPrimary,
            maxLines = 1
        )
    }
}

@Composable
fun LatchProgressBar(
    progress: Float,
    armed: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalLatchColors.current
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(colors.borderHairline)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (armed) colors.signalRed else colors.inkPrimary)
            )
        }
    }
}

@Composable
fun LatchSettingRow(
    title: String,
    subtitle: String,
    showDivider: Boolean = true,
    trailing: @Composable () -> Unit
) {
    val colors = LocalLatchColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = LatchTypography.itemTitle,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = LatchTypography.body,
                    color = colors.inkSecondary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.borderHairline)
            )
        }
    }
}
