package pl.polslhub

import pl.polslhub.ui.screens.OnboardingScreen
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.compositeOver
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import pl.polslhub.app.AppContainer
import pl.polslhub.demo.DemoModeSupport
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.platform.PlatformBackHandler
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.ui.SettingsScrollTarget
import pl.polslhub.ui.ScheduleViewMode
import pl.polslhub.ui.UiBannerMessage
import pl.polslhub.ui.screens.LocalModuleFileSave
import pl.polslhub.ui.components.CommandPaletteDialog
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.LocalOverlayHazeState
import pl.polslhub.ui.components.LocalOverlayWindowInsets
import pl.polslhub.ui.components.rememberOverlayWindowInsets
import pl.polslhub.ui.components.supportsMailOverlayBlur
import pl.polslhub.ui.components.overlaySurfaceColor
import pl.polslhub.ui.components.swipeUpToDismiss
import pl.polslhub.ui.components.UpdateDetailsDialog
import pl.polslhub.ui.components.PdfViewerDialog
import pl.polslhub.ui.components.PullToRefreshWrapper
import pl.polslhub.ui.components.AddPlanDialog
import pl.polslhub.ui.components.AssignmentDetailDialog
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.LessonDetailDialog
import pl.polslhub.ui.components.MoodleLoginDialog
import pl.polslhub.ui.components.PolslHubGeometricEmblem
import pl.polslhub.ui.components.ProgressiveBlurEdge
import pl.polslhub.ui.components.ProgressiveEdgeBlur
import pl.polslhub.ui.components.UsosOAuthDialog
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.screens.ChangesScreen
import pl.polslhub.ui.screens.CoursesScreen
import pl.polslhub.ui.screens.DeadlinesScreen
import pl.polslhub.ui.screens.GradesScreen
import pl.polslhub.ui.screens.MailScreen
import pl.polslhub.ui.screens.NotesScreen
import pl.polslhub.ui.screens.ScheduleScreen
import pl.polslhub.ui.screens.SettingsScreen
import pl.polslhub.ui.screens.findLinkedNoteForLesson
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.app.ThemePreset
import pl.polslhub.ui.theme.LocalBottomChromePadding
import pl.polslhub.ui.theme.LocalChromeHazeState
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PerfFlags
import pl.polslhub.ui.theme.PolslFrostedBackdrop
import pl.polslhub.ui.theme.PolslHubTheme
import pl.polslhub.ui.theme.floatingGlassBevel
import pl.polslhub.ui.theme.floatingGlassSurface
import pl.polslhub.ui.theme.frostedGlass
import pl.polslhub.ui.theme.presetBackgroundColor

enum class AppDestination(
    val label: String,
    val shortLabel: String,
    val icon: ImageVector,
    val description: String,
) {
    TIMETABLE(
        label = "Plan zajęć",
        shortLabel = "Plan",
        icon = Icons.Outlined.CalendarMonth,
        description = "Plan zajęć USOS z nałożonymi terminami Moodle",
    ),
    CHANGES(
        label = "Powiadomienia",
        shortLabel = "Powiadomienia",
        icon = Icons.Outlined.NotificationsActive,
        description = "Historia zmian wykrytych w planie zajęć",
    ),
    DEADLINES(
        label = "Terminy",
        shortLabel = "Terminy",
        icon = Icons.AutoMirrored.Outlined.EventNote,
        description = "Nadchodzące zadania i terminy z Moodle",
    ),
    GRADES(
        label = "Oceny",
        shortLabel = "Oceny",
        icon = Icons.Outlined.School,
        description = "Oceny z USOS oraz Moodle",
    ),
    COURSES(
        label = "Kursy",
        shortLabel = "Kursy",
        icon = Icons.Outlined.Book,
        description = "Kursy Moodle, sekcje i pliki do pobrania",
    ),
    NOTES(
        label = "Notatki",
        shortLabel = "Notatki",
        icon = Icons.Outlined.StickyNote2,
        description = "Notatki studenckie powiązane z zajęciami i kursami",
    ),
    MAIL(
        label = "Poczta",
        shortLabel = "Poczta",
        icon = Icons.Outlined.Mail,
        description = "Poczta studencka @student.polsl.pl (Outlook)",
    ),
    SETTINGS(
        label = "Ustawienia",
        shortLabel = "Ustawienia",
        icon = Icons.Outlined.Settings,
        description = "Konto USOS, dodatkowe plany, Moodle i wygląd",
    );

    companion object {
        val primaryTabs: List<AppDestination> = listOf(
            TIMETABLE,
            GRADES,
            COURSES,
            NOTES,
            MAIL,
        )

        val desktopTabs: List<AppDestination> = listOf(
            TIMETABLE,
            CHANGES,
            GRADES,
            COURSES,
            NOTES,
            MAIL,
        )
    }
}

