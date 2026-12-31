package com.latch.btguard.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import androidx.core.content.res.ResourcesCompat
import com.latch.btguard.R
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders crisp DOT.-style Doto dot-matrix typography, circular 10-dot LED battery rings,
 * and subtle concentric radar rings into compact Bitmaps for Android RemoteViews widgets.
 */
object WidgetDotRenderer {

    @Volatile
    private var cachedDoto: Typeface? = null

    private fun getDotoTypeface(context: Context): Typeface {
        cachedDoto?.let { return it }
        val loaded = runCatching {
            ResourcesCompat.getFont(context, R.font.doto_extrabold)
        }.getOrNull() ?: Typeface.MONOSPACE
        cachedDoto = loaded
        return loaded
    }

    fun renderDotText(
        context: Context,
        text: String,
        textSizeSp: Float,
        colorInt: Int,
        letterSpacing: Float = 0.08f
    ): Bitmap {
        val dm = context.resources.displayMetrics
        val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSizeSp, dm)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getDotoTypeface(context)
            textSize = px
            color = colorInt
            this.letterSpacing = letterSpacing
            isSubpixelText = true
        }

        val fm = paint.fontMetrics
        val width = (paint.measureText(text) + 6f).toInt().coerceAtLeast(8)
        val height = (fm.descent - fm.ascent + 4f).toInt().coerceAtLeast(8)

        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawText(text, 2f, -fm.ascent + 2f, paint)
        return bmp
    }

    /**
     * Renders a circular 10-dot LED battery ring (authentic DOT. hardware instrument style)
     * replacing flat progress bars inside the 4x2 Fleet Deck widget.
     */
    fun renderDotRingGauge(
        context: Context,
        fraction: Float,
        isLight: Boolean,
        isAlert: Boolean,
        sizeDp: Float = 44f
    ): Bitmap {
        val dm = context.resources.displayMetrics
        val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, sizeDp, dm).toInt().coerceAtLeast(24)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val cx = px / 2f
        val cy = px / 2f
        val ringRadius = px * 0.37f
        val dotRadius = px * 0.072f
        val totalDots = 10
        val activeDots = (fraction.coerceIn(0f, 1f) * totalDots).toInt().coerceIn(0, totalDots)

        val activeColor = when {
            isAlert -> 0xFFD71921.toInt()
            isLight -> 0xFF09090B.toInt()
            else -> 0xFFFFFFFF.toInt()
        }
        val inactiveColor = if (isLight) 0x3309090B else 0x33FFFFFF

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        for (i in 0 until totalDots) {
            val angleRad = Math.toRadians(-90.0 + (i * (360.0 / totalDots)))
            val dx = cx + ringRadius * cos(angleRad).toFloat()
            val dy = cy + ringRadius * sin(angleRad).toFloat()
            paint.color = if (i < activeDots) activeColor else inactiveColor
            canvas.drawCircle(dx, dy, dotRadius, paint)
        }
        return bmp
    }

    /**
     * Renders a subtle concentric dotted radar ring behind the floating earbuds on the 2x2 Pod widget.
     */
    fun renderRadarRing(
        context: Context,
        isLight: Boolean,
        isArmed: Boolean,
        sizeDp: Float = 84f
    ): Bitmap {
        val dm = context.resources.displayMetrics
        val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, sizeDp, dm).toInt().coerceAtLeast(48)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val cx = px / 2f
        val cy = px / 2f
        val strokeColor = when {
            isArmed -> 0x66D71921
            isLight -> 0x2209090B
            else -> 0x28FFFFFF
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = strokeColor
            strokeWidth = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1f, dm)
            pathEffect = DashPathEffect(floatArrayOf(6f, 7f), 0f)
        }

        canvas.drawCircle(cx, cy, px * 0.44f, paint)
        canvas.drawCircle(cx, cy, px * 0.30f, paint)
        return bmp
    }
}
