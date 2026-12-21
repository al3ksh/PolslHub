package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.UsosGrade
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.screens.GradesScreen
import pl.polslhub.ui.screens.SettingsCard
import pl.polslhub.ui.screens.SettingsRow
import pl.polslhub.ui.theme.PolslHubTheme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Every list row shares one rounded highlight: no square corners, no second layer, nothing past its bounds. */
class RowHighlightTest {
    private val outputDir = (System.getenv("POLSLHUB_QA_SCREENSHOT_DIR") ?: System.getProperty("polslhub.qa.screenshotDir"))
        ?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } }

    private fun shoot(
        widthDp: Int,
        heightDp: Int,
        name: String? = null,
        hover: Offset? = null,
        rightClick: Boolean = false,
        content: @Composable () -> Unit,
    ): Bitmap {
        val scene = ImageComposeScene(widthDp * 2, heightDp * 2, Density(2f)) {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                Box(Modifier.fillMaxSize().background(Color.Black)) { content() }
            }
        }
        try {
            var t = 0L
            fun frames() = repeat(8) { scene.render(t); t += 100_000_000L }
            frames()
            if (hover != null) {
                scene.sendPointerEvent(PointerEventType.Move, hover * 2f)
                frames()
                if (rightClick) {
                    val down = PointerButtons(isSecondaryPressed = true)
                    scene.sendPointerEvent(PointerEventType.Press, hover * 2f, buttons = down, button = PointerButton.Secondary)
                    scene.sendPointerEvent(PointerEventType.Release, hover * 2f, buttons = PointerButtons(), button = PointerButton.Secondary)
                    frames()
                }
            }
            val image: Image = scene.render(t)
            if (name != null) outputDir?.let { File(it, name).writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes) }
            return Bitmap.makeFromImage(image)
        } finally {
            scene.close()
        }
    }

    private fun Bitmap.at(xDp: Float, yDp: Float) = getColor((xDp * 2).toInt(), (yDp * 2).toInt())

    private val black = 0xFF000000.toInt()

    @Test
    fun plainClickableRowHighlightIsRounded() {
        val b = shoot(240, 90, hover = Offset(120f, 45f)) {
            Box(Modifier.padding(20.dp).fillMaxWidth().height(50.dp).interactiveClick(onClick = {}))
        }
        assertNotEquals(black, b.at(120f, 45f))
        assertEquals(black, b.at(20.5f, 20.5f), "top left corner")
        assertEquals(black, b.at(219f, 69f), "bottom right corner")
    }

    @Test
    fun menuRowHoverIsRoundedAndOneLayer() {
        val plain = shoot(240, 90, hover = Offset(120f, 45f)) {
            Box(Modifier.padding(20.dp).fillMaxWidth().height(50.dp).interactiveClick(onClick = {}))
        }
        val menu = shoot(240, 90, hover = Offset(120f, 45f)) { MenuRow() }
        assertEquals(plain.at(120f, 45f), menu.at(120f, 45f), "same single highlight layer")
        assertEquals(black, menu.at(20.5f, 20.5f), "corner")
    }

    @Test
    fun openMenuRowStaysInsideItsBounds() {
        val b = shoot(240, 260, hover = Offset(60f, 45f), rightClick = true) { MenuRow() }
        assertNotEquals(black, b.at(200f, 30f), "the row is highlighted while its menu is open")
        for (y in 22..44) {
            assertEquals(black, b.at(19f, y.toFloat()), "left of the row at $y")
            assertEquals(black, b.at(220.5f, y.toFloat()), "right of the row at $y")
        }
    }

    @Composable
    private fun MenuRow() {
        Box(Modifier.padding(20.dp)) {
            LongPressMenuBox(
                actions = listOf(LongPressAction("Kopiuj", Icons.Outlined.ContentCopy, onClick = {})),
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
            ) { Box(Modifier.fillMaxWidth().height(50.dp)) }
        }
    }

    @Test
    fun rendersRealScreensWithHighlight() {
        val grades = listOf("Teoria układów cyfrowych", "Analiza matematyczna", "Fizyka").mapIndexed { i, course ->
            UsosGrade(
                id = "g$i",
                termId = "2026/2027-Z",
                termName = "Semestr zimowy 2026/2027",
                courseId = "INF-$i",
                courseName = course,
                examSessionNumber = 1,
                valueSymbol = "4.5",
                valueDescription = "dobry plus",
                passes = true,
                dateModified = "2026-11-20",
                isNew = i == 0,
                fetchedAtEpochMs = 1_700_000_000_000L,
                ects = 4.0,
            )
        }
        val state = PolslHubUiState(
            themePreset = ThemePreset.OBSIDIAN,
            isUsosLoggedIn = true,
            gradesTab = GradesTab.USOS,
            usosGrades = grades,
        )
        @Composable
        fun Grades(isWide: Boolean) = GradesScreen(
            state = state,
            isWide = isWide,
            contentBottomPadding = PaddingValues(0.dp),
            onSelectTab = {},
            onMarkUsosGradesSeen = {},
            onRefresh = {},
            onStartUsosLogin = {},
            onOpenMoodleLogin = {},
        )
        for (y in listOf(300, 360, 420, 480)) {
            shoot(1000, 700, "row_grades_wide_$y.png", hover = Offset(500f, y.toFloat())) { Grades(true) }
        }
        for (y in listOf(420, 520)) {
            shoot(412, 760, "row_grades_phone_$y.png", hover = Offset(200f, y.toFloat()), rightClick = true) { Grades(false) }
        }
        val b = shoot(400, 240, "row_settings.png", hover = Offset(200f, 50f)) {
            Column(Modifier.padding(20.dp)) {
                SettingsCard {
                    SettingsRow(title = "tylko tutaj", onClick = {})
                    SettingsRow(title = "WebDAV", onClick = {})
                    SettingsRow(title = "własny serwer", onClick = {})
                }
            }
        }
        assertTrue(b.width > 0)
    }
}
