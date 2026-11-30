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
import pl.polslhub.ui.components.AnimatedPeriodText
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
import androidx.compose.foundation.Canvas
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
import pl.polslhub.ui.components.LongPressMenuBox
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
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
import pl.polslhub.ui.components.GlassEmptyState
import pl.polslhub.ui.components.GlassGroupCard
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.InlineLessonNoteCard
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.components.lessonStyleFor
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.ui.util.rememberMinuteTickerMs
import kotlin.math.roundToInt

private val HOUR_RULER_WIDTH = 52.dp
private val HOUR_HEIGHT = 76.dp
private val MIN_PHONE_DAY_COL_WIDTH = 148.dp
private val PHONE_WEEK_RULER_WIDTH = 38.dp
private val PHONE_WEEK_HOUR_HEIGHT = 54.dp

private data class PlacedLesson(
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
    var lastInspectedLesson by remember { mutableStateOf<Lesson?>(null) }
    if (state.inspectedLesson != null) {
        lastInspectedLesson = state.inspectedLesson
    }
    val nowMs by rememberMinuteTickerMs()
    val monday = DateTimeFormatters.weekMonday(state.selectedDate)

    // Phone pager lives here so that everything above it (toolbar label, "Dziś" chip, week strip)
    // can follow the pager directly instead of waiting for the ViewModel round trip.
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
    // targetPage: follows the finger (flips once the drag passes the snap threshold) and the
    // destination of programmatic animations; it is a derived state so it only changes per page.
    val shownDate: LocalDate = if (!isWide) {
        val page = pagerState.targetPage - PAGER_HALF
        if (pagerIsWeek) originMonday.plus(page * 7, DateTimeUnit.DAY) else originDate.plus(page, DateTimeUnit.DAY)
    } else state.selectedDate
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
    val periodOrder = EPOCH_DATE.daysUntil(if (state.scheduleMode == ScheduleViewMode.DAY) shownDate else shownMonday).toLong()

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
                start = if (isWide) 18.dp else 12.dp,
                end = if (isWide) 18.dp else 12.dp,
                // Phone: the 38dp toolbar row is centered on the 34dp floating cluster (top 12dp) -> 10dp.
                top = if (isWide) 12.dp else 10.dp,
                bottom = contentBottomPadding.calculateBottomPadding(),
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isWide) {
        ScheduleCompactToolbar(
            plans = state.plans,
            activePlan = state.activePlan,
            periodLabel = periodLabel,
            scheduleMode = state.scheduleMode,
            showTodayButton = showTodayButton,
            isWide = isWide,
            isSyncing = state.isSyncing,
            onSelectPlan = onSelectPlan,
            onOpenAddPlan = onOpenAddPlan,
            onOpenManagePlans = onOpenManagePlans,
            onPrevPeriod = { shiftPeriod(-1) },
            onNextPeriod = { shiftPeriod(1) },
            onJumpToday = onJumpToday,
            onSelectMode = onSelectMode,
            onRefresh = onRefresh,
            periodOrder = periodOrder,
            selectedDate = shownDate,
            todayDate = state.todayDate,
            datesWithEvents = lessonsByDay.keys,
            onPickDate = onSelectDate,
            showPeriodNav = state.scheduleMode != ScheduleViewMode.DAY,
        )
        } else {
            val headerCount = if (state.scheduleMode == ScheduleViewMode.DAY) {
                lessonsByDay[shownDate].orEmpty().size
            } else {
                weekDates.sumOf { lessonsByDay[it].orEmpty().size }
            }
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
                periodLabel = periodLabel,
                periodOrder = periodOrder,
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
            NowNextStatusStrip(
                lesson = todayLiveOrUpcoming,
                nowMs = nowMs,
                onClick = { onInspectLesson(todayLiveOrUpcoming) },
            )
        }

        if (!isPreviewing && !state.isUsosLoggedIn && state.activePlanLessons.isEmpty() && state.activePlan?.id == "me") {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                GlassEmptyState(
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
                } else
                DayWeekSelectorStrip(
                    selectedDate = shownDate,
                    periodOrder = periodOrder,
                    pillPos = if (isWide) null else ({ mon: LocalDate ->
                        (pagerState.currentPage + pagerState.currentPageOffsetFraction - PAGER_HALF) -
                            originDate.daysUntil(mon)
                    }),
                    todayDate = state.todayDate,
                    lessonsByDay = lessonsByDay,
                    assignmentsByDay = assignmentsByDay,
                    onSelectDate = onSelectDate,
                    periodLabel = periodLabel,
                    showTodayButton = showTodayButton,
                    onShiftWeek = { dir -> onShiftDays(dir * 7) },
                    onJumpToday = onJumpToday,
                    datesWithEvents = lessonsByDay.keys,
                )
            }

            val showOverlayInspector = useDockedInspector && state.inspectedLesson != null
            val latestShift by rememberUpdatedState<(Int) -> Unit> { shiftPeriod(it) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(if (isWide) Modifier.horizontalSwipeScroll { dir -> latestShift(dir) } else Modifier),
            ) {
                val periodKey = SchedulePeriod(
                    mode = state.scheduleMode,
                    anchor = if (state.scheduleMode == ScheduleViewMode.WEEK) monday else state.selectedDate,
                )
                if (!isWide) {
                    val isWeekMode = state.scheduleMode == ScheduleViewMode.WEEK
                    val pageOrigin = if (isWeekMode) originMonday else originDate
                    val targetPage = PAGER_HALF + if (isWeekMode) {
                        originMonday.daysUntil(monday) / 7
                    } else {
                        originDate.daysUntil(state.selectedDate)
                    }
                    fun dateOfPage(page: Int): LocalDate =
                        pageOrigin.plus((page - PAGER_HALF) * if (isWeekMode) 7 else 1, DateTimeUnit.DAY)
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        pageSpacing = 12.dp,
                        beyondViewportPageCount = 1,
                        key = { it },
                    ) { page ->
                        val pageDate = dateOfPage(page)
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
                            )
                        }
                    }
                    PagerDateSync(pagerState, targetPage) { page ->
                        onShiftDays((page - targetPage) * if (isWeekMode) 7 else 1)
                    }
                } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = periodKey,
                        transitionSpec = {
                            if (initialState.mode != targetState.mode) {
                                fadeIn(tween(200)).togetherWith(fadeOut(tween(120)))
                            } else {
                                val forward = targetState.anchor > initialState.anchor
                                val enter = slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) {
                                    if (forward) it / 5 else -it / 5
                                } + fadeIn(tween(220))
                                val exit = slideOutHorizontally(tween(200)) {
                                    if (forward) -it / 5 else it / 5
                                } + fadeOut(tween(150))
                                enter.togetherWith(exit)
                            }
                        },
                        label = "schedulePeriod",
                        modifier = Modifier.fillMaxSize(),
                    ) { period ->
                        if (period.mode == ScheduleViewMode.WEEK) {
                            val periodWeek = remember(period.anchor) {
                                (0..6).map { period.anchor.plus(it, DateTimeUnit.DAY) }
                            }
                            if (isWide) {
                                val periodVisibleDates = remember(periodWeek, lessonsByDay, assignmentsByDay, state.selectedDate) {
                                    visibleDatesOfWeek(periodWeek, lessonsByDay, assignmentsByDay, state.selectedDate)
                                }
                                WeekProportionalTimetable(
                                    weekDates = periodVisibleDates,
                                    todayDate = state.todayDate,
                                    selectedDate = state.selectedDate,
                                    inspectedLessonId = state.inspectedLesson?.id,
                                    lessonsByDay = lessonsByDay,
                                    assignmentsByDay = assignmentsByDay,
                                    lessonIdsWithNotes = lessonIdsWithNotes,
                                    courseIdsWithNotes = courseIdsWithNotes,
                                    courseNamesWithNotes = courseNamesWithNotes,
                                    isWide = true,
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
                                PhoneWeekOverviewGrid(
                                    weekDates = periodWeek,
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
                                )
                            }
                        } else {
                            val day = period.anchor
                            DayDiaryView(
                                selectedDate = day,
                                todayDate = state.todayDate,
                                inspectedLessonId = state.inspectedLesson?.id,
                                lessonIdsWithNotes = lessonIdsWithNotes,
                                courseIdsWithNotes = courseIdsWithNotes,
                                courseNamesWithNotes = courseNamesWithNotes,
                                dayLessons = lessonsByDay[day].orEmpty().sortedBy { it.startEpochMs },
                                dayAssignments = assignmentsByDay[day].orEmpty().sortedBy { it.dueEpochMs },
                                nowMs = nowMs,
                                onLessonClick = { lesson -> onInspectLesson(lesson) },
                                onAssignmentClick = onInspectAssignment,
                            )
                        }
                    }
                }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = showOverlayInspector,
                    enter = fadeIn(animationSpec = tween(180)),
                    exit = fadeOut(animationSpec = tween(140)),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val scrimSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = if (colors.isLight) 0.12f else 0.30f))
                            .focusProperties { canFocus = false }
                            .clickable(
                                interactionSource = scrimSource,
                                indication = null,
                            ) {
                                focusManager.clearFocus(force = true)
                                onInspectLesson(null)
                            },
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showOverlayInspector,
                    enter = slideInHorizontally(animationSpec = tween(180)) { it } + fadeIn(animationSpec = tween(180)),
                    exit = slideOutHorizontally(animationSpec = tween(140)) { it } + fadeOut(animationSpec = tween(140)),
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) {
                    lastInspectedLesson?.let { inspected ->
                        val linkedNote = findLinkedNoteForLesson(inspected, state.notes)
                        LessonInspectorPanel(
                            lesson = inspected,
                            linkedNote = linkedNote,
                            onSaveNote = onSaveNote,
                            onClose = {
                                focusManager.clearFocus(force = true)
                                onInspectLesson(null)
                            },
                            onCheckLecturerPlan = onCheckLecturerPlan,
                            onCheckRoomPlan = onCheckRoomPlan,
                            onOpenCourses = onOpenCourses,
                            modifier = Modifier.width(340.dp).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

private data class SchedulePeriod(val mode: ScheduleViewMode, val anchor: LocalDate)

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
private val EPOCH_DATE = LocalDate(1970, 1, 1)

/**
 * Desktop touchpad / Shift+wheel horizontal scrolling -> one prev/next step per gesture.
 * Accumulates horizontal delta, fires once past the threshold, then stays locked until no
 * horizontal scroll events arrived for [GESTURE_END_MS] (so touchpad inertia doesn't repeat).
 * Vertical scrolling (|dy| >= |dx|) is left untouched.
 */
private fun Modifier.horizontalSwipeScroll(onStep: (direction: Int) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        var accum = 0f
        var locked = false
        var lastMs = 0L
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type != PointerEventType.Scroll) continue
            val change = event.changes.firstOrNull() ?: continue
            val d = change.scrollDelta
            if (abs(d.x) <= abs(d.y)) continue
            val now = change.uptimeMillis
            if (now - lastMs > GESTURE_END_MS) {
                accum = 0f
                locked = false
            }
            lastMs = now
            change.consume()
            if (locked) continue
            accum += d.x
            if (abs(accum) >= SWIPE_THRESHOLD) {
                onStep(if (accum > 0f) 1 else -1)
                locked = true
                accum = 0f
            }
        }
    }
}

