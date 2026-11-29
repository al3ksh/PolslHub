package pl.polslhub.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.polslhub.MainActivity
import pl.polslhub.db.AndroidDatabaseDriverFactory
import pl.polslhub.db.PolslHubDatabase
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class WidgetLessonItem(
    val timeRange: String,
    val dayLabel: String,
    val courseName: String,
    val locationLabel: String?,
)

private data class WidgetUiState(
    val planName: String?,
    val lessons: List<WidgetLessonItem>,
)

/**
 * Samsung One UI 9.5 Frosted Glass Glance widget displaying the next 3 upcoming lessons
 * from the active offline timetable in SQLDelight.
 */
class NextLessonsWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = withContext(Dispatchers.IO) {
            loadWidgetState(context)
        }
        provideContent {
            GlanceTheme {
                NextLessonsWidgetContent(state)
            }
        }
    }

    private fun loadWidgetState(context: Context): WidgetUiState {
        val driver = AndroidDatabaseDriverFactory(context.applicationContext).createDriver()
        return try {
            val db = PolslHubDatabase(driver)
            val activePlan = db.planQueries.selectActivePlan().executeAsOneOrNull()
                ?: db.planQueries.selectAllPlans().executeAsList().firstOrNull()
            if (activePlan == null) {
                return WidgetUiState(planName = null, lessons = emptyList())
            }

            val nowMs = System.currentTimeMillis()
            val rows = db.planQueries.selectUpcomingLessons(
                plan_id = activePlan.id,
                end_epoch_ms = nowMs,
                value_ = 3L,
            ).executeAsList()

            val zone = ZoneId.of("Europe/Warsaw")
            val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
            val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
            val dateFormatter = DateTimeFormatter.ofPattern("dd.MM")

            val items = rows.map { row ->
                val startZdt = Instant.ofEpochMilli(row.start_epoch_ms).atZone(zone)
                val endZdt = Instant.ofEpochMilli(row.end_epoch_ms).atZone(zone)
                val timeRange = "${startZdt.format(timeFormatter)}–${endZdt.format(timeFormatter)}"
                val dayLabel = formatDayLabel(startZdt.toLocalDate(), today, dateFormatter)
                val location = listOfNotNull(
                    row.room?.takeIf { it.isNotBlank() },
                    row.building?.takeIf { it.isNotBlank() },
                ).joinToString(" • ").ifEmpty { null }

                WidgetLessonItem(
                    timeRange = timeRange,
                    dayLabel = dayLabel,
                    courseName = row.course_name,
                    locationLabel = location,
                )
            }

            WidgetUiState(
                planName = activePlan.name,
                lessons = items,
            )
        } catch (_: Exception) {
            WidgetUiState(planName = null, lessons = emptyList())
        } finally {
            driver.close()
        }
    }

    private fun formatDayLabel(
        lessonDate: LocalDate,
        today: LocalDate,
        dateFormatter: DateTimeFormatter,
    ): String = when (lessonDate) {
        today -> "Dziś"
        today.plusDays(1) -> "Jutro"
        else -> lessonDate.format(dateFormatter)
    }
}

class RefreshNextLessonsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        NextLessonsWidget().update(context, glanceId)
    }
}

/**
 * Refreshes all pinned instances of [NextLessonsWidget]. Safe to call from sync workers or UI.
 */
suspend fun refreshNextLessonsWidget(context: Context) {
    runCatching {
        NextLessonsWidget().updateAll(context.applicationContext)
    }
}

@Composable
private fun NextLessonsWidgetContent(state: WidgetUiState) {
    val frostedContainer = ColorProvider(
        day = Color(0xEAF2F7FF),
        night = Color(0xE0141C28),
    )
    val frostedCard = ColorProvider(
        day = Color(0xC8FFFFFF),
        night = Color(0x99202B3D),
    )
    val oneUiBlue = ColorProvider(
        day = Color(0xFF0381FE),
        night = Color(0xFF3B9BFF),
    )
    val oneUiBlueTint = ColorProvider(
        day = Color(0x1F0381FE),
        night = Color(0x2E3B9BFF),
    )
    val primaryText = ColorProvider(
        day = Color(0xFF0E1624),
        night = Color(0xFFF3F7FD),
    )
    val secondaryText = ColorProvider(
        day = Color(0xFF526075),
        night = Color(0xFFA8B5C9),
    )
    val roomPillBg = ColorProvider(
        day = Color(0x140E1624),
        night = Color(0x26FFFFFF),
    )

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(frostedContainer)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "Najbliższe zajęcia",
                    style = TextStyle(
                        color = primaryText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                if (!state.planName.isNullOrBlank()) {
                    Text(
                        text = state.planName,
                        style = TextStyle(
                            color = secondaryText,
                            fontSize = 11.sp,
                        ),
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            Row(
                modifier = GlanceModifier
                    .cornerRadius(16.dp)
                    .background(oneUiBlueTint)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .clickable(actionRunCallback<RefreshNextLessonsAction>()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Odśwież",
                    style = TextStyle(
                        color = oneUiBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        if (state.lessons.isEmpty()) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(18.dp)
                    .background(frostedCard)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Brak nadchodzących zajęć",
                    style = TextStyle(
                        color = primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = "Dotknij, aby otworzyć PolslHub",
                    style = TextStyle(
                        color = secondaryText,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }
        } else {
            state.lessons.forEachIndexed { index, lesson ->
                if (index > 0) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                }
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .cornerRadius(16.dp)
                        .background(frostedCard)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = GlanceModifier
                            .cornerRadius(12.dp)
                            .background(oneUiBlueTint)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = lesson.dayLabel,
                            style = TextStyle(
                                color = oneUiBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                        Text(
                            text = lesson.timeRange,
                            style = TextStyle(
                                color = oneUiBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(10.dp))

                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = lesson.courseName,
                            style = TextStyle(
                                color = primaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                        if (!lesson.locationLabel.isNullOrBlank()) {
                            Spacer(modifier = GlanceModifier.height(3.dp))
                            Row(
                                modifier = GlanceModifier
                                    .cornerRadius(10.dp)
                                    .background(roomPillBg)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = lesson.locationLabel,
                                    style = TextStyle(
                                        color = secondaryText,
                                        fontSize = 11.sp,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
