package pl.polslhub.demo

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import pl.polslhub.app.AppContainer
import pl.polslhub.db.PolslHubDatabase
import pl.polslhub.mail.OutlookAuthClient
import pl.polslhub.model.ChangeKind
import pl.polslhub.model.MoodleAssignmentSource
import pl.polslhub.model.NotificationHistoryStore
import pl.polslhub.moodle.MoodleRepository
import pl.polslhub.platform.NotificationChannelKind
import pl.polslhub.platform.SecretStore
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.usos.UsosOAuthClient

/**
 * Populates a dedicated demo [PolslHubDatabase] (and optional [InMemorySecretStore]) with rich,
 * realistic Polish student data for Politechnika Śląska (Informatyka, sem. 5), anchored to [nowMs]
 * so schedules, deadlines, mail, and history always look current.
 */
object DemoDataSeeder {

    const val DEMO_USER_NAME = "Jan Demo"
    const val DEMO_INDEX_NUMBER = "298765"
    const val DEMO_EMAIL = "jan.demo@student.polsl.pl"
    const val DEMO_INSTANCE_RAU = "rau"
    const val DEMO_INSTANCE_SJO = "sjo"

    private const val HOUR_MS = 3_600_000L
    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 86_400_000L
    const val SIMULATED_NOTIFICATION_ID_BASE = 2100

    fun isSimulatedNotificationId(id: Int): Boolean =
        id in SIMULATED_NOTIFICATION_ID_BASE until (SIMULATED_NOTIFICATION_ID_BASE + 100)

    data class SimulatedDemoNotification(
        val channel: NotificationChannelKind,
        val title: String,
        val body: String,
        val targetId: String? = null,
    )

    private data class TermLabel(val id: String, val name: String)

    private data class AcademicTerms(
        val current: TermLabel,
        val previous: TermLabel,
        val older: TermLabel,
    )

    private fun academicTermsFor(today: LocalDate): AcademicTerms {
        fun shortYear(y: Int): String = (y % 100).toString().padStart(2, '0')
        fun winter(startYear: Int): TermLabel {
            val span = "$startYear/${shortYear(startYear + 1)}"
            return TermLabel("$span-Z", "Semestr zimowy $span")
        }
        fun summer(startYear: Int): TermLabel {
            val span = "$startYear/${shortYear(startYear + 1)}"
            return TermLabel("$span-L", "Semestr letni $span")
        }
        return when {
            today.monthNumber >= 10 -> AcademicTerms(
                current = winter(today.year),
                previous = summer(today.year - 1),
                older = winter(today.year - 1),
            )
            today.monthNumber <= 2 -> AcademicTerms(
                current = winter(today.year - 1),
                previous = summer(today.year - 2),
                older = winter(today.year - 2),
            )
            else -> AcademicTerms(
                current = summer(today.year - 1),
                previous = winter(today.year - 1),
                older = summer(today.year - 2),
            )
        }
    }

    private fun atTimeMs(date: LocalDate, hour: Int, minute: Int): Long =
        date.atTime(hour, minute, 0).toInstant(DateTimeFormatters.WARSAW_TZ).toEpochMilliseconds()

    suspend fun seedCredentials(secretStore: SecretStore, nowMs: Long = DateTimeFormatters.nowMs()) {
        secretStore.put(UsosOAuthClient.KEY_ACCESS_TOKEN, "demo-usos-token")
        secretStore.put(UsosOAuthClient.KEY_ACCESS_SECRET, "demo-usos-secret")
        secretStore.put(MoodleRepository.tokenKey(DEMO_INSTANCE_RAU), "demo-moodle-rau-token")
        secretStore.put(MoodleRepository.tokenKey(DEMO_INSTANCE_SJO), "demo-moodle-sjo-token")
        secretStore.put(OutlookAuthClient.KEY_CLIENT_ID, "demo-client-id-0000")
        secretStore.put(OutlookAuthClient.KEY_ACCESS_TOKEN, "demo-outlook-access-token")
        secretStore.put(OutlookAuthClient.KEY_REFRESH_TOKEN, "demo-outlook-refresh-token")
        secretStore.put(OutlookAuthClient.KEY_EXPIRES_AT, (nowMs + 30 * DAY_MS).toString())
        secretStore.put(OutlookAuthClient.KEY_ACCOUNT_EMAIL, DEMO_EMAIL)
        secretStore.put(OutlookAuthClient.KEY_ACCOUNT_NAME, DEMO_USER_NAME)
    }

    /** Clears all demo tables and inserts a fresh, self-consistent snapshot relative to [nowMs]. */
    fun seedDatabase(
        database: PolslHubDatabase,
        nowMs: Long = DateTimeFormatters.nowMs(),
    ) {
        val today = DateTimeFormatters.today(nowMs)
        val monday = DateTimeFormatters.weekMonday(today)
        val terms = academicTermsFor(today)
        val syncedAt = nowMs - 14 * MINUTE_MS

        database.transaction {
            clearDemoTables(database)
            seedSettings(database, nowMs, syncedAt)
            seedPlansAndLessons(database, monday, syncedAt)
            seedChanges(database, nowMs)
            seedUsosGrades(database, today, terms, syncedAt)
            seedCrstests(database, today, terms.current, syncedAt)
            seedMoodle(database, today, syncedAt)
            seedMail(database, today, terms.current, nowMs, syncedAt)
            seedNotes(database, monday, nowMs, syncedAt)
        }

        // NotificationHistoryStore manages its own in-memory flow + settings key.
        val historyStore = NotificationHistoryStore(database)
        historyStore.clear()
        seedNotificationHistory(historyStore, nowMs)
    }

    private fun clearDemoTables(db: PolslHubDatabase) {
        db.planQueries.selectAllPlans().executeAsList().forEach { plan ->
            db.planQueries.deleteLessonsByPlan(plan.id)
            db.planQueries.deleteChangesByPlan(plan.id)
            db.planQueries.deletePlanById(plan.id)
        }
        db.usosGradeQueries.deleteAllUsosGrades()
        db.usosTestQueries.deleteAllTestNodes()
        db.moodleQueries.selectAllMoodleInstances().executeAsList().forEach { inst ->
            db.moodleQueries.deleteMoodleModulesByInstance(inst.id)
            db.moodleQueries.deleteMoodleGradesByInstance(inst.id)
            db.moodleQueries.deleteMoodleAssignmentsByInstance(inst.id)
            db.moodleQueries.deleteMoodleCoursesByInstance(inst.id)
            db.moodleQueries.deleteMoodleInstanceById(inst.id)
        }
        db.mailQueries.deleteAllMessages()
        db.noteQueries.selectAllNotesForSync().executeAsList().forEach { note ->
            db.noteQueries.hardDeleteNote(note.id)
        }
    }

    private fun seedSettings(db: PolslHubDatabase, nowMs: Long, syncedAt: Long) {
        db.settingQueries.upsertSetting(AppContainer.KEY_ONBOARDING_COMPLETED, "true")
        db.settingQueries.upsertSetting(PolslHubViewModel.KEY_USOS_USER_NAME, DEMO_USER_NAME)
        db.settingQueries.upsertSetting(AppContainer.KEY_LAST_LIGHT_SYNC_AT, syncedAt.toString())
        db.settingQueries.upsertSetting(AppContainer.KEY_LAST_FULL_SYNC_AT, (nowMs - 4 * HOUR_MS).toString())
        db.settingQueries.upsertSetting(AppContainer.KEY_LAST_BG_SYNC_FAILED, "false")
        db.settingQueries.upsertSetting(AppContainer.KEY_CRSTESTS_BASELINE_DONE, "true")
        db.settingQueries.upsertSetting(AppContainer.KEY_CRSTESTS_SCOPE_MISSING, "false")
    }

