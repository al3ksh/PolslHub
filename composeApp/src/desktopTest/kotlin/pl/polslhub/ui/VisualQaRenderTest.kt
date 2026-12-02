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
import pl.polslhub.mail.OutlookAuthClient
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.MoodleCourse
import pl.polslhub.model.PlanKind
import pl.polslhub.moodle.MoodleRepository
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

private class QaSecretStore : SecretStore {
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

private class QaPlatformBridge : PlatformBridge, FileSaver {
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) = Unit
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class QaOAuthCallbackProvider : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

class VisualQaRenderTest {

    @Test
    fun renderHeadlessGlassSnapshots() = runBlocking {
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } }

        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val secretStore = QaSecretStore().apply {
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-sample-token-placeholder")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "qa-sample-secret-placeholder")
            if (outputDir != null) {
                put(OutlookAuthClient.KEY_ACCESS_TOKEN, "qa-outlook-token-placeholder")
                put(OutlookAuthClient.KEY_ACCOUNT_EMAIL, "jan.kowalski@student.polsl.pl")
                put(OutlookAuthClient.KEY_ACCOUNT_NAME, "Jan Kowalski")
            }
        }
        val bridge = QaPlatformBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secretStore,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = QaOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )

        val nowMs = DateTimeFormatters.nowMs()
        val today = DateTimeFormatters.today(nowMs)
        val monday = DateTimeFormatters.weekMonday(today)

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
            db.planQueries.upsertPlan(
                id = "lecturer:108",
                name = "dr hab. inż. Marek Nowak",
                kind = PlanKind.LECTURER.dbValue,
                source = "108",
                is_active = 0L,
                last_synced_at = nowMs - 2L * 3_600_000L,
            )

            // Seed rich weekday schedule + today's classes
            val sampleLessons = mutableListOf(
                Triple(monday, 8 to 30, Triple("Systemy Operacyjne", "Wykład", "102" to "Wydział AEiI")),
                Triple(monday, 10 to 15, Triple("Bazy Danych", "Laboratorium", "412" to "Wydział AEiI")),
                Triple(monday.plus(1, DateTimeUnit.DAY), 8 to 30, Triple("Sieci Komputerowe", "Wykład", "204" to "Wydział AEiI")),
                Triple(monday.plus(1, DateTimeUnit.DAY), 12 to 15, Triple("Inżynieria Oprogramowania", "Laboratorium", "318" to "Wydział AEiI")),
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
                    fetched_at = nowMs,
                )
            }

            // Ensure today always has clear lessons including one upcoming/active
            val todayUpcomingStart = maxOf(atTimeMs(today, 14, 15), nowMs + 35L * 60_000L)
                .coerceAtMost(atTimeMs(today, 21, 30))
            val todayLessons = listOf(
                Triple("today_1", atTimeMs(today, 10, 15), Triple("Algorytmy i Struktury Danych", "Wykład", "102" to "Wydział AEiI")),
                Triple("today_2", atTimeMs(today, 12, 15), Triple("Bazy Danych", "Laboratorium", "412" to "Wydział AEiI")),
                Triple("today_3", todayUpcomingStart, Triple("Inżynieria Oprogramowania", "Projekt", "314" to "Wydział AEiI")),
            )
            todayLessons.forEachIndexed { idx, (id, startMs, meta) ->
                db.planQueries.upsertLesson(
                    id = id,
                    plan_id = "me",
                    course_id = "INF-T$idx",
                    course_name = meta.first,
                    class_type = meta.second,
                    group_no = 2L,
                    start_epoch_ms = startMs,
                    end_epoch_ms = startMs + 90L * 60_000L,
                    room = meta.third.first,
                    building = meta.third.second,
                    lecturers = if (idx == 0) "dr hab. inż. Marek Nowak" else "dr inż. Anna Kowalczyk",
                    unit_id = "u_$id",
                    fetched_at = nowMs,
                )
            }

            db.planQueries.insertPlanChange(
                plan_id = "me",
                kind = ChangeKind.ROOM.dbValue,
                summary = "Algorytmy i Struktury Danych: zmiana sali 101 -> 102",
                before_json = null,
                after_json = null,
                detected_at = nowMs - 600_000L,
                seen = 0L,
            )
            db.planQueries.insertPlanChange(
                plan_id = "me",
                kind = ChangeKind.MOVED.dbValue,
                summary = "Inżynieria Oprogramowania: przesunięcie konsultacji",
                before_json = null,
                after_json = null,
                detected_at = nowMs - 300_000L,
                seen = 0L,
            )

            db.usosGradeQueries.upsertUsosGrade(
                id = "g1",
                term_id = "2026/2027-Z",
                term_name = "Semestr zimowy 2026/2027",
                course_id = "INF-100",
                course_name = "Algorytmy i Struktury Danych",
                exam_session_number = 1L,
                value_symbol = "5.0",
                value_description = "bardzo dobry",
                passes = 1L,
                comment = null,
                date_modified = "2026-11-28",
                is_new = 1L,
                fetched_at = nowMs,
                ects = 5.0,
            )
            db.usosGradeQueries.upsertUsosGrade(
                id = "g2",
                term_id = "2025/2026-L",
                term_name = "Semestr letni 2025/2026",
                course_id = "INF-090",
                course_name = "Architektura Komputerów",
                exam_session_number = 1L,
                value_symbol = "4.5",
                value_description = "dobry plus",
                passes = 1L,
                comment = null,
                date_modified = "2026-06-22",
                is_new = 0L,
                fetched_at = nowMs,
                ects = 4.0,
            )
            db.noteQueries.upsertNote(
                id = "qa_note_1",
                title = "Kolokwium z grafów",
                body = "Powtórzyć algorytm Dijkstry, Bellman-Ford i sortowanie topologiczne.",
                lesson_id = "today_1",
                course_id = "INF-100",
                course_name = "Algorytmy i Struktury Danych",
                pinned = 1L,
                updated_at = nowMs - 1_800_000L,
                deleted = 0L,
                synced_at = null,
            )
            db.usosTestQueries.upsertTestNode(
                id = "qa_root_1",
                root_id = "qa_root_1",
                term_id = "2026/2027-Z",
                term_name = "Semestr zimowy 2026/2027",
                course_id = "INF-100",
                course_name = "Algorytmy i Struktury Danych",
                parent_id = null,
                node_order = 0L,
                name = "Algorytmy i Struktury Danych",
                node_type = "root",
                points = 42.5,
                max_points = 50.0,
                grade_symbol = null,
                comment = null,
                last_changed = null,
                fetched_at = nowMs,
            )
            db.usosTestQueries.upsertTestNode(
                id = "qa_task_1",
                root_id = "qa_root_1",
                term_id = "2026/2027-Z",
                term_name = "Semestr zimowy 2026/2027",
                course_id = "INF-100",
                course_name = "Algorytmy i Struktury Danych",
                parent_id = "qa_root_1",
                node_order = 1L,
                name = "Kolokwium I — drzewa i grafy",
                node_type = "task",
                points = 23.0,
                max_points = 25.0,
                grade_symbol = "5.0",
                comment = "Świetnie rozpisana złożoność.",
                last_changed = "2026-11-26",
                fetched_at = nowMs,
            )

            db.moodleQueries.upsertMoodleInstance(
                id = "rau",
                slug = "rau",
                display_name = "Wydział Automatyki, Elektroniki i Informatyki",
                base_url = "https://platforma.polsl.pl/rau",
                user_id = 101L,
                full_name = "Jan Kowalski",
                username = "jkowalski",
                last_synced_at = nowMs - 900_000L,
            )
            db.moodleQueries.upsertMoodleInstance(
                id = "sjo",
                slug = "sjo",
                display_name = "Studium Języków Obcych",
                base_url = "https://platforma.polsl.pl/sjo",
                user_id = 202L,
                full_name = "Jan Kowalski",
                username = "jkowalski",
                last_synced_at = nowMs - 1_800_000L,
            )

            db.moodleQueries.upsertMoodleCourse(
                id = "rau:10",
                instance_id = "rau",
                course_id = 10L,
                short_name = "ASD",
                full_name = "Algorytmy i Struktury Danych",
                visible = 1L,
                fetched_at = nowMs,
            )
            db.moodleQueries.upsertMoodleCourse(
                id = "rau:11",
                instance_id = "rau",
                course_id = 11L,
                short_name = "BD",
                full_name = "Bazy Danych i Hurtownie",
                visible = 1L,
                fetched_at = nowMs,
            )
            db.moodleQueries.upsertMoodleCourse(
                id = "sjo:20",
                instance_id = "sjo",
                course_id = 20L,
                short_name = "ANG-B2",
                full_name = "Język Angielski B2+",
                visible = 1L,
                fetched_at = nowMs,
            )

            if (outputDir != null) {
                db.moodleQueries.upsertMoodleCourseModule(
                    id = "rau:10:section:100:summary",
                    instance_id = "rau",
                    course_id = 10L,
                    section_id = 100L,
                    section_name = "Laboratorium",
                    section_position = 1L,
                    module_id = -1L,
                    module_name = "Laboratorium",
                    mod_type = MoodleRepository.MOD_TYPE_SECTION_SUMMARY,
                    description = """
                        <p>Ćwiczenia laboratoryjne realizowane w trybie kontaktowym zgodnie z planem zajęć. Uczestnictwo we wprowadzeniu jest warunkiem przystąpienia do kolejnych zajęć.</p>
                        <p><strong>Harmonogram szczegółowy zajęć poniżej.</strong></p>
                        <table>
                          <tbody>
                            <tr><th>Termin</th><th>Ćwiczenie</th><th>Prowadzący</th></tr>
                            <tr><td>1.10.2026</td><td>Wprowadzenie 1</td><td></td></tr>
                            <tr><td>8.10.2026</td><td>Wprowadzenie 2</td><td></td></tr>
                            <tr><td>15.10.2026</td><td>1 — Złożoność obliczeniowa</td><td>US</td></tr>
                            <tr><td>22.10.2026</td><td>2 — Drzewa BST i AVL</td><td>US</td></tr>
                            <tr><td>12.11.2026</td><td>4 — Grafy i algorytm Dijkstry</td><td>DP</td></tr>
                          </tbody>
                        </table>
                    """.trimIndent(),
                    url = null,
                    file_name = null,
                    file_url = null,
                    file_size = null,
                    mime_type = null,
                    fetched_at = nowMs,
                )
                db.moodleQueries.upsertMoodleCourseModule(
                    id = "rau:10:m501",
                    instance_id = "rau",
                    course_id = 10L,
                    section_id = 100L,
                    section_name = "Laboratorium",
                    section_position = 1L,
                    module_id = 501L,
                    module_name = "Regulamin Laboratorium",
                    mod_type = "resource",
                    description = "<p>Zasady oceniania, wymagania bezpieczeństwa i terminy oddawania sprawozdań.</p>",
                    url = "https://platforma.polsl.pl/rau/mod/resource/view.php?id=501",
                    file_name = "Regulamin_Lab_2026.pdf",
                    file_url = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/1/Regulamin_Lab_2026.pdf",
                    file_size = 584704L,
                    mime_type = "application/pdf",
                    fetched_at = nowMs,
                )

                db.moodleQueries.upsertMoodleGrade(
                    id = "rau:10:1",
                    instance_id = "rau",
                    course_id = 10L,
                    course_name = "Algorytmy i Struktury Danych",
                    item_name = "Kolokwium I",
                    grade_formatted = "18,50",
                    grade_raw = 18.5,
                    grade_max = 20.0,
                    percentage = "92,50 %",
                    feedback = "Bardzo dobra implementacja algorytmu Dijkstry",
                    fetched_at = nowMs,
                )
                db.moodleQueries.upsertMoodleGrade(
                    id = "rau:10:total",
                    instance_id = "rau",
                    course_id = 10L,
                    course_name = "Algorytmy i Struktury Danych",
                    item_name = "Suma w kursie",
                    grade_formatted = "91,00",
                    grade_raw = 91.0,
                    grade_max = 100.0,
                    percentage = "91,00 %",
                    feedback = null,
                    fetched_at = nowMs,
                )
                db.moodleQueries.upsertMoodleGrade(
                    id = "rau:11:1",
                    instance_id = "rau",
                    course_id = 11L,
                    course_name = "Bazy Danych i Hurtownie",
                    item_name = "Projekt ER",
                    grade_formatted = "24,00",
                    grade_raw = 24.0,
                    grade_max = 25.0,
                    percentage = "96,00 %",
                    feedback = null,
                    fetched_at = nowMs,
                )
                db.moodleQueries.upsertMoodleGrade(
                    id = "sjo:20:1",
                    instance_id = "sjo",
                    course_id = 20L,
                    course_name = "Język Angielski B2+",
                    item_name = "Suma w kursie",
                    grade_formatted = "88,00",
                    grade_raw = 88.0,
                    grade_max = 100.0,
                    percentage = "88,00 %",
                    feedback = null,
                    fetched_at = nowMs,
                )
            }

            db.moodleQueries.upsertMoodleAssignment(
                id = "rau:assign:1",
                instance_id = "rau",
                course_id = 10L,
                course_name = "Algorytmy i Struktury Danych",
                assignment_id = 1L,
                name = "Lab 5: Grafy i najkrótsze ścieżki",
                description = "Implementacja algorytmu Dijkstry oraz przeszukiwania BFS/DFS.",
                due_epoch_ms = nowMs + 14L * 3_600_000L,
                cutoff_epoch_ms = null,
                submitted = 0L,
                url = "https://platforma.polsl.pl/rau/mod/assign/view.php?id=1",
                source = "assign",
                fetched_at = nowMs,
            )
            db.moodleQueries.upsertMoodleAssignment(
                id = "rau:assign:2",
                instance_id = "rau",
                course_id = 11L,
                course_name = "Bazy Danych i Hurtownie",
                assignment_id = 2L,
                name = "Projekt ER: Schemat relacyjny",
                description = "Diagram związków encji oraz skrypt DDL PostgreSQL.",
                due_epoch_ms = nowMs + 3L * 86_400_000L,
                cutoff_epoch_ms = null,
                submitted = 0L,
                url = "https://platforma.polsl.pl/rau/mod/assign/view.php?id=2",
                source = "assign",
                fetched_at = nowMs,
            )
            db.moodleQueries.upsertMoodleAssignment(
                id = "sjo:assign:3",
                instance_id = "sjo",
                course_id = 20L,
                course_name = "Język Angielski B2+",
                assignment_id = 3L,
                name = "Technical Essay: AI Ethics",
                description = "Short 400-word essay on responsible engineering.",
                due_epoch_ms = nowMs + 6L * 86_400_000L,
                cutoff_epoch_ms = null,
                submitted = 0L,
                url = "https://platforma.polsl.pl/sjo/mod/assign/view.php?id=3",
                source = "assign",
                fetched_at = nowMs,
            )
            db.moodleQueries.upsertMoodleAssignment(
                id = "rau:assign:4",
                instance_id = "rau",
                course_id = 10L,
                course_name = "Algorytmy i Struktury Danych",
                assignment_id = 4L,
                name = "Lab 4: Drzewa AVL",
                description = "Oddane zadanie z rotacji drzew.",
                due_epoch_ms = nowMs + 9L * 86_400_000L,
                cutoff_epoch_ms = null,
                submitted = 1L,
                url = "https://platforma.polsl.pl/rau/mod/assign/view.php?id=4",
                source = "assign",
                fetched_at = nowMs,
            )

            db.settingQueries.upsertSetting(PolslHubViewModel.KEY_USOS_USER_NAME, "Jan Kowalski")

            if (outputDir != null) {
                db.settingQueries.upsertSetting(AppContainer.KEY_LAST_LIGHT_SYNC_AT, (nowMs - 48L * 60_000L).toString())
                db.settingQueries.upsertSetting(AppContainer.KEY_LAST_FULL_SYNC_AT, (nowMs - 5L * 3_600_000L).toString())
                db.settingQueries.upsertSetting(AppContainer.KEY_LAST_BG_SYNC_FAILED, "false")
                db.mailQueries.upsertMailMessage(
                    id = "mail_1",
                    folder = "inbox",
                    subject = "Harmonogram sesji egzaminacyjnej — semestr zimowy 2026/2027",
                    sender_name = "Dziekanat Wydziału AEiI",
                    sender_email = "dziekanat.aeii@polsl.pl",
                    preview = "Szanowni Studenci, w załączniku przekazujemy zatwierdzony harmonogram sesji egzaminacyjnej...",
                    body_text = """
                        Szanowni Studenci,

                        W załączniku przekazujemy zatwierdzony harmonogram sesji egzaminacyjnej na Wydziale Automatyki, Elektroniki i Informatyki w semestrze zimowym 2026/2027.

                        Prosimy o sprawdzenie terminów egzaminów w systemie USOS oraz zgłaszanie ewentualnych kolizji najpóźniej do piątku 12 grudnia.

                        Z poważaniem,
                        Dziekanat Wydziału AEiI Politechniki Śląskiej
                        ul. Akademicka 16, Gliwice
                    """.trimIndent(),
                    received_epoch_ms = nowMs - 42L * 60_000L,
                    is_read = 0L,
                    has_attachments = 1L,
                    web_link = "https://outlook.office.com/mail/id/mail_1",
                    importance = "high",
                    fetched_at = nowMs,
                )
                db.mailQueries.upsertMailMessage(
                    id = "mail_2",
                    folder = "inbox",
                    subject = "Algorytmy i Struktury Danych — wyniki kolokwium I",
                    sender_name = "dr hab. inż. Marek Nowak",
                    sender_email = "marek.nowak@polsl.pl",
                    preview = "Dzień dobry, oceny z pierwszego kolokwium zostały wpisane na platformie Moodle...",
                    body_text = """
                        Dzień dobry,

                        Oceny z pierwszego kolokwium z przedmiotu Algorytmy i Struktury Danych zostały opublikowane na platformie Moodle.

                        Wgląd do prac będzie możliwy podczas najbliższych konsultacji we wtorek o 13:30 w sali 412.

                        Pozdrawiam,
                        Marek Nowak
                    """.trimIndent(),
                    received_epoch_ms = nowMs - 4L * 3_600_000L,
                    is_read = 0L,
                    has_attachments = 0L,
                    web_link = "https://outlook.office.com/mail/id/mail_2",
                    importance = "normal",
                    fetched_at = nowMs,
                )
                db.mailQueries.upsertMailMessage(
                    id = "mail_3",
                    folder = "inbox",
                    subject = "Przypomnienie o zbliżającym się terminie zwrotu książek",
                    sender_name = "Biblioteka Główna PŚ",
                    sender_email = "biblioteka@polsl.pl",
                    preview = "Informujemy, że za 3 dni upływa termin zwrotu wypożyczonej pozycji: Wprowadzenie do algorytmów...",
                    body_text = """
                        Szanowny Czytelniku,

                        Informujemy, że za 3 dni upływa termin zwrotu wypożyczonej pozycji:
                        - "Wprowadzenie do algorytmów" (T. H. Cormen)

                        Prolongaty można dokonać samodzielnie po zalogowaniu na konto czytelnika.

                        Biblioteka Główna Politechniki Śląskiej
                    """.trimIndent(),
                    received_epoch_ms = nowMs - 26L * 3_600_000L,
                    is_read = 1L,
                    has_attachments = 0L,
                    web_link = "https://outlook.office.com/mail/id/mail_3",
                    importance = "normal",
                    fetched_at = nowMs,
                )
            }

            val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val vm = PolslHubViewModel(
                container = container,
                clockMillis = { nowMs },
                externalScope = vmScope,
            )

            try {
                withTimeout(5_000L) {
                    vm.uiState.first {
                        it.plans.size == 2 &&
                            it.activePlanLessons.size >= 10 &&
                            it.moodleAssignments.size == 4 &&
                            it.moodleInstances.size == 2 &&
                            it.isUsosLoggedIn &&
                            (outputDir == null || (it.isOutlookLoggedIn && it.mailMessages.size == 3))
                    }
                }

                fun renderViewportScreens(
                    widthDp: Int,
                    heightDp: Int,
                    density: Float,
                    steps: List<Pair<String, suspend () -> Unit>>,
                ) {
                    val widthPx = (widthDp * density).toInt()
                    val heightPx = (heightDp * density).toInt()
                    val scene = ImageComposeScene(
                        width = widthPx,
                        height = heightPx,
                        density = Density(density),
                        coroutineContext = Dispatchers.Unconfined,
                        content = {
                            App(container = container, viewModelOverride = vm)
                        },
                    )
                    var nanoTime = 0L
                    try {
                        for ((fileName, prepare) in steps) {
                            runBlocking { prepare() }
                            // Jump ~0.6 s in a few frames so screen/period transitions finish before the snapshot.
                            repeat(3) {
                                scene.render(nanoTime)
                                nanoTime += 300_000_000L
                            }
                            val image = scene.render(nanoTime)
                            nanoTime += 16_000_000L
                            val pngBytes = image.encodeToData(EncodedImageFormat.PNG)?.bytes
                            assertTrue(pngBytes != null && pngBytes.isNotEmpty(), "PNG encoding failed for $fileName")
                            if (outputDir != null) {
                                File(outputDir, fileName).writeBytes(pngBytes)
                            }
                        }
                    } finally {
                        scene.close()
                    }
                }

                fun renderPhoneCoursesAndDeadlines() = renderViewportScreens(
                    widthDp = 412,
                    heightDp = 915,
                    density = 2f,
                    steps = listOf(
                        "phone_courses_list.png" to {
                            vm.setThemePreset(ThemePreset.OBSIDIAN)
                            vm.selectCourse(null)
                            vm.selectDestination(AppDestination.COURSES)
                        },
                        "phone_course_detail.png" to {
                            val c = vm.uiState.value.moodleCourses.firstOrNull { it.instanceId == "rau" && it.courseId == 10L }
                            vm.selectCourse(c)
                            withTimeout(2_000L) {
                                vm.uiState.first { !it.modulesByCourseKey["rau:10"].isNullOrEmpty() }
                            }
                        },
                        "phone_deadlines.png" to {
                            vm.selectCourse(null)
                            vm.selectDestination(AppDestination.DEADLINES)
                        },
                    ),
                )

                if (outputDir == null) {
                    // Fast smoke check during normal :composeApp:desktopTest covering schedule, notes, grades, settings & palette
                    renderViewportScreens(
                        widthDp = 1220,
                        heightDp = 820,
                        density = 1.5f,
                        steps = listOf(
                            "desktop_obsidian_week.png" to {
                                vm.setThemePreset(ThemePreset.OBSIDIAN)
                                vm.selectDestination(AppDestination.TIMETABLE)
                                vm.selectScheduleMode(ScheduleViewMode.WEEK)
                                vm.inspectLesson(null)
                            },
                            "desktop_notes.png" to {
                                vm.selectDestination(AppDestination.NOTES)
                            },
                            "desktop_grades_usos.png" to {
                                vm.selectDestination(AppDestination.GRADES)
                                vm.selectGradesTab(GradesTab.USOS)
                            },
                            "desktop_grades_tests.png" to {
                                vm.selectDestination(AppDestination.GRADES)
                                vm.selectGradesTab(GradesTab.TESTS)
                            },
                            "desktop_settings.png" to {
                                vm.selectDestination(AppDestination.SETTINGS)
                            },
                            "desktop_palette.png" to {
                                vm.openCommandPalette()
                            },
                        ),
                    )
                } else {
                    // Full v3 QA suite when POLSLHUB_QA_SCREENSHOT_DIR is set
                    renderViewportScreens(
                        widthDp = 412,
                        heightDp = 915,
                        density = 2f,
                        steps = listOf(
                            "phone_obsidian_schedule.png" to {
                                vm.setThemePreset(ThemePreset.OBSIDIAN)
                                vm.selectDestination(AppDestination.TIMETABLE)
                                vm.selectScheduleMode(ScheduleViewMode.DAY)
                            },
                            "phone_grades_usos.png" to {
                                vm.selectDestination(AppDestination.GRADES)
                                vm.selectGradesTab(GradesTab.USOS)
                            },
                            "phone_grades_tests.png" to {
                                vm.selectGradesTab(GradesTab.TESTS)
                            },
                            "phone_grades_moodle.png" to {
                                vm.selectGradesTab(GradesTab.MOODLE)
                            },
                        ),
                    )

                    // Mail (phone): redesigned inbox list + flat reader.
                    renderViewportScreens(
                        widthDp = 412,
                        heightDp = 915,
                        density = 2f,
                        steps = listOf(
                            "phone_mail_inbox.png" to {
                                vm.setThemePreset(ThemePreset.OBSIDIAN)
                                vm.selectMailMessage(null)
                                vm.selectDestination(AppDestination.MAIL)
                            },
                            "phone_mail_reader.png" to {
                                vm.selectMailMessage(vm.uiState.value.mailMessages.firstOrNull())
                            },
                        ),
                    )
                    vm.selectMailMessage(null)
                    renderPhoneCoursesAndDeadlines()
                    // Phone settings: normal viewport plus a tall one so the lower sections are visible.
                    renderViewportScreens(
                        widthDp = 412,
                        heightDp = 915,
                        density = 2f,
                        steps = listOf(
                            "phone_obsidian_settings.png" to {
                                vm.setThemePreset(ThemePreset.OBSIDIAN)
                                vm.selectDestination(AppDestination.SETTINGS)
                            },
                            "phone_light_settings.png" to {
                                vm.setThemePreset(ThemePreset.LIGHT)
                                vm.selectDestination(AppDestination.SETTINGS)
                            },
                        ),
                    )
                    renderViewportScreens(
                        widthDp = 412,
                        heightDp = 2900,
                        density = 1f,
                        steps = listOf(
                            "phone_obsidian_settings_tall.png" to {
                                vm.setThemePreset(ThemePreset.OBSIDIAN)
                                vm.selectDestination(AppDestination.SETTINGS)
                            },
                        ),
                    )
                    renderViewportScreens(
                        widthDp = 1220,
                        heightDp = 2000,
                        density = 1f,
                        steps = listOf(
                            "desktop_graphite_settings_tall.png" to {
                                vm.setThemePreset(ThemePreset.GRAPHITE)
                                vm.selectDestination(AppDestination.SETTINGS)
                            },
                        ),
                    )

                    renderViewportScreens(
                        widthDp = 1220,
                        heightDp = 820,
                        density = 1.5f,
                        steps = listOf(
                            "desktop_obsidian_week.png" to {
                                vm.setThemePreset(ThemePreset.OBSIDIAN)
                                vm.selectDestination(AppDestination.TIMETABLE)
                                vm.selectScheduleMode(ScheduleViewMode.WEEK)
                                vm.inspectLesson(null)
                            },
                            "desktop_graphite_settings.png" to {
                                vm.setThemePreset(ThemePreset.GRAPHITE)
                                vm.selectDestination(AppDestination.SETTINGS)
                            },
                            "desktop_obsidian_mail.png" to {
                                vm.setThemePreset(ThemePreset.OBSIDIAN)
                                vm.selectDestination(AppDestination.MAIL)
                                vm.selectMailMessage(vm.uiState.value.mailMessages.firstOrNull())
                            },
                            "desktop_courses_table.png" to {
                                vm.setThemePreset(ThemePreset.MIDNIGHT)
                                vm.selectDestination(AppDestination.COURSES)
                                val targetCourse = vm.uiState.value.moodleCourses.firstOrNull {
                                    it.instanceId == "rau" && it.courseId == 10L
                                } ?: MoodleCourse(
                                    id = "rau:10",
                                    instanceId = "rau",
                                    courseId = 10L,
                                    shortName = "ASD",
                                    fullName = "Algorytmy i Struktury Danych",
                                    visible = true,
                                    fetchedAtEpochMs = nowMs,
                                )
                                vm.selectCourse(targetCourse)
                                withTimeout(2_000L) {
                                    vm.uiState.first { !it.modulesByCourseKey["rau:10"].isNullOrEmpty() }
                                }
                            },
                            "desktop_grades_collapsible.png" to {
                                vm.setThemePreset(ThemePreset.OBSIDIAN)
                                vm.selectDestination(AppDestination.GRADES)
                                vm.selectGradesTab(GradesTab.MOODLE)
                                withTimeout(2_000L) {
                                    vm.uiState.first { it.moodleGrades.isNotEmpty() }
                                }
                            },
                        ),
                    )
                }
            } finally {
                vm.close()
                vmScope.cancel()
            }
        } finally {
            container.close()
        }
    }
}