@Composable
fun App(
    container: AppContainer,
    viewModelOverride: PolslHubViewModel? = null,
    onEnterDemoMode: (() -> Unit)? = null,
    onExitDemoMode: (() -> Unit)? = null,
) {
    val viewModel = remember(container, viewModelOverride) { viewModelOverride ?: container.createViewModel() }
    DisposableEffect(viewModel, viewModelOverride) {
        onDispose {
            if (viewModelOverride == null) {
                viewModel.close()
            }
        }
    }

    val state by viewModel.uiState.collectAsState()
    // Re-tapping "Plan" while the Plan tab is open jumps to today (day pager + scroll to now).
    val onNavSelect: (AppDestination) -> Unit = { destination ->
        if (destination == AppDestination.TIMETABLE && state.currentDestination == AppDestination.TIMETABLE) {
            viewModel.jumpToToday()
        } else {
            viewModel.selectDestination(destination)
        }
    }
    val chromeHazeState = remember { HazeState() }

    LaunchedEffect(state.banner?.id) {
        val banner = state.banner ?: return@LaunchedEffect
        delay(if (banner.actions.isEmpty()) 5_500L else 9_000L)
        if (state.banner?.id == banner.id) {
            viewModel.dismissBanner()
        }
    }

    // Overlay cards (menus, sheets, dialogs, banner) blur the app content beneath their own bounds through
    // this state. Off on API < 31 / when the setting is off / when POLSLHUB_NO_BLUR=1 / on Android Mail.
    val overlayHaze = if (state.overlayBlurEnabled && PlatformInfo.supportsOverlayBlur &&
        !PerfFlags.noBlur && (state.currentDestination != AppDestination.MAIL || supportsMailOverlayBlur)
    ) chromeHazeState else null

    PolslHubTheme(
        preset = state.themePreset,
        backdropHazeState = null,
        chromeHazeState = chromeHazeState,
    ) {
      CompositionLocalProvider(
        LocalOverlayHazeState provides overlayHaze,
        pl.polslhub.ui.components.LocalOpenLessonNote provides viewModel::openNoteFromLesson,
      ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 720.dp
            val useDockedLessonInspector = maxWidth >= 960.dp
            var clearHistoryRequest by remember { mutableStateOf(0) }
            val showTopBell = !isWide &&
                state.currentDestination != AppDestination.SETTINGS &&
                state.currentDestination != AppDestination.CHANGES

            // The native mail reader replaces the inbox on phones.
            val isMailReaderOpen = !isWide && state.currentDestination == AppDestination.MAIL &&
                state.isOutlookLoggedIn && state.selectedMailMessage != null

            // Pushed sub-screens (phone): floating back button top-right, no bottom nav.
            val isPushedScreen = !isWide && (
                isMailReaderOpen ||
                state.currentDestination == AppDestination.SETTINGS ||
                    state.currentDestination == AppDestination.CHANGES ||
                    (state.currentDestination == AppDestination.COURSES && state.selectedCourseKey != null)
                )

            // Navigation history (phone back gesture). COURSES <-> DEADLINES switching replaces, not pushes.
            val navHistory = remember { mutableStateListOf<AppDestination>() }
            var lastDestination by remember { mutableStateOf(state.currentDestination) }
            var suppressHistoryPush by remember { mutableStateOf(false) }
            var exitArmed by remember { mutableStateOf(false) }
            val currentDestination = state.currentDestination
            LaunchedEffect(currentDestination) {
                val previous = lastDestination
                lastDestination = currentDestination
                if (previous == currentDestination) return@LaunchedEffect
                exitArmed = false
                if (suppressHistoryPush) {
                    suppressHistoryPush = false
                    return@LaunchedEffect
                }
                if (currentDestination == AppDestination.TIMETABLE) {
                    navHistory.clear()
                } else if (!(previous.isCoursesGroup() && currentDestination.isCoursesGroup())) {
                    navHistory.removeAll { it == currentDestination || it == previous }
                    navHistory.add(previous)
                    while (navHistory.size > 24) navHistory.removeAt(0)
                }
            }
            val atNavRoot = currentDestination == AppDestination.TIMETABLE && navHistory.isEmpty()
            val navigateBack: () -> Unit = {
                var target: AppDestination? = null
                while (navHistory.isNotEmpty() && target == null) {
                    val candidate = navHistory.removeAt(navHistory.lastIndex)
                    if (candidate != currentDestination) target = candidate
                }
                if (target == null && currentDestination != AppDestination.TIMETABLE) {
                    target = AppDestination.TIMETABLE
                }
                if (target != null) {
                    suppressHistoryPush = true
                    viewModel.selectDestination(target)
                }
            }
            LaunchedEffect(exitArmed) {
                if (exitArmed) {
                    delay(2_000L)
                    exitArmed = false
                }
            }
            // Registered before ScreenContent so screen-level handlers (course detail, mail reader/WebView)
            // composed later take priority.
            PlatformBackHandler(
                // Wide layouts (desktop/tablet) only handle back while there is history; at the root the
                // platform default applies (desktop: nothing, no double-back-to-exit).
                enabled = !state.showOnboarding &&
                    if (isWide) !atNavRoot else !(atNavRoot && exitArmed),
            ) {
                if (atNavRoot) {
                    exitArmed = true
                } else {
                    navigateBack()
                }
            }

            LaunchedEffect(isWide) {
                viewModel.applyResponsiveDefaultScheduleMode(isWide)
            }

            // Apply the responsive default synchronously on the first frame so desktop/tablet never
            // flashes "Dziś" before switching to "Tydzień".
            val effectiveState = if (!state.scheduleModeUserSelected) {
                val responsiveMode = if (isWide) ScheduleViewMode.WEEK else ScheduleViewMode.DAY
                if (state.scheduleMode != responsiveMode) state.copy(scheduleMode = responsiveMode) else state
            } else {
                state
            }

            // Disable Haze capture on the Android Mail WebView screen (so native WebView is never
            // recorded into an offscreen RenderNode) and whenever live blur is disabled/unsupported.
            val useChromeHaze = !isWide &&
                state.currentDestination != AppDestination.MAIL &&
                state.overlayBlurEnabled &&
                PlatformInfo.supportsOverlayBlur &&
                !PerfFlags.noBlur
            // Pill (~60dp) + bottom margin (10dp) + breathing gap (22dp) + system nav/gesture bar inset.
            val phoneBottomChromePadding = if (!isWide) {
                (if (isPushedScreen) 16.dp else 92.dp) + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            } else {
                0.dp
            }

            CompositionLocalProvider(
                LocalChromeHazeState provides if (useChromeHaze) chromeHazeState else null,
                LocalBottomChromePadding provides phoneBottomChromePadding,
                pl.polslhub.ui.util.LocalSectionStateStore provides container.sectionStateStore,
            ) {
                // Layer 0: Frosted organic backdrop (Haze capture enabled only on compact phone layout)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (useChromeHaze || overlayHaze != null) Modifier.hazeSource(state = chromeHazeState) else Modifier),
                ) {
                    PolslFrostedBackdrop(
                        preset = state.themePreset,
                        solid = isWide,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Layer 1: Main Screen Content
                    if (isWide) {
                        val wideBottomInsets = LocalOverlayWindowInsets.current?.let {
                            WindowInsets(bottom = it.bottomClearance)
                        } ?: WindowInsets.navigationBars.union(WindowInsets.ime)
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .windowInsetsPadding(wideBottomInsets),
                        ) {
                            FlatNavigationSidebar(
                                state = state,
                                onSelectDestination = onNavSelect,
                                onOpenCommandPalette = viewModel::openCommandPalette,
                                modifier = Modifier
                                    .width(214.dp)
                                    .fillMaxHeight(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(1.dp)
                                    .background(LocalPolslColors.current.divider),
                            )
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                ScreenContent(
                                    state = effectiveState,
                                    isWide = true,
                                    useDockedLessonInspector = useDockedLessonInspector,
                                    contentBottomPadding = PaddingValues(bottom = 14.dp),
                                    viewModel = viewModel,
                                    container = container,
                                    onSettingsBack = navigateBack,
                                    onEnterDemoMode = onEnterDemoMode,
                                    onExitDemoMode = onExitDemoMode,
                                )
                            }
                        }
                    } else {
                        val overlayInsets = rememberOverlayWindowInsets()
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .padding(bottom = overlayInsets.imeBottom),
                        ) {
                            ScreenContent(
                                state = effectiveState,
                                isWide = false,
                                useDockedLessonInspector = false,
                                contentBottomPadding = PaddingValues(
                                    bottom = (phoneBottomChromePadding - overlayInsets.imeBottom).coerceAtLeast(16.dp),
                                ),
                                viewModel = viewModel,
                                container = container,
                                onSettingsBack = navigateBack,
                                onEnterDemoMode = onEnterDemoMode,
                                onExitDemoMode = onExitDemoMode,
                                clearHistoryRequest = clearHistoryRequest,
                            )
                        }
                    }
                }

                // Layer 2: Floating Frosted Navigation Chrome (phone only; wide uses docked FlatNavigationSidebar)
                if (!isWide) {
                    AnimatedVisibility(
                        visible = state.currentDestination != AppDestination.TIMETABLE,
                        enter = fadeIn(tween(160)),
                        exit = fadeOut(tween(120)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 12.dp, end = 12.dp),
                    ) {
                        PhoneFloatingTopActions(
                            showBell = showTopBell,
                            showSettings = !(isMailReaderOpen || state.currentDestination == AppDestination.SETTINGS || (state.currentDestination == AppDestination.COURSES && state.selectedCourseKey != null)),
                            onBack = if (isPushedScreen) {
                                {
                                    when {
                                        isMailReaderOpen -> viewModel.selectMailMessage(null)
                                        state.currentDestination == AppDestination.COURSES -> viewModel.selectCourse(null)
                                        state.currentDestination == AppDestination.SETTINGS && state.settingsCategory != null ->
                                            viewModel.selectSettingsCategory(null)
                                        else -> navigateBack()
                                    }
                                }
                            } else null,
                            unseenNotificationsCount = state.unseenNotificationsCount,
                            hasPendingUpdate = state.update.hasPendingUpdate,
                            liveBlurEnabled = state.overlayBlurEnabled,
                            onOpenNotifications = { viewModel.selectDestination(AppDestination.CHANGES) },
                            onOpenSettings = { viewModel.selectDestination(AppDestination.SETTINGS) },
                            onClearHistory = if (state.currentDestination == AppDestination.CHANGES && state.notificationHistory.isNotEmpty()) {
                                { clearHistoryRequest++ }
                            } else null,
                        )
                    }

                    // Notes "+ Nowa": hosted here (outside the hazeSource content) so it blurs the list like the nav pill.
                    AnimatedVisibility(
                        visible = state.currentDestination == AppDestination.NOTES && state.selectedNoteId == null,
                        enter = fadeIn(tween(160)),
                        exit = fadeOut(tween(120)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = phoneBottomChromePadding + 8.dp),
                    ) {
                        val fabColors = LocalPolslColors.current
                        val fabHaze = LocalChromeHazeState.current
                        val fabLive = state.overlayBlurEnabled && fabHaze != null &&
                            PlatformInfo.supportsOverlayBlur && !PerfFlags.noBlur
                        val fabTint = if (fabColors.isLight) fabColors.accent else fabColors.accent.copy(alpha = 0.55f)
                        GlassPill(
                            onClick = { viewModel.selectNote(PolslHubViewModel.NEW_NOTE_ID) },
                            tint = if (fabLive) fabTint.copy(alpha = if (fabColors.isLight) 0.50f else 0.34f) else fabTint,
                            hazeState = fabHaze,
                            enableLiveBlur = fabLive,
                            blurRadius = 28.dp,
                            backgroundColor = if (fabLive) presetBackgroundColor(fabColors.preset) else Color.Transparent,
                            strongBorder = true,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Nowa notatka",
                                tint = if (fabColors.isLight) fabColors.onAccent else fabColors.textPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Nowa",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (fabColors.isLight) fabColors.onAccent else fabColors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = !isPushedScreen,
                        enter = fadeIn(tween(160)),
                        exit = fadeOut(tween(120)),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        PhoneFloatingBottomNav(
                            state = state,
                            onSelectDestination = onNavSelect,
                        )
                    }
                }
            }

            // Floating Status Banner / Toast. Keep the last banner around so the exit animation has content.
            var lastBanner by remember { mutableStateOf(state.banner) }
            if (state.banner != null) lastBanner = state.banner
            AnimatedVisibility(
                visible = state.banner != null,
                enter = fadeIn(tween(220)) + slideInVertically(tween(280)) { -it },
                exit = fadeOut(tween(220)) + slideOutVertically(tween(260)) { -it },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                lastBanner?.let { banner ->
                    FloatingStatusBanner(
                        banner = banner,
                        modifier = Modifier.swipeUpToDismiss(key = banner.id, onDismiss = viewModel::dismissBanner),
                        // Live blur only where the chrome haze source is attached (compact layout);
                        // otherwise hazeEffect has nothing to sample and renders see-through.
                        // Banners don't trigger a WebView freeze-frame, so keep them opaque on Mail.
                        hazeState = (if (state.currentDestination != AppDestination.MAIL) overlayHaze else null)
                            ?: if (useChromeHaze) chromeHazeState else null,
                        onDismiss = viewModel::dismissBanner,
                        onAuthAction = {
                            viewModel.dismissBanner()
                            if (banner.authRequiredProvider == "usos") {
                                viewModel.startUsosLogin()
                            } else if (banner.authRequiredProvider?.startsWith("moodle:") == true) {
                                val slug = banner.authRequiredProvider.removePrefix("moodle:")
                                viewModel.openMoodleLoginDialog(slug)
                            }
                        },
                    )
                }
            }

            // In-app updater: silent check on start; UI lives in Settings (card + dot badge on the Settings entry).
            LaunchedEffect(Unit) { viewModel.autoCheckForUpdates() }
            UpdateDetailsDialog(
                state = state.update,
                onDismiss = { viewModel.showUpdateDetails(false) },
                onDownload = viewModel::startUpdateDownload,
                onInstall = viewModel::installUpdate,
                onSkip = viewModel::skipUpdateVersion,
            )

            // Double-back-to-exit hint, floating just above the bottom navbar (phone only).
            AnimatedVisibility(
                visible = exitArmed && !isWide,
                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 82.dp),
            ) {
                ExitHintPill(hazeState = if (useChromeHaze) chromeHazeState else null)
            }

            // Modals (on desktop timetable, lesson details open in the docked right inspector panel)
            val showModalLessonDialog = !(useDockedLessonInspector && state.currentDestination == AppDestination.TIMETABLE)
            if (showModalLessonDialog) {
                state.inspectedLesson?.let { lesson ->
                    LessonDetailDialog(
                        lesson = lesson,
                        onDismiss = { viewModel.inspectLesson(null) },
                        onCheckLecturerPlan = viewModel::openLecturerPlanLookup,
                        onCheckRoomPlan = viewModel::openRoomPlanLookup,
                        onGoToCourses = if (state.moodleCourses.isNotEmpty()) {
                            viewModel::openCoursesForInspectedLesson
                        } else {
                            null
                        },
                        linkedNote = findLinkedNoteForLesson(lesson, state.notes),
                        onSaveNote = viewModel::saveNote,
                    )
                }
            }

            CommandPaletteDialog(
                state = state,
                onDismiss = viewModel::closeCommandPalette,
                onInspectLesson = { lesson ->
                    viewModel.selectDestination(AppDestination.TIMETABLE)
                    viewModel.selectDate(DateTimeFormatters.toLocalDate(lesson.startEpochMs))
                    viewModel.inspectLesson(lesson)
                },
                onSelectCourse = { course ->
                    viewModel.selectDestination(AppDestination.COURSES)
                    viewModel.selectCourse(course)
                },
                onOpenNote = { noteId ->
                    viewModel.selectDestination(AppDestination.NOTES)
                    viewModel.selectNote(noteId)
                },
                onNewNote = {
                    viewModel.selectDestination(AppDestination.NOTES)
                    viewModel.selectNote(PolslHubViewModel.NEW_NOTE_ID)
                },
                onOpenGradesTab = { tab ->
                    viewModel.selectDestination(AppDestination.GRADES)
                    viewModel.selectGradesTab(tab)
                },
                onSyncAll = viewModel::syncAllNow,
                onOpenOutlookWeb = viewModel::openOutlookWeb,
                onOpenSettings = { viewModel.selectDestination(AppDestination.SETTINGS) },
                onToggleScheduleMode = {
                    val next = if (state.scheduleMode == ScheduleViewMode.DAY) {
                        ScheduleViewMode.WEEK
                    } else {
                        ScheduleViewMode.DAY
                    }
                    viewModel.selectScheduleMode(next)
                    viewModel.selectDestination(AppDestination.TIMETABLE)
                },
            )

            val inspectedAssignment = state.inspectedAssignment
            val assignmentInstanceName = inspectedAssignment?.let { assignment ->
                state.moodleInstances.firstOrNull { it.id == assignment.instanceId }?.displayName
            }
            AssignmentDetailDialog(
                assignment = inspectedAssignment,
                instanceDisplayName = assignmentInstanceName,
                onDismiss = { viewModel.inspectAssignment(null) },
                onOpenUrl = viewModel::openMoodleUrl,
            )

            // First-run setup overlay; login dialogs below are composed after it, so they open on top.
            AnimatedVisibility(
                visible = state.showOnboarding,
                enter = fadeIn(tween(260)),
                exit = fadeOut(tween(220)),
                modifier = Modifier.fillMaxSize(),
            ) {
                OnboardingScreen(
                    state = state,
                    isWide = isWide,
                    onSelectTheme = viewModel::setThemePreset,
                    onStartUsosLogin = { viewModel.startUsosLogin() },
                    onOpenMoodleLogin = { viewModel.openMoodleLoginDialog() },
                    onOpenOutlookWeb = viewModel::openOutlookWeb,
                    onUpdateNotificationPrefs = viewModel::updateNotificationPreferences,
                    onSetCloseToTray = viewModel::setCloseToTray,
                    onSetAutostart = viewModel::setAutostartEnabled,
                    onSendTestNotification = viewModel::sendTestNotification,
                    onFinish = viewModel::completeOnboarding,
                    onEnterDemoMode = if (DemoModeSupport.isAvailable && !state.isDemoMode) onEnterDemoMode else null,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            UsosOAuthDialog(
                dialogState = state.oauthDialogState,
                hasConsumerCredentials = state.hasConsumerCredentials,
                onStartLogin = viewModel::startUsosLogin,
                onSubmitPin = viewModel::submitUsosPin,
                onReopenBrowser = viewModel::reopenUsosAuthorizeBrowser,
                onSaveConsumerKeys = viewModel::saveConsumerCredentials,
                onDismiss = viewModel::dismissUsosLoginDialog,
            )

            AddPlanDialog(
                state = state,
                onDismiss = viewModel::dismissAddPlanDialog,
                onSelectTab = viewModel::selectAddPlanTab,
                onTeacherQueryChange = viewModel::updateTeacherQuery,
                onSearchTeachers = viewModel::searchTeachers,
                onAddLecturer = viewModel::previewLecturerPlan,
                onSelectBuilding = viewModel::selectBuilding,
                onAddRoom = viewModel::addRoomPlan,
                onAddGroup = viewModel::addGroupPlan,
            )

            MoodleLoginDialog(
                visible = state.showMoodleLoginDialog,
                preselectedSlug = state.moodleReauthSlug,
                isSubmitting = state.isMoodleLoginSubmitting,
                errorMessage = state.moodleLoginError,
                onDismiss = viewModel::dismissMoodleLoginDialog,
                onLogin = viewModel::loginMoodle,
            )

            state.pdfViewer?.let { file ->
                PdfViewerDialog(
                    file = file,
                    onClose = viewModel::closePdfViewer,
                    onSave = viewModel::saveViewedPdf,
                )
            }
        }
      }
    }
}

