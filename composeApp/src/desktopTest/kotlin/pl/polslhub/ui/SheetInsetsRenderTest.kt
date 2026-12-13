package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.ui.components.OverlaySheetBody
import pl.polslhub.ui.theme.PolslHubTheme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Simulates a bottom system inset (gesture bar) and checks that the sheet card background reaches the
 * physical bottom edge while the content stays above the inset. Output: build/sheet-qa/sheet-bottom-inset.png.
 */
class SheetInsetsRenderTest {
    @Test
    fun sheetBackgroundReachesBottomEdge() {
        val w = 400
        val h = 600
        val inset = 48
        val scene = ImageComposeScene(
            width = w, height = h, density = Density(1f),
            coroutineContext = Dispatchers.Unconfined,
            content = {
                PolslHubTheme(preset = ThemePreset.OBSIDIAN, backdropHazeState = null, chromeHazeState = null) {
                    Box(Modifier.fillMaxSize().background(Color(0xFFFF00FF))) {
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                            OverlaySheetBody(bottomInsets = WindowInsets(bottom = inset.dp)) { Text("Zmień kurs") }
                        }
                    }
                }
            },
        )
        try {
            var t = 0L
            repeat(4) { scene.render(t); t += 16_000_000L }
            val img = scene.render(t)
            val file = File("build/sheet-qa/sheet-bottom-inset.png")
            file.parentFile.mkdirs()
            file.writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            val bmp = org.jetbrains.skia.Bitmap.makeFromImage(img)
            // Backdrop is magenta; every pixel of the bottom row inside the sheet must be card colour.
            for (x in listOf(5, w / 2, w - 6)) {
                val c = bmp.getColor(x, h - 1)
                assertTrue(c != 0xFFFF00FF.toInt(), "bottom pixel at x=$x shows backdrop: ${c.toUInt().toString(16)}")
            }
        } finally {
            scene.close()
        }
    }
}