private const val GESTURE_END_MS = 180L
private const val SWIPE_THRESHOLD = 1.0f

/** Keeps a phone pager and the selected date in sync in both directions. */
@Composable
private fun PagerDateSync(pagerState: PagerState, targetPage: Int, onSettled: (Int) -> Unit) {
    val latestTarget by rememberUpdatedState(targetPage)
    val latestSettled by rememberUpdatedState(onSettled)
    val dragged by pagerState.interactionSource.collectIsDraggedAsState()
    // Selected date changed from outside (strip, calendar, Today, arrows) -> animate the pager.
    // Never fight a finger that is already dragging again (VM echo of the previous swipe).
    LaunchedEffect(targetPage) {
        if (pagerState.currentPage != targetPage && !dragged) pagerState.animateScrollToPage(targetPage)
    }
    // User swiped and the pager settled on another page -> report to the selected date.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != latestTarget) latestSettled(page)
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

@Composable
private fun ScheduleCompactToolbar(
    plans: List<Plan>,
    activePlan: Plan?,
    periodLabel: String,
    scheduleMode: ScheduleViewMode,
    showTodayButton: Boolean,
    isWide: Boolean,
    isSyncing: Boolean,
    onSelectPlan: (String) -> Unit,
    onOpenAddPlan: () -> Unit,
    onOpenManagePlans: () -> Unit,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onJumpToday: () -> Unit,
    onSelectMode: (ScheduleViewMode) -> Unit,
    onRefresh: () -> Unit,
    periodOrder: Long,
    selectedDate: LocalDate,
    todayDate: LocalDate,
    datesWithEvents: Set<LocalDate>,
    onPickDate: (LocalDate) -> Unit,
    showPeriodNav: Boolean = true,
) {
    val colors = LocalPolslColors.current
    var planMenuExpanded by remember { mutableStateOf(false) }
    var calendarExpanded by remember { mutableStateOf(false) }

    @Composable
    fun PlanDropdownPill() {
        Box {
            PlanSwitcherPill(
                activePlan = activePlan,
                expanded = planMenuExpanded,
                onClick = { planMenuExpanded = true },
            )
            PlanPickerPopup(
                expanded = planMenuExpanded,
                plans = plans,
                activePlanId = activePlan?.id,
                onSelect = onSelectPlan,
                onAddPlan = onOpenAddPlan,
                onManagePlans = onOpenManagePlans,
                onDismiss = { planMenuExpanded = false },
            )
        }
    }

    @Composable
    fun PeriodNavigationBar(fill: Boolean = false) {
        Row(
            modifier = if (fill) Modifier.fillMaxWidth() else Modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = if (fill) Modifier.weight(1f) else Modifier) {
                ToolbarGroup(modifier = if (fill) Modifier.fillMaxWidth() else Modifier) {
                    ToolbarGroupIcon(
                        icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "Poprzedni okres",
                        onClick = onPrevPeriod,
                    )
                    ToolbarGroupLabel(
                        text = periodLabel,
                        leadingIcon = Icons.Outlined.CalendarMonth,
                        minWidth = 150.dp,
                        modifier = if (fill) Modifier.weight(1f) else Modifier,
                        onClick = { calendarExpanded = true },
                        order = periodOrder,
                    )
                    ToolbarGroupIcon(
                        icon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = "Następny okres",
                        onClick = onNextPeriod,
                    )
                }
                WeekPickerPopup(
                    expanded = calendarExpanded,
                    selectedDate = selectedDate,
                    todayDate = todayDate,
                    pickWholeWeek = scheduleMode == ScheduleViewMode.WEEK,
                    datesWithEvents = datesWithEvents,
                    onPick = onPickDate,
                    onDismiss = { calendarExpanded = false },
                )
            }

            @Composable
            fun TodayPill(modifier: Modifier = Modifier) {
                GlassPill(
                    onClick = onJumpToday,
                    tint = colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.28f),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier.height(ToolbarHeight).then(modifier),
                ) {
                    Text(
                        text = "Dziś",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (colors.isLight) colors.accent else colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            if (fill) {
                // Space is always reserved (alpha only) so the label never jumps while swiping.
                val alpha = animateFloatAsState(if (showTodayButton) 1f else 0f, tween(150), label = "todayAlpha")
                Box(
                    modifier = Modifier
                        .graphicsLayer { this.alpha = alpha.value }
                        .then(if (showTodayButton) Modifier else Modifier.pointerInput(Unit) {
                            // swallow taps on the invisible pill
                            awaitPointerEventScope {
                                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                            }
                        }),
                ) { TodayPill() }
            } else {
                AnimatedVisibility(
                    visible = showTodayButton,
                    enter = fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.9f) + expandHorizontally(tween(160)),
                    exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.9f) + shrinkHorizontally(tween(120)),
                ) { TodayPill() }
            }
        }
    }

    @Composable
    fun TrailingActions() {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SegmentedPillBar(
                options = ScheduleViewMode.entries.map { it to it.label },
                selected = scheduleMode,
                onSelect = onSelectMode,
                compact = true,
                modifier = Modifier.height(ToolbarHeight),
            )
            if (isWide) {
                ToolbarGroup {
                    ToolbarGroupIcon(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "Odśwież plan",
                        onClick = onRefresh,
                        isLoading = isSyncing,
                    )
                }
            }
        }
    }

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlanDropdownPill()
                if (showPeriodNav) PeriodNavigationBar()
            }
            TrailingActions()
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(modifier = Modifier.weight(1f, fill = false)) {
                    PlanDropdownPill()
                }
                Box(modifier = Modifier.padding(end = LocalCompactTopEndReserve.current)) {
                    TrailingActions()
                }
            }
            if (showPeriodNav) PeriodNavigationBar(fill = true)
        }
    }
}