@Composable
private fun ScreenContent(
    clearHistoryRequest: Int = 0,
    state: PolslHubUiState,
    isWide: Boolean,
    useDockedLessonInspector: Boolean,
    contentBottomPadding: PaddingValues,
    viewModel: PolslHubViewModel,
    container: AppContainer,
    onSettingsBack: () -> Unit,
    onEnterDemoMode: (() -> Unit)? = null,
    onExitDemoMode: (() -> Unit)? = null,
) {
    AnimatedContent(
        targetState = state.currentDestination,
        transitionSpec = {
            (fadeIn(tween(180, delayMillis = 40)) + scaleIn(tween(200, delayMillis = 40), initialScale = 0.99f))
                .togetherWith(fadeOut(tween(80)))
        },
        // Kursy and Terminy share one header switch: swap content in place without a cross-fade.
        contentKey = { if (it == AppDestination.DEADLINES) AppDestination.COURSES else it },
        label = "destination",
        modifier = Modifier.fillMaxSize(),
    ) { destination ->
        // Everything below derives from the lambda's `destination` (not state.currentDestination) so the
        // outgoing screen keeps its own pull-to-refresh wrapper and header reserve during the transition.
        // Otherwise the wrapper structure flips, the screen is re-created and visibly flickers.
        val refresh: Pair<Boolean, () -> Unit>? = when (destination) {
            AppDestination.MAIL -> if (state.isOutlookLoggedIn) state.isRefreshingMail to viewModel::refreshMail else null
            AppDestination.GRADES -> state.isSyncing to viewModel::refreshGrades
            AppDestination.NOTES -> if (state.notesSyncConfig.mode != NotesSyncMode.DISABLED) state.isNotesSyncing to viewModel::syncNotesNow else null
            AppDestination.SETTINGS -> null
            AppDestination.COURSES -> {
                val openCourse = state.selectedCourseKey?.let { key ->
                    state.moodleCourses.firstOrNull { PolslHubViewModel.courseKey(it.instanceId, it.courseId) == key }
                }
                if (openCourse != null) {
                    val key = PolslHubViewModel.courseKey(openCourse.instanceId, openCourse.courseId)
                    (key in state.loadingCourseKeys) to { viewModel.refreshCourseContents(openCourse.instanceId, openCourse.courseId) }
                } else {
                    state.isSyncing to viewModel::syncAllNow
                }
            }
            else -> state.isSyncing to viewModel::syncAllNow
        }
        CompositionLocalProvider(
            LocalCompactTopEndReserve provides compactTopEndReserveFor(
                destination,
                isWide,
                courseDetailOpen = destination == AppDestination.COURSES && state.selectedCourseKey != null,
            ),
        ) {
        PullToRefreshWrapper(
            enabled = !isWide && refresh != null,
            isRefreshing = refresh?.first == true,
            onRefresh = { refresh?.second?.invoke() },
        ) {
            when (destination) {
                AppDestination.TIMETABLE -> ScheduleScreen(
                    state = state,
                    isWide = isWide,
                    useDockedInspector = useDockedLessonInspector,
                    contentBottomPadding = contentBottomPadding,
                    onRefresh = viewModel::syncAllNow,
                    onSelectMode = viewModel::selectScheduleMode,
                    onDrillIntoDay = { viewModel.selectScheduleMode(it, persist = false) },
                    onSelectDate = viewModel::selectDate,
                    onShiftDays = viewModel::shiftDate,
                    onJumpToday = viewModel::jumpToToday,
                    onSelectPlan = viewModel::selectActivePlan,
                    onOpenAddPlan = viewModel::openAddPlanDialog,
                    onOpenManagePlans = { viewModel.openSettingsAt(SettingsScrollTarget.PLANS) },
                    onStartUsosLogin = { viewModel.startUsosLogin() },
                    onInspectLesson = viewModel::inspectLesson,
                    onInspectAssignment = viewModel::inspectAssignment,
                    onCheckLecturerPlan = viewModel::openLecturerPlanLookup,
                    onCheckRoomPlan = viewModel::openRoomPlanLookup,
                    onSaveNote = viewModel::saveNote,
                    onSavePreview = viewModel::savePreviewedPlan,
                    onClosePreview = viewModel::closePlanPreview,
                    onOpenNotifications = { viewModel.selectDestination(AppDestination.CHANGES) },
                    onOpenSettings = { viewModel.selectDestination(AppDestination.SETTINGS) },
                    unseenNotifications = state.unseenNotificationsCount,
                    hasPendingUpdate = state.update.hasPendingUpdate,
                    onOpenCourses = if (state.moodleCourses.isNotEmpty()) {
                        viewModel::openCoursesForInspectedLesson
                    } else {
                        null
                    },
                    onOpenCoursesForLesson = if (state.moodleCourses.isNotEmpty()) {
                        viewModel::openCoursesForLesson
                    } else {
                        null
                    },
                )

                AppDestination.CHANGES -> ChangesScreen(
                    state = state,
                    isWide = isWide,
                    contentBottomPadding = contentBottomPadding,
                    onMarkAllSeen = viewModel::markAllChangesSeen,
                    onMarkChangeSeen = viewModel::markChangeSeen,
                    onRefresh = viewModel::syncAllNow,
                    onClearHistory = viewModel::clearNotificationHistory,
                    clearHistoryRequest = clearHistoryRequest,
                    onOpenGrades = { viewModel.selectDestination(AppDestination.GRADES) },
                    onOpenTimetable = { viewModel.selectDestination(AppDestination.TIMETABLE) },
                    onOpenDeadlines = { viewModel.selectDestination(AppDestination.DEADLINES) },
                    onOpenMail = { viewModel.selectDestination(AppDestination.MAIL) },
                )

                AppDestination.DEADLINES -> DeadlinesScreen(
                    state = state,
                    isWide = isWide,
                    contentBottomPadding = contentBottomPadding,
                    onSelectFilter = viewModel::selectDeadlineFilter,
                    onSelectInstance = viewModel::selectDeadlineInstance,
                    onRefresh = viewModel::syncAllNow,
                    onOpenMoodleLogin = { viewModel.openMoodleLoginDialog() },
                    onInspectAssignment = viewModel::inspectAssignment,
                    onOpenCourses = { viewModel.selectDestination(AppDestination.COURSES) },
                )

                AppDestination.GRADES -> GradesScreen(
                    state = state,
                    isWide = isWide,
                    contentBottomPadding = contentBottomPadding,
                    onSelectTab = viewModel::selectGradesTab,
                    onMarkUsosGradesSeen = viewModel::markAllUsosGradesSeen,
                    onRefresh = viewModel::refreshGrades,
                    onStartUsosLogin = { viewModel.startUsosLogin() },
                    onReauthorizeUsosForCrstests = viewModel::reauthorizeUsosForCrstests,
                    onOpenMoodleLogin = { viewModel.openMoodleLoginDialog() },
                )

                AppDestination.COURSES -> androidx.compose.runtime.CompositionLocalProvider(
                    LocalModuleFileSave provides viewModel::saveModuleFileToDownloads,
                ) { CoursesScreen(
                    state = state,
                    isWide = isWide,
                    contentBottomPadding = contentBottomPadding,
                    onSearchQueryChange = viewModel::updateCourseSearchQuery,
                    onSelectCourse = viewModel::selectCourse,
                    onRefreshCourse = viewModel::refreshCourseContents,
                    onDownloadFile = viewModel::downloadAndOpenModuleFile,
                    onOpenUrl = viewModel::openMoodleUrl,
                    onOpenMoodleLogin = { viewModel.openMoodleLoginDialog() },
                    onRefreshAll = viewModel::syncAllNow,
                    onOpenDeadlines = { viewModel.selectDestination(AppDestination.DEADLINES) },
                ) }

                AppDestination.NOTES -> NotesScreen(
                    state = state,
                    isWide = isWide,
                    contentBottomPadding = contentBottomPadding,
                    onBack = null,
                    onSelectNote = viewModel::selectNote,
                    onSaveNote = viewModel::saveNote,
                    onTogglePin = viewModel::toggleNotePin,
                    onDeleteNote = viewModel::deleteNote,
                    onSyncNow = viewModel::syncNotesNow,
                )

                AppDestination.MAIL -> MailScreen(
                    state = state,
                    isWide = isWide,
                    contentBottomPadding = contentBottomPadding,
                    onStartOutlookLogin = viewModel::startOutlookLogin,
                    onRefreshMail = viewModel::refreshMail,
                    onSelectMessage = viewModel::selectMailMessage,
                    onUnreadOnlyChange = viewModel::setMailUnreadOnlyFilter,
                    onSearchQueryChange = viewModel::updateMailSearchQuery,
                    onOpenOutlookWeb = viewModel::openOutlookWeb,
                    onOpenMailInBrowser = viewModel::openMailInBrowser,
                )

                AppDestination.SETTINGS -> SettingsScreen(
                    state = state,
                    isWide = isWide,
                    contentBottomPadding = contentBottomPadding,
                    onBack = if (!isWide) onSettingsBack else null,
                    scrollTarget = state.settingsScrollTarget,
                    onScrollTargetConsumed = viewModel::consumeSettingsScrollTarget,
                    selectedCategory = state.settingsCategory,
                    onSelectCategory = viewModel::selectSettingsCategory,
                    onUnlockDevOptions = viewModel::unlockDevOptions,
                    onLockDevOptions = viewModel::lockDevOptions,
                    onCheckUpdates = viewModel::checkForUpdatesNow,
                    onShowUpdateDetails = { viewModel.showUpdateDetails(true) },
                    onDownloadUpdate = viewModel::startUpdateDownload,
                    onInstallUpdate = viewModel::installUpdate,
                    onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                    onStartUsosLogin = { viewModel.startUsosLogin() },
                    onLogoutUsos = viewModel::logoutUsos,
                    onSaveConsumerKeys = viewModel::saveConsumerCredentials,
                    onClearConsumerOverride = viewModel::clearConsumerCredentialsOverride,
                    onSelectPlan = viewModel::selectActivePlan,
                    onDeletePlan = viewModel::deletePlan,
                    onOpenAddPlan = viewModel::openAddPlanDialog,
                    onOpenMoodleLogin = { slug -> viewModel.openMoodleLoginDialog(slug) },
                    onSyncMoodleInstance = viewModel::syncMoodleInstance,
                    onLogoutMoodleInstance = viewModel::logoutMoodleInstance,
                    onOpenMailSetup = { viewModel.selectDestination(AppDestination.MAIL) },
                    onLogoutOutlook = viewModel::logoutOutlook,
                    onOpenOutlookWeb = viewModel::openOutlookWeb,
                    onSelectTheme = viewModel::setThemePreset,
                    onSelectSyncIntervalDays = viewModel::setSyncIntervalDays,
                    onSyncAllNow = viewModel::syncAllNow,
                    onExportIcs = viewModel::exportActivePlanToIcs,
                    onUpdateNotificationPrefs = viewModel::updateNotificationPreferences,
                    onSetCloseToTray = viewModel::setCloseToTray,
                    onSetOverlayBlur = viewModel::setOverlayBlurEnabled,
                    onSendTestNotification = viewModel::sendTestNotification,
                    onSetAutostartEnabled = viewModel::setAutostartEnabled,
                    onSaveNotesSyncConfig = viewModel::saveNotesSyncConfig,
                    onClearNotesSyncToken = viewModel::clearNotesSyncToken,
                    onReopenOnboarding = viewModel::reopenOnboarding,
                    onOpenUrl = container.platformBridge::openBrowser,
                    onEnterDemoMode = if (DemoModeSupport.isAvailable && !state.isDemoMode) onEnterDemoMode else null,
                    onExitDemoMode = if (DemoModeSupport.isAvailable && state.isDemoMode) onExitDemoMode else null,
                    onSimulateDemoNotification = if (DemoModeSupport.isAvailable && (state.isDemoMode || state.devOptionsUnlocked)) {
                        viewModel::simulateDemoNotification
                    } else {
                        null
                    },
                )
            }
        }
        }
    }
}

