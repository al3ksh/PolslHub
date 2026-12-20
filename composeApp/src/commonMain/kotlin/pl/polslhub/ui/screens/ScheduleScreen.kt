package pl.polslhub.ui.screens

import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import pl.polslhub.ui.components.PlanPickerPopup
import pl.polslhub.ui.components.PlanSwitcherPill
import pl.polslhub.ui.components.ToolbarHeight
import pl.polslhub.ui.components.ToolbarGroupLabel
import pl.polslhub.ui.components.ToolbarGroupIcon
import pl.polslhub.ui.components.ToolbarGroup
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import kotlinx.datetime.daysUntil
import kotlin.math.abs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import pl.polslhub.ui.components.LongPressMenuBox
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.ui.components.WeekPickerPopup
import pl.polslhub.model.Lesson
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.model.Plan
import pl.polslhub.model.StudentNote
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.ScheduleViewMode
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.EmptyState
import pl.polslhub.ui.components.GlassGroupCard
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.InlineLessonNoteCard
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.components.lessonStyleFor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import pl.polslhub.ui.components.LocalOverlayHazeState
import pl.polslhub.ui.components.overlayCard
import pl.polslhub.ui.components.rememberOverlayBlur
import pl.polslhub.ui.theme.LocalBottomChromePadding
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.ui.util.rememberMinuteTickerMs
import kotlin.math.roundToInt

private val PHONE_WEEK_RULER_WIDTH = 34.dp
private val PHONE_WEEK_MIN_HOUR_HEIGHT = 30.dp
private val PHONE_WEEK_EMPTY_WEEKEND_WIDTH = 20.dp
private val PHONE_WEEK_GRID_V_PADDING = 9.dp
private val PHONE_WEEK_HEADER_HEIGHT = 38.dp

internal data class PlacedLesson(
    val lesson: Lesson,
    val startMinutes: Int,
    val endMinutes: Int,
    val colIndex: Int,
    val totalCols: Int,
)

