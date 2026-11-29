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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import pl.polslhub.App
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.app.OneUiThemePreset
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.model.PlanKind
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.OAuthCallbackResult
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SecretStore
import pl.polslhub.ui.theme.PerfFlags
import pl.polslhub.ui.util.DateTimeFormatters
import kotlin.test.Test

private class BenchSecretStore : SecretStore {
    private val map = linkedMapOf<String, String>()
    override suspend fun get(key: String): String? = map[key]
    override suspend fun put(key: String, value: String) { map[key] = value }
    override suspend fun delete(key: String) { map.remove(key) }
    override suspend fun clearAll() { map.clear() }
}

private class BenchBridge : PlatformBridge, FileSaver {
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) = Unit
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class BenchOAuth : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

/**
 * Opt-in frame-cost benchmark (POLSLHUB_BENCH=1). ImageComposeScene rasterises on the CPU, so absolute numbers are
 * pessimistic versus the GPU (Direct3D) window; use it for blur vs no-blur and transition-vs-steady comparisons.
 */
class PerfBenchmarkTest {
    @Test
    fun benchmark() = runBlocking {
        if (System.getenv("POLSLHUB_BENCH") != "1") return@runBlocking
        val http = HttpClient(MockEngine) { engine { addHandler { respond("{}", HttpStatusCode.OK) } } }
        val store = BenchSecretStore()
        val bridge = BenchBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = store,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = BenchOAuth(),
            customHttpClient = http,
        )
        val nowMs = DateTimeFormatters.nowMs()
        val monday = DateTimeFormatters.weekMonday(DateTimeFormatters.today(nowMs))
        container.database.planQueries.upsertPlan("me", "Mój plan", PlanKind.ME.dbValue, "me", 1L, nowMs)
        for (i in 0 until 20) {
            val d = monday.plus(i % 5, DateTimeUnit.DAY)
            val start = d.atTime(8 + (i / 5) * 2, 0, 0).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()
            container.database.planQueries.upsertLesson(
                id = "b$i", plan_id = "me", course_id = "C$i", course_name = "Przedmiot $i", class_type = "Wykład",
                group_no = 1L, start_epoch_ms = start, end_epoch_ms = start + 90L * 60_000L, room = "1$i",
                building = "AEiI", lecturers = "dr inż. Jan Nowak", unit_id = "u$i", fetched_at = nowMs,
            )
        }
        val vm = PolslHubViewModel(
            container = container,
            clockMillis = { nowMs },
            externalScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )
        withTimeout(5_000L) { vm.uiState.first { it.activePlanLessons.size >= 20 } }
        vm.setThemePreset(OneUiThemePreset.OBSIDIAN)

        fun median(l: List<Double>) = l.sorted()[l.size / 2]

        fun run(label: String, wDp: Int, hDp: Int, density: Float, noBlur: Boolean, prepareDay: Boolean) {
            PerfFlags.noBlur = noBlur
            vm.selectDestination(AppDestination.TIMETABLE)
            vm.selectScheduleMode(if (prepareDay) ScheduleViewMode.DAY else ScheduleViewMode.WEEK)
            val scene = ImageComposeScene(
                width = (wDp * density).toInt(), height = (hDp * density).toInt(), density = Density(density),
                coroutineContext = Dispatchers.Unconfined,
                content = { App(container = container, viewModelOverride = vm) },
            )
            try {
                var t = 0L
                fun frame(): Double {
                    val s = System.nanoTime(); scene.render(t); val e = System.nanoTime(); t += 16_666_667L
                    return (e - s) / 1e6
                }
                repeat(15) { frame() } // JIT + settle
                println("[bench] warm done $label")
                val steady = List(30) { frame() }
                println("[bench] steady done $label")
                val trans = mutableListOf<Double>()
                for (dest in listOf(AppDestination.GRADES, AppDestination.TIMETABLE)) {
                    repeat(10) { frame() }
                    vm.selectDestination(dest)
                    repeat(24) { trans += frame() } // 400ms transition window
                }
                println(
                    "[bench] %-34s steady median=%.1fms p95=%.1fms | transitions median=%.1fms p95=%.1fms max=%.1fms".format(
                        label, median(steady), steady.sorted()[(steady.size * 0.95).toInt()],
                        median(trans), trans.sorted()[(trans.size * 0.95).toInt()], trans.max(),
                    ),
                )
            } finally {
                scene.close()
                PerfFlags.noBlur = false
            }
        }

        if (System.getenv("POLSLHUB_BENCH_BISECT") == "1") {
            fun timeScene(label: String, content: @androidx.compose.runtime.Composable () -> Unit) {
                val sc = ImageComposeScene(width = 1920, height = 1080, density = Density(1.25f), coroutineContext = Dispatchers.Unconfined, content = content)
                try {
                    var t = 0L
                    val ts = List(5) { val a = System.nanoTime(); sc.render(t); t += 16_666_667L; (System.nanoTime() - a) / 1e6 }
                    println("[bench] BISECT %-40s frames(ms)=%s".format(label, ts.joinToString { "%.0f".format(it) }))
                } finally { sc.close() }
            }
            timeScene("backdrop only OBSIDIAN") { pl.polslhub.ui.theme.PolslFrostedBackdrop(OneUiThemePreset.OBSIDIAN) }
            timeScene("backdrop only LIGHT") { pl.polslhub.ui.theme.PolslFrostedBackdrop(OneUiThemePreset.LIGHT) }
            for (dest in listOf(AppDestination.SETTINGS, AppDestination.GRADES, AppDestination.NOTES, AppDestination.TIMETABLE)) {
                vm.selectDestination(dest)
                timeScene("App $dest") { App(container = container, viewModelOverride = vm) }
            }
            return@runBlocking
        }
        for (round in 1..1) {
            println("[bench] --- round $round")
            run("desktop 1920x1080@1.25 (wide)", 1536, 864, 1.25f, noBlur = false, prepareDay = false)
            run("desktop wide, NO_BLUR", 1536, 864, 1.25f, noBlur = true, prepareDay = false)
            run("phone 412x915@2.6 (blur on)", 412, 915, 2.6f, noBlur = false, prepareDay = true)
            run("phone 412x915@2.6 (NO_BLUR)", 412, 915, 2.6f, noBlur = true, prepareDay = true)
        }
    }
}
