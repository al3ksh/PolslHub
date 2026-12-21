package pl.polslhub.ui.screens

import androidx.compose.ui.unit.DpOffset
import pl.polslhub.platform.PlatformBackHandler
import pl.polslhub.ui.components.SkeletonCardList
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import pl.polslhub.model.MoodleInstance
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.polslhub.model.MoodleCourse
import pl.polslhub.model.MoodleModule
import pl.polslhub.moodle.MoodleRepository
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.GlassCard
import pl.polslhub.ui.components.EmptyState
import pl.polslhub.ui.components.SubtleSearchField
import pl.polslhub.ui.components.GlassGroupCard
import pl.polslhub.ui.components.GlassHeader
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.components.SubtleSegmentSwitch
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.MoodleRichContent
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.TypeTag
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import pl.polslhub.ui.util.rememberPersistedSections
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslColors
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.ui.components.OverlayModalBottomSheet
import pl.polslhub.ui.components.overlayCard
import pl.polslhub.ui.components.overlayContainerColor
import pl.polslhub.ui.components.rememberOverlayFade

@Composable
fun CoursesScreen(
    state: PolslHubUiState,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onSearchQueryChange: (String) -> Unit,
    onSelectCourse: (MoodleCourse?) -> Unit,
    onRefreshCourse: (instanceId: String, courseId: Long) -> Unit,
    onDownloadFile: (MoodleModule) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenMoodleLogin: () -> Unit,
    onRefreshAll: () -> Unit,
    onOpenDeadlines: () -> Unit,
) {
    val instanceById = remember(state.moodleInstances) {
        state.moodleInstances.associateBy { it.id }
    }

    val filteredCourses = remember(state.moodleCourses, state.courseSearchQuery) {
        val q = state.courseSearchQuery.trim().lowercase()
        if (q.isEmpty()) {
            state.moodleCourses
        } else {
            state.moodleCourses.filter { course ->
                course.fullName.lowercase().contains(q) ||
                    course.shortName.lowercase().contains(q) ||
                    course.instanceId.lowercase().contains(q)
            }
        }
    }

    val selectedCourse = remember(state.selectedCourseKey, state.moodleCourses) {
        state.selectedCourseKey?.let { key ->
            state.moodleCourses.firstOrNull {
                PolslHubViewModel.courseKey(it.instanceId, it.courseId) == key
            }
        }
    }

    if (isWide) {
        WideCoursesMasterDetail(
            state = state,
            instanceById = instanceById,
            filteredCourses = filteredCourses,
            selectedCourse = selectedCourse,
            contentBottomPadding = contentBottomPadding,
            onSearchQueryChange = onSearchQueryChange,
            onSelectCourse = onSelectCourse,
            onRefreshCourse = onRefreshCourse,
            onDownloadFile = onDownloadFile,
            onOpenUrl = onOpenUrl,
            onOpenMoodleLogin = onOpenMoodleLogin,
            onRefreshAll = onRefreshAll,
            onOpenDeadlines = onOpenDeadlines,
        )
        return
    }

    PlatformBackHandler(enabled = !isWide && selectedCourse != null) { onSelectCourse(null) }

    // Keyed by course key only: module/loading updates never retrigger the transition.
    val selectedKey = selectedCourse?.let { PolslHubViewModel.courseKey(it.instanceId, it.courseId) }
    val listState = rememberLazyListState()

    AnimatedContent(
        targetState = selectedKey,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val forward = targetState != null && initialState == null
            val back = targetState == null && initialState != null
            when {
                isWide || (!forward && !back) ->
                    fadeIn(tween(200)) togetherWith fadeOut(tween(140))
                forward ->
                    (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it / 8 } + fadeOut(tween(160)))
                else ->
                    (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it / 8 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 3 } + fadeOut(tween(180)))
            }.using(SizeTransform(clip = false))
        },
        label = "courses_list_detail",
    ) { key ->
        val course = key?.let { k ->
            state.moodleCourses.firstOrNull {
                PolslHubViewModel.courseKey(it.instanceId, it.courseId) == k
            }
        }
        if (course != null && key != null) {
            val inst = instanceById[course.instanceId]
            CourseDetailView(
                course = course,
                allCourses = state.moodleCourses,
                instanceDisplayName = inst?.displayName ?: course.instanceId.uppercase(),
                instanceBaseUrl = inst?.baseUrl,
                modules = state.modulesByCourseKey[key].orEmpty(),
                modulesObserved = key in state.modulesByCourseKey,
                isLoading = key in state.loadingCourseKeys,
                downloadingIds = state.downloadingModuleIds,
                isWide = isWide,
                contentBottomPadding = contentBottomPadding,
                onBack = { onSelectCourse(null) },
                onSelectCourse = onSelectCourse,
                onRefresh = { onRefreshCourse(course.instanceId, course.courseId) },
                onDownloadFile = onDownloadFile,
                onOpenUrl = onOpenUrl,
            )
        } else {
            CoursesListView(
                state = state,
                isWide = isWide,
                contentBottomPadding = contentBottomPadding,
                instanceById = instanceById,
                filteredCourses = filteredCourses,
                listState = listState,
                onSearchQueryChange = onSearchQueryChange,
                onSelectCourse = onSelectCourse,
                onOpenMoodleLogin = onOpenMoodleLogin,
                onRefreshAll = onRefreshAll,
                onOpenDeadlines = onOpenDeadlines,
                onOpenUrl = onOpenUrl,
            )
        }
    }
}