    private fun seedPlansAndLessons(db: PolslHubDatabase, currentMonday: LocalDate, syncedAt: Long) {
        db.planQueries.upsertPlan(
            id = "me",
            name = "Mój plan (INF sem. 5 · $DEMO_INDEX_NUMBER)",
            kind = "me",
            source = "me",
            is_active = 1L,
            last_synced_at = syncedAt,
        )
        db.planQueries.upsertPlan(
            id = "lecturer-kowalczyk",
            name = "dr hab. inż. Marek Kowalczyk",
            kind = "lecturer",
            source = "lecturer:demo-1",
            is_active = 0L,
            last_synced_at = syncedAt - 2 * HOUR_MS,
        )
        db.planQueries.upsertPlan(
            id = "room-cnt-a-414",
            name = "CNT A · sala 414",
            kind = "room",
            source = "room:demo-414",
            is_active = 0L,
            last_synced_at = syncedAt - 3 * HOUR_MS,
        )

        var lessonSeq = 1
        fun addLesson(
            planId: String,
            date: LocalDate,
            startH: Int,
            startM: Int,
            endH: Int,
            endM: Int,
            courseId: String,
            courseName: String,
            classType: String,
            groupNo: Long?,
            room: String,
            building: String,
            lecturers: String,
            idOverride: String? = null,
        ) {
            val id = idOverride ?: "demo-lesson-$planId-${lessonSeq++}"
            db.planQueries.upsertLesson(
                id = id,
                plan_id = planId,
                course_id = courseId,
                course_name = courseName,
                class_type = classType,
                group_no = groupNo,
                start_epoch_ms = atTimeMs(date, startH, startM),
                end_epoch_ms = atTimeMs(date, endH, endM),
                room = room,
                building = building,
                lecturers = lecturers,
                unit_id = "unit-$courseId-${classType.lowercase().take(3)}",
                fetched_at = syncedAt,
            )
        }

        // Generate 7 weeks around today (-3..+3). Weekends remain intentionally empty.
        for (weekOffset in -3..3) {
            val weekStart = currentMonday.plus(weekOffset * 7, DateTimeUnit.DAY)
            val mon = weekStart
            val tue = weekStart.plus(1, DateTimeUnit.DAY)
            val wed = weekStart.plus(2, DateTimeUnit.DAY)
            val thu = weekStart.plus(3, DateTimeUnit.DAY)
            val fri = weekStart.plus(4, DateTimeUnit.DAY)
            val isCurrentWeek = weekOffset == 0

            // Monday — busy morning, midday break, late lab
            addLesson(
                "me", mon, 8, 15, 9, 45, "INF-501", "Algorytmy i struktury danych 2", "Wykład", 1L,
                "A1", "CNT A", "dr hab. inż. Marek Kowalczyk",
                idOverride = if (isCurrentWeek) "demo-lesson-cur-aisd-w" else null,
            )
            addLesson(
                "me", mon, 10, 15, 11, 45, "INF-502", "Bazy danych", "Wykład", 1L,
                "414", "CNT A", "dr inż. Anna Nowak",
                idOverride = if (isCurrentWeek) "demo-lesson-cur-bd-w" else null,
            )
            addLesson(
                "me", mon, 13, 30, 15, 0, "INF-502", "Bazy danych", "Laboratorium", 3L,
                "Lab 12", "Wydział AEiI bud. A", "mgr inż. Jakub Mazur",
                idOverride = if (isCurrentWeek) "demo-lesson-cur-bd-l" else null,
            )
            addLesson(
                "me", mon, 15, 15, 16, 45, "INF-504", "Sieci komputerowe", "Ćwiczenia", 2L,
                "205", "CNT B", "dr inż. Tomasz Zieliński",
            )

            // Tuesday — includes one deliberate overlap (12:15–13:45) in every week around today
            addLesson(
                "me", tue, 8, 30, 10, 0, "INF-503", "Systemy operacyjne", "Wykład", 1L,
                "C2", "Wydział AEiI bud. A", "dr inż. Piotr Wiśniewski",
                idOverride = if (isCurrentWeek) "demo-lesson-cur-so-w" else null,
            )
            addLesson(
                "me", tue, 10, 15, 11, 45, "INF-505", "Inżynieria oprogramowania", "Wykład", 1L,
                "414", "CNT A", "dr hab. inż. Katarzyna Wójcik",
            )
            addLesson(
                "me", tue, 12, 15, 13, 45, "INF-501", "Algorytmy i struktury danych 2", "Laboratorium", 2L,
                "311", "Wydział AEiI bud. A", "dr hab. inż. Marek Kowalczyk",
            )
            if (isCurrentWeek || weekOffset == 1) {
                addLesson(
                    "me", tue, 12, 30, 14, 0, "MAT-204", "Matematyka dyskretna (konsultacje / odrabianie)", "Ćwiczenia", 1L,
                    "102", "MS", "dr Adam Lewandowski",
                )
            }
            addLesson(
                "me", tue, 14, 30, 16, 0, "SJO-501", "Język angielski techniczny B2", "Lektorat", 4L,
                "228", "K", "mgr Ewa Dąbrowska",
            )

            // Wednesday — noticeable free midday gap (10:00–14:15)
            addLesson(
                "me", wed, 8, 15, 9, 45, "INF-504", "Sieci komputerowe", "Wykład", 1L,
                "A2", "CNT A", "dr inż. Tomasz Zieliński",
                idOverride = if (isCurrentWeek) "demo-lesson-cur-sk-w" else null,
            )
            addLesson(
                "me", wed, 14, 15, 15, 45, "INF-503", "Systemy operacyjne", "Laboratorium", 3L,
                "Lab 08", "Wydział AEiI bud. A", "mgr inż. Karolina Lis",
                idOverride = if (isCurrentWeek) "demo-lesson-cur-so-l" else null,
            )
            addLesson(
                "me", wed, 16, 0, 17, 30, "INF-505", "Inżynieria oprogramowania", "Projekt", 5L,
                "304", "CNT B", "dr hab. inż. Katarzyna Wójcik",
                idOverride = if (isCurrentWeek) "demo-lesson-cur-io-p" else null,
            )

            // Thursday — one overlap (10:15–11:45) + cancelled lecture in current week
            addLesson(
                "me", thu, 10, 15, 11, 45, "INF-506",
                if (isCurrentWeek) "Grafika komputerowa [ODWOŁANE]" else "Grafika komputerowa",
                if (isCurrentWeek) "Wykład (odwołany)" else "Wykład",
                1L, "414", "CNT A", "dr inż. Michał Kamiński",
                idOverride = if (isCurrentWeek) "demo-lesson-cur-gk-cancelled" else null,
            )
            if (isCurrentWeek) {
                addLesson(
                    "me", thu, 10, 45, 12, 15, "INF-504", "Sieci komputerowe (lab. zastępcze)", "Laboratorium", 1L,
                    "Lab 14", "Wydział AEiI bud. A", "dr inż. Tomasz Zieliński",
                )
            }
            addLesson(
                "me", thu, 12, 45, 14, 15, "MAT-204", "Matematyka dyskretna", "Ćwiczenia", 2L,
                "108", "MS", "dr Adam Lewandowski",
            )
            addLesson(
                "me", thu, 14, 30, 16, 0, "INF-506", "Grafika komputerowa", "Laboratorium", 2L,
                "Lab 03", "CNT B", "dr inż. Michał Kamiński",
            )

            // Friday — lighter day, free afternoon
            addLesson(
                "me", fri, 8, 15, 9, 45, "INF-505", "Inżynieria oprogramowania", "Projekt", 5L,
                "304", "CNT B", "dr hab. inż. Katarzyna Wójcik",
            )
            addLesson(
                "me", fri, 10, 15, 11, 45, "INF-502", "Bazy danych", "Ćwiczenia", 3L,
                "212", "Wydział AEiI bud. A", "dr inż. Anna Nowak",
            )
            addLesson(
                "me", fri, 12, 0, 13, 30, "SJO-501", "Język angielski techniczny B2", "Lektorat", 4L,
                "228", "K", "mgr Ewa Dąbrowska",
            )

            // Secondary lecturer plan (subset around current week)
            if (weekOffset in -1..1) {
                addLesson(
                    "lecturer-kowalczyk", mon, 8, 15, 9, 45, "INF-501", "Algorytmy i struktury danych 2", "Wykład", 1L,
                    "A1", "CNT A", "dr hab. inż. Marek Kowalczyk",
                )
                addLesson(
                    "lecturer-kowalczyk", tue, 12, 15, 13, 45, "INF-501", "Algorytmy i struktury danych 2", "Laboratorium", 2L,
                    "311", "Wydział AEiI bud. A", "dr hab. inż. Marek Kowalczyk",
                )
                addLesson(
                    "lecturer-kowalczyk", thu, 8, 15, 9, 45, "INF-302", "Wstęp do algorytmiki", "Wykład", 1L,
                    "A1", "CNT A", "dr hab. inż. Marek Kowalczyk",
                )
                // Secondary room plan (CNT A · 414)
                addLesson(
                    "room-cnt-a-414", mon, 10, 15, 11, 45, "INF-502", "Bazy danych", "Wykład", 1L,
                    "414", "CNT A", "dr inż. Anna Nowak",
                )
                addLesson(
                    "room-cnt-a-414", tue, 10, 15, 11, 45, "INF-505", "Inżynieria oprogramowania", "Wykład", 1L,
                    "414", "CNT A", "dr hab. inż. Katarzyna Wójcik",
                )
                addLesson(
                    "room-cnt-a-414", wed, 12, 15, 13, 45, "INF-410", "Architektura komputerów", "Wykład", 1L,
                    "414", "CNT A", "dr inż. Rafał Szymański",
                )
            }
        }
    }

