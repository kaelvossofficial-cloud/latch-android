package com.latch.btguard.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.latch.btguard.ui.theme.LocalHazeState
import com.latch.btguard.ui.theme.LocalLatchColors
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * AGSL Liquid Glass optical specular & rounded-rect SDF Fresnel rim shader (Android 13+ / API 33+).
 * Renders physical edge light compression, diagonal caustic sheen, and subtle rim highlight
 * directly over Haze live backdrop blur.
 */
private const val LIQUID_GLASS_AGSL = """
    uniform float2 iResolution;
    uniform float iCornerRadius;
    uniform float iIsDark;
    uniform float iArmed;

    float sdRoundRect(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 fragCoord) {
        float2 res = max(iResolution, float2(1.0));
        float2 uv = fragCoord / res;
        float2 p = fragCoord - res * 0.5;
        float2 halfSize = res * 0.5;
        float r = min(iCornerRadius, min(halfSize.x, halfSize.y));

        float d = sdRoundRect(p, halfSize, r);
        float edgeDist = abs(d);

        // Tight Fresnel rim refraction band along the inner perimeter
        float rimBand = smoothstep(5.5, 0.0, edgeDist) * step(d, 0.5);

        // Directional top-left -> bottom-right specular reflection
        float2 dir = normalize(p + float2(0.0001));
        float specTopLeft = pow(max(0.0, dot(dir, normalize(float2(-0.65, -0.76)))), 2.4);
        float specBottomRight = pow(max(0.0, dot(dir, normalize(float2(0.65, 0.76)))), 3.2);

        // Soft curved lens caustic sheen across the upper glass dome
        float domeSheen = smoothstep(0.52, 0.0, uv.y) * (1.0 - abs(uv.x - 0.5) * 0.55);

        float3 baseTint = iArmed > 0.5
            ? float3(0.95, 0.25, 0.28)
            : float3(1.0, 1.0, 1.0);

        float rimAlpha = rimBand * (
            (iIsDark > 0.5 ? 0.22 : 0.45) * specTopLeft +
            (iIsDark > 0.5 ? 0.11 : 0.20) * specBottomRight +
            (iIsDark > 0.5 ? 0.06 : 0.14)
        );

        float sheenAlpha = domeSheen * (iIsDark > 0.5 ? 0.085 : 0.24);
        float totalAlpha = clamp(rimAlpha + sheenAlpha, 0.0, 0.55);

        return half4(baseTint * totalAlpha, totalAlpha);
    }
"""

/**
 * Full Liquid Glass + Glassmorphism surface modifier:
 * 1. Clips to [shape]
 * 2. Applies real-time Haze backdrop blur (RenderEffect on API 31+, graceful frosted tint on API 29-30)
 * 3. Layers Android 13+ AGSL RuntimeShader Liquid Glass Fresnel rim & caustic dome sheen
 * 4. Finishes with a crisp 1dp diagonal specular border.
 */
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    cornerRadiusDp: Dp = 24.dp,
    blurRadius: Dp = 22.dp,
    tintColor: Color? = null,
    borderColor: Color? = null,
    highlightArmed: Boolean = false,
    noiseFactor: Float = 0.08f
): Modifier = composed {
    val colors = LocalLatchColors.current
    val hazeState = LocalHazeState.current
    val resolvedTint = tintColor ?: colors.glassSurface

    val rimBrush = when {
        highlightArmed -> Brush.linearGradient(
            colors = listOf(
                colors.signalRed.copy(alpha = 0.90f),
                colors.glassRimMid,
                colors.signalRed.copy(alpha = 0.45f)
            )
        )
        borderColor != null -> Brush.linearGradient(
            colors = listOf(borderColor, borderColor.copy(alpha = 0.45f))
        )
        else -> Brush.linearGradient(
            colors = listOf(
                colors.glassRimStart,
                colors.glassRimMid,
                colors.glassRimEnd
            )
        )
    }

    val agslShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_GLASS_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val isSolidTint = resolvedTint.alpha >= 0.95f

    val base = this
        .clip(shape)
        .then(
            when {
                isSolidTint -> Modifier.background(resolvedTint)
                hazeState != null -> Modifier.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = colors.bgCanvas,
                        tint = HazeTint(resolvedTint),
                        blurRadius = blurRadius,
                        noiseFactor = noiseFactor
                    )
                )
                else -> Modifier.background(resolvedTint)
            }
        )
        .then(
            if (isSolidTint) {
                Modifier
            } else {
                Modifier.background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.glassSheenTop,
                            Color.Transparent,
                            Color.Transparent
                        )
                    )
                )
            }
        )
        .then(
            if (!isSolidTint && agslShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Modifier.drawWithContent {
                    agslShader.setFloatUniform("iResolution", size.width, size.height)
                    agslShader.setFloatUniform("iCornerRadius", cornerRadiusDp.toPx())
                    agslShader.setFloatUniform("iIsDark", if (colors.isDark) 1f else 0f)
                    agslShader.setFloatUniform("iArmed", if (highlightArmed) 1f else 0f)
                    drawRect(brush = ShaderBrush(agslShader))
                    drawContent()
                }
            } else {
                Modifier
            }
        )
        .border(width = 1.dp, brush = rimBrush, shape = shape)

    base
}