/**
 * Phone top-right floating action buttons (Powiadomienia bell + Ustawienia gear).
 *
 * Uses the same live frosted-glass blur treatment as [FloatingGlassPillBottomBar] when
 * [liveBlurEnabled] is true and [LocalChromeHazeState] is attached; falls back to the
 * translucent glass surface otherwise (Android < 12, blur disabled, or Mail).
 */
@Composable
internal fun PhoneFloatingTopActions(
    showBell: Boolean,
    showSettings: Boolean = true,
    onBack: (() -> Unit)? = null,
    unseenNotificationsCount: Int,
    hasPendingUpdate: Boolean,
    liveBlurEnabled: Boolean,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onClearHistory: (() -> Unit)? = null,
) {
    val chromeHaze = LocalChromeHazeState.current
    val liveBlur = liveBlurEnabled &&
        chromeHaze != null &&
        PlatformInfo.supportsOverlayBlur &&
        !PerfFlags.noBlur

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (onClearHistory != null) {
            Box(modifier = Modifier.padding(end = 6.dp)) {
                GlassIconButton(
                    icon = Icons.Outlined.DeleteOutline,
                    contentDescription = "Wyczyść historię",
                    onClick = onClearHistory,
                    size = 34.dp,
                    hazeState = chromeHaze,
                    enableLiveBlur = liveBlur,
                )
            }
        }
        AnimatedVisibility(
            visible = showBell,
            enter = fadeIn(tween(160)) + expandHorizontally(tween(180)),
            exit = fadeOut(tween(120)) + shrinkHorizontally(tween(160)),
        ) {
            Box(modifier = Modifier.padding(end = 6.dp)) {
                GlassIconButton(
                    icon = if (unseenNotificationsCount > 0) AppDestination.CHANGES.icon else Icons.Outlined.NotificationsNone,
                    contentDescription = "Powiadomienia",
                    onClick = onOpenNotifications,
                    size = 34.dp,
                    hazeState = chromeHaze,
                    enableLiveBlur = liveBlur,
                )
                if (unseenNotificationsCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(LocalPolslColors.current.accentCoral)
                            .border(1.dp, Color.White, CircleShape),
                    )
                }
            }
        }
        if (showSettings) Box(modifier = Modifier.padding(end = if (onBack != null) 6.dp else 0.dp)) {
            GlassIconButton(
                icon = Icons.Outlined.Settings,
                contentDescription = "Ustawienia",
                onClick = onOpenSettings,
                size = 34.dp,
                hazeState = chromeHaze,
                enableLiveBlur = liveBlur,
            )
            if (hasPendingUpdate) {
                UpdateDotBadge(modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp))
            }
        }
        if (onBack != null) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Wróć",
                onClick = onBack,
                size = 34.dp,
                hazeState = chromeHaze,
                enableLiveBlur = liveBlur,
            )
        }
    }
}

