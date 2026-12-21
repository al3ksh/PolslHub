package pl.polslhub.ui

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.ui.screens.OnboardingScreen
import pl.polslhub.ui.theme.PolslHubTheme
import java.io.File
import kotlin.test.Test

@OptIn(ExperimentalComposeUiApi::class)
class OnboardingRenderTest {
    @Test
    fun renderOnboardingPhoneSteps() {
        val dir = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() } ?: return
        val outputDir = File(dir).apply { mkdirs() }
        for (widthDp in listOf(411, 360)) {
            val heightDp = if (widthDp == 411) 891 else 740
            val density = 2f
            val scene = ImageComposeScene(
                width = (widthDp * density).toInt(),
                height = (heightDp * density).toInt(),
                density = Density(density),
                coroutineContext = Dispatchers.Unconfined,
                content = {
                    PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                        OnboardingScreen(
                            state = PolslHubUiState(themePreset = ThemePreset.OBSIDIAN),
                            isWide = false,
                            onSelectThemeMode = {}, onSelectThemeAccent = {}, onStartUsosLogin = {}, onOpenMoodleLogin = {}, onOpenOutlookWeb = {},
                            onUpdateNotificationPrefs = {}, onSetCloseToTray = {}, onSetAutostart = {},
                            onSendTestNotification = {}, onFinish = {},
                        )
                    }
                },
            )
            var t = 0L
            fun frames(n: Int = 4) { repeat(n) { scene.render(t); t += 300_000_000L } }
            fun shot(name: String) {
                frames()
                val bytes = scene.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes
                t += 16_000_000L
                File(outputDir, "${name}_$widthDp.png").writeBytes(bytes)
            }
            fun click(x: Float, y: Float) {
                scene.sendPointerEvent(PointerEventType.Press, Offset(x, y))
                scene.sendPointerEvent(PointerEventType.Release, Offset(x, y))
            }
            try {
                frames()
                val names = listOf("welcome", "theme", "usos", "moodle", "mail", "notif", "done")
                for ((i, n) in names.withIndex()) {
                    shot("s${i}_$n")
                    if (n == "notif") {
                        scene.sendPointerEvent(
                            PointerEventType.Scroll,
                            Offset(widthDp * density / 2, heightDp * density / 2),
                            scrollDelta = Offset(0f, 2000f),
                        )
                        shot("s${i}_${n}_scrolled")
                    }
                    click((widthDp - 60) * density, (heightDp - 36) * density)
                    frames()
                }
            } finally {
                scene.close()
            }
        }
    }
}
