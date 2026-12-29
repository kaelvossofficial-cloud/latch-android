package com.latch.btguard.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import androidx.core.content.res.ResourcesCompat
import com.latch.btguard.R

/**
 * Renders crisp Nothing-style Doto dot-matrix typography and hardware battery gauge bars
 * into compact Bitmaps for Android RemoteViews home screen widgets.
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
     * Renders a segmented industrial battery / bus-progress bar for the Control Deck widget.
     */
    fun renderGaugeBar(
        context: Context,
        fraction: Float,
        isAlert: Boolean,
        widthDp: Float = 132f,
        heightDp: Float = 6f
    ): Bitmap {
        val dm = context.resources.displayMetrics
        val w = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, widthDp, dm).toInt().coerceAtLeast(16)
        val h = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, heightDp, dm).toInt().coerceAtLeast(4)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val radius = h / 2f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF28282C.toInt()
        }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, trackPaint)

        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0f) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isAlert) 0xFFD71921.toInt() else 0xFFFFFFFF.toInt()
            }
            val fillW = (w * clamped).coerceAtLeast(h.toFloat())
            canvas.drawRoundRect(RectF(0f, 0f, fillW, h.toFloat()), radius, radius, fillPaint)
        }
        return bmp
    }
}
