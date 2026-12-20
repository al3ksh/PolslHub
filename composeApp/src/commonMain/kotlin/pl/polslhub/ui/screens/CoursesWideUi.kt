package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import pl.polslhub.model.MoodleCourse
import pl.polslhub.model.MoodleInstance
import pl.polslhub.model.MoodleModule
import pl.polslhub.moodle.MoodleRepository
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.ui.components.ActiveTextFieldTracker
import pl.polslhub.ui.components.EmptyState
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.SkeletonCardList
import pl.polslhub.ui.components.TypeTag
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.components.lightRow
import pl.polslhub.ui.util.rememberPersistedSections
import pl.polslhub.ui.theme.LocalPolslColors

/**
 * Wide-screen master-detail layout for Kursy (item 11): course list on the left with hairline
 * dividers and left accent bar on the selected item, course details and flat sections/tables
 * on the right.
 */
@Composable
internal fun WideCoursesMasterDetail(
    state: PolslHubUiState,
    instanceById: Map<String, MoodleInstance>,
    filteredCourses: List<MoodleCourse>,
    selectedCourse: MoodleCourse?,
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
    val colors = LocalPolslColors.current
    val activeCourse = selectedCourse ?: filteredCourses.firstOrNull()
    val activeKey = activeCourse?.let { PolslHubViewModel.courseKey(it.instanceId, it.courseId) }
    val activeInstance = activeCourse?.let { instanceById[it.instanceId] }
    val activeWebUrl = activeCourse?.let { courseWebUrl(activeInstance?.baseUrl, it.courseId) }
    val activeLoading = activeKey != null && activeKey in state.loadingCourseKeys

    // Ensure modules are observed/loaded automatically for the default-selected first course.
    LaunchedEffect(selectedCourse?.id, filteredCourses.firstOrNull()?.id) {
        if (selectedCourse == null) {
            filteredCourses.firstOrNull()?.let { onSelectCourse(it) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        val eyebrow = if (state.moodleInstances.isEmpty()) {
            "MOODLE"
        } else {
            "MOODLE · ${kursyCountLabel(state.moodleCourses.size).uppercase()}"
        }
        LargeTitleHeader(
            eyebrow = eyebrow,
            title = "Kursy",
            subtitle = if (state.moodleInstances.isEmpty()) "Brak połączonych wydziałów" else null,
            modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = 10.dp),
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activeWebUrl != null) {
                        WideHeaderButton(
                            label = "Otwórz w Moodle",
                            icon = Icons.AutoMirrored.Outlined.OpenInNew,
                            onClick = { onOpenUrl(activeWebUrl) },
                        )
                    }
                    WideHeaderIconButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = if (activeCourse != null) "Odśwież materiały kursu" else "Odśwież kursy",
                        isLoading = state.isSyncing || activeLoading,
                        onClick = {
                            if (activeCourse != null) {
                                onRefreshCourse(activeCourse.instanceId, activeCourse.courseId)
                            } else {
                                onRefreshAll()
                            }
                        },
                    )
                }
            },
        )

        Box(modifier = Modifier.padding(start = 28.dp, end = 28.dp, bottom = 12.dp)) {
            CoursesDeadlinesSwitch(
                showDeadlines = false,
                onSelect = { toDeadlines -> if (toDeadlines) onOpenDeadlines() },
                isWide = true,
            )
        }

        HairlineDivider()

        when {
            state.moodleInstances.isEmpty() -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Outlined.School,
                        title = "Połącz wydział Moodle",
                        message = "Zaloguj się do swojego wydziału na platforma.polsl.pl, aby przeglądać kursy, sekcje oraz pobierać wykłady i zadania.",
                        actionLabel = "Dodaj wydział Moodle",
                        onAction = onOpenMoodleLogin,
                    )
                }
            }

            state.moodleCourses.isEmpty() && state.isSyncing -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(28.dp)) {
                    SkeletonCardList(count = 5)
                }
            }

            else -> {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // Left master list
                    Column(modifier = Modifier.width(300.dp).fillMaxHeight()) {
                        WideCompactSearchField(
                            query = state.courseSearchQuery,
                            onQueryChange = onSearchQueryChange,
                            placeholder = "Szukaj kursu lub wydziału...",
                            modifier = Modifier.padding(start = 28.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                        )
                        HairlineDivider()
                        if (filteredCourses.isEmpty()) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                EmptyState(
                                    icon = Icons.Outlined.Book,
                                    title = "Brak pasujących kursów",
                                    message = "Spróbuj innej frazy wyszukiwania lub odśwież listę kursów.",
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentPadding = PaddingValues(
                                    bottom = contentBottomPadding.calculateBottomPadding() + 18.dp,
                                ),
                            ) {
                                items(filteredCourses, key = { it.id }) { course ->
                                    val isSelected = activeCourse?.id == course.id
                                    WideCourseMasterRow(
                                        course = course,
                                        selected = isSelected,
                                        webUrl = courseWebUrl(instanceById[course.instanceId]?.baseUrl, course.courseId),
                                        onSelect = { onSelectCourse(course) },
                                        onRefresh = { onRefreshCourse(course.instanceId, course.courseId) },
                                        onOpenUrl = onOpenUrl,
                                    )
                                }
                            }
                        }
                    }

                    // Vertical hairline separator
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(colors.divider))

                    // Right detail pane
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (activeCourse == null || activeKey == null) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                EmptyState(
                                    icon = Icons.Outlined.Book,
                                    title = "Wybierz kurs",
                                    message = "Kliknij kurs na liście po lewej, aby zobaczyć sekcje i materiały.",
                                )
                            }
                        } else {
                            WideCourseDetailPane(
                                course = activeCourse,
                                instanceDisplayName = activeInstance?.displayName ?: activeCourse.instanceId.uppercase(),
                                modules = state.modulesByCourseKey[activeKey].orEmpty(),
                                modulesObserved = activeKey in state.modulesByCourseKey,
                                isLoading = activeLoading,
                                downloadingIds = state.downloadingModuleIds,
                                contentBottomPadding = contentBottomPadding,
                                onRefresh = { onRefreshCourse(activeCourse.instanceId, activeCourse.courseId) },
                                onDownloadFile = onDownloadFile,
                                onOpenUrl = onOpenUrl,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WideCompactSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val fieldId = remember { Any().hashCode() }
    DisposableEffect(fieldId) {
        onDispose { ActiveTextFieldTracker.setFocused(fieldId, false) }
    }
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.inputFill)
            .border(1.dp, colors.divider, shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.textTertiary,
                        fontSize = 12.5.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = colors.textPrimary,
                    fontSize = 12.5.sp,
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { ActiveTextFieldTracker.setFocused(fieldId, it.isFocused) },
            )
        }
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Wyczyść",
                tint = colors.textSecondary,
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .interactiveClick { onQueryChange("") },
            )
        }
    }
}

