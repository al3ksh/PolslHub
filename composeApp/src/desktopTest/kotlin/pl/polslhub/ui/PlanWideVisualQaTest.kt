package pl.polslhub.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import kotlin.math.abs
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
import kotlinx.coroutines.delay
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
import pl.polslhub.ui.screens.isoWeekNumber
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.usos.UsosOAuthClient
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class WidePlanQaSecretStore : SecretStore {
    private val map = linkedMapOf<String, String>()
    override suspend fun get(key: String): String? = map[key]
    override suspend fun put(key: String, value: String) { map[key] = value }
    override suspend fun delete(key: String) { map.remove(key) }
    override suspend fun clearAll() { map.clear() }
}

private class WidePlanQaPlatformBridge : PlatformBridge, FileSaver {
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) = Unit
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class WidePlanQaOAuthCallbackProvider : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

/** Wide/desktop Plan screen tests and visual QA renders (week, day, light, other plan, inspector, hover). */
class PlanWideVisualQaTest {

    @Test
    fun isoWeekNumberMatchesIso8601Boundaries() {
        assertEquals(49, isoWeekNumber(LocalDate(2026, 11, 30)))
        assertEquals(49, isoWeekNumber(LocalDate(2026, 12, 6)))
        assertEquals(1, isoWeekNumber(LocalDate(2025, 12, 29)))
        assertEquals(1, isoWeekNumber(LocalDate(2026, 1, 1)))
        assertEquals(52, isoWeekNumber(LocalDate(2023, 1, 1)))
    }

