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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import pl.polslhub.model.Lesson
import pl.polslhub.model.PlanKind
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.OAuthCallbackResult
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SecretStore
import pl.polslhub.ui.screens.bindPolishShortWords
import pl.polslhub.ui.screens.compactWeekRoom
import pl.polslhub.ui.screens.computePhoneWeekColumnWidths
import pl.polslhub.ui.screens.computePhoneWeekHourHeight
import pl.polslhub.ui.screens.computePhoneWeekHourRange
import pl.polslhub.ui.screens.courseAbbreviationCandidates
import pl.polslhub.ui.screens.courseAcronym
import pl.polslhub.ui.screens.hasMidWordBreak
import pl.polslhub.ui.screens.hasOrphanStopWordLine
import pl.polslhub.ui.screens.selectWeekBlockTitle
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.usos.UsosOAuthClient
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class WeekFitSecretStore : SecretStore {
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

private class WeekFitPlatformBridge : PlatformBridge, FileSaver {
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) = Unit
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class WeekFitOAuthCallbackProvider : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

private data class SampleLesson(
    val dayOffset: Int,
    val startHour: Int,
    val startMin: Int,
    val endHour: Int,
    val endMin: Int,
    val name: String,
    val type: String,
    val room: String,
    val building: String = "Wydział AEiI",
)

class PhoneWeekFitTest {

    private fun ms(date: LocalDate, hour: Int, minute: Int): Long =
        date.atTime(hour, minute, 0).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()

    private fun lesson(date: LocalDate, sh: Int, sm: Int, eh: Int, em: Int, name: String = "Test"): Lesson = Lesson(
        id = "$date-$sh:$sm-$name",
        planId = "me",
        courseId = null,
        courseName = name,
        classType = "Wykład",
        startEpochMs = ms(date, sh, sm),
        endEpochMs = ms(date, eh, em),
        fetchedAtEpochMs = 0L,
    )

    @Test
    fun hourRangeClampsAndAdaptsDynamically() {
        val mon = LocalDate(2026, 12, 14)

        // Empty week -> sensible 08:00–16:00 default
        assertEquals(8 to 16, computePhoneWeekHourRange(emptyList()))

        // Dense 08:00–21:30 -> floors 08, ceils 22
        val dense = listOf(
            lesson(mon, 8, 0, 9, 30),
            lesson(mon, 19, 30, 21, 30),
        )
        assertEquals(8 to 22, computePhoneWeekHourRange(dense))

        // Light week 10:00–13:30 -> clamps to minimum 8h window (08:00–16:00)
        val light = listOf(lesson(mon, 10, 0, 13, 30))
        assertEquals(8 to 16, computePhoneWeekHourRange(light))

        // Early morning 07:15–09:00 -> starts at 07:00, spans 8h to 15:00
        val early = listOf(lesson(mon, 7, 15, 9, 0))
        assertEquals(7 to 15, computePhoneWeekHourRange(early))

        // Evening only 17:00–20:30 -> spans 8h ending at 21:00
        val evening = listOf(lesson(mon, 17, 0, 20, 30))
        assertEquals(13 to 21, computePhoneWeekHourRange(evening))

        // Exact end hour 10:00–20:00 -> ceils to 20, not 21
        val exact = listOf(lesson(mon, 10, 0, 20, 0))
        assertEquals(10 to 20, computePhoneWeekHourRange(exact))
    }

    @Test
    fun hourHeightFitsWithoutScrollOnPhoneAndFallsBackOnTinyScreen() {
        // 390x844 phone has ~560dp grid height; 14h -> 40dp/h >= 30dp -> no vertical scroll.
        val dense = computePhoneWeekHourHeight(availableHeight = 560.dp, totalHours = 14)
        assertFalse(dense.needsVerticalScroll)
        assertEquals(40.dp, dense.hourHeight)

        // Light 8h week gets taller rows (70dp/h).
        val light = computePhoneWeekHourHeight(availableHeight = 560.dp, totalHours = 8)
        assertFalse(light.needsVerticalScroll)
        assertEquals(70.dp, light.hourHeight)

        // Tiny screen (300dp grid height, 14h -> 21.4dp/h < 30dp) falls back to scroll.
        val tiny = computePhoneWeekHourHeight(availableHeight = 300.dp, totalHours = 14)
        assertTrue(tiny.needsVerticalScroll)
        assertEquals(30.dp, tiny.hourHeight)
    }

    @Test
    fun weekendColumnsCompressWhenEmptyAndExpandWhenBusy() {
        val emptyWeekend = computePhoneWeekColumnWidths(
            availableWidth = 332.dp,
            isCompactWeekend = listOf(false, false, false, false, false, true, true),
        )
        assertEquals(7, emptyWeekend.size)
        assertEquals(20.dp, emptyWeekend[5])
        assertEquals(20.dp, emptyWeekend[6])
        assertTrue(emptyWeekend[0] > 58.dp)

        val satBusy = computePhoneWeekColumnWidths(
            availableWidth = 332.dp,
            isCompactWeekend = listOf(false, false, false, false, false, false, true),
        )
        assertEquals(satBusy[0], satBusy[5])
        assertEquals(20.dp, satBusy[6])
        assertTrue(satBusy[5] > 51.dp)
    }

    @Test
    fun courseAbbreviationsAndRoomsAreReadable() {
        val kucCandidates = courseAbbreviationCandidates("Konstrukcja układów cyfrowych")
        assertTrue(kucCandidates.contains("Konstr. ukł. cyfr."), "Expected Konstr. ukł. cyfr. in $kucCandidates")
        assertEquals("KUC", courseAcronym("Konstrukcja układów cyfrowych"))

        assertEquals("ASD", courseAcronym("Algorytmy i struktury danych"))
        assertEquals("MS", courseAcronym("Metody statystyczne"))
        assertEquals("JA C1", courseAcronym("Język angielski (C1)"))
        assertEquals("Fiz.", courseAcronym("Fizyka"))
        assertEquals("WF", courseAcronym("Wychowanie fizyczne"))
        assertEquals("AL", courseAcronym("Algorytmy - laboratorium"))
        assertEquals("Elektronika i\u00A0miernictwo", bindPolishShortWords("Elektronika i miernictwo"))
        assertEquals("W\u00A0sieci i\u00A0w\u00A0chmurze", bindPolishShortWords("W sieci i w chmurze"))
        assertEquals("Fizyka I (lab)", bindPolishShortWords("Fizyka I (lab)"))

        val punctCandidates = courseAbbreviationCandidates("Bazy danych, cz. I")
        assertTrue(punctCandidates.any { it == "Bazy dan. cz. I" }, "Expected punctuation-clean abbr in $punctCandidates")

        assertEquals("1083", compactWeekRoom("1083 (175)", "Wydział AEiI"))
        assertEquals("4001 OLIMP", compactWeekRoom("Sala 4001 (OLIMP)", "Wydział AEiI"))
        assertEquals("0040 - s.lab. 035", compactWeekRoom("0040 - s.lab. 035", "Wydział AEiI"))
        assertEquals("208, 209", compactWeekRoom("208, 209", "Wydział AEiI"))
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun shortPolishConjunctionsNeverStandAloneOnLine() = runComposeUiTest {
        val results = mutableListOf<String>()
        setContent {
            val measurer = rememberTextMeasurer()
            val baseStyle = TextStyle(fontWeight = FontWeight.SemiBold)
            for (widthPx in listOf(76, 92, 108, 124, 150)) {
                for (title in listOf(
                    "Elektronika i miernictwo",
                    "Algorytmy i struktury danych",
                    "Wstęp do informatyki",
                    "Matematyka dyskretna i logika matematyczna",
                )) {
                    val fitted = selectWeekBlockTitle(
                        courseName = title,
                        textMeasurer = measurer,
                        baseStyle = baseStyle,
                        maxWidthPx = widthPx,
                        maxHeightPx = 110,
                    )
                    val layout = measurer.measure(
                        text = fitted.text,
                        style = baseStyle.copy(
                            fontSize = fitted.fontSizeSp.sp,
                            lineHeight = fitted.lineHeightSp.sp,
                            letterSpacing = fitted.letterSpacingSp.sp,
                        ),
                        maxLines = fitted.maxLines,
                        constraints = Constraints(maxWidth = widthPx, maxHeight = 110),
                    )
                    assertFalse(
                        hasOrphanStopWordLine(layout, fitted.text),
                        "Orphan stop-word line for '$title' at width=$widthPx -> '${fitted.text}'",
                    )
                    assertFalse(
                        hasMidWordBreak(layout, fitted.text),
                        "Mid-word break for '$title' at width=$widthPx -> '${fitted.text}'",
                    )
                    results.add(fitted.text)
                }
            }
        }
        waitForIdle()
        assertTrue(results.isNotEmpty())
    }

    private fun denseRealisticWeek(includeSaturday: Boolean): List<SampleLesson> = buildList {
        // Monday
        add(SampleLesson(0, 8, 0, 10, 0, "Fizyka", "Laboratorium", "1083 (175)"))
        add(SampleLesson(0, 13, 15, 15, 0, "Konstrukcja układów cyfrowych", "Wykład", "4001 (OLIMP)"))
        add(SampleLesson(0, 15, 15, 16, 45, "Sieci komputerowe", "Wykład", "4001 (OLIMP)"))
        add(SampleLesson(0, 17, 0, 18, 30, "Konstrukcja układów cyfrowych", "Wykład", "4001 (OLIMP)"))
        // Tuesday
        add(SampleLesson(1, 11, 30, 13, 15, "Programowanie komputerowe", "Wykład", "4001 (OLIMP)"))
        // Wednesday
        add(SampleLesson(2, 8, 0, 11, 15, "Metody statystyczne", "Wykład", "4001 (OLIMP)"))
        add(SampleLesson(2, 11, 30, 13, 0, "Programowanie komputerowe", "Laboratorium", "212 komp"))
        add(SampleLesson(2, 16, 15, 17, 45, "Elektronika i miernictwo", "Laboratorium", "0040 - s.lab. 035"))
        add(SampleLesson(2, 19, 30, 21, 30, "Elektronika i miernictwo", "Laboratorium", "1061 (167)"))
        // Thursday
        add(SampleLesson(3, 8, 0, 9, 45, "Algorytmy i struktury danych", "Projekt", "208, 209"))
        add(SampleLesson(3, 13, 15, 15, 0, "Teoria układów cyfrowych", "Laboratorium", "0040 - s.lab. 035"))
        // Friday (with overlaps!)
        add(SampleLesson(4, 8, 15, 9, 45, "Język angielski (C1)", "Ćwiczenia", "3023 (324)", "SJO"))
        add(SampleLesson(4, 10, 0, 11, 30, "Wychowanie fizyczne", "Ćwiczenia", "0027", "OS"))
        add(SampleLesson(4, 10, 15, 11, 45, "Matematyka dyskretna i logika matematyczna", "Wykład", "4001 (OLIMP)"))
        add(SampleLesson(4, 12, 0, 14, 15, "Matematyka dyskretna i logika matematyczna", "Laboratorium", "216, 216A"))
        // Optional Saturday class
        if (includeSaturday) {
            add(SampleLesson(5, 9, 30, 12, 30, "Programowanie aplikacji mobilnych", "Laboratorium", "321"))
        }
    }

    private fun lightWeek(): List<SampleLesson> = listOf(
        SampleLesson(0, 10, 0, 11, 30, "Bazy danych", "Laboratorium", "412"),
        SampleLesson(1, 10, 15, 11, 45, "Sieci komputerowe", "Wykład", "204"),
        SampleLesson(2, 11, 0, 13, 0, "Inżynieria oprogramowania", "Projekt", "318"),
        SampleLesson(3, 10, 0, 11, 30, "Sztuczna inteligencja", "Wykład", "102"),
        SampleLesson(4, 12, 0, 13, 30, "Język angielski (C1)", "Ćwiczenia", "12", "SJO"),
    )

    private fun renderPhoneWeek(
        filePrefix: String,
        lessons: List<SampleLesson>,
        presets: List<ThemePreset> = listOf(ThemePreset.OBSIDIAN, ThemePreset.LIGHT),
        widthDp: Int = 390,
        heightDp: Int = 844,
    ) = runBlocking {
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } }

        val wednesday = LocalDate(2026, 12, 16)
        val monday = LocalDate(2026, 12, 14)
        val pinnedNowMs = ms(wednesday, 14, 39)
        DateTimeFormatters.fixedNowMsForTests = pinnedNowMs

        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val secretStore = WeekFitSecretStore().apply {
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-sample-token-placeholder")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "qa-sample-secret-placeholder")
        }
        val bridge = WeekFitPlatformBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secretStore,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = WeekFitOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )

        try {
            val db = container.database
            db.planQueries.upsertPlan(
                id = "me",
                name = "Mój plan",
                kind = PlanKind.ME.dbValue,
                source = "me",
                is_active = 1L,
                last_synced_at = pinnedNowMs - 10L * 60_000L,
            )
            lessons.forEachIndexed { idx, s ->
                val date = monday.plus(s.dayOffset, DateTimeUnit.DAY)
                db.planQueries.upsertLesson(
                    id = "${filePrefix}_$idx",
                    plan_id = "me",
                    course_id = "INF-${100 + idx}",
                    course_name = s.name,
                    class_type = s.type,
                    group_no = 1L,
                    start_epoch_ms = ms(date, s.startHour, s.startMin),
                    end_epoch_ms = ms(date, s.endHour, s.endMin),
                    room = s.room,
                    building = s.building,
                    lecturers = "dr inż. Jan Kowalski",
                    unit_id = "u_${filePrefix}_$idx",
                    fetched_at = pinnedNowMs,
                )
            }

            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = PolslHubViewModel(container = container, clockMillis = { pinnedNowMs }, externalScope = vmScope)
            try {
                withTimeout(5_000L) {
                    vm.uiState.first { it.plans.isNotEmpty() && it.activePlanLessons.size == lessons.size && it.isUsosLoggedIn }
                }
                val density = 2f
                val scene = ImageComposeScene(
                    width = (widthDp * density).toInt(),
                    height = (heightDp * density).toInt(),
                    density = Density(density),
                    coroutineContext = Dispatchers.Unconfined,
                    content = { App(container = container, viewModelOverride = vm) },
                )
                var nanoTime = 0L
                try {
                    for (preset in presets) {
                        val suffix = if (preset == ThemePreset.LIGHT) "light" else "dark"
                        val fileName = "${filePrefix}_$suffix.png"
                        vm.setThemePreset(preset)
                        vm.selectDestination(AppDestination.TIMETABLE)
                        vm.inspectLesson(null)
                        vm.selectScheduleMode(ScheduleViewMode.WEEK)
                        vm.selectDate(wednesday)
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

    @Test
    fun renderDenseWeekEmptyWeekend() = renderPhoneWeek("weekfit_dense", denseRealisticWeek(includeSaturday = false))

    @Test
    fun renderDenseWeekWithSaturday() = renderPhoneWeek("weekfit_sat", denseRealisticWeek(includeSaturday = true))

    @Test
    fun renderLightWeekClampedRange() = renderPhoneWeek("weekfit_lightweek", lightWeek())

    @Test
    fun renderSmall640PhoneDenseWeek() = renderPhoneWeek(
        filePrefix = "weekfit_small640",
        lessons = denseRealisticWeek(includeSaturday = false),
        widthDp = 360,
        heightDp = 640,
    )

    @Test
    fun renderTall915PhoneDenseWeek() = renderPhoneWeek(
        filePrefix = "weekfit_tall915",
        lessons = denseRealisticWeek(includeSaturday = false),
        presets = listOf(ThemePreset.OBSIDIAN),
        widthDp = 412,
        heightDp = 915,
    )

    @Test
    fun phoneWeekShowsSingleDateRangeAndOpensLessonDetailOnTap() = runBlocking {
        val wednesday = LocalDate(2026, 12, 16)
        val monday = LocalDate(2026, 12, 14)
        val pinnedNowMs = ms(wednesday, 14, 39)
        DateTimeFormatters.fixedNowMsForTests = pinnedNowMs

        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val secretStore = WeekFitSecretStore().apply {
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-sample-token-placeholder")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "qa-sample-secret-placeholder")
        }
        val bridge = WeekFitPlatformBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secretStore,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = WeekFitOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )
        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PolslHubViewModel(container = container, clockMillis = { pinnedNowMs }, externalScope = vmScope)
        try {
            val db = container.database
            db.planQueries.upsertPlan(
                id = "me",
                name = "Mój plan",
                kind = PlanKind.ME.dbValue,
                source = "me",
                is_active = 1L,
                last_synced_at = pinnedNowMs - 10L * 60_000L,
            )
            denseRealisticWeek(includeSaturday = false).forEachIndexed { idx, s ->
                val date = monday.plus(s.dayOffset, DateTimeUnit.DAY)
                db.planQueries.upsertLesson(
                    id = "ui_$idx",
                    plan_id = "me",
                    course_id = "INF-${100 + idx}",
                    course_name = s.name,
                    class_type = s.type,
                    group_no = 1L,
                    start_epoch_ms = ms(date, s.startHour, s.startMin),
                    end_epoch_ms = ms(date, s.endHour, s.endMin),
                    room = s.room,
                    building = s.building,
                    lecturers = "dr inż. Jan Kowalski",
                    unit_id = "u_ui_$idx",
                    fetched_at = pinnedNowMs,
                )
            }
            withTimeout(5_000L) {
                vm.uiState.first { it.plans.isNotEmpty() && it.activePlanLessons.size == 15 && it.isUsosLoggedIn }
            }
            val density = 2f
            val scene = ImageComposeScene(
                width = (390 * density).toInt(),
                height = (844 * density).toInt(),
                density = Density(density),
                coroutineContext = Dispatchers.Unconfined,
                content = { App(container = container, viewModelOverride = vm) },
            )
            var nanoTime = 0L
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

            try {
                vm.setThemePreset(ThemePreset.LIGHT)
                vm.selectDestination(AppDestination.TIMETABLE)
                vm.inspectLesson(null)
                vm.selectScheduleMode(ScheduleViewMode.WEEK)
                vm.selectDate(wednesday)
                repeat(4) {
                    scene.render(nanoTime)
                    nanoTime += 100_000_000L
                }

                // Week range appears once in the large header — never duplicated in the mode row.
                val dateRangeNodes = allSemantics().filter { it.joinedText() == "14–18 gru 2026" }
                assertEquals(1, dateRangeNodes.size, "Expected single week range title, found ${dateRangeNodes.size}")

                // Tapping a lesson block opens its detail sheet.
                val fizykaNode = allSemantics().firstOrNull { it.joinedText() == "Fizyka" }
                    ?: error("Expected Fizyka lesson node in week grid")
                val tapPos = Offset(fizykaNode.boundsInRoot.center.x, fizykaNode.boundsInRoot.center.y)
                scene.sendPointerEvent(
                    eventType = PointerEventType.Press,
                    position = tapPos,
                    buttons = PointerButtons(isPrimaryPressed = true),
                    timeMillis = nanoTime / 1_000_000L,
                )
                scene.render(nanoTime)
                nanoTime += 32_000_000L
                scene.sendPointerEvent(
                    eventType = PointerEventType.Release,
                    position = tapPos,
                    buttons = PointerButtons(isPrimaryPressed = false),
                    timeMillis = nanoTime / 1_000_000L,
                )
                repeat(3) {
                    scene.render(nanoTime)
                    nanoTime += 50_000_000L
                }
                assertEquals("Fizyka", vm.uiState.value.inspectedLesson?.courseName)
            } finally {
                scene.close()
            }
        } finally {
            vm.close()
            vmScope.cancel()
            DateTimeFormatters.fixedNowMsForTests = null
            container.close()
        }
    }

    @Test
    fun phoneDayTapOpensLessonAndChromeButtonsWork() = runBlocking {
        val monday = LocalDate(2026, 12, 14)
        val pinnedNowMs = ms(monday, 9, 0)
        DateTimeFormatters.fixedNowMsForTests = pinnedNowMs

        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val secretStore = WeekFitSecretStore().apply {
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-sample-token-placeholder")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "qa-sample-secret-placeholder")
        }
        val bridge = WeekFitPlatformBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secretStore,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = WeekFitOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )
        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PolslHubViewModel(container = container, clockMillis = { pinnedNowMs }, externalScope = vmScope)
        try {
            val db = container.database
            db.planQueries.upsertPlan(
                id = "me",
                name = "Mój plan",
                kind = PlanKind.ME.dbValue,
                source = "me",
                is_active = 1L,
                last_synced_at = pinnedNowMs - 10L * 60_000L,
            )
            denseRealisticWeek(includeSaturday = false).forEachIndexed { idx, s ->
                val date = monday.plus(s.dayOffset, DateTimeUnit.DAY)
                db.planQueries.upsertLesson(
                    id = "day_ui_$idx",
                    plan_id = "me",
                    course_id = "INF-${100 + idx}",
                    course_name = s.name,
                    class_type = s.type,
                    group_no = 1L,
                    start_epoch_ms = ms(date, s.startHour, s.startMin),
                    end_epoch_ms = ms(date, s.endHour, s.endMin),
                    room = s.room,
                    building = s.building,
                    lecturers = "dr inż. Jan Kowalski",
                    unit_id = "u_day_ui_$idx",
                    fetched_at = pinnedNowMs,
                )
            }
            withTimeout(5_000L) {
                vm.uiState.first { it.plans.isNotEmpty() && it.activePlanLessons.size == 15 && it.isUsosLoggedIn }
            }
            val density = 2f
            val scene = ImageComposeScene(
                width = (390 * density).toInt(),
                height = (844 * density).toInt(),
                density = Density(density),
                coroutineContext = Dispatchers.Unconfined,
                content = { App(container = container, viewModelOverride = vm) },
            )
            var nanoTime = 0L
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
            fun SemanticsNode.joinedDesc(): String? =
                config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString("")
            fun tap(pos: Offset) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.Press,
                    position = pos,
                    buttons = PointerButtons(isPrimaryPressed = true),
                    timeMillis = nanoTime / 1_000_000L,
                )
                scene.render(nanoTime)
                nanoTime += 32_000_000L
                scene.sendPointerEvent(
                    eventType = PointerEventType.Release,
                    position = pos,
                    buttons = PointerButtons(isPrimaryPressed = false),
                    timeMillis = nanoTime / 1_000_000L,
                )
                repeat(3) {
                    scene.render(nanoTime)
                    nanoTime += 50_000_000L
                }
            }

            try {
                vm.setThemePreset(ThemePreset.LIGHT)
                vm.selectDestination(AppDestination.TIMETABLE)
                vm.inspectLesson(null)
                vm.selectScheduleMode(ScheduleViewMode.DAY)
                vm.selectDate(monday)
                repeat(4) {
                    scene.render(nanoTime)
                    nanoTime += 100_000_000L
                }

                // 1. Tapping a lesson in Phone Day view opens its detail sheet.
                val fizykaNode = allSemantics().firstOrNull { it.joinedText() == "Fizyka" }
                    ?: error("Expected Fizyka lesson node in phone day view")
                tap(fizykaNode.boundsInRoot.center)
                assertEquals("Fizyka", vm.uiState.value.inspectedLesson?.courseName)

                // Dismiss lesson sheet so chrome is interactive.
                vm.inspectLesson(null)
                repeat(2) {
                    scene.render(nanoTime)
                    nanoTime += 50_000_000L
                }

                // 2. Tapping a bottom nav tab navigates to that destination.
                val gradesTab = allSemantics().firstOrNull { it.joinedText() == "Oceny" }
                    ?: error("Expected Oceny tab in floating bottom nav")
                tap(gradesTab.boundsInRoot.center)
                assertEquals(AppDestination.GRADES, vm.uiState.value.currentDestination)

                // 3. Tapping the top-right floating Settings button opens Settings.
                val settingsBtn = allSemantics().firstOrNull { it.joinedDesc() == "Ustawienia" }
                    ?: error("Expected Ustawienia top action button")
                tap(settingsBtn.boundsInRoot.center)
                assertEquals(AppDestination.SETTINGS, vm.uiState.value.currentDestination)
            } finally {
                scene.close()
            }
        } finally {
            vm.close()
            vmScope.cancel()
            DateTimeFormatters.fixedNowMsForTests = null
            container.close()
        }
    }
}