    private fun seedChanges(db: PolslHubDatabase, nowMs: Long) {
        val rows = listOf(
            Triple(ChangeKind.REMOVED, "Odwołane: Grafika komputerowa (czw. 10:15, CNT A 414) — choroba prowadzącego", false) to (nowMs - 40 * MINUTE_MS),
            Triple(ChangeKind.ROOM, "Zmiana sali: Bazy danych (pon. 10:15) przeniesione z 301 → 414 (CNT A)", false) to (nowMs - 5 * HOUR_MS),
            Triple(ChangeKind.MOVED, "Przesunięte: Systemy operacyjne lab. z 12:15 na 14:15 (śr.)", true) to (nowMs - 1 * DAY_MS),
            Triple(ChangeKind.ADDED, "Dodano: Sieci komputerowe (lab. zastępcze, czw. 10:45, Lab 14)", true) to (nowMs - 2 * DAY_MS),
            Triple(ChangeKind.MOVED, "Zmiana grupy: Język angielski techniczny B2 (pt. 12:00, K 228)", true) to (nowMs - 5 * DAY_MS),
        )
        rows.forEach { (triple, detectedAt) ->
            val (kind, summary, seen) = triple
            db.planQueries.insertPlanChange(
                plan_id = "me",
                kind = kind.dbValue,
                summary = summary,
                before_json = null,
                after_json = null,
                detected_at = detectedAt,
                seen = if (seen) 1L else 0L,
            )
        }
    }

    private fun seedUsosGrades(db: PolslHubDatabase, today: LocalDate, terms: AcademicTerms, syncedAt: Long) {
        data class GradeSeed(
            val id: String,
            val termId: String,
            val termName: String,
            val courseId: String,
            val courseName: String,
            val session: Long,
            val symbol: String,
            val desc: String,
            val passes: Boolean,
            val comment: String?,
            val daysAgo: Int,
            val isNew: Boolean,
            val ects: Double,
        )

        val cur = terms.current
        val prev = terms.previous
        val old = terms.older
        val grades = listOf(
            // Current term — mixed + 2 new
            GradeSeed("g-1", cur.id, cur.name, "INF-501", "Algorytmy i struktury danych 2", 1, "5.0", "bardzo dobry", true, "Świetny projekt z algorytmów grafowych", 1, true, 5.0),
            GradeSeed("g-2", cur.id, cur.name, "INF-502", "Bazy danych", 1, "4.5", "dobry plus", true, null, 2, true, 4.0),
            GradeSeed("g-3", cur.id, cur.name, "INF-503", "Systemy operacyjne", 1, "2.0", "niedostateczny", false, "Do poprawy część praktyczna z wątków POSIX", 10, false, 5.0),
            GradeSeed("g-4", cur.id, cur.name, "INF-503", "Systemy operacyjne", 2, "4.0", "dobry", true, "Poprawka zaliczona w II terminie", 4, false, 5.0),
            GradeSeed("g-5", cur.id, cur.name, "SJO-501", "Język angielski techniczny B2", 1, "4.5", "dobry plus", true, null, 7, false, 2.0),
            // Previous term
            GradeSeed("g-6", prev.id, prev.name, "INF-401", "Programowanie obiektowe", 1, "5.0", "bardzo dobry", true, null, 160, false, 5.0),
            GradeSeed("g-7", prev.id, prev.name, "INF-402", "Architektura komputerów", 1, "3.5", "dostateczny plus", true, null, 164, false, 4.0),
            GradeSeed("g-8", prev.id, prev.name, "INF-403", "Matematyka stosowana", 1, "2.0", "niedostateczny", false, "Brak zaliczenia kolokwium z transformaty Laplace'a", 172, false, 5.0),
            GradeSeed("g-9", prev.id, prev.name, "INF-403", "Matematyka stosowana", 2, "3.0", "dostateczny", true, "Zaliczenie poprawkowe", 150, false, 5.0),
            GradeSeed("g-10", prev.id, prev.name, "INF-404", "Teoria sygnałów", 1, "4.0", "dobry", true, null, 168, false, 4.0),
            // Older term
            GradeSeed("g-11", old.id, old.name, "INF-301", "Algorytmy i struktury danych 1", 1, "4.5", "dobry plus", true, null, 310, false, 5.0),
            GradeSeed("g-12", old.id, old.name, "MAT-101", "Analiza matematyczna", 1, "3.5", "dostateczny plus", true, null, 315, false, 6.0),
            GradeSeed("g-13", old.id, old.name, "FIZ-101", "Fizyka ogólna", 1, "4.0", "dobry", true, null, 320, false, 4.0),
        )

        grades.forEach { g ->
            val modified = today.minus(g.daysAgo, DateTimeUnit.DAY).toString()
            db.usosGradeQueries.upsertUsosGrade(
                id = g.id,
                term_id = g.termId,
                term_name = g.termName,
                course_id = g.courseId,
                course_name = g.courseName,
                exam_session_number = g.session,
                value_symbol = g.symbol,
                value_description = g.desc,
                passes = if (g.passes) 1L else 0L,
                comment = g.comment,
                date_modified = modified,
                is_new = if (g.isNew) 1L else 0L,
                fetched_at = syncedAt,
                ects = g.ects,
            )
        }
    }