    @Test
    fun renderWidePlanStates() = runBlocking {
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } }

        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val secretStore = WidePlanQaSecretStore().apply {
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-sample-token-placeholder")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "qa-sample-secret-placeholder")
        }
        val bridge = WidePlanQaPlatformBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secretStore,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = WidePlanQaOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )

        // Fixed Tuesday 2026-12-01 at 12:12 (week 49) so past lessons, "Teraz" line, and next banner are all in frame.
        val today = LocalDate(2026, 12, 1)
        val monday = DateTimeFormatters.weekMonday(today)
        fun atTimeMs(date: LocalDate, hour: Int, minute: Int): Long =
            date.atTime(hour, minute, 0).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()
        val fixedNowMs = System.getenv("POLSLHUB_QA_NOW")?.split(":")?.let { (h, m) -> atTimeMs(today, h.toInt(), m.toInt()) }
            ?: atTimeMs(today, 12, 12)
        DateTimeFormatters.fixedNowMsForTests = fixedNowMs

        try {
            val db = container.database
            db.planQueries.upsertPlan(
                id = "me",
                name = "Mój plan",
                kind = PlanKind.ME.dbValue,
                source = "me",
                is_active = 1L,
                last_synced_at = fixedNowMs - 15L * 60_000L,
            )
            db.planQueries.upsertPlan(
                id = "lecturer:108",
                name = "dr hab. inż. Marek Nowak",
                kind = PlanKind.LECTURER.dbValue,
                source = "108",
                is_active = 0L,
                last_synced_at = fixedNowMs - 2L * 3_600_000L,
            )

            val sampleLessons = listOf(
                Triple(monday, 8 to 30, Triple("Systemy Operacyjne", "Wykład", "102" to "Wydział AEiI")),
                Triple(monday, 10 to 15, Triple("Bazy Danych", "Laboratorium", "412" to "Wydział AEiI")),
                Triple(monday, 12 to 15, Triple("Podstawy Programowania", "Ćwiczenia", "210" to "Wydział AEiI")),
                Triple(today, 8 to 30, Triple("Sieci Komputerowe", "Wykład", "204" to "Wydział AEiI")),
                Triple(today, 10 to 15, Triple("Algorytmy i Struktury Danych", "Wykład", "102" to "Wydział AEiI")),
                Triple(today, 12 to 15, Triple("Bazy Danych", "Laboratorium", "412" to "Wydział AEiI")),
                Triple(today, 12 to 15, Triple("Inżynieria Oprogramowania", "Laboratorium", "318" to "Wydział AEiI")),
                Triple(monday.plus(2, DateTimeUnit.DAY), 10 to 15, Triple("Algorytmy i Struktury Danych", "Laboratorium", "305" to "Wydział AEiI")),
                Triple(monday.plus(2, DateTimeUnit.DAY), 14 to 0, Triple("Język Angielski B2+", "Ćwiczenia", "12" to "SJO")),
                Triple(monday.plus(3, DateTimeUnit.DAY), 8 to 30, Triple("Sztuczna Inteligencja", "Wykład", "102" to "Wydział AEiI")),
                Triple(monday.plus(3, DateTimeUnit.DAY), 12 to 15, Triple("Bazy Danych", "Projekt", "410" to "Wydział AEiI")),
                Triple(monday.plus(4, DateTimeUnit.DAY), 10 to 15, Triple("Programowanie Aplikacji Mobilnych", "Laboratorium", "321" to "Wydział AEiI")),
                Triple(monday.plus(4, DateTimeUnit.DAY), 12 to 15, Triple("Podstawy Automatyki", "Wykład", "201" to "Wydział AEiI")),
            )

            sampleLessons.forEachIndexed { idx, (date, hm, meta) ->
                val startMs = atTimeMs(date, hm.first, hm.second)
                db.planQueries.upsertLesson(
                    id = "wk_$idx",
                    plan_id = "me",
                    course_id = "INF-${100 + idx}",
                    course_name = meta.first,
                    class_type = meta.second,
                    group_no = ((idx % 3) + 1).toLong(),
                    start_epoch_ms = startMs,
                    end_epoch_ms = startMs + 90L * 60_000L,
                    room = meta.third.first,
                    building = meta.third.second,
                    lecturers = if (idx % 2 == 0) "dr hab. inż. Marek Nowak" else "dr inż. Piotr Wiśniewski",
                    unit_id = "u_wk_$idx",
                    fetched_at = fixedNowMs,
                )
            }

            // Lecturer plan lessons centered around current time so "Teraz" line + past dimming + next line are always in viewport
            val realNowMs = DateTimeFormatters.nowMs()
            val realToday = DateTimeFormatters.today(realNowMs)
            val pastStart = (realNowMs - 140L * 60_000L).coerceAtLeast(atTimeMs(realToday, 6, 0))
            val upcomingStart = (realNowMs + 25L * 60_000L).coerceAtMost(atTimeMs(realToday, 22, 15))
            db.planQueries.upsertLesson(
                id = "lec_past",
                plan_id = "lecturer:108",
                course_id = "INF-100",
                course_name = "Systemy Operacyjne",
                class_type = "Wykład",
                group_no = 1L,
                start_epoch_ms = pastStart,
                end_epoch_ms = pastStart + 90L * 60_000L,
                room = "102",
                building = "Wydział AEiI",
                lecturers = "dr hab. inż. Marek Nowak",
                unit_id = "u_lec_past",
                fetched_at = fixedNowMs,
            )
            db.planQueries.upsertLesson(
                id = "lec_next",
                plan_id = "lecturer:108",
                course_id = "INF-101",
                course_name = "Bazy Danych",
                class_type = "Laboratorium",
                group_no = 2L,
                start_epoch_ms = upcomingStart,
                end_epoch_ms = upcomingStart + 90L * 60_000L,
                room = "412",
                building = "Wydział AEiI",
                lecturers = "dr hab. inż. Marek Nowak",
                unit_id = "u_lec_next",
                fetched_at = fixedNowMs,
            )

            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = PolslHubViewModel(
                container = container,
                clockMillis = { fixedNowMs },
                externalScope = vmScope,
            )
            try {
                withTimeout(5_000L) {
                    vm.uiState.first { it.plans.size == 2 && it.activePlanLessons.size >= 12 && it.isUsosLoggedIn }
                }

                val density = System.getenv("POLSLHUB_QA_DENSITY")?.toFloatOrNull() ?: 1.5f
                val widthDp = 1220
                val heightDp = 820
                val scene = ImageComposeScene(
                    width = (widthDp * density).toInt(),
                    height = (heightDp * density).toInt(),
                    density = Density(density),
                    coroutineContext = Dispatchers.Unconfined,
                    content = { App(container = container, viewModelOverride = vm) },
                )
                var nanoTime = 0L
                pl.polslhub.ui.screens.touchpadClockMsSource = { nanoTime / 1_000_000L + 1_000L }

                fun capture(fileName: String, frames: Int = 3, afterPrepare: () -> Unit = {}) {
                    repeat(frames) {
                        scene.render(nanoTime)
                        nanoTime += 300_000_000L
                    }
                    afterPrepare()
                    val image = scene.render(nanoTime)
                    nanoTime += 16_000_000L
                    val png = image.encodeToData(EncodedImageFormat.PNG)?.bytes
                    assertTrue(png != null && png.isNotEmpty(), "PNG encoding failed for $fileName")
                    if (outputDir != null) {
                        File(outputDir, fileName).writeBytes(png)
                    }
                }

                try {
                    vm.setThemePreset(ThemePreset.OBSIDIAN)
                    vm.selectDestination(AppDestination.TIMETABLE)
                    vm.selectScheduleMode(ScheduleViewMode.WEEK)
                    vm.selectDate(today)
                    vm.inspectLesson(null)
                    capture("wide_plan_obsidian_week.png")

                    // Hover the leftmost padding of the "Mój plan ⌄" selector pill to verify symmetric pill + hit box
                    val hoverOverPlanPillLeft = Offset(240f * density, 88f * density)
                    scene.sendPointerEvent(
                        eventType = PointerEventType.Move,
                        position = hoverOverPlanPillLeft,
                    )
                    capture("wide_plan_obsidian_plan_pill_hover.png", frames = 3)

                    // Hover Tuesday 12:15 left block (x=515dp, y=515dp) so tooltip overlaps colored lesson blocks
                    val hoverOverBlock = Offset(515f * density, 515f * density)
                    scene.sendPointerEvent(
                        eventType = PointerEventType.Move,
                        position = hoverOverBlock,
                    )
                    capture("wide_plan_obsidian_hover.png", frames = 4)
                    vm.setOverlayBlurEnabled(false)
                    capture("wide_plan_obsidian_hover_no_blur.png", frames = 3)
                    vm.setOverlayBlurEnabled(true)
                    vm.setThemePreset(ThemePreset.LIGHT)
                    capture("wide_plan_light_hover.png", frames = 3)
                    vm.setThemePreset(ThemePreset.OBSIDIAN)

                    // Quick sweep across 5 blocks to verify tooltip appearance/dismissal latency (blur vs no-blur vs idle)
                    val sweepTargets = listOf(
                        Offset(378f * density, 380f * density),
                        Offset(560f * density, 380f * density),
                        Offset(760f * density, 380f * density),
                        Offset(940f * density, 515f * density),
                        Offset(1120f * density, 380f * density),
                    )
                    fun measureSweep(blurEnabled: Boolean, withTooltip: Boolean): Pair<Double, Double> {
                        vm.setOverlayBlurEnabled(blurEnabled)
                        scene.render(nanoTime); nanoTime += 16_000_000L
                        val times = mutableListOf<Double>()
                        for (pos in sweepTargets) {
                            scene.sendPointerEvent(PointerEventType.Move, if (withTooltip) pos else Offset(10f * density, 10f * density))
                            repeat(3) {
                                val t0 = System.nanoTime()
                                scene.render(nanoTime)
                                times += (System.nanoTime() - t0) / 1e6
                                nanoTime += 150_000_000L
                            }
                        }
                        return times.sorted()[times.size / 2] to times.max()
                    }
                    val (idleMed, idleMax) = measureSweep(blurEnabled = true, withTooltip = false)
                    val (blurMed, blurMax) = measureSweep(blurEnabled = true, withTooltip = true)
                    val (noblurMed, noblurMax) = measureSweep(blurEnabled = false, withTooltip = true)
                    vm.setOverlayBlurEnabled(true)
                    println(
                        "[tooltip-perf] blur=true(no-tooltip) med=%.1f max=%.1f | blur=true(tooltip) med=%.1f max=%.1f | blur=false(tooltip) med=%.1f max=%.1f".format(
                            idleMed, idleMax, blurMed, blurMax, noblurMed, noblurMax,
                        ),
                    )

                    // Move pointer away
                    scene.sendPointerEvent(
                        eventType = PointerEventType.Move,
                        position = Offset(10f * density, 10f * density),
                    )

                    // Open docked inspector (frosted in Obsidian, opaque when blur disabled, frosted in Light)
                    // Also measure 1st-open vs 2nd-open frame cost after warm-up.
                    val inspectTarget = vm.uiState.value.activePlanLessons.firstOrNull { it.courseName == "Bazy Danych" }
                    fun measureInspectorOpen(): Pair<Double, Double> {
                        val openTimes = mutableListOf<Double>()
                        vm.inspectLesson(inspectTarget)
                        repeat(12) {
                            val t0 = System.nanoTime()
                            scene.render(nanoTime)
                            openTimes += (System.nanoTime() - t0) / 1e6
                            nanoTime += 20_000_000L
                        }
                        return openTimes.first() to openTimes.max()
                    }
                    val (firstOpenFrame1, firstOpenMax) = measureInspectorOpen()
                    vm.inspectLesson(null)
                    repeat(12) { scene.render(nanoTime); nanoTime += 20_000_000L }
                    val (secondOpenFrame1, secondOpenMax) = measureInspectorOpen()
                    println(
                        "[inspector-perf] 1st-open frame1=%.1fms max=%.1fms | 2nd-open frame1=%.1fms max=%.1fms".format(
                            firstOpenFrame1, firstOpenMax, secondOpenFrame1, secondOpenMax,
                        ),
                    )
                    capture("wide_plan_obsidian_inspector.png")
                    vm.setOverlayBlurEnabled(false)
                    capture("wide_plan_obsidian_inspector_no_blur.png")
                    vm.setOverlayBlurEnabled(true)
                    vm.setThemePreset(ThemePreset.LIGHT)
                    capture("wide_plan_light_inspector.png")
                    vm.setThemePreset(ThemePreset.OBSIDIAN)
                    vm.inspectLesson(null)

                    // Verify touchpad horizontal scroll gesture shifts exactly 1 week even with a long momentum tail
                    val beforeScrollDate = vm.uiState.value.selectedDate
                    val scrollCenter = Offset(700f * density, 400f * density)
                    // Vertical scroll over the grid must not shift pages
                    repeat(4) {
                        scene.sendPointerEvent(
                            eventType = PointerEventType.Scroll,
                            position = scrollCenter,
                            scrollDelta = Offset(0.1f, 1.5f),
                            timeMillis = nanoTime / 1_000_000L,
                        )
                        scene.render(nanoTime)
                        nanoTime += 16_000_000L
                    }
                    assertEquals(beforeScrollDate, vm.uiState.value.selectedDate)

                    // Strong horizontal swipe + momentum tail must shift exactly 1 week (+7 days)
                    val momentumDeltas = listOf(0.55f, 0.85f, 1.3f, 1.1f, 0.9f, 0.7f, 0.5f, 0.35f, 0.25f, 0.15f, 0.1f, 0.05f)
                    for (dx in momentumDeltas) {
                        scene.sendPointerEvent(
                            eventType = PointerEventType.Scroll,
                            position = scrollCenter,
                            scrollDelta = Offset(dx, 0f),
                            timeMillis = nanoTime / 1_000_000L,
                        )
                        scene.render(nanoTime)
                        nanoTime += 16_000_000L
                    }
                    repeat(16) { scene.render(nanoTime); nanoTime += 16_000_000L } // let the page turn finish
                    delay(300) // the quiet timer is wall-clock based
                    repeat(25) {
                        scene.render(nanoTime)
                        nanoTime += 25_000_000L
                    }
                    assertEquals(beforeScrollDate.plus(7, DateTimeUnit.DAY), vm.uiState.value.selectedDate)

                    // After the quiet pause (>230 ms above), a second swipe advances 1 more week (+14 days)
                    repeat(4) {
                        scene.sendPointerEvent(
                            eventType = PointerEventType.Scroll,
                            position = scrollCenter,
                            scrollDelta = Offset(0.55f, 0f),
                            timeMillis = nanoTime / 1_000_000L,
                        )
                        scene.render(nanoTime)
                        nanoTime += 16_000_000L
                    }
                    repeat(16) { scene.render(nanoTime); nanoTime += 16_000_000L } // let the page turn finish
                    delay(300) // the quiet timer is wall-clock based
                    repeat(25) {
                        scene.render(nanoTime)
                        nanoTime += 25_000_000L
                    }
                    assertEquals(beforeScrollDate.plus(14, DateTimeUnit.DAY), vm.uiState.value.selectedDate)
                    vm.selectDate(today)
                    repeat(20) {
                        scene.render(nanoTime)
                        nanoTime += 25_000_000L
                    }

                    // Wide Day view
                    vm.selectScheduleMode(ScheduleViewMode.DAY)
                    vm.selectDate(today)
                    capture("wide_plan_obsidian_day.png")

                    // Wide Light theme
                    vm.selectScheduleMode(ScheduleViewMode.WEEK)
                    vm.setThemePreset(ThemePreset.LIGHT)
                    capture("wide_plan_light_week.png")

                    // Non-own plan eyebrow + "Teraz" line check
                    vm.setThemePreset(ThemePreset.OBSIDIAN)
                    vm.selectActivePlan("lecturer:108")
                    vm.selectDate(realToday)
                    withTimeout(2_000L) {
                        vm.uiState.first { it.activePlan?.id == "lecturer:108" }
                    }
                    capture("wide_plan_other_plan.png")

                    // Frosted overlays on desktop over the wide Plan (Obsidian, own plan)
                    vm.selectActivePlan("me")
                    vm.selectDate(today)
                    withTimeout(2_000L) {
                        vm.uiState.first { it.activePlan?.id == "me" }
                    }
                    // 1) CommandPaletteDialog (in-scene frosted overlay)
                    vm.openCommandPalette()
                    capture("wide_plan_frosted_palette.png", frames = 6)
                    vm.closeCommandPalette()

                    // 2) GlassDialog (AddPlanDialog)
                    vm.openAddPlanDialog()
                    capture("wide_plan_frosted_dialog.png", frames = 6)
                    vm.dismissAddPlanDialog()
                    repeat(3) { scene.render(nanoTime); nanoTime += 300_000_000L }

                    // 3) Right-click context menu (DropdownMenu / Popup) over Wednesday 10:15 block
                    val ctxPos = Offset(760f * density, 380f * density)
                    scene.sendPointerEvent(PointerEventType.Move, ctxPos)
                    scene.render(nanoTime); nanoTime += 16_000_000L
                    scene.sendPointerEvent(
                        eventType = PointerEventType.Press,
                        position = ctxPos,
                        buttons = PointerButtons(isSecondaryPressed = true),
                    )
                    scene.sendPointerEvent(
                        eventType = PointerEventType.Release,
                        position = ctxPos,
                        buttons = PointerButtons(isSecondaryPressed = false),
                    )
                    capture("wide_plan_frosted_context_menu.png", frames = 6)

                    // Dismiss context menu by clicking empty area, then open PlanPickerPopup
                    val dismissPos = Offset(400f * density, 700f * density)
                    scene.sendPointerEvent(PointerEventType.Press, dismissPos)
                    scene.sendPointerEvent(PointerEventType.Release, dismissPos)
                    repeat(4) { scene.render(nanoTime); nanoTime += 300_000_000L }
                    val planBtnPos = Offset(268f * density, 88f * density)
                    scene.sendPointerEvent(PointerEventType.Move, planBtnPos)
                    scene.sendPointerEvent(PointerEventType.Press, planBtnPos)
                    scene.sendPointerEvent(PointerEventType.Release, planBtnPos)
                    capture("wide_plan_frosted_plan_menu.png", frames = 6)

                    // Dismiss plan menu, then open WeekPickerPopup
                    scene.sendPointerEvent(PointerEventType.Press, dismissPos)
                    scene.sendPointerEvent(PointerEventType.Release, dismissPos)
                    repeat(4) { scene.render(nanoTime); nanoTime += 300_000_000L }
                    val calBtnPos = Offset(996f * density, 82f * density)
                    scene.sendPointerEvent(PointerEventType.Move, calBtnPos)
                    scene.sendPointerEvent(PointerEventType.Press, calBtnPos)
                    scene.sendPointerEvent(PointerEventType.Release, calBtnPos)
                    capture("wide_plan_frosted_week_picker.png", frames = 6)

                    // Dismiss calendar, then show FloatingStatusBanner
                    scene.sendPointerEvent(PointerEventType.Press, dismissPos)
                    scene.sendPointerEvent(PointerEventType.Release, dismissPos)
                    repeat(4) { scene.render(nanoTime); nanoTime += 300_000_000L }
                    vm.exportActivePlanToIcs()
                    withTimeout(2_000L) {
                        vm.uiState.first { it.banner != null }
                    }
                    capture("wide_plan_frosted_banner.png", frames = 6)
                    vm.dismissBanner()

                    // Light theme frosted menu check
                    vm.setThemePreset(ThemePreset.LIGHT)
                    repeat(4) { scene.render(nanoTime); nanoTime += 300_000_000L }
                    scene.sendPointerEvent(PointerEventType.Move, planBtnPos)
                    scene.sendPointerEvent(PointerEventType.Press, planBtnPos)
                    scene.sendPointerEvent(PointerEventType.Release, planBtnPos)
                    capture("wide_plan_light_frosted_menu.png", frames = 6)
                } finally {
                    scene.close()
                }
            } finally {
                vm.close()
                vmScope.cancel()
            }
        } finally {
            DateTimeFormatters.fixedNowMsForTests = null
            pl.polslhub.ui.screens.touchpadClockMsSource = { System.nanoTime() / 1_000_000L }
            container.close()
        }
    }

    @Test
    fun wideWeekTouchpadSwipeAndSpringBackHaveNoDiscontinuity() = runBlocking {
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } }

        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val secretStore = WidePlanQaSecretStore().apply {
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-sample-token-placeholder")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "qa-sample-secret-placeholder")
        }
        val bridge = WidePlanQaPlatformBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secretStore,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = WidePlanQaOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )

        val today = LocalDate(2026, 12, 1) // Tuesday of ISO week 49
        val mon49 = DateTimeFormatters.weekMonday(today) // 2026-11-30
        val mon48 = mon49.plus(-7, DateTimeUnit.DAY)
        val mon50 = mon49.plus(7, DateTimeUnit.DAY)
        val mon51 = mon49.plus(14, DateTimeUnit.DAY)
        fun atTimeMs(date: LocalDate, hour: Int, minute: Int): Long =
            date.atTime(hour, minute, 0).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()
        val fixedNowMs = System.getenv("POLSLHUB_QA_NOW")?.split(":")?.let { (h, m) -> atTimeMs(today, h.toInt(), m.toInt()) }
            ?: atTimeMs(today, 12, 12)
        DateTimeFormatters.fixedNowMsForTests = fixedNowMs

        try {
            val db = container.database
            db.planQueries.upsertPlan(
                id = "me",
                name = "Mój plan",
                kind = PlanKind.ME.dbValue,
                source = "me",
                is_active = 1L,
                last_synced_at = fixedNowMs - 10L * 60_000L,
            )

            val weeklyFixtures = listOf(
                Triple("w48_a", mon48, "Analiza Matematyczna W48"),
                Triple("w49_a", mon49, "Systemy Operacyjne W49"),
                Triple("w49_b", mon49.plus(2, DateTimeUnit.DAY), "Bazy Danych W49"),
                Triple("w50_a", mon50, "Fizyka Kwantowa W50"),
                Triple("w50_b", mon50.plus(1, DateTimeUnit.DAY), "Algorytmy W50"),
                Triple("w51_a", mon51, "Grafika Komputerowa W51"),
            )
            weeklyFixtures.forEachIndexed { idx, (id, date, title) ->
                val startMs = atTimeMs(date, 8, 30)
                db.planQueries.upsertLesson(
                    id = id,
                    plan_id = "me",
                    course_id = "INF-${200 + idx}",
                    course_name = title,
                    class_type = "Wykład",
                    group_no = 1L,
                    start_epoch_ms = startMs,
                    end_epoch_ms = startMs + 90L * 60_000L,
                    room = "10$idx",
                    building = "Wydział AEiI",
                    lecturers = "dr hab. inż. Marek Nowak",
                    unit_id = "u_$id",
                    fetched_at = fixedNowMs,
                )
            }

            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = PolslHubViewModel(
                container = container,
                clockMillis = { fixedNowMs },
                externalScope = vmScope,
            )
            try {
                withTimeout(5_000L) {
                    vm.uiState.first { it.activePlanLessons.size == weeklyFixtures.size && it.isUsosLoggedIn }
                }

                val density = 1.5f
                val widthDp = 1220
                val heightDp = 820
                val sceneWidthPx = widthDp * density
                val scene = ImageComposeScene(
                    width = sceneWidthPx.toInt(),
                    height = (heightDp * density).toInt(),
                    density = Density(density),
                    coroutineContext = Dispatchers.Unconfined,
                    content = { App(container = container, viewModelOverride = vm) },
                )
                var nanoTime = 0L
                pl.polslhub.ui.screens.touchpadClockMsSource = { nanoTime / 1_000_000L + 1_000L }

                fun allSemantics(): List<SemanticsNode> {
                    val composeScene = ImageComposeScene::class.java.getDeclaredField("scene")
                        .apply { isAccessible = true }
                        .get(scene)
                    val mainOwner = composeScene.javaClass.getDeclaredField("mainOwner")
                        .apply { isAccessible = true }
                        .get(composeScene)
                    val owner = mainOwner.javaClass.getMethod("getSemanticsOwner")
                        .invoke(mainOwner) as SemanticsOwner
                    return owner.getAllSemanticsNodes(mergingEnabled = false)
                }

                fun SemanticsNode.joinedText(): String? =
                    config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }

                fun findTextNode(predicate: (String) -> Boolean): SemanticsNode? =
                    allSemantics().firstOrNull { node ->
                        val t = node.joinedText() ?: return@firstOrNull false
                        predicate(t)
                    }

                fun findVisibleTextNodes(viewportLeftPx: Float, predicate: (String) -> Boolean): List<SemanticsNode> =
                    allSemantics().filter { node ->
                        val t = node.joinedText() ?: return@filter false
                        if (!predicate(t)) return@filter false
                        val b = node.boundsInRoot
                        b.width > 0f && b.right > viewportLeftPx + 2f && b.left < sceneWidthPx - 2f
                    }

                fun countChanges(values: List<String>): Int =
                    values.zipWithNext().count { (a, b) -> a != b }

                try {
                    vm.setThemePreset(ThemePreset.OBSIDIAN)
                    vm.selectDestination(AppDestination.TIMETABLE)
                    vm.selectScheduleMode(ScheduleViewMode.WEEK)
                    vm.selectDate(today)
                    vm.inspectLesson(null)
                    repeat(6) {
                        scene.render(nanoTime)
                        nanoTime += 50_000_000L
                    }

                    val initialW49Node = findTextNode { it == "Systemy Operacyjne W49" }
                        ?: error("Expected W49 lesson node at rest")
                    val initialHeaderNode = findTextNode { it.startsWith("TYDZIEŃ ") }
                        ?: error("Expected header eyebrow node")
                    val viewportLeftPx = initialHeaderNode.boundsInRoot.left
                    val restX = initialW49Node.boundsInRoot.left
                    val restY = initialW49Node.boundsInRoot.top
                    val scrollCenter = Offset(700f * density, 400f * density)

                    // 1) Forward swipe (Week 49 -> Week 50) with rubber-band + commit + momentum tail + settle.
                    val swipeDeltas = listOf(0.25f, 0.25f, 0.55f, 0.70f, 0.50f, 0.35f, 0.20f, 0.10f, 0.05f)
                    val headers = mutableListOf<String>()
                    val w49Positions = mutableListOf<Float>()
                    val w50Positions = mutableListOf<Pair<Float, Float>>()
                    var capturedMid = false

                    fun sampleFrame() {
                        val header = findTextNode { it.startsWith("TYDZIEŃ ") }?.joinedText()
                            ?: error("Missing header eyebrow during swipe")
                        headers += header

                        val thirdWeekNodes = findVisibleTextNodes(viewportLeftPx) {
                            it.contains("W48") || it.contains("W51")
                        }
                        assertTrue(
                            thirdWeekNodes.isEmpty(),
                            "Third week content leaked into viewport: ${thirdWeekNodes.mapNotNull { it.joinedText() }}",
                        )

                        findVisibleTextNodes(viewportLeftPx) { it == "Systemy Operacyjne W49" }
                            .firstOrNull()
                            ?.let { w49Positions += it.boundsInRoot.left }

                        findVisibleTextNodes(viewportLeftPx) { it == "Fizyka Kwantowa W50" }
                            .firstOrNull()
                            ?.let { w50Positions += it.boundsInRoot.left to it.boundsInRoot.top }
                    }

                    for (dx in swipeDeltas) {
                        scene.sendPointerEvent(
                            eventType = PointerEventType.Scroll,
                            position = scrollCenter,
                            scrollDelta = Offset(dx, 0f),
                            timeMillis = nanoTime / 1_000_000L,
                        )
                        val img = scene.render(nanoTime)
                        nanoTime += 16_000_000L
                        sampleFrame()
                        if (!capturedMid && w50Positions.isNotEmpty()) {
                            capturedMid = true
                            if (outputDir != null) {
                                File(outputDir, "wide_plan_swipe_mid.png")
                                    .writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
                            }
                        }
                    }

                    repeat(16) { scene.render(nanoTime); nanoTime += 16_000_000L } // let the page turn finish
                    delay(300) // the quiet timer is wall-clock based
                    repeat(45) {
                        val img = scene.render(nanoTime)
                        nanoTime += 16_000_000L
                        sampleFrame()
                        if (it == 44 && outputDir != null) {
                            File(outputDir, "wide_plan_swipe_settled.png")
                                .writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
                        }
                    }

                    assertEquals(today.plus(7, DateTimeUnit.DAY), vm.uiState.value.selectedDate)
                    assertTrue(
                        countChanges(headers) <= 1,
                        "Header changed more than once during swipe: $headers",
                    )
                    assertTrue(headers.last().startsWith("TYDZIEŃ 50"), "Expected final header TYDZIEŃ 50, got ${headers.last()}")

                    // Page offset must be monotonically non-increasing (moving left) with no backward snap.
                    assertTrue(w49Positions.size >= 2, "Expected W49 visible across rubber-band/commit frames")
                    for (i in 1 until w49Positions.size) {
                        assertTrue(
                            w49Positions[i] <= w49Positions[i - 1] + 0.5f,
                            "W49 jumped backward at frame $i: ${w49Positions[i - 1]} -> ${w49Positions[i]}",
                        )
                    }
                    assertTrue(w50Positions.size >= 3, "Expected W50 visible across commit/settle frames")
                    for (i in 1 until w50Positions.size) {
                        assertTrue(
                            w50Positions[i].first <= w50Positions[i - 1].first + 0.5f,
                            "W50 jumped backward at frame $i: ${w50Positions[i - 1].first} -> ${w50Positions[i].first}",
                        )
                    }
                    val settledW50 = w50Positions.last()
                    assertTrue(
                        abs(settledW50.first - restX) < 1.5f,
                        "Settled W50 X (${settledW50.first}) should match initial W49 X ($restX)",
                    )
                    assertTrue(
                        abs(settledW50.second - restY) < 1.5f,
                        "Settled W50 Y (${settledW50.second}) should preserve vertical scroll ($restY)",
                    )
                    // Once settled, later frames (including post-debounce date sync) must not shift X or Y.
                    val settledTail = w50Positions.takeLast(10)
                    for ((x, y) in settledTail) {
                        assertTrue(abs(x - settledW50.first) < 0.5f, "Post-settle X shifted: $x vs ${settledW50.first}")
                        assertTrue(abs(y - settledW50.second) < 0.5f, "Post-settle Y shifted: $y vs ${settledW50.second}")
                    }

                    // 2) Tiny swipe under threshold -> rubber-band + continuous spring-back, header unchanged.
                    val rbHeaders = mutableListOf<String>()
                    val rbW50X = mutableListOf<Float>()
                    val tinyDeltas = listOf(0.20f, 0.15f)
                    for (dx in tinyDeltas) {
                        scene.sendPointerEvent(
                            eventType = PointerEventType.Scroll,
                            position = scrollCenter,
                            scrollDelta = Offset(dx, 0f),
                            timeMillis = nanoTime / 1_000_000L,
                        )
                        scene.render(nanoTime)
                        nanoTime += 16_000_000L
                        rbHeaders += findTextNode { it.startsWith("TYDZIEŃ ") }?.joinedText().orEmpty()
                        findVisibleTextNodes(viewportLeftPx) { it == "Fizyka Kwantowa W50" }
                            .firstOrNull()
                            ?.let { rbW50X += it.boundsInRoot.left }
                    }
                    assertTrue(rbW50X.last() < settledW50.first - 2f, "Expected rubber-band displacement left")

                    repeat(16) { scene.render(nanoTime); nanoTime += 16_000_000L } // let the page turn finish
                    delay(300) // the quiet timer is wall-clock based
                    repeat(40) {
                        scene.render(nanoTime)
                        nanoTime += 16_000_000L
                        rbHeaders += findTextNode { it.startsWith("TYDZIEŃ ") }?.joinedText().orEmpty()
                        findVisibleTextNodes(viewportLeftPx) { it == "Fizyka Kwantowa W50" }
                            .firstOrNull()
                            ?.let { rbW50X += it.boundsInRoot.left }
                    }
                    assertEquals(0, countChanges(rbHeaders), "Header must not change on rubber-band spring-back: $rbHeaders")
                    val minXIndex = rbW50X.indices.minByOrNull { rbW50X[it] } ?: 0
                    for (i in minXIndex + 1 until rbW50X.size) {
                        assertTrue(
                            rbW50X[i] >= rbW50X[i - 1] - 0.5f,
                            "Spring-back reversed at frame $i: ${rbW50X[i - 1]} -> ${rbW50X[i]}",
                        )
                    }
                    assertTrue(
                        abs(rbW50X.last() - settledW50.first) < 1.0f,
                        "Spring-back did not return cleanly to rest X: ${rbW50X.last()} vs ${settledW50.first}",
                    )
                    assertEquals(today.plus(7, DateTimeUnit.DAY), vm.uiState.value.selectedDate)

                    // 3) Saturday selectedDate swipe (W49 Sat -> W50 Sat): column widths/positions must not jump at settle.
                    val sat49 = mon49.plus(5, DateTimeUnit.DAY)
                    vm.selectDate(sat49)
                    repeat(25) {
                        scene.render(nanoTime)
                        nanoTime += 16_000_000L
                    }
                    val viewportRightPx = sceneWidthPx - 24f * density
                    val satHeaders = mutableListOf<String>()
                    val satW50Positions = mutableListOf<Float>()
                    val satW50UnclippedWidths = mutableListOf<Float>()
                    val satW50Day12Presence = mutableListOf<Boolean>()
                    fun recordSatFrame() {
                        satHeaders += findTextNode { it.startsWith("TYDZIEŃ ") }?.joinedText().orEmpty()
                        findVisibleTextNodes(viewportLeftPx) { it == "Fizyka Kwantowa W50" }
                            .firstOrNull()
                            ?.let { node ->
                                satW50Positions += node.boundsInRoot.left
                                if (node.boundsInRoot.left > viewportLeftPx + 20f &&
                                    node.boundsInRoot.right < viewportRightPx - 10f
                                ) {
                                    satW50UnclippedWidths += node.boundsInRoot.width
                                }
                                satW50Day12Presence += findVisibleTextNodes(viewportLeftPx) { it == "12" }.isNotEmpty()
                            }
                    }
                    for (dx in swipeDeltas) {
                        scene.sendPointerEvent(
                            eventType = PointerEventType.Scroll,
                            position = scrollCenter,
                            scrollDelta = Offset(dx, 0f),
                            timeMillis = nanoTime / 1_000_000L,
                        )
                        scene.render(nanoTime)
                        nanoTime += 16_000_000L
                        recordSatFrame()
                    }
                    repeat(16) { scene.render(nanoTime); nanoTime += 16_000_000L } // let the page turn finish
                    delay(300) // the quiet timer is wall-clock based
                    repeat(45) {
                        scene.render(nanoTime)
                        nanoTime += 16_000_000L
                        recordSatFrame()
                    }
                    assertEquals(sat49.plus(7, DateTimeUnit.DAY), vm.uiState.value.selectedDate)
                    assertTrue(countChanges(satHeaders) <= 1, "Saturday swipe header changed >1 time: $satHeaders")
                    assertTrue(satW50UnclippedWidths.size >= 10, "Expected >=10 unclipped W50 frames")
                    val settledSatX = satW50Positions.last()
                    val settledSatW = satW50UnclippedWidths.last()
                    for (w in satW50UnclippedWidths) {
                        assertTrue(
                            abs(w - settledSatW) < 0.5f,
                            "Column/block width jumped during/after Saturday swipe: $w vs $settledSatW",
                        )
                    }
                    assertTrue(satW50Day12Presence.last(), "Expected Saturday day 12 visible in W50")
                    for (x in satW50Positions.takeLast(10)) {
                        assertTrue(abs(x - settledSatX) < 0.5f, "Saturday post-settle X jumped: $x vs $settledSatX")
                    }

                    // 4) Arrow/keyboard period shift back (Week 50 -> Week 49): single smooth slide, header changes once.
                    vm.shiftDate(-7)
                    val arrowHeaders = mutableListOf<String>()
                    val arrowW49X = mutableListOf<Float>()
                    repeat(25) {
                        scene.render(nanoTime)
                        nanoTime += 16_000_000L
                        arrowHeaders += findTextNode { it.startsWith("TYDZIEŃ ") }?.joinedText().orEmpty()
                        val thirdWeekNodes = findVisibleTextNodes(viewportLeftPx) {
                            it.contains("W48") || it.contains("W51")
                        }
                        assertTrue(thirdWeekNodes.isEmpty(), "Third week appeared on arrow shift: $thirdWeekNodes")
                        findVisibleTextNodes(viewportLeftPx) { it == "Systemy Operacyjne W49" }
                            .firstOrNull()
                            ?.let { arrowW49X += it.boundsInRoot.left }
                    }
                    assertTrue(countChanges(arrowHeaders) <= 1, "Arrow shift header changed >1 time: $arrowHeaders")
                    assertTrue(arrowW49X.size >= 3)
                    for (i in 1 until arrowW49X.size) {
                        assertTrue(
                            arrowW49X[i] >= arrowW49X[i - 1] - 0.5f,
                            "Arrow shift reversed at frame $i: ${arrowW49X[i - 1]} -> ${arrowW49X[i]}",
                        )
                    }
                    // 5) Stationary cursor: one Move to place the pointer, then ONLY Scroll events at the same
                    // position. Each swipe (separated by a quiet gap) must move exactly one week.
                    scene.sendPointerEvent(
                        eventType = PointerEventType.Move,
                        position = scrollCenter,
                        timeMillis = nanoTime / 1_000_000L,
                    )
                    repeat(10) { scene.render(nanoTime); nanoTime += 16_000_000L }
                    val stationaryStart = vm.uiState.value.selectedDate
                    for (swipe in 1..3) {
                        // Strong flick followed by a long momentum tail of tiny deltas (~700 ms).
                        val tail = listOf(0.55f, 0.85f, 1.3f, 1.1f, 0.9f) + List(40) { 0.04f }
                        for (dx in tail) {
                            scene.sendPointerEvent(
                                eventType = PointerEventType.Scroll,
                                position = scrollCenter,
                                scrollDelta = Offset(dx, 0f),
                                timeMillis = nanoTime / 1_000_000L,
                            )
                            scene.render(nanoTime)
                            nanoTime += 16_000_000L
                        }
                        // Quiet gap with no pointer events at all. An idle window produces no frames:
                        // render only the page-turn animation (about 220 ms), then let wall-clock time pass.
                        repeat(14) { scene.render(nanoTime); nanoTime += 16_000_000L }
                        // Real time passes (the quiet timer is wall-clock based), still no pointer events.
                        delay(450)
                        repeat(4) { scene.render(nanoTime); nanoTime += 16_000_000L }
                        assertEquals(
                            stationaryStart.plus(7 * swipe, DateTimeUnit.DAY),
                            vm.uiState.value.selectedDate,
                            "Stationary-cursor swipe #$swipe must move exactly one week",
                        )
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
            pl.polslhub.ui.screens.touchpadClockMsSource = { System.nanoTime() / 1_000_000L }
            container.close()
        }
    }
}
