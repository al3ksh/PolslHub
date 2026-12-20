package pl.polslhub.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.Lesson
import pl.polslhub.model.StudentNote
import pl.polslhub.ui.components.InlineLessonNoteCard
import pl.polslhub.ui.components.LocalOpenLessonNote
import pl.polslhub.ui.theme.PolslHubTheme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Renders the lesson-inspector note card (empty / with note) into build/lesson-note-qa. */
class LessonNoteCardRenderTest {
    private val lesson = Lesson(
        id = "l1", planId = "p", courseName = "Fizyka", startEpochMs = 0, endEpochMs = 1, fetchedAtEpochMs = 0,
    )

    private fun render(preset: ThemePreset, note: StudentNote?, file: File) {
        val scene = ImageComposeScene(
            width = 360, height = 220, density = Density(1.5f),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                PolslHubTheme(preset = preset, backdropHazeState = null, chromeHazeState = null) {
                    CompositionLocalProvider(LocalOpenLessonNote provides { }) {
                        Box(Modifier.fillMaxSize().padding(16.dp)) {
                            InlineLessonNoteCard(lesson = lesson, linkedNote = note, onSaveNote = { _, _, _, _, _, _, _ -> })
                        }
                    }
                }
            },
        )
        try {
            var t = 0L
            repeat(4) { scene.render(t); t += 16_000_000L }
            val bytes = scene.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes
            file.parentFile.mkdirs()
            file.writeBytes(bytes)
            assertTrue(bytes.size > 1000)
        } finally {
            scene.close()
        }
    }

    @Test
    fun rendersCards() {
        val dir = File("build/lesson-note-qa")
        val note = StudentNote(id = "n", title = "Fizyka", body = "test", updatedAtEpochMs = 0)
        for (p in listOf(ThemePreset.OBSIDIAN)) {
            render(p, null, File(dir, "empty-${p.name}.png"))
            render(p, note, File(dir, "note-${p.name}.png"))
        }
    }
}
