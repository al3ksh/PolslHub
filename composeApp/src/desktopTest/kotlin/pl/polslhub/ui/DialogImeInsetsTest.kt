package pl.polslhub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.StudentNote
import pl.polslhub.ui.components.GlassFinderField
import pl.polslhub.ui.components.LocalOverlayWindowInsets
import pl.polslhub.ui.components.MoodleLoginDialog
import pl.polslhub.ui.components.OverlaySheetBody
import pl.polslhub.ui.components.OverlayWindowInsets
import pl.polslhub.ui.screens.NotesScreen
import pl.polslhub.ui.theme.PolslFrostedBackdrop
import pl.polslhub.ui.theme.PolslHubTheme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DialogImeInsetsTest {

    @Test
    fun moodleLoginDialogRespectsImeInsetsPinsHeaderAndBringsFocusedFieldIntoView() = runComposeUiTest {
        mainClock.autoAdvance = false
        val phoneWidth = 412.dp
        val phoneHeight = 860.dp
        val statusTop = 28.dp
        val navBottom = 24.dp
        val keyboardHeight = 300.dp

        var imeBottom by mutableStateOf(0.dp)
        var submittedArgs: List<String>? = null

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                CompositionLocalProvider(
                    LocalOverlayWindowInsets provides OverlayWindowInsets(
                        statusTop = statusTop,
                        navBottom = navBottom,
                        imeBottom = imeBottom,
                    ),
                ) {
                    Box(modifier = Modifier.size(phoneWidth, phoneHeight)) {
                        MoodleLoginDialog(
                            visible = true,
                            preselectedSlug = "rau",
                            isSubmitting = false,
                            errorMessage = null,
                            onDismiss = {},
                            onLogin = { slug, _, user, pass ->
                                submittedArgs = listOf(slug, user, pass)
                            },
                        )
                    }
                }
            }
        }

        mainClock.advanceTimeBy(250)
        waitForIdle()

        // Tap the Moodle login field, then simulate the soft keyboard opening asynchronously (0dp -> 300dp).
        val textFields = hasSetTextAction() and hasAnyAncestor(isDialog())
        onAllNodes(textFields)[1].performClick()
        mainClock.advanceTimeByFrame()
        imeBottom = keyboardHeight
        repeat(40) { mainClock.advanceTimeByFrame() }
        waitForIdle()

        val dialogNode = onNode(isDialog()).fetchSemanticsNode()
        val density = dialogNode.layoutInfo.density
        val statusTopPx = with(density) { statusTop.toPx() }
        val visibleBottomPx = dialogNode.boundsInRoot.bottom - with(density) { keyboardHeight.toPx() }

        val titleNode = onNodeWithText("Połącz wydział Moodle")
        titleNode.assertIsDisplayed()
        val titleBounds = titleNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            titleBounds.top >= statusTopPx - 1f && titleBounds.bottom <= visibleBottomPx + 1f,
            "Dialog title should stay pinned below status bar and above keyboard, got $titleBounds (visible y: $statusTopPx..$visibleBottomPx)",
        )

        val closeNode = onNodeWithContentDescription("Zamknij")
        closeNode.assertIsDisplayed()
        val closeBounds = closeNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            closeBounds.top >= statusTopPx - 1f && closeBounds.bottom <= visibleBottomPx + 1f,
            "Close button should stay visible inside dialog header, got $closeBounds",
        )

        val loginLabelNode = onNodeWithText("Login Moodle (PŚ)")
        loginLabelNode.assertIsDisplayed()
        val loginLabelBounds = loginLabelNode.fetchSemanticsNode().boundsInRoot
        val loginFieldNode2 = onAllNodes(textFields)[1]
        loginFieldNode2.assertIsDisplayed()
        loginFieldNode2.assertIsFocused()
        val loginFieldBounds = loginFieldNode2.fetchSemanticsNode().boundsInRoot
        assertTrue(
            loginLabelBounds.top >= titleBounds.bottom - 1f && loginFieldBounds.bottom <= visibleBottomPx + 1f,
            "Focused login field and label should be completely visible above keyboard, label=$loginLabelBounds field=$loginFieldBounds visibleBottom=$visibleBottomPx",
        )

        val submitButton = onNodeWithText("Zaloguj i połącz")
        submitButton.assertIsDisplayed()
        val submitBounds = submitButton.fetchSemanticsNode().boundsInRoot
        assertTrue(
            submitBounds.bottom <= visibleBottomPx + 1f,
            "Primary action button should stay reachable above keyboard, got $submitBounds (visibleBottom=$visibleBottomPx)",
        )

        // Type login and press IME Next ("Dalej") -> focus moves to password field and brings it into view.
        loginFieldNode2.performTextInput("jkowalski")
        loginFieldNode2.performImeAction()
        repeat(40) { mainClock.advanceTimeByFrame() }
        waitForIdle()

        val passwordFieldNode = onAllNodes(textFields)[2]
        passwordFieldNode.assertIsFocused()
        passwordFieldNode.assertIsDisplayed()
        val passwordBounds = passwordFieldNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            passwordBounds.top >= titleBounds.bottom - 1f && passwordBounds.bottom <= visibleBottomPx + 1f,
            "Password field should scroll into view above keyboard after Next IME action, got $passwordBounds (visibleBottom=$visibleBottomPx)",
        )

        // Pressing IME Done while password is blank must NOT submit.
        passwordFieldNode.performImeAction()
        mainClock.advanceTimeBy(100)
        waitForIdle()
        assertEquals(null, submittedArgs, "IME Done must not submit when password is blank")

        // Type password and press IME Done -> submits login.
        onNode(isFocused()).performTextInput("tajneHaslo")
        onNode(isFocused()).performImeAction()
        mainClock.advanceTimeBy(100)
        waitForIdle()
        assertEquals(listOf("rau", "jkowalski", "tajneHaslo"), submittedArgs)
    }

    @Test
    fun moodleLoginDialogCollapsesFacultyListAfterPickAndKeepsFocusedLoginAboveKeyboard() = runComposeUiTest {
        mainClock.autoAdvance = false
        val keyboardHeight = 300.dp
        var imeBottom by mutableStateOf(0.dp)
        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                CompositionLocalProvider(
                    LocalOverlayWindowInsets provides OverlayWindowInsets(
                        statusTop = 28.dp,
                        navBottom = 24.dp,
                        imeBottom = imeBottom,
                    ),
                ) {
                    Box(modifier = Modifier.size(412.dp, 760.dp)) {
                        MoodleLoginDialog(
                            visible = true,
                            preselectedSlug = "rau",
                            isSubmitting = false,
                            errorMessage = null,
                            onDismiss = {},
                            onLogin = { _, _, _, _ -> },
                        )
                    }
                }
            }
        }
        mainClock.advanceTimeBy(250)
        waitForIdle()
        val textFields = hasSetTextAction() and hasAnyAncestor(isDialog())
        assertEquals(3, onAllNodes(textFields).fetchSemanticsNodes().size, "search + login + password before pick")

        onNode(hasText("Wydział AEiI — rau1", substring = true)).performClick()
        mainClock.advanceTimeBy(100)
        waitForIdle()
        // Search field and list are gone; only login + password remain, plus a way back.
        assertEquals(2, onAllNodes(textFields).fetchSemanticsNodes().size, "faculty picker should collapse after choosing")
        onNodeWithText("Zmień wydział").assertExists()

        onAllNodes(textFields)[0].performClick()
        mainClock.advanceTimeByFrame()
        imeBottom = keyboardHeight
        repeat(40) { mainClock.advanceTimeByFrame() }
        waitForIdle()

        val dialogNode = onNode(isDialog()).fetchSemanticsNode()
        val visibleBottomPx = dialogNode.boundsInRoot.bottom - with(dialogNode.layoutInfo.density) { keyboardHeight.toPx() }
        val login = onAllNodes(textFields)[0]
        login.assertIsFocused()
        login.assertIsDisplayed()
        val bounds = login.fetchSemanticsNode().boundsInRoot
        assertTrue(bounds.bottom <= visibleBottomPx + 1f, "Focused login field must be above keyboard, got $bounds visibleBottom=$visibleBottomPx")
        login.performTextInput("jkowalski")
        repeat(10) { mainClock.advanceTimeByFrame() }
        val after = onAllNodes(textFields)[0].fetchSemanticsNode().boundsInRoot
        assertTrue(after.bottom <= visibleBottomPx + 1f, "Field stays visible while typing, got $after")
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun overlaySheetBodyRespectsImeInsetsAndKeepsSearchReachable() = runComposeUiTest {
        mainClock.autoAdvance = false
        val phoneWidth = 360.dp
        val phoneHeight = 740.dp
        val keyboardHeight = 300.dp

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                CompositionLocalProvider(
                    LocalOverlayWindowInsets provides OverlayWindowInsets(
                        statusTop = 28.dp,
                        navBottom = 24.dp,
                        imeBottom = keyboardHeight,
                    ),
                ) {
                    Box(modifier = Modifier.size(phoneWidth, phoneHeight)) {
                        Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                            OverlaySheetBody {
                                var query by remember { mutableStateOf("") }
                                Text("Przypisz przedmiot", modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                                Column(modifier = Modifier.weight(1f, fill = false).heightIn(max = 520.dp).padding(horizontal = 8.dp)) {
                                    GlassFinderField(
                                        query = query,
                                        onQueryChange = { query = it },
                                        placeholder = "Szukaj przedmiotu",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    LazyColumn(modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
                                        items((1..20).toList()) { i ->
                                            Text("Przedmiot $i", modifier = Modifier.padding(12.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        mainClock.advanceTimeBy(150)
        waitForIdle()

        val searchNode = onNodeWithText("Szukaj przedmiotu")
        searchNode.assertIsDisplayed()
        val density = searchNode.fetchSemanticsNode().layoutInfo.density
        val visibleBottomPx = with(density) { (phoneHeight - keyboardHeight).toPx() }
        val searchBounds = searchNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            searchBounds.bottom <= visibleBottomPx + 1f,
            "Sheet search field must remain above keyboard, got $searchBounds (visibleBottom=$visibleBottomPx)",
        )
        val firstItemBounds = onNodeWithText("Przedmiot 1").fetchSemanticsNode().boundsInRoot
        assertTrue(
            firstItemBounds.bottom <= visibleBottomPx + 1f,
            "Sheet list items must remain above keyboard, got $firstItemBounds (visibleBottom=$visibleBottomPx)",
        )
    }

    @Test
    fun noteEditorDialogRespectsImeInsetsOnCompactPhone() = runComposeUiTest {
        mainClock.autoAdvance = false
        val phoneWidth = 360.dp
        val phoneHeight = 740.dp
        val statusTop = 28.dp
        val navBottom = 24.dp
        val keyboardHeight = 300.dp

        setContent {
            PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                CompositionLocalProvider(
                    LocalOverlayWindowInsets provides OverlayWindowInsets(
                        statusTop = statusTop,
                        navBottom = navBottom,
                        imeBottom = keyboardHeight,
                    ),
                ) {
                    Box(modifier = Modifier.size(phoneWidth, phoneHeight)) {
                        NotesScreen(
                            state = PolslHubUiState(
                                themePreset = ThemePreset.OBSIDIAN,
                                notes = emptyList(),
                                selectedNoteId = PolslHubViewModel.NEW_NOTE_ID,
                            ),
                            isWide = false,
                            contentBottomPadding = PaddingValues(bottom = 16.dp),
                            onSelectNote = {},
                            onSaveNote = { _, _, _, _, _, _, _ -> },
                            onTogglePin = {},
                            onDeleteNote = {},
                            onSyncNow = {},
                        )
                    }
                }
            }
        }

        mainClock.advanceTimeBy(250)
        waitForIdle()

        val dialogNode = onNode(isDialog()).fetchSemanticsNode()
        val density = dialogNode.layoutInfo.density
        val statusTopPx = with(density) { statusTop.toPx() }
        val visibleBottomPx = dialogNode.boundsInRoot.bottom - with(density) { keyboardHeight.toPx() }

        val titleNode = onNode(hasText("Nowa notatka") and hasAnyAncestor(isDialog()))
        titleNode.assertIsDisplayed()
        val titleBounds = titleNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            titleBounds.top >= statusTopPx - 1f && titleBounds.bottom <= visibleBottomPx + 1f,
            "Note editor title must stay pinned above keyboard, got $titleBounds",
        )

        val saveBtn = onNodeWithText("Zapisz")
        saveBtn.assertIsDisplayed()
        assertTrue(
            saveBtn.fetchSemanticsNode().boundsInRoot.bottom <= visibleBottomPx + 1f,
            "Save button must remain above keyboard",
        )

        // Tap body field (index 1 in dialog text fields) -> brought into view above keyboard & pinned actions.
        val bodyField = onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[1]
        bodyField.performClick()
        mainClock.advanceTimeBy(300)
        waitForIdle()
        bodyField.assertIsFocused()
        bodyField.assertIsDisplayed()
        val bodyBounds = bodyField.fetchSemanticsNode().boundsInRoot
        val saveTop = saveBtn.fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            bodyBounds.top >= titleBounds.bottom - 1f && bodyBounds.bottom <= saveTop + 2f,
            "Focused note body field should scroll into view above footer/keyboard, body=$bodyBounds saveTop=$saveTop",
        )
    }

    @Test
    fun renderImeDialogsQaSnapshots() {
        val outputDirProp = System.getenv("POLSLHUB_QA_SCREENSHOT_DIR")?.takeIf { it.isNotBlank() }
            ?: System.getProperty("polslhub.qa.screenshotDir")?.takeIf { it.isNotBlank() }
        val outputDir = File(outputDirProp ?: "build/ime-qa").apply { mkdirs() }

        fun SemanticsNode.joinedText(): String? =
            config.getOrNull(SemanticsProperties.EditableText)?.text
                ?: config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }

        fun allSemantics(scene: ImageComposeScene): List<SemanticsNode> {
            val composeScene = ImageComposeScene::class.java.getDeclaredField("scene")
                .apply { isAccessible = true }
                .get(scene)
            val nodes = mutableListOf<SemanticsNode>()
            val mainOwner = composeScene.javaClass.getDeclaredField("mainOwner")
                .apply { isAccessible = true }
                .get(composeScene)
            val mainSemanticsOwner = mainOwner.javaClass.getMethod("getSemanticsOwner")
                .invoke(mainOwner) as SemanticsOwner
            nodes += mainSemanticsOwner.getAllSemanticsNodes(mergingEnabled = false)
            val layers = composeScene.javaClass.getDeclaredField("layers")
                .apply { isAccessible = true }
                .get(composeScene) as? Iterable<*>
            layers?.forEach { layer ->
                if (layer != null) {
                    val ownerField = layer.javaClass.declaredFields.firstOrNull {
                        it.name.contains("owner", ignoreCase = true)
                    }
                    val ownerObj = if (ownerField != null) {
                        ownerField.apply { isAccessible = true }.get(layer)
                    } else {
                        layer
                    }
                    val sOwner = runCatching {
                        ownerObj?.javaClass?.getMethod("getSemanticsOwner")?.invoke(ownerObj) as? SemanticsOwner
                    }.getOrNull()
                    if (sOwner != null) {
                        nodes += sOwner.getAllSemanticsNodes(mergingEnabled = false)
                    }
                }
            }
            return nodes
        }

        fun tapNodeCenter(scene: ImageComposeScene, node: SemanticsNode, nanoTime: Long): Long {
            val center = node.boundsInRoot.center
            var t = nanoTime
            scene.sendPointerEvent(
                PointerEventType.Press,
                Offset(center.x, center.y),
                type = PointerType.Touch,
                timeMillis = t / 1_000_000L,
            )
            t += 16_000_000L
            scene.render(t)
            scene.sendPointerEvent(
                PointerEventType.Release,
                Offset(center.x, center.y),
                type = PointerType.Touch,
                timeMillis = t / 1_000_000L,
            )
            repeat(12) {
                t += 32_000_000L
                scene.render(t)
            }
            return t
        }

        fun scrollDialogBodyDown(scene: ImageComposeScene, widthDp: Int, heightDp: Int, density: Float, imeDp: Int, nanoTime: Long): Long {
            var t = nanoTime
            val targetPos = Offset((widthDp * density) / 2f, ((heightDp - imeDp - 110).coerceAtLeast(180)) * density)
            repeat(12) {
                scene.sendPointerEvent(
                    PointerEventType.Scroll,
                    targetPos,
                    scrollDelta = Offset(0f, 12f),
                    timeMillis = t / 1_000_000L,
                )
                t += 16_000_000L
                scene.render(t)
            }
            // Let the desktop mouse-wheel scroll animation settle before subsequent taps.
            repeat(20) {
                t += 32_000_000L
                scene.render(t)
            }
            return t
        }

        fun renderImeScenario(
            fileName: String,
            widthDp: Int,
            heightDp: Int,
            density: Float,
            imeDp: Int,
            focusTargetPlaceholder: String? = null,
            toggleCustomSlug: Boolean = false,
            scrollBeforeTarget: Boolean = false,
            content: @androidx.compose.runtime.Composable () -> Unit,
        ) {
            val scene = ImageComposeScene(
                width = (widthDp * density).toInt(),
                height = (heightDp * density).toInt(),
                density = Density(density),
                coroutineContext = Dispatchers.Unconfined,
            ) {
                PolslHubTheme(ThemePreset.OBSIDIAN, null, null) {
                    CompositionLocalProvider(
                        LocalOverlayWindowInsets provides OverlayWindowInsets(
                            statusTop = 28.dp,
                            navBottom = 24.dp,
                            imeBottom = imeDp.dp,
                        ),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PolslFrostedBackdrop(
                                preset = ThemePreset.OBSIDIAN,
                                solid = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                            // Visual guides showing simulated status bar (top 28dp) and soft keyboard (bottom imeDp).
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .background(Color(0x99000000))
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text("STATUS BAR (28dp)", color = Color(0xCCFFFFFF))
                            }
                            if (imeDp > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(imeDp.dp)
                                        .background(Color(0xE612151C)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("SOFT KEYBOARD (${imeDp}dp IME)", color = Color(0xCCFFFFFF))
                                }
                            }
                            content()
                        }
                    }
                }
            }
            try {
                var t = 0L
                repeat(8) {
                    scene.render(t)
                    t += 40_000_000L
                }
                if (scrollBeforeTarget) {
                    t = scrollDialogBodyDown(scene, widthDp, heightDp, density, imeDp, t)
                }
                if (toggleCustomSlug) {
                    val slugBtn = allSemantics(scene).firstOrNull { it.joinedText()?.contains("Własny slug") == true }
                    assertTrue(slugBtn != null, "Expected 'Własny slug' button in $fileName")
                    t = tapNodeCenter(scene, slugBtn, t)
                    val customLabel = allSemantics(scene).firstOrNull {
                        it.joinedText()?.contains("Slug lub URL na platforma.polsl.pl") == true
                    }
                    assertTrue(
                        customLabel != null,
                        "Expected custom slug field to appear after tapping 'Własny slug' in $fileName (btnBounds=${slugBtn.boundsInRoot})",
                    )
                    t = scrollDialogBodyDown(scene, widthDp, heightDp, density, imeDp, t)
                }
                if (focusTargetPlaceholder != null) {
                    val target = allSemantics(scene).firstOrNull { node ->
                        val text = node.joinedText() ?: return@firstOrNull false
                        text.contains(focusTargetPlaceholder) &&
                            (focusTargetPlaceholder != "rau" || node.config.getOrNull(SemanticsActions.SetText) != null)
                    }
                    assertTrue(target != null, "Expected target '$focusTargetPlaceholder' in $fileName")
                    t = tapNodeCenter(scene, target, t)
                }
                val image = scene.render(t)
                val png = image.encodeToData(EncodedImageFormat.PNG)?.bytes
                assertTrue(png != null && png.isNotEmpty(), "PNG encoding failed for $fileName")
                File(outputDir, fileName).writeBytes(png)
            } finally {
                scene.close()
            }
        }

        renderImeScenario(
            fileName = "phone_moodle_ime_login_focused.png",
            widthDp = 412,
            heightDp = 860,
            density = 2f,
            imeDp = 300,
            focusTargetPlaceholder = "np. jkowalski",
        ) {
            MoodleLoginDialog(
                visible = true,
                preselectedSlug = "rau3",
                isSubmitting = false,
                errorMessage = null,
                onDismiss = {},
                onLogin = { _, _, _, _ -> },
            )
        }

        renderImeScenario(
            fileName = "phone_moodle_ime_password_focused.png",
            widthDp = 412,
            heightDp = 860,
            density = 2f,
            imeDp = 300,
            focusTargetPlaceholder = "Hasło nie jest zapisywane",
            scrollBeforeTarget = true,
        ) {
            MoodleLoginDialog(
                visible = true,
                preselectedSlug = "rau3",
                isSubmitting = false,
                errorMessage = null,
                onDismiss = {},
                onLogin = { _, _, _, _ -> },
            )
        }

        renderImeScenario(
            fileName = "phone_moodle_ime_custom_slug_360x740.png",
            widthDp = 360,
            heightDp = 740,
            density = 2f,
            imeDp = 300,
            toggleCustomSlug = true,
            focusTargetPlaceholder = "rau",
            scrollBeforeTarget = true,
        ) {
            MoodleLoginDialog(
                visible = true,
                preselectedSlug = "rau",
                isSubmitting = false,
                errorMessage = null,
                onDismiss = {},
                onLogin = { _, _, _, _ -> },
            )
        }

        renderImeScenario(
            fileName = "phone_note_editor_ime.png",
            widthDp = 412,
            heightDp = 860,
            density = 2f,
            imeDp = 300,
            focusTargetPlaceholder = "Powtórzyć grafy",
        ) {
            NotesScreen(
                state = PolslHubUiState(
                    themePreset = ThemePreset.OBSIDIAN,
                    notes = listOf(
                        StudentNote(
                            id = "n1",
                            title = "Kolokwium z Algorytmów",
                            body = "Powtórzyć grafy i drzewa BST.",
                            updatedAtEpochMs = 1_799_000_000_000L,
                        ),
                    ),
                    selectedNoteId = "n1",
                ),
                isWide = false,
                contentBottomPadding = PaddingValues(bottom = 16.dp),
                onSelectNote = {},
                onSaveNote = { _, _, _, _, _, _, _ -> },
                onTogglePin = {},
                onDeleteNote = {},
                onSyncNow = {},
            )
        }
    }
}
