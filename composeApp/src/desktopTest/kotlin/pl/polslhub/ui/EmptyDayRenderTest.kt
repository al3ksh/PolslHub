package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.datetime.LocalDate
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.ui.components.EmptyDayIllustrations
import pl.polslhub.ui.components.LocalEmptyDayArtIndex
import pl.polslhub.ui.screens.PhoneDayTimeline
import pl.polslhub.ui.screens.WideDayDiaryView
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslHubTheme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Renders all 8 empty-day illustrations in the wide and phone layouts into build/empty-day-qa. */
class EmptyDayRenderTest {

    private fun render(w: Int, h: Int, index: Int, phone: Boolean, file: File) {
        val date = LocalDate(2026, 12, 13)
        val scene = ImageComposeScene(
            width = w, height = h, density = Density(1f),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                PolslHubTheme(preset = ThemePreset.OBSIDIAN, backdropHazeState = null, chromeHazeState = null) {
                    CompositionLocalProvider(LocalEmptyDayArtIndex provides index) {
                        Box(Modifier.fillMaxSize().padding(16.dp).let { m ->
                            m.then(Modifier)
                        }) {
                            if (phone) {
                                PhoneDayTimeline(
                                    selectedDate = date, todayDate = date, inspectedLessonId = null,
                                    lessonIdsWithNotes = emptySet(), courseIdsWithNotes = emptySet(),
                                    courseNamesWithNotes = emptySet(), dayLessons = emptyList(),
                                    dayAssignments = emptyList(), nowMs = 0L,
                                    onLessonClick = {}, onAssignmentClick = {}, onAddNote = {}, onOpenCourse = null,
                                    nextLessonHint = "Następne zajęcia: poniedziałek, 14 gru",
                                )
                            } else {
                                WideDayDiaryView(
                                    selectedDate = date, todayDate = date, inspectedLessonId = null,
                                    lessonIdsWithNotes = emptySet(), courseIdsWithNotes = emptySet(),
                                    courseNamesWithNotes = emptySet(), dayLessons = emptyList(),
                                    dayAssignments = emptyList(), nowMs = 0L,
                                    onLessonClick = {}, onAssignmentClick = {},
                                )
                            }
                        }
                    }
                }
            },
        )
        try {
            var t = 0L
            repeat(4) { scene.render(t); t += 16_000_000L }
            val img = scene.render(t)
            val bytes = img.encodeToData(EncodedImageFormat.PNG)!!.bytes
            file.parentFile.mkdirs()
            file.writeBytes(bytes)
            assertTrue(bytes.size > 2000)
        } finally {
            scene.close()
        }
    }

    @Test
    fun rendersAllIllustrations() {
        val dir = File("build/empty-day-qa")
        assertEquals(8, EmptyDayIllustrations.size)
        for (art in EmptyDayIllustrations) {
            assertTrue(
                !art.caption.contains("dziś", ignoreCase = true),
                "Empty-day caption must be day-neutral (no 'dziś'): ${art.caption}",
            )
        }
        for (i in 0 until 8) {
            render(900, 300, i, phone = false, file = File(dir, "wide-${i + 1}.png"))
            render(380, 560, i, phone = true, file = File(dir, "phone-${i + 1}.png"))
        }
    }
}
