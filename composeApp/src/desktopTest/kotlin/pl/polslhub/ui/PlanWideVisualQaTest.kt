package pl.polslhub.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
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
        val fixedNowMs = atTimeMs(today, 12, 12)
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

                val density = 1.5f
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
            container.close()
        }
    }
}