    private fun seedCrstests(db: PolslHubDatabase, today: LocalDate, currentTerm: TermLabel, syncedAt: Long) {
        data class NodeSeed(
            val id: String,
            val rootId: String,
            val courseId: String,
            val courseName: String,
            val parentId: String?,
            val order: Long,
            val name: String,
            val type: String,
            val points: Double? = null,
            val maxPoints: Double? = null,
            val grade: String? = null,
            val comment: String? = null,
            val daysAgo: Int = 3,
        )

        val nodes = listOf(
            // Tree 1: Algorytmy i struktury danych 2 (nested folders!)
            NodeSeed("t-aisd", "t-aisd", "INF-501", "Algorytmy i struktury danych 2", null, 0, "Algorytmy i struktury danych 2 — sem. 5", "root", 86.5, 100.0, "5.0"),
            NodeSeed("t-aisd-lab", "t-aisd", "INF-501", "Algorytmy i struktury danych 2", "t-aisd", 1, "Laboratoria", "folder", 38.5, 40.0),
            NodeSeed("t-aisd-lab-1", "t-aisd", "INF-501", "Algorytmy i struktury danych 2", "t-aisd-lab", 2, "Lab 1: Grafy i DFS/BFS", "task", 10.0, 10.0, comment = "Kompletny kod i testy"),
            NodeSeed("t-aisd-lab-2", "t-aisd", "INF-501", "Algorytmy i struktury danych 2", "t-aisd-lab", 3, "Lab 2: Algorytm Dijkstry", "task", 9.5, 10.0, comment = "Drobna uwaga do złożoności kopca"),
            NodeSeed("t-aisd-lab-3", "t-aisd", "INF-501", "Algorytmy i struktury danych 2", "t-aisd-lab", 4, "Lab 3: Programowanie dynamiczne", "task", 10.0, 10.0),
            NodeSeed("t-aisd-lab-4", "t-aisd", "INF-501", "Algorytmy i struktury danych 2", "t-aisd-lab", 5, "Lab 4: Przepływy w sieciach", "task", 9.0, 10.0, daysAgo = 1),
            NodeSeed("t-aisd-kol", "t-aisd", "INF-501", "Algorytmy i struktury danych 2", "t-aisd", 6, "Kolokwia", "folder", 48.0, 60.0),
            NodeSeed("t-aisd-kol-1", "t-aisd", "INF-501", "Algorytmy i struktury danych 2", "t-aisd-kol", 7, "Kolokwium 1 — struktury drzewiaste", "task", 25.0, 30.0),
            NodeSeed("t-aisd-kol-2", "t-aisd", "INF-501", "Algorytmy i struktury danych 2", "t-aisd-kol", 8, "Kolokwium 2 — algorytmy NP-trudne", "task", 23.0, 30.0, daysAgo = 0),
            NodeSeed("t-aisd-end", "t-aisd", "INF-501", "Algorytmy i struktury danych 2", "t-aisd", 9, "Ocena końcowa", "grade", grade = "5.0", daysAgo = 1),

            // Tree 2: Sieci komputerowe
            NodeSeed("t-sk", "t-sk", "INF-504", "Sieci komputerowe", null, 0, "Sieci komputerowe — lab i wykład", "root", 41.0, 60.0),
            NodeSeed("t-sk-f1", "t-sk", "INF-504", "Sieci komputerowe", "t-sk", 1, "Konfiguracja Cisco Packet Tracer", "folder", 26.0, 30.0),
            NodeSeed("t-sk-t1", "t-sk", "INF-504", "Sieci komputerowe", "t-sk-f1", 2, "Zadanie 1: VLAN i trunking", "task", 14.0, 15.0),
            NodeSeed("t-sk-t2", "t-sk", "INF-504", "Sieci komputerowe", "t-sk-f1", 3, "Zadanie 2: Routing OSPF", "task", 12.0, 15.0, comment = "Poprawić trasę domyślną na R2"),
            NodeSeed("t-sk-f2", "t-sk", "INF-504", "Sieci komputerowe", "t-sk", 4, "Wejściówki", "folder", 15.0, 30.0),
            NodeSeed("t-sk-w1", "t-sk", "INF-504", "Sieci komputerowe", "t-sk-f2", 5, "Wejściówka 1 — model ISO/OSI", "task", 8.0, 10.0),
            NodeSeed("t-sk-w2", "t-sk", "INF-504", "Sieci komputerowe", "t-sk-f2", 6, "Wejściówka 2 — adresacja IPv4/CIDR", "task", 7.0, 10.0),
            NodeSeed("t-sk-w3", "t-sk", "INF-504", "Sieci komputerowe", "t-sk-f2", 7, "Wejściówka 3 — TCP/UDP", "task", null, 10.0, comment = "Oczekuje na sprawdzenie"),

            // Tree 3: Bazy danych
            NodeSeed("t-bd", "t-bd", "INF-502", "Bazy danych", null, 0, "Bazy danych — SQL i projekt", "root", 78.0, 100.0, "4.5"),
            NodeSeed("t-bd-sql", "t-bd", "INF-502", "Bazy danych", "t-bd", 1, "Sprawdzian SQL (PostgreSQL)", "task", 27.0, 30.0, daysAgo = 2),
            NodeSeed("t-bd-proj", "t-bd", "INF-502", "Bazy danych", "t-bd", 2, "Projekt bazy danych", "folder", 51.0, 70.0),
            NodeSeed("t-bd-erd", "t-bd", "INF-502", "Bazy danych", "t-bd-proj", 3, "Etap 1: Diagram ERD i normalizacja 3NF", "task", 20.0, 20.0),
            NodeSeed("t-bd-impl", "t-bd", "INF-502", "Bazy danych", "t-bd-proj", 4, "Etap 2: Implementacja i indeksy", "task", 31.0, 50.0, comment = "Brakuje testów wydajnościowych EXPLAIN ANALYZE"),
        )

        nodes.forEach { n ->
            db.usosTestQueries.upsertTestNode(
                id = n.id,
                root_id = n.rootId,
                term_id = currentTerm.id,
                term_name = currentTerm.name,
                course_id = n.courseId,
                course_name = n.courseName,
                parent_id = n.parentId,
                node_order = n.order,
                name = n.name,
                node_type = n.type,
                points = n.points,
                max_points = n.maxPoints,
                grade_symbol = n.grade,
                comment = n.comment,
                last_changed = today.minus(n.daysAgo, DateTimeUnit.DAY).toString(),
                fetched_at = syncedAt,
            )
        }
    }

