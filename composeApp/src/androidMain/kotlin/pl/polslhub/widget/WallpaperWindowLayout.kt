package pl.polslhub.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout
import pl.polslhub.R

/**
 * Paints the page colour everywhere except a rounded "window" around the child with id [R.id.preview_card],
 * so the activity's wallpaper (windowShowWallpaper) shows only behind the widget preview.
 */
class WallpaperWindowLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.wcfg_page_bg) }
    private val path = Path()
    private val hole = RectF()
    private val radius = 30f * resources.displayMetrics.density

    init {
        setWillNotDraw(false)
    }

    override fun onDraw(canvas: Canvas) {
        path.reset()
        path.fillType = Path.FillType.EVEN_ODD
        path.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        findViewById<View>(R.id.preview_card)?.let { card ->
            hole.set(card.left.toFloat(), card.top.toFloat(), card.right.toFloat(), card.bottom.toFloat())
            path.addRoundRect(hole, radius, radius, Path.Direction.CW)
        }
        canvas.drawPath(path, paint)
    }
}