/**
 * Phone floating bottom navigation container.
 *
 * When live blur is active, blurs the pill itself via [FloatingGlassPillBottomBar] and places a
 * [ProgressiveEdgeBlur] backing strictly from the pill's top edge down to the physical screen
 * bottom (covering side margins, rounded corner gaps, and the navigation/gesture bar inset) so
 * content above the pill stays completely sharp. In fallback mode (Android < 12, blur disabled,
 * or Mail), renders only the opaque pill with no background band.
 */
@Composable
internal fun PhoneFloatingBottomNav(
    state: PolslHubUiState,
    onSelectDestination: (AppDestination) -> Unit,
    modifier: Modifier = Modifier,
    liveBlurEnabled: Boolean = state.overlayBlurEnabled,
    navigationBarsInsets: WindowInsets = WindowInsets.navigationBars,
) {
    val chromeHaze = LocalChromeHazeState.current
    val liveBlur = liveBlurEnabled &&
        chromeHaze != null &&
        PlatformInfo.supportsOverlayBlur &&
        !PerfFlags.noBlur

    Box(modifier = modifier.fillMaxWidth()) {
        if (liveBlur) {
            ProgressiveEdgeBlur(
                hazeState = chromeHaze,
                edge = ProgressiveBlurEdge.Bottom,
                contentHeight = null,
                blurRadius = 24.dp,
                maxTintAlphaLight = 0.50f,
                maxTintAlphaDark = 0.54f,
                featherFraction = 0.08f,
                modifier = Modifier.matchParentSize(),
            )
        }

        FloatingGlassPillBottomBar(
            state = state,
            onSelectDestination = onSelectDestination,
            liveBlur = liveBlur,
            modifier = Modifier
                .windowInsetsPadding(navigationBarsInsets)
                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                .fillMaxWidth(),
        )
    }
}

