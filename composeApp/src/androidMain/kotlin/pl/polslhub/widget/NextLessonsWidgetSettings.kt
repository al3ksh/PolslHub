package pl.polslhub.widget

import android.content.Context

/** Per-widget look, set on the widget settings screen (long-press → Ustawienia). */
data class NextLessonsWidgetSettings(
    val background: Boolean = true,
    /** "Przezroczystość" slider: 0 (left) = most see-through … 3 (right) = solid. */
    val opacity: Int = 1,
    val colors: Colors = Colors.APP,
    /** Title, plan name and refresh button above the list; off = more lessons fit. */
    val header: Boolean = true,
    /** Plan to show; null = whichever plan is active in the app. */
    val planId: String? = null,
) {
    /**
     * APP: the app's theme preset. SYSTEM: light/dark following the phone (the app's preset for the side it
     * belongs to, a default one for the other). LIGHT / DARK: always that side.
     */
    enum class Colors { APP, SYSTEM, LIGHT, DARK }

    /** Alpha of the glass tint. 01–FE keeps the launcher's wallpaper blur; FF (last step) is a solid background. */
    val alpha: Int get() = if (background) ALPHAS[opacity.coerceIn(0, ALPHAS.lastIndex)] else 0

    companion object {
        private const val PREFS = "widget_settings"
        private val ALPHAS = intArrayOf(0x40, 0x8C, 0xC8, 0xFF)
        private val KEYS = listOf("bg", "opacity", "colors", "header", "plan")

        fun load(context: Context, id: Int): NextLessonsWidgetSettings {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (!p.contains("$id.bg")) return NextLessonsWidgetSettings()
            return NextLessonsWidgetSettings(
                background = p.getBoolean("$id.bg", true),
                opacity = p.getInt("$id.opacity", 1).coerceIn(0, ALPHAS.lastIndex),
                colors = runCatching { Colors.valueOf(p.getString("$id.colors", null)!!) }.getOrDefault(Colors.APP),
                header = p.getBoolean("$id.header", true),
                planId = p.getString("$id.plan", null),
            )
        }

        fun save(context: Context, id: Int, s: NextLessonsWidgetSettings) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("$id.bg", s.background)
                .putInt("$id.opacity", s.opacity)
                .putString("$id.colors", s.colors.name)
                .putBoolean("$id.header", s.header)
                .putString("$id.plan", s.planId)
                .apply()
        }

        fun delete(context: Context, id: Int) {
            val e = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            KEYS.forEach { e.remove("$id.$it") }
            e.apply()
        }
    }
}