@Composable
private fun CoursesListView(
    state: PolslHubUiState,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    instanceById: Map<String, MoodleInstance>,
    filteredCourses: List<MoodleCourse>,
    listState: LazyListState,
    onSearchQueryChange: (String) -> Unit,
    onSelectCourse: (MoodleCourse?) -> Unit,
    onOpenMoodleLogin: () -> Unit,
    onRefreshAll: () -> Unit,
    onOpenDeadlines: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columnCount = when {
            !isWide -> 1
            maxWidth >= 900.dp -> 3
            else -> 2
        }
        val courseRows = remember(filteredCourses, columnCount) {
            if (columnCount <= 1) emptyList() else filteredCourses.chunked(columnCount)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = if (isWide) 24.dp else 16.dp,
                end = if (isWide) 24.dp else 16.dp,
                top = 12.dp,
                bottom = contentBottomPadding.calculateBottomPadding() + 18.dp,
            ),
            verticalArrangement = if (isWide) Arrangement.spacedBy(12.dp) else Arrangement.Top,
        ) {
            if (!isWide) item(key = "phone_header") {
                LargeTitleHeader(
                    eyebrow = "MOODLE",
                    title = "Kursy",
                    subtitle = if (state.moodleInstances.isEmpty()) {
                        "Brak połączonych wydziałów"
                    } else {
                        kursyCountLabel(state.moodleCourses.size)
                    },
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp),
                )
            }
            if (isWide) item {
                GlassHeader(
                    eyebrow = "MOODLE",
                    title = "Kursy",
                    subtitle = if (state.moodleInstances.isEmpty()) {
                        "Brak połączonych wydziałów"
                    } else {
                        "Kursów: ${state.moodleCourses.size}"
                    },
                ) {
                    // Phone refreshes via pull-to-refresh.
                    if (isWide) {
                        GlassIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = "Odśwież kursy",
                            onClick = onRefreshAll,
                            isLoading = state.isSyncing,
                        )
                    }
                }
            }

            item(key = "courses_deadlines_switch") {
                CoursesDeadlinesSwitch(
                    showDeadlines = false,
                    onSelect = { toDeadlines -> if (toDeadlines) onOpenDeadlines() },
                    isWide = isWide,
                    modifier = Modifier.padding(bottom = if (isWide) 0.dp else 12.dp),
                )
            }

            if (state.moodleInstances.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.School,
                        title = "Połącz wydział Moodle",
                        message = "Zaloguj się do swojego wydziału na platforma.polsl.pl, aby przeglądać kursy, sekcje oraz pobierać wykłady i zadania.",
                        actionLabel = "Dodaj wydział Moodle",
                        onAction = onOpenMoodleLogin,
                        modifier = Modifier.fillParentMaxHeight(0.62f),
                    )
                }
            } else {
                item {
                    SubtleSearchField(
                        query = state.courseSearchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = "Szukaj kursu lub wydziału...",
                        modifier = Modifier.padding(bottom = if (isWide) 0.dp else 8.dp),
                    )
                }

                if (filteredCourses.isEmpty() && state.moodleCourses.isEmpty() && state.isSyncing) {
                    item { SkeletonCardList(count = 5) }
                } else if (filteredCourses.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Outlined.Book,
                            title = "Brak pasujących kursów",
                            message = "Spróbuj innej frazy wyszukiwania lub odśwież listę kursów.",
                            modifier = Modifier.fillParentMaxHeight(0.55f),
                        )
                    }
                } else if (columnCount <= 1) {
                    itemsIndexed(filteredCourses, key = { _, c -> c.id }) { idx, course ->
                        PhoneCourseRow(
                            course = course,
                            webUrl = courseWebUrl(instanceById[course.instanceId]?.baseUrl, course.courseId),
                            showDivider = idx < filteredCourses.lastIndex,
                            onSelectCourse = onSelectCourse,
                            onOpenUrl = onOpenUrl,
                        )
                    }
                } else {
                    items(
                        items = courseRows,
                        key = { row -> row.joinToString("_") { it.id } },
                    ) { rowCourses ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowCourses.forEach { course ->
                                CourseDirectoryGridCard(
                                    course = course,
                                    instanceDisplayName = instanceById[course.instanceId]?.displayName,
                                    onClick = { onSelectCourse(course) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }
                            repeat(columnCount - rowCourses.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * "Kursy | Terminy" switch below the header of both screens. Desktop keeps the segmented pill bar,
 * phone gets a quiet two-segment text toggle.
 */
@Composable
fun CoursesDeadlinesSwitch(
    showDeadlines: Boolean,
    onSelect: (showDeadlines: Boolean) -> Unit,
    isWide: Boolean,
    modifier: Modifier = Modifier,
) {
    SubtleSegmentSwitch(
        options = listOf(false to "Kursy", true to "Terminy"),
        selected = showDeadlines,
        onSelect = onSelect,
        modifier = if (isWide) modifier else modifier.padding(horizontal = 4.dp),
    )
}

internal fun kursyCountLabel(n: Int): String = when {
    n == 1 -> "1 kurs"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "$n kursy"
    else -> "$n kursów"
}

internal fun courseWebUrl(baseUrl: String?, courseId: Long): String? =
    baseUrl?.trimEnd('/')
        ?.takeIf { it.startsWith("https://platforma.polsl.pl/") }
        ?.let { "$it/course/view.php?id=$courseId" }

/** Light phone course row: name, short code, hidden tag, chevron; long-press for actions. */
@Composable
private fun PhoneCourseRow(
    course: MoodleCourse,
    webUrl: String?,
    showDivider: Boolean,
    onSelectCourse: (MoodleCourse) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val colors = LocalPolslColors.current
    val clipboard = LocalClipboardManager.current
    val actions = remember(course.id, webUrl) {
        buildList {
            add(LongPressAction("Otwórz kurs", Icons.Outlined.FolderOpen, onClick = { onSelectCourse(course) }))
            if (webUrl != null) {
                add(LongPressAction("Otwórz w Moodle", Icons.AutoMirrored.Outlined.OpenInNew, onClick = { onOpenUrl(webUrl) }))
                add(LongPressAction("Kopiuj link", Icons.Outlined.ContentCopy, onClick = { clipboard.setText(AnnotatedString(webUrl)) }))
            }
        }
    }
    LongPressMenuBox(
        actions = actions,
        onClick = { onSelectCourse(course) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = course.fullName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${course.shortName} · ${course.instanceId.uppercase()}",
                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textTertiary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!course.visible) TypeTag("Ukryty", colors.textTertiary)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    if (showDivider) HairlineDivider(modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun CourseDirectoryGridCard(
    course: MoodleCourse,
    instanceDisplayName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val arrowAlpha by animateFloatAsState(
        targetValue = if (isHovered) 1f else 0.45f,
        animationSpec = tween(durationMillis = 140),
        label = "course_card_arrow",
    )

    GlassCard(
        modifier = modifier.hoverable(interactionSource),
        tint = if (isHovered) colors.surfaceElevated else colors.surfaceCard,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                GlassBadge(
                    text = course.instanceId.uppercase(),
                    backgroundColor = colors.accentCoral.copy(alpha = if (colors.isLight) 0.14f else 0.28f),
                    textColor = if (colors.isLight) colors.accentCoral else colors.textPrimary,
                )
                if (!course.visible) {
                    GlassBadge(text = "Ukryty")
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (isHovered) colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.26f) else colors.glassSubtleTint)
                    .graphicsLayer { alpha = arrowAlpha },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    tint = if (isHovered) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = course.fullName,
            style = MaterialTheme.typography.titleMedium.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = buildString {
                append(course.shortName)
                instanceDisplayName?.takeIf { it.isNotBlank() }?.let {
                    append(" · ")
                    append(it)
                }
            },
            style = MaterialTheme.typography.labelMedium.copy(color = colors.textTertiary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseDetailView(
    course: MoodleCourse,
    allCourses: List<MoodleCourse>,
    instanceDisplayName: String,
    instanceBaseUrl: String?,
    modules: List<MoodleModule>,
    modulesObserved: Boolean,
    isLoading: Boolean,
    downloadingIds: Set<String>,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onBack: () -> Unit,
    onSelectCourse: (MoodleCourse?) -> Unit,
    onRefresh: () -> Unit,
    onDownloadFile: (MoodleModule) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val colors = LocalPolslColors.current
    val sections = remember(modules) {
        modules.groupBy { it.sectionPosition to it.sectionName }
            .toList()
            .sortedBy { it.first.first }
    }

    // The ViewModel publishes state in several steps (key -> empty modules -> loading flag -> modules).
    // Treat "empty and not yet settled" as loading so the empty state never flashes before content.
    var settledEmpty by remember(course.id) { mutableStateOf(false) }
    LaunchedEffect(course.id, isLoading, modulesObserved, modules.isEmpty()) {
        if (!isLoading && modulesObserved && modules.isEmpty()) {
            delay(350)
            settledEmpty = true
        } else {
            settledEmpty = false
        }
    }
    val phase = when {
        modules.isNotEmpty() -> 2
        !settledEmpty -> 0
        else -> 1
    }
    // Cached course (content present on first frame) appears instantly; otherwise fade in once.
    val startedWithContent = remember(course.id) { modules.isNotEmpty() }
    val fadeAlpha by animateFloatAsState(
        targetValue = if (phase == 2) 1f else 0f,
        animationSpec = tween(260),
        label = "course_content_alpha",
    )
    val sectionAlpha = if (startedWithContent) 1f else fadeAlpha

    val courseSections = rememberPersistedSections("course_sections_${course.id}")
    var collapsedSectionKeys by courseSections.collapsedSet()
    var switcherExpanded by remember(course.id) { mutableStateOf(false) }

    val courseWebUrl = remember(instanceBaseUrl, course.courseId) {
        instanceBaseUrl?.trimEnd('/')
            ?.takeIf { it.startsWith("https://platforma.polsl.pl/") }
            ?.let { "$it/course/view.php?id=${course.courseId}" }
    }

    if (!isWide && switcherExpanded) {
        CourseSwitcherSheet(
            currentCourse = course,
            allCourses = allCourses,
            onDismiss = { switcherExpanded = false },
            onSelectCourse = onSelectCourse,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = if (isWide) 24.dp else 16.dp,
            end = if (isWide) 24.dp else 16.dp,
            top = 12.dp,
            bottom = contentBottomPadding.calculateBottomPadding() + 18.dp,
        ),
        verticalArrangement = if (isWide) Arrangement.spacedBy(12.dp) else Arrangement.Top,
    ) {
        if (isWide) item {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isWide) {
                        GlassPill(
                            onClick = onBack,
                            tint = colors.surfaceElevated,
                            strongBorder = true,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Wszystkie kursy",
                                style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary),
                                maxLines = 1,
                            )
                        }
                    }

                    if (isWide && allCourses.size > 1) {
                        CourseQuickSwitcher(
                            currentCourse = course,
                            allCourses = allCourses,
                            expanded = switcherExpanded,
                            onExpandedChange = { switcherExpanded = it },
                            onSelectCourse = onSelectCourse,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (courseWebUrl != null && isWide) {
                        GlassPill(
                            onClick = { onOpenUrl(courseWebUrl) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                            if (isWide) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Otwórz w Moodle",
                                    style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    // Phone refreshes the open course via pull-to-refresh.
                    if (isWide) {
                        GlassIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = "Odśwież materiały kursu",
                            onClick = onRefresh,
                            isLoading = isLoading,
                        )
                    }
                }
            }
        }

        if (!isWide) item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp, end = 12.dp + LocalCompactTopEndReserve.current, top = 0.dp, bottom = 6.dp)) {
                Text(
                    text = "${course.instanceId.uppercase()} · ${course.shortName}".uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.accent,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                PhoneCourseTitle(
                    title = course.fullName,
                    onSwitch = if (allCourses.size > 1) ({ switcherExpanded = true }) else null,
                )
                Text(
                    text = instanceDisplayName,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary, fontSize = 13.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (courseWebUrl != null) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accent.copy(alpha = if (colors.isLight) 0.10f else 0.18f))
                            .interactiveClick { onOpenUrl(courseWebUrl) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Otwórz w Moodle",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = colors.accent,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
            // Phone: back is the floating glass button hosted by App (keeps the title clear of it).
            Spacer(modifier = Modifier.width(40.dp))
            }
        }

        if (isWide) item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                tint = colors.surfaceElevated,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GlassBadge(
                        text = course.instanceId.uppercase(),
                        backgroundColor = colors.accentCoral.copy(alpha = if (colors.isLight) 0.14f else 0.28f),
                        textColor = if (colors.isLight) colors.accentCoral else colors.textPrimary,
                    )
                    GlassBadge(text = course.shortName)
                    Text(
                        text = instanceDisplayName,
                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textTertiary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = course.fullName,
                    style = MaterialTheme.typography.headlineMedium.copy(color = colors.textPrimary),
                )
            }
        }

        if (phase != 2) {
            item(key = "course_body_state") {
                Crossfade(targetState = phase, animationSpec = tween(200), label = "course_body_phase") { p ->
                    if (p == 0) {
                        SkeletonCardList(count = 4)
                    } else {
                        EmptyState(
                            icon = Icons.Outlined.FolderOpen,
                            title = "Brak zapisanych materiałów",
                            message = "Kliknij przycisk poniżej, aby pobrać sekcje i pliki z platformy Moodle.",
                            actionLabel = "Pobierz materiały",
                            onAction = onRefresh,
                            modifier = Modifier.fillParentMaxHeight(0.55f),
                        )
                    }
                }
            }
        } else if (!isWide) {
            sections.forEach { (sectionKey, sectionModules) ->
                val secId = "${sectionKey.first}_${sectionKey.second}"
                val isExpanded = secId !in collapsedSectionKeys
                val toggle = {
                    collapsedSectionKeys = if (isExpanded) collapsedSectionKeys + secId else collapsedSectionKeys - secId
                }
                item(key = "psec_$secId") {
                    PhoneSectionHeader(
                        modifier = Modifier.graphicsLayer { alpha = sectionAlpha },
                        sectionName = sectionKey.second,
                        activityCount = sectionModules.count { it.modType != MoodleRepository.MOD_TYPE_SECTION_SUMMARY },
                        isExpanded = isExpanded,
                        onToggle = toggle,
                    )
                }
                if (isExpanded) {
                    items(sectionModules, key = { "pmod_${it.id}" }) { mod ->
                        Column(modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = sectionAlpha }) {
                            HairlineDivider(modifier = Modifier.padding(horizontal = 4.dp))
                            ModuleContentRow(
                                mod = mod,
                                downloadingIds = downloadingIds,
                                horizontalPadding = 4.dp,
                                phone = true,
                                onDownloadFile = onDownloadFile,
                                onOpenUrl = onOpenUrl,
                            )
                        }
                    }
                }
            }
        } else {
            items(sections, key = { (sectionKey, _) -> "sec_${sectionKey.first}_${sectionKey.second}" }) { (sectionKey, sectionModules) ->
                val secId = "${sectionKey.first}_${sectionKey.second}"
                val isExpanded = secId !in collapsedSectionKeys
                CourseSectionAccordionCard(
                    modifier = Modifier.graphicsLayer { alpha = sectionAlpha },
                    sectionName = sectionKey.second,
                    modules = sectionModules,
                    isExpanded = isExpanded,
                    downloadingIds = downloadingIds,
                    onToggle = {
                        collapsedSectionKeys = if (isExpanded) {
                            collapsedSectionKeys + secId
                        } else {
                            collapsedSectionKeys - secId
                        }
                    },
                    onDownloadFile = onDownloadFile,
                    onOpenUrl = onOpenUrl,
                )
            }
        }
    }
}

@Composable
private fun CourseQuickSwitcher(
    currentCourse: MoodleCourse,
    allCourses: List<MoodleCourse>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelectCourse: (MoodleCourse) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val currentKey = PolslHubViewModel.courseKey(currentCourse.instanceId, currentCourse.courseId)

    Box(modifier = modifier) {
        GlassPill(
            onClick = { onExpandedChange(true) },
            tint = colors.surfaceCard,
            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
        ) {
            Text(
                text = currentCourse.fullName,
                style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 260.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            val chevron by animateFloatAsState(if (expanded) 180f else 0f, tween(180), label = "course_switch_chevron")
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = "Przełącz kurs",
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = chevron },
            )
        }

        // Same look as the plan picker (rounded sheet, section label, highlighted rows) on phone and desktop.
        val fade = rememberOverlayFade(expanded)
        val menuShape = RoundedCornerShape(22.dp)
        DropdownMenu(
            expanded = fade.expanded,
            onDismissRequest = { onExpandedChange(false) },
            containerColor = overlayContainerColor(),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            shape = menuShape,
            modifier = Modifier.overlayCard(menuShape, fade.alpha),
            offset = DpOffset(0.dp, 6.dp),
        ) {
            Column(
                modifier = Modifier.width(330.dp).padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "KURSY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.textTertiary,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = Modifier.padding(start = 10.dp, top = 2.dp, bottom = 4.dp),
                )
                allCourses.forEach { itemCourse ->
                    val itemKey = PolslHubViewModel.courseKey(itemCourse.instanceId, itemCourse.courseId)
                    val isSelected = itemKey == currentKey
                    CourseSwitcherRow(course = itemCourse, selected = isSelected) {
                        onExpandedChange(false)
                        if (!isSelected) onSelectCourse(itemCourse)
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CourseSwitcherSheet(
    currentCourse: MoodleCourse,
    allCourses: List<MoodleCourse>,
    onDismiss: () -> Unit,
    onSelectCourse: (MoodleCourse) -> Unit,
) {
    val colors = LocalPolslColors.current
    val currentKey = PolslHubViewModel.courseKey(currentCourse.instanceId, currentCourse.courseId)
    OverlayModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Zmień kurs",
            style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(allCourses, key = { PolslHubViewModel.courseKey(it.instanceId, it.courseId) }) { c ->
                val selected = PolslHubViewModel.courseKey(c.instanceId, c.courseId) == currentKey
                CourseSwitcherRow(course = c, selected = selected) {
                    onDismiss()
                    if (!selected) onSelectCourse(c)
                }
            }
        }
    }
}

@Composable
private fun CourseSwitcherRow(course: MoodleCourse, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.accent.copy(alpha = if (colors.isLight) 0.10f else 0.16f) else Color.Transparent)
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (selected) colors.accent else colors.glassSubtleTint)
                .border(0.75.dp, if (selected) Color.Transparent else colors.borderTop, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.School,
                contentDescription = null,
                tint = if (selected) colors.onAccent else colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = course.fullName,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${course.shortName} · ${course.instanceId.uppercase()}",
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Outlined.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun CourseSectionAccordionCard(
    sectionName: String,
    modules: List<MoodleModule>,
    isExpanded: Boolean,
    downloadingIds: Set<String>,
    onToggle: () -> Unit,
    onDownloadFile: (MoodleModule) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val activityCount = modules.count { it.modType != MoodleRepository.MOD_TYPE_SECTION_SUMMARY }
    val chevronAngle by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "course_section_chevron",
    )

    GlassGroupCard(
        modifier = modifier.fillMaxWidth(),
        tint = colors.surfaceCard,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .interactiveClick(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(colors.glassSubtleTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = if (isExpanded) "Zwiń sekcję" else "Rozwiń sekcję",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = chevronAngle },
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.accentAmber),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = sectionName,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (activityCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                GlassBadge(text = "$activityCount")
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(animationSpec = tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(160)),
            exit = shrinkVertically(animationSpec = tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(110)),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                modules.forEach { mod ->
                    HairlineDivider()
                    ModuleContentRow(
                        mod = mod,
                        downloadingIds = downloadingIds,
                        horizontalPadding = 16.dp,
                        onDownloadFile = onDownloadFile,
                        onOpenUrl = onOpenUrl,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModuleContentRow(
    mod: MoodleModule,
    downloadingIds: Set<String>,
    horizontalPadding: Dp,
    onDownloadFile: (MoodleModule) -> Unit,
    onOpenUrl: (String) -> Unit,
    phone: Boolean = false,
) {
    when {
        mod.modType == MoodleRepository.MOD_TYPE_SECTION_SUMMARY -> {
            val summaryHtml = mod.description.orEmpty()
            if (summaryHtml.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding + 2.dp, vertical = 14.dp),
                ) {
                    MoodleRichContent(html = summaryHtml, onOpenUrl = onOpenUrl)
                }
            }
        }

        mod.modType.equals("label", ignoreCase = true) -> {
            val labelHtml = mod.description?.takeIf { it.isNotBlank() } ?: mod.moduleName
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding + 2.dp, vertical = 12.dp),
            ) {
                MoodleRichContent(html = labelHtml, onOpenUrl = onOpenUrl)
            }
        }

        else -> ModuleFlatRow(
            module = mod,
            isDownloading = mod.id in downloadingIds,
            horizontalPadding = horizontalPadding,
            onDownload = { onDownloadFile(mod) },
            onOpenUrl = onOpenUrl,
            phone = phone,
        )
    }
}

/** Phone section header: bold title, count, chevron; no card. */
@Composable
private fun PhoneSectionHeader(
    sectionName: String,
    activityCount: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .clip(RoundedCornerShape(10.dp))
            .interactiveClick(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = sectionName,
            style = MaterialTheme.typography.titleMedium.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            ),
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (activityCount > 0) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$activityCount",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = colors.textTertiary,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = if (isExpanded) "Zwiń sekcję" else "Rozwiń sekcję",
            tint = colors.textTertiary,
            modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = if (isExpanded) 0f else -90f },
        )
    }
}

private data class ModuleTypeVisual(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
)

private fun moodleModuleVisual(
    modType: String,
    mimeType: String?,
    fileName: String?,
    colors: PolslColors,
): ModuleTypeVisual {
    val normType = modType.trim().lowercase()
    val isPdf = mimeType?.contains("pdf", ignoreCase = true) == true ||
        fileName?.endsWith(".pdf", ignoreCase = true) == true
    return when (normType) {
        "resource" -> if (isPdf) {
            ModuleTypeVisual("PDF", Icons.Outlined.PictureAsPdf, colors.accentRose)
        } else {
            ModuleTypeVisual("Plik", Icons.Outlined.Description, colors.accentCoral)
        }
        "assign" -> ModuleTypeVisual("Zadanie", Icons.AutoMirrored.Outlined.Assignment, colors.accentAmber)
        "url" -> ModuleTypeVisual("Link", Icons.Outlined.Link, colors.accentBlue)
        "forum" -> ModuleTypeVisual("Forum", Icons.Outlined.Forum, colors.accentEmerald)
        "quiz" -> ModuleTypeVisual("Quiz", Icons.Outlined.Quiz, colors.accent)
        "folder" -> ModuleTypeVisual("Folder", Icons.Outlined.FolderOpen, colors.accentCoral)
        "page" -> ModuleTypeVisual("Strona", Icons.AutoMirrored.Outlined.Article, colors.accentBlue)
        "book" -> ModuleTypeVisual("Książka", Icons.AutoMirrored.Outlined.MenuBook, colors.accent)
        "choice", "feedback" -> ModuleTypeVisual("Ankieta", Icons.Outlined.Poll, colors.accentEmerald)
        "lti" -> ModuleTypeVisual("Narzędzie", Icons.Outlined.Extension, colors.accent)
        else -> ModuleTypeVisual("Materiał", Icons.Outlined.Book, colors.accent)
    }
}

/** "Pobierz" action for a Moodle file (saves to Downloads); [ModuleFlatRow]'s `onDownload` is the "Otwórz plik" action. */
val LocalModuleFileSave = androidx.compose.runtime.staticCompositionLocalOf<(MoodleModule) -> Unit> { {} }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModuleFlatRow(
    module: MoodleModule,
    isDownloading: Boolean,
    horizontalPadding: Dp,
    onDownload: () -> Unit,
    onOpenUrl: (String) -> Unit,
    phone: Boolean = false,
    wideHover: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val clipboard = LocalClipboardManager.current
    val saveFile = LocalModuleFileSave.current
    val hasFile = !module.fileUrl.isNullOrBlank()
    val sizeLabel = DateTimeFormatters.formatFileSize(module.fileSize)
    val safeUrl = module.url?.takeIf { it.startsWith("https://platforma.polsl.pl/") }
    val visual = moodleModuleVisual(module.modType, module.mimeType, module.fileName, colors)

    val rowContent: @Composable () -> Unit = {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (wideHover) {
                    Modifier.wideHoverRow(
                        enabled = true,
                        showHandCursor = safeUrl != null || hasFile,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = horizontalPadding, vertical = 11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = visual.icon,
            contentDescription = visual.label,
            tint = visual.tint,
            modifier = Modifier.padding(top = 1.dp).size(22.dp),
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = module.moduleName,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TypeTag(visual.label, visual.tint, modifier = Modifier.align(Alignment.CenterVertically))
                sizeLabel?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = colors.textTertiary,
                            fontFeatureSettings = "tnum",
                        ),
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
                module.fileName?.takeIf { it.isNotBlank() && it != module.moduleName }?.let { fname ->
                    Text(
                        text = fname,
                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textTertiary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
            module.description?.takeIf { it.isNotBlank() }?.let { desc ->
                Spacer(modifier = Modifier.height(8.dp))
                MoodleRichContent(
                    html = desc,
                    onOpenUrl = onOpenUrl,
                )
            }
        }

        if (phone && hasFile) {
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.glassSubtleTint)
                        .interactiveClick(enabled = !isDownloading, onClick = onDownload),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileOpen,
                        contentDescription = "Otwórz plik",
                        tint = colors.textSecondary.copy(alpha = if (isDownloading) 0.4f else 1f),
                        modifier = Modifier.size(19.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.glassSubtleTint)
                        .interactiveClick(enabled = !isDownloading, onClick = { saveFile(module) }),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = colors.accent,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = "Pobierz do folderu Pobrane",
                            tint = colors.accent,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        } else if (!phone && (hasFile || safeUrl != null)) {
            Spacer(modifier = Modifier.width(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasFile) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .interactiveClick(enabled = !isDownloading, onClick = onDownload),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileOpen,
                            contentDescription = "Otwórz plik",
                            tint = colors.textSecondary.copy(alpha = if (isDownloading) 0.4f else 1f),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .interactiveClick(enabled = !isDownloading, onClick = { saveFile(module) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = colors.accent,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = "Pobierz do folderu Pobrane",
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                if (safeUrl != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .interactiveClick { onOpenUrl(safeUrl) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Otwórz stronę w Moodle",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
    }

    if (phone || wideHover) {
        val actions = remember(safeUrl, hasFile, module.id, saveFile) {
            buildList {
                if (safeUrl != null) {
                    add(LongPressAction("Otwórz w przeglądarce", Icons.AutoMirrored.Outlined.OpenInNew, onClick = { onOpenUrl(safeUrl) }))
                    add(LongPressAction("Kopiuj link", Icons.Outlined.ContentCopy, onClick = { clipboard.setText(AnnotatedString(safeUrl)) }))
                }
                if (hasFile) {
                    add(LongPressAction("Otwórz plik", Icons.Outlined.FileOpen, onClick = onDownload))
                    add(LongPressAction("Pobierz do folderu Pobrane", Icons.Outlined.Download, onClick = { saveFile(module) }))
                }
            }
        }
        LongPressMenuBox(
            actions = actions,
            onClick = { if (safeUrl != null) onOpenUrl(safeUrl) else if (hasFile) onDownload() },
            shape = RoundedCornerShape(10.dp),
        ) { rowContent() }
    } else {
        rowContent()
    }
}

/**
 * Phone course title. The switcher chevron is inline content glued to the last word, so it follows
 * the text when the title wraps. A title too long for three lines is shortened by hand, because the
 * built-in ellipsis would cut the chevron off.
 */
@Composable
private fun PhoneCourseTitle(title: String, onSwitch: (() -> Unit)?) {
    val colors = LocalPolslColors.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        var shownLength by remember(title, maxWidth) { mutableStateOf(title.length) }
        val text = buildAnnotatedString {
            if (shownLength < title.length) {
                append(title.take(shownLength).trimEnd())
                append('…')
            } else {
                append(title)
            }
            if (onSwitch != null) {
                append('\u2060') // word joiner: no line break between the last word and the chevron
                appendInlineContent(SwitcherChevronId, " ")
            }
        }
        val inline = mapOf(
            SwitcherChevronId to InlineTextContent(
                Placeholder(28.sp, 24.sp, PlaceholderVerticalAlign.TextCenter),
            ) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Zmień kurs",
                    tint = colors.textTertiary,
                    modifier = Modifier.fillMaxSize().padding(start = 4.dp),
                )
            },
        )
        Text(
            text = text,
            inlineContent = inline,
            style = MaterialTheme.typography.headlineMedium.copy(
                color = colors.textPrimary,
                fontSize = 24.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
            ),
            maxLines = 3,
            overflow = if (onSwitch != null) TextOverflow.Clip else TextOverflow.Ellipsis,
            onTextLayout = { layout ->
                if (onSwitch != null && layout.hasVisualOverflow && shownLength > 0) {
                    val visibleEnd = layout.getLineEnd(layout.lineCount - 1, visibleEnd = true)
                    shownLength = (minOf(visibleEnd, shownLength) - 3).coerceAtLeast(0)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onSwitch != null) {
                        Modifier.clip(RoundedCornerShape(10.dp)).interactiveClick(onClick = onSwitch)
                    } else {
                        Modifier
                    },
                ),
        )
    }
}

private const val SwitcherChevronId = "course-switcher"