@Composable
internal fun FloatingGlassPillBottomBar(
    state: PolslHubUiState,
    onSelectDestination: (AppDestination) -> Unit,
    modifier: Modifier = Modifier,
    liveBlur: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val chromeHaze = LocalChromeHazeState.current
    val haptics = LocalHapticFeedback.current
    val useLiveGlass = liveBlur && chromeHaze != null && PlatformInfo.supportsOverlayBlur && !PerfFlags.noBlur

    val tabs = AppDestination.primaryTabs
    val selectedIndex = tabs.indexOfFirst { it.isNavSelected(state.currentDestination) }
    val barShape = RoundedCornerShape(26.dp)
    val indicatorWidth = 56.dp
    val indicatorHeight = 28.dp
    val indicatorTop = 8.dp
    val indicatorAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selectedIndex >= 0) 1f else 0f,
        animationSpec = tween(180),
        label = "navIndicatorAlpha",
    )

    // When live blur is active, the pill itself is strongly blurred translucent glass with a low
    // tint alpha so scrolled content colours bleed through softly while labels stay crisp.
    // Otherwise (Android < 12 / no blur / Mail), keep the opaque elevated pill surface.
    val glassBevel = remember(colors.isLight, colors.textPrimary) { floatingGlassBevel(colors) }

    val barSurfaceModifier = if (useLiveGlass) {
        val pillTintAlpha = if (colors.isLight) 0.48f else 0.40f
        Modifier.frostedGlass(
            hazeState = chromeHaze,
            shape = barShape,
            tint = colors.glassPillTint.copy(alpha = pillTintAlpha),
            bevelBrush = glassBevel,
            blurRadius = 28.dp,
            borderWidth = 0.85.dp,
            enableLiveBlur = true,
            backgroundColor = presetBackgroundColor(colors.preset),
            noiseFactor = 0.02f,
        )
    } else {
        Modifier
            .shadow(8.dp, barShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.10f))
            .clip(barShape)
            .background(if (colors.isLight) Color.White else colors.surfaceElevated.copy(alpha = 1f), barShape)
            .border(0.75.dp, colors.divider, barShape)
    }
    val isGraphite = colors.preset == ThemePreset.GRAPHITE
    val selectedContentColor = if (isGraphite) Color.White else colors.accent
    val unselectedContentColor = if (useLiveGlass) {
        colors.textPrimary.copy(
            alpha = when {
                colors.isLight -> 0.74f
                isGraphite -> 0.56f
                else -> 0.78f
            },
        )
    } else {
        colors.textTertiary
    }
    val indicatorFill = if (isGraphite) {
        Color.White.copy(alpha = if (useLiveGlass) 0.18f else 0.16f)
    } else {
        colors.accent.copy(
            alpha = when {
                useLiveGlass && colors.isLight -> 0.18f
                useLiveGlass -> 0.28f
                colors.isLight -> 0.14f
                else -> 0.24f
            },
        )
    }

    // Every slot is exactly 1/N of the bar width; the pill indicator behind the icon slides between
    // slots (offset lambda + graphicsLayer -> no per-frame recomposition).
    BoxWithConstraints(
        modifier = modifier
            .then(barSurfaceModifier)
            .padding(horizontal = 4.dp, vertical = 0.dp),
    ) {
        val slotWidth = maxWidth / tabs.size
        val indicatorXState = androidx.compose.animation.core.animateDpAsState(
            targetValue = slotWidth * selectedIndex.coerceAtLeast(0) + (slotWidth - indicatorWidth) / 2,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = 0.82f,
                stiffness = 380f,
            ),
            label = "navIndicatorX",
        )

        Box(modifier = Modifier.matchParentSize()) {
            Box(
                modifier = Modifier
                    .offset { androidx.compose.ui.unit.IntOffset(indicatorXState.value.roundToPx(), indicatorTop.roundToPx()) }
                    .width(indicatorWidth)
                    .height(indicatorHeight)
                    .graphicsLayer { alpha = indicatorAlpha }
                    .clip(CircleShape)
                    .background(indicatorFill, CircleShape)
                    .border(0.75.dp, glassBevel, CircleShape),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, destination ->
                val selected = index == selectedIndex
                val badgeCount = navBadgeCountFor(destination, state)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .interactiveClick {
                            if (!selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectDestination(destination)
                        }
                        .padding(top = indicatorTop, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(modifier = Modifier.height(indicatorHeight), contentAlignment = Alignment.Center) {
                            Box {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.label,
                                    tint = if (selected) selectedContentColor else unselectedContentColor,
                                    modifier = Modifier.size(20.dp),
                                )
                                if (badgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentRose)
                                            .border(1.dp, if (colors.isLight) Color.White else colors.surfaceElevated, CircleShape),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        // Constant weight: a bold-on-select label would change text width and nudge the icon.
                        Text(
                            text = destination.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                color = if (selected) selectedContentColor else unselectedContentColor,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }
            }
        }
    }
}

/** Small dot shown on the Settings entry point while an update is available or ready to install. */
@Composable
private fun UpdateDotBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(LocalPolslColors.current.accent)
            .border(1.dp, Color.White, CircleShape),
    )
}

