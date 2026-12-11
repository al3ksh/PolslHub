package pl.polslhub.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.App
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemePreset
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.model.PlanKind
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.OAuthCallbackResult
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SecretStore
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.usos.UsosOAuthClient
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

private class PlanQaSecretStore : SecretStore {
    private val map = linkedMapOf<String, String>()
    override suspend fun get(key: String): String? = map[key]
    override suspend fun put(key: String, value: String) {
        map[key] = value
    }

    override suspend fun delete(key: String) {
        map.remove(key)
    }

    override suspend fun clearAll() {
        map.clear()
    }
}

private class PlanQaPlatformBridge : PlatformBridge, FileSaver {
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) = Unit
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class PlanQaOAuthCallbackProvider : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

/** Phone Plan screen renders (day / week / empty day, dark + light). Output only with POLSLHUB_QA_SCREENSHOT_DIR. */
class VisualQaRenderPhonePlanTest {

    private fun runPhone(steps: (PolslHubViewModel, LocalDate, LocalDate) -> List<Pair<String, suspend () -> Unit>>) = runBlocking {
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } }

        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val secretStore = PlanQaSecretStore().apply {
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-sample-token-placeholder")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "qa-sample-secret-placeholder")
        }
        val bridge = PlanQaPlatformBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secretStore,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = PlanQaOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )
        // POLSLHUB_QA_NOW=HH:mm pins the clock (on 2026-12-01) for deterministic README renders.
        System.getenv("POLSLHUB_QA_NOW")?.split(":")?.let { (h, m) ->
            DateTimeFormatters.fixedNowMsForTests = kotlinx.datetime.LocalDate(2026, 12, 1)
                .atTime(h.toInt(), m.toInt()).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()
        }
        val nowMs = DateTimeFormatters.nowMs()
        val today = DateTimeFormatters.today(nowMs)
        val monday = DateTimeFormatters.weekMonday(today)
        // Saturday of the current week has no lessons (empty-day state).
        val saturday = monday.plus(5, DateTimeUnit.DAY)

        fun atTimeMs(date: LocalDate, hour: Int, minute: Int): Long =
            date.atTime(hour, minute, 0).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()

        try {
            val db = container.database
            db.planQueries.upsertPlan(
                id = "me",
                name = "Mój plan",
                kind = PlanKind.ME.dbValue,
                source = "me",
                is_active = 1L,
                last_synced_at = nowMs - 15L * 60_000L,
            )
            val sample = listOf(
                Triple(monday, 8 to 30, Triple("Systemy Operacyjne", "Wykład", "102" to "Wydział AEiI")),
                Triple(monday, 10 to 15, Triple("Bazy Danych", "Laboratorium", "412" to "Wydział AEiI")),
                Triple(monday, 12 to 15, Triple("Podstawy Programowania", "Ćwiczenia", "210" to "Wydział AEiI")),
                Triple(monday.plus(1, DateTimeUnit.DAY), 8 to 30, Triple("Sieci Komputerowe", "Wykład", "204" to "Wydział AEiI")),
                Triple(monday.plus(1, DateTimeUnit.DAY), 10 to 15, Triple("Algorytmy i Struktury Danych", "Wykład", "102" to "Wydział AEiI")),
                Triple(monday.plus(1, DateTimeUnit.DAY), 12 to 15, Triple("Bazy Danych", "Laboratorium", "412" to "Wydział AEiI")),
                Triple(monday.plus(1, DateTimeUnit.DAY), 12 to 15, Triple("Inżynieria Oprogramowania", "Laboratorium", "318" to "Wydział AEiI")),
                Triple(monday.plus(2, DateTimeUnit.DAY), 10 to 15, Triple("Algorytmy i Struktury Danych", "Laboratorium", "305" to "Wydział AEiI")),
                Triple(monday.plus(2, DateTimeUnit.DAY), 14 to 0, Triple("Język Angielski B2+", "Ćwiczenia", "12" to "SJO")),
                Triple(monday.plus(3, DateTimeUnit.DAY), 8 to 30, Triple("Sztuczna Inteligencja", "Wykład", "102" to "Wydział AEiI")),
                Triple(monday.plus(3, DateTimeUnit.DAY), 12 to 15, Triple("Bazy Danych", "Projekt", "410" to "Wydział AEiI")),
                Triple(monday.plus(4, DateTimeUnit.DAY), 10 to 15, Triple("Programowanie Aplikacji Mobilnych", "Laboratorium", "321" to "Wydział AEiI")),
                Triple(monday.plus(4, DateTimeUnit.DAY), 12 to 15, Triple("Podstawy Automatyki", "Wykład", "201" to "Wydział AEiI")),
            )
            sample.forEachIndexed { idx, (date, hm, meta) ->
                val startMs = atTimeMs(date, hm.first, hm.second)
                db.planQueries.upsertLesson(
                    id = "wk_$idx", plan_id = "me", course_id = "INF-${100 + idx}",
                    course_name = meta.first, class_type = meta.second, group_no = 1L,
                    start_epoch_ms = startMs, end_epoch_ms = startMs + 90L * 60_000L,
                    room = meta.third.first, building = meta.third.second,
                    lecturers = "dr inż. Piotr Wiśniewski", unit_id = "u_wk_$idx", fetched_at = nowMs,
                )
            }
            // Today: one past, one live, one upcoming (relative to the injected clock), so the
            // dimmed / accent-tinted states always show.
            val todayLessons = listOf(
                Triple("today_1", nowMs - 200L * 60_000L, Triple("Algorytmy i Struktury Danych", "Wykład", "102" to "Wydział AEiI")),
                Triple("today_2", nowMs - 30L * 60_000L, Triple("Bazy Danych", "Laboratorium", "412" to "Wydział AEiI")),
                Triple("today_3", nowMs + 90L * 60_000L, Triple("Inżynieria Oprogramowania", "Projekt", "314" to "Wydział AEiI")),
            )
            // With a pinned clock (README renders) the week above already matches the wide QA data.
            (if (System.getenv("POLSLHUB_QA_NOW") != null) emptyList() else todayLessons).forEach { (id, startMs, meta) ->
                db.planQueries.upsertLesson(
                    id = id, plan_id = "me", course_id = "INF-$id",
                    course_name = meta.first, class_type = meta.second, group_no = 2L,
                    start_epoch_ms = startMs, end_epoch_ms = startMs + 90L * 60_000L,
                    room = meta.third.first, building = meta.third.second,
                    lecturers = "dr inż. Anna Kowalczyk", unit_id = "u_$id", fetched_at = nowMs,
                )
            }

            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = PolslHubViewModel(container = container, clockMillis = { nowMs }, externalScope = vmScope)
            try {
                withTimeout(5_000L) {
                    vm.uiState.first { it.plans.isNotEmpty() && it.activePlanLessons.size >= 10 && it.isUsosLoggedIn }
                }
                val density = 2f
                val scene = ImageComposeScene(
                    width = (412 * density).toInt(),
                    height = (915 * density).toInt(),
                    density = Density(density),
                    coroutineContext = Dispatchers.Unconfined,
                    content = { App(container = container, viewModelOverride = vm) },
                )
                var nanoTime = 0L
                try {
                    for ((fileName, prepare) in steps(vm, today, saturday)) {
                        runBlocking { prepare() }
                        repeat(3) {
                            scene.render(nanoTime)
                            nanoTime += 300_000_000L
                        }
                        val image = scene.render(nanoTime)
                        nanoTime += 16_000_000L
                        val png = image.encodeToData(EncodedImageFormat.PNG)?.bytes
                        assertTrue(png != null && png.isNotEmpty(), "PNG encoding failed for $fileName")
                        if (outputDir != null) File(outputDir, fileName).writeBytes(png)
                    }
                } finally {
                    scene.close()
                }
            } finally {
                vm.close()
                vmScope.cancel()
            }
        } finally {
            DateTimeFormatters.fixedNowMsForTests = null
            container.close()
        }
    }

    private fun PolslHubViewModel.openSchedule(preset: ThemePreset, mode: ScheduleViewMode, date: LocalDate) {
        setThemePreset(preset)
        selectDestination(AppDestination.TIMETABLE)
        inspectLesson(null)
        selectScheduleMode(mode)
        selectDate(date)
    }

    @Test
    fun renderPhoneScheduleDark() = runPhone { vm, today, saturday ->
        listOf(
            "phone_obsidian_day.png" to { vm.openSchedule(ThemePreset.OBSIDIAN, ScheduleViewMode.DAY, today) },
            "phone_obsidian_week.png" to { vm.openSchedule(ThemePreset.OBSIDIAN, ScheduleViewMode.WEEK, today) },
            "phone_obsidian_empty_day.png" to { vm.openSchedule(ThemePreset.OBSIDIAN, ScheduleViewMode.DAY, saturday) },
        )
    }

    @Test
    fun renderPhoneScheduleLight() = runPhone { vm, today, saturday ->
        listOf(
            "phone_light_day.png" to { vm.openSchedule(ThemePreset.LIGHT, ScheduleViewMode.DAY, today) },
            "phone_light_week.png" to { vm.openSchedule(ThemePreset.LIGHT, ScheduleViewMode.WEEK, today) },
            "phone_light_empty_day.png" to { vm.openSchedule(ThemePreset.LIGHT, ScheduleViewMode.DAY, saturday) },
        )
    }
}
