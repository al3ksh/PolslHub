package pl.polslhub.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.polslhub.MainActivity
import pl.polslhub.R
import pl.polslhub.app.OneUiThemePreset
import pl.polslhub.db.AndroidDatabaseDriverFactory
import pl.polslhub.db.PolslHubDatabase
import pl.polslhub.ui.components.lessonStyleFor
import pl.polslhub.ui.theme.polslPalette
import pl.polslhub.ui.theme.presetBackgroundColor
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * "Najbliższe zajęcia" home-screen widget, drawn with plain RemoteViews so One UI can put its
 * frosted wallpaper blur behind it (root = @android:id/background with a semi-transparent tint,
 * widgetStyle="colorful" in the provider info). Colours follow the app's selected theme preset.
 */
object NextLessonsWidget {

    const val ACTION_REFRESH = "pl.polslhub.widget.ACTION_REFRESH"

    private const val MAX_ROWS = 4
    private const val MIN_WIDTH_DP = 0f
    private const val KEY_THEME_PRESET = "theme_preset"
    private val zone: ZoneId = ZoneId.of("Europe/Warsaw")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM")

    private data class Lesson(
        val startMs: Long,
        val endMs: Long,
        val courseName: String,
        val classType: String?,
        val location: String?,
    )

    private data class State(
        val preset: OneUiThemePreset,
        val planName: String?,
        val lessons: List<Lesson>,
    )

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
        val state = loadState(context)
        val now = System.currentTimeMillis()
        for (id in ids) {
            val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Responsive layouts: the launcher picks the variant that fits the widget's real size,
                // so the number of lessons always matches the space (no clipped half rows).
                RemoteViews((1..MAX_ROWS).associate { rows ->
                    SizeF(MIN_WIDTH_DP, heightForRows(rows)) to render(context, state, rows, now)
                })
            } else {
                render(context, state, rowsFor(manager.getAppWidgetOptions(id)), now)
            }
            manager.updateAppWidget(id, views)
        }
        scheduleNextTick(context, state, now)
    }

    /** Header with padding ~72dp, each lesson row ~56dp including its gap. */
    private fun heightForRows(rows: Int): Float = if (rows == 1) 0f else 72f + 56f * rows

    /** Pre-Android 12 fallback: estimate from the portrait height the launcher reports. */
    private fun rowsFor(options: Bundle?): Int {
        val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
        if (heightDp <= 0) return 2
        return (1..MAX_ROWS).last { heightForRows(it) <= heightDp }
    }

    private fun loadState(context: Context): State {
        val driver = AndroidDatabaseDriverFactory(context.applicationContext).createDriver()
        return try {
            val db = PolslHubDatabase(driver)
            val preset = OneUiThemePreset.fromDb(
                runCatching { db.settingQueries.selectSetting(KEY_THEME_PRESET).executeAsOneOrNull() }.getOrNull(),
            )
            val plan = db.planQueries.selectActivePlan().executeAsOneOrNull()
                ?: db.planQueries.selectAllPlans().executeAsList().firstOrNull()
                ?: return State(preset, null, emptyList())
            val lessons = db.planQueries.selectUpcomingLessons(
                plan_id = plan.id,
                end_epoch_ms = System.currentTimeMillis(),
                value_ = MAX_ROWS.toLong(),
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
            State(preset, plan.name, lessons)
        } catch (_: Exception) {
            State(OneUiThemePreset.OBSIDIAN, null, emptyList())
        } finally {
            driver.close()
        }
    }

    private fun render(context: Context, state: State, maxRows: Int, now: Long): RemoteViews {
        val palette = polslPalette(state.preset)
        val light = state.preset.isLight
        val accent = palette.accent.toArgb()
        val textPrimary = palette.textPrimary.toArgb()
        val textSecondary = palette.textSecondary.toArgb()
        val onAccent = palette.onAccent.toArgb()
        // Semi-transparent (never 0xFF), otherwise One UI draws a flat card instead of glass.
        val glass = withAlpha(presetBackgroundColor(state.preset).toArgb(), if (light) 0xA6 else 0x8C)

        val v = RemoteViews(context.packageName, R.layout.widget_next_lessons)
        v.setInt(android.R.id.background, "setBackgroundColor", glass)
        v.setTextColor(R.id.title, textPrimary)
        v.setTextColor(R.id.subtitle, textSecondary)
        v.setTextColor(R.id.empty_title, textPrimary)
        v.setTextColor(R.id.empty_subtitle, textSecondary)
        tint(v, R.id.accent_dot, accent, 0xFF)
        tint(v, R.id.refresh_bg, accent, if (light) 0x24 else 0x33)
        tint(v, R.id.refresh_icon, accent, 0xFF)

        if (state.planName.isNullOrBlank()) {
            v.setViewVisibility(R.id.subtitle, View.GONE)
        } else {
            v.setTextViewText(R.id.subtitle, state.planName)
            v.setViewVisibility(R.id.subtitle, View.VISIBLE)
        }

        v.setOnClickPendingIntent(android.R.id.background, openAppIntent(context))
        v.setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(
            context, 0, refreshIntent(context), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ))

        v.removeAllViews(R.id.rows)
        val lessons = state.lessons.take(maxRows)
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
            val type = lessonStyleFor(lesson.classType, light)

            val row = RemoteViews(context.packageName, R.layout.widget_lesson_row)
            tint(row, R.id.row_bg, Color.WHITE, if (light) 0x99 else 0x1A)
            tint(row, R.id.row_bar, type.color.toArgb(), 0xFF)
            row.setTextViewText(R.id.row_start, start.format(timeFormatter))
            row.setTextViewText(R.id.row_end, end.format(timeFormatter))
            row.setTextColor(R.id.row_start, textPrimary)
            row.setTextColor(R.id.row_end, textSecondary)
            row.setTextViewText(R.id.row_course, lesson.courseName)
            row.setTextColor(R.id.row_course, textPrimary)

            val meta = listOfNotNull(
                lesson.classType?.takeIf { it.isNotBlank() }?.let { type.shortBadge },
                lesson.location,
            ).joinToString(" · ")
            if (meta.isEmpty()) {
                row.setViewVisibility(R.id.row_meta, View.GONE)
            } else {
                row.setTextViewText(R.id.row_meta, meta)
                row.setTextColor(R.id.row_meta, textSecondary)
            }

            row.setTextViewText(R.id.row_day, if (ongoing) "Teraz" else dayLabel(start.toLocalDate(), today))
            val pillBg = if (ongoing) accent else withAlpha(accent, if (light) 0x24 else 0x33)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                row.setColorStateList(R.id.row_day, "setBackgroundTintList", ColorStateList.valueOf(pillBg))
                row.setTextColor(R.id.row_day, if (ongoing) onAccent else accent)
            } else {
                // No remotable background tint before Android 12: plain accent label instead of a pill.
                row.setInt(R.id.row_day, "setBackgroundColor", Color.TRANSPARENT)
                row.setTextColor(R.id.row_day, accent)
            }
            v.addView(R.id.rows, row)
        }
        return v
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

    /** ImageView tint that works on every API level: opaque colour filter plus image alpha. */
    private fun tint(v: RemoteViews, id: Int, color: Int, alpha: Int) {
        v.setInt(id, "setColorFilter", color or (0xFF shl 24))
        v.setInt(id, "setImageAlpha", alpha)
    }

    private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0x01, 0xFE) shl 24)

    /**
     * Redraw when the first lesson starts (→ "Teraz") or ends (→ drops off), and at midnight
     * ("Jutro" → "Dziś"). Inexact alarm: no exact-alarm permission needed, a minute late is fine.
     */
    private fun scheduleNextTick(context: Context, state: State, now: Long) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val first = state.lessons.firstOrNull()
        val lessonBoundary = first?.let { if (it.startMs > now) it.startMs else it.endMs }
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

    private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 2,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/**
 * Refreshes all pinned instances of the "Najbliższe zajęcia" widget. Safe to call from sync workers or UI.
 */
suspend fun refreshNextLessonsWidget(context: Context) {
    withContext(Dispatchers.IO) {
        runCatching { NextLessonsWidget.updateAll(context.applicationContext) }
    }
}
