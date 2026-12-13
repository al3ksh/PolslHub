package pl.polslhub.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import pl.polslhub.App
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemePreset
import pl.polslhub.db.InMemoryDatabaseDriverFactory
import pl.polslhub.platform.FileSaver
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.OAuthCallbackProvider
import pl.polslhub.platform.OAuthCallbackResult
import pl.polslhub.platform.PlatformBridge
import pl.polslhub.platform.SecretStore
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.usos.UsosOAuthClient
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertTrue

private class SbSecretStore : SecretStore {
    private val map = linkedMapOf<String, String>()
    override suspend fun get(key: String): String? = map[key]
    override suspend fun put(key: String, value: String) {
        map[key] = value
    }

    override suspend fun delete(key: String) {
        map.remove(key)
    }

    override suspend fun clearAll() {
        map.clear()
    }
}

private class SbPlatformBridge : PlatformBridge, FileSaver {
    override fun openBrowser(url: String) = Unit
    override suspend fun exportIcs(filename: String, icsContent: String): Boolean = true
    override fun showNotification(title: String, body: String, notificationId: Int) = Unit
    override fun scheduleBackgroundSync(intervalHours: Long) = Unit
    override fun cancelBackgroundSync() = Unit
    override suspend fun saveAndOpenFile(filename: String, bytes: ByteArray, mimeType: String?): Boolean = true
}

private class SbOAuthCallbackProvider : OAuthCallbackProvider {
    override val supportsCallbackUri: Boolean = false
    override val defaultCallbackUri: String = "oob"
    override suspend fun startLocalCallbackServer(): LocalOAuthServerHandle? = null
    override val incomingCallbacks: Flow<OAuthCallbackResult> = emptyFlow()
}

class SidebarSearchBarVisualQaRenderTest {

    @Test
    fun renderWideSidebarSearchBarAndVerifyAlignment() = runBlocking {
        // Pixel-exact alignment depends on Windows font rendering; Linux CI fonts/hinting differ by a few px.
        org.junit.Assume.assumeTrue(System.getProperty("os.name").startsWith("Windows"))
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = outputDirProp?.let { File(it).apply { mkdirs() } }

        val mockHttp = HttpClient(MockEngine) {
            expectSuccess = false
            engine { addHandler { respond("{}", HttpStatusCode.OK) } }
        }
        val secretStore = SbSecretStore().apply {
            put(UsosOAuthClient.KEY_ACCESS_TOKEN, "qa-sample-token-placeholder")
            put(UsosOAuthClient.KEY_ACCESS_SECRET, "qa-sample-secret-placeholder")
        }
        val bridge = SbPlatformBridge()
        val container = AppContainer(
            driverFactory = InMemoryDatabaseDriverFactory(),
            secretStore = secretStore,
            platformBridge = bridge,
            fileSaver = bridge,
            oauthCallbackProvider = SbOAuthCallbackProvider(),
            customHttpClient = mockHttp,
        )
        val nowMs = DateTimeFormatters.nowMs()
        container.database.settingQueries.upsertSetting(PolslHubViewModel.KEY_USOS_USER_NAME, "Jan Kowalski")
        container.database.planQueries.upsertPlan(
            id = "me",
            name = "Mój plan",
            kind = "me",
            source = "me",
            is_active = 1L,
            last_synced_at = nowMs,
        )

        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm = PolslHubViewModel(
            container = container,
            clockMillis = { nowMs },
            externalScope = vmScope,
        )

        try {
            withTimeout(5_000L) {
                vm.uiState.first { it.isUsosLoggedIn }
            }
            vm.setThemePreset(ThemePreset.OBSIDIAN)
            vm.selectDestination(AppDestination.TIMETABLE)

            for (density in listOf(1f, 2f)) {
                val scale = density.toInt()
                val widthPx = (1220 * density).toInt()
                val heightPx = (820 * density).toInt()
                val scene = ImageComposeScene(
                    width = widthPx,
                    height = heightPx,
                    density = Density(density),
                    coroutineContext = Dispatchers.Unconfined,
                    content = {
                        App(container = container, viewModelOverride = vm)
                    },
                )
                try {
                    var nanoTime = 0L
                    repeat(3) {
                        scene.render(nanoTime)
                        nanoTime += 300_000_000L
                    }
                    val fullImage = scene.render(nanoTime)

                    val cropW = 214 * scale
                    val cropH = 140 * scale
                    val cropImage = cropImage(fullImage, cropW, cropH)

                    if (outputDir != null) {
                        val pngBytes = cropImage.encodeToData(EncodedImageFormat.PNG)?.bytes
                        assertTrue(pngBytes != null && pngBytes.isNotEmpty(), "PNG encoding failed at ${scale}x")
                        File(outputDir, "wide_sidebar_search_${scale}x.png").writeBytes(pngBytes)
                    }

                    verifySidebarSearchAlignment(cropImage, scale)
                } finally {
                    scene.close()
                }
            }
        } finally {
            vm.close()
            vmScope.cancel()
            container.close()
        }
    }