    private fun seedMoodle(db: PolslHubDatabase, today: LocalDate, syncedAt: Long) {
        db.moodleQueries.upsertMoodleInstance(
            id = DEMO_INSTANCE_RAU,
            slug = "rau",
            display_name = "Wydział AEiI (rau)",
            base_url = "https://platforma.polsl.pl/rau",
            user_id = 10421L,
            full_name = DEMO_USER_NAME,
            username = "jdemo",
            last_synced_at = syncedAt,
        )
        db.moodleQueries.upsertMoodleInstance(
            id = DEMO_INSTANCE_SJO,
            slug = "sjo",
            display_name = "Studium Języków Obcych",
            base_url = "https://platforma.polsl.pl/sjo",
            user_id = 8841L,
            full_name = DEMO_USER_NAME,
            username = "jdemo",
            last_synced_at = syncedAt - 18 * MINUTE_MS,
        )

        data class CourseSeed(val inst: String, val cid: Long, val short: String, val full: String)
        val courses = listOf(
            CourseSeed(DEMO_INSTANCE_RAU, 101L, "INF-501", "Algorytmy i struktury danych 2"),
            CourseSeed(DEMO_INSTANCE_RAU, 102L, "INF-502", "Bazy danych"),
            CourseSeed(DEMO_INSTANCE_RAU, 103L, "INF-503", "Systemy operacyjne"),
            CourseSeed(DEMO_INSTANCE_RAU, 104L, "INF-504", "Sieci komputerowe"),
            CourseSeed(DEMO_INSTANCE_RAU, 105L, "INF-505", "Inżynieria oprogramowania"),
            CourseSeed(DEMO_INSTANCE_SJO, 201L, "SJO-501", "Język angielski techniczny B2"),
        )
        courses.forEach { c ->
            db.moodleQueries.upsertMoodleCourse(
                id = "${c.inst}:${c.cid}",
                instance_id = c.inst,
                course_id = c.cid,
                short_name = c.short,
                full_name = c.full,
                visible = 1L,
                fetched_at = syncedAt,
            )
        }

        // Rich course sections & downloadable PDFs (served locally by DemoOfflineHttpEngine!)
        fun addModule(
            inst: String,
            cid: Long,
            secId: Long,
            secName: String,
            secPos: Long,
            modId: Long,
            name: String,
            type: String,
            desc: String? = null,
            url: String? = null,
            fileName: String? = null,
            fileUrl: String? = null,
            fileSize: Long? = null,
            mime: String? = null,
        ) {
            db.moodleQueries.upsertMoodleCourseModule(
                id = "$inst:$cid:$modId",
                instance_id = inst,
                course_id = cid,
                section_id = secId,
                section_name = secName,
                section_position = secPos,
                module_id = modId,
                module_name = name,
                mod_type = type,
                description = desc,
                url = url,
                file_name = fileName,
                file_url = fileUrl,
                file_size = fileSize,
                mime_type = mime,
                fetched_at = syncedAt,
            )
        }

        val pdfMime = "application/pdf"
        addModule(
            DEMO_INSTANCE_RAU, 101L, 1, "Informacje ogólne", 0, 1001,
            "Sylabus i zasady zaliczenia", "resource",
            desc = "Aktualny regulamin przedmiotu oraz wagi ocen na semestr zimowy.",
            fileName = "sylabus_aisd2.pdf",
            fileUrl = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/1001/mod_resource/content/1/sylabus_aisd2.pdf",
            fileSize = 245_120L,
            mime = pdfMime,
        )
        addModule(
            DEMO_INSTANCE_RAU, 101L, 1, "Informacje ogólne", 0, 1002,
            "Repozytorium przykładów w C++", "url",
            desc = "Zbiór przykładów algorytmów grafowych omawianych na wykładzie.",
            url = "https://platforma.polsl.pl/rau/course/view.php?id=101",
        )
        addModule(
            DEMO_INSTANCE_RAU, 101L, 2, "Algorytmy grafowe", 1, 1003,
            "Wykład 4 — Najkrótsze ścieżki (Dijkstra, Bellman-Ford)", "resource",
            fileName = "wyklad_04_grafy.pdf",
            fileUrl = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/1003/mod_resource/content/1/wyklad_04_grafy.pdf",
            fileSize = 1_420_800L,
            mime = pdfMime,
        )
        addModule(
            DEMO_INSTANCE_RAU, 101L, 2, "Algorytmy grafowe", 1, 1004,
            "Instrukcja do laboratorium 4", "assign",
            desc = "Należy zaimplementować algorytm Edmondsa-Karpa oraz załączyć raport z pomiarów czasu.",
            url = "https://platforma.polsl.pl/rau/mod/assign/view.php?id=1004",
        )

        addModule(
            DEMO_INSTANCE_RAU, 102L, 1, "Wprowadzenie i model ERD", 0, 2001,
            "Normalizacja baz danych (1NF–BCNF)", "resource",
            fileName = "bazy_normalizacja.pdf",
            fileUrl = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/2001/mod_resource/content/1/bazy_normalizacja.pdf",
            fileSize = 812_040L,
            mime = pdfMime,
        )
        addModule(
            DEMO_INSTANCE_RAU, 102L, 2, "Optymalizacja zapytań SQL", 1, 2002,
            "Indeksy B-tree i plany wykonania EXPLAIN ANALYZE", "resource",
            fileName = "bazy_indeksy_btree.pdf",
            fileUrl = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/2002/mod_resource/content/1/bazy_indeksy_btree.pdf",
            fileSize = 640_512L,
            mime = pdfMime,
        )

        addModule(
            DEMO_INSTANCE_RAU, 103L, 1, "Procesy i wątki", 0, 3001,
            "Synchronizacja wątków i zakleszczenia", "resource",
            fileName = "so_synchronizacja.pdf",
            fileUrl = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/3001/mod_resource/content/1/so_synchronizacja.pdf",
            fileSize = 980_220L,
            mime = pdfMime,
        )
        addModule(
            DEMO_INSTANCE_RAU, 104L, 1, "Warstwa sieciowa i transportowa", 0, 4001,
            "Scenariusz laboratorium: OSPF", "resource",
            fileName = "sieci_lab_ospf.pdf",
            fileUrl = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/4001/mod_resource/content/1/sieci_lab_ospf.pdf",
            fileSize = 510_400L,
            mime = pdfMime,
        )
        addModule(
            DEMO_INSTANCE_RAU, 105L, 1, "Scrum i dokumentacja", 0, 5001,
            "Szablon specyfikacji wymagań SRS", "resource",
            fileName = "szablon_srs.pdf",
            fileUrl = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/5001/mod_resource/content/1/szablon_srs.pdf",
            fileSize = 315_900L,
            mime = pdfMime,
        )
        addModule(
            DEMO_INSTANCE_SJO, 201L, 1, "Technical Reading & Writing", 0, 6001,
            "Glossary: Cloud & Distributed Systems", "resource",
            fileName = "english_b2_glossary.pdf",
            fileUrl = "https://platforma.polsl.pl/sjo/webservice/pluginfile.php/6001/mod_resource/content/1/english_b2_glossary.pdf",
            fileSize = 188_416L,
            mime = pdfMime,
        )

        // Assignments: overdue, today, in 2 days, next week, and submitted
        data class AssignSeed(
            val id: String,
            val inst: String,
            val cid: Long,
            val cName: String,
            val name: String,
            val desc: String,
            val dueMs: Long,
            val submitted: Boolean,
        )
        val assignments = listOf(
            AssignSeed(
                "a-overdue", DEMO_INSTANCE_RAU, 103L, "Systemy operacyjne",
                "Sprawozdanie: Problem ucztujących filozofów",
                "Rozwiązanie bez zakleszczeń i zagłodzenia w C (pthread). Dołącz plik źródłowy i krótki raport.",
                atTimeMs(today.minus(2, DateTimeUnit.DAY), 23, 59),
                submitted = false,
            ),
            AssignSeed(
                "a-today", DEMO_INSTANCE_RAU, 104L, "Sieci komputerowe",
                "Konfiguracja routingu OSPF (Packet Tracer)",
                "Prześlij plik .pkt oraz zrzuty tabeli routingu z routerów R1, R2 i R3.",
                atTimeMs(today, 23, 59),
                submitted = false,
            ),
            AssignSeed(
                "a-2days", DEMO_INSTANCE_RAU, 102L, "Bazy danych",
                "Optymalizacja zapytań SQL — etap 2",
                "Porównaj plany wykonania EXPLAIN ANALYZE przed i po dodaniu indeksów częściowych.",
                atTimeMs(today.plus(2, DateTimeUnit.DAY), 20, 0),
                submitted = false,
            ),
            AssignSeed(
                "a-nextweek", DEMO_INSTANCE_RAU, 105L, "Inżynieria oprogramowania",
                "Dokumentacja Sprintu 3 + diagram sekwencji",
                "Zaktualizuj backlog, dołącz retrospektywę i diagram sekwencji procesu logowania.",
                atTimeMs(today.plus(7, DateTimeUnit.DAY), 23, 59),
                submitted = false,
            ),
            AssignSeed(
                "a-10days", DEMO_INSTANCE_SJO, 201L, "Język angielski techniczny B2",
                "Abstract of an Engineering Paper (250 words)",
                "Write a concise technical abstract summarizing your semester project.",
                atTimeMs(today.plus(10, DateTimeUnit.DAY), 18, 0),
                submitted = false,
            ),
            AssignSeed(
                "a-sub-1", DEMO_INSTANCE_RAU, 101L, "Algorytmy i struktury danych 2",
                "Lab 4: Przepływy maksymalne w sieciach",
                "Oddane w terminie — ocenione na 9/10 pkt.",
                atTimeMs(today.minus(1, DateTimeUnit.DAY), 23, 59),
                submitted = true,
            ),
            AssignSeed(
                "a-sub-2", DEMO_INSTANCE_RAU, 102L, "Bazy danych",
                "Etap 1: Diagram ERD i normalizacja",
                "Oddane i zaakceptowane bez poprawek.",
                atTimeMs(today.minus(5, DateTimeUnit.DAY), 23, 59),
                submitted = true,
            ),
        )
        assignments.forEachIndexed { idx, a ->
            db.moodleQueries.upsertMoodleAssignment(
                id = a.id,
                instance_id = a.inst,
                course_id = a.cid,
                course_name = a.cName,
                assignment_id = (7000 + idx).toLong(),
                name = a.name,
                description = a.desc,
                due_epoch_ms = a.dueMs,
                cutoff_epoch_ms = a.dueMs + 2 * DAY_MS,
                submitted = if (a.submitted) 1L else 0L,
                url = "https://platforma.polsl.pl/${a.inst}/mod/assign/view.php?id=${7000 + idx}",
                source = MoodleAssignmentSource.ASSIGN.dbValue,
                fetched_at = syncedAt,
            )
        }

        // Moodle grades
        data class MoodleGradeSeed(
            val id: String,
            val inst: String,
            val cid: Long,
            val cName: String,
            val item: String,
            val raw: Double,
            val max: Double,
            val pct: String,
            val feedback: String?,
        )
        val moodleGrades = listOf(
            MoodleGradeSeed("mg-1", DEMO_INSTANCE_RAU, 101L, "Algorytmy i struktury danych 2", "Lab 4: Przepływy w sieciach", 9.0, 10.0, "90,0%", "Bardzo dobra implementacja grafu rezydualnego."),
            MoodleGradeSeed("mg-2", DEMO_INSTANCE_RAU, 101L, "Algorytmy i struktury danych 2", "Quiz: Drzewa czerwono-czarne", 18.0, 20.0, "90,0%", null),
            MoodleGradeSeed("mg-3", DEMO_INSTANCE_RAU, 102L, "Bazy danych", "Projekt — etap 1 (ERD)", 20.0, 20.0, "100,0%", "Poprawna dekompozycja do 3NF."),
            MoodleGradeSeed("mg-4", DEMO_INSTANCE_RAU, 102L, "Bazy danych", "Test: Indeksy i transakcje", 14.5, 20.0, "72,5%", "Warto powtórzyć poziomy izolacji transakcji."),
            MoodleGradeSeed("mg-5", DEMO_INSTANCE_RAU, 104L, "Sieci komputerowe", "Zadanie 1: VLAN i trunking", 14.0, 15.0, "93,3%", null),
            MoodleGradeSeed("mg-6", DEMO_INSTANCE_RAU, 104L, "Sieci komputerowe", "Wejściówka 2: IPv4/CIDR", 7.0, 10.0, "70,0%", "Pomyłka w masce dla podsieci C."),
            MoodleGradeSeed("mg-7", DEMO_INSTANCE_SJO, 201L, "Język angielski techniczny B2", "Midterm Vocabulary Test", 43.0, 50.0, "86,0%", "Great command of technical terminology."),
        )
        moodleGrades.forEach { mg ->
            db.moodleQueries.upsertMoodleGrade(
                id = mg.id,
                instance_id = mg.inst,
                course_id = mg.cid,
                course_name = mg.cName,
                item_name = mg.item,
                grade_formatted = "${mg.raw.toString().replace('.', ',')} / ${mg.max.toInt()}",
                grade_raw = mg.raw,
                grade_max = mg.max,
                percentage = mg.pct,
                feedback = mg.feedback,
                fetched_at = syncedAt,
            )
        }
    }