@Composable
private fun FlatNavigationSidebar(
    state: PolslHubUiState,
    onSelectDestination: (AppDestination) -> Unit,
    onOpenCommandPalette: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val brandSubtitle = state.usosUserDisplayName?.takeIf { it.isNotBlank() }
    val sidebarBg = if (colors.isLight) {
        Color.White.copy(alpha = 0.58f)
    } else {
        Color.Black.copy(alpha = 0.22f)
    }

    Column(
        modifier = modifier
            .background(sidebarBg)
            .padding(top = 18.dp, bottom = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 18.dp, end = 12.dp, bottom = 14.dp),
        ) {
            PolslHubGeometricEmblem(size = 26.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "PolslHub",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    if (state.isDemoMode) {
                        GlassBadge(
                            text = "DEMO",
                            backgroundColor = colors.accentAmber.copy(alpha = if (colors.isLight) 0.18f else 0.28f),
                            textColor = if (colors.isLight) colors.accentAmber else colors.textPrimary,
                        )
                    }
                }
                if (brandSubtitle != null) {
                    Text(
                        text = brandSubtitle,
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        SidebarSearchField(onOpenCommandPalette = onOpenCommandPalette)

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AppDestination.primaryTabs.forEach { destination ->
                SidebarNavItem(
                    destination = destination,
                    selected = destination.isNavSelected(state.currentDestination),
                    badgeCount = navBadgeCountFor(destination, state),
                    showUpdateDot = false,
                    onClick = { onSelectDestination(destination) },
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        HairlineDivider(modifier = Modifier.padding(horizontal = 12.dp))

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SidebarNavItem(
                destination = AppDestination.CHANGES,
                selected = state.currentDestination == AppDestination.CHANGES,
                badgeCount = state.unseenNotificationsCount,
                showUpdateDot = false,
                onClick = { onSelectDestination(AppDestination.CHANGES) },
            )
            SidebarNavItem(
                destination = AppDestination.SETTINGS,
                selected = state.currentDestination == AppDestination.SETTINGS,
                badgeCount = 0,
                showUpdateDot = state.update.hasPendingUpdate,
                onClick = { onSelectDestination(AppDestination.SETTINGS) },
            )
        }
    }
}

@Composable
internal fun SidebarSearchField(
    onOpenCommandPalette: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val searchInteraction = remember { MutableInteractionSource() }
    val searchHovered by searchInteraction.collectIsHoveredAsState()
    val searchShape = RoundedCornerShape(10.dp)
    val chipShape = RoundedCornerShape(5.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(searchShape)
            .background(if (searchHovered) colors.hoverFill else Color.Transparent)
            .border(1.dp, colors.divider, searchShape)
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(interactionSource = searchInteraction)
            .clickable(
                interactionSource = searchInteraction,
                indication = null,
                onClick = onOpenCommandPalette,
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = "Szukaj",
            tint = if (searchHovered) colors.textSecondary else colors.textTertiary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "Szukaj",
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (searchHovered) colors.textPrimary else colors.textTertiary,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both,
                ),
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .offset(y = (-2).dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(chipShape)
                .border(1.dp, colors.divider, chipShape)
                .padding(horizontal = 6.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Ctrl K",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.textTertiary,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both,
                    ),
                ),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.offset(y = (-0.75).dp),
            )
        }
    }
}

@Composable
private fun SidebarNavItem(
    destination: AppDestination,
    selected: Boolean,
    badgeCount: Int,
    showUpdateDot: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val itemShape = RoundedCornerShape(10.dp)
    val bg = when {
        selected -> colors.accent.copy(alpha = if (colors.isLight) 0.12f else 0.14f)
        hovered -> colors.hoverFill
        else -> Color.Transparent
    }
    val fg = when {
        selected -> colors.accent
        hovered -> colors.textPrimary
        else -> colors.textSecondary
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                    .background(colors.accent),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(itemShape)
                .background(bg)
                .pointerHoverIcon(PointerIcon.Hand)
                .hoverable(interactionSource = interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = destination.label,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(11.dp))
            Text(
                text = destination.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = fg,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.accentCoral)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            } else if (showUpdateDot) {
                UpdateDotBadge()
            }
        }
    }
}