    private fun cropImage(source: Image, widthPx: Int, heightPx: Int): Image {
        val surface = Surface.makeRasterN32Premul(widthPx, heightPx)
        surface.canvas.drawImageRect(
            source,
            Rect.makeWH(widthPx.toFloat(), heightPx.toFloat()),
            Rect.makeWH(widthPx.toFloat(), heightPx.toFloat()),
        )
        return surface.makeImageSnapshot()
    }

    private fun verifySidebarSearchAlignment(image: Image, scale: Int) {
        val bitmap = Bitmap.makeFromImage(image)
        fun luma(x: Int, y: Int): Int {
            val c = bitmap.getColor(x, y)
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            return (r * 299 + g * 587 + b * 114) / 1000
        }

        // Sidebar search field spans x = 12..202 dp; find its top and bottom borders below the header.
        val xScanStart = 20 * scale
        val xScanEnd = 194 * scale
        val bgLuma = luma(5 * scale, 5 * scale)
        val borderThreshold = bgLuma + 5

        val borderRows = (45 * scale until 130 * scale).filter { y ->
            val litCount = (xScanStart..xScanEnd).count { x -> luma(x, y) >= borderThreshold }
            litCount >= (xScanEnd - xScanStart) * 0.75
        }
        assertTrue(borderRows.size >= 2, "Expected top & bottom search field borders at ${scale}x, got $borderRows (bgLuma=$bgLuma)")

        val gapIdx = borderRows.zipWithNext().indexOfFirst { (a, b) -> b - a > 10 * scale }
        assertTrue(gapIdx >= 0, "Expected separate top and bottom borders in $borderRows at ${scale}x")
        val topBorderRows = borderRows.subList(0, gapIdx + 1)
        val bottomBorderRows = borderRows.subList(gapIdx + 1, borderRows.size)
        val fieldInnerTop = topBorderRows.last() + 1
        val fieldInnerBottom = bottomBorderRows.first() - 1

        // Sample quiet interior background inside the field (away from rounded corners).
        val innerBg = luma(100 * scale, fieldInnerTop + scale)
        val inkThreshold = innerBg + 25

        // Find horizontal edges of the search field border.
        val midY = (fieldInnerTop + fieldInnerBottom) / 2
        val fieldLeftBorder = (8 * scale until 20 * scale).first { x -> luma(x, midY) >= borderThreshold }
        val fieldRightBorder = (206 * scale downTo 194 * scale).first { x -> luma(x, midY) >= borderThreshold }
        val fieldInnerLeft = fieldLeftBorder + scale
        val fieldInnerRight = fieldRightBorder - scale

        // 1. Magnifier icon in left section (after inner padding ~10dp)
        val iconRegionStart = fieldInnerLeft + 8 * scale
        val iconRegionEnd = fieldInnerLeft + 30 * scale
        val iconPixels = mutableListOf<Pair<Int, Int>>()
        for (y in (fieldInnerTop + 2 * scale)..(fieldInnerBottom - 2 * scale)) {
            for (x in iconRegionStart..iconRegionEnd) {
                if (luma(x, y) >= inkThreshold) iconPixels += x to y
            }
        }
        assertTrue(iconPixels.isNotEmpty(), "No magnifier icon pixels found at ${scale}x")
        val iconLeft = iconPixels.minOf { it.first }
        val iconTop = iconPixels.minOf { it.second }
        val iconBottom = iconPixels.maxOf { it.second }
        val iconCenterY = (iconTop + iconBottom) / 2.0

        // 2. "Szukaj" x-height: isolate glyph columns between icon and chip.
        val textRegionStart = iconPixels.maxOf { it.first } + 4 * scale
        val textRegionEnd = fieldInnerLeft + 110 * scale
        val colBounds = mutableListOf<Triple<Int, Int, Int>>() // (x, yMin, yMax)
        for (x in textRegionStart..textRegionEnd) {
            var yMin = Int.MAX_VALUE
            var yMax = Int.MIN_VALUE
            for (y in fieldInnerTop..fieldInnerBottom) {
                if (luma(x, y) >= inkThreshold) {
                    if (y < yMin) yMin = y
                    if (y > yMax) yMax = y
                }
            }
            if (yMin <= yMax) colBounds += Triple(x, yMin, yMax)
        }
        assertTrue(colBounds.size >= 10, "Insufficient text columns for 'Szukaj' at ${scale}x")
        // Split into x-height columns: baseline is the mode of yMax, x-height top excludes ascenders ('S', 'k', 'j' dot).
        val globalMinY = colBounds.minOf { it.second }
        val baselineY = colBounds.groupingBy { it.third }.eachCount().maxBy { it.value }.key
        val xHeightCols = colBounds.filter { (_, yMin, yMax) ->
            yMin > globalMinY + scale && abs(yMax - baselineY) <= scale
        }
        assertTrue(xHeightCols.size >= 5, "Could not isolate x-height columns in 'Szukaj' at ${scale}x (cols=${colBounds.size})")
        val sortedXTops = xHeightCols.map { it.second }.sorted()
        val xTopY = sortedXTops[sortedXTops.size / 2]
        val textXHeightCenterY = (xTopY + baselineY) / 2.0

        // 3. "Ctrl K" chip box and inner text
        val chipSearchStart = fieldInnerRight - 70 * scale
        val chipRowThreshold = innerBg + 5
        val chipBorderRows = (fieldInnerTop..fieldInnerBottom).filter { y ->
            val lit = (chipSearchStart..fieldInnerRight).count { x -> luma(x, y) >= chipRowThreshold }
            lit >= 24 * scale
        }
        assertTrue(chipBorderRows.size >= 2, "Could not find chip top/bottom borders at ${scale}x")
        val chipBoxTop = chipBorderRows.first()
        val chipBoxBottom = chipBorderRows.last()
        val chipBoxCenterY = (chipBoxTop + chipBoxBottom) / 2.0

        val chipMidY = (chipBoxTop + chipBoxBottom) / 2
        val chipLeft = (chipSearchStart..fieldInnerRight).first { x -> luma(x, chipMidY) >= chipRowThreshold }
        val chipRight = (fieldInnerRight downTo chipSearchStart).first { x -> luma(x, chipMidY) >= chipRowThreshold }

        val chipTextPixels = mutableListOf<Int>()
        for (y in (chipBoxTop + scale + 1)..(chipBoxBottom - scale - 1)) {
            for (x in (chipLeft + scale + 1)..(chipRight - scale - 1)) {
                if (luma(x, y) >= inkThreshold) chipTextPixels += y
            }
        }
        assertTrue(chipTextPixels.isNotEmpty(), "No 'Ctrl K' glyph pixels found inside chip at ${scale}x")
        val chipTextCenterY = (chipTextPixels.min() + chipTextPixels.max()) / 2.0

        // Icons.Outlined.Search has a ~2dp transparent inset inside its 24x24 vector viewport.
        val leftInnerPad = (iconLeft - 2 * scale) - fieldLeftBorder
        val rightInnerPad = fieldRightBorder - chipRight

        println(
            "SEARCHBAR_${scale}X: iconCenterY=$iconCenterY, textXHeightCenterY=$textXHeightCenterY, " +
                "chipBoxCenterY=$chipBoxCenterY, chipTextCenterY=$chipTextCenterY, " +
                "leftInnerPad=$leftInnerPad, rightInnerPad=$rightInnerPad",
        )

        val maxRowCenter = maxOf(iconCenterY, textXHeightCenterY, chipBoxCenterY)
        val minRowCenter = minOf(iconCenterY, textXHeightCenterY, chipBoxCenterY)
        val rowSpread = maxRowCenter - minRowCenter
        val chipTextOffset = abs(chipTextCenterY - chipBoxCenterY)
        val chipTextTolerance = 1.0

        assertTrue(
            rowSpread <= 1.0,
            "Vertical center spread ($rowSpread px) exceeded 1.0 px at ${scale}x: " +
                "icon=$iconCenterY, xHeight=$textXHeightCenterY, chipBox=$chipBoxCenterY",
        )
        assertTrue(
            chipTextOffset <= chipTextTolerance,
            "Chip text center ($chipTextCenterY) vs chip box center ($chipBoxCenterY) exceeded $chipTextTolerance px at ${scale}x",
        )
        assertTrue(
            abs(leftInnerPad - rightInnerPad) <= max(1, scale),
            "Left ($leftInnerPad) vs right ($rightInnerPad) inner padding mismatch at ${scale}x",
        )
    }
}