    private fun seedMail(
        db: PolslHubDatabase,
        today: LocalDate,
        currentTerm: TermLabel,
        nowMs: Long,
        syncedAt: Long,
    ) {
        data class MailSeed(
            val id: String,
            val subject: String,
            val senderName: String,
            val senderEmail: String,
            val preview: String,
            val body: String,
            val agoMs: Long,
            val isRead: Boolean,
            val hasAttachments: Boolean = false,
            val importance: String = "normal",
        )

        val messages = listOf(
            MailSeed(
                "m-01",
                "Odwołany wykład: Grafika komputerowa",
                "dr inż. Michał Kamiński",
                "michal.kaminski@polsl.pl",
                "Szanowni Państwo, z powodu choroby dzisiejszy wykład o 10:15 zostaje odwołany...",
                "Szanowni Państwo,\n\nz powodu nagłej niedyspozycji zdrowotnej czwartkowy wykład z Grafiki komputerowej (10:15, CNT A sala 414) zostaje odwołany.\n\nMateriały do samodzielnego przerobienia pojawią się na platformie Moodle do wieczora. Laboratoria odbywają się bez zmian.\n\nPozdrawiam,\ndr inż. Michał Kamiński",
                agoMs = 38 * MINUTE_MS,
                isRead = false,
                importance = "high",
            ),
            MailSeed(
                "m-02",
                "RE: Projekt zespołowy — spotkanie sprintowe (4/4)",
                "Kacper Zieliński",
                "kacper.zielinski@student.polsl.pl",
                "Super, wrzuciłem PR #42 z poprawionym eksportem CSV. Widzimy się o 16:00 w 304!",
                "Hej wszystkim,\n\nwrzuciłem PR #42 z poprawionym eksportem CSV oraz testami jednostkowymi. Dajcie proszę znać do 14:00, czy recenzja wygląda dobrze.\n\nNa spotkaniu o 16:00 w CNT B 304 przejdziemy przez:\n1. Demo sprintu 3 dla prowadzącej\n2. Planowanie zadań do sprintu 4\n3. Podział dokumentacji SRS\n\n> Maja: Pamiętajcie o zrzutach ekranu do rozdziału 3.\n> Piotr: Będę 10 min później, ale łączę się zdalnie w razie czego.\n> Jan: Ja przygotowałem diagram sekwencji i slajdy.\n\nDo zobaczenia!\nKacper",
                agoMs = 2 * HOUR_MS,
                isRead = false,
                hasAttachments = true,
            ),
            MailSeed(
                "m-03",
                "Nowa ocena w USOS: Algorytmy i struktury danych 2",
                "USOSweb Powiadomienia",
                "noreply@usos.polsl.pl",
                "W systemie USOSweb wystawiono nową ocenę końcową z przedmiotu INF-501: 5.0.",
                "Informujemy, że w systemie USOSweb została wprowadzona nowa ocena:\n\nPrzedmiot: Algorytmy i struktury danych 2 (INF-501)\nSemestr: ${currentTerm.id}\nOcena: 5.0 (bardzo dobry)\nTermin: I termin\n\nW razie pytań prosimy o kontakt z prowadzącym przedmiot.",
                agoMs = 5 * HOUR_MS,
                isRead = false,
            ),
            MailSeed(
                "m-04",
                "Zbliża się termin zapisu na praktyki wakacyjne",
                "Dziekanat Wydziału AEiI",
                "dziekanat.aeii@polsl.pl",
                "Przypominamy, że wnioski o zaliczenie praktyk studenckich należy złożyć do końca miesiąca...",
                "Szanowni Studenci semestru 5,\n\nprzypominamy o konieczności dostarczenia formularzy zgłoszeniowych na praktyki zawodowe. W załączniku znajduje się aktualny wzór skierowania oraz lista firm partnerskich.\n\nGodziny przyjęć dziekanatu: pn–pt 9:00–13:00 (wtorek do 15:00).\n\nZ poważaniem,\nDziekanat Wydziału AEiI",
                agoMs = 1 * DAY_MS,
                isRead = false,
                hasAttachments = true,
                importance = "high",
            ),
            MailSeed(
                "m-05",
                "RE: Projekt zespołowy — spotkanie sprintowe (3/4)",
                "Maja Nowicka",
                "maja.nowicka@student.polsl.pl",
                "Pamiętajcie o zrzutach ekranu do rozdziału 3 — wrzucam szablon do dysku.",
                "Hej,\n\nwrzuciłam szablon dokumentacji SRS do wspólnego folderu. Pamiętajcie proszę o zrzutach ekranu w wysokiej rozdzielczości do rozdziału 3 przed jutrzejszym przeglądem.\n\nDzięki!\nMaja",
                agoMs = 1 * DAY_MS + 4 * HOUR_MS,
                isRead = false,
            ),
            MailSeed(
                "m-06",
                "RE: Projekt zespołowy — spotkanie sprintowe (2/4)",
                "Piotr Kowal",
                "piotr.kowal@student.polsl.pl",
                "Ja przejdę po endpointach REST i poprawię walidację formularza logowania.",
                "Cześć,\n\nwezmę na siebie poprawki walidacji oraz testy integracyjne dla endpointów REST. Do wieczora wrzucę draft na brancha.\n\nPozdro,\nPiotr",
                agoMs = 1 * DAY_MS + 8 * HOUR_MS,
                isRead = true,
            ),
            MailSeed(
                "m-07",
                "Projekt zespołowy — spotkanie sprintowe (1/4)",
                "Jan Demo",
                DEMO_EMAIL,
                "Cześć! Kiedy robimy krótkie sync przed oddaniem etapu 3 z Inżynierii?",
                "Cześć wszystkim,\n\nzbliża się oddanie dokumentacji Sprintu 3 z Inżynierii oprogramowania. Proponuję krótkie spotkanie w środę o 16:00 w sali 304 (CNT B) po zajęciach.\n\nDajcie znać, co kto dowozi!\nJan",
                agoMs = 2 * DAY_MS,
                isRead = true,
            ),
            MailSeed(
                "m-08",
                "Wyniki sprawdzianu SQL — Bazy danych",
                "dr inż. Anna Nowak",
                "anna.nowak@polsl.pl",
                "Punkty ze sprawdzianu SQL zostały już wpisane do systemu Sprawdziany w USOS.",
                "Dzień dobry,\n\nwyniki ze sprawdzianu SQL (PostgreSQL) zostały opublikowane w module Sprawdziany w USOS.\n\nWgląd do prac odbędzie się w poniedziałek po wykładzie w sali 414. W razie wątpliwości proszę napisać wcześniej maila z numerem zadania.\n\nPozdrawiam,\ndr inż. Anna Nowak",
                agoMs = 2 * DAY_MS + 6 * HOUR_MS,
                isRead = true,
            ),
            MailSeed(
                "m-09",
                "Zaproszenie: Hackathon Gliwicki ${today.year}",
                "Samorząd Studencki PŚ",
                "samorzad@polsl.pl",
                "Rejestracja zespołów 2–4 osobowych trwa do piątku! Pula nagród 15 000 zł.",
                "Cześć!\n\nJuż w przyszłym miesiącu w Centrum Nowych Technologii odbędzie się kolejna edycja Hackathonu Gliwickiego. Zapewniamy jedzenie, mentorów i świetne zadania od firm z branży IT.\n\nRejestracja otwarta dla wszystkich studentów Politechniki Śląskiej.\n\nDo zobaczenia!\nSamorząd Studencki PŚ",
                agoMs = 3 * DAY_MS,
                isRead = true,
                hasAttachments = true,
            ),
            MailSeed(
                "m-10",
                "Przypomnienie o zwrocie książki — Biblioteka Główna",
                "Biblioteka Główna PŚ",
                "biblioteka@polsl.pl",
                "Zbliża się termin zwrotu pozycji: Wprowadzenie do algorytmów (Cormen).",
                "Szanowny Czytelniku,\n\nprzypominamy, że za 5 dni upływa termin zwrotu wypożyczonej pozycji:\n- T. H. Cormen i in., Wprowadzenie do algorytmów\n\nWypożyczenie można jednorazowo prolongować online w katalogu bibliotecznym.\n\nBiblioteka Główna Politechniki Śląskiej",
                agoMs = 4 * DAY_MS,
                isRead = true,
            ),
            MailSeed(
                "m-11",
                "Harmonogram konsultacji w sesji",
                "dr hab. inż. Marek Kowalczyk",
                "marek.kowalczyk@polsl.pl",
                "W najbliższych tygodniach konsultacje odbywają się we wtorki 14:00–15:30.",
                "Szanowni Państwo,\n\nponiżej aktualny harmonogram konsultacji:\n- wtorek 14:00–15:30, pok. 422 (AEiI)\n- czwartek 10:00–11:00, MS Teams\n\nPozdrawiam,\ndr hab. inż. Marek Kowalczyk",
                agoMs = 5 * DAY_MS,
                isRead = true,
            ),
            MailSeed(
                "m-12",
                "English B2 — presentation topics list",
                "mgr Ewa Dąbrowska",
                "ewa.dabrowska@polsl.pl",
                "Dear Students, attached please find the list of presentation topics for this semester.",
                "Dear Students,\n\nplease choose one topic from the attached PDF by next Friday and add your name to the shared sheet on Moodle.\n\nBest regards,\nEwa Dąbrowska",
                agoMs = 6 * DAY_MS,
                isRead = true,
                hasAttachments = true,
            ),
            MailSeed(
                "m-13",
                "Przerwa techniczna w dostępie do VPN uczelnianego",
                "Centrum Informatyczne PŚ",
                "helpdesk@polsl.pl",
                "W sobotę w godzinach 02:00–05:00 planowane są prace konserwacyjne na serwerach VPN.",
                "Informujemy, że w sobotę w godzinach nocnych (02:00–05:00) nastąpi krótkotrwała przerwa w działaniu usługi VPN oraz repozytorium GitLab. Usługi pocztowe pozostaną dostępne bez zmian.\n\nCentrum Informatyczne PŚ",
                agoMs = 8 * DAY_MS,
                isRead = true,
            ),
            MailSeed(
                "m-14",
                "Dostępność skryptu: Systemy operacyjne",
                "dr inż. Piotr Wiśniewski",
                "piotr.wisniewski@polsl.pl",
                "Na platformie Moodle pojawiła się zaktualizowana wersja wykładu o synchronizacji.",
                "Dzień dobry,\n\nuzupełniłem prezentację z wykładu 5 o dodatkowe przykłady semaforów POSIX i zmiennych warunkowych.\n\nPozdrawiam,\ndr inż. Piotr Wiśniewski",
                agoMs = 10 * DAY_MS,
                isRead = true,
            ),
            MailSeed(
                "m-15",
                "Potwierdzenie płatności — legitymacja ELS",
                "Kwestura PŚ",
                "kwestura@polsl.pl",
                "Twoja wpłata została zaksięgowana w systemie USOSweb.",
                "Szanowny Studencie,\n\npotwierdzamy zaksięgowanie wpłaty w systemie USOSweb. Przedłużenie ważności elektronicznej legitymacji studenckiej możliwe jest w dziekanacie lub w automacie przed budynkiem głównym.\n\nKwestura PŚ",
                agoMs = 14 * DAY_MS,
                isRead = true,
            ),
        )

        messages.forEach { m ->
            db.mailQueries.upsertMailMessage(
                id = m.id,
                folder = "inbox",
                subject = m.subject,
                sender_name = m.senderName,
                sender_email = m.senderEmail,
                preview = m.preview,
                body_text = m.body,
                received_epoch_ms = nowMs - m.agoMs,
                is_read = if (m.isRead) 1L else 0L,
                has_attachments = if (m.hasAttachments) 1L else 0L,
                web_link = "https://outlook.office.com/mail/id/${m.id}",
                importance = m.importance,
                fetched_at = syncedAt,
            )
        }
    }