@Composable
private fun WideCourseMasterRow(
    course: MoodleCourse,
    selected: Boolean,
    webUrl: String?,
    onSelect: () -> Unit,
    onRefresh: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val colors = LocalPolslColors.current
    val clipboard = LocalClipboardManager.current
    val actions = remember(course.id, webUrl) {
        buildList {
            add(LongPressAction("Odśwież materiały", Icons.Outlined.Refresh, onClick = onRefresh))
            if (webUrl != null) {
                add(LongPressAction("Otwórz w Moodle", Icons.AutoMirrored.Outlined.OpenInNew, onClick = { onOpenUrl(webUrl) }))
                add(LongPressAction("Kopiuj link", Icons.Outlined.ContentCopy, onClick = { clipboard.setText(AnnotatedString(webUrl)) }))
            }
        }
    }
    LongPressMenuBox(
        actions = actions,
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wideHoverRow(enabled = true, selected = selected, showHandCursor = true)
                .lightRow(hairline = true)
                .padding(start = 28.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
        ) {
            Text(
                text = course.fullName,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = if (selected) colors.accent else colors.textPrimary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 13.sp,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "${course.instanceId.uppercase()} · ${course.shortName}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.textTertiary,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!course.visible) TypeTag("Ukryty", colors.textTertiary, compact = true)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WideCourseDetailPane(
    course: MoodleCourse,
    instanceDisplayName: String,
    modules: List<MoodleModule>,
    modulesObserved: Boolean,
    isLoading: Boolean,
    downloadingIds: Set<String>,
    contentBottomPadding: PaddingValues,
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
    val courseSections = rememberPersistedSections("course_sections_${course.id}")
    var collapsedSectionKeys by courseSections.collapsedSet()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 28.dp,
            end = 28.dp,
            top = 20.dp,
            bottom = contentBottomPadding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item(key = "detail_header") {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Text(
                    text = "${instanceDisplayName.uppercase()} · ${course.shortName.uppercase()}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.accent,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = course.fullName,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = colors.textPrimary,
                        fontSize = 26.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                    ),
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TypeTag(course.instanceId.uppercase(), colors.textSecondary)
                    TypeTag(course.shortName, colors.textSecondary)
                    if (!course.visible) TypeTag("Ukryty", colors.textTertiary)
                }
            }
        }

        if (phase != 2) {
            item(key = "detail_state") {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    if (phase == 0) {
                        SkeletonCardList(count = 4)
                    } else {
                        EmptyState(
                            icon = Icons.Outlined.FolderOpen,
                            title = "Brak zapisanych materiałów",
                            message = "Kliknij przycisk poniżej, aby pobrać sekcje i pliki z platformy Moodle.",
                            actionLabel = "Pobierz materiały",
                            onAction = onRefresh,
                            modifier = Modifier.fillParentMaxHeight(0.65f),
                        )
                    }
                }
            }
        } else {
            sections.forEach { (sectionKey, sectionModules) ->
                val secId = "${sectionKey.first}_${sectionKey.second}"
                val isExpanded = secId !in collapsedSectionKeys
                val activityCount = sectionModules.count { it.modType != MoodleRepository.MOD_TYPE_SECTION_SUMMARY }
                val toggle = {
                    collapsedSectionKeys = if (isExpanded) collapsedSectionKeys + secId else collapsedSectionKeys - secId
                }

                item(key = "wsec_$secId") {
                    WideSectionHeader(
                        sectionName = sectionKey.second,
                        activityCount = activityCount,
                        isExpanded = isExpanded,
                        onToggle = toggle,
                    )
                }

                if (isExpanded) {
                    items(sectionModules, key = { "wmod_${it.id}" }) { mod ->
                        when {
                            mod.modType == MoodleRepository.MOD_TYPE_SECTION_SUMMARY -> {
                                val summaryHtml = mod.description.orEmpty()
                                if (summaryHtml.isNotBlank()) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                                        WideMoodleRichContent(html = summaryHtml, onOpenUrl = onOpenUrl)
                                    }
                                }
                            }
                            mod.modType.equals("label", ignoreCase = true) -> {
                                val labelHtml = mod.description?.takeIf { it.isNotBlank() } ?: mod.moduleName
                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                                    WideMoodleRichContent(html = labelHtml, onOpenUrl = onOpenUrl)
                                }
                            }
                            else -> {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    ModuleFlatRow(
                                        module = mod,
                                        isDownloading = mod.id in downloadingIds,
                                        horizontalPadding = 4.dp,
                                        onDownload = { onDownloadFile(mod) },
                                        onOpenUrl = onOpenUrl,
                                        phone = false,
                                        wideHover = true,
                                    )
                                    HairlineDivider()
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
private fun WideSectionHeader(
    sectionName: String,
    activityCount: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .interactiveClick(onClick = onToggle)
            .lightRow(hairline = true)
            .padding(horizontal = 2.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = if (isExpanded) "Zwiń sekcję" else "Rozwiń sekcję",
            tint = colors.textSecondary,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { rotationZ = if (isExpanded) 0f else -90f },
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = sectionName,
            style = MaterialTheme.typography.titleMedium.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
            ),
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (activityCount > 0) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = activityCountLabel(activityCount),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = colors.textTertiary,
                    fontSize = 11.5.sp,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}

private fun activityCountLabel(count: Int): String = when {
    count == 1 -> "1 pozycja"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "$count pozycje"
    else -> "$count pozycji"
}
