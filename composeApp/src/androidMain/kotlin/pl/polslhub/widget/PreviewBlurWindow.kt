package pl.polslhub.widget

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import androidx.annotation.RequiresApi

/**
 * The settings preview can't get the launcher's blur, so it gets its own: a small, non-touchable window laid exactly
 * over [anchor] whose background blurs what's behind it (the wallpaper), with the widget drawn on top. Same stack as
 * on the home screen: wallpaper, blur, the widget's semi-transparent tint, the widget's content.
 */
@RequiresApi(Build.VERSION_CODES.S)
class PreviewBlurWindow(activity: Activity, private val anchor: View) {

    private val density = activity.resources.displayMetrics.density
    private val dialog = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar)
    private val location = IntArray(2)

    /** Put the widget's views in here. */
    val container = FrameLayout(activity).apply {
        background = rounded(0x00000000)
        clipToOutline = true
    }

    init {
        dialog.setContentView(container)
        dialog.window!!.apply {
            // The blur takes its corner radius from the window background's outline.
            setBackgroundDrawable(rounded(0x01000000))
            clearFlags(LayoutParams.FLAG_DIM_BEHIND)
            addFlags(LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_NO_LIMITS)
            setWindowAnimations(0)
            setBackgroundBlurRadius((BLUR_DP * density).toInt())
            attributes = attributes.apply {
                gravity = Gravity.TOP or Gravity.START
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        anchor.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> place() }
    }

    private fun place() {
        if (anchor.width == 0 || anchor.height == 0 || !anchor.isAttachedToWindow) return
        anchor.getLocationOnScreen(location)
        val window = dialog.window ?: return
        window.attributes = window.attributes.apply {
            x = location[0]
            y = location[1]
            width = anchor.width
            height = anchor.height
        }
        if (!dialog.isShowing) dialog.show()
    }

    fun dismiss() {
        if (dialog.isShowing) dialog.dismiss()
    }

    private fun rounded(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = RADIUS_DP * density
    }

    private companion object {
        const val RADIUS_DP = 24f
        const val BLUR_DP = 34f
    }
}