@Composable
private fun FloatingStatusBanner(
    banner: UiBannerMessage,
    hazeState: HazeState?,
    onDismiss: () -> Unit,
    onAuthAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val chromeHaze = hazeState
    val focusManager = LocalFocusManager.current

    Row(
        modifier = modifier
            .frostedGlass(
                hazeState = chromeHaze,
                shape = CircleShape,
                tint = when {
                    banner.isError -> colors.urgentTint.compositeOver(colors.dialogSurface)
                        .let { if (chromeHaze != null) it.copy(alpha = if (colors.isLight) 0.78f else 0.66f) else it }
                    chromeHaze != null -> overlaySurfaceColor(colors.dialogSurface, blurActive = true, isLightTheme = colors.isLight)
                    else -> colors.dialogSurface
                },
                bevelBrush = colors.strongBevelBrush,
                blurRadius = 24.dp,
                enableLiveBlur = chromeHaze != null,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = banner.text,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        banner.actions.forEach { action ->
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accent)
                    .interactiveClick(onClick = action.onClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.onAccent,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
        if (banner.authRequiredProvider != null) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accent)
                    .interactiveClick(onClick = onAuthAction)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "Zaloguj",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.onAccent,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
        Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = "Zamknij komunikat",
            tint = colors.textSecondary,
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .focusProperties { canFocus = false }
                .interactiveClick {
                    focusManager.clearFocus(force = true)
                    onDismiss()
                },
        )
    }
}

private fun AppDestination.isCoursesGroup(): Boolean =
    this == AppDestination.COURSES || this == AppDestination.DEADLINES

/** Terminy lives under the Kursy tab, so Kursy stays highlighted for both. */
private fun AppDestination.isNavSelected(current: AppDestination): Boolean =
    this == current || (this == AppDestination.COURSES && current == AppDestination.DEADLINES)

private fun navBadgeCountFor(destination: AppDestination, state: PolslHubUiState): Int =
    badgeCountFor(destination, state) +
        if (destination == AppDestination.COURSES) badgeCountFor(AppDestination.DEADLINES, state) else 0

/** Space reserved at the end of screen headers for the floating top-right cluster (phone only). */
private fun compactTopEndReserveFor(destination: AppDestination, isWide: Boolean, courseDetailOpen: Boolean = false): Dp = when {
    isWide -> 0.dp
    courseDetailOpen || destination == AppDestination.SETTINGS -> (34 + 6 + 6).dp
    destination == AppDestination.TIMETABLE -> 0.dp
    else -> {
        val buttons = if (destination == AppDestination.CHANGES) 3 else 2
        (34 * buttons + 6 * (buttons - 1) + 6).dp
    }
}

@Composable
private fun ExitHintPill(hazeState: HazeState?) {
    val colors = LocalPolslColors.current
    val liveBlur = hazeState != null && PlatformInfo.supportsOverlayBlur && !PerfFlags.noBlur
    Row(
        modifier = Modifier
            .floatingGlassSurface(
                colors = colors,
                hazeState = hazeState,
                shape = CircleShape,
                enableLiveBlur = liveBlur,
                fallbackTint = if (liveBlur) colors.glassPillTint else colors.dialogSurface,
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Naciśnij ponownie, aby wyjść",
            style = MaterialTheme.typography.labelLarge.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

private fun badgeCountFor(destination: AppDestination, state: PolslHubUiState): Int = when (destination) {
    AppDestination.CHANGES -> state.unseenNotificationsCount
    AppDestination.GRADES -> state.newUsosGradesCount
    AppDestination.MAIL -> state.unreadMailCount
    else -> 0
}
