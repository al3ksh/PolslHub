package pl.polslhub.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PolslHubDatabaseTest {

    @Test
    fun schemaCreatesAllTablesAndSupportsCrud() {
        val db = createPolslHubDatabase(InMemoryDatabaseDriverFactory())

        // 1. Plan & Lesson
        db.planQueries.upsertPlan(
            id = "me",
            name = "Mój plan",
            kind = "me",
            source = "self",
            is_active = 1L,
            last_synced_at = 1_700_000_000_000L,
        )
        val activePlan = db.planQueries.selectActivePlan().executeAsOneOrNull()
        assertNotNull(activePlan)
        assertEquals("Mój plan", activePlan.name)

        db.planQueries.upsertLesson(
            id = "me_1",
            plan_id = "me",
            course_id = "INF-101",
            course_name = "Algorytmy i struktury danych",
            class_type = "Wykład",
            group_no = 1L,
            start_epoch_ms = 1_700_003_600_000L,
            end_epoch_ms = 1_700_009_000_000L,
            room = "42",
            building = "AEiI",
            lecturers = "dr Jan Kowalski",
            unit_id = "u1",
            fetched_at = 1_700_000_000_000L,
        )
        val lessons = db.planQueries.selectLessonsByPlanInRange(
            plan_id = "me",
            end_epoch_ms = 1_700_000_000_000L,
            start_epoch_ms = 1_700_010_000_000L,
        ).executeAsList()
        assertEquals(1, lessons.size)
        assertEquals("42", lessons.first().room)

        // 2. Plan change
        db.planQueries.insertPlanChange(
            plan_id = "me",
            kind = "room",
            summary = "Zmiana sali z 41 na 42",
            before_json = """{"room":"41"}""",
            after_json = """{"room":"42"}""",
            detected_at = 1_700_000_100_000L,
            seen = 0L,
        )
        assertEquals(1L, db.planQueries.selectUnseenChangesCount().executeAsOne())
        db.planQueries.markAllChangesSeen()
        assertEquals(0L, db.planQueries.selectUnseenChangesCount().executeAsOne())

        // 3. USOS Grade
        db.usosGradeQueries.upsertUsosGrade(
            id = "2025Z:INF-101:1",
            term_id = "2025/26-Z",
            term_name = "Semestr zimowy 2025/26",
            course_id = "INF-101",
            course_name = "Algorytmy i struktury danych",
            exam_session_number = 1L,
            value_symbol = "5.0",
            value_description = "bardzo dobry",
            passes = 1L,
            comment = null,
            date_modified = "2026-01-20T12:00:00",
            is_new = 1L,
            fetched_at = 1_700_000_000_000L,
            ects = 5.0,
        )
        assertEquals(1L, db.usosGradeQueries.selectNewUsosGradesCount().executeAsOne())
        val allGrades = db.usosGradeQueries.selectAllUsosGrades().executeAsList()
        assertEquals(1, allGrades.size)
        assertEquals(5.0, allGrades.first().ects)

        // 4. Moodle Instance, Course, Assignment, Grade, Course Module
        db.moodleQueries.upsertMoodleInstance(
            id = "rau",
            slug = "rau",
            display_name = "Wydział Automatyki, Elektroniki i Informatyki",
            base_url = "https://platforma.polsl.pl/rau",
            user_id = 123L,
            full_name = "Jan Kowalski",
            username = "jkowalski",
            last_synced_at = 1_700_000_000_000L,
        )
        assertEquals(1, db.moodleQueries.selectAllMoodleInstances().executeAsList().size)

        db.moodleQueries.upsertMoodleCourse(
            id = "rau:42",
            instance_id = "rau",
            course_id = 42L,
            short_name = "AISD",
            full_name = "Algorytmy i struktury danych",
            visible = 1L,
            fetched_at = 1_700_000_000_000L,
        )
        assertEquals(1, db.moodleQueries.selectMoodleCoursesByInstance("rau").executeAsList().size)

        db.moodleQueries.upsertMoodleAssignment(
            id = "rau:assign:99",
            instance_id = "rau",
            course_id = 42L,
            course_name = "Algorytmy i struktury danych",
            assignment_id = 99L,
            name = "Lab 1",
            description = "Implementacja drzewa",
            due_epoch_ms = 1_700_100_000_000L,
            cutoff_epoch_ms = null,
            submitted = 0L,
            url = "https://platforma.polsl.pl/rau/mod/assign/view.php?id=99",
            source = "assign",
            fetched_at = 1_700_000_000_000L,
        )
        assertEquals(
            1,
            db.moodleQueries.selectUpcomingMoodleAssignments(1_700_000_000_000L).executeAsList().size,
        )

        db.moodleQueries.upsertMoodleGrade(
            id = "rau:42:item1",
            instance_id = "rau",
            course_id = 42L,
            course_name = "Algorytmy i struktury danych",
            item_name = "Lab 1",
            grade_formatted = "10.00",
            grade_raw = 10.0,
            grade_max = 10.0,
            percentage = "100.00 %",
            feedback = "OK",
            fetched_at = 1_700_000_000_000L,
        )
        assertEquals(1, db.moodleQueries.selectMoodleGradesByCourse("rau", 42L).executeAsList().size)

        db.moodleQueries.upsertMoodleCourseModule(
            id = "rau:42:mod5",
            instance_id = "rau",
            course_id = 42L,
            section_id = 1L,
            section_name = "Wykłady",
            section_position = 1L,
            module_id = 5L,
            module_name = "Slajdy 1",
            mod_type = "resource",
            description = null,
            url = "https://platforma.polsl.pl/rau/mod/resource/view.php?id=5",
            file_name = "wyklad1.pdf",
            file_url = "https://platforma.polsl.pl/rau/webservice/pluginfile.php/1/mod_resource/content/1/wyklad1.pdf",
            file_size = 1024L,
            mime_type = "application/pdf",
            fetched_at = 1_700_000_000_000L,
        )
        assertEquals(1, db.moodleQueries.selectMoodleModulesByCourse("rau", 42L).executeAsList().size)

        // 5. Settings
        db.settingQueries.upsertSetting("sync_interval_hours", "168")
        assertEquals("168", db.settingQueries.selectSetting("sync_interval_hours").executeAsOneOrNull())
        db.settingQueries.deleteSetting("sync_interval_hours")
        assertNull(db.settingQueries.selectSetting("sync_interval_hours").executeAsOneOrNull())

        // 6. Mail messages
        db.mailQueries.upsertMailMessage(
            id = "msg-1",
            folder = "inbox",
            subject = "Witaj na Polsl",
            sender_name = "Dziekanat",
            sender_email = "dziekanat@polsl.pl",
            preview = "Zapraszamy na inaugurację",
            body_text = null,
            received_epoch_ms = 1_700_000_000_000L,
            is_read = 0L,
            has_attachments = 1L,
            web_link = "https://outlook.office.com/mail/id/msg-1",
            importance = "high",
            fetched_at = 1_700_000_100_000L,
        )
        assertEquals(1L, db.mailQueries.selectUnreadCount("inbox").executeAsOne())
        assertEquals(1, db.mailQueries.selectMessagesByFolder("inbox").executeAsList().size)
        db.mailQueries.updateMessageBody("Pełna treść", 1_700_000_200_000L, "msg-1")
        assertEquals("Pełna treść", db.mailQueries.selectMessageById("msg-1").executeAsOneOrNull()?.body_text)
        db.mailQueries.deleteMessagesByFolder("inbox")
        assertEquals(0, db.mailQueries.selectMessagesByFolder("inbox").executeAsList().size)

        // 7. USOS Test nodes (Sprawdziany)
        db.usosTestQueries.upsertTestNode(
            id = "node-root-1",
            root_id = "node-root-1",
            term_id = "2026/2027-Z",
            term_name = "Semestr zimowy 2026/2027",
            course_id = "INF-101",
            course_name = "Algorytmy i struktury danych",
            parent_id = null,
            node_order = 0L,
            name = "Laboratorium",
            node_type = "root",
            points = 18.5,
            max_points = 20.0,
            grade_symbol = null,
            comment = null,
            last_changed = "2026-11-28 12:00:00",
            fetched_at = 1_700_000_000_000L,
        )
        db.usosTestQueries.upsertTestNode(
            id = "node-task-1",
            root_id = "node-root-1",
            term_id = "2026/2027-Z",
            term_name = "Semestr zimowy 2026/2027",
            course_id = "INF-101",
            course_name = "Algorytmy i struktury danych",
            parent_id = "node-root-1",
            node_order = 1L,
            name = "Kolokwium 1",
            node_type = "task",
            points = 18.5,
            max_points = 20.0,
            grade_symbol = null,
            comment = "Świetna praca",
            last_changed = "2026-11-28 12:00:00",
            fetched_at = 1_700_000_000_000L,
        )
        assertEquals(2, db.usosTestQueries.selectAllTestNodes().executeAsList().size)
        assertEquals(2, db.usosTestQueries.selectTestNodesByRoot("node-root-1").executeAsList().size)
        db.usosTestQueries.deleteAllTestNodes()
        assertTrue(db.usosTestQueries.selectAllTestNodes().executeAsList().isEmpty())

        // 8. Student Notes
        db.noteQueries.upsertNote(
            id = "n-1",
            title = "Kolokwium AiSD",
            body = "Powtórzyć drzewa AVL i grafy",
            lesson_id = "me_1",
            course_id = "INF-101",
            course_name = "Algorytmy i struktury danych",
            pinned = 1L,
            updated_at = 1_700_000_100_000L,
            deleted = 0L,
            synced_at = null,
        )
        assertEquals(1, db.noteQueries.selectActiveNotes().executeAsList().size)
        assertEquals(1, db.noteQueries.selectNotesByLesson("me_1").executeAsList().size)
        assertEquals(1, db.noteQueries.selectNotesByCourse("INF-101").executeAsList().size)
        db.noteQueries.softDeleteNote(updated_at = 1_700_000_200_000L, id = "n-1")
        assertTrue(db.noteQueries.selectActiveNotes().executeAsList().isEmpty())
        assertEquals(1, db.noteQueries.selectAllNotesForSync().executeAsList().size)
        db.noteQueries.hardDeleteNote("n-1")
        assertTrue(db.noteQueries.selectAllNotesForSync().executeAsList().isEmpty())
    }

    @Test
    fun migratesV1DatabaseToV2WithoutLosingExistingTablesAndSupportsMailCrud() {
        assertEquals(3L, PolslHubDatabase.Schema.version)

        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        driver.use {
            // Simulate an existing v1 database before mail_message existed.
            driver.execute(
                null,
                """
                CREATE TABLE plan (
                    id TEXT NOT NULL PRIMARY KEY,
                    name TEXT NOT NULL,
                    kind TEXT NOT NULL,
                    source TEXT NOT NULL,
                    is_active INTEGER NOT NULL DEFAULT 0,
                    last_synced_at INTEGER
                );
                """.trimIndent(),
                0,
            )
            driver.execute(
                null,
                """
                CREATE TABLE app_setting (
                    key TEXT NOT NULL PRIMARY KEY,
                    value TEXT NOT NULL
                );
                """.trimIndent(),
                0,
            )
            driver.execute(
                null,
                "INSERT INTO plan(id, name, kind, source, is_active, last_synced_at) VALUES ('me', 'Mój plan', 'me', 'me', 1, 1700000000000);",
                0,
            )
            driver.execute(
                null,
                "INSERT INTO app_setting(key, value) VALUES ('theme_preset', 'midnight');",
                0,
            )
            driver.execute(null, "PRAGMA user_version = 1;", 0)

            val beforeMailTable = driver.executeQuery(
                identifier = null,
                sql = "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'mail_message';",
                mapper = { cursor -> QueryResult.Value(cursor.next().value) },
                parameters = 0,
            ).value
            assertTrue(!beforeMailTable)

            PolslHubDatabase.Schema.migrate(driver, 1L, 2L)
            driver.execute(null, "PRAGMA user_version = 2;", 0)

            val db = PolslHubDatabase(driver)
            // Existing v1 data preserved
            val preservedPlan = db.planQueries.selectPlanById("me").executeAsOneOrNull()
            assertNotNull(preservedPlan)
            assertEquals("Mój plan", preservedPlan.name)
            assertEquals("midnight", db.settingQueries.selectSetting("theme_preset").executeAsOneOrNull())

            // New mail_message table CRUD works
            db.mailQueries.upsertMailMessage(
                id = "m-1",
                folder = "inbox",
                subject = "Termin oddania projektu",
                sender_name = "dr Jan Kowalski",
                sender_email = "jan.kowalski@polsl.pl",
                preview = "Proszę przesłać sprawozdanie",
                body_text = null,
                received_epoch_ms = 1_700_005_000_000L,
                is_read = 0L,
                has_attachments = 0L,
                web_link = "https://outlook.office.com/mail/id/m-1",
                importance = "normal",
                fetched_at = 1_700_006_000_000L,
            )
            db.mailQueries.upsertMailMessage(
                id = "m-2",
                folder = "inbox",
                subject = "Wiadomość przeczytana",
                sender_name = "Sekretariat",
                sender_email = "sekretariat@polsl.pl",
                preview = "Informacja organizacyjna",
                body_text = "Treść w cache",
                received_epoch_ms = 1_700_001_000_000L,
                is_read = 1L,
                has_attachments = 1L,
                web_link = null,
                importance = "low",
                fetched_at = 1_700_006_000_000L,
            )

            val inbox = db.mailQueries.selectMessagesByFolder("inbox").executeAsList()
            assertEquals(listOf("m-1", "m-2"), inbox.map { it.id })
            assertEquals(1L, db.mailQueries.selectUnreadCount("inbox").executeAsOne())

            db.mailQueries.updateMessageBody("Pobrana treść", 1_700_007_000_000L, "m-1")
            assertEquals("Pobrana treść", db.mailQueries.selectMessageById("m-1").executeAsOneOrNull()?.body_text)

            db.mailQueries.deleteAllMessages()
            assertEquals(0L, db.mailQueries.selectUnreadCount("inbox").executeAsOne())
            assertTrue(db.mailQueries.selectMessagesByFolder("inbox").executeAsList().isEmpty())
        }
    }

    @Test
    fun migratesV2DatabaseToV3WithoutLosingExistingRowsAndSupportsNewTables() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        driver.use {
            createV2BaseTables(driver)
            driver.execute(
                null,
                "INSERT INTO plan(id, name, kind, source, is_active, last_synced_at) VALUES ('me', 'Mój plan', 'me', 'me', 1, 1700000000000);",
                0,
            )
            driver.execute(
                null,
                "INSERT INTO lesson(id, plan_id, course_id, course_name, class_type, group_no, start_epoch_ms, end_epoch_ms, room, building, lecturers, unit_id, fetched_at) VALUES ('l1', 'me', 'INF-1', 'Algorytmy', 'Wykład', 1, 1700003600000, 1700009000000, '42', 'AEiI', 'dr Kowalski', 'u1', 1700000000000);",
                0,
            )
            driver.execute(
                null,
                "INSERT INTO usos_grade(id, term_id, term_name, course_id, course_name, exam_session_number, value_symbol, value_description, passes, comment, date_modified, is_new, fetched_at) VALUES ('g1', '2026/2027-Z', 'Semestr zimowy', 'INF-1', 'Algorytmy', 1, '5.0', 'bardzo dobry', 1, NULL, '2026-11-28', 0, 1700000000000);",
                0,
            )
            driver.execute(null, "PRAGMA user_version = 2;", 0)

            PolslHubDatabase.Schema.migrate(driver, 2L, 3L)
            driver.execute(null, "PRAGMA user_version = 3;", 0)

            val db = PolslHubDatabase(driver)
            assertEquals("Mój plan", db.planQueries.selectPlanById("me").executeAsOneOrNull()?.name)
            assertEquals(1, db.planQueries.selectLessonsByPlan("me").executeAsList().size)

            val grades = db.usosGradeQueries.selectAllUsosGrades().executeAsList()
            assertEquals(1, grades.size)
            assertEquals("5.0", grades.first().value_symbol)
            assertNull(grades.first().ects)

            db.usosGradeQueries.upsertUsosGrade(
                id = "g2",
                term_id = "2026/2027-Z",
                term_name = "Semestr zimowy",
                course_id = "INF-2",
                course_name = "Bazy danych",
                exam_session_number = 1L,
                value_symbol = "4.5",
                value_description = "dobry plus",
                passes = 1L,
                comment = null,
                date_modified = "2026-11-29",
                is_new = 1L,
                fetched_at = 1_700_000_100_000L,
                ects = 4.0,
            )
            assertEquals(4.0, db.usosGradeQueries.selectAllUsosGrades().executeAsList().first { it.id == "g2" }.ects)

            db.usosTestQueries.upsertTestNode(
                id = "t1",
                root_id = "t1",
                term_id = "2026/2027-Z",
                term_name = "Semestr zimowy",
                course_id = "INF-1",
                course_name = "Algorytmy",
                parent_id = null,
                node_order = 0L,
                name = "Laboratorium",
                node_type = "root",
                points = 10.0,
                max_points = 15.0,
                grade_symbol = null,
                comment = null,
                last_changed = null,
                fetched_at = 1_700_000_100_000L,
            )
            assertEquals(1, db.usosTestQueries.selectAllTestNodes().executeAsList().size)

            db.noteQueries.upsertNote(
                id = "n1",
                title = "Notatka",
                body = "Treść",
                lesson_id = "l1",
                course_id = "INF-1",
                course_name = "Algorytmy",
                pinned = 0L,
                updated_at = 1_700_000_100_000L,
                deleted = 0L,
                synced_at = null,
            )
            assertEquals(1, db.noteQueries.selectActiveNotes().executeAsList().size)
        }
    }

    @Test
    fun migratesV1DatabaseToV3WithoutLosingExistingRows() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        driver.use {
            createV1BaseTables(driver)
            driver.execute(
                null,
                "INSERT INTO plan(id, name, kind, source, is_active, last_synced_at) VALUES ('me', 'Mój plan', 'me', 'me', 1, 1700000000000);",
                0,
            )
            driver.execute(
                null,
                "INSERT INTO lesson(id, plan_id, course_id, course_name, class_type, group_no, start_epoch_ms, end_epoch_ms, room, building, lecturers, unit_id, fetched_at) VALUES ('l1', 'me', 'INF-1', 'Algorytmy', 'Wykład', 1, 1700003600000, 1700009000000, '42', 'AEiI', 'dr Kowalski', 'u1', 1700000000000);",
                0,
            )
            driver.execute(
                null,
                "INSERT INTO usos_grade(id, term_id, term_name, course_id, course_name, exam_session_number, value_symbol, value_description, passes, comment, date_modified, is_new, fetched_at) VALUES ('g1', '2026/2027-Z', 'Semestr zimowy', 'INF-1', 'Algorytmy', 1, '5.0', 'bardzo dobry', 1, NULL, '2026-11-28', 0, 1700000000000);",
                0,
            )
            driver.execute(null, "PRAGMA user_version = 1;", 0)

            PolslHubDatabase.Schema.migrate(driver, 1L, 3L)
            driver.execute(null, "PRAGMA user_version = 3;", 0)

            val db = PolslHubDatabase(driver)
            assertEquals("Mój plan", db.planQueries.selectPlanById("me").executeAsOneOrNull()?.name)
            assertEquals(1, db.planQueries.selectLessonsByPlan("me").executeAsList().size)
            val grades = db.usosGradeQueries.selectAllUsosGrades().executeAsList()
            assertEquals(1, grades.size)
            assertNull(grades.first().ects)
            assertTrue(db.mailQueries.selectMessagesByFolder("inbox").executeAsList().isEmpty())
            assertTrue(db.usosTestQueries.selectAllTestNodes().executeAsList().isEmpty())
            assertTrue(db.noteQueries.selectActiveNotes().executeAsList().isEmpty())
        }
    }

    private fun createV1BaseTables(driver: JdbcSqliteDriver) {
        driver.execute(
            null,
            """
            CREATE TABLE plan (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                kind TEXT NOT NULL,
                source TEXT NOT NULL,
                is_active INTEGER NOT NULL DEFAULT 0,
                last_synced_at INTEGER
            );
            """.trimIndent(),
            0,
        )
        driver.execute(
            null,
            """
            CREATE TABLE lesson (
                id TEXT NOT NULL PRIMARY KEY,
                plan_id TEXT NOT NULL,
                course_id TEXT,
                course_name TEXT NOT NULL,
                class_type TEXT,
                group_no INTEGER,
                start_epoch_ms INTEGER NOT NULL,
                end_epoch_ms INTEGER NOT NULL,
                room TEXT,
                building TEXT,
                lecturers TEXT,
                unit_id TEXT,
                fetched_at INTEGER NOT NULL
            );
            """.trimIndent(),
            0,
        )
        driver.execute(
            null,
            """
            CREATE TABLE usos_grade (
                id TEXT NOT NULL PRIMARY KEY,
                term_id TEXT NOT NULL,
                term_name TEXT,
                course_id TEXT NOT NULL,
                course_name TEXT NOT NULL,
                exam_session_number INTEGER,
                value_symbol TEXT NOT NULL,
                value_description TEXT,
                passes INTEGER,
                comment TEXT,
                date_modified TEXT,
                is_new INTEGER NOT NULL DEFAULT 0,
                fetched_at INTEGER NOT NULL
            );
            """.trimIndent(),
            0,
        )
        driver.execute(
            null,
            """
            CREATE TABLE app_setting (
                key TEXT NOT NULL PRIMARY KEY,
                value TEXT NOT NULL
            );
            """.trimIndent(),
            0,
        )
    }

    private fun createV2BaseTables(driver: JdbcSqliteDriver) {
        createV1BaseTables(driver)
        driver.execute(
            null,
            """
            CREATE TABLE mail_message (
                id TEXT NOT NULL PRIMARY KEY,
                folder TEXT NOT NULL DEFAULT 'inbox',
                subject TEXT NOT NULL,
                sender_name TEXT NOT NULL,
                sender_email TEXT NOT NULL,
                preview TEXT NOT NULL,
                body_text TEXT,
                received_epoch_ms INTEGER NOT NULL,
                is_read INTEGER NOT NULL DEFAULT 0,
                has_attachments INTEGER NOT NULL DEFAULT 0,
                web_link TEXT,
                importance TEXT NOT NULL DEFAULT 'normal',
                fetched_at INTEGER NOT NULL
            );
            """.trimIndent(),
            0,
        )
    }
}
