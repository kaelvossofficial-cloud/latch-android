package com.latch.btguard.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import androidx.core.content.res.ResourcesCompat
import com.latch.btguard.R

/**
 * Renders crisp Nothing-style Doto dot-matrix typography into high-DPI Bitmaps
 * so Android RemoteViews home screen widgets display genuine dot-matrix digits
 * across all OEM launchers.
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
}