@Composable
private fun NowNextStatusStrip(
    lesson: Lesson,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val isLive = lesson.startEpochMs <= nowMs && lesson.endEpochMs > nowMs
    val totalMs = (lesson.endEpochMs - lesson.startEpochMs).coerceAtLeast(1L)
    val elapsedMs = (nowMs - lesson.startEpochMs).coerceIn(0L, totalMs)
    val progress = if (isLive) (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f
    val progressPct = (progress * 100f).roundToInt().coerceIn(0, 100)
    val diffMinutes = (((if (isLive) lesson.endEpochMs else lesson.startEpochMs) - nowMs) / 60_000L).coerceAtLeast(1L)
    val roomPart = lesson.room?.takeIf { it.isNotBlank() }?.let { " · Sala $it" }.orEmpty()
    val message = if (isLive) {
        "Teraz: ${lesson.courseName}$roomPart · jeszcze $diffMinutes min ($progressPct%)"
    } else {
        val timeStr = DateTimeFormatters.formatTime(lesson.startEpochMs)
        val inLabel = if (diffMinutes < 60L) "za $diffMinutes min" else "o $timeStr"
        "Następne $inLabel: ${lesson.courseName} ($timeStr)$roomPart"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isLive) colors.accentEmerald.copy(alpha = if (colors.isLight) 0.12f else 0.18f) else colors.surfaceCard)
            .border(
                0.75.dp,
                if (isLive) colors.accentEmerald.copy(alpha = 0.45f) else colors.borderTop,
                RoundedCornerShape(12.dp),
            )
            .interactiveClick(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isLive) colors.accentEmerald else colors.accent),
            )
            Spacer(modifier = Modifier.width(9.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isLive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(colors.accentEmerald.copy(alpha = 0.16f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(colors.accentEmerald),
                )
            }
        }
    }
}

