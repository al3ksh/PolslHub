package pl.polslhub.platform

import java.awt.GraphicsEnvironment
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import javax.imageio.ImageIO
import javax.swing.JFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DesktopAppIconTest {

    @Test
    fun desktopPlatformSupportsIconSwitching() {
        assertTrue(AppIconPlatform.isSupported)
    }

    @Test
    fun exactlyFourIconsInRequiredOrder() {
        assertEquals(
            listOf("Czarna", "Biała", "Klasyczna", "Ciemna"),
            AppIconVariant.entries.map { it.label },
        )
        assertEquals(
            listOf(AppIconVariant.DEFAULT, AppIconVariant.WHITE, AppIconVariant.CLASSIC, AppIconVariant.DARK),
            AppIconVariant.entries,
        )
        assertTrue(AppIconVariant.DEFAULT.isMonochrome)
        assertTrue(AppIconVariant.WHITE.isMonochrome)
        assertFalse(AppIconVariant.CLASSIC.isMonochrome)
        assertFalse(AppIconVariant.DARK.isMonochrome)
    }

    @Test
    fun storedIdAndAliasMigrationMappingsCoverEveryCase() {
        // Missing, blank, default, and unknown map to black (DEFAULT).
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId(null))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId(""))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId("   "))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId("default"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId("black"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId("unknown_id"))

        // Kept live ids.
        assertEquals(AppIconVariant.WHITE, AppIconVariant.fromId("white"))
        assertEquals(AppIconVariant.CLASSIC, AppIconVariant.fromId("classic"))
        assertEquals(AppIconVariant.DARK, AppIconVariant.fromId("dark"))

        // Retired ids map to the matching kept icon.
        assertEquals(AppIconVariant.WHITE, AppIconVariant.fromId("minimal"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId("emerald"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId("amethyst"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.fromId("peach"))

        // Android alias migration.
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.migrateEnabledAlias(null))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.migrateEnabledAlias("IconUnknown"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.migrateEnabledAlias("IconDefault"))
        assertEquals(AppIconVariant.WHITE, AppIconVariant.migrateEnabledAlias("IconWhite"))
        assertEquals(AppIconVariant.CLASSIC, AppIconVariant.migrateEnabledAlias("IconClassic"))
        assertEquals(AppIconVariant.DARK, AppIconVariant.migrateEnabledAlias("IconDark"))
        assertEquals(AppIconVariant.WHITE, AppIconVariant.migrateEnabledAlias("IconMinimal"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.migrateEnabledAlias("IconEmerald"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.migrateEnabledAlias("IconAmethyst"))
        assertEquals(AppIconVariant.DEFAULT, AppIconVariant.migrateEnabledAlias("IconPeach"))

        assertTrue(AppIconVariant.isRetiredAlias("IconMinimal"))
        assertTrue(AppIconVariant.isRetiredAlias("IconEmerald"))
        assertTrue(AppIconVariant.isRetiredAlias("IconAmethyst"))
        assertTrue(AppIconVariant.isRetiredAlias("IconPeach"))
        assertFalse(AppIconVariant.isRetiredAlias("IconDefault"))
        assertFalse(AppIconVariant.isRetiredAlias("IconWhite"))
        assertFalse(AppIconVariant.isRetiredAlias("IconClassic"))
        assertFalse(AppIconVariant.isRetiredAlias("IconDark"))
        assertEquals(8, AppIconVariant.allAliasNames.toSet().size)
    }

    @Test
    fun allVariantsHaveValid256And64PngResources() {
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

            // Outer corner is transparent (squircle mask), interior background is opaque.
            assertEquals(0, (img256.getRGB(0, 0) ushr 24) and 0xFF)
            assertEquals(0xFF, (img256.getRGB(48, 48) ushr 24) and 0xFF)
            cornerRgbByVariant[variant] = img256.getRGB(24, 128)
        }

        assertEquals(AppIconVariant.DEFAULT.background.toInt(), cornerRgbByVariant[AppIconVariant.DEFAULT])
        assertEquals(AppIconVariant.WHITE.background.toInt(), cornerRgbByVariant[AppIconVariant.WHITE])
        assertEquals(AppIconVariant.CLASSIC.background.toInt(), cornerRgbByVariant[AppIconVariant.CLASSIC])
        assertEquals(AppIconVariant.DARK.background.toInt(), cornerRgbByVariant[AppIconVariant.DARK])
        assertNotEquals(cornerRgbByVariant[AppIconVariant.DEFAULT], cornerRgbByVariant[AppIconVariant.WHITE])
    }

    @Test
    fun defaultWindowsIcoContainsAllRequiredSizes() {
        val icoBytes = AppIconPlatform::class.java.getResourceAsStream("/polslhub.ico")?.use { it.readBytes() }
        assertNotNull(icoBytes, "Missing /polslhub.ico")
        val buf = ByteBuffer.wrap(icoBytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0, buf.short.toInt())
        assertEquals(1, buf.short.toInt())
        val count = buf.short.toInt() and 0xFFFF
        val sizes = (0 until count).map { idx ->
            val offset = 6 + idx * 16
            val w = buf.get(offset).toInt() and 0xFF
            if (w == 0) 256 else w
        }.sorted()
        assertEquals(listOf(16, 20, 24, 32, 48, 64, 128, 256), sizes)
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
    fun preferenceStoreMapsRetiredAndPersistsLiveIds() {
        val tempDir = Files.createTempDirectory("polslhub-icon-test").toFile()
        try {
            val file = File(tempDir, "app-icon.txt")
            var legacyPref: String? = "minimal"

            val initialStore = DesktopIconPreferenceStore(
                file = file,
                prefsFallbackRead = { legacyPref },
                prefsWrite = { legacyPref = it },
            )
            assertEquals(AppIconVariant.WHITE, initialStore.read())

            assertTrue(initialStore.write(AppIconVariant.CLASSIC))
            val restartedStore = DesktopIconPreferenceStore(
                file = file,
                prefsFallbackRead = { null },
            )
            assertEquals(AppIconVariant.CLASSIC, restartedStore.read())

            file.writeText("emerald", Charsets.UTF_8)
            assertEquals(AppIconVariant.DEFAULT, restartedStore.read())
            file.writeText("dark", Charsets.UTF_8)
            assertEquals(AppIconVariant.DARK, restartedStore.read())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun applyDesktopWindowIconUpdatesAwtWindowImagesWhenDisplayable() {
        if (GraphicsEnvironment.isHeadless()) return
        val frame = JFrame()
        try {
            applyDesktopWindowIcon(frame, AppIconVariant.CLASSIC)
            javax.swing.SwingUtilities.invokeAndWait {}
            assertEquals(9, frame.iconImages.size)
            val largest = frame.iconImages.last()
            assertEquals(256, largest.getWidth(null))
        } finally {
            frame.dispose()
        }
    }
}
