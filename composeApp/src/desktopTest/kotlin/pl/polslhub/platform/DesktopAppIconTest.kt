package pl.polslhub.platform

import java.awt.GraphicsEnvironment
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import javax.swing.JFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DesktopAppIconTest {

    @Test
    fun desktopPlatformSupportsIconSwitching() {
        assertTrue(AppIconPlatform.isSupported)
    }

    @Test
    fun allVariantsHaveValid256And64PngResources() {
        val centerRgbByVariant = mutableMapOf<AppIconVariant, Int>()
        val cornerRgbByVariant = mutableMapOf<AppIconVariant, Int>()

        for (variant in AppIconVariant.entries) {
            val res256 = AppIconPlatform::class.java.getResourceAsStream(desktopIconResourcePath(variant, tray = false))
            assertNotNull(res256, "Missing 256px PNG resource for ${variant.id}")
            val img256 = res256.use { ImageIO.read(it) }
            assertEquals(256, img256.width, "Expected 256px width for ${variant.id}")
            assertEquals(256, img256.height, "Expected 256px height for ${variant.id}")

            val res64 = AppIconPlatform::class.java.getResourceAsStream(desktopIconResourcePath(variant, tray = true))
            assertNotNull(res64, "Missing 64px tray PNG resource for ${variant.id}")
            val img64 = res64.use { ImageIO.read(it) }
            assertEquals(64, img64.width, "Expected 64px width for ${variant.id}")
            assertEquals(64, img64.height, "Expected 64px height for ${variant.id}")

            // Outer corner is transparent (squircle mask), interior background and pivot are opaque.
            assertEquals(0, (img256.getRGB(0, 0) ushr 24) and 0xFF)
            assertEquals(0xFF, (img256.getRGB(48, 48) ushr 24) and 0xFF)
            centerRgbByVariant[variant] = img256.getRGB(128, 128)
            cornerRgbByVariant[variant] = img256.getRGB(48, 48)
        }

        // Background + pivot match the configured variant palette.
        assertEquals(AppIconVariant.DEFAULT.background.toInt(), cornerRgbByVariant[AppIconVariant.DEFAULT])
        assertEquals(AppIconVariant.EMERALD.background.toInt(), cornerRgbByVariant[AppIconVariant.EMERALD])
        assertEquals(AppIconVariant.AMETHYST.background.toInt(), cornerRgbByVariant[AppIconVariant.AMETHYST])
        assertEquals(AppIconVariant.PEACH.background.toInt(), cornerRgbByVariant[AppIconVariant.PEACH])
        assertNotEquals(cornerRgbByVariant[AppIconVariant.DEFAULT], cornerRgbByVariant[AppIconVariant.DARK])
        assertNotEquals(centerRgbByVariant[AppIconVariant.DEFAULT], centerRgbByVariant[AppIconVariant.EMERALD])
    }

    @Test
    fun windowIconListAndTrayIconLoadForAllVariants() {
        for (variant in AppIconVariant.entries) {
            val windowIcons = loadDesktopWindowIcons(variant)
            assertEquals(listOf(16, 20, 24, 32, 40, 48, 64, 128, 256), windowIcons.map { it.width })
            val trayIcon = loadDesktopTrayIconImage(variant)
            assertTrue(trayIcon.width > 0 && trayIcon.height > 0)
        }
    }

    @Test
    fun preferenceStorePersistsAcrossSimulatedRestartsAndFallsBackToPrefs() {
        val tempDir = Files.createTempDirectory("polslhub-icon-test").toFile()
        try {
            val file = File(tempDir, "app-icon.txt")
            var legacyPref: String? = "emerald"

            val initialStore = DesktopIconPreferenceStore(
                file = file,
                prefsFallbackRead = { legacyPref },
                prefsWrite = { legacyPref = it },
            )
            assertEquals(AppIconVariant.EMERALD, initialStore.read())

            assertTrue(initialStore.write(AppIconVariant.AMETHYST))

            val restartedStore = DesktopIconPreferenceStore(
                file = file,
                prefsFallbackRead = { null },
            )
            assertEquals(AppIconVariant.AMETHYST, restartedStore.read())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun applyDesktopWindowIconUpdatesAwtWindowImagesWhenDisplayable() {
        if (GraphicsEnvironment.isHeadless()) return
        val frame = JFrame()
        try {
            applyDesktopWindowIcon(frame, AppIconVariant.PEACH)
            // Wait briefly for EDT if invoked asynchronously.
            javax.swing.SwingUtilities.invokeAndWait {}
            assertEquals(9, frame.iconImages.size)
            val largest = frame.iconImages.last()
            assertEquals(256, largest.getWidth(null))
        } finally {
            frame.dispose()
        }
    }
}
