package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.App
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemePreset
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.model.AppNotification
import pl.polslhub.model.PlanKind
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.NotificationChannelKind
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.OAuthCallbackResult
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SecretStore
import pl.polslhub.ui.screens.ChangesScreen
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.usos.UsosOAuthClient
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

private class Ux2SecretStore : SecretStore {
    private val map = linkedMapOf<String, String>()
    override suspend fun get(key: String): String? = map[key]
    override suspend fun put(key: String, value: String) { map[key] = value }
    override suspend fun delete(key: String) { map.remove(key) }
    override suspend fun clearAll() { map.clear() }
}

private class Ux2PlatformBridge : PlatformBridge, FileSaver {
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) = Unit
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class Ux2OAuthCallbackProvider : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

/**
 * Renders dark-theme QA screenshots of the updated empty states and notifications segmented switch
 * when `POLSLHUB_QA_SCREENSHOT_DIR` is set.
 */
class Ux2VisualQaRenderTest {

    @Test
    fun renderEmptyStatesAndNotificationsSegmentedSwitch() = runBlocking {
        val outputDir = (System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() })
            ?.let { File(it).apply { mkdirs() } }

        val http = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val bridge = Ux2PlatformBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = Ux2SecretStore().apply {
                put(UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-token")
                put(UsosOAuthClient.KEY_ACCESS_SECRET, "qa-secret")
            },
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = Ux2OAuthCallbackProvider(),
            customHttpClient = http,
        )
        val nowMs = DateTimeFormatters.nowMs()
        val hour = 3_600_000L
        val day = 24 * hour
        try {
            val db = container.database
            db.planQueries.upsertPlan(
                id = "me",
                name = "Mój plan",
                kind = PlanKind.ME.dbValue,
                source = "me",
                is_active = 1L,
                last_synced_at = nowMs,
            )
            db.moodleQueries.upsertMoodleInstance(
                id = "rau",
                slug = "rau",
                display_name = "Wydział AEiI",
                base_url = "https://platforma.polsl.pl/rau",
                user_id = 1L,
                full_name = "Jan Kowalski",
                username = "jan",
                last_synced_at = nowMs,
            )

            val h = container.notificationHistory
            h.record(NotificationChannelKind.PLAN_CHANGES, "Zmiana w planie", "Bazy Danych (WYK): zajęcia odwołane", nowMs - 20 * 60_000L)
            h.record(NotificationChannelKind.GRADES, "Nowa ocena", "Analiza Matematyczna: 4.5", nowMs - 3 * hour)
            h.record(NotificationChannelKind.DEADLINES, "Termin za 2 dni", "Lista 5 – Algorytmy", nowMs - 26 * hour)
            h.record(NotificationChannelKind.MAIL, "Nowa wiadomość", "Biblioteka Główna: przypomnienie o zwrocie książek", nowMs - 5 * day)

            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = PolslHubViewModel(container = container, clockMillis = { nowMs }, externalScope = vmScope)
            try {
                fun render(name: String, widthDp: Int, heightDp: Int, density: Float, prepare: () -> Unit) {
                    val scene = ImageComposeScene(
                        width = (widthDp * density).toInt(),
                        height = (heightDp * density).toInt(),
                        density = Density(density),
                        coroutineContext = Dispatchers.Unconfined,
                        content = { App(container = container, viewModelOverride = vm) },
                    )
                    try {
                        prepare()
                        var t = 0L
                        repeat(5) { scene.render(t); t += 250_000_000L }
                        val png = scene.render(t).encodeToData(EncodedImageFormat.PNG)?.bytes
                        assertTrue(png != null && png.isNotEmpty(), "PNG encoding failed for $name")
                        outputDir?.let { File(it, name).writeBytes(png) }
                    } finally {
                        scene.close()
                    }
                }

                val yesterday = DateTimeFormatters.today(nowMs).minus(1, DateTimeUnit.DAY)

                render("empty_schedule_wide.png", 1220, 820, 1.5f) {
                    vm.setThemePreset(ThemePreset.OBSIDIAN)
                    vm.selectDestination(AppDestination.TIMETABLE)
                    vm.selectScheduleMode(ScheduleViewMode.DAY, persist = false)
                    vm.selectDate(yesterday)
                }
                render("empty_schedule_phone.png", 412, 915, 2f) {
                    vm.selectDestination(AppDestination.TIMETABLE)
                    vm.selectScheduleMode(ScheduleViewMode.DAY, persist = false)
                    vm.selectDate(yesterday)
                }
                render("empty_notes_wide.png", 1220, 820, 1.5f) {
                    vm.selectDestination(AppDestination.NOTES)
                    vm.selectNote(null)
                }
                render("empty_notes_phone.png", 412, 915, 2f) {
                    vm.selectDestination(AppDestination.NOTES)
                    vm.selectNote(null)
                }
                render("empty_deadlines_wide.png", 1220, 820, 1.5f) {
                    vm.selectDestination(AppDestination.DEADLINES)
                }
                render("empty_deadlines_phone.png", 412, 915, 2f) {
                    vm.selectDestination(AppDestination.DEADLINES)
                }
                render("notifications_segmented_wide.png", 1220, 820, 1.5f) {
                    vm.selectDestination(AppDestination.CHANGES)
                }
                render("notifications_segmented_phone.png", 412, 915, 2f) {
                    vm.selectDestination(AppDestination.CHANGES)
                }
                render("notifications_segmented_narrow_phone.png", 360, 800, 2f) {
                    vm.selectDestination(AppDestination.CHANGES)
                }
                render("empty_schedule_wide_light.png", 1220, 820, 1.5f) {
                    vm.setThemePreset(ThemePreset.LIGHT)
                    vm.selectDestination(AppDestination.TIMETABLE)
                    vm.selectScheduleMode(ScheduleViewMode.DAY, persist = false)
                    vm.selectDate(yesterday)
                }
                render("empty_notes_phone_light.png", 412, 915, 2f) {
                    vm.selectDestination(AppDestination.NOTES)
                    vm.selectNote(null)
                }
                render("empty_deadlines_phone_light.png", 412, 915, 2f) {
                    vm.selectDestination(AppDestination.DEADLINES)
                }
                render("notifications_segmented_narrow_phone_light.png", 360, 800, 2f) {
                    vm.selectDestination(AppDestination.CHANGES)
                }
            } finally {
                vm.close()
                vmScope.cancel()
            }
        } finally {
            container.close()
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun changesScreenSegmentedSwitchFiltersCategories() = runComposeUiTest {
        val nowMs = 1_800_000_000_000L
        val history = listOf(
            AppNotification(1L, NotificationChannelKind.PLAN_CHANGES.name, "Zmiana w planie", "Bazy Danych odwołane", nowMs - 60_000L, seen = true),
            AppNotification(2L, NotificationChannelKind.GRADES.name, "Nowa ocena", "Analiza: 4.5", nowMs - 120_000L, seen = true),
            AppNotification(3L, NotificationChannelKind.DEADLINES.name, "Termin zadania", "Lista 5", nowMs - 180_000L, seen = true),
        )
        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.size(900.dp, 700.dp)) {
                    ChangesScreen(
                        state = PolslHubUiState(
                            themePreset = ThemePreset.OBSIDIAN,
                            notificationHistory = history,
                        ),
                        isWide = true,
                        contentBottomPadding = PaddingValues(bottom = 24.dp),
                        onMarkAllSeen = {},
                        onMarkChangeSeen = {},
                        onRefresh = {},
                    )
                }
            }
        }

        onNodeWithText("Wszystko").assertIsDisplayed()
        onNodeWithText("Plan").assertIsDisplayed()
        onNodeWithText("Oceny").assertIsDisplayed()
        onNodeWithText("Terminy").assertIsDisplayed()

        onNodeWithText("Zmiana w planie").assertIsDisplayed()
        onNodeWithText("Nowa ocena").assertIsDisplayed()
        onNodeWithText("Termin zadania").assertIsDisplayed()

        onNodeWithText("Oceny").performClick()
        onNodeWithText("Nowa ocena").assertIsDisplayed()
        onNodeWithText("Zmiana w planie").assertDoesNotExist()
        onNodeWithText("Termin zadania").assertDoesNotExist()

        onNodeWithText("Wszystko").performClick()
        onNodeWithText("Zmiana w planie").assertIsDisplayed()
        onNodeWithText("Nowa ocena").assertIsDisplayed()
    }
}
