package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getAlignmentLinePosition
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.UsosGrade
import pl.polslhub.ui.screens.GradesScreen
import pl.polslhub.ui.screens.UsosLatestGradeRow
import pl.polslhub.ui.theme.PolslHubTheme
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class GradesSummaryBaselineTest {

    private fun sampleGrades(isNew: Boolean = false): List<UsosGrade> = listOf(
        UsosGrade(
            id = "g_tuc",
            termId = "2026/2027-Z",
            termName = "Semestr zimowy 2026/2027",
            courseId = "INF-101",
            courseName = "Teoria układów cyfrowych",
            examSessionNumber = 1,
            valueSymbol = "4",
            valueDescription = "dobry",
            passes = true,
            dateModified = "2026-11-30",
            isNew = isNew,
            fetchedAtEpochMs = 1_700_000_000_000L,
            ects = 5.0,
        ),
        UsosGrade(
            id = "g_asd",
            termId = "2026/2027-Z",
            termName = "Semestr zimowy 2026/2027",
            courseId = "INF-100",
            courseName = "Algorytmy i Struktury Danych",
            examSessionNumber = 1,
            valueSymbol = "4.5",
            valueDescription = "dobry plus",
            passes = true,
            dateModified = "2026-11-20",
            isNew = false,
            fetchedAtEpochMs = 1_700_000_000_000L,
            ects = 4.0,
        ),
    )

    @Test
    fun latestGradeRowSharesCommonBaseline() = runComposeUiTest {
        val latest = sampleGrades().first()
        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(modifier = Modifier.width(360.dp)) {
                    UsosLatestGradeRow(latest = latest)
                }
            }
        }
        waitForIdle()

        val labelNode = onNodeWithText("OSTATNIA")
        val gradeNode = onNodeWithText("4")
        val courseNode = onNodeWithText("Teoria układów cyfrowych")

        val labelBaselineY = labelNode.fetchSemanticsNode().positionInRoot.y +
            with(density) { labelNode.getAlignmentLinePosition(FirstBaseline).toPx() }
        val gradeBaselineY = gradeNode.fetchSemanticsNode().positionInRoot.y +
            with(density) { gradeNode.getAlignmentLinePosition(FirstBaseline).toPx() }
        val courseBaselineY = courseNode.fetchSemanticsNode().positionInRoot.y +
            with(density) { courseNode.getAlignmentLinePosition(FirstBaseline).toPx() }

        assertTrue(
            abs(labelBaselineY - gradeBaselineY) <= 0.5f,
            "OSTATNIA baseline ($labelBaselineY) must match grade baseline ($gradeBaselineY)",
        )
        assertTrue(
            abs(courseBaselineY - gradeBaselineY) <= 0.5f,
            "Course name baseline ($courseBaselineY) must match grade baseline ($gradeBaselineY)",
        )
    }

    @Test
    fun gradesSummaryPhoneAndWideShareCommonBaseline() {
        for (isWide in listOf(false, true)) {
            runComposeUiTest {
                val state = PolslHubUiState(
                    themePreset = ThemePreset.OBSIDIAN,
                    isUsosLoggedIn = true,
                    gradesTab = GradesTab.USOS,
                    usosGrades = sampleGrades(isNew = false),
                )
                setContent {
                    PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                        Box(modifier = Modifier.width(if (isWide) 1000.dp else 412.dp)) {
                            GradesScreen(
                                state = state,
                                isWide = isWide,
                                contentBottomPadding = PaddingValues(0.dp),
                                onSelectTab = {},
                                onMarkUsosGradesSeen = {},
                                onRefresh = {},
                                onStartUsosLogin = {},
                                onOpenMoodleLogin = {},
                            )
                        }
                    }
                }
                waitForIdle()

                val labelNode = onAllNodesWithText("OSTATNIA").onFirst()
                val gradeNode = onAllNodesWithText("4").onFirst()
                val courseNode = onAllNodesWithText("Teoria układów cyfrowych").onFirst()

                val labelBaselineY = labelNode.fetchSemanticsNode().positionInRoot.y +
                    with(density) { labelNode.getAlignmentLinePosition(FirstBaseline).toPx() }
                val gradeBaselineY = gradeNode.fetchSemanticsNode().positionInRoot.y +
                    with(density) { gradeNode.getAlignmentLinePosition(FirstBaseline).toPx() }
                val courseBaselineY = courseNode.fetchSemanticsNode().positionInRoot.y +
                    with(density) { courseNode.getAlignmentLinePosition(FirstBaseline).toPx() }

                assertTrue(
                    abs(labelBaselineY - gradeBaselineY) <= 0.5f,
                    "isWide=$isWide: OSTATNIA baseline ($labelBaselineY) != grade baseline ($gradeBaselineY)",
                )
                assertTrue(
                    abs(courseBaselineY - gradeBaselineY) <= 0.5f,
                    "isWide=$isWide: course baseline ($courseBaselineY) != grade baseline ($gradeBaselineY)",
                )
            }
        }
    }

    @Test
    fun renderGradesSummaryQaSnapshots() {
        val dir = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() } ?: return
        val outputDir = File(dir).apply { mkdirs() }
        val state = PolslHubUiState(
            themePreset = ThemePreset.OBSIDIAN,
            isUsosLoggedIn = true,
            gradesTab = GradesTab.USOS,
            usosGrades = sampleGrades(isNew = false),
        )
        listOf(
            Triple("phone_grades_summary.png", 412, 760) to Pair(false, 2f),
            Triple("desktop_grades_summary.png", 1040, 760) to Pair(true, 1.5f),
        ).forEach { (spec, flags) ->
            val (fileName, widthDp, heightDp) = spec
            val (isWide, densityValue) = flags
            val scene = ImageComposeScene(
                width = (widthDp * densityValue).toInt(),
                height = (heightDp * densityValue).toInt(),
                density = Density(densityValue),
                coroutineContext = Dispatchers.Unconfined,
                content = {
                    PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            GradesScreen(
                                state = state,
                                isWide = isWide,
                                contentBottomPadding = PaddingValues(0.dp),
                                onSelectTab = {},
                                onMarkUsosGradesSeen = {},
                                onRefresh = {},
                                onStartUsosLogin = {},
                                onOpenMoodleLogin = {},
                            )
                        }
                    }
                },
            )
            try {
                scene.render(0L)
                val bytes = scene.render(16_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes
                File(outputDir, fileName).writeBytes(bytes)
            } finally {
                scene.close()
            }
        }
    }
}