@Composable
fun ScheduleScreen(
    state: PolslHubUiState,
    isWide: Boolean,
    useDockedInspector: Boolean,
    contentBottomPadding: PaddingValues,
    onRefresh: () -> Unit,
    onSelectMode: (ScheduleViewMode) -> Unit,
    onDrillIntoDay: (ScheduleViewMode) -> Unit = onSelectMode,
    onSelectDate: (LocalDate) -> Unit,
    onShiftDays: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onSelectPlan: (String) -> Unit,
    onOpenAddPlan: () -> Unit,
    onOpenManagePlans: () -> Unit,
    onStartUsosLogin: () -> Unit,
    onInspectLesson: (Lesson?) -> Unit,
    onInspectAssignment: (MoodleAssignment) -> Unit,
    onCheckLecturerPlan: ((String) -> Unit)? = null,
    onCheckRoomPlan: ((roomNumber: String, buildingName: String?) -> Unit)? = null,
    onOpenCourses: (() -> Unit)? = null,
    /** Preferred over [onOpenCourses] for the phone long-press menu: one call, no inspect-then-open race. */
    onOpenCoursesForLesson: ((Lesson) -> Unit)? = null,
    onSaveNote: ((
        id: String?,
        title: String,
        body: String,
        lessonId: String?,
        courseId: String?,
        courseName: String?,
        pinned: Boolean,
    ) -> Unit)? = null,
    onSavePreview: () -> Unit = {},
    onClosePreview: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    unseenNotifications: Int = 0,
    hasPendingUpdate: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    val isPreviewing = state.previewPlan != null
    val displayedLessons = if (isPreviewing) state.previewLessons else state.activePlanLessons
    val lessonIdsWithNotes = remember(state.notes) {
        state.notes.mapNotNull { it.lessonId?.takeIf { id -> id.isNotBlank() } }.toSet()
    }
    val courseIdsWithNotes = remember(state.notes) {
        state.notes.mapNotNull { it.courseId?.takeIf { id -> id.isNotBlank() } }.toSet()
    }
    val courseNamesWithNotes = remember(state.notes) {
        state.notes.mapNotNull { it.courseName?.trim()?.lowercase()?.takeIf { n -> n.isNotEmpty() } }.toSet()
    }
    val inspectorHazeState = remember { HazeState() }
    var lastInspectedLesson by remember { mutableStateOf<Lesson?>(null) }
    if (state.inspectedLesson != null) {
        lastInspectedLesson = state.inspectedLesson
    }
    val nowMs by rememberMinuteTickerMs()
    val monday = DateTimeFormatters.weekMonday(state.selectedDate)

    // Pager lives here (both phone and wide) so everything above it (toolbar label, "Dziś" chip,
    // week strip, header) follows the pager directly instead of waiting for the ViewModel round trip.
    val originDate = remember { state.selectedDate }
    val originMonday = remember { DateTimeFormatters.weekMonday(originDate) }
    val pagerIsWeek = state.scheduleMode == ScheduleViewMode.WEEK
    val pagerState = key(state.scheduleMode) {
        rememberPagerState(
            initialPage = PAGER_HALF + if (pagerIsWeek) {
                originMonday.daysUntil(monday) / 7
            } else {
                originDate.daysUntil(state.selectedDate)
            },
            pageCount = { PAGER_HALF * 2 },
        )
    }
    val targetPageForState = PAGER_HALF + if (pagerIsWeek) {
        originMonday.daysUntil(monday) / 7
    } else {
        originDate.daysUntil(state.selectedDate)
    }
    val selectedDowOffset = monday.daysUntil(state.selectedDate)
    // targetPage: follows the finger (flips once the drag passes the snap threshold) and the
    // destination of programmatic animations; it is a derived state so it only changes per page.
    val shownDate: LocalDate = run {
        val page = pagerState.targetPage - PAGER_HALF
        when {
            pagerState.targetPage == targetPageForState -> state.selectedDate
            pagerIsWeek -> originMonday.plus(page * 7 + selectedDowOffset, DateTimeUnit.DAY)
            else -> originDate.plus(page, DateTimeUnit.DAY)
        }
    }
    val shownMonday = DateTimeFormatters.weekMonday(shownDate)
    val weekDates = remember(shownMonday) { (0..6).map { shownMonday.plus(it, DateTimeUnit.DAY) } }

    val lessonsByDay = remember(displayedLessons) {
        displayedLessons.groupBy { DateTimeFormatters.toLocalDate(it.startEpochMs) }
    }
    val assignmentsByDay = remember(state.moodleAssignments) {
        state.moodleAssignments.groupBy { DateTimeFormatters.toLocalDate(it.dueEpochMs) }
    }


    val todayLiveOrUpcoming = remember(displayedLessons, state.todayDate, nowMs) {
        displayedLessons
            .filter { lesson ->
                val d = DateTimeFormatters.toLocalDate(lesson.startEpochMs)
                d == state.todayDate && lesson.endEpochMs > nowMs
            }
            .minByOrNull { it.startEpochMs }
    }

    val visibleWeekDates = remember(weekDates, lessonsByDay, assignmentsByDay, shownDate) {
        visibleDatesOfWeek(weekDates, lessonsByDay, assignmentsByDay, shownDate)
    }

    val periodLabel = remember(state.scheduleMode, shownDate, shownMonday, visibleWeekDates.size) {
        if (state.scheduleMode == ScheduleViewMode.DAY) {
            DateTimeFormatters.formatShortDayLabel(shownDate)
        } else {
            DateTimeFormatters.formatShortWeekRange(shownMonday, visibleWeekDates.size)
        }
    }

    val isTodayVisibleInWeek = state.todayDate in visibleWeekDates
    val showTodayButton = if (state.scheduleMode == ScheduleViewMode.DAY) {
        shownDate != state.todayDate
    } else {
        !isTodayVisibleInWeek
    }

    // Re-tapping "Plan" bumps the tick; the today timeline scrolls to now once, then clears the flag.
    val weekOpenCourse: ((Lesson) -> Unit)? = when {
        onOpenCoursesForLesson != null -> onOpenCoursesForLesson
        onOpenCourses != null -> ({ lesson: Lesson -> onInspectLesson(lesson); onOpenCourses() })
        else -> null
    }
    var pendingScrollNow by remember { mutableStateOf(false) }
    LaunchedEffect(state.scrollToNowTick) {
        if (state.scrollToNowTick > 0) {
            pendingScrollNow = true
            kotlinx.coroutines.delay(1500)
            pendingScrollNow = false
        }
    }

    // Phone Day timeline scroll -> LargeTitleHeader collapse. Only read in layout/draw lambdas.
    val headerCollapse = remember { mutableFloatStateOf(0f) }
    val phoneBottomPadding = maxOf(
        contentBottomPadding.calculateBottomPadding(),
        LocalBottomChromePadding.current,
    )
    fun shiftPeriod(dir: Int) = onShiftDays(dir * if (state.scheduleMode == ScheduleViewMode.WEEK) 7 else 1)
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(isWide) {
        if (isWide) runCatching { rootFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    keyEvent.key == Key.Escape &&
                    useDockedInspector &&
                    state.inspectedLesson != null
                ) {
                    focusManager.clearFocus(force = true)
                    onInspectLesson(null)
                    true
                } else {
                    false
                }
            }
            .then(
                if (!isWide) Modifier else Modifier
                    // Desktop shortcuts. Bubbling onKeyEvent: a focused descendant text field consumes
                    // its own keys first, and text fields outside this screen never route here.
                    .onKeyEvent { ev ->
                        if (ev.type != KeyEventType.KeyDown || ev.isCtrlPressed || ev.isAltPressed || ev.isMetaPressed) {
                            false
                        } else when (ev.key) {
                            Key.DirectionLeft -> { shiftPeriod(-1); true }
                            Key.DirectionRight -> { shiftPeriod(1); true }
                            Key.T -> { onJumpToday(); true }
                            Key.D -> { onSelectMode(ScheduleViewMode.DAY); true }
                            Key.W -> { onSelectMode(ScheduleViewMode.WEEK); true }
                            else -> false
                        }
                    }
                    .focusRequester(rootFocus)
                    .focusable()
                    .pointerInput(Unit) {
                        // Click on empty space (not consumed by a child) moves focus back to the screen.
                        awaitPointerEventScope {
                            while (true) {
                                val e = awaitPointerEvent(PointerEventPass.Final)
                                if (e.type == PointerEventType.Press && e.changes.none { it.isConsumed }) {
                                    runCatching { rootFocus.requestFocus() }
                                }
                            }
                        }
                    },
            )
            .padding(
                start = if (isWide) 24.dp else 12.dp,
                end = if (isWide) 24.dp else 12.dp,
                // Phone: the 38dp toolbar row is centered on the 34dp floating cluster (top 12dp) -> 10dp.
                top = if (isWide) 14.dp else 10.dp,
                // Phone: no outer bottom padding so scrolled content passes underneath the floating glass pill.
                bottom = if (isWide) contentBottomPadding.calculateBottomPadding() else 0.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(if (isWide) 8.dp else 10.dp),
    ) {
        val headerCount = if (state.scheduleMode == ScheduleViewMode.DAY) {
            lessonsByDay[shownDate].orEmpty().size
        } else {
            weekDates.sumOf { lessonsByDay[it].orEmpty().size }
        }
        if (isWide) {
            WideScheduleHeader(
                plans = state.plans,
                activePlan = state.activePlan,
                scheduleMode = state.scheduleMode,
                shownDate = shownDate,
                shownMonday = shownMonday,
                todayDate = state.todayDate,
                lessonCount = headerCount,
                showTodayButton = showTodayButton,
                isSyncing = state.isSyncing,
                datesWithEvents = lessonsByDay.keys,
                onSelectPlan = onSelectPlan,
                onOpenAddPlan = onOpenAddPlan,
                onOpenManagePlans = onOpenManagePlans,
                onPrevPeriod = { shiftPeriod(-1) },
                onNextPeriod = { shiftPeriod(1) },
                onJumpToday = onJumpToday,
                onSelectMode = onSelectMode,
                onPickDate = onSelectDate,
                onRefresh = onRefresh,
            )
        } else {
            PhoneScheduleHeader(
                mode = state.scheduleMode,
                shownDate = shownDate,
                todayDate = state.todayDate,
                periodLabel = periodLabel,
                lessonCount = headerCount,
                plans = state.plans,
                activePlan = state.activePlan,
                usosDisplayName = state.usosUserDisplayName?.takeIf { state.isUsosLoggedIn && it.isNotBlank() },
                unseenNotifications = unseenNotifications,
                hasPendingUpdate = hasPendingUpdate,
                onSelectPlan = onSelectPlan,
                onOpenAddPlan = onOpenAddPlan,
                onOpenManagePlans = onOpenManagePlans,
                onOpenNotifications = onOpenNotifications,
                onOpenSettings = onOpenSettings,
                collapse = if (state.scheduleMode == ScheduleViewMode.DAY) ({ headerCollapse.floatValue }) else ({ 0f }),
            )
            PhoneModeRow(
                mode = state.scheduleMode,
                selectedDate = shownDate,
                todayDate = state.todayDate,
                datesWithEvents = lessonsByDay.keys,
                onPickDate = onSelectDate,
                onSelectMode = onSelectMode,
            )
        }

        state.previewPlan?.let { preview ->
            PlanPreviewBar(
                planName = preview.name,
                isLoading = state.isLoadingPreview,
                lessonCount = state.previewLessons.size,
                onSave = onSavePreview,
                onClose = onClosePreview,
            )
        }

        if (isWide && todayLiveOrUpcoming != null) {
            WideNowNextLine(
                lesson = todayLiveOrUpcoming,
                nowMs = nowMs,
                onClick = { onInspectLesson(todayLiveOrUpcoming) },
            )
        }

        if (!isPreviewing && !state.isUsosLoggedIn && state.activePlanLessons.isEmpty() && state.activePlan?.id == "me") {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = if (isWide) 0.dp else phoneBottomPadding),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    icon = Icons.AutoMirrored.Outlined.Login,
                    title = "Połącz z kontem USOS",
                    message = "Zaloguj się przez CAS Politechniki Śląskiej, aby pobrać plan zajęć i korzystać z niego offline.",
                    actionLabel = "Zaloguj do USOS",
                    onAction = onStartUsosLogin,
                )
            }
        } else {
            // Keep the 7-day selector strip stationary above AnimatedContent in DAY mode so
            // switching days only animates the lessons below. On phone the highlight pill and the
            // week itself follow the pager (pillPos is read in a graphicsLayer lambda -> draw phase only).
            if (state.scheduleMode == ScheduleViewMode.DAY) {
                if (!isWide) {
                    PhoneWeekStrip(
                        selectedDate = shownDate,
                        pillPos = { mon: LocalDate ->
                            (pagerState.currentPage + pagerState.currentPageOffsetFraction - PAGER_HALF) -
                                originDate.daysUntil(mon)
                        },
                        todayDate = state.todayDate,
                        lessonsByDay = lessonsByDay,
                        assignmentsByDay = assignmentsByDay,
                        onSelectDate = onSelectDate,
                    )
                } else {
                    WideDayWeekStrip(
                        selectedDate = shownDate,
                        todayDate = state.todayDate,
                        lessonsByDay = lessonsByDay,
                        assignmentsByDay = assignmentsByDay,
                        onSelectDate = onSelectDate,
                    )
                }
            }

            val showOverlayInspector = useDockedInspector && state.inspectedLesson != null
            val overlayBlurEnabled = rememberOverlayBlur()
            val inspectorProgress = remember { Animatable(if (showOverlayInspector) 1f else 0f) }
            var warmingUpInspector by remember { mutableStateOf(false) }
            var warmedUpInspector by remember { mutableStateOf(false) }

            LaunchedEffect(useDockedInspector, overlayBlurEnabled) {
                if (useDockedInspector && !warmedUpInspector) {
                    withFrameNanos { }
                    warmingUpInspector = true
                    withFrameNanos { }
                    warmingUpInspector = false
                    warmedUpInspector = true
                }
            }
            LaunchedEffect(showOverlayInspector) {
                if (showOverlayInspector) {
                    inspectorProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    )
                } else if (inspectorProgress.value > 0f) {
                    inspectorProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
            ) {
                val isWeekMode = state.scheduleMode == ScheduleViewMode.WEEK
                fun dateOfPage(page: Int, weekMode: Boolean): LocalDate {
                    val base = if (weekMode) originMonday else originDate
                    return base.plus((page - PAGER_HALF) * if (weekMode) 7 else 1, DateTimeUnit.DAY)
                }
                if (!isWide) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        pageSpacing = 12.dp,
                        beyondViewportPageCount = 1,
                        key = { it },
                    ) { page ->
                        val pageDate = dateOfPage(page, isWeekMode)
                        if (isWeekMode) {
                            val pageWeek = remember(pageDate) { (0..6).map { pageDate.plus(it, DateTimeUnit.DAY) } }
                            PhoneWeekOverviewGrid(
                                weekDates = pageWeek,
                                todayDate = state.todayDate,
                                selectedDate = state.selectedDate,
                                inspectedLessonId = state.inspectedLesson?.id,
                                lessonsByDay = lessonsByDay,
                                assignmentsByDay = assignmentsByDay,
                                lessonIdsWithNotes = lessonIdsWithNotes,
                                courseIdsWithNotes = courseIdsWithNotes,
                                courseNamesWithNotes = courseNamesWithNotes,
                                nowMs = nowMs,
                                onSelectDay = { date ->
                                    onSelectDate(date)
                                    onDrillIntoDay(ScheduleViewMode.DAY)
                                },
                                onLessonClick = { lesson -> onInspectLesson(lesson) },
                                onAssignmentClick = onInspectAssignment,
                                onAddNote = { lesson -> onInspectLesson(lesson) },
                                onOpenCourse = weekOpenCourse,
                                bottomContentPadding = phoneBottomPadding,
                            )
                        } else {
                            val dayLessonsOfPage = lessonsByDay[pageDate].orEmpty()
                            PhoneDayTimeline(
                                selectedDate = pageDate,
                                todayDate = state.todayDate,
                                inspectedLessonId = state.inspectedLesson?.id,
                                lessonIdsWithNotes = lessonIdsWithNotes,
                                courseIdsWithNotes = courseIdsWithNotes,
                                courseNamesWithNotes = courseNamesWithNotes,
                                dayLessons = lessonsByDay[pageDate].orEmpty().sortedBy { it.startEpochMs },
                                dayAssignments = assignmentsByDay[pageDate].orEmpty().sortedBy { it.dueEpochMs },
                                nowMs = nowMs,
                                onLessonClick = { lesson -> onInspectLesson(lesson) },
                                onAssignmentClick = onInspectAssignment,
                                onAddNote = { lesson -> onInspectLesson(lesson) },
                                onOpenCourse = when {
                                    onOpenCoursesForLesson != null -> onOpenCoursesForLesson
                                    onOpenCourses != null -> ({ lesson: Lesson -> onInspectLesson(lesson); onOpenCourses() })
                                    else -> null
                                },
                                onCollapse = { headerCollapse.floatValue = it },
                                active = pageDate == shownDate,
                                scrollToNow = pendingScrollNow,
                                onScrollToNowConsumed = { pendingScrollNow = false },
                                nextLessonHint = if (dayLessonsOfPage.isEmpty()) {
                                    nextLessonDayHint(pageDate, state.todayDate, lessonsByDay)
                                } else null,
                                bottomContentPadding = phoneBottomPadding,
                            )
                        }
                    }
                    PagerDateSync(pagerState, targetPageForState) { page ->
                        onShiftDays((page - targetPageForState) * if (isWeekMode) 7 else 1)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (overlayBlurEnabled) {
                                    Modifier
                                        .hazeSource(state = inspectorHazeState)
                                        .background(MaterialTheme.colorScheme.background)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        AnimatedContent(
                            targetState = state.scheduleMode,
                            transitionSpec = {
                                fadeIn(tween(200)).togetherWith(fadeOut(tween(120)))
                            },
                            label = "wideScheduleMode",
                            modifier = Modifier.fillMaxSize(),
                        ) { mode ->
                            val modeIsWeek = mode == ScheduleViewMode.WEEK
                            val modePagerState = if (mode == state.scheduleMode) {
                                pagerState
                            } else {
                                val fallbackTarget = PAGER_HALF + if (modeIsWeek) {
                                    originMonday.daysUntil(monday) / 7
                                } else {
                                    originDate.daysUntil(state.selectedDate)
                                }
                                rememberPagerState(initialPage = fallbackTarget, pageCount = { PAGER_HALF * 2 })
                            }
                            var touchpadGestureActive by remember(modePagerState) { mutableStateOf(false) }
                            HorizontalPager(
                                state = modePagerState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .touchpadDiagPointerLog("pager-outer", PointerEventPass.Initial)
                                    .touchpadDiagPointerLog("pager-outer", PointerEventPass.Final)
                                    .pagerTouchpadScroll(
                                        pagerState = modePagerState,
                                        onTouchpadActiveChange = { touchpadGestureActive = it },
                                    ),
                                pageSpacing = 16.dp,
                                beyondViewportPageCount = 1,
                                key = { it },
                            ) { page ->
                                val pageDate = dateOfPage(page, modeIsWeek)
                                if (modeIsWeek) {
                                    val periodWeek = remember(pageDate) {
                                        (0..6).map { pageDate.plus(it, DateTimeUnit.DAY) }
                                    }
                                    val pageSelectedDate = remember(pageDate, selectedDowOffset) {
                                        pageDate.plus(selectedDowOffset, DateTimeUnit.DAY)
                                    }
                                    val periodVisibleDates = remember(periodWeek, lessonsByDay, assignmentsByDay, pageSelectedDate) {
                                        visibleDatesOfWeek(periodWeek, lessonsByDay, assignmentsByDay, pageSelectedDate)
                                    }
                                    WideWeekTimetable(
                                        weekDates = periodVisibleDates,
                                        todayDate = state.todayDate,
                                        selectedDate = pageSelectedDate,
                                        inspectedLessonId = state.inspectedLesson?.id,
                                        lessonsByDay = lessonsByDay,
                                        assignmentsByDay = assignmentsByDay,
                                        lessonIdsWithNotes = lessonIdsWithNotes,
                                        courseIdsWithNotes = courseIdsWithNotes,
                                        courseNamesWithNotes = courseNamesWithNotes,
                                        nowMs = nowMs,
                                        onSelectDay = { date ->
                                            onSelectDate(date)
                                            onDrillIntoDay(ScheduleViewMode.DAY)
                                        },
                                        onLessonClick = { lesson -> onInspectLesson(lesson) },
                                        onAssignmentClick = onInspectAssignment,
                                        onAddNote = { lesson -> onInspectLesson(lesson) },
                                        onOpenCourse = weekOpenCourse,
                                    )
                                } else {
                                    WideDayDiaryView(
                                        selectedDate = pageDate,
                                        todayDate = state.todayDate,
                                        inspectedLessonId = state.inspectedLesson?.id,
                                        lessonIdsWithNotes = lessonIdsWithNotes,
                                        courseIdsWithNotes = courseIdsWithNotes,
                                        courseNamesWithNotes = courseNamesWithNotes,
                                        dayLessons = lessonsByDay[pageDate].orEmpty().sortedBy { it.startEpochMs },
                                        dayAssignments = assignmentsByDay[pageDate].orEmpty().sortedBy { it.dueEpochMs },
                                        nowMs = nowMs,
                                        onLessonClick = { lesson -> onInspectLesson(lesson) },
                                        onAssignmentClick = onInspectAssignment,
                                        onAddNote = { lesson -> onInspectLesson(lesson) },
                                        onOpenCourse = weekOpenCourse,
                                    )
                                }
                            }
                            if (mode == state.scheduleMode) {
                                PagerDateSync(
                                    pagerState = pagerState,
                                    targetPage = targetPageForState,
                                    touchpadActive = touchpadGestureActive,
                                ) { page ->
                                    onShiftDays((page - targetPageForState) * if (modeIsWeek) 7 else 1)
                                }
                            }
                        }
                    }
                }

                val isInspectorVisibleOrAnimating = showOverlayInspector || inspectorProgress.value > 0f
                val scrimSource = remember { MutableInteractionSource() }
                if (useDockedInspector && isInspectorVisibleOrAnimating) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = inspectorProgress.value }
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = if (colors.isLight) 0.12f else 0.30f))
                            .focusProperties { canFocus = false }
                            .then(
                                if (showOverlayInspector) {
                                    Modifier.clickable(
                                        interactionSource = scrimSource,
                                        indication = null,
                                    ) {
                                        focusManager.clearFocus(force = true)
                                        onInspectLesson(null)
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }

                if (useDockedInspector) {
                    val inspectorLesson = lastInspectedLesson ?: displayedLessons.firstOrNull() ?: WARMUP_PLACEHOLDER_LESSON
                    val shouldRenderInspector = isInspectorVisibleOrAnimating || warmingUpInspector
                    val linkedNote = findLinkedNoteForLesson(inspectorLesson, state.notes)
                    CompositionLocalProvider(
                        LocalOverlayHazeState provides if (overlayBlurEnabled) inspectorHazeState else null,
                    ) {
                        LessonInspectorPanel(
                            lesson = inspectorLesson,
                            linkedNote = linkedNote,
                            onSaveNote = onSaveNote,
                            onClose = {
                                focusManager.clearFocus(force = true)
                                onInspectLesson(null)
                            },
                            onCheckLecturerPlan = onCheckLecturerPlan,
                            onCheckRoomPlan = onCheckRoomPlan,
                            onOpenCourses = onOpenCourses,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .focusProperties { canFocus = showOverlayInspector }
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    if (shouldRenderInspector) {
                                        layout(placeable.width, placeable.height) {
                                            placeable.placeRelative(0, 0)
                                        }
                                    } else {
                                        layout(0, 0) {}
                                    }
                                }
                                .graphicsLayer {
                                    if (isInspectorVisibleOrAnimating) {
                                        val p = inspectorProgress.value
                                        alpha = p
                                        translationX = (1f - p) * size.width
                                    } else if (warmingUpInspector) {
                                        alpha = 0.005f
                                        translationX = 0f
                                    } else {
                                        alpha = 0f
                                    }
                                }
                                .width(340.dp)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

private val WARMUP_PLACEHOLDER_LESSON = Lesson(
    id = "__warmup_inspector__",
    planId = "me",
    courseId = null,
    courseName = "Podgląd zajęć",
    classType = "Wykład",
    groupNo = 1,
    startEpochMs = 1_764_576_000_000L,
    endEpochMs = 1_764_581_400_000L,
    room = "101",
    building = "AEiI",
    lecturers = "Prowadzący",
    unitId = null,
    fetchedAtEpochMs = 0L,
)

/** Mon-Fri, extended to Saturday/Sunday only when those days have events or are selected. */
/** Hint for the empty-day state: when the next lesson day is. */
private fun nextLessonDayHint(
    from: LocalDate,
    today: LocalDate,
    lessonsByDay: Map<LocalDate, List<Lesson>>,
): String {
    val next = lessonsByDay.entries.filter { it.key > from && it.value.isNotEmpty() }.minOfOrNull { it.key }
        ?: return "Brak kolejnych zajęć w planie"
    return when (next) {
        today.plus(1, DateTimeUnit.DAY) -> "Następne zajęcia jutro"
        else -> "Następne zajęcia: " + DateTimeFormatters.formatFullDate(next)
    }
}

private fun visibleDatesOfWeek(
    weekDates: List<LocalDate>,
    lessonsByDay: Map<LocalDate, List<Lesson>>,
    assignmentsByDay: Map<LocalDate, List<MoodleAssignment>>,
    selectedDate: LocalDate,
): List<LocalDate> {
    val sat = weekDates[5]
    val sun = weekDates[6]
    val hasSatEvents = lessonsByDay[sat]?.isNotEmpty() == true || assignmentsByDay[sat]?.isNotEmpty() == true
    val hasSunEvents = lessonsByDay[sun]?.isNotEmpty() == true || assignmentsByDay[sun]?.isNotEmpty() == true
    return when {
        hasSunEvents || selectedDate == sun -> weekDates
        hasSatEvents || selectedDate == sat -> weekDates.take(6)
        else -> weekDates.take(5)
    }
}

private const val PAGER_HALF = 20_000

internal enum class TouchpadSwipePhase {
    Idle,
    Tracking,
    Committed,
}

internal sealed interface TouchpadSwipeEffect {
    data object Ignore : TouchpadSwipeEffect
    data class RubberBand(val offsetPx: Float) : TouchpadSwipeEffect
    data class Commit(val direction: Int) : TouchpadSwipeEffect
    data object Swallow : TouchpadSwipeEffect
    data object SpringBack : TouchpadSwipeEffect
}

/**
 * Discrete "one page per gesture" state machine for desktop touchpad / Shift+wheel scrolling:
 * Idle -> Tracking (rubber-band up to 15% of width) -> Committed (locked for the whole
 * momentum/inertia tail until no horizontal events arrive for [debounceMs]).
 */
internal class DiscreteTouchpadPagerStateMachine(
    private val debounceMs: Long = TOUCHPAD_GESTURE_DEBOUNCE_MS,
) {
    var phase: TouchpadSwipePhase = TouchpadSwipePhase.Idle
        private set
    var accumulatedPx: Float = 0f
        private set
    var committedDirection: Int = 0
        private set
    var lastEventMs: Long = Long.MIN_VALUE
        private set

    /** True when the last [onScrollEvent] re-armed the machine from inside a momentum stream. */
    var rearmed: Boolean = false
        private set

    // Momentum-stream analysis (Committed phase only): Windows precision touchpads deliver back-to-back
    // swipes as ONE continuous event stream (previous tail decays straight into the next swipe), so a quiet
    // gap never occurs. We detect the start of a fresh finger gesture from the signal shape instead.
    private var commitMs: Long = Long.MIN_VALUE
    private var momentumSign: Int = 0
    private val recentDx = FloatArray(3)
    private var recentCount = 0
    private var peakLevel: Float = 0f
    private var valleyLevel: Float = Float.MAX_VALUE
    private var risingStreak: Int = 0
    private var newGesturePending: Boolean = false
    private var reversalStreak: Int = 0

    private fun pushRecent(dx: Float) {
        recentDx[0] = recentDx[1]
        recentDx[1] = recentDx[2]
        recentDx[2] = dx
        if (recentCount < 3) recentCount++
    }

    private fun medianMag3(): Float {
        val a = abs(recentDx[0])
        val b = abs(recentDx[1])
        val c = abs(recentDx[2])
        return maxOf(minOf(a, b), minOf(maxOf(a, b), c))
    }

    private fun resetMomentumTracking(dx: Float, uptimeMillis: Long) {
        commitMs = uptimeMillis
        momentumSign = if (dx > 0f) 1 else -1
        recentCount = 0
        peakLevel = 0f
        valleyLevel = Float.MAX_VALUE
        risingStreak = 0
        reversalStreak = 0
        newGesturePending = false
    }

    /** Feeds one Committed-phase event; true when it marks the start of a new finger gesture. */
    private fun detectNewGesture(dx: Float, uptimeMillis: Long): Boolean {
        pushRecent(dx)
        val old = uptimeMillis - commitMs >= NEW_GESTURE_MIN_SINCE_COMMIT_MS
        // 1) Direction reversal that is growing: the finger started a swipe the other way.
        val opposite = (dx > 0f && momentumSign < 0) || (dx < 0f && momentumSign > 0)
        reversalStreak = if (opposite && abs(dx) >= REVERSAL_MIN_MAG) reversalStreak + 1 else 0
        if (old && reversalStreak >= 2) return true
        // 2) Same direction: median-of-3 magnitude (immune to single-event dips/spikes) rises clearly out
        // of the momentum valley after having decayed.
        if (recentCount < 3) return false
        val level = medianMag3()
        val decayed = valleyLevel != Float.MAX_VALUE && valleyLevel <= peakLevel * NEW_GESTURE_VALLEY_RATIO
        val rose = decayed && level >= maxOf(valleyLevel * NEW_GESTURE_RISE_FACTOR, valleyLevel + NEW_GESTURE_RISE_MARGIN)
        risingStreak = if (rose) risingStreak + 1 else 0
        if (risingStreak >= 2) newGesturePending = true
        if (!rose) {
            if (level >= peakLevel) {
                peakLevel = level
                valleyLevel = Float.MAX_VALUE
            } else if (level < valleyLevel) {
                valleyLevel = level
            }
        }
        // A proven rise that arrives before the minimum spacing fires as soon as the spacing has elapsed.
        return old && newGesturePending
    }

    fun onScrollEvent(
        dx: Float,
        dy: Float,
        uptimeMillis: Long,
        pageWidthPx: Float,
    ): TouchpadSwipeEffect {
        if (abs(dx) <= abs(dy) || abs(dx) < 1e-4f) {
            return TouchpadSwipeEffect.Ignore
        }

        if (phase != TouchpadSwipePhase.Idle &&
            lastEventMs != Long.MIN_VALUE &&
            uptimeMillis - lastEventMs > debounceMs
        ) {
            resetToIdle()
        }

        val width = pageWidthPx.coerceAtLeast(1f)
        val stepPx = (width * 0.12f).coerceIn(80f, 160f)
        val thresholdPx = (width * 0.08f).coerceIn(64f, 120f)
        val maxRubberBandPx = width * 0.15f
        val deltaPx = dx * stepPx

        rearmed = false
        if (phase == TouchpadSwipePhase.Committed && lastEventMs != Long.MIN_VALUE &&
            commitMs != Long.MIN_VALUE && detectNewGesture(dx, uptimeMillis)
        ) {
            // Seed with the events that proved the new gesture so the usual commit threshold applies.
            val seed = if (recentDx[1] * dx > 0f) recentDx[1] else 0f
            resetToIdle()
            rearmed = true
            accumulatedPx = seed * stepPx
        }

        lastEventMs = uptimeMillis

        return when (phase) {
            TouchpadSwipePhase.Idle, TouchpadSwipePhase.Tracking -> {
                val nextAccum = accumulatedPx + deltaPx
                if (abs(nextAccum) >= thresholdPx) {
                    val dir = if (nextAccum > 0f) 1 else -1
                    phase = TouchpadSwipePhase.Committed
                    committedDirection = dir
                    accumulatedPx = nextAccum
                    resetMomentumTracking(dx, uptimeMillis)
                    TouchpadSwipeEffect.Commit(dir)
                } else {
                    phase = TouchpadSwipePhase.Tracking
                    accumulatedPx = nextAccum
                    TouchpadSwipeEffect.RubberBand(nextAccum.coerceIn(-maxRubberBandPx, maxRubberBandPx))
                }
            }
            TouchpadSwipePhase.Committed -> TouchpadSwipeEffect.Swallow
        }
    }

    internal companion object {
        const val NEW_GESTURE_MIN_SINCE_COMMIT_MS = 200L
        const val NEW_GESTURE_VALLEY_RATIO = 0.5f
        const val NEW_GESTURE_RISE_FACTOR = 2.2f
        const val NEW_GESTURE_RISE_MARGIN = 0.8f
        const val REVERSAL_MIN_MAG = 0.2f
    }

    fun onQuietTimeout(uptimeMillis: Long): TouchpadSwipeEffect {
        if (phase == TouchpadSwipePhase.Idle) return TouchpadSwipeEffect.Ignore
        if (lastEventMs != Long.MIN_VALUE && uptimeMillis - lastEventMs < debounceMs) {
            return TouchpadSwipeEffect.Ignore
        }
        val wasTracking = phase == TouchpadSwipePhase.Tracking
        resetToIdle()
        return if (wasTracking) TouchpadSwipeEffect.SpringBack else TouchpadSwipeEffect.Ignore
    }

    private fun resetToIdle() {
        phase = TouchpadSwipePhase.Idle
        accumulatedPx = 0f
        committedDirection = 0
        lastEventMs = Long.MIN_VALUE
        commitMs = Long.MIN_VALUE
        recentCount = 0
    }
}

/**
 * Desktop touchpad / Shift+wheel horizontal scrolling -> discrete "one page per gesture"
 * driving [HorizontalPager]: small movements rubber-band up to 15% of width and spring back,
 * crossing the threshold commits exactly one 220ms eased page turn, and the remaining
 * momentum/inertia tail is swallowed until quiet for [TOUCHPAD_GESTURE_DEBOUNCE_MS].
 * Vertical scrolling (|dy| >= |dx|) is left untouched.
 */
@Composable
private fun Modifier.pagerTouchpadScroll(
    pagerState: PagerState,
    onTouchpadActiveChange: (Boolean) -> Unit = {},
): Modifier {
    val scope = rememberCoroutineScope()
    val latestPager by rememberUpdatedState(pagerState)
    val latestActiveChange by rememberUpdatedState(onTouchpadActiveChange)
    return pointerInput(pagerState) {
        val stateMachine = DiscreteTouchpadPagerStateMachine()
        var anchorPage = pagerState.targetPage
        var gestureBaseOffsetPx = 0f
        var scrollJob: kotlinx.coroutines.Job? = null
        var animJob: kotlinx.coroutines.Job? = null
        var quietJob: kotlinx.coroutines.Job? = null

        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type != PointerEventType.Scroll) continue
                val change = event.changes.firstOrNull() ?: continue
                TouchpadLog.log {
                    "[tp] scroll ${TouchpadLog.describe(event)} phase=${stateMachine.phase} " +
                        "page=${latestPager.currentPage}/${latestPager.targetPage}/${latestPager.settledPage} " +
                        "inProgress=${latestPager.isScrollInProgress} anim=${animJob?.isActive} quiet=${quietJob?.isActive}"
                }
                if (change.isConsumed) {
                    TouchpadLog.log { "[tp] skipped: already consumed by an ancestor" }
                    continue
                }

                val d = change.scrollDelta
                val wasIdle = stateMachine.phase == TouchpadSwipePhase.Idle
                val pager = latestPager
                val pageWidth = size.width.toFloat().coerceAtLeast(1f)
                val layoutInfo = pager.layoutInfo
                val pageStepPx = (layoutInfo.pageSize + layoutInfo.pageSpacing)
                    .takeIf { it > 0 }
                    ?.toFloat()
                    ?: pageWidth
                // Wall-clock time, not the event timestamp: it must keep running (and be comparable with
                // the quiet timer) while the cursor is still and no frames are produced.
                val now = touchpadWallClockMs()
                val timedOutFromPrev = !wasIdle &&
                    stateMachine.lastEventMs != Long.MIN_VALUE &&
                    now - stateMachine.lastEventMs > TOUCHPAD_GESTURE_DEBOUNCE_MS

                val effect = stateMachine.onScrollEvent(
                    dx = d.x,
                    dy = d.y,
                    uptimeMillis = now,
                    pageWidthPx = pageWidth,
                )
                TouchpadLog.log {
                    "[tp] effect=$effect phase=${stateMachine.phase} accum=${stateMachine.accumulatedPx} " +
                        "wasIdle=$wasIdle timedOutFromPrev=$timedOutFromPrev now=$now"
                }
                if (effect == TouchpadSwipeEffect.Ignore) continue

                change.consume()

                if (wasIdle || timedOutFromPrev || stateMachine.rearmed) {
                    val maxPage = (pager.pageCount - 1).coerceAtLeast(0)
                    anchorPage = pager.targetPage.coerceIn(0, maxPage)
                    gestureBaseOffsetPx = ((pager.currentPage - anchorPage) + pager.currentPageOffsetFraction) * pageStepPx
                }

                quietJob?.cancel()
                TouchpadLog.log { "[tp] quiet timer start at=$now (+${TOUCHPAD_GESTURE_DEBOUNCE_MS}ms)" }
                quietJob = scope.launch {
                    // delay() is timer-driven; withFrameNanos would stall while the window is idle
                    // (stationary cursor, no animation), leaving the gesture locked.
                    while (true) {
                        val remaining = now + TOUCHPAD_GESTURE_DEBOUNCE_MS - touchpadWallClockMs()
                        if (remaining <= 0L) break
                        delay(remaining)
                    }
                    val timeoutEffect = stateMachine.onQuietTimeout(touchpadWallClockMs())
                    TouchpadLog.log {
                        "[tp] quiet timer fired clock=${touchpadWallClockMs()} -> $timeoutEffect phase=${stateMachine.phase} " +
                            "animActive=${animJob?.isActive}"
                    }
                    if (timeoutEffect == TouchpadSwipeEffect.SpringBack) {
                        scrollJob?.cancel()
                        animJob?.cancel()
                        val maxPage = (pager.pageCount - 1).coerceAtLeast(0)
                        val backTarget = anchorPage.coerceIn(0, maxPage)
                        animJob = scope.launch {
                            try {
                                pager.animateScrollToPage(
                                    page = backTarget,
                                    animationSpec = tween(durationMillis = PAGER_ANIMATION_MS, easing = FastOutSlowInEasing),
                                )
                            } finally {
                                if (stateMachine.phase == TouchpadSwipePhase.Idle) {
                                    latestActiveChange(false)
                                }
                            }
                        }
                    } else if (animJob?.isActive != true) {
                        latestActiveChange(false)
                    }
                }

                when (effect) {
                    is TouchpadSwipeEffect.RubberBand -> {
                        latestActiveChange(true)
                        val maxRubberBandPx = pageWidth * 0.15f
                        val minBound = minOf(-maxRubberBandPx, gestureBaseOffsetPx)
                        val maxBound = maxOf(maxRubberBandPx, gestureBaseOffsetPx)
                        val targetOffsetPx = (gestureBaseOffsetPx + effect.offsetPx).coerceIn(minBound, maxBound)
                        val baseAnchor = anchorPage
                        scrollJob?.cancel()
                        animJob?.cancel()
                        scrollJob = scope.launch {
                            val currentOffsetPx =
                                ((pager.currentPage - baseAnchor) + pager.currentPageOffsetFraction) * pageStepPx
                            val delta = targetOffsetPx - currentOffsetPx
                            if (abs(delta) > 0.5f) {
                                pager.scroll(MutatePriority.UserInput) { scrollBy(delta) }
                            }
                        }
                    }
                    is TouchpadSwipeEffect.Commit -> {
                        TouchpadLog.log { "[tp] page commit dir=${effect.direction} anchor=$anchorPage" }
                        latestActiveChange(true)
                        scrollJob?.cancel()
                        animJob?.cancel()
                        val maxPage = (pager.pageCount - 1).coerceAtLeast(0)
                        val targetPage = (anchorPage + effect.direction).coerceIn(0, maxPage)
                        animJob = scope.launch {
                            try {
                                pager.animateScrollToPage(
                                    page = targetPage,
                                    animationSpec = tween(durationMillis = PAGER_ANIMATION_MS, easing = FastOutSlowInEasing),
                                )
                            } finally {
                                if (stateMachine.phase == TouchpadSwipePhase.Idle) {
                                    latestActiveChange(false)
                                }
                            }
                        }
                    }
                    TouchpadSwipeEffect.Swallow, TouchpadSwipeEffect.SpringBack, TouchpadSwipeEffect.Ignore -> Unit
                }
            }
        }
    }
}

private const val TOUCHPAD_GESTURE_DEBOUNCE_MS = 230L

private val touchpadClockOrigin = kotlin.time.TimeSource.Monotonic.markNow()

/**
 * Monotonic wall-clock milliseconds used to time touchpad gestures (independent of frames, pointer
 * events and event timestamps). Replaceable so scene tests with a virtual frame clock stay deterministic.
 */
internal var touchpadClockMsSource: () -> Long = { touchpadClockOrigin.elapsedNow().inWholeMilliseconds + 1_000L }

private fun touchpadWallClockMs(): Long = touchpadClockMsSource()
private const val PAGER_ANIMATION_MS = 220

/** Keeps a pager and the selected date in sync in both directions. */
@Composable
private fun PagerDateSync(
    pagerState: PagerState,
    targetPage: Int,
    touchpadActive: Boolean = false,
    onSettled: (Int) -> Unit,
) {
    val latestTarget by rememberUpdatedState(targetPage)
    val latestSettled by rememberUpdatedState(onSettled)
    val latestTouchpadActive by rememberUpdatedState(touchpadActive)
    val dragged by pagerState.interactionSource.collectIsDraggedAsState()
    var programmaticTarget by remember { mutableStateOf<Int?>(null) }
    // Selected date changed from outside (strip, calendar, Today, arrows) -> animate the pager.
    // Never fight a finger that is already dragging again (VM echo of the previous swipe).
    LaunchedEffect(targetPage) {
        if (pagerState.currentPage != targetPage && !dragged && !latestTouchpadActive) {
            programmaticTarget = targetPage
            try {
                val delta = targetPage - pagerState.currentPage
                if (abs(delta) > 2) {
                    pagerState.scrollToPage(targetPage - if (delta > 0) 1 else -1)
                }
                pagerState.animateScrollToPage(
                    page = targetPage,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                )
            } finally {
                programmaticTarget = null
            }
        }
    }
    // User swiped and the pager settled on another page -> report to the selected date.
    LaunchedEffect(pagerState) {
        snapshotFlow {
            Triple(pagerState.settledPage, programmaticTarget, latestTouchpadActive)
        }.collect { (page, progTarget, tpActive) ->
            if (progTarget == null && !tpActive && page != latestTarget) {
                latestSettled(page)
            }
        }
    }
}

@Composable
private fun PlanPreviewBar(
    planName: String,
    isLoading: Boolean,
    lessonCount: Int,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.accent.copy(alpha = if (colors.isLight) 0.10f else 0.18f))
            .border(0.75.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Person,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Podgląd: $planName",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (isLoading) "Pobieram plan z USOS..." else "Tylko podgląd · $lessonCount zajęć · nie zapisano",
                style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!isLoading) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accent)
                    .interactiveClick {
                        focusManager.clearFocus(force = true)
                        onSave()
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Zapisz jako plan",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.onAccent,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .focusProperties { canFocus = false }
                .interactiveClick {
                    focusManager.clearFocus(force = true)
                    onClose()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Zamknij podgląd",
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    if (isLoading) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
            color = colors.accent,
        )
    }
}

