package com.latch.btguard.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.latch.btguard.ui.theme.LatchTypography
import com.latch.btguard.ui.theme.LocalLatchColors

/**
 * Tactile iOS-style press compression with spring rebound.
 */
fun Modifier.springClickable(
    pressedScale: Float = 0.96f,
    role: Role? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "springPressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            role = role,
            onClick = onClick
        )
}

/**
 * Ambient liquid glass light backdrop behind the OLED / Alabaster canvas.
 * Radiates a calm monochrome pearl halo when idle, or a breathing crimson aura when armed.
 */
@Composable
fun LatchAmbientBackdrop(
    armed: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalLatchColors.current
    val infinite = rememberInfiniteTransition(label = "ambientBreath")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambientDrift"
    )
    val glowColor by animateColorAsState(
        targetValue = if (armed) {
            colors.signalRed.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
        } else {
            colors.ambientGlowIdle
        },
        animationSpec = tween(500),
        label = "ambientGlowColor"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        // Subtle dot-matrix texture at top for industrial hardware DNA
        val dotColor = if (colors.isDark) Color(0x16FFFFFF) else Color(0x12000000)
        val spacing = 22.dp.toPx()
        val maxY = size.height * 0.42f
        var y = spacing
        while (y < maxY) {
            val fade = (1f - (y / maxY)).coerceIn(0f, 1f)
            var x = spacing
            while (x < size.width) {
                drawCircle(
                    color = dotColor.copy(alpha = dotColor.alpha * fade),
                    radius = 1.15.dp.toPx(),
                    center = Offset(x, y)
                )
                x += spacing
            }
            y += spacing
        }

        // Top-right soft liquid refraction orb
        val orb1Center = Offset(
            x = size.width * (0.78f - 0.08f * drift),
            y = size.height * (0.14f + 0.04f * drift)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowColor, Color.Transparent),
                center = orb1Center,
                radius = size.width * 0.72f
            ),
            radius = size.width * 0.72f,
            center = orb1Center
        )

        // Bottom-left subtle counter-refraction orb behind the floating dock
        val orb2Center = Offset(
            x = size.width * (0.22f + 0.06f * drift),
            y = size.height * 0.88f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.ambientGlowIdle.copy(alpha = colors.ambientGlowIdle.alpha * 0.7f), Color.Transparent),
                center = orb2Center,
                radius = size.width * 0.65f
            ),
            radius = size.width * 0.65f,
            center = orb2Center
        )
    }
}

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
            .drawBehind {
                if (armed) {
                    drawCircle(
                        color = colors.signalRed.copy(alpha = 0.42f * pulseAlpha),
                        radius = this.size.minDimension * 1.45f
                    )
                }
            }
            .alpha(if (armed) pulseAlpha else 1f)
            .clip(CircleShape)
            .background(dotColor)
    )
}

/**
 * Liquid Glass hardware card with frosted translucency, top-edge specular sheen,
 * and diagonal light-catching rim refraction.
 */
