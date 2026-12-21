package pl.polslhub.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.polslhub.AppDestination
import pl.polslhub.MainActivity
import pl.polslhub.R
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemeMode
import pl.polslhub.app.ThemePreference
import pl.polslhub.app.ThemePreset
import pl.polslhub.db.AndroidDatabaseDriverFactory
import pl.polslhub.db.PolslHubDatabase
import pl.polslhub.platform.NotificationTargetMapper
import pl.polslhub.ui.components.lessonStyleFor
import pl.polslhub.ui.theme.polslPalette
import pl.polslhub.ui.theme.presetBackgroundColor
import pl.polslhub.widget.NextLessonsWidgetSettings.Colors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * "Najbliższe zajęcia" home-screen widget, drawn with plain RemoteViews so the Samsung launcher can put its
 * frosted wallpaper blur behind it (root = @android:id/background with a semi-transparent tint,
 * widgetStyle="colorful" in the provider info).
 *
 * Every size gets a layout made for it:
 * - small (2×1): the next lesson as a mini card (day, time, course);
 * - wide and short (4×1): one flat lesson row, no header;
 * - narrow (2×2): one big "next lesson" card; narrow and tall (2×3+): the card plus the lessons after it;
 * - wide (4×2+): header and as many lesson rows as fit.
 */
object NextLessonsWidget {

    const val ACTION_REFRESH = "pl.polslhub.widget.ACTION_REFRESH"

    private const val MAX_LESSONS = 8
    private val zone: ZoneId = ZoneId.of("Europe/Warsaw")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM")

    internal data class Lesson(
        val startMs: Long,
        val endMs: Long,
        val courseName: String,
        val classType: String?,
        val location: String?,
    )

    /** What one widget shows: the app's theme and the lessons of its plan. Load once, render many times. */
    class Data internal constructor(
        internal val theme: ThemePreference,
        internal val planName: String?,
        internal val lessons: List<Lesson>,
    )

    data class Plan(val id: String, val name: String, val active: Boolean)

    /**
     * Size variants; [minW]×[minH] (dp) is the smallest widget they are used at. At most 16 of them
     * (the limit of responsive RemoteViews).
     */
    private sealed class Variant(val minW: Float, val minH: Float) {
        /** List of lesson rows. [flat] = a single row without its own card (the widget is the card). */
        class Rows(minW: Float, minH: Float, val count: Int, val header: Boolean, val flat: Boolean) : Variant(minW, minH)

        /**
         * Big "next lesson" card plus [later] condensed lines for the following lessons.
         * [mini] (2×1): no big clock, the time goes next to the day pill.
         */
        class Card(minW: Float, minH: Float, val later: Int, val mini: Boolean = false) : Variant(minW, minH)
    }

    private const val WIDE_DP = 230f
    private const val CARD_W_DP = 110f
    private const val CARD_H_DP = 150f
    private const val LATER_LINE_DP = 40f
    private const val HEADER_DP = 72f
    private const val ROW_DP = 56f

    private fun variants(header: Boolean): List<Variant> = buildList {
        add(Variant.Card(1f, 1f, later = 0, mini = true))
        add(Variant.Card(CARD_W_DP, CARD_H_DP - 30f, later = 0))
        for (n in 1..6) add(Variant.Card(CARD_W_DP, CARD_H_DP + 10f + LATER_LINE_DP * n, later = n))
        add(Variant.Rows(WIDE_DP, 1f, count = 1, header = false, flat = true))
        if (header) {
            for (n in 1..7) add(Variant.Rows(WIDE_DP, HEADER_DP + ROW_DP * n, count = n, header = true, flat = false))
        } else {
            for (n in 2..8) add(Variant.Rows(WIDE_DP, 24f + ROW_DP * n, count = n, header = false, flat = false))
        }
    }

    /** Same rule the launcher uses for responsive layouts: the largest variant that fits, else the smallest. */
    private fun pick(variants: List<Variant>, widthDp: Float, heightDp: Float): Variant =
        variants.filter { it.minW <= widthDp && it.minH <= heightDp }.maxByOrNull { it.minW * it.minH }
            ?: variants.first()

    /** Asks the provider to redraw every pinned instance (async, safe from any thread). */
    fun requestUpdate(context: Context) {
        context.sendBroadcast(refreshIntent(context))
    }