internal data class PhoneWeekHourHeight(
    val hourHeight: Dp,
    val needsVerticalScroll: Boolean,
)

internal data class FittedBlockTitle(
    val text: String,
    val fontSizeSp: Float,
    val lineHeightSp: Float,
    val letterSpacingSp: Float,
    val maxLines: Int,
)

/**
 * Dynamic hour span for the phone week grid: floors earliest start and ceils latest end,
 * expanding to at least [minSpanHours] (default 08:00–16:00) so light weeks stay well-proportioned.
 */
internal fun computePhoneWeekHourRange(
    lessons: List<Lesson>,
    minSpanHours: Int = 8,
    defaultStartHour: Int = 8,
    defaultEndHour: Int = 16,
): Pair<Int, Int> {
    if (lessons.isEmpty()) return defaultStartHour to defaultEndHour
    val minStartMin = lessons.minOf { minuteOfDay(it.startEpochMs) }
    val maxEndMin = lessons.maxOf { lesson ->
        val sMin = minuteOfDay(lesson.startEpochMs)
        val eMin = minuteOfDay(lesson.endEpochMs)
        if (eMin <= sMin) (sMin + 45).coerceAtMost(24 * 60) else eMin
    }
    var s = (minStartMin / 60).coerceIn(0, 23)
    var e = ((maxEndMin + 59) / 60).coerceIn(s + 1, 24)
    if (e - s < minSpanHours) {
        val deficit = minSpanHours - (e - s)
        val growBefore = minOf(deficit, (s - defaultStartHour).coerceAtLeast(0))
        s -= growBefore
        val growAfter = minOf(deficit - growBefore, (24 - e).coerceAtLeast(0))
        e += growAfter
        val remaining = minSpanHours - (e - s)
        if (remaining > 0) {
            s = (s - remaining).coerceAtLeast(0)
        }
    }
    return s to e
}

