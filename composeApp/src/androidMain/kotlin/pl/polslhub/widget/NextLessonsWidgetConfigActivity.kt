package pl.polslhub.widget

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import pl.polslhub.R
import pl.polslhub.widget.NextLessonsWidgetSettings.Colors

/**
 * "Ustawienia widgetu": shown when the widget is added (before Android 12) or via long-press → Ustawienia.
 * The preview is drawn from the very RemoteViews the launcher gets, at the widget's real size.
 */
class NextLessonsWidgetConfigActivity : Activity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var settings: NextLessonsWidgetSettings
    private lateinit var data: NextLessonsWidget.Data
    private lateinit var plans: List<NextLessonsWidget.Plan>
    private lateinit var previewHost: FrameLayout
    private var blurWindow: PreviewBlurWindow? = null
    private var previewW = DEFAULT_W_DP
    private var previewH = DEFAULT_H_DP

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out must not leave a half-configured widget.
        setResult(RESULT_CANCELED, resultIntent())
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContentView(R.layout.activity_widget_config)
        settings = NextLessonsWidgetSettings.load(this, widgetId)
        // Small local DB, read once; the preview re-renders from memory as settings change.
        plans = NextLessonsWidget.plans(this)
        data = NextLessonsWidget.load(this, settings.planId)
        previewHost = findViewById(R.id.preview_host)
        sizePreview()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) blurWindow = PreviewBlurWindow(this, previewHost)
        applyInsets()

        val bg = findViewById<Switch>(R.id.bg_switch)
        val transparency = findViewById<SeekBar>(R.id.transparency)
        val header = findViewById<Switch>(R.id.header_switch)
        val colorsSummary = findViewById<TextView>(R.id.colors_summary)
        val planSummary = findViewById<TextView>(R.id.plan_summary)

        bg.isChecked = settings.background
        transparency.progress = settings.opacity
        header.isChecked = settings.header
        colorsSummary.text = colorsLabel(settings.colors)
        planSummary.text = planLabel(settings.planId)
        syncEnabled()

        bg.setOnCheckedChangeListener { _, on ->
            settings = settings.copy(background = on)
            syncEnabled()
            refresh()
        }
        transparency.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                settings = settings.copy(opacity = value)
                refresh()
            }
            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })
        header.setOnCheckedChangeListener { _, on ->
            settings = settings.copy(header = on)
            refresh()
        }
        findViewById<View>(R.id.colors_row).setOnClickListener {
            val all = Colors.entries
            AlertDialog.Builder(this)
                .setTitle(R.string.wcfg_colors)
                .setSingleChoiceItems(all.map { colorsLabel(it) }.toTypedArray(), all.indexOf(settings.colors)) { d, which ->
                    settings = settings.copy(colors = all[which])
                    colorsSummary.text = colorsLabel(settings.colors)
                    refresh()
                    d.dismiss()
                }
                .setNegativeButton(R.string.wcfg_cancel, null)
                .show()
        }
        findViewById<View>(R.id.plan_row).setOnClickListener {
            val ids = listOf<String?>(null) + plans.map { it.id }
            AlertDialog.Builder(this)
                .setTitle(R.string.wcfg_plan)
                .setSingleChoiceItems(ids.map { planLabel(it) }.toTypedArray(), ids.indexOf(settings.planId).coerceAtLeast(0)) { d, which ->
                    settings = settings.copy(planId = ids[which])
                    planSummary.text = planLabel(settings.planId)
                    data = NextLessonsWidget.load(this, settings.planId)
                    refresh()
                    d.dismiss()
                }
                .setNegativeButton(R.string.wcfg_cancel, null)
                .show()
        }

        findViewById<View>(R.id.cancel).setOnClickListener { finish() }
        findViewById<View>(R.id.save).setOnClickListener {
            NextLessonsWidgetSettings.save(this, widgetId, settings)
            NextLessonsWidget.update(this, AppWidgetManager.getInstance(this), intArrayOf(widgetId))
            setResult(RESULT_OK, resultIntent())
            finish()
        }

        refresh()
    }

    /** Preview at the size the widget really has on the home screen (portrait), within the preview card. */
    private fun sizePreview() {
        val options = AppWidgetManager.getInstance(this).getAppWidgetOptions(widgetId)
        val w = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
        val h = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
        if (w > 0 && h > 0) {
            previewW = w.toFloat()
            previewH = h.toFloat().coerceAtMost(MAX_H_DP)
        }
        val density = resources.displayMetrics.density
        val maxW = resources.displayMetrics.widthPixels / density - 64f
        previewW = previewW.coerceAtMost(maxW)
        previewHost.layoutParams = (previewHost.layoutParams as FrameLayout.LayoutParams).apply {
            width = (previewW * density).toInt()
            height = (previewH * density).toInt()
            marginStart = 0
            marginEnd = 0
        }
    }

    /** Transparency means nothing with the background off. */
    private fun syncEnabled() {
        val on = settings.background
        findViewById<View>(R.id.transparency_card).alpha = if (on) 1f else 0.4f
        findViewById<View>(R.id.transparency).isEnabled = on
    }

    private fun refresh() {
        val host: ViewGroup = blurWindow?.container ?: previewHost
        val views = NextLessonsWidget.renderPreview(this, data, settings, previewW, previewH)
        host.removeAllViews()
        host.addView(views.apply(this, host))
    }

    /** Drop the blur window first so it doesn't hang on screen during the close animation. */
    override fun finish() {
        blurWindow?.dismiss()
        super.finish()
    }

    override fun onDestroy() {
        blurWindow?.dismiss()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun applyInsets() {
        val header = findViewById<View>(R.id.header)
        val bar = findViewById<View>(R.id.bottom_bar)
        val headerTop = header.paddingTop
        val barBottom = (bar.layoutParams as FrameLayout.LayoutParams).bottomMargin
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        findViewById<View>(R.id.root).setOnApplyWindowInsetsListener { _, insets ->
            val top: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val sys = insets.getInsets(WindowInsets.Type.systemBars())
                top = sys.top
                bottom = sys.bottom
            } else {
                top = insets.systemWindowInsetTop
                bottom = insets.systemWindowInsetBottom
            }
            header.setPadding(header.paddingLeft, headerTop + top, header.paddingRight, header.paddingBottom)
            (bar.layoutParams as FrameLayout.LayoutParams).bottomMargin = barBottom + bottom
            bar.requestLayout()
            insets
        }
    }

    private fun colorsLabel(colors: Colors) = getString(
        when (colors) {
            Colors.APP -> R.string.wcfg_colors_app
            Colors.SYSTEM -> R.string.wcfg_colors_system
            Colors.LIGHT -> R.string.wcfg_colors_light
            Colors.DARK -> R.string.wcfg_colors_dark
        },
    )

    private fun planLabel(id: String?): String {
        if (id == null) {
            val active = plans.firstOrNull { it.active }?.name
            return getString(R.string.wcfg_plan_active) + (active?.let { " ($it)" } ?: "")
        }
        return plans.firstOrNull { it.id == id }?.name ?: getString(R.string.wcfg_plan_active)
    }

    private fun resultIntent() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

    private companion object {
        const val DEFAULT_W_DP = 330f
        const val DEFAULT_H_DP = 184f
        const val MAX_H_DP = 230f
    }
}
