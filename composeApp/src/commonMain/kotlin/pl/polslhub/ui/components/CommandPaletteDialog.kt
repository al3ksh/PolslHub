package pl.polslhub.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewWeek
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.Lesson
import pl.polslhub.model.MoodleCourse
import pl.polslhub.platform.supportsEmbeddedOutlookWebView
import pl.polslhub.ui.GradesTab
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.ScheduleViewMode
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

private data class PaletteActionItem(
    val id: String,
    val category: String,
    val title: String,
    val subtitle: String,
    val badge: String? = null,
    val icon: ImageVector,
    val onExecute: () -> Unit,
)

private sealed interface PaletteRow {
    data class Header(val title: String) : PaletteRow
    data class Item(val entry: PaletteActionItem, val itemIndex: Int) : PaletteRow
}

@Composable
fun CommandPaletteDialog(
    state: PolslHubUiState,
    onDismiss: () -> Unit,
    onInspectLesson: (Lesson) -> Unit,
    onSelectCourse: (MoodleCourse) -> Unit,
    onOpenNote: (String) -> Unit,
    onNewNote: () -> Unit,
    onOpenGradesTab: (GradesTab) -> Unit,
    onSyncAll: () -> Unit,
    onOpenOutlookWeb: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleScheduleMode: () -> Unit,
) {
    val visible = state.showCommandPalette
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
    var selectedIndex by remember { mutableStateOf(0) }
    var initialFocusRequested by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val fieldId = remember { Any().hashCode() }

    LaunchedEffect(visible) {
        if (visible) {
            query = ""
            selectedIndex = 0
            initialFocusRequested = false
        } else {
            focusManager.clearFocus(force = true)
            ActiveTextFieldTracker.setFocused(fieldId, false)
        }
    }

    DisposableEffect(fieldId) {
        onDispose { ActiveTextFieldTracker.setFocused(fieldId, false) }
    }

    val dismissSafely = {
        focusManager.clearFocus(force = true)
        ActiveTextFieldTracker.setFocused(fieldId, false)
        onDismiss()
    }

    val nowMs = remember(visible, state.activePlanLessons) {
        DateTimeFormatters.nowMs()
    }

    val items = remember(state, query, nowMs) {
        buildPaletteItems(
            state = state,
            rawQuery = query,
            nowMs = nowMs,
            onInspectLesson = onInspectLesson,
            onSelectCourse = onSelectCourse,
            onOpenNote = onOpenNote,
            onNewNote = onNewNote,
            onOpenGradesTab = onOpenGradesTab,
            onSyncAll = onSyncAll,
            onOpenOutlookWeb = onOpenOutlookWeb,
            onOpenSettings = onOpenSettings,
            onToggleScheduleMode = onToggleScheduleMode,
        )
    }

    val rows = remember(items) {
        val out = mutableListOf<PaletteRow>()
        var lastCategory: String? = null
        items.forEachIndexed { idx, entry ->
            if (entry.category != lastCategory) {
                out += PaletteRow.Header(entry.category)
                lastCategory = entry.category
            }
            out += PaletteRow.Item(entry = entry, itemIndex = idx)
        }
        out
    }

    LaunchedEffect(items.size, query) {
        selectedIndex = if (items.isEmpty()) -1 else 0
    }

    LaunchedEffect(selectedIndex, rows.size) {
        if (visible && selectedIndex >= 0) {
            val rowIdx = rows.indexOfFirst { it is PaletteRow.Item && it.itemIndex == selectedIndex }
            if (rowIdx >= 0) {
                listState.animateScrollToItem(rowIdx)
            }
        }
    }

    val executeAt: (Int) -> Unit = { idx ->
        val entry = items.getOrNull(idx)
        if (entry != null) {
            dismissSafely()
            entry.onExecute()
        }
    }

    val paletteShape = RoundedCornerShape(18.dp)
    val rowShape = RoundedCornerShape(10.dp)
    val selectedRowBg = if (colors.preset == ThemePreset.GRAPHITE) {
        Color.White.copy(alpha = 0.09f)
    } else {
        colors.accent.copy(alpha = if (colors.isLight) 0.12f else 0.14f)
    }
    val scrimColor = Color.Black.copy(
        alpha = if (rememberOverlayBlur()) (if (colors.isLight) 0.16f else 0.34f) else if (colors.isLight) 0.28f else 0.56f,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(durationMillis = 170, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 130, easing = FastOutSlowInEasing)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor)
                    .focusProperties { canFocus = false }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = dismissSafely,
                    ),
            )
        }

        val overlayInsets = rememberOverlayWindowInsets()
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                scaleIn(
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                    initialScale = 0.95f,
                ) +
                slideInVertically(
                    animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                    initialOffsetY = { -18 },
                ),
            exit = fadeOut(tween(durationMillis = 130, easing = FastOutSlowInEasing)) +
                scaleOut(
                    animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
                    targetScale = 0.96f,
                ) +
                slideOutVertically(
                    animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
                    targetOffsetY = { -12 },
                ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(
                    top = maxOf(64.dp, overlayInsets.statusTop + 16.dp),
                    start = 20.dp,
                    end = 20.dp,
                    bottom = maxOf(28.dp, overlayInsets.bottomClearance + 12.dp),
                ),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .then(
                        if (rememberOverlayBlur()) Modifier else Modifier.shadow(
                            elevation = 28.dp,
                            shape = paletteShape,
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.55f),
                        ),
                    )
                    .overlayCard(paletteShape)
                    .border(1.dp, colors.borderTop, paletteShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type != KeyEventType.KeyDown) {
                            false
                        } else {
                            when (keyEvent.key) {
                                Key.Escape -> {
                                    dismissSafely()
                                    true
                                }
                                Key.DirectionDown -> {
                                    if (items.isNotEmpty()) {
                                        selectedIndex = if (selectedIndex < 0) 0 else (selectedIndex + 1) % items.size
                                    }
                                    true
                                }
                                Key.DirectionUp -> {
                                    if (items.isNotEmpty()) {
                                        selectedIndex = if (selectedIndex <= 0) items.lastIndex else selectedIndex - 1
                                    }
                                    true
                                }
                                Key.Enter, Key.NumPadEnter -> {
                                    if (selectedIndex in items.indices) {
                                        executeAt(selectedIndex)
                                        true
                                    } else {
                                        false
                                    }
                                }
                                else -> false
                            }
                        }
                    },
            ) {
            // Flat Raycast/Linear-style search bar header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = if (query.isNotEmpty()) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Szukaj zajęć, kursów, plików, ocen, notatek lub akcji…",
                            style = MaterialTheme.typography.bodyLarge.copy(color = colors.textTertiary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (selectedIndex in items.indices) {
                                    executeAt(selectedIndex)
                                } else {
                                    focusManager.clearFocus(force = true)
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onGloballyPositioned {
                                if (!initialFocusRequested) {
                                    initialFocusRequested = true
                                    runCatching { focusRequester.requestFocus() }
                                }
                            }
                            .onFocusChanged { ActiveTextFieldTracker.setFocused(fieldId, it.isFocused) },
                    )
                }
                if (query.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Wyczyść",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .focusProperties { canFocus = false }
                            .interactiveClick { query = "" },
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                PaletteKeyCap(text = "Esc")
            }

            HairlineDivider()

            if (rows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Brak wyników dla „${query.trim()}”",
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(
                        items = rows,
                        key = { index, row ->
                            when (row) {
                                is PaletteRow.Header -> "hdr_${row.title}_$index"
                                is PaletteRow.Item -> "item_${row.entry.id}_$index"
                            }
                        },
                    ) { _, row ->
                        when (row) {
                            is PaletteRow.Header -> {
                                Text(
                                    text = row.title.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = colors.textTertiary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.8.sp,
                                    ),
                                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 3.dp),
                                )
                            }
                            is PaletteRow.Item -> {
                                val isSelected = row.itemIndex == selectedIndex
                                val interactionSource = remember { MutableInteractionSource() }
                                val hovered by interactionSource.collectIsHoveredAsState()
                                val bg = when {
                                    isSelected -> selectedRowBg
                                    hovered -> colors.hoverFill
                                    else -> Color.Transparent
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(bg)
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .hoverable(interactionSource = interactionSource)
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = null,
                                        ) { executeAt(row.itemIndex) }
                                        .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(22.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) colors.accent else Color.Transparent),
                                    )
                                    Spacer(modifier = Modifier.width(9.dp))
                                    Icon(
                                        imageVector = row.entry.icon,
                                        contentDescription = null,
                                        tint = if (isSelected) colors.accent else colors.textSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = row.entry.title,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                color = colors.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (row.entry.subtitle.isNotBlank()) {
                                            Text(
                                                text = row.entry.subtitle,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    color = colors.textSecondary,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    row.entry.badge?.let { badge ->
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(colors.glassSubtleTint)
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = badge,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                                    fontWeight = FontWeight.Medium,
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
            }

            HairlineDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "↑↓ Nawigacja · Enter Otwórz · Esc Zamknij",
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                )
                Text(
                    text = "Ctrl+K",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.textTertiary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
        }
    }
}

@Composable
private fun PaletteKeyCap(text: String) {
    val colors = LocalPolslColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.glassSubtleTint)
            .border(0.75.dp, colors.borderTop, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = colors.textTertiary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

/**
 * Filters lessons by [query], deduplicates recurring classes by `(courseName, classType, room)`
 * picking the soonest upcoming occurrence (`startEpochMs >= nowMs`) or the most recent past
 * occurrence if the course has already ended, and orders upcoming classes first.
 */
internal fun selectPaletteLessons(
    lessons: List<Lesson>,
    query: String,
    nowMs: Long,
    limit: Int = 5,
): List<Lesson> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()

    val representatives = lessons
        .filter { lesson ->
            lesson.courseName.lowercase().contains(q) ||
                lesson.room?.lowercase()?.contains(q) == true ||
                lesson.lecturers?.lowercase()?.contains(q) == true ||
                lesson.classType?.lowercase()?.contains(q) == true
        }
        .groupBy { lesson ->
            Triple(
                lesson.courseName.trim().lowercase(),
                lesson.classType?.trim()?.lowercase().orEmpty(),
                lesson.room?.trim()?.lowercase().orEmpty(),
            )
        }
        .values
        .mapNotNull { group ->
            group.filter { it.startEpochMs >= nowMs }.minByOrNull { it.startEpochMs }
                ?: group.maxByOrNull { it.startEpochMs }
        }

    val (upcoming, pastOnly) = representatives.partition { it.startEpochMs >= nowMs }
    return (upcoming.sortedBy { it.startEpochMs } + pastOnly.sortedByDescending { it.startEpochMs })
        .take(limit)
}

private fun buildPaletteItems(
    state: PolslHubUiState,
    rawQuery: String,
    nowMs: Long,
    onInspectLesson: (Lesson) -> Unit,
    onSelectCourse: (MoodleCourse) -> Unit,
    onOpenNote: (String) -> Unit,
    onNewNote: () -> Unit,
    onOpenGradesTab: (GradesTab) -> Unit,
    onSyncAll: () -> Unit,
    onOpenOutlookWeb: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleScheduleMode: () -> Unit,
): List<PaletteActionItem> {
    val q = rawQuery.trim().lowercase()
    val results = mutableListOf<PaletteActionItem>()

    val quickActions = listOf(
        PaletteActionItem(
            id = "action_sync",
            category = "Szybkie akcje",
            title = "Odśwież wszystko",
            subtitle = "Synchronizuj plan USOS, oceny, Moodle, pocztę i notatki",
            badge = "R",
            icon = Icons.Outlined.Refresh,
            onExecute = onSyncAll,
        ),
        PaletteActionItem(
            id = "action_new_note",
            category = "Szybkie akcje",
            title = "Nowa notatka",
            subtitle = "Utwórz nową notatkę studencką",
            icon = Icons.Outlined.Add,
            onExecute = onNewNote,
        ),
        PaletteActionItem(
            id = "action_outlook",
            category = "Szybkie akcje",
            title = "Otwórz Outlook",
            subtitle = if (supportsEmbeddedOutlookWebView) {
                "Poczta studencka @student.polsl.pl"
            } else {
                "Poczta studencka @student.polsl.pl w przeglądarce"
            },
            icon = Icons.AutoMirrored.Outlined.OpenInNew,
            onExecute = onOpenOutlookWeb,
        ),
        PaletteActionItem(
            id = "action_toggle_schedule",
            category = "Szybkie akcje",
            title = "Przełącz widok Dziś / Tydzień",
            subtitle = if (state.scheduleMode == ScheduleViewMode.DAY) "Przejdź do widoku tygodnia" else "Przejdź do widoku dnia",
            icon = Icons.Outlined.ViewWeek,
            onExecute = onToggleScheduleMode,
        ),
        PaletteActionItem(
            id = "action_settings",
            category = "Szybkie akcje",
            title = "Ustawienia",
            subtitle = "Konta, motywy, autostart i synchronizacja notatek",
            badge = "Ctrl+,",
            icon = Icons.Outlined.Settings,
            onExecute = onOpenSettings,
        ),
    )

    if (q.isEmpty()) {
        results.addAll(quickActions)
        return results
    }

    // 1. Zajęcia (deduplicated recurring classes, upcoming first)
    selectPaletteLessons(state.activePlanLessons, q, nowMs, limit = 5)
        .forEach { lesson ->
            val date = DateTimeFormatters.toLocalDate(lesson.startEpochMs)
            val meta = listOfNotNull(
                DateTimeFormatters.formatShortDayLabel(date),
                DateTimeFormatters.formatTimeRange(lesson.startEpochMs, lesson.endEpochMs),
                lesson.room?.takeIf { it.isNotBlank() }?.let { "Sala $it" },
                lesson.lecturers?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            results += PaletteActionItem(
                id = "lesson_${lesson.id}",
                category = "Zajęcia",
                title = lesson.courseName,
                subtitle = meta,
                badge = lesson.classType,
                icon = Icons.Outlined.CalendarMonth,
                onExecute = { onInspectLesson(lesson) },
            )
        }

    // 2. Kursy Moodle
    state.moodleCourses
        .filter { course ->
            course.fullName.lowercase().contains(q) ||
                course.shortName.lowercase().contains(q)
        }
        .take(5)
        .forEach { course ->
            results += PaletteActionItem(
                id = "course_${course.id}",
                category = "Kursy Moodle",
                title = course.fullName,
                subtitle = course.shortName,
                badge = course.instanceId.uppercase(),
                icon = Icons.Outlined.Book,
                onExecute = { onSelectCourse(course) },
            )
        }

    // 3. Pliki i materiały (cached Moodle modules)
    val coursesByKey = state.moodleCourses.associateBy { "${it.instanceId}:${it.courseId}" }
    state.modulesByCourseKey.entries
        .flatMap { (key, modules) ->
            val parentCourse = coursesByKey[key] ?: return@flatMap emptyList()
            modules.filter { mod ->
                mod.moduleName.lowercase().contains(q) ||
                    mod.fileName?.lowercase()?.contains(q) == true
            }.map { mod -> parentCourse to mod }
        }
        .take(4)
        .forEach { (course, mod) ->
            results += PaletteActionItem(
                id = "module_${mod.id}",
                category = "Kursy Moodle",
                title = mod.fileName ?: mod.moduleName,
                subtitle = "${course.fullName} · ${mod.sectionName}",
                badge = course.instanceId.uppercase(),
                icon = Icons.Outlined.Description,
                onExecute = { onSelectCourse(course) },
            )
        }

    // 4. Notatki
    state.notes
        .filter { note ->
            note.title.lowercase().contains(q) ||
                note.body.lowercase().contains(q) ||
                note.courseName?.lowercase()?.contains(q) == true
        }
        .take(5)
        .forEach { note ->
            results += PaletteActionItem(
                id = "note_${note.id}",
                category = "Notatki",
                title = note.title.ifBlank { "Bez tytułu" },
                subtitle = note.courseName ?: note.body.lineSequence().firstOrNull().orEmpty(),
                badge = if (note.pinned) "Przypięta" else null,
                icon = Icons.AutoMirrored.Outlined.StickyNote2,
                onExecute = { onOpenNote(note.id) },
            )
        }

    // 5. Oceny i Sprawdziany
    val gradeHits = mutableListOf<PaletteActionItem>()
    state.usosGrades
        .filter { g ->
            g.courseName.lowercase().contains(q) ||
                g.valueSymbol.lowercase().contains(q) ||
                g.termName?.lowercase()?.contains(q) == true
        }
        .take(4)
        .forEach { g ->
            gradeHits += PaletteActionItem(
                id = "usos_grade_${g.id}",
                category = "Oceny i Sprawdziany",
                title = g.courseName,
                subtitle = g.termName ?: g.termId,
                badge = g.valueSymbol,
                icon = Icons.Outlined.School,
                onExecute = { onOpenGradesTab(GradesTab.USOS) },
            )
        }

    state.usosTestNodes
        .filter { n ->
            n.name.lowercase().contains(q) || n.courseName.lowercase().contains(q)
        }
        .take(4)
        .forEach { n ->
            val pts = when {
                n.points != null && n.maxPoints != null -> "${n.points}/${n.maxPoints} pkt"
                n.points != null -> "${n.points} pkt"
                else -> n.gradeSymbol
            }
            gradeHits += PaletteActionItem(
                id = "usos_test_${n.id}",
                category = "Oceny i Sprawdziany",
                title = "${n.courseName} — ${n.name}",
                subtitle = n.termName ?: n.termId,
                badge = pts,
                icon = Icons.AutoMirrored.Outlined.Assignment,
                onExecute = { onOpenGradesTab(GradesTab.TESTS) },
            )
        }

    state.moodleGrades
        .filter { mg ->
            mg.itemName.lowercase().contains(q) ||
                mg.courseName?.lowercase()?.contains(q) == true
        }
        .take(3)
        .forEach { mg ->
            gradeHits += PaletteActionItem(
                id = "moodle_grade_${mg.id}",
                category = "Oceny i Sprawdziany",
                title = mg.itemName.ifBlank { "Suma w kursie" },
                subtitle = mg.courseName ?: mg.instanceId.uppercase(),
                badge = mg.gradeFormatted,
                icon = Icons.Outlined.School,
                onExecute = { onOpenGradesTab(GradesTab.MOODLE) },
            )
        }
    results.addAll(gradeHits.take(6))

    // 6. Szybkie akcje matching query
    results.addAll(
        quickActions.filter {
            it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
        },
    )

    return results
}