/**
 * Fits all [totalHours] inside [availableHeight] with no vertical scrolling when each hour
 * remains at least [minHourHeight]; falls back to scrolling on very short screens or long days.
 */
internal fun computePhoneWeekHourHeight(
    availableHeight: Dp,
    totalHours: Int,
    minHourHeight: Dp = PHONE_WEEK_MIN_HOUR_HEIGHT,
): PhoneWeekHourHeight {
    val safeHours = totalHours.coerceAtLeast(1)
    val fitted = availableHeight / safeHours
    return if (fitted < minHourHeight) {
        PhoneWeekHourHeight(hourHeight = minHourHeight, needsVerticalScroll = true)
    } else {
        PhoneWeekHourHeight(hourHeight = fitted, needsVerticalScroll = false)
    }
}

/**
 * Mon–Fri always get equal full width; Saturday/Sunday shrink to [emptyWeekendWidth] when free
 * and automatically expand to full width whenever they contain lessons or Moodle deadlines.
 */
internal fun computePhoneWeekColumnWidths(
    availableWidth: Dp,
    isCompactWeekend: List<Boolean>,
    emptyWeekendWidth: Dp = PHONE_WEEK_EMPTY_WEEKEND_WIDTH,
): List<Dp> {
    val compactCount = isCompactWeekend.count { it }
    val activeCount = (isCompactWeekend.size - compactCount).coerceAtLeast(1)
    val clampedEmpty = minOf(emptyWeekendWidth, (availableWidth * 0.14f) / compactCount.coerceAtLeast(1))
    val remaining = (availableWidth - clampedEmpty * compactCount).coerceAtLeast(0.dp)
    val activeWidth = remaining / activeCount
    return isCompactWeekend.map { if (it) clampedEmpty else activeWidth }
}

