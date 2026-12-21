package pl.polslhub.update

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import pl.polslhub.ui.screens.checkRowSubtitle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UpdateCheckOutcomeTest {
    private class MapSettings : UpdateSettingsStore {
        val map = HashMap<String, String>()
        override fun get(key: String): String? = map[key]
        override fun put(key: String, value: String) {
            map[key] = value
        }
    }

    private object NoopInstaller : UpdateInstaller {
        override val installExtension: String? = null
        override fun createSink(fileName: String): UpdateSink = error("unused")
        override fun install(path: String): InstallOutcome = InstallOutcome.Started
    }

    private fun controller(status: HttpStatusCode, tag: String, settings: MapSettings = MapSettings()) = UpdateController(
        scope = CoroutineScope(Dispatchers.Unconfined),
        httpClient = HttpClient(MockEngine { respond("""{"tag_name":"$tag","html_url":"https://github.com/x"}""", status) }),
        installer = NoopInstaller,
        settings = settings,
        currentVersion = "1.7.0",
        openUrl = {},
        clockMillis = { UpdateController.CHECK_INTERVAL_MS * 10 },
        onMessage = { _, _ -> },
    )

    private suspend fun UpdateController.finished() = state.first { !it.isChecking && it.lastCheck != null }

    @Test
    fun successfulCheckWithNothingNewerSaysLatest() = runTest {
        val c = controller(HttpStatusCode.OK, "v1.7.0")
        assertEquals("Wersja 1.7.0", c.state.value.checkRowSubtitle())
        c.checkNow()
        val s = c.finished()
        assertEquals(UpdateCheckOutcome.UP_TO_DATE, s.lastCheck)
        assertEquals("Masz najnowszą wersję · 1.7.0", s.checkRowSubtitle())
    }

    @Test
    fun failedCheckSaysSo() = runTest {
        val c = controller(HttpStatusCode.InternalServerError, "v1.7.0")
        c.checkNow()
        val s = c.finished()
        assertEquals(UpdateCheckOutcome.FAILED, s.lastCheck)
        assertEquals("Nie udało się sprawdzić · 1.7.0", s.checkRowSubtitle())
    }

    @Test
    fun skippedVersionFoundByAutoCheckIsNotReportedAsLatest() = runTest {
        val settings = MapSettings().apply { put(UpdateController.KEY_SKIPPED_VERSION, "1.8.0") }
        val c = controller(HttpStatusCode.OK, "v1.8.0", settings)
        c.autoCheck()
        val s = c.finished()
        assertNull(s.available)
        assertEquals("Wersja 1.7.0", s.checkRowSubtitle())
    }
}
