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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import pl.polslhub.ui.components.GlassEmptyState
import pl.polslhub.ui.components.GlassFinderField
import pl.polslhub.ui.components.GlassGroupCard
import pl.polslhub.ui.components.GlassHeader
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.MoodleRichContent
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslColors
import pl.polslhub.ui.util.DateTimeFormatters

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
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
                )
            }

            if (state.moodleInstances.isEmpty()) {
                item {
                    GlassEmptyState(
                        icon = Icons.Outlined.School,
                        title = "Połącz wydział Moodle",
                        message = "Zaloguj się do swojego wydziału na platforma.polsl.pl, aby przeglądać kursy, sekcje oraz pobierać wykłady i zadania.",
                        actionLabel = "Dodaj wydział Moodle",
                        onAction = onOpenMoodleLogin,
                    )
                }
            } else {
                item {
                    GlassFinderField(
                        query = state.courseSearchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = "Szukaj kursu lub wydziału...",
                    )
                }

                if (filteredCourses.isEmpty() && state.moodleCourses.isEmpty() && state.isSyncing) {
                    item { SkeletonCardList(count = 5) }
                } else if (filteredCourses.isEmpty()) {
                    item {
                        GlassEmptyState(
                            icon = Icons.Outlined.Book,
                            title = "Brak pasujących kursów",
                            message = "Spróbuj innej frazy wyszukiwania lub odśwież listę kursów.",
                        )
                    }
                } else if (columnCount <= 1) {
                    item(key = "phone_courses_list") {
                        CourseListGroupCard(
                            courses = filteredCourses,
                            onSelectCourse = onSelectCourse,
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
 * Segmented "Kursy | Terminy" tab row shown right below the header of both screens, styled like the
 * Grades tab row (same [SegmentedPillBar], compact on phone).
 */
@Composable
fun CoursesDeadlinesSwitch(
    showDeadlines: Boolean,
    onSelect: (showDeadlines: Boolean) -> Unit,
    isWide: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth()) {
        SegmentedPillBar(
            options = listOf(false to "Kursy", true to "Terminy"),
            selected = showDeadlines,
            onSelect = onSelect,
            compact = !isWide,
        )
    }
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

@Composable
private fun CourseListGroupCard(
    courses: List<MoodleCourse>,
    onSelectCourse: (MoodleCourse) -> Unit,
) {
    val colors = LocalPolslColors.current
    GlassGroupCard(
        modifier = Modifier.fillMaxWidth(),
        tint = colors.surfaceCard,
    ) {
        courses.forEachIndexed { idx, course ->
            if (idx > 0) {
                HairlineDivider()
            }
            val subtitle = buildString {
                append(course.shortName)
                append(" · ")
                append(course.instanceId.uppercase())
                if (!course.visible) append(" · Ukryty")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .interactiveClick { onSelectCourse(course) }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = course.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = colors.textTertiary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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

    var collapsedSectionKeys by remember(course.id) { mutableStateOf(emptySet<String>()) }
    var switcherExpanded by remember(course.id) { mutableStateOf(false) }

    val courseWebUrl = remember(instanceBaseUrl, course.courseId) {
        instanceBaseUrl?.trimEnd('/')
            ?.takeIf { it.startsWith("https://platforma.polsl.pl/") }
            ?.let { "$it/course/view.php?id=${course.courseId}" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = if (isWide) 24.dp else 16.dp,
            end = if (isWide) 24.dp else 16.dp,
            top = 12.dp,
            bottom = contentBottomPadding.calculateBottomPadding() + 18.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = if (!isWide) LocalCompactTopEndReserve.current else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                    if (courseWebUrl != null) {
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

        if (!isWide && allCourses.size > 1) {
            item {
                CourseQuickSwitcher(
                    currentCourse = course,
                    allCourses = allCourses,
                    expanded = switcherExpanded,
                    onExpandedChange = { switcherExpanded = it },
                    onSelectCourse = onSelectCourse,
                )
            }
        }

        item {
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
                        GlassEmptyState(
                            icon = Icons.Outlined.FolderOpen,
                            title = "Brak zapisanych materiałów",
                            message = "Kliknij przycisk poniżej, aby pobrać sekcje i pliki z platformy Moodle.",
                            actionLabel = "Pobierz materiały",
                            onAction = onRefresh,
                        )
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
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            containerColor = colors.dialogSurface,
            shape = RoundedCornerShape(22.dp),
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
                    when {
                        mod.modType == MoodleRepository.MOD_TYPE_SECTION_SUMMARY -> {
                            val summaryHtml = mod.description.orEmpty()
                            if (summaryHtml.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                ) {
                                    MoodleRichContent(
                                        html = summaryHtml,
                                        onOpenUrl = onOpenUrl,
                                    )
                                }
                            }
                        }

                        mod.modType.equals("label", ignoreCase = true) -> {
                            val labelHtml = mod.description?.takeIf { it.isNotBlank() } ?: mod.moduleName
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                            ) {
                                MoodleRichContent(
                                    html = labelHtml,
                                    onOpenUrl = onOpenUrl,
                                )
                            }
                        }

                        else -> {
                            ModuleFlatRow(
                                module = mod,
                                isDownloading = mod.id in downloadingIds,
                                onDownload = { onDownloadFile(mod) },
                                onOpenUrl = onOpenUrl,
                            )
                        }
                    }
                }
            }
        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleFlatRow(
    module: MoodleModule,
    isDownloading: Boolean,
    onDownload: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val colors = LocalPolslColors.current
    val hasFile = !module.fileUrl.isNullOrBlank()
    val sizeLabel = DateTimeFormatters.formatFileSize(module.fileSize)
    val safeUrl = module.url?.takeIf { it.startsWith("https://platforma.polsl.pl/") }
    val visual = moodleModuleVisual(module.modType, module.mimeType, module.fileName, colors)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(visual.tint.copy(alpha = if (colors.isLight) 0.12f else 0.20f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = visual.label,
                tint = visual.tint,
                modifier = Modifier.size(18.dp),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = module.moduleName,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                GlassBadge(
                    text = visual.label,
                    backgroundColor = visual.tint.copy(alpha = if (colors.isLight) 0.12f else 0.22f),
                    textColor = if (colors.isLight) visual.tint else colors.textPrimary,
                )
                sizeLabel?.let { GlassBadge(text = it) }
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

        if (hasFile || safeUrl != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasFile) {
                    GlassPill(
                        onClick = if (isDownloading) null else onDownload,
                        tint = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.28f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = if (colors.isLight) Color.White else colors.textPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = "Pobierz plik",
                                tint = if (colors.isLight) Color.White else colors.textPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isDownloading) "..." else "Pobierz",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (colors.isLight) Color.White else colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                        )
                    }
                }
                if (safeUrl != null) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.glassSubtleTint)
                            .border(0.75.dp, colors.borderTop, CircleShape)
                            .interactiveClick { onOpenUrl(safeUrl) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "Otwórz w Moodle",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}