/** Compact room text for narrow week blocks: removes "Sala " prefix, numeric capacity and faculty. */
internal fun compactWeekRoom(room: String?, building: String? = null): String? {
    val cleaned = room?.trim()
        ?.removePrefix("Sala ")?.removePrefix("sala ")?.removePrefix("s. ")
        ?.let { raw ->
            WEEK_CAPACITY_REGEX.replace(raw) { m ->
                val inner = m.groupValues[1].trim()
                if (inner.all { it.isDigit() }) "" else inner
            }
        }
        ?.replace(WEEK_WHITESPACE_REGEX, " ")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
    return cleaned ?: building?.trim()?.takeIf { it.isNotEmpty() }?.let { pl.polslhub.ui.components.shortFaculty(it) }
}

private val WEEK_CAPACITY_REGEX = Regex("""\(([^)]*)\)""")
private val WEEK_WHITESPACE_REGEX = Regex("""\s+""")
private val POLISH_SINGLE_LETTER_TAIL_REGEX = Regex("""(?<=^|[\s\u00A0])([iwzoau]) +(?=\S)""")
private val POLISH_START_PREP_REGEX = Regex("""^([WZO]) +(?=\S)""")

private val POLISH_STOP_WORDS = setOf(
    "i", "w", "z", "o", "a", "u", "na", "do", "od", "po", "dla", "przy",
    "oraz", "ze", "za", "pod", "nad", "przez", "we", "bez",
)

private val COURSE_WORD_ABBREVIATIONS = mapOf(
    "algebra" to "Alg.",
    "algorytmy" to "Alg.",
    "algorytmika" to "Alg.",
    "analiza" to "Anal.",
    "analogowe" to "anal.",
    "analogowych" to "anal.",
    "angielski" to "ang.",
    "aplikacji" to "apl.",
    "architektura" to "Arch.",
    "automaty" to "Aut.",
    "automatyki" to "aut.",
    "automatów" to "aut.",
    "badania" to "Bad.",
    "bazy" to "Bazy",
    "bezpieczeństwo" to "Bezp.",
    "chmurowe" to "chmur.",
    "chmurowych" to "chmur.",
    "cyfrowa" to "cyfr.",
    "cyfrowe" to "cyfr.",
    "cyfrowej" to "cyfr.",
    "cyfrowych" to "cyfr.",
    "danych" to "dan.",
    "dyskretna" to "dyskr.",
    "ekonomia" to "Ekon.",
    "ekonomii" to "ekon.",
    "elektroniczne" to "elektr.",
    "elektronicznych" to "elektr.",
    "elektronika" to "Elektr.",
    "elementy" to "Elem.",
    "fizyczne" to "fiz.",
    "fizyka" to "Fiz.",
    "formalne" to "form.",
    "formalnych" to "form.",
    "funkcyjne" to "funkc.",
    "funkcyjnego" to "funkc.",
    "grafika" to "Graf.",
    "grafiki" to "graf.",
    "informatyka" to "Inf.",
    "informatyki" to "inf.",
    "inteligencja" to "intel.",
    "intelektualnej" to "intel.",
    "internetowe" to "inter.",
    "internetowych" to "inter.",
    "inżynieria" to "Inż.",
    "język" to "J.",
    "języki" to "Jęz.",
    "języków" to "jęz.",
    "kompilatory" to "Komp.",
    "komputerowa" to "komp.",
    "komputerowe" to "komp.",
    "komputerowych" to "komp.",
    "komunikacja" to "Kom.",
    "konstrukcja" to "Konstr.",
    "laboratorium" to "Lab.",
    "liniowa" to "lin.",
    "liniowej" to "lin.",
    "logika" to "Log.",
    "maszynowe" to "masz.",
    "matematyczna" to "mat.",
    "matematyczne" to "mat.",
    "matematycznej" to "mat.",
    "matematycznych" to "mat.",
    "matematyka" to "Mat.",
    "mechanika" to "Mech.",
    "metody" to "Met.",
    "miernictwo" to "miern.",
    "mobilnych" to "mob.",
    "niemiecki" to "niem.",
    "numeryczne" to "num.",
    "obiektowe" to "obiekt.",
    "obiektowego" to "obiekt.",
    "obliczenia" to "Obl.",
    "obrazów" to "obr.",
    "obwodów" to "obw.",
    "ochrona" to "Ochr.",
    "operacyjne" to "oper.",
    "operacyjnych" to "oper.",
    "oprogramowania" to "oprog.",
    "optymalizacja" to "Opt.",
    "podstaw" to "podst.",
    "podstawy" to "Podst.",
    "polski" to "pol.",
    "prawdopodobieństwa" to "prawd.",
    "probabilistyka" to "Prob.",
    "programowania" to "progr.",
    "programowanie" to "Progr.",
    "projekt" to "Proj.",
    "projektowanie" to "Proj.",
    "projektu" to "proj.",
    "przedsiębiorczość" to "Przeds.",
    "przetwarzanie" to "Przetw.",
    "rachunek" to "Rach.",
    "robotyka" to "Rob.",
    "robotyki" to "rob.",
    "rozproszone" to "rozpr.",
    "rozproszonych" to "rozpr.",
    "równania" to "Równ.",
    "równoległe" to "równol.",
    "równoległego" to "równol.",
    "różniczkowe" to "różn.",
    "seminarium" to "Sem.",
    "sieci" to "Sieci",
    "sieciowe" to "siec.",
    "sieciowych" to "siec.",
    "skryptowe" to "skrypt.",
    "skryptowych" to "skrypt.",
    "statystyczne" to "stat.",
    "statystyka" to "Stat.",
    "sterowania" to "ster.",
    "sterowanie" to "Ster.",
    "struktury" to "str.",
    "sygnałów" to "syg.",
    "systemy" to "Sys.",
    "systemów" to "sys.",
    "sztuczna" to "Szt.",
    "technologia" to "Tech.",
    "technologie" to "Tech.",
    "technologii" to "tech.",
    "teoria" to "Teor.",
    "uczenie" to "Ucz.",
    "układy" to "ukł.",
    "układów" to "ukł.",
    "wbudowane" to "wbud.",
    "wbudowanych" to "wbud.",
    "wprowadzenie" to "Wprow.",
    "współbieżne" to "współb.",
    "współbieżnego" to "współb.",
    "wychowanie" to "Wych.",
    "zarządzanie" to "Zarz.",
)

/**
 * Binds Polish single-letter conjunctions and prepositions ("i", "w", "z", "o", "a", "u") to the
 * following word with a non-breaking space so line wrapping never strands them alone or at line end.
 * Mid-title uppercase tokens such as Roman numeral "I" are left untouched.
 */
internal fun bindPolishShortWords(text: String): String =
    text
        .replace(POLISH_START_PREP_REGEX, "$1\u00A0")
        .replace(POLISH_SINGLE_LETTER_TAIL_REGEX, "$1\u00A0")

private fun preserveCase(original: String, abbr: String): String {
    if (original.isEmpty() || abbr.isEmpty()) return abbr
    return if (original[0].isUpperCase()) {
        abbr.replaceFirstChar { it.uppercase() }
    } else {
        abbr.replaceFirstChar { it.lowercase() }
    }
}

private fun abbreviateToken(token: String, aggressive: Boolean): String {
    val clean = token.trim()
    if (clean.isEmpty()) return clean
    // Keep tags like (C1), B2+, II, or punctuation-only separators untouched.
    if (clean.startsWith("(") && clean.endsWith(")")) return clean
    val trailingPunct = clean.takeLastWhile { it in ",;:" }
    val core = clean.dropLast(trailingPunct.length)
    if (core.isEmpty()) return clean
    val lower = core.lowercase()
    if (core.any { it.isDigit() } || lower in POLISH_STOP_WORDS) return clean
    COURSE_WORD_ABBREVIATIONS[lower]?.let { abbr ->
        return preserveCase(core, abbr)
    }
    if (core.length <= 4) return clean
    if (!aggressive && core.length <= 6) return clean
    val cut = if (aggressive) 3 else 4
    val stem = core.take(cut).trimEnd('-', '.')
    return if (stem.length < core.length) "$stem." else core
}

/**
 * Generates an acronym such as "Konstrukcja układów cyfrowych" -> "KUC",
 * "Algorytmy i struktury danych" -> "ASD", keeping trailing level tokens like "C1" / "B2+".
 * Single-word titles use a short prefix ("Fizyka" -> "Fiz.") instead of a lone letter.
 */
internal fun courseAcronym(rawName: String): String {
    val tokens = rawName.trim().replace(WEEK_WHITESPACE_REGEX, " ")
        .split(' ')
        .filter { it.isNotBlank() }
    if (tokens.isEmpty()) return ""
    val levelTokens = mutableListOf<String>()
    val contentWords = mutableListOf<String>()
    for (t in tokens) {
        val unwrapped = t.trim('(', ')', ',', ';', ':', '-', '–', '—', '/', '.')
        if (unwrapped.isEmpty() || unwrapped.none { it.isLetterOrDigit() }) continue
        val isLevel = unwrapped.any { it.isDigit() } || unwrapped in setOf("I", "II", "III", "IV", "V", "VI")
        when {
            isLevel && unwrapped.length <= 4 -> levelTokens.add(unwrapped)
            unwrapped.lowercase() in POLISH_STOP_WORDS -> Unit
            unwrapped.any { it.isLetter() } -> contentWords.add(unwrapped)
        }
    }
    val head = when {
        contentWords.isEmpty() -> tokens.first().take(4)
        contentWords.size == 1 -> {
            val w = contentWords.first()
            COURSE_WORD_ABBREVIATIONS[w.lowercase()]?.let { preserveCase(w, it) }
                ?: if (w.length <= 5) w else "${w.take(4)}."
        }
        else -> contentWords.joinToString("") { it.first().uppercaseChar().toString() }
    }
    return if (levelTokens.isNotEmpty() && contentWords.size <= 3) {
        "$head ${levelTokens.joinToString(" ")}"
    } else {
        head
    }
}

/**
 * Ordered label candidates from most complete to most compact so blocks pick the richest
 * label that fits without breaking any word mid-word or stranding short Polish conjunctions.
 */
