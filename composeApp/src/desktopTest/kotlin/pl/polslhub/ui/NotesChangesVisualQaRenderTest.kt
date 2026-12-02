package pl.polslhub.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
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
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.App
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemePreset
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.Lesson
import pl.polslhub.model.PlanKind
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.NotificationChannelKind
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.OAuthCallbackResult
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SecretStore
import pl.polslhub.ui.util.DateTimeFormatters
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

private class NcSecretStore : SecretStore {
    private val map = linkedMapOf<String, String>()
    override suspend fun get(key: String): String? = map[key]
    override suspend fun put(key: String, value: String) { map[key] = value }
    override suspend fun delete(key: String) { map.remove(key) }
    override suspend fun clearAll() { map.clear() }
}

private class NcPlatformBridge : PlatformBridge, FileSaver {
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) = Unit
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class NcOAuthCallbackProvider : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

/** Renders Notatki and Zmiany (phone + desktop) with seeded data. Writes PNGs only when the QA dir is set. */
class NotesChangesVisualQaRenderTest {

    @Test
    fun renderNotesAndChanges() = runBlocking {
        val outputDir = (System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() })
            ?.let { File(it).apply { mkdirs() } }

        val http = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = NcSecretStore().apply {
                put(pl.polslhub.usos.UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-token")
                put(pl.polslhub.usos.UsosOAuthClient.KEY_ACCESS_SECRET, "qa-secret")
            },
            platformBridge = NcPlatformBridge().also { },
            fileSaver = NcPlatformBridge(),
            oauthCallbackProvider = NcOAuthCallbackProvider(),
            customHttpClient = http,
        )
        val nowMs = DateTimeFormatters.nowMs()
        val hour = 3_600_000L
        val day = 24 * hour
        val json = Json { ignoreUnknownKeys = true }
        try {
            val db = container.database
            db.planQueries.upsertPlan(
                id = "me", name = "Mój plan", kind = PlanKind.ME.dbValue, source = "me",
                is_active = 1L, last_synced_at = nowMs,
            )

            fun note(id: String, title: String, body: String, course: String?, pinned: Boolean, age: Long) =
                db.noteQueries.upsertNote(
                    id = id, title = title, body = body, lesson_id = null,
                    course_id = course?.let { "c_$it" }, course_name = course,
                    pinned = if (pinned) 1L else 0L, updated_at = nowMs - age, deleted = 0L, synced_at = null,
                )
            note("n1", "Kolokwium z Algorytmów", "Termin 12.12, sala 4001. Powtórzyć grafy, drzewa BST i złożoność.", "Algorytmy i Struktury Danych", true, 2 * hour)
            note("n2", "Wymagania projektu", "Dokumentacja UML\nPrototyp do końca listopada\nPrezentacja w ostatnim tygodniu", "Inżynieria Oprogramowania", true, 30 * hour)
            note("n3", "Wzory – rachunek różniczkowy", "Pochodna iloczynu, reguła łańcuchowa, de l'Hospital.", "Analiza Matematyczna", false, 3 * hour)
            note("n4", "Lista zakupów do labów", "Kable, płytka stykowa, rezystory 220R.", null, false, 4 * day)
            note("n5", "Pytania do prowadzącego", "Czy można oddać projekt tydzień później?", "Bazy Danych", false, 12 * day)
            note("n6", "", "Luźna myśl bez tytułu", null, false, 20 * day)

            fun lesson(start: Long, room: String) = json.encodeToString(
                Lesson(
                    id = "l$start", planId = "me", courseName = "Algorytmy i Struktury Danych", classType = "lab",
                    startEpochMs = start, endEpochMs = start + 90 * 60_000L, room = room, fetchedAtEpochMs = nowMs,
                ),
            )
            val t1 = nowMs + day
            val t2 = nowMs + 2 * day
            db.planQueries.insertPlanChange("me", ChangeKind.REMOVED.dbValue, "Bazy Danych (WYK): zajęcia odwołane", lesson(t1, "101"), null, nowMs - 20 * 60_000L, 0L)
            db.planQueries.insertPlanChange("me", ChangeKind.MOVED.dbValue, "Algorytmy (LAB): zajęcia przeniesione", lesson(t1, "4001"), lesson(t2, "4001"), nowMs - hour, 0L)
            db.planQueries.insertPlanChange("me", ChangeKind.ROOM.dbValue, "Inżynieria Oprogramowania (ĆW): zmiana sali", lesson(t2, "101"), lesson(t2, "102"), nowMs - 28 * hour, 1L)
            db.planQueries.insertPlanChange("me", ChangeKind.ADDED.dbValue, "Konsultacje z analizy: nowe zajęcia", null, lesson(t2, "215"), nowMs - 30 * hour, 1L)

            val h = container.notificationHistory
            h.record(NotificationChannelKind.PLAN_CHANGES, "Zmiana w planie", "Bazy Danych (WYK): zajęcia odwołane", nowMs - 20 * 60_000L)
            h.record(NotificationChannelKind.GRADES, "Nowa ocena", "Analiza Matematyczna: 4.5", nowMs - 3 * hour)
            h.record(NotificationChannelKind.DEADLINES, "Termin za 2 dni", "Lista 5 – Algorytmy", nowMs - 26 * hour)
            h.record(NotificationChannelKind.MAIL, "Nowa wiadomość", "Biblioteka Główna: przypomnienie o zwrocie książek", nowMs - 5 * day)

            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = PolslHubViewModel(container = container, clockMillis = { nowMs }, externalScope = vmScope)
            try {
                fun render(
                    name: String,
                    widthDp: Int,
                    heightDp: Int,
                    density: Float,
                    prepare: () -> Unit,
                    tapDp: Offset? = null,
                    hoverDp: Offset? = null,
                ) {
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
                        repeat(4) { scene.render(t); t += 300_000_000L }
                        if (hoverDp != null) {
                            val p = Offset(hoverDp.x * density, hoverDp.y * density)
                            scene.sendPointerEvent(PointerEventType.Move, p)
                            repeat(4) { scene.render(t); t += 300_000_000L }
                        }
                        if (tapDp != null) {
                            val p = Offset(tapDp.x * density, tapDp.y * density)
                            scene.sendPointerEvent(PointerEventType.Press, p)
                            scene.sendPointerEvent(PointerEventType.Release, p)
                            repeat(4) { scene.render(t); t += 300_000_000L }
                        }
                        val png = scene.render(t).encodeToData(EncodedImageFormat.PNG)?.bytes
                        assertTrue(png != null && png.isNotEmpty(), "PNG encoding failed for $name")
                        outputDir?.let { File(it, name).writeBytes(png) }
                    } finally {
                        scene.close()
                    }
                }

                render("notes_phone.png", 412, 915, 2f, {
                    vm.setThemePreset(ThemePreset.OBSIDIAN)
                    vm.selectDestination(AppDestination.NOTES)
                })
                render("changes_phone.png", 412, 915, 2f, {
                    vm.selectDestination(AppDestination.CHANGES)
                })
                // Taps the "Plan" filter chip to reveal the plan-change details.
                render("changes_phone_plan.png", 412, 915, 2f, {
                    vm.selectDestination(AppDestination.CHANGES)
                }, tapDp = PLAN_CHIP_DP)
                render("notes_desktop.png", 1220, 820, 1.5f, {
                    vm.selectDestination(AppDestination.NOTES)
                    vm.selectNote(null)
                })
                render("notes_desktop_hover.png", 1220, 820, 1.5f, {
                    vm.selectDestination(AppDestination.NOTES)
                    vm.selectNote(null)
                }, hoverDp = Offset(340f, 260f))
                render("notes_desktop_selected.png", 1220, 820, 1.5f, {
                    vm.selectDestination(AppDestination.NOTES)
                    vm.selectNote("n1")
                })
                vm.selectNote(null)
                render("changes_desktop.png", 1220, 820, 1.5f, {
                    vm.selectDestination(AppDestination.CHANGES)
                })
                render("changes_desktop_hover.png", 1220, 820, 1.5f, {
                    vm.selectDestination(AppDestination.CHANGES)
                }, hoverDp = Offset(420f, 395f))
            } finally {
                vm.close()
                vmScope.cancel()
            }
        } finally {
            container.close()
        }
    }

    private companion object {
        val PLAN_CHIP_DP = Offset(136f, 118f)
    }
}