    private fun seedNotes(db: PolslHubDatabase, currentMonday: LocalDate, nowMs: Long, syncedAt: Long) {
        data class NoteSeed(
            val id: String,
            val title: String,
            val body: String,
            val lessonId: String?,
            val courseId: String?,
            val courseName: String?,
            val pinned: Boolean,
            val agoMs: Long,
        )
        val notes = listOf(
            NoteSeed(
                "n-1",
                "Notatki: Najkrótsze ścieżki (Dijkstra vs Bellman-Ford)",
                "• Dijkstra: O((V + E) log V) z kolejką priorytetową, tylko nieujemne wagi!\n• Bellman-Ford: O(V·E), wykrywa ujemne cykle.\n• Do egzaminu: rozpisać przykład grafu z wagami ujemnymi i udowodnić poprawność relaksacji.",
                lessonId = "demo-lesson-cur-aisd-w",
                courseId = "INF-501",
                courseName = "Algorytmy i struktury danych 2",
                pinned = true,
                agoMs = 2 * HOUR_MS,
            ),
            NoteSeed(
                "n-2",
                "Checklist: Bazy danych — optymalizacja indeksów",
                "- Sprawdzić EXPLAIN (ANALYZE, BUFFERS)\n- Dodać indeks złożony (user_id, created_at DESC)\n- Przetestować indeks częściowy dla aktywnych rekordów\n- Porównać Seq Scan vs Index Only Scan w raporcie",
                lessonId = "demo-lesson-cur-bd-l",
                courseId = "INF-502",
                courseName = "Bazy danych",
                pinned = true,
                agoMs = 1 * DAY_MS,
            ),
            NoteSeed(
                "n-3",
                "Projekt IO — podział zadań Sprint 3",
                "Jan: diagram sekwencji + testy UI\nKacper: eksport CSV + PR #42\nMaja: szablon SRS rozdz. 3\nPiotr: walidacja API i testy integracyjne\n\nSpotkanie: środa 16:00, CNT B sala 304.",
                lessonId = "demo-lesson-cur-io-p",
                courseId = "INF-505",
                courseName = "Inżynieria oprogramowania",
                pinned = false,
                agoMs = 18 * HOUR_MS,
            ),
            NoteSeed(
                "n-4",
                "Systemy operacyjne — powtórka do poprawki",
                "Zagadnienia kluczowe:\n1. Różnica mutex vs semafor binarny\n2. 4 warunki Coffmana dla zakleszczenia\n3. Zmienne warunkowe pthread_cond_wait w pętli while",
                lessonId = "demo-lesson-cur-so-w",
                courseId = "INF-503",
                courseName = "Systemy operacyjne",
                pinned = false,
                agoMs = 3 * DAY_MS,
            ),
            NoteSeed(
                "n-5",
                "Sieci komputerowe — polecenia Cisco OSPF",
                "router ospf 1\n network 10.0.0.0 0.0.0.255 area 0\n passive-interface g0/1\nshow ip ospf neighbor\nshow ip route ospf",
                lessonId = "demo-lesson-cur-sk-w",
                courseId = "INF-504",
                courseName = "Sieci komputerowe",
                pinned = false,
                agoMs = 5 * DAY_MS,
            ),
        )
        notes.forEach { n ->
            db.noteQueries.upsertNote(
                id = n.id,
                title = n.title,
                body = n.body,
                lesson_id = n.lessonId,
                course_id = n.courseId,
                course_name = n.courseName,
                pinned = if (n.pinned) 1L else 0L,
                updated_at = nowMs - n.agoMs,
                deleted = 0L,
                synced_at = syncedAt,
            )
        }
        // Keep currentMonday referenced cleanly if needed for future extensions
        @Suppress("UNUSED_VARIABLE")
        val unused = currentMonday
    }