internal fun courseAbbreviationCandidates(rawName: String): List<String> {
    val normalized = rawName.trim().replace(WEEK_WHITESPACE_REGEX, " ")
    if (normalized.isEmpty()) return listOf("")
    val tokens = normalized.split(' ')
    val result = LinkedHashSet<String>()
    result.add(bindPolishShortWords(normalized))
    // Smart academic Polish abbreviations (e.g. "Konstr. ukł. cyfr.")
    val smart = tokens.joinToString(" ") { abbreviateToken(it, aggressive = false) }
    result.add(bindPolishShortWords(smart))
    // Shorter form without filler words for tight blocks
    val noStop = tokens
        .filterIndexed { idx, tok -> idx == 0 || tok.lowercase() !in POLISH_STOP_WORDS }
        .joinToString(" ") { abbreviateToken(it, aggressive = false) }
    result.add(bindPolishShortWords(noStop))
    // More aggressive truncation for unusual long words not in the dictionary
    val compact = tokens
        .filterIndexed { idx, tok -> idx == 0 || tok.lowercase() !in POLISH_STOP_WORDS }
        .joinToString(" ") { abbreviateToken(it, aggressive = true) }
    result.add(bindPolishShortWords(compact))
    // Acronym ("KUC", "ASD", "MS", "JA C1")
    result.add(courseAcronym(normalized))
    return result.filter { it.isNotBlank() }
}

/** True when [layout] split a single word (or a bound non-breaking space) across two lines. */
internal fun hasMidWordBreak(layout: TextLayoutResult, text: String): Boolean {
    for (line in 0 until layout.lineCount - 1) {
        val end = layout.getLineEnd(line, visibleEnd = false)
        if (end <= 0 || end >= text.length) continue
        val prev = text[end - 1]
        val next = text[end]
        if (prev == '\u00A0') return true
        // Reject breaks inside letters/digits OR before trailing punctuation like "." or ",".
        if (prev.isLetterOrDigit() && (next.isLetterOrDigit() || next in ".,;:!?)")) return true
    }
    return false
}

/** True when a multi-line layout strands a Polish conjunction or preposition alone on a line. */
internal fun hasOrphanStopWordLine(layout: TextLayoutResult, text: String): Boolean {
    if (layout.lineCount <= 1) return false
    for (line in 0 until layout.lineCount) {
        val start = layout.getLineStart(line)
        val end = layout.getLineEnd(line, visibleEnd = true).coerceIn(start, text.length)
        val lineText = text.substring(start, end).trim()
        if (lineText.lowercase() in POLISH_STOP_WORDS) return true
    }
    return false
}

internal fun selectWeekBlockTitle(
    courseName: String,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    baseStyle: TextStyle,
    maxWidthPx: Int,
    maxHeightPx: Int,
): FittedBlockTitle {
    val candidates = courseAbbreviationCandidates(courseName)
    val acronym = candidates.lastOrNull() ?: courseName
    if (maxWidthPx <= 0 || maxHeightPx <= 0) {
        return FittedBlockTitle(acronym, 8.5f, 9.6f, -0.35f, 1)
    }

    val full = candidates.firstOrNull() ?: courseName
    val tiers: List<Triple<String, FloatArray, Float>> = buildList {
        add(Triple(full, floatArrayOf(11.0f, 10.0f, 9.2f), -0.1f))
        candidates.drop(1).dropLast(1).forEach { abbr ->
            add(Triple(abbr, floatArrayOf(10.0f, 9.2f, 8.8f), -0.1f))
        }
        add(Triple(acronym, floatArrayOf(10.5f, 9.5f, 8.8f, 8.0f, 7.5f, 7.0f), -0.35f))
    }

    for ((text, sizes, letterSpacingSp) in tiers) {
        val isAcronym = text == acronym
        for (sizeSp in sizes) {
            val lineHeightSp = (sizeSp * 1.12f).coerceAtLeast(sizeSp + 0.8f)
            val style = baseStyle.copy(
                fontSize = sizeSp.sp,
                lineHeight = lineHeightSp.sp,
                letterSpacing = letterSpacingSp.sp,
            )
            val measured = textMeasurer.measure(
                text = text,
                style = style,
                overflow = TextOverflow.Ellipsis,
                maxLines = if (isAcronym && !text.contains(' ')) 1 else Int.MAX_VALUE,
                constraints = Constraints(maxWidth = maxWidthPx, maxHeight = maxHeightPx),
            )
            if (!measured.hasVisualOverflow &&
                !hasMidWordBreak(measured, text) &&
                !hasOrphanStopWordLine(measured, text)
            ) {
                return FittedBlockTitle(
                    text = text,
                    fontSizeSp = sizeSp,
                    lineHeightSp = lineHeightSp,
                    letterSpacingSp = letterSpacingSp,
                    maxLines = measured.lineCount.coerceAtLeast(1),
                )
            }
        }
    }

    // Final guarantee: compact acronym; if a 4+ letter single token is wider than a tiny split
    // column, try an even 2-line split ("MD\nLM") only when both lines actually fit vertically.
    if (acronym.length >= 4 && !acronym.contains(' ')) {
        val mid = acronym.length / 2
        val balanced = acronym.substring(0, mid) + "\n" + acronym.substring(mid)
        for (sizeSp in floatArrayOf(8.0f, 7.5f, 7.0f)) {
            val lineHeightSp = (sizeSp * 1.12f).coerceAtLeast(sizeSp + 0.8f)
            val probe = textMeasurer.measure(
                text = balanced,
                style = baseStyle.copy(
                    fontSize = sizeSp.sp,
                    lineHeight = lineHeightSp.sp,
                    letterSpacing = (-0.35).sp,
                ),
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
                constraints = Constraints(maxWidth = maxWidthPx, maxHeight = maxHeightPx),
            )
            if (!probe.hasVisualOverflow && !hasMidWordBreak(probe, balanced)) {
                return FittedBlockTitle(
                    text = balanced,
                    fontSizeSp = sizeSp,
                    lineHeightSp = lineHeightSp,
                    letterSpacingSp = -0.35f,
                    maxLines = 2,
                )
            }
        }
    }
    val fallbackSize = 7.0f
    return FittedBlockTitle(
        text = acronym,
        fontSizeSp = fallbackSize,
        lineHeightSp = fallbackSize * 1.12f,
        letterSpacingSp = -0.35f,
        maxLines = 1,
    )
}