@Composable
private fun WeekProportionalTimetable(
    weekDates: List<LocalDate>,
    todayDate: LocalDate,
    selectedDate: LocalDate,
    inspectedLessonId: String?,
    lessonsByDay: Map<LocalDate, List<Lesson>>,
    assignmentsByDay: Map<LocalDate, List<MoodleAssignment>>,
    lessonIdsWithNotes: Set<String>,
    courseIdsWithNotes: Set<String>,
    courseNamesWithNotes: Set<String>,
    isWide: Boolean,
    nowMs: Long,
    onSelectDay: (LocalDate) -> Unit,
    onLessonClick: (Lesson) -> Unit,
    onAssignmentClick: (MoodleAssignment) -> Unit,
    onAddNote: (Lesson) -> Unit = {},
    onOpenCourse: ((Lesson) -> Unit)? = null,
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
        if (allWeekLessons.isEmpty()) {
            8 to 20
        } else {
            val minStartMin = allWeekLessons.minOf { minuteOfDay(it.startEpochMs) }
            val maxEndMin = allWeekLessons.maxOf { minuteOfDay(it.endEpochMs) }
            val s = minOf(8, minStartMin / 60).coerceIn(0, 22)
            val e = maxOf(20, (maxEndMin + 59) / 60).coerceIn(s + 2, 24)
            s to e
        }
    }

    val totalHours = (endHour - startHour).coerceAtLeast(1)
    val totalGridHeight = HOUR_HEIGHT * totalHours
    val gridStartMinutes = startHour * 60
    val gridEndMinutes = endHour * 60

    val scrollVertical = rememberScrollState()
    val scrollHorizontal = rememberScrollState()

    val earliestLessonHour = remember(allWeekLessons) {
        allWeekLessons.minOfOrNull { minuteOfDay(it.startEpochMs) / 60 }
    }
    LaunchedEffect(startHour, earliestLessonHour) {
        val targetHour = ((earliestLessonHour ?: 8) - 0.35f).coerceAtLeast(startHour.toFloat())
        val offsetPx = with(density) { (HOUR_HEIGHT * (targetHour - startHour)).toPx().roundToInt() }
        scrollVertical.scrollTo(offsetPx.coerceAtLeast(0))
    }

    val placedByDay = remember(weekDates, lessonsByDay) {
        weekDates.associateWith { date ->
            layoutDayLessons(lessonsByDay[date].orEmpty())
        }
    }

    val nowDt = DateTimeFormatters.toLocalDateTime(nowMs)
    val nowMinutes = nowDt.hour * 60 + nowDt.minute
    val isTodayVisibleInWeek = todayDate in weekDates
    val isNowInGrid = isTodayVisibleInWeek && nowMinutes in gridStartMinutes..gridEndMinutes
    val nowY = HOUR_HEIGHT * ((nowMinutes - gridStartMinutes) / 60f)
    val nowTimeLabel = DateTimeFormatters.formatTime(nowMs)

    GlassGroupCard(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(18.dp),
        tint = colors.surfaceGlass,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val availableWidth = maxWidth - HOUR_RULER_WIDTH
            val columnWidth: Dp = if (isWide) {
                (availableWidth / weekDates.size).coerceAtLeast(94.dp)
            } else {
                maxOf(MIN_PHONE_DAY_COL_WIDTH, availableWidth / weekDates.size)
            }
            val gridColumnsTotalWidth = columnWidth * weekDates.size
            val needHorizontalScroll = gridColumnsTotalWidth > availableWidth + 1.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // Sticky Header Row: Corner + Day Column Headers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceCard),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(HOUR_RULER_WIDTH)
                            .height(44.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "GODZ",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.textTertiary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .then(if (needHorizontalScroll) Modifier.horizontalScroll(scrollHorizontal) else Modifier),
                    ) {
                        weekDates.forEachIndexed { idx, date ->
                            val isToday = date == todayDate
                            val isSelected = date == selectedDate
                            Box(
                                modifier = Modifier
                                    .width(columnWidth)
                                    .height(44.dp)
                                    .interactiveClick { onSelectDay(date) },
                            ) {
                                if (idx > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .width(0.75.dp)
                                            .fillMaxHeight()
                                            .background(colors.divider),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = DateTimeFormatters.shortWeekdayTitle(date.dayOfWeek),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = if (isToday) colors.accent else colors.textSecondary,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.SemiBold,
                                        ),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isToday -> colors.accent
                                                    isSelected -> colors.glassSubtleTint
                                                    else -> Color.Transparent
                                                },
                                            )
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = DateTimeFormatters.formatShortDate(date),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = if (isToday) colors.onAccent else colors.textPrimary,
                                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                            ),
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
                }

                HairlineDivider()

                // All-Day / Moodle Deadlines Strip (shown only if any visible day has Moodle deadlines)
                if (hasAnyDeadlines) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.moodleTint.copy(alpha = if (colors.isLight) 0.08f else 0.14f)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(HOUR_RULER_WIDTH)
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Moodle",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.accentCoral,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                ),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .then(if (needHorizontalScroll) Modifier.horizontalScroll(scrollHorizontal) else Modifier),
                        ) {
                            weekDates.forEachIndexed { idx, date ->
                                val dayAssigns = assignmentsByDay[date].orEmpty().sortedBy { it.dueEpochMs }
                                Box(
                                    modifier = Modifier.width(columnWidth),
                                ) {
                                    if (idx > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .width(0.75.dp)
                                                .matchParentSize()
                                                .background(colors.divider),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        dayAssigns.forEach { assignment ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(colors.accentCoral.copy(alpha = if (colors.isLight) 0.15f else 0.28f))
                                                    .border(0.75.dp, colors.accentCoral.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                                                    .interactiveClick { onAssignmentClick(assignment) }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "${DateTimeFormatters.formatTime(assignment.dueEpochMs)} ${assignment.name}",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = colors.textPrimary,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 10.5.sp,
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HairlineDivider()
                }

                // Scrollable Proportional Time Grid
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollVertical),
                ) {
                    // Fixed Left Hour Ruler
                    Box(
                        modifier = Modifier
                            .width(HOUR_RULER_WIDTH)
                            .height(totalGridHeight),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            for (h in startHour until endHour) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(HOUR_HEIGHT)
                                        .padding(top = 4.dp, end = 8.dp),
                                    contentAlignment = Alignment.TopEnd,
                                ) {
                                    Text(
                                        text = "${h.toString().padStart(2, '0')}:00",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.textTertiary,
                                            fontSize = 10.5.sp,
                                            fontFeatureSettings = "tnum",
                                        ),
                                    )
                                }
                            }
                        }
                        if (isNowInGrid) {
                            val pillY = (nowY - 9.dp).coerceIn(0.dp, (totalGridHeight - 18.dp).coerceAtLeast(0.dp))
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(y = pillY)
                                    .padding(end = 5.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.accentRose)
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = nowTimeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    // Day Columns Area
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(totalGridHeight)
                            .then(if (needHorizontalScroll) Modifier.horizontalScroll(scrollHorizontal) else Modifier),
                    ) {
                        weekDates.forEachIndexed { colIdx, date ->
                            val isToday = date == todayDate
                            val placed = placedByDay[date].orEmpty()

                            Box(
                                modifier = Modifier
                                    .width(columnWidth)
                                    .height(totalGridHeight)
                                    .then(
                                        if (isToday) {
                                            Modifier.background(colors.accent.copy(alpha = if (colors.isLight) 0.03f else 0.05f))
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                // Gridlines + vertical column divider
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val hourPx = HOUR_HEIGHT.toPx()
                                    val hourStrokePx = 0.8.dp.toPx()
                                    val halfStrokePx = 0.6.dp.toPx()
                                    val quarterStrokePx = 0.5.dp.toPx()
                                    if (colIdx > 0) {
                                        drawLine(
                                            color = colors.divider,
                                            start = Offset(0f, 0f),
                                            end = Offset(0f, size.height),
                                            strokeWidth = 1f,
                                        )
                                    }
                                    for (i in 0 until totalHours) {
                                        val yHour = i * hourPx
                                        if (i > 0) {
                                            drawLine(
                                                color = colors.gridLine,
                                                start = Offset(0f, yHour),
                                                end = Offset(w, yHour),
                                                strokeWidth = hourStrokePx,
                                            )
                                        }
                                        val yQ1 = yHour + hourPx * 0.25f
                                        drawLine(
                                            color = colors.gridQuarterLine,
                                            start = Offset(0f, yQ1),
                                            end = Offset(w, yQ1),
                                            strokeWidth = quarterStrokePx,
                                        )
                                        val yHalf = yHour + hourPx * 0.5f
                                        drawLine(
                                            color = colors.gridHalfLine,
                                            start = Offset(0f, yHalf),
                                            end = Offset(w, yHalf),
                                            strokeWidth = halfStrokePx,
                                        )
                                        val yQ3 = yHour + hourPx * 0.75f
                                        drawLine(
                                            color = colors.gridQuarterLine,
                                            start = Offset(0f, yQ3),
                                            end = Offset(w, yQ3),
                                            strokeWidth = quarterStrokePx,
                                        )
                                    }
                                }

                                // Proportional Lesson Blocks
                                placed.forEach { item ->
                                    val clippedStart = item.startMinutes.coerceIn(gridStartMinutes, gridEndMinutes)
                                    val clippedEnd = item.endMinutes.coerceIn(clippedStart + 20, gridEndMinutes)
                                    val topDp = HOUR_HEIGHT * ((clippedStart - gridStartMinutes) / 60f)
                                    val blockHeight = (HOUR_HEIGHT * ((clippedEnd - clippedStart) / 60f)).coerceAtLeast(32.dp)
                                    val xFraction = item.colIndex.toFloat() / item.totalCols.toFloat()
                                    val wFraction = 1f / item.totalCols.toFloat()
                                    val leftOffset = columnWidth * xFraction + 3.dp
                                    val blockWidth = (columnWidth * wFraction - 6.dp).coerceAtLeast(44.dp)
                                    val isLive = item.lesson.startEpochMs <= nowMs && item.lesson.endEpochMs > nowMs
                                    val liveProgress = if (isLive) {
                                        ((nowMs - item.lesson.startEpochMs).toFloat() /
                                            (item.lesson.endEpochMs - item.lesson.startEpochMs).coerceAtLeast(1L))
                                            .coerceIn(0f, 1f)
                                    } else {
                                        null
                                    }
                                    val remainingMinutes = if (isLive) {
                                        ((item.lesson.endEpochMs - nowMs) / 60_000L).coerceAtLeast(1L)
                                    } else {
                                        null
                                    }

                                    TimetableLessonBlock(
                                        lesson = item.lesson,
                                        blockHeight = blockHeight - 2.dp,
                                        isSelected = item.lesson.id == inspectedLessonId,
                                        isPast = item.lesson.endEpochMs <= nowMs,
                                        isLive = isLive,
                                        hasNote = lessonHasNote(
                                            lesson = item.lesson,
                                            lessonIdsWithNotes = lessonIdsWithNotes,
                                            courseIdsWithNotes = courseIdsWithNotes,
                                            courseNamesWithNotes = courseNamesWithNotes,
                                        ),
                                        liveProgress = liveProgress,
                                        remainingMinutes = remainingMinutes,
                                        onClick = { onLessonClick(item.lesson) },
                                        onAddNote = onAddNote,
                                        onOpenCourse = onOpenCourse,
                                        modifier = Modifier
                                            .offset(x = leftOffset, y = topDp + 1.dp)
                                            .width(blockWidth)
                                            .height((blockHeight - 2.dp).coerceAtLeast(28.dp)),
                                    )
                                }

                                // Live Current-Time Horizontal Guide (subtle across week, prominent on today)
                                if (isNowInGrid) {
                                    if (!isToday) {
                                        Box(
                                            modifier = Modifier
                                                .offset(y = nowY - 0.5.dp)
                                                .fillMaxWidth()
                                                .height(1.dp)
                                                .background(colors.accentRose.copy(alpha = 0.16f)),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .offset(y = nowY - 7.dp)
                                                .fillMaxWidth()
                                                .height(14.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(2.dp)
                                                    .background(colors.accentRose),
                                            )
                                            Box(
                                                modifier = Modifier.size(14.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.accentRose.copy(alpha = 0.28f)),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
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

@Composable
private fun TimetableLessonBlock(
    lesson: Lesson,
    blockHeight: Dp,
    isSelected: Boolean,
    isPast: Boolean,
    isLive: Boolean,
    hasNote: Boolean,
    liveProgress: Float?,
    remainingMinutes: Long?,
    onClick: () -> Unit,
    onAddNote: (Lesson) -> Unit,
    onOpenCourse: ((Lesson) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val actions = remember(lesson.id, onOpenCourse != null) {
        lessonLongPressActions(lesson, onAddNote, onOpenCourse) { clipboard.setText(AnnotatedString(it)) }
    }
    // Tap opens the lesson sheet, long-press (touch) / right-click (desktop) opens the action menu.
    LongPressMenuBox(
        actions = actions,
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        TimetableLessonBlockBody(
            lesson = lesson,
            blockHeight = blockHeight,
            isSelected = isSelected,
            isPast = isPast,
            isLive = isLive,
            hasNote = hasNote,
            liveProgress = liveProgress,
            remainingMinutes = remainingMinutes,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun TimetableLessonBlockBody(
    lesson: Lesson,
    blockHeight: Dp,
    isSelected: Boolean,
    isPast: Boolean,
    isLive: Boolean,
    hasNote: Boolean,
    liveProgress: Float?,
    remainingMinutes: Long?,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val style = lessonStyleFor(lesson.classType, colors.isLight)
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    val baseFill = if (colors.isLight) {
        style.color.copy(alpha = if (isSelected) 0.16f else 0.10f).compositeOver(Color.White.copy(alpha = 0.92f))
    } else {
        style.color.copy(alpha = if (isSelected) 0.28f else 0.18f).compositeOver(colors.surfaceCard.copy(alpha = 0.88f))
    }
    val blockFill = if (hovered) {
        colors.hoverFill.compositeOver(baseFill)
    } else {
        baseFill
    }
    val borderColor = when {
        isSelected -> style.color
        isLive -> colors.accentEmerald
        hovered -> style.color.copy(alpha = 0.75f)
        else -> style.color.copy(alpha = if (colors.isLight) 0.28f else 0.36f)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(blockFill)
            .border(if (isSelected || isLive) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
            .hoverable(interactionSource = interactionSource),
    ) {
        if (liveProgress != null) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val progressY = (size.height * liveProgress).coerceIn(0f, size.height)
                if (progressY > 0f) {
                    drawRect(
                        color = colors.accentEmerald.copy(alpha = if (colors.isLight) 0.14f else 0.18f),
                        topLeft = Offset.Zero,
                        size = Size(size.width, progressY),
                    )
                }
                drawLine(
                    color = colors.accentEmerald.copy(alpha = 0.85f),
                    start = Offset(0f, progressY),
                    end = Offset(size.width, progressY),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            // Left 4.dp class-type color bar
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(style.color),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = DateTimeFormatters.formatTimeRange(lesson.startEpochMs, lesson.endEpochMs),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isPast) colors.textTertiary else colors.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        // Note marker sits right next to the type badge, not floating in the gap.
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            if (hasNote) {
                                Icon(
                                    imageVector = Icons.Outlined.StickyNote2,
                                    contentDescription = "Zajęcia mają notatkę",
                                    tint = colors.accent,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(style.color.copy(alpha = if (colors.isLight) 0.16f else 0.28f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = style.shortBadge,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (colors.isLight) style.color else colors.textPrimary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = lesson.courseName,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (isPast) colors.textSecondary else colors.textPrimary,
                            fontSize = 12.sp,
                            lineHeight = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = if (blockHeight >= 95.dp) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (blockHeight >= 52.dp) {
                    val roomText = if (blockHeight >= 60.dp) {
                        lesson.room?.takeIf { it.isNotBlank() }?.let { "Sala $it" }
                    } else {
                        null
                    }
                    val groupText = lesson.groupNo?.takeIf { blockHeight >= 86.dp }?.let { "Gr. $it" }
                    val bottomLine = listOfNotNull(roomText, groupText).joinToString(" · ")
                    if (bottomLine.isNotEmpty() || remainingMinutes != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (bottomLine.isNotEmpty()) {
                                Text(
                                    text = bottomLine,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = colors.textSecondary,
                                        fontSize = 10.5.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            if (remainingMinutes != null) {
                                if (bottomLine.isNotEmpty()) Spacer(modifier = Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(colors.accentEmerald.copy(alpha = if (colors.isLight) 0.15f else 0.24f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = "• ${remainingMinutes}m",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.accentEmerald,
                                            fontSize = 9.5.sp,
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
                }
            }
        }
    }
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
        if (allWeekLessons.isEmpty()) {
            8 to 20
        } else {
            val minStartMin = allWeekLessons.minOf { minuteOfDay(it.startEpochMs) }
            val maxEndMin = allWeekLessons.maxOf { minuteOfDay(it.endEpochMs) }
            val s = minOf(8, minStartMin / 60).coerceIn(0, 22)
            val e = maxOf(20, (maxEndMin + 59) / 60).coerceIn(s + 2, 24)
            s to e
        }
    }

    val totalHours = (endHour - startHour).coerceAtLeast(1)
    val totalGridHeight = PHONE_WEEK_HOUR_HEIGHT * totalHours
    val gridStartMinutes = startHour * 60
    val gridEndMinutes = endHour * 60

    val scrollVertical = rememberScrollState()
    val earliestLessonHour = remember(allWeekLessons) {
        allWeekLessons.minOfOrNull { minuteOfDay(it.startEpochMs) / 60 }
    }
    LaunchedEffect(startHour, earliestLessonHour) {
        val targetHour = ((earliestLessonHour ?: 8) - 0.15f).coerceAtLeast(startHour.toFloat())
        val offsetPx = with(density) { (PHONE_WEEK_HOUR_HEIGHT * (targetHour - startHour)).toPx().roundToInt() }
        scrollVertical.scrollTo(offsetPx.coerceAtLeast(0))
    }

    val placedByDay = remember(weekDates, lessonsByDay) {
        weekDates.associateWith { date -> layoutDayLessons(lessonsByDay[date].orEmpty()) }
    }

    val nowDt = DateTimeFormatters.toLocalDateTime(nowMs)
    val nowMinutes = nowDt.hour * 60 + nowDt.minute
    val isTodayVisibleInWeek = todayDate in weekDates
    val isNowInGrid = isTodayVisibleInWeek && nowMinutes in gridStartMinutes..gridEndMinutes
    val nowY = PHONE_WEEK_HOUR_HEIGHT * ((nowMinutes - gridStartMinutes) / 60f)
    val nowTimeLabel = DateTimeFormatters.formatTime(nowMs)

    // Full-week fit with zero horizontal scroll: Mon-Fri get full weight, empty Sat/Sun compress
    // cleanly into compact columns ("S", "N") just like USOS Mobile, expanding automatically if busy.
    val columnWeights = remember(weekDates, lessonsByDay, assignmentsByDay) {
        weekDates.map { date ->
            val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
            val hasEvents = lessonsByDay[date]?.isNotEmpty() == true || assignmentsByDay[date]?.isNotEmpty() == true
            if (isWeekend && !hasEvents) 0.36f else 1f
        }
    }
    val totalWeight = remember(columnWeights) { columnWeights.sum().coerceAtLeast(1f) }

    GlassGroupCard(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(16.dp),
        tint = colors.surfaceGlass,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val availableWidth = (maxWidth - PHONE_WEEK_RULER_WIDTH).coerceAtLeast(120.dp)
            val columnWidths = columnWeights.map { w -> availableWidth * (w / totalWeight) }

            Column(modifier = Modifier.fillMaxSize()) {
                // Compact USOS-style 2-line sticky day headers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceCard),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(modifier = Modifier.width(PHONE_WEEK_RULER_WIDTH))
                    weekDates.forEachIndexed { idx, date ->
                        val colWidth = columnWidths[idx]
                        val isCompactWeekend = columnWeights[idx] < 0.5f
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
                                .height(42.dp)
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
                                        fontSize = 10.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isToday -> colors.accent
                                                isSelected -> colors.glassSubtleTint
                                                else -> Color.Transparent
                                            },
                                        )
                                        .padding(horizontal = if (isCompactWeekend) 3.dp else 6.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (isToday) colors.onAccent else colors.textPrimary,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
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
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "M",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.accentCoral,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                ),
                            )
                        }
                        weekDates.forEachIndexed { idx, date ->
                            val colWidth = columnWidths[idx]
                            val dayAssigns = assignmentsByDay[date].orEmpty().sortedBy { it.dueEpochMs }
                            Column(
                                modifier = Modifier
                                    .width(colWidth)
                                    .padding(horizontal = 1.5.dp, vertical = 3.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                dayAssigns.take(2).forEach { assignment ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(colors.accentCoral.copy(alpha = if (colors.isLight) 0.18f else 0.34f))
                                            .interactiveClick { onAssignmentClick(assignment) }
                                            .padding(horizontal = 3.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = assignment.name,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = colors.textPrimary,
                                                fontSize = 8.5.sp,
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

                // Scrollable Proportional Full-Week Grid (no horizontal scroll!)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollVertical),
                ) {
                    // Compact Left Hour Ruler
                    Box(
                        modifier = Modifier
                            .width(PHONE_WEEK_RULER_WIDTH)
                            .height(totalGridHeight),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            for (h in startHour until endHour) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(PHONE_WEEK_HOUR_HEIGHT)
                                        .padding(top = 2.dp, end = 4.dp),
                                    contentAlignment = Alignment.TopEnd,
                                ) {
                                    Text(
                                        text = "${h.toString().padStart(2, '0')}:00",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.textTertiary,
                                            fontSize = 9.5.sp,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                        if (isNowInGrid) {
                            val pillY = (nowY - 8.dp).coerceIn(0.dp, (totalGridHeight - 16.dp).coerceAtLeast(0.dp))
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(y = pillY)
                                    .padding(end = 2.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.accentRose)
                                    .padding(horizontal = 3.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = nowTimeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    // All 7 Day Columns side by side
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(totalGridHeight),
                    ) {
                        weekDates.forEachIndexed { colIdx, date ->
                            val colWidth = columnWidths[colIdx]
                            val isToday = date == todayDate
                            val placed = placedByDay[date].orEmpty()
                            // First lesson of today that has not ended yet = live or next -> accent tint.
                            val focusLessonId = if (isToday) {
                                placed.filter { it.lesson.endEpochMs > nowMs }.minByOrNull { it.lesson.startEpochMs }?.lesson?.id
                            } else null

                            Box(
                                modifier = Modifier
                                    .width(colWidth)
                                    .height(totalGridHeight)
                                    .then(
                                        if (isToday) {
                                            Modifier.background(colors.accent.copy(alpha = if (colors.isLight) 0.035f else 0.05f))
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val hourPx = PHONE_WEEK_HOUR_HEIGHT.toPx()
                                    val hourStrokePx = 0.75.dp.toPx()
                                    val halfStrokePx = 0.5.dp.toPx()
                                    if (colIdx > 0) {
                                        drawLine(
                                            color = colors.divider,
                                            start = Offset(0f, 0f),
                                            end = Offset(0f, size.height),
                                            strokeWidth = 0.75.dp.toPx(),
                                        )
                                    }
                                    for (i in 0 until totalHours) {
                                        val yHour = i * hourPx
                                        if (i > 0) {
                                            drawLine(
                                                color = colors.gridLine,
                                                start = Offset(0f, yHour),
                                                end = Offset(w, yHour),
                                                strokeWidth = hourStrokePx,
                                            )
                                        }
                                        val yHalf = yHour + hourPx * 0.5f
                                        drawLine(
                                            color = colors.gridQuarterLine,
                                            start = Offset(0f, yHalf),
                                            end = Offset(w, yHalf),
                                            strokeWidth = halfStrokePx,
                                        )
                                    }
                                }

                                placed.forEach { item ->
                                    val clippedStart = item.startMinutes.coerceIn(gridStartMinutes, gridEndMinutes)
                                    val clippedEnd = item.endMinutes.coerceIn(clippedStart + 20, gridEndMinutes)
                                    val topDp = PHONE_WEEK_HOUR_HEIGHT * ((clippedStart - gridStartMinutes) / 60f)
                                    val blockHeight = (PHONE_WEEK_HOUR_HEIGHT * ((clippedEnd - clippedStart) / 60f)).coerceAtLeast(24.dp)
                                    val xFraction = item.colIndex.toFloat() / item.totalCols.toFloat()
                                    val wFraction = 1f / item.totalCols.toFloat()
                                    val pad = 1.5.dp
                                    val leftOffset = colWidth * xFraction + pad
                                    val blockWidth = (colWidth * wFraction - pad * 2).coerceAtLeast(16.dp)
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
                                        blockHeight = blockHeight - 2.dp,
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
                                            .offset(x = leftOffset, y = topDp + 1.dp)
                                            .width(blockWidth)
                                            .height((blockHeight - 2.dp).coerceAtLeast(22.dp)),
                                    )
                                }

                                if (isNowInGrid) {
                                    Box(
                                        modifier = Modifier
                                            .offset(y = nowY - 4.dp)
                                            .fillMaxWidth()
                                            .height(8.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(if (isToday) 1.75.dp else 1.dp)
                                                .background(
                                                    if (isToday) colors.accentRose else colors.accentRose.copy(alpha = 0.25f),
                                                ),
                                        )
                                        if (isToday) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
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
    blockHeight: Dp,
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
        shape = RoundedCornerShape(7.dp),
        modifier = modifier,
    ) {
        PhoneWeekLessonBlockBody(
            lesson = lesson,
            blockHeight = blockHeight,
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
    blockHeight: Dp,
    isSelected: Boolean,
    isPast: Boolean,
    isLive: Boolean,
    hasNote: Boolean,
    liveProgress: Float?,
    modifier: Modifier = Modifier,
    isFocus: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val style = lessonStyleFor(lesson.classType, colors.isLight)
    val shape = RoundedCornerShape(7.dp)

    // Calm tile: soft class-type tint, thin type bar, no border. The live / next lesson of today
    // gets the accent tint, past lessons are dimmed.
    val focus = isFocus || isLive
    val fill = when {
        focus -> colors.accent.copy(alpha = if (colors.isLight) 0.20f else 0.30f)
        isSelected -> style.color.copy(alpha = if (colors.isLight) 0.22f else 0.30f)
        isPast -> style.color.copy(alpha = if (colors.isLight) 0.07f else 0.09f)
        else -> style.color.copy(alpha = if (colors.isLight) 0.14f else 0.20f)
    }
    val barColor = when {
        focus -> colors.accent
        isPast -> style.color.copy(alpha = 0.45f)
        else -> style.color
    }
    val titleColor = if (isPast && !focus) colors.textTertiary else colors.textPrimary
    val roomColor = if (isPast && !focus) colors.textTertiary else colors.textSecondary

    val roomLabel = pl.polslhub.ui.components.shortLocation(lesson.room, lesson.building).takeIf { it.isNotEmpty() }
    val showFooter = blockHeight >= 44.dp
    val maxTitleLines = when {
        blockHeight >= 115.dp -> 7
        blockHeight >= 85.dp -> 5
        blockHeight >= 60.dp -> 3
        blockHeight >= 42.dp -> 2
        else -> 1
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
                    .width(2.5.dp)
                    .fillMaxHeight()
                    .background(barColor),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 3.5.dp, vertical = 3.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = lesson.courseName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = titleColor,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = maxTitleLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showFooter) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        pl.polslhub.ui.components.LessonTypeTag(lesson.classType, compact = true)
                        if (roomLabel != null) {
                            Text(
                                text = roomLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = roomColor,
                                    fontSize = 8.sp,
                                    lineHeight = 9.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f).padding(start = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        if (hasNote) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 3.dp)
                    .size(4.5.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
            )
        }
    }
}

@Composable
private fun DayWeekSelectorStrip(
    selectedDate: LocalDate,
    periodOrder: Long,
    /** Phone: fractional day index (0..6) of the pager inside the week starting at the given Monday. */
    pillPos: ((LocalDate) -> Float)?,
    todayDate: LocalDate,
    lessonsByDay: Map<LocalDate, List<Lesson>>,
    assignmentsByDay: Map<LocalDate, List<MoodleAssignment>>,
    onSelectDate: (LocalDate) -> Unit,
    periodLabel: String,
    showTodayButton: Boolean,
    onShiftWeek: (direction: Int) -> Unit,
    onJumpToday: () -> Unit,
    datesWithEvents: Set<LocalDate>,
) {
    val colors = LocalPolslColors.current
    var calendarExpanded by remember { mutableStateOf(false) }
    GlassGroupCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 8.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .interactiveClick { calendarExpanded = true }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.CalendarMonth, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(7.dp))
                    AnimatedPeriodText(
                        text = periodLabel,
                        order = periodOrder,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(Icons.Outlined.ExpandMore, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                }
                WeekPickerPopup(
                    expanded = calendarExpanded,
                    selectedDate = selectedDate,
                    todayDate = todayDate,
                    pickWholeWeek = false,
                    datesWithEvents = datesWithEvents,
                    onPick = onSelectDate,
                    onDismiss = { calendarExpanded = false },
                )
            }
            // Always laid out (fade only) so showing/hiding "Dziś" never shifts the label or arrows.
            val todayAlpha = animateFloatAsState(if (showTodayButton) 1f else 0f, tween(150), label = "todayAlpha")
            run {
                Box(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .graphicsLayer { alpha = todayAlpha.value }
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.28f))
                        .then(if (showTodayButton) Modifier.interactiveClick(onClick = onJumpToday) else Modifier)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Dziś",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (colors.isLight) colors.accent else colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            ToolbarGroupIcon(
                icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = "Poprzedni tydzień",
                onClick = { onShiftWeek(-1) },
            )
            ToolbarGroupIcon(
                icon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Następny tydzień",
                onClick = { onShiftWeek(1) },
            )
        }
        // The week slides horizontally (direction of travel) when the shown date crosses a week boundary.
        val shownMonday = DateTimeFormatters.weekMonday(selectedDate)
        AnimatedContent(
            targetState = shownMonday,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { dir * it } + fadeIn(tween(220)))
                    .togetherWith(
                        slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -dir * it } + fadeOut(tween(160)),
                    )
            },
            label = "stripWeek",
            modifier = Modifier.fillMaxWidth().clipToBounds(),
        ) { mon ->
        val weekDates = remember(mon) { (0..6).map { mon.plus(it, DateTimeUnit.DAY) } }
        val pillColor = if (colors.isLight) colors.accent else colors.glassActivePillTint
        Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
          if (pillPos != null) {
            // Sliding highlight: position read in the graphics layer (draw phase) -> no recomposition per frame.
            Box(
                modifier = Modifier
                    .fillMaxWidth(1f / 7f)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = pillPos(mon).coerceIn(0f, 6f) * size.width }
                    .clip(RoundedCornerShape(12.dp))
                    .background(pillColor),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            weekDates.forEach { date ->
                val isSelected = date == selectedDate
                val isToday = date == todayDate
                val hasLessons = lessonsByDay[date]?.isNotEmpty() == true
                val hasAssignments = assignmentsByDay[date]?.isNotEmpty() == true

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            when {
                                isSelected && pillPos == null -> Modifier.background(pillColor)
                                isSelected -> Modifier
                                isToday -> Modifier.border(1.dp, colors.accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                else -> Modifier
                            },
                        )
                        .interactiveClick { onSelectDate(date) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val onPill = isSelected && colors.isLight
                    val fg by animateColorAsState(
                        if (onPill) colors.onAccent else if (isSelected) colors.textPrimary else colors.textSecondary,
                        tween(140),
                        label = "stripFg",
                    )
                    val dayFg by animateColorAsState(
                        if (onPill) colors.onAccent else colors.textPrimary,
                        tween(140),
                        label = "stripDayFg",
                    )
                    Text(
                        text = DateTimeFormatters.shortWeekdayTitle(date.dayOfWeek),
                        style = MaterialTheme.typography.labelSmall.copy(color = fg),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = dayFg,
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.height(5.dp),
                    ) {
                        if (hasLessons) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected && colors.isLight) colors.onAccent else colors.accent),
                            )
                        }
                        if (hasAssignments) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentCoral),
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

@Composable
private fun DayDiaryView(
    selectedDate: LocalDate,
    todayDate: LocalDate,
    inspectedLessonId: String?,
    lessonIdsWithNotes: Set<String>,
    courseIdsWithNotes: Set<String>,
    courseNamesWithNotes: Set<String>,
    dayLessons: List<Lesson>,
    dayAssignments: List<MoodleAssignment>,
    nowMs: Long,
    onLessonClick: (Lesson) -> Unit,
    onAssignmentClick: (MoodleAssignment) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (dayLessons.isEmpty() && dayAssignments.isEmpty()) {
            GlassEmptyState(
                icon = Icons.Outlined.CalendarMonth,
                title = "Brak zajęć (${DateTimeFormatters.formatRelativeDayLabel(selectedDate, todayDate)})",
                message = DateTimeFormatters.formatFullDate(selectedDate),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (dayAssignments.isNotEmpty()) {
                    item(key = "day_moodle_banner") {
                        DayMoodleBanner(
                            assignments = dayAssignments,
                            nowMs = nowMs,
                            onAssignmentClick = onAssignmentClick,
                        )
                    }
                }

                val isTodaySelected = selectedDate == todayDate
                val showNowBeforeFirst = isTodaySelected && dayLessons.isNotEmpty() && nowMs < dayLessons.first().startEpochMs
                val nowBetweenIndex = if (isTodaySelected && dayLessons.size >= 2) {
                    (1 until dayLessons.size).firstOrNull { idx ->
                        dayLessons[idx - 1].endEpochMs <= nowMs && nowMs < dayLessons[idx].startEpochMs
                    }
                } else {
                    null
                }
                val showNowAfterLast = isTodaySelected &&
                    dayLessons.isNotEmpty() &&
                    !showNowBeforeFirst &&
                    nowBetweenIndex == null &&
                    dayLessons.none { it.startEpochMs <= nowMs && nowMs < it.endEpochMs } &&
                    nowMs >= dayLessons.last().endEpochMs

                if (showNowBeforeFirst) {
                    item(key = "day_now_divider") {
                        NowTimeDivider(nowMs = nowMs)
                    }
                }

                itemsIndexed(dayLessons, key = { _, l -> l.id }) { index, lesson ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (index > 0) {
                            val prev = dayLessons[index - 1]
                            val gapMins = ((lesson.startEpochMs - prev.endEpochMs) / 60_000L).toInt()
                            if (gapMins >= 15) {
                                BreakGapDivider(gapMinutes = gapMins)
                            }
                        }
                        if (index == nowBetweenIndex) {
                            NowTimeDivider(nowMs = nowMs)
                        }
                        DiaryLessonCard(
                            lesson = lesson,
                            isSelected = lesson.id == inspectedLessonId,
                            hasNote = lessonHasNote(
                                lesson = lesson,
                                lessonIdsWithNotes = lessonIdsWithNotes,
                                courseIdsWithNotes = courseIdsWithNotes,
                                courseNamesWithNotes = courseNamesWithNotes,
                            ),
                            nowMs = nowMs,
                            onClick = { onLessonClick(lesson) },
                        )
                    }
                }

                if (showNowAfterLast) {
                    item(key = "day_now_divider") {
                        NowTimeDivider(nowMs = nowMs)
                    }
                }
            }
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
private fun NowTimeDivider(nowMs: Long) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(colors.accentRose),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Teraz · ${DateTimeFormatters.formatTime(nowMs)}",
            style = MaterialTheme.typography.labelMedium.copy(
                color = colors.accentRose,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        )
        Spacer(modifier = Modifier.width(8.dp))
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 1.5.dp,
            color = colors.accentRose.copy(alpha = 0.65f),
        )
    }
}

@Composable
private fun BreakGapDivider(gapMinutes: Int) {
    val colors = LocalPolslColors.current
    val label = if (gapMinutes >= 45) {
        val h = gapMinutes / 60
        val m = gapMinutes % 60
        val dur = when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m} min"
        }
        "Okienko $dur"
    } else {
        "Przerwa $gapMinutes min"
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.75.dp, color = colors.divider)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = colors.textTertiary,
                fontWeight = FontWeight.Medium,
            ),
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.75.dp, color = colors.divider)
    }
}

@Composable
private fun DiaryLessonCard(
    lesson: Lesson,
    isSelected: Boolean,
    hasNote: Boolean,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val style = lessonStyleFor(lesson.classType, colors.isLight)
    val isLive = lesson.startEpochMs <= nowMs && lesson.endEpochMs > nowMs
    val isPast = lesson.endEpochMs <= nowMs
    val durationLabel = DateTimeFormatters.formatDuration(lesson.startEpochMs, lesson.endEpochMs)

    GlassGroupCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        tint = when {
            isSelected -> colors.surfaceElevated
            isLive -> colors.surfaceElevated
            else -> colors.surfaceCard
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .interactiveClick(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left fixed time column (66.dp)
            Column(
                modifier = Modifier.width(66.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = DateTimeFormatters.formatTime(lesson.startEpochMs),
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = if (isPast) colors.textSecondary else colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                )
                Text(
                    text = DateTimeFormatters.formatTime(lesson.endEpochMs),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.textTertiary,
                        fontFeatureSettings = "tnum",
                    ),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = durationLabel,
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                )
            }

            // Vertical 4.dp class-type color bar
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(style.color),
            )

            Spacer(modifier = Modifier.width(14.dp))

            // Right structured content
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = lesson.courseName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = if (isPast) colors.textSecondary else colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (hasNote) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.StickyNote2,
                            contentDescription = "Zajęcia mają notatkę",
                            tint = colors.accent,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                val metaParts = buildList {
                    lesson.classType?.takeIf { it.isNotBlank() }?.let { add(it) }
                    val roomPart = listOfNotNull(
                        lesson.room?.takeIf { it.isNotBlank() }?.let { "Sala $it" },
                        lesson.building?.takeIf { it.isNotBlank() },
                    ).joinToString(", ")
                    if (roomPart.isNotEmpty()) add(roomPart)
                    lesson.groupNo?.let { add("Gr. $it") }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                lesson.lecturers?.takeIf { it.isNotBlank() }?.let { lecturers ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = lecturers,
                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textTertiary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isLive) {
                    val total = (lesson.endEpochMs - lesson.startEpochMs).coerceAtLeast(1L)
                    val elapsed = (nowMs - lesson.startEpochMs).coerceIn(0L, total)
                    val elapsedMins = (elapsed / 60_000L).coerceAtLeast(0L)
                    val remainingMins = ((lesson.endEpochMs - nowMs) / 60_000L).coerceAtLeast(1L)
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { elapsed.toFloat() / total.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                        color = colors.accentEmerald,
                        trackColor = colors.divider,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Trwa teraz · $elapsedMins min za Tobą · zostało $remainingMins min",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colors.accentEmerald,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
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

    Column(
        modifier = modifier
            .shadow(elevation = 18.dp, shape = panelShape, clip = false)
            .clip(panelShape)
            .background(colors.dialogSurface.copy(alpha = 1f), panelShape)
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

private fun minuteOfDay(epochMs: Long): Int {
    val dt = DateTimeFormatters.toLocalDateTime(epochMs)
    return dt.hour * 60 + dt.minute
}

private fun layoutDayLessons(lessons: List<Lesson>): List<PlacedLesson> {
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