    private fun seedNotificationHistory(store: NotificationHistoryStore, nowMs: Long) {
        // Record oldest first so newest sits at the top of the list.
        val items = listOf(
            Triple(NotificationChannelKind.LESSONS, "Za 15 min: Bazy danych", "CNT A · sala 414 · dr inż. Anna Nowak") to ("timetable" to (nowMs - 3 * DAY_MS)),
            Triple(NotificationChannelKind.MAIL, "Nowa wiadomość w poczcie", "dr inż. Anna Nowak: Wyniki sprawdzianu SQL") to ("mail" to (nowMs - 2 * DAY_MS)),
            Triple(NotificationChannelKind.DEADLINES, "Zbliża się termin (24h): Routing OSPF", "Sieci komputerowe — termin oddania dzisiaj o 23:59.") to ("deadlines" to (nowMs - 9 * HOUR_MS)),
            Triple(NotificationChannelKind.TESTS, "Nowe punkty: Algorytmy i struktury danych 2", "Kolokwium 2: 23 / 30 pkt (łącznie 86,5 / 100).") to ("grades" to (nowMs - 4 * HOUR_MS)),
            Triple(NotificationChannelKind.GRADES, "Nowa ocena w USOS", "Algorytmy i struktury danych 2: 5.0 (I termin)") to ("grades" to (nowMs - 2 * HOUR_MS)),
            Triple(NotificationChannelKind.PLAN_CHANGES, "Zmiana w planie: Grafika komputerowa", "Odwołano wykład w czwartek o 10:15 (CNT A 414).") to ("timetable" to (nowMs - 35 * MINUTE_MS)),
        )
        items.forEachIndexed { idx, (content, meta) ->
            val (channel, title, body) = content
            val (target, ts) = meta
            store.record(
                channel = channel,
                title = title,
                body = body,
                timestampMs = ts,
                target = target,
            )
            // First 3 oldest will be marked seen below.
            if (idx == 2) {
                store.markAllSeen()
            }
        }
    }

    /** Sample payloads cycled by the debug "Symuluj powiadomienie" action. */
    val simulatedNotifications: List<SimulatedDemoNotification> = listOf(
        SimulatedDemoNotification(
            channel = NotificationChannelKind.PLAN_CHANGES,
            title = "Zmiana w planie (demo)",
            body = "Przeniesiono laboratorium z Systemów operacyjnych z sali Lab 08 do Lab 12.",
            targetId = "demo-lesson-cur-so-l",
        ),
        SimulatedDemoNotification(
            channel = NotificationChannelKind.GRADES,
            title = "Nowa ocena w USOS (demo)",
            body = "Inżynieria oprogramowania: 5.0 (I termin).",
            targetId = null,
        ),
        SimulatedDemoNotification(
            channel = NotificationChannelKind.TESTS,
            title = "Nowe punkty ze sprawdzianu (demo)",
            body = "Sieci komputerowe — Wejściówka 3: 9 / 10 pkt.",
            targetId = null,
        ),
        SimulatedDemoNotification(
            channel = NotificationChannelKind.DEADLINES,
            title = "Zbliża się termin (demo)",
            body = "Bazy danych — Optymalizacja zapytań SQL (za 24h).",
            targetId = "a-2days",
        ),
        SimulatedDemoNotification(
            channel = NotificationChannelKind.MAIL,
            title = "Nowa wiadomość w poczcie (demo)",
            body = "Dziekanat AEiI: Przypomnienie o terminie składania wniosków.",
            targetId = "m-04",
        ),
    )
}