@Composable
private fun PhoneWeekOverviewGrid(
    weekDates: List<LocalDate>,
    todayDate: LocalDate,
    selectedDate: LocalDate,
    inspectedLessonId: String?,
    lessonsByDay: Map<LocalDate, List<Lesson>>,
    assignmentsByDay: Map<LocalDate, List<MoodleAssignment>>,
    lessonIdsWithNotes: Set<String>,
    courseIdsWithNotes: Set<String>,
    courseNamesWithNotes: Set<String>,
    nowMs: Long,
    onSelectDay: (LocalDate) -> Unit,
    onLessonClick: (Lesson) -> Unit,
    onAssignmentClick: (MoodleAssignment) -> Unit,
    onAddNote: (Lesson) -> Unit = {},
    onOpenCourse: ((Lesson) -> Unit)? = null,
    bottomContentPadding: Dp = LocalBottomChromePadding.current,
) {
    val colors = LocalPolslColors.current
    val density = LocalDensity.current

    val allWeekLessons = remember(weekDates, lessonsByDay) {
        weekDates.flatMap { lessonsByDay[it].orEmpty() }
    }
    val hasAnyDeadlines = remember(weekDates, assignmentsByDay) {
        weekDates.any { assignmentsByDay[it]?.isNotEmpty() == true }
    }

    val (startHour, endHour) = remember(allWeekLessons) {
        computePhoneWeekHourRange(allWeekLessons)
    }
    val totalHours = (endHour - startHour).coerceAtLeast(1)
    val gridStartMinutes = startHour * 60
    val gridEndMinutes = endHour * 60

    val placedByDay = remember(weekDates, lessonsByDay) {
        weekDates.associateWith { date -> layoutDayLessons(lessonsByDay[date].orEmpty()) }
    }

    val nowDt = DateTimeFormatters.toLocalDateTime(nowMs)
    val nowMinutes = nowDt.hour * 60 + nowDt.minute
    val isTodayVisibleInWeek = todayDate in weekDates
    val isNowInGrid = isTodayVisibleInWeek && nowMinutes in gridStartMinutes..gridEndMinutes
    val nowTimeLabel = DateTimeFormatters.formatTime(nowMs)

    val isCompactWeekendList = remember(weekDates, lessonsByDay, assignmentsByDay) {
        weekDates.map { date ->
            val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
            val hasEvents = lessonsByDay[date]?.isNotEmpty() == true || assignmentsByDay[date]?.isNotEmpty() == true
            isWeekend && !hasEvents
        }
    }
    val textMeasurer = rememberTextMeasurer(cacheSize = 64)

    GlassGroupCard(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
        tint = colors.surfaceGlass,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val availableWidth = (maxWidth - PHONE_WEEK_RULER_WIDTH).coerceAtLeast(120.dp)
            val columnWidths = computePhoneWeekColumnWidths(availableWidth, isCompactWeekendList)

            Column(modifier = Modifier.fillMaxSize()) {
                // Compact 2-line day headers; today is highlighted with accent pill + underline.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceCard),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(modifier = Modifier.width(PHONE_WEEK_RULER_WIDTH))
                    weekDates.forEachIndexed { idx, date ->
                        val colWidth = columnWidths[idx]
                        val isCompactWeekend = isCompactWeekendList[idx]
                        val isToday = date == todayDate
                        val isSelected = date == selectedDate
                        val dayLabel = when {
                            isCompactWeekend && date.dayOfWeek == DayOfWeek.SATURDAY -> "S"
                            isCompactWeekend && date.dayOfWeek == DayOfWeek.SUNDAY -> "N"
                            else -> phoneWeekDayShortLabel(date.dayOfWeek)
                        }
                        Box(
                            modifier = Modifier
                                .width(colWidth)
                                .height(PHONE_WEEK_HEADER_HEIGHT)
                                .interactiveClick { onSelectDay(date) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isToday) colors.accent else colors.textTertiary,
                                        fontSize = 9.5.sp,
                                        lineHeight = 11.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Spacer(modifier = Modifier.height(1.dp))
                                Box(
                                    modifier = Modifier
                                        .size(if (isCompactWeekend) 17.dp else 20.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isToday -> colors.accent
                                                isSelected -> colors.glassSubtleTint
                                                else -> Color.Transparent
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (isToday) colors.onAccent else colors.textPrimary,
                                            fontSize = if (isCompactWeekend) 9.5.sp else 11.sp,
                                            lineHeight = 11.sp,
                                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontFeatureSettings = "tnum",
                                            lineHeightStyle = LineHeightStyle(
                                                alignment = LineHeightStyle.Alignment.Center,
                                                trim = LineHeightStyle.Trim.Both,
                                            ),
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.offset(y = (-0.5).dp),
                                    )
                                }
                            }
                            if (isToday) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(colors.accent),
                                )
                            }
                        }
                    }
                }

                HairlineDivider()

                // Compact Moodle deadlines strip (only when deadlines exist in this week)
                if (hasAnyDeadlines) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.moodleTint.copy(alpha = if (colors.isLight) 0.08f else 0.14f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(PHONE_WEEK_RULER_WIDTH)
                                .padding(vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "M",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.accentCoral,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                ),
                            )
                        }
                        weekDates.forEachIndexed { idx, date ->
                            val colWidth = columnWidths[idx]
                            val dayAssigns = assignmentsByDay[date].orEmpty().sortedBy { it.dueEpochMs }
                            Column(
                                modifier = Modifier
                                    .width(colWidth)
                                    .padding(horizontal = 1.5.dp, vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                dayAssigns.take(1).forEach { assignment ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(colors.accentCoral.copy(alpha = if (colors.isLight) 0.18f else 0.34f))
                                            .interactiveClick { onAssignmentClick(assignment) }
                                            .padding(horizontal = 3.dp, vertical = 1.5.dp),
                                    ) {
                                        Text(
                                            text = assignment.name,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = colors.textPrimary,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HairlineDivider()
                }

                // Fitted full-week time grid measured against the exact remaining viewport height
                // (scrolls vertically only when below minimum hour height).
                // bottomContentPadding already includes a 22dp scroll breathing gap above the pill;
                // trim 16dp so the last hour label clears the floating pill cleanly with no wasted gap.
                val weekBottomPadding = (bottomContentPadding - 16.dp).coerceAtLeast(0.dp)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = weekBottomPadding),
                ) {
                    val gridAreaHeight = (maxHeight - PHONE_WEEK_GRID_V_PADDING * 2).coerceAtLeast(0.dp)
                    val hourSizing = computePhoneWeekHourHeight(gridAreaHeight, totalHours)
                    val hourHeight = hourSizing.hourHeight
                    val totalGridHeight = hourHeight * totalHours
                    val totalCanvasHeight = totalGridHeight + PHONE_WEEK_GRID_V_PADDING * 2
                    val nowY = PHONE_WEEK_GRID_V_PADDING + hourHeight * ((nowMinutes - gridStartMinutes) / 60f)

                    val scrollVertical = rememberScrollState()
                    LaunchedEffect(hourSizing.needsVerticalScroll, startHour) {
                        if (!hourSizing.needsVerticalScroll) {
                            scrollVertical.scrollTo(0)
                        }
                    }

                    val gridScrollModifier = if (hourSizing.needsVerticalScroll) {
                        Modifier.verticalScroll(scrollVertical)
                    } else {
                        Modifier
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(gridScrollModifier),
                    ) {
                        // Compact left hour ruler with vertically centered labels for startHour..endHour
                        Box(
                            modifier = Modifier
                                .width(PHONE_WEEK_RULER_WIDTH)
                                .height(totalCanvasHeight),
                        ) {
                            for (h in startHour..endHour) {
                                val lineY = PHONE_WEEK_GRID_V_PADDING + hourHeight * (h - startHour)
                                // Hide hour labels that would collide with or graze the current-time pill.
                                val collidesWithNow = isNowInGrid && abs((lineY - nowY).value) < 12f
                                if (!collidesWithNow) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(y = lineY - 6.dp)
                                            .height(12.dp)
                                            .padding(end = 4.dp),
                                        contentAlignment = Alignment.CenterEnd,
                                    ) {
                                        Text(
                                            text = "${h.toString().padStart(2, '0')}:00",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = colors.textTertiary,
                                                fontSize = 8.5.sp,
                                                lineHeight = 10.sp,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                            if (isNowInGrid) {
                                val pillBoxY = (nowY - 7.dp).coerceIn(0.dp, (totalCanvasHeight - 14.dp).coerceAtLeast(0.dp))
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(y = pillBoxY)
                                        .height(14.dp)
                                        .padding(end = 2.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(colors.accentRose)
                                            .padding(horizontal = 2.5.dp, vertical = 1.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = nowTimeLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color.White,
                                                fontSize = 8.sp,
                                                lineHeight = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }

                        // All 7 day columns side by side (no horizontal scroll)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(totalCanvasHeight),
                        ) {
                            val showHalfLines = hourHeight >= 28.dp
                            weekDates.forEachIndexed { colIdx, date ->
                                val colWidth = columnWidths[colIdx]
                                val isToday = date == todayDate
                                val placed = placedByDay[date].orEmpty()
                                val focusLessonId = if (isToday) {
                                    placed.filter { it.lesson.endEpochMs > nowMs }.minByOrNull { it.lesson.startEpochMs }?.lesson?.id
                                } else null

                                Box(
                                    modifier = Modifier
                                        .width(colWidth)
                                        .height(totalCanvasHeight)
                                        .then(
                                            if (isToday) {
                                                Modifier.background(colors.accent.copy(alpha = if (colors.isLight) 0.035f else 0.055f))
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val w = size.width
                                        val topPadPx = PHONE_WEEK_GRID_V_PADDING.toPx()
                                        val hourPx = hourHeight.toPx()
                                        val hourStrokePx = 0.65.dp.toPx()
                                        val halfStrokePx = 0.45.dp.toPx()
                                        if (colIdx > 0) {
                                            drawLine(
                                                color = colors.divider,
                                                start = Offset(0f, 0f),
                                                end = Offset(0f, size.height),
                                                strokeWidth = 0.65.dp.toPx(),
                                            )
                                        }
                                        for (i in 0..totalHours) {
                                            val yHour = topPadPx + i * hourPx
                                            drawLine(
                                                color = colors.gridLine,
                                                start = Offset(0f, yHour),
                                                end = Offset(w, yHour),
                                                strokeWidth = hourStrokePx,
                                            )
                                            if (showHalfLines && i < totalHours) {
                                                val yHalf = yHour + hourPx * 0.5f
                                                drawLine(
                                                    color = colors.gridQuarterLine,
                                                    start = Offset(0f, yHalf),
                                                    end = Offset(w, yHalf),
                                                    strokeWidth = halfStrokePx,
                                                )
                                            }
                                        }
                                    }

                                    placed.forEach { item ->
                                        val clippedStart = item.startMinutes.coerceIn(gridStartMinutes, (gridEndMinutes - 15).coerceAtLeast(gridStartMinutes))
                                        val clippedEnd = item.endMinutes.coerceIn(minOf(clippedStart + 15, gridEndMinutes), gridEndMinutes)
                                        val topDp = PHONE_WEEK_GRID_V_PADDING + hourHeight * ((clippedStart - gridStartMinutes) / 60f)
                                        val rawHeight = hourHeight * ((clippedEnd - clippedStart) / 60f)
                                        val maxBlockHeight = (totalCanvasHeight - topDp - 1.dp).coerceAtLeast(14.dp)
                                        val blockHeight = (rawHeight - 1.5.dp).coerceAtLeast(18.dp).coerceAtMost(maxBlockHeight)
                                        val xFraction = item.colIndex.toFloat() / item.totalCols.toFloat()
                                        val wFraction = 1f / item.totalCols.toFloat()
                                        val pad = if (item.totalCols > 1) 1.dp else 1.5.dp
                                        val leftOffset = colWidth * xFraction + pad
                                        val blockWidth = (colWidth * wFraction - pad * 2).coerceAtLeast(14.dp)
                                        val isLive = item.lesson.startEpochMs <= nowMs && item.lesson.endEpochMs > nowMs
                                        val liveProgress = if (isLive) {
                                            ((nowMs - item.lesson.startEpochMs).toFloat() /
                                                (item.lesson.endEpochMs - item.lesson.startEpochMs).coerceAtLeast(1L))
                                                .coerceIn(0f, 1f)
                                        } else {
                                            null
                                        }

                                        PhoneWeekLessonBlock(
                                            lesson = item.lesson,
                                            blockWidth = blockWidth,
                                            blockHeight = blockHeight,
                                            textMeasurer = textMeasurer,
                                            isSelected = item.lesson.id == inspectedLessonId,
                                            isPast = item.lesson.endEpochMs <= nowMs,
                                            isLive = isLive,
                                            isFocus = item.lesson.id == focusLessonId,
                                            hasNote = lessonHasNote(
                                                lesson = item.lesson,
                                                lessonIdsWithNotes = lessonIdsWithNotes,
                                                courseIdsWithNotes = courseIdsWithNotes,
                                                courseNamesWithNotes = courseNamesWithNotes,
                                            ),
                                            liveProgress = liveProgress,
                                            onClick = { onLessonClick(item.lesson) },
                                            onAddNote = onAddNote,
                                            onOpenCourse = onOpenCourse,
                                            modifier = Modifier
                                                .offset(x = leftOffset, y = topDp + 0.75.dp)
                                                .width(blockWidth)
                                                .height(blockHeight),
                                        )
                                    }

                                    if (isNowInGrid) {
                                        Box(
                                            modifier = Modifier
                                                .offset(y = nowY - 3.5.dp)
                                                .fillMaxWidth()
                                                .height(7.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(if (isToday) 1.6.dp else 0.9.dp)
                                                    .background(
                                                        if (isToday) colors.accentRose else colors.accentRose.copy(alpha = 0.25f),
                                                    ),
                                            )
                                            if (isToday) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.5.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.accentRose),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun phoneWeekDayShortLabel(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "pon."
    DayOfWeek.TUESDAY -> "wt."
    DayOfWeek.WEDNESDAY -> "śr."
    DayOfWeek.THURSDAY -> "czw."
    DayOfWeek.FRIDAY -> "pt."
    DayOfWeek.SATURDAY -> "sob."
    DayOfWeek.SUNDAY -> "nd."
}

@Composable
private fun PhoneWeekLessonBlock(
    lesson: Lesson,
    blockWidth: Dp,
    blockHeight: Dp,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    isSelected: Boolean,
    isPast: Boolean,
    isLive: Boolean,
    hasNote: Boolean,
    liveProgress: Float?,
    onClick: () -> Unit,
    onAddNote: (Lesson) -> Unit,
    onOpenCourse: ((Lesson) -> Unit)?,
    modifier: Modifier = Modifier,
    isFocus: Boolean = false,
) {
    val clipboard = LocalClipboardManager.current
    val actions = remember(lesson.id, onOpenCourse != null) {
        lessonLongPressActions(lesson, onAddNote, onOpenCourse) { clipboard.setText(AnnotatedString(it)) }
    }
    // Tap opens the lesson sheet; long-press opens the action menu (same as the Day timeline).
    // The long-press is cancelled by the pager's horizontal drag, so swiping between weeks still works.
    LongPressMenuBox(
        actions = actions,
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier,
    ) {
        PhoneWeekLessonBlockBody(
            lesson = lesson,
            blockWidth = blockWidth,
            blockHeight = blockHeight,
            textMeasurer = textMeasurer,
            isSelected = isSelected,
            isPast = isPast,
            isLive = isLive,
            hasNote = hasNote,
            liveProgress = liveProgress,
            isFocus = isFocus,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun PhoneWeekLessonBlockBody(
    lesson: Lesson,
    blockWidth: Dp,
    blockHeight: Dp,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    isSelected: Boolean,
    isPast: Boolean,
    isLive: Boolean,
    hasNote: Boolean,
    liveProgress: Float?,
    modifier: Modifier = Modifier,
    isFocus: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val density = LocalDensity.current
    val style = lessonStyleFor(lesson.classType, colors.isLight)
    val shape = RoundedCornerShape(6.dp)
    val isNarrow = blockWidth < 40.dp
    val barWidth = if (isNarrow) 2.dp else 2.5.dp
    val hPad = if (isNarrow) 1.5.dp else 3.dp
    val vPad = if (blockHeight < 34.dp) 1.5.dp else 2.5.dp

    val focus = isFocus || isLive
    val fill = when {
        focus -> colors.accent.copy(alpha = if (colors.isLight) 0.18f else 0.28f)
        isSelected -> style.color.copy(alpha = if (colors.isLight) 0.22f else 0.30f)
        isPast -> style.color.copy(alpha = if (colors.isLight) 0.08f else 0.11f)
        else -> style.color.copy(alpha = if (colors.isLight) 0.15f else 0.22f)
    }
    val barColor = when {
        focus -> colors.accent
        isPast -> style.color.copy(alpha = 0.50f)
        else -> style.color
    }
    val titleColor = if (isPast && !focus) colors.textSecondary else colors.textPrimary
    val roomColor = if (isPast && !focus) colors.textTertiary else colors.textSecondary

    val roomLabel = remember(lesson.room, lesson.building) {
        compactWeekRoom(lesson.room, lesson.building)
    }
    val typeShort = remember(lesson.classType) {
        lesson.classType?.takeIf { it.isNotBlank() }?.let { pl.polslhub.ui.components.typeTagLabel(it) }
    }
    val showFooter = roomLabel != null && blockHeight >= 34.dp && blockWidth >= 24.dp
    val footerReserve = if (showFooter) 11.dp else 0.dp
    val innerWidthDp = (blockWidth - barWidth - hPad * 2).coerceAtLeast(10.dp)
    val innerHeightDp = (blockHeight - vPad * 2 - footerReserve).coerceAtLeast(10.dp)

    val labelSmallStyle = MaterialTheme.typography.labelSmall
    val measureTitleStyle = remember(labelSmallStyle.fontFamily) {
        labelSmallStyle.copy(
            color = Color.Unspecified,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.1).sp,
        )
    }
    val fitted = remember(lesson.courseName, innerWidthDp, innerHeightDp, density, measureTitleStyle, textMeasurer) {
        val wPx = (with(density) { innerWidthDp.roundToPx() } - 2).coerceAtLeast(1)
        val hPx = with(density) { innerHeightDp.roundToPx() }
        selectWeekBlockTitle(
            courseName = lesson.courseName,
            textMeasurer = textMeasurer,
            baseStyle = measureTitleStyle,
            maxWidthPx = wPx,
            maxHeightPx = hPx,
        )
    }

    val footerMeasureStyle = remember(labelSmallStyle.fontFamily) {
        labelSmallStyle.copy(
            color = Color.Unspecified,
            fontSize = 7.5.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
        )
    }
    val footerText = remember(roomLabel, typeShort, blockWidth, innerWidthDp, density, footerMeasureStyle, textMeasurer) {
        if (roomLabel == null) return@remember null
        val wPx = with(density) { innerWidthDp.roundToPx() }
        fun fits(candidate: String): Boolean {
            val probe = textMeasurer.measure(text = candidate, style = footerMeasureStyle, maxLines = 1)
            return !probe.didOverflowWidth && probe.size.width <= wPx
        }
        if (typeShort != null && blockWidth >= 46.dp) {
            val combined = "$typeShort · $roomLabel"
            if (fits(combined)) return@remember combined
        }
        if (fits(roomLabel)) return@remember roomLabel
        // Try first room token when narrow (e.g. "4001 OLIMP" -> "4001", "0040 - s.lab. 035" -> "0040")
        val shortToken = roomLabel.split(' ', ',', '-').firstOrNull { it.isNotBlank() }?.trim()
        if (shortToken != null && shortToken != roomLabel && fits(shortToken)) shortToken else roomLabel
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .then(
                if (isSelected) Modifier.border(1.dp, style.color, shape)
                else if (focus) Modifier.border(1.dp, colors.accent.copy(alpha = 0.55f), shape)
                else Modifier,
            ),
    ) {
        if (liveProgress != null) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val progressY = (size.height * liveProgress).coerceIn(0f, size.height)
                drawLine(
                    color = colors.accent,
                    start = Offset(0f, progressY),
                    end = Offset(size.width, progressY),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .fillMaxHeight()
                    .background(barColor),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = hPad, vertical = vPad),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = fitted.text,
                    style = measureTitleStyle.copy(
                        color = titleColor,
                        fontSize = fitted.fontSizeSp.sp,
                        lineHeight = fitted.lineHeightSp.sp,
                        letterSpacing = fitted.letterSpacingSp.sp,
                    ),
                    maxLines = fitted.maxLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showFooter && footerText != null) {
                    Text(
                        text = footerText,
                        style = footerMeasureStyle.copy(color = roomColor),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (hasNote) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.5.dp, end = 2.5.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
            )
        }
    }
}

@Composable
internal fun DayMoodleBanner(
    assignments: List<MoodleAssignment>,
    nowMs: Long,
    onAssignmentClick: (MoodleAssignment) -> Unit,
) {
    val colors = LocalPolslColors.current
    GlassGroupCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        tint = colors.moodleTint,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = "TERMINY MOODLE",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.accentCoral,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            assignments.forEachIndexed { idx, assignment ->
                if (idx > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
                val countdown = DateTimeFormatters.countdown(assignment.dueEpochMs, nowMs)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .interactiveClick { onAssignmentClick(assignment) }
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${DateTimeFormatters.formatTime(assignment.dueEpochMs)} · ${assignment.name}",
                            style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        assignment.courseName?.takeIf { it.isNotBlank() }?.let { course ->
                            Text(
                                text = course,
                                style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    GlassBadge(
                        text = countdown.compactLabel,
                        icon = Icons.AutoMirrored.Outlined.EventNote,
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonInspectorPanel(
    lesson: Lesson,
    linkedNote: StudentNote?,
    onSaveNote: ((
        id: String?,
        title: String,
        body: String,
        lessonId: String?,
        courseId: String?,
        courseName: String?,
        pinned: Boolean,
    ) -> Unit)?,
    onClose: () -> Unit,
    onCheckLecturerPlan: ((String) -> Unit)?,
    onCheckRoomPlan: ((roomNumber: String, buildingName: String?) -> Unit)?,
    onOpenCourses: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    val style = lessonStyleFor(lesson.classType, colors.isLight)
    val date = DateTimeFormatters.toLocalDate(lesson.startEpochMs)
    val dateLabel = DateTimeFormatters.formatFullDate(date)
    val timeLabel = "${DateTimeFormatters.formatTimeRange(lesson.startEpochMs, lesson.endEpochMs)} (${DateTimeFormatters.formatDuration(lesson.startEpochMs, lesson.endEpochMs)})"
    val panelShape = RoundedCornerShape(18.dp)
    val lecturersText = lesson.lecturers?.takeIf { it.isNotBlank() }
    val lecturerList = remember(lecturersText) {
        lecturersText?.let { PolslHubViewModel.splitLecturers(it) }.orEmpty()
    }
    val roomNumber = lesson.room?.trim()?.takeIf { it.isNotEmpty() }
    val showPlanSection = (lecturerList.isNotEmpty() && onCheckLecturerPlan != null) ||
        (roomNumber != null && onCheckRoomPlan != null)

    val blurActive = rememberOverlayBlur()
    Column(
        modifier = modifier
            .then(
                if (blurActive) {
                    Modifier
                } else {
                    Modifier.shadow(elevation = 18.dp, shape = panelShape, clip = false)
                },
            )
            .overlayCard(panelShape)
            .border(1.dp, colors.strongBevelBrush, panelShape)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    lesson.classType?.takeIf { it.isNotBlank() }?.let { type ->
                        GlassBadge(
                            text = type,
                            backgroundColor = style.color.copy(alpha = if (colors.isLight) 0.14f else 0.28f),
                            textColor = if (colors.isLight) style.color else colors.textPrimary,
                        )
                    }
                    lesson.groupNo?.let { grp ->
                        GlassBadge(text = "Gr. $grp")
                    }
                }
                GlassIconButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = "Zamknij panel",
                    onClick = {
                        focusManager.clearFocus(force = true)
                        onClose()
                    },
                    size = 28.dp,
                    tint = colors.glassSubtleTint,
                    hazeState = null,
                    modifier = Modifier.focusProperties { canFocus = false },
                )
            }

            Column {
                Text(
                    text = lesson.courseName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                )
            }

            HairlineDivider()

            InspectorRow(icon = Icons.Outlined.Schedule, label = "Czas", value = timeLabel)

            val location = listOfNotNull(
                lesson.room?.takeIf { it.isNotBlank() }?.let { "Sala $it" },
                lesson.building?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (location.isNotEmpty()) {
                InspectorRow(icon = Icons.Outlined.MeetingRoom, label = "Miejsce", value = location)
            }

            if (lecturersText != null) {
                InspectorRow(icon = Icons.Outlined.Person, label = "Prowadzący", value = lecturersText)
            }

            lesson.courseId?.takeIf { it.isNotBlank() }?.let { cid ->
                InspectorRow(icon = Icons.Outlined.School, label = "Kod przedmiotu", value = cid)
            }

            if (onSaveNote != null) {
                InlineLessonNoteCard(
                    lesson = lesson,
                    linkedNote = linkedNote,
                    onSaveNote = onSaveNote,
                )
            }

            if (showPlanSection) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Sprawdź plan",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                    )
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (onCheckLecturerPlan != null) {
                            lecturerList.forEach { lecturer ->
                                val label = PolslHubViewModel.lecturerPlainName(lecturer).ifBlank { lecturer }
                                GlassPill(
                                    modifier = Modifier.focusProperties { canFocus = false },
                                    onClick = {
                                        focusManager.clearFocus(force = true)
                                        onCheckLecturerPlan(lecturer)
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 200.dp),
                                    )
                                }
                            }
                        }
                        if (roomNumber != null && onCheckRoomPlan != null) {
                            GlassPill(
                                modifier = Modifier.focusProperties { canFocus = false },
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    onCheckRoomPlan(roomNumber, lesson.building)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MeetingRoom,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Sala $roomNumber",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 160.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (onOpenCourses != null) {
            HairlineDivider()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                GlassActionButton(
                    text = "Otwórz kursy Moodle",
                    icon = Icons.Outlined.School,
                    compact = true,
                    onClick = {
                        focusManager.clearFocus(force = true)
                        onOpenCourses()
                    },
                    accent = if (colors.isLight) colors.accentCoral else colors.accentCoral.copy(alpha = 0.42f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusProperties { canFocus = false },
                )
            }
        }
    }
}

internal fun lessonHasNote(
    lesson: Lesson,
    lessonIdsWithNotes: Set<String>,
    courseIdsWithNotes: Set<String>,
    courseNamesWithNotes: Set<String>,
): Boolean =
    lesson.id in lessonIdsWithNotes ||
        (!lesson.courseId.isNullOrBlank() && lesson.courseId in courseIdsWithNotes) ||
        lesson.courseName.trim().lowercase() in courseNamesWithNotes

internal fun findLinkedNoteForLesson(
    lesson: Lesson,
    notes: List<StudentNote>,
): StudentNote? =
    notes.firstOrNull { it.lessonId == lesson.id }
        ?: lesson.courseId?.takeIf { it.isNotBlank() }?.let { cid ->
            notes.firstOrNull { it.courseId == cid }
        }
        ?: notes.firstOrNull { it.courseName?.trim()?.equals(lesson.courseName.trim(), ignoreCase = true) == true }

@Composable
private fun InspectorRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.padding(top = 2.dp).size(17.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}

internal fun minuteOfDay(epochMs: Long): Int {
    val dt = DateTimeFormatters.toLocalDateTime(epochMs)
    return dt.hour * 60 + dt.minute
}

internal fun layoutDayLessons(lessons: List<Lesson>): List<PlacedLesson> {
    if (lessons.isEmpty()) return emptyList()
    val sorted = lessons.sortedWith(compareBy<Lesson> { it.startEpochMs }.thenBy { it.endEpochMs })
    val clusters = mutableListOf<MutableList<Lesson>>()
    var currentCluster = mutableListOf<Lesson>()
    var clusterMaxEnd = Long.MIN_VALUE

    for (lesson in sorted) {
        if (currentCluster.isEmpty() || lesson.startEpochMs < clusterMaxEnd) {
            currentCluster.add(lesson)
            clusterMaxEnd = maxOf(clusterMaxEnd, lesson.endEpochMs)
        } else {
            clusters.add(currentCluster)
            currentCluster = mutableListOf(lesson)
            clusterMaxEnd = lesson.endEpochMs
        }
    }
    if (currentCluster.isNotEmpty()) {
        clusters.add(currentCluster)
    }

    val placed = mutableListOf<PlacedLesson>()
    for (cluster in clusters) {
        val colEnds = mutableListOf<Long>()
        val assignedCols = mutableListOf<Pair<Lesson, Int>>()
        for (lesson in cluster) {
            val freeCol = colEnds.indexOfFirst { it <= lesson.startEpochMs }
            val col = if (freeCol >= 0) {
                colEnds[freeCol] = lesson.endEpochMs
                freeCol
            } else {
                colEnds.add(lesson.endEpochMs)
                colEnds.lastIndex
            }
            assignedCols.add(lesson to col)
        }
        val totalCols = colEnds.size.coerceAtLeast(1)
        for ((lesson, col) in assignedCols) {
            val sMin = minuteOfDay(lesson.startEpochMs)
            val eMin = minuteOfDay(lesson.endEpochMs).let { if (it <= sMin) sMin + 45 else it }
            placed.add(
                PlacedLesson(
                    lesson = lesson,
                    startMinutes = sMin,
                    endMinutes = eMin,
                    colIndex = col,
                    totalCols = totalCols,
                ),
            )
        }
    }
    return placed
}