    /** Redraws every pinned instance. Does disk I/O: call off the main thread. */
    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, NextLessonsWidgetReceiver::class.java))
        if (ids.isEmpty()) return
        update(context, manager, ids)
    }

    fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val now = System.currentTimeMillis()
        val settingsById = ids.associateWith { NextLessonsWidgetSettings.load(context, it) }
        val dataByPlan = settingsById.values.map { it.planId }.distinct().associateWith { load(context, it) }
        for (id in ids) {
            val settings = settingsById.getValue(id)
            val data = dataByPlan.getValue(settings.planId)
            val all = variants(settings.header)
            val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Responsive layouts: the launcher picks the one that fits the widget's real size.
                RemoteViews(all.associate { SizeF(it.minW, it.minH) to render(context, data, settings, it, now) })
            } else {
                val options: Bundle? = manager.getAppWidgetOptions(id)
                val w = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)?.takeIf { it > 0 } ?: 250
                val h = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)?.takeIf { it > 0 } ?: 180
                render(context, data, settings, pick(all, w.toFloat(), h.toFloat()), now)
            }
            manager.updateAppWidget(id, views)
        }
        scheduleNextTick(context, dataByPlan.values.flatMap { it.lessons }, now)
    }

    /** The settings screen's live preview, at the given widget size. */
    fun renderPreview(context: Context, data: Data, settings: NextLessonsWidgetSettings, widthDp: Float, heightDp: Float): RemoteViews =
        render(context, data, settings, pick(variants(settings.header), widthDp, heightDp), System.currentTimeMillis())

    fun plans(context: Context): List<Plan> = withDb(context, emptyList()) { db ->
        db.planQueries.selectAllPlans().executeAsList().map { Plan(it.id, it.name, it.is_active != 0L) }
    }

    /** [planId] null = the app's active plan. Falls back to the active plan if that plan was removed. */
    fun load(context: Context, planId: String?): Data = withDb(context, Data(ThemePreference(), null, emptyList())) { db ->
        val theme = AppContainer.loadThemePreference(db)
        val plan = planId?.let { db.planQueries.selectPlanById(it).executeAsOneOrNull() }
            ?: db.planQueries.selectActivePlan().executeAsOneOrNull()
            ?: db.planQueries.selectAllPlans().executeAsList().firstOrNull()
            ?: return@withDb Data(theme, null, emptyList())
        val lessons = db.planQueries.selectUpcomingLessons(
            plan_id = plan.id,
            end_epoch_ms = System.currentTimeMillis(),
            value_ = MAX_LESSONS.toLong(),
        ).executeAsList().map { row ->
            Lesson(
                startMs = row.start_epoch_ms,
                endMs = row.end_epoch_ms,
                courseName = row.course_name,
                classType = row.class_type,
                location = listOfNotNull(
                    row.room?.takeIf { it.isNotBlank() },
                    row.building?.takeIf { it.isNotBlank() },
                ).joinToString(" ").ifEmpty { null },
            )
        }
        Data(theme, plan.name, lessons)
    }

    private fun <T> withDb(context: Context, fallback: T, block: (PolslHubDatabase) -> T): T {
        val driver = AndroidDatabaseDriverFactory(context.applicationContext).createDriver()
        return try {
            block(PolslHubDatabase(driver))
        } catch (_: Exception) {
            fallback
        } finally {
            driver.close()
        }
    }

    // ---------------------------------------------------------------- colours

    /** Every colour the widget uses, for one polarity + accent. */
    private class Look(preset: ThemePreset, themeAccent: pl.polslhub.app.ThemeAccent, alpha: Int) {
        val isLight = preset.isLight
        private val p = polslPalette(preset, themeAccent)
        val accent = p.accent.toArgb()
        val accentSoft = withAlpha(accent, if (isLight) 0x24 else 0x33)
        val textPrimary = p.textPrimary.toArgb()
        val textSecondary = p.textSecondary.toArgb()
        val onAccent = p.onAccent.toArgb()
        val glass = if (alpha == 0) Color.TRANSPARENT else withAlpha(presetBackgroundColor(preset).toArgb(), alpha)
        val rowBg = withAlpha(Color.WHITE, if (isLight) 0x99 else 0x1A)
        fun typeColor(classType: String?) = lessonStyleFor(classType, isLight).color.toArgb()
    }

    /**
     * Applies a colour picked from the light and the dark [Look]. On Android 12+ both go into the RemoteViews and the
     * launcher switches with the system theme by itself; before that only the current one can be set.
     */
    private class Paint(private val v: RemoteViews, private val light: Look, private val dark: Look, private val night: Boolean) {
        private val dual = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        private val now get() = if (night) dark else light

        fun text(id: Int, color: (Look) -> Int) {
            if (dual) v.setColorInt(id, "setTextColor", color(light), color(dark)) else v.setTextColor(id, color(now))
        }

        fun background(id: Int, color: (Look) -> Int) {
            if (dual) v.setColorInt(id, "setBackgroundColor", color(light), color(dark))
            else v.setInt(id, "setBackgroundColor", color(now))
        }

        /** Image tint; keeps the colour's alpha (translucent tints work). */
        fun image(id: Int, color: (Look) -> Int) {
            if (dual) {
                v.setColorStateList(id, "setImageTintList", ColorStateList.valueOf(color(light)), ColorStateList.valueOf(color(dark)))
            } else {
                val c = color(now)
                v.setInt(id, "setColorFilter", c or (0xFF shl 24))
                v.setInt(id, "setImageAlpha", c ushr 24)
            }
        }

        /** Rounded pill behind a TextView. No remotable background tint before Android 12: plain label then. */
        fun pill(id: Int, color: (Look) -> Int) {
            if (dual) {
                v.setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(color(light)), ColorStateList.valueOf(color(dark)))
            } else {
                v.setInt(id, "setBackgroundColor", Color.TRANSPARENT)
            }
        }

        val pillsSupported get() = dual
    }

    private fun paint(context: Context, v: RemoteViews, data: Data, settings: NextLessonsWidgetSettings): Paint {
        val theme = data.theme
        val lightPreset = ThemePreset.LIGHT
        val darkPreset = ThemePreset.OBSIDIAN
        val (l, d) = when (settings.colors) {
            Colors.APP -> when (theme.mode) {
                ThemeMode.SYSTEM -> lightPreset to darkPreset
                ThemeMode.LIGHT -> lightPreset to lightPreset
                ThemeMode.DARK -> darkPreset to darkPreset
            }
            Colors.SYSTEM -> lightPreset to darkPreset
            Colors.LIGHT -> lightPreset to lightPreset
            Colors.DARK -> darkPreset to darkPreset
        }
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return Paint(v, Look(l, theme.accent, settings.alpha), Look(d, theme.accent, settings.alpha), night)
    }

    // ---------------------------------------------------------------- rendering

    private fun render(context: Context, data: Data, settings: NextLessonsWidgetSettings, variant: Variant, now: Long): RemoteViews =
        when (variant) {
            is Variant.Rows -> renderRows(context, data, settings, variant, now)
            is Variant.Card -> renderCard(context, data, settings, variant, now)
        }

    private fun renderRows(context: Context, data: Data, settings: NextLessonsWidgetSettings, variant: Variant.Rows, now: Long): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_next_lessons)
        val paint = paint(context, v, data, settings)
        paint.background(android.R.id.background) { it.glass }
        paint.text(R.id.empty_title) { it.textPrimary }
        paint.text(R.id.empty_subtitle) { it.textSecondary }
        val firstLessonDate = data.lessons.firstOrNull()?.let {
            Instant.ofEpochMilli(it.startMs).atZone(zone).toLocalDate()
        }
        v.setOnClickPendingIntent(android.R.id.background, openAppIntent(context, firstLessonDate))

        if (variant.header) {
            v.setViewVisibility(R.id.header, View.VISIBLE)
            paint.text(R.id.title) { it.textPrimary }
            paint.text(R.id.subtitle) { it.textSecondary }
            paint.image(R.id.accent_dot) { it.accent }
            paint.image(R.id.refresh_bg) { it.accentSoft }
            paint.image(R.id.refresh_icon) { it.accent }
            if (data.planName.isNullOrBlank()) {
                v.setViewVisibility(R.id.subtitle, View.GONE)
            } else {
                v.setTextViewText(R.id.subtitle, data.planName)
                v.setViewVisibility(R.id.subtitle, View.VISIBLE)
            }
            v.setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(
                context, 0, refreshIntent(context), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ))
        } else {
            v.setViewVisibility(R.id.header, View.GONE)
        }

        // A lone row (4×1) sits in the middle, not stuck to the top.
        v.setInt(R.id.content, "setGravity", if (variant.flat) Gravity.CENTER_VERTICAL else Gravity.TOP)
        v.removeAllViews(R.id.rows)
        val lessons = data.lessons.take(variant.count)
        if (lessons.isEmpty()) {
            v.setViewVisibility(R.id.rows, View.GONE)
            v.setViewVisibility(R.id.empty, View.VISIBLE)
            return v
        }
        v.setViewVisibility(R.id.rows, View.VISIBLE)
        v.setViewVisibility(R.id.empty, View.GONE)

        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        lessons.forEach { lesson ->
            val start = Instant.ofEpochMilli(lesson.startMs).atZone(zone)
            val end = Instant.ofEpochMilli(lesson.endMs).atZone(zone)
            val ongoing = lesson.startMs <= now
            val dayText = if (ongoing) "Teraz" else dayLabel(start.toLocalDate(), today)

            val row = RemoteViews(context.packageName, R.layout.widget_lesson_row)
            val rp = paint(context, row, data, settings)
            if (variant.flat) {
                row.setViewVisibility(R.id.row_bg, View.GONE)
                row.setViewPadding(R.id.row_inner, 0, 0, 0, 0)
            } else {
                rp.image(R.id.row_bg) { it.rowBg }
            }
            rp.image(R.id.row_bar) { it.typeColor(lesson.classType) }
            row.setTextViewText(R.id.row_start, start.format(timeFormatter))
            row.setTextViewText(R.id.row_end, end.format(timeFormatter))
            rp.text(R.id.row_start) { it.textPrimary }
            rp.text(R.id.row_end) { it.textSecondary }
            row.setTextViewText(R.id.row_course, lesson.courseName)
            rp.text(R.id.row_course) { it.textPrimary }

            val meta = listOfNotNull(
                lesson.classType?.takeIf { it.isNotBlank() }?.let { lessonStyleFor(it, true).shortBadge },
                lesson.location,
            ).joinToString(" · ")
            if (meta.isEmpty()) {
                row.setViewVisibility(R.id.row_meta, View.GONE)
            } else {
                row.setTextViewText(R.id.row_meta, meta)
                rp.text(R.id.row_meta) { it.textSecondary }
            }

            row.setTextViewText(R.id.row_day, dayText)
            dayPill(rp, R.id.row_day, ongoing)
            v.addView(R.id.rows, row)
        }
        return v
    }

    private fun renderCard(context: Context, data: Data, settings: NextLessonsWidgetSettings, variant: Variant.Card, now: Long): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_next_lesson_compact)
        val paint = paint(context, v, data, settings)
        paint.background(android.R.id.background) { it.glass }
        paint.text(R.id.empty_title) { it.textPrimary }
        paint.text(R.id.empty_subtitle) { it.textSecondary }
        val firstLessonDate = data.lessons.firstOrNull()?.let {
            Instant.ofEpochMilli(it.startMs).atZone(zone).toLocalDate()
        }
        v.setOnClickPendingIntent(android.R.id.background, openAppIntent(context, firstLessonDate))

        val first = data.lessons.firstOrNull()
        if (first == null) {
            v.setViewVisibility(R.id.content, View.GONE)
            v.setViewVisibility(R.id.empty, View.VISIBLE)
            return v
        }
        v.setViewVisibility(R.id.content, View.VISIBLE)
        v.setViewVisibility(R.id.empty, View.GONE)

        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val start = Instant.ofEpochMilli(first.startMs).atZone(zone)
        val end = Instant.ofEpochMilli(first.endMs).atZone(zone)
        val ongoing = first.startMs <= now

        v.setTextViewText(R.id.row_day, if (ongoing) "Teraz" else dayLabel(start.toLocalDate(), today))
        dayPill(paint, R.id.row_day, ongoing)

        val badge = first.classType?.takeIf { it.isNotBlank() }?.let { lessonStyleFor(it, true).shortBadge }
        if (variant.mini) {
            // 2×1: the time replaces the type badge; the bar's colour still tells the type.
            v.setViewVisibility(R.id.time_line, View.GONE)
            v.setTextViewText(R.id.row_type, start.format(timeFormatter) + "–" + end.format(timeFormatter))
            paint.text(R.id.row_type) { it.textSecondary }
            v.setViewVisibility(R.id.row_meta, View.GONE)
        } else if (badge == null) {
            v.setViewVisibility(R.id.row_type, View.GONE)
        } else {
            v.setTextViewText(R.id.row_type, badge)
            paint.text(R.id.row_type) { it.typeColor(first.classType) }
        }

        v.setTextViewText(R.id.row_start, start.format(timeFormatter))
        v.setTextViewText(R.id.row_end, "– " + end.format(timeFormatter))
        paint.text(R.id.row_start) { it.textPrimary }
        paint.text(R.id.row_end) { it.textSecondary }
        paint.image(R.id.row_bar) { it.typeColor(first.classType) }
        v.setTextViewText(R.id.row_course, first.courseName)
        paint.text(R.id.row_course) { it.textPrimary }
        if (variant.mini) {
            // No room for the room number; the course name matters more.
        } else if (first.location == null) {
            v.setViewVisibility(R.id.row_meta, View.GONE)
        } else {
            v.setTextViewText(R.id.row_meta, first.location)
            paint.text(R.id.row_meta) { it.textSecondary }
        }

        v.removeAllViews(R.id.later)
        val later = data.lessons.drop(1).take(variant.later)
        v.setViewVisibility(R.id.later, if (later.isEmpty()) View.GONE else View.VISIBLE)
        later.forEach { lesson ->
            val s = Instant.ofEpochMilli(lesson.startMs).atZone(zone)
            val line = RemoteViews(context.packageName, R.layout.widget_later_row)
            val lp = paint(context, line, data, settings)
            val day = s.toLocalDate()
            line.setTextViewText(
                R.id.later_time,
                if (day == today) s.format(timeFormatter) else dayLabel(day, today) + " " + s.format(timeFormatter),
            )
            line.setTextViewText(R.id.later_course, lesson.courseName)
            lp.image(R.id.later_dot) { it.typeColor(lesson.classType) }
            lp.text(R.id.later_time) { it.textPrimary }
            lp.text(R.id.later_course) { it.textSecondary }
            v.addView(R.id.later, line)
        }
        return v
    }

    /** "Teraz" = solid accent; anything else = soft accent pill. */
    private fun dayPill(paint: Paint, id: Int, ongoing: Boolean) {
        if (paint.pillsSupported) {
            paint.pill(id) { if (ongoing) it.accent else it.accentSoft }
            paint.text(id) { if (ongoing) it.onAccent else it.accent }
        } else {
            paint.pill(id) { it.accent }
            paint.text(id) { it.accent }
        }
    }

    private fun dayLabel(date: LocalDate, today: LocalDate): String = when {
        date == today -> "Dziś"
        date == today.plusDays(1) -> "Jutro"
        date.isBefore(today.plusDays(7)) -> when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "Pon"
            DayOfWeek.TUESDAY -> "Wt"
            DayOfWeek.WEDNESDAY -> "Śr"
            DayOfWeek.THURSDAY -> "Czw"
            DayOfWeek.FRIDAY -> "Pt"
            DayOfWeek.SATURDAY -> "Sob"
            DayOfWeek.SUNDAY -> "Nd"
            else -> date.format(dateFormatter)
        }
        else -> date.format(dateFormatter)
    }

    private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 0xFF) shl 24)

    // ---------------------------------------------------------------- refresh timing

    /**
     * Redraw when the next lesson starts (→ "Teraz") or ends (→ drops off), and at midnight
     * ("Jutro" → "Dziś"). Inexact alarm: no exact-alarm permission needed, a minute late is fine.
     */
    private fun scheduleNextTick(context: Context, lessons: List<Lesson>, now: Long) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val lessonBoundary = lessons.flatMap { listOf(it.startMs, it.endMs) }.filter { it > now }.minOrNull()
        val midnight = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1)
            .atStartOfDay(zone).toInstant().toEpochMilli()
        val next = listOfNotNull(lessonBoundary, midnight).filter { it > now }.minOrNull() ?: return
        val pending = PendingIntent.getBroadcast(
            context, 1, refreshIntent(context), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching { alarm.set(AlarmManager.RTC, next + 5_000L, pending) }
    }

    fun cancelTick(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            context, 1, refreshIntent(context), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarm.cancel(pending)
    }

    private fun refreshIntent(context: Context): Intent =
        Intent(context, NextLessonsWidgetReceiver::class.java).setAction(ACTION_REFRESH)

    private fun openAppIntent(context: Context, targetDate: LocalDate? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "${NotificationTargetMapper.ACTION_OPEN_NOTIFICATION}.widget"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationTargetMapper.EXTRA_DESTINATION, AppDestination.TIMETABLE.name)
            putExtra(NotificationTargetMapper.EXTRA_MARK_SEEN, false)
            targetDate?.let { putExtra(NotificationTargetMapper.EXTRA_ITEM_ID, "date:$it") }
        }
        return PendingIntent.getActivity(
            context,
            2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/**
 * Refreshes all pinned instances of the "Najbliższe zajęcia" widget. Safe to call from sync workers or UI.
 */
suspend fun refreshNextLessonsWidget(context: Context) {
    withContext(Dispatchers.IO) {
        runCatching { NextLessonsWidget.updateAll(context.applicationContext) }
    }
}