@Composable
fun LatchCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    highlightArmed: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalLatchColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = when {
        highlightArmed -> Brush.linearGradient(
            colors = listOf(
                colors.signalRed.copy(alpha = 0.85f),
                colors.glassRimMid,
                colors.signalRed.copy(alpha = 0.45f)
            )
        )
        borderColor != null -> Brush.linearGradient(listOf(borderColor, borderColor.copy(alpha = 0.45f)))
        else -> Brush.linearGradient(
            colors = listOf(
                colors.glassRimStart,
                colors.glassRimMid,
                colors.glassRimEnd
            )
        )
    }

    val surfaceFill = backgroundColor ?: colors.glassSurface

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surfaceFill)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.glassSheenTop,
                        Color.Transparent,
                        Color.Transparent
                    )
                )
            )
            .border(width = 1.dp, brush = rimBrush, shape = shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Animated sonar radar ripple canvas for the armed Bus Mode meter.
 */
@Composable
fun LatchBusSonarOverlay(
    armed: Boolean,
    modifier: Modifier = Modifier
) {
    if (!armed) return
    val colors = LocalLatchColors.current
    val infinite = rememberInfiniteTransition(label = "sonarWave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonarPhase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val origin = Offset(size.width * 0.88f, size.height * 0.5f)
        val maxR = size.width * 0.65f
        for (i in 0..2) {
            val p = (phase + i * 0.33f) % 1f
            val alpha = (1f - p) * 0.32f
            drawCircle(
                color = colors.signalRed.copy(alpha = alpha),
                radius = 10.dp.toPx() + maxR * p,
                center = origin,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

/**
 * iOS-style rolling digit transition for live timers and KPI counters.
 */
@Composable
fun LatchRollingText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 450f)
            ) { it / 2 } + fadeIn(tween(140))) togetherWith
                (slideOutVertically(
                    animationSpec = tween(140)
                ) { -it / 2 } + fadeOut(tween(120)))
        },
        label = "rollingDigit",
        modifier = modifier
    ) { value ->
        Text(
            text = value,
            style = style,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun LatchMechanicalSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLatchColors.current
    val trackBg by animateColorAsState(
        targetValue = if (checked) colors.invBg else colors.glassRecessed,
        animationSpec = tween(220),
        label = "switchTrackBg"
    )
    val trackBorder by animateColorAsState(
        targetValue = if (checked) colors.invBg else colors.borderStrong,
        animationSpec = tween(220),
        label = "switchTrackBorder"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) colors.invInk else colors.inkSecondary,
        animationSpec = tween(220),
        label = "switchThumbColor"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "switchThumbOffset"
    )

    Box(
        modifier = modifier
            .size(width = 46.dp, height = 28.dp)
            .clip(CircleShape)
            .background(trackBg)
            .border(1.dp, trackBorder, CircleShape)
            .springClickable(pressedScale = 0.92f, role = Role.Switch) { onCheckedChange(!checked) }
            .padding(4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

/**
 * iOS-style Liquid Glass segmented control with a smoothly gliding spring pill indicator.
 */
@Composable
fun LatchSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color? = null
) {
    val colors = LocalLatchColors.current
    val safeIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(containerColor ?: colors.glassSurface)
            .border(
                1.dp,
                Brush.linearGradient(listOf(colors.glassRimStart, colors.glassRimMid, colors.glassRimEnd)),
                CircleShape
            )
            .padding(4.dp)
    ) {
        val count = options.size.coerceAtLeast(1)
        val segmentWidth = maxWidth / count
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * safeIndex,
            animationSpec = spring(
                dampingRatio = 0.76f,
                stiffness = 420f
            ),
            label = "segSlideOffset"
        )

        // Sliding liquid active pill
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .height(34.dp)
                .clip(CircleShape)
                .background(colors.invBg)
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val selected = index == safeIndex
                val fg by animateColorAsState(
                    targetValue = if (selected) colors.invInk else colors.inkSecondary,
                    animationSpec = tween(180),
                    label = "segTextFg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(index) },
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
}

@Composable
fun LatchPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondary: Boolean = false,
    accentRed: Boolean = false
) {
    val colors = LocalLatchColors.current
    val bg by animateColorAsState(
        targetValue = when {
            accentRed -> colors.signalRed
            secondary -> colors.glassRecessed
            else -> colors.invBg
        },
        animationSpec = tween(220),
        label = "pillBtnBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            accentRed -> Color.White
            secondary -> colors.inkPrimary
            else -> colors.invInk
        },
        animationSpec = tween(220),
        label = "pillBtnFg"
    )
    val borderBrush = when {
        accentRed -> Brush.linearGradient(listOf(Color(0x88FFFFFF), colors.signalRed))
        secondary -> Brush.linearGradient(listOf(colors.glassRimStart, colors.borderStrong))
        else -> Brush.linearGradient(listOf(colors.invBg, colors.invBg))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, borderBrush, CircleShape)
            .springClickable(pressedScale = 0.965f, onClick = onClick)
            .padding(vertical = 15.dp, horizontal = 18.dp),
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
        accentRed -> colors.signalRed.copy(alpha = 0.14f)
        else -> colors.glassRecessed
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
            .springClickable(pressedScale = 0.93f, onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 13.dp),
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
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (isAlert) colors.signalRed.copy(alpha = 0.12f) else colors.glassRecessed
            )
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
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "progressFill"
    )
    val fillColor by animateColorAsState(
        targetValue = if (armed) colors.signalRed else colors.inkPrimary,
        animationSpec = tween(250),
        label = "progressColor"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(colors.borderHairline)
    ) {
        if (animatedProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(fillColor)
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
                    .background(colors.borderHairline.copy(alpha = 0.7f))
            )
        }
    }
}
