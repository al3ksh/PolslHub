package pl.polslhub.ui.screens

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.unit.DpOffset
import pl.polslhub.ui.components.overlayCard
import pl.polslhub.ui.components.rememberOverlayFade
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.graphics.Color
import pl.polslhub.ui.components.lightRow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.polslhub.model.StudentNote
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.EmptyState
import pl.polslhub.ui.components.SubtleSearchField
import pl.polslhub.ui.components.SubtleSegmentSwitch
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.ui.theme.LocalChromeHazeState
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.PerfFlags
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.GlassTextField
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.ui.components.OverlayModalBottomSheet
import pl.polslhub.ui.components.overlayContainerColor

private enum class NotesQuickFilter {
    ALL,
    PINNED,
}

private data class CourseLinkOption(
    val courseId: String?,
    val courseName: String,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotesScreen(
    state: PolslHubUiState,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onBack: (() -> Unit)? = null,
    onSelectNote: (String?) -> Unit,
    onSaveNote: (
        id: String?,
        title: String,
        body: String,
        lessonId: String?,
        courseId: String?,
        courseName: String?,
        pinned: Boolean,
    ) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onSyncNow: () -> Unit,
) {
    val colors = LocalPolslColors.current
    var searchQuery by remember { mutableStateOf("") }
    var quickFilter by remember { mutableStateOf(NotesQuickFilter.ALL) }
    var courseFilter by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<StudentNote?>(null) }
    val requestDelete: (String) -> Unit = { id -> pendingDelete = state.notes.firstOrNull { it.id == id } }

    val availableCourseTags = remember(state.notes) {
        state.notes
            .mapNotNull { it.courseName?.trim()?.takeIf { n -> n.isNotEmpty() } }
            .distinct()
            .sorted()
    }

    val filteredNotes = remember(state.notes, searchQuery, quickFilter, courseFilter) {
        val q = searchQuery.trim().lowercase()
        state.notes.filter { note ->
            val matchesPin = quickFilter != NotesQuickFilter.PINNED || note.pinned
            val matchesCourse = courseFilter == null || note.courseName.equals(courseFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.body.lowercase().contains(q) ||
                note.courseName?.lowercase()?.contains(q) == true
            matchesPin && matchesCourse && matchesQuery
        }
    }

    val courseOptions = remember(state.activePlanLessons, state.moodleCourses) {
        val byName = LinkedHashMap<String, CourseLinkOption>()
        state.activePlanLessons.forEach { lesson ->
            val name = lesson.courseName.trim()
            if (name.isNotEmpty()) {
                val key = name.lowercase()
                if (key !in byName) {
                    byName[key] = CourseLinkOption(courseId = lesson.courseId, courseName = name)
                }
            }
        }
        state.moodleCourses.forEach { course ->
            val name = course.fullName.trim().ifEmpty { course.shortName.trim() }
            if (name.isNotEmpty()) {
                val key = name.lowercase()
                if (key !in byName) {
                    byName[key] = CourseLinkOption(
                        courseId = "moodle:${course.instanceId}:${course.courseId}",
                        courseName = name,
                    )
                }
            }
        }
        byName.values.sortedBy { it.courseName.lowercase() }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = when {
            !isWide -> 1
            maxWidth >= 980.dp -> 3
            maxWidth >= 640.dp -> 2
            else -> 1
        }
        val noteGroups = remember(filteredNotes, columns) { groupNotes(filteredNotes, columns == 1) }

        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = if (isWide) 28.dp else 16.dp,
                end = if (isWide) 28.dp else 16.dp,
                top = if (isWide) 16.dp else 12.dp,
                // Room for the floating "new note" button.
                bottom = contentBottomPadding.calculateBottomPadding() + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                val syncLabel = when (state.notesSyncConfig.mode) {
                    NotesSyncMode.DISABLED -> "Zapis lokalny offline"
                    NotesSyncMode.REST_JSON -> "Sync API"
                    NotesSyncMode.WEBDAV_JSON -> "Sync WebDAV"
                }
                LargeTitleHeader(
                    eyebrow = "TWOJE",
                    title = "Notatki",
                    subtitle = "${formatNotesCount(state.notes.size)} · $syncLabel",
                    modifier = Modifier
                        .padding(horizontal = if (isWide) 0.dp else 4.dp)
                        .padding(bottom = 2.dp)
                        .padding(end = if (isWide) 0.dp else LocalCompactTopEndReserve.current),
                    trailing = {
                        if (isWide && state.notesSyncConfig.mode != NotesSyncMode.DISABLED) {
                            WideHeaderIconButton(
                                icon = Icons.Outlined.Refresh,
                                contentDescription = "Synchronizuj notatki",
                                onClick = onSyncNow,
                                isLoading = state.isNotesSyncing,
                            )
                        }
                    },
                )
            }

            item {
                SubtleSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Szukaj notatek po tytule, treści lub przedmiocie...",
                )
            }

            if (state.notes.isNotEmpty()) {
                item {
                    NotesFilterSwitch(
                        isWide = isWide,
                        pinnedOnly = quickFilter == NotesQuickFilter.PINNED,
                        courseFilter = courseFilter,
                        courseTags = availableCourseTags,
                        onAll = {
                            quickFilter = NotesQuickFilter.ALL
                            courseFilter = null
                        },
                        onPinned = {
                            quickFilter = NotesQuickFilter.PINNED
                            courseFilter = null
                        },
                        onCourse = {
                            // The course list is not limited to pinned notes, so drop that filter.
                            quickFilter = NotesQuickFilter.ALL
                            courseFilter = it
                        },
                    )
                }
            }

            if (filteredNotes.isEmpty()) {
                item {
                    if (state.notes.isEmpty()) {
                        EmptyState(
                            icon = Icons.Outlined.StickyNote2,
                            title = "Brak notatek",
                            message = "Zapisuj ważne terminy kolokwiów, wymagania prowadzących i notatki z wykładów. Działa offline.",
                            actionLabel = "Dodaj pierwszą notatkę",
                            onAction = { onSelectNote(PolslHubViewModel.NEW_NOTE_ID) },
                            modifier = Modifier.fillParentMaxHeight(0.62f),
                        )
                    } else {
                        EmptyState(
                            icon = Icons.Outlined.StickyNote2,
                            title = "Brak pasujących notatek",
                            message = "Zmień wyszukiwanie lub wyczyść wybrane filtry.",
                            actionLabel = "Pokaż wszystkie",
                            onAction = {
                                searchQuery = ""
                                quickFilter = NotesQuickFilter.ALL
                                courseFilter = null
                            },
                            modifier = Modifier.fillParentMaxHeight(0.55f),
                        )
                    }
                }
            } else {
                noteGroups.forEach { group ->
                    item(key = "hdr_${group.label}") {
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = colors.textTertiary,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 4.dp),
                        )
                    }
                    val rows = group.rest.chunked(columns)
                    if (group.prominent != null) {
                        item(key = "prom_${group.prominent.id}") {
                            ProminentNote(
                                note = group.prominent,
                                onOpen = { onSelectNote(group.prominent.id) },
                                actions = noteActions(group.prominent, onTogglePin, requestDelete),
                                enableHover = isWide,
                                selected = isWide && state.selectedNoteId == group.prominent.id,
                            )
                        }
                    }
                    items(rows, key = { row -> group.label + row.joinToString("_") { it.id } }) { rowNotes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (columns > 1) 20.dp else 0.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            rowNotes.forEach { note ->
                                NoteRow(
                                    note = note,
                                    onOpen = { onSelectNote(note.id) },
                                    actions = noteActions(note, onTogglePin, requestDelete),
                                    modifier = Modifier.weight(1f),
                                    enableHover = isWide,
                                    selected = isWide && state.selectedNoteId == note.id,
                                )
                            }
                            repeat((columns - rowNotes.size).coerceAtLeast(0)) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Floating "new note" button, bottom-right on phone and desktop.
        if (isWide && state.selectedNoteId == null) {
            val expanded = isWide || !listState.isScrollInProgress
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = if (isWide) 24.dp else 16.dp,
                        bottom = contentBottomPadding.calculateBottomPadding() + if (isWide) 24.dp else 8.dp,
                    )
                    .shadow(4.dp, CircleShape, clip = false),
            ) {
                val chromeHaze = LocalChromeHazeState.current
                val liveBlur = state.overlayBlurEnabled && chromeHaze != null &&
                    PlatformInfo.supportsOverlayBlur && !PerfFlags.noBlur
                val fabTint = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.55f)
                GlassPill(
                    onClick = { onSelectNote(PolslHubViewModel.NEW_NOTE_ID) },
                    // Live frosted glass (same chrome haze source as the nav pill / top buttons) on phone.
                    tint = if (liveBlur) fabTint.copy(alpha = if (colors.isLight) 0.62f else 0.38f) else fabTint,
                    hazeState = chromeHaze,
                    enableLiveBlur = liveBlur,
                    blurRadius = 16.dp,
                    strongBorder = true,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Nowa notatka",
                        tint = if (colors.isLight) colors.onAccent else colors.textPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                    AnimatedVisibility(
                        visible = expanded,
                        enter = fadeIn() + expandHorizontally(),
                        exit = fadeOut() + shrinkHorizontally(),
                    ) {
                        Row {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isWide) "Nowa notatka" else "Nowa",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (colors.isLight) colors.onAccent else colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    val selectedId = state.selectedNoteId
    val editingNote = if (selectedId != null && selectedId != PolslHubViewModel.NEW_NOTE_ID) {
        state.notes.firstOrNull { it.id == selectedId }
    } else {
        null
    }
    val showNoteEditor = selectedId == PolslHubViewModel.NEW_NOTE_ID || editingNote != null
    var retainedEditingNote by remember { mutableStateOf<StudentNote?>(null) }
    if (showNoteEditor) {
        retainedEditingNote = editingNote
    }

    NoteEditorDialog(
        visible = showNoteEditor,
        note = retainedEditingNote,
        courseOptions = courseOptions,
        isWide = isWide,
        onDismiss = { onSelectNote(null) },
        onSave = { title, body, courseId, courseName, pinned ->
            onSaveNote(
                retainedEditingNote?.id,
                title,
                body,
                retainedEditingNote?.lessonId,
                courseId,
                courseName,
                pinned,
            )
            onSelectNote(null)
        },
        onDelete = retainedEditingNote?.let { target ->
            { pendingDelete = target }
        },
    )

    DeleteNoteDialog(
        note = pendingDelete,
        onCancel = { pendingDelete = null },
        onConfirm = { target ->
            pendingDelete = null
            onDeleteNote(target.id)
            if (state.selectedNoteId == target.id) onSelectNote(null)
        },
    )
}

@Composable
private fun DeleteNoteDialog(
    note: StudentNote?,
    onCancel: () -> Unit,
    onConfirm: (StudentNote) -> Unit,
) {
    var retained by remember { mutableStateOf(note) }
    if (note != null) retained = note
    val target = retained ?: return

    val colors = LocalPolslColors.current
    val name = target.title.trim().ifEmpty { "Bez tytułu" }
    GlassDialog(
        visible = note != null,
        onDismissRequest = onCancel,
        title = "Usunąć notatkę?",
    ) {
        Text(
            text = "Notatka „$name” zostanie usunięta. Tej operacji nie można cofnąć.",
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassActionButton(text = "Anuluj", onClick = onCancel)
            GlassActionButton(
                text = "Usuń",
                onClick = { if (note != null) onConfirm(target) },
                accent = colors.accentRose,
            )
        }
    }
}

@Composable
private fun NoteEditorDialog(
    visible: Boolean,
    note: StudentNote?,
    courseOptions: List<CourseLinkOption>,
    isWide: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        body: String,
        courseId: String?,
        courseName: String?,
        pinned: Boolean,
    ) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    var title by remember { mutableStateOf(note?.title.orEmpty()) }
    var body by remember { mutableStateOf(note?.body.orEmpty()) }
    var selectedCourseId by remember { mutableStateOf(note?.courseId) }
    var selectedCourseName by remember { mutableStateOf(note?.courseName) }
    var pinned by remember { mutableStateOf(note?.pinned ?: false) }
    var courseDropdownExpanded by remember { mutableStateOf(false) }
    val bodyFocusRequester = remember { FocusRequester() }

    LaunchedEffect(visible, note?.id) {
        if (visible) {
            title = note?.title.orEmpty()
            body = note?.body.orEmpty()
            selectedCourseId = note?.courseId
            selectedCourseName = note?.courseName
            pinned = note?.pinned ?: false
            courseDropdownExpanded = false
        } else {
            courseDropdownExpanded = false
        }
    }

    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = if (note == null) "Nowa notatka" else "Edytuj notatkę",
        subtitle = note?.let { "Ostatnia zmiana: ${DateTimeFormatters.formatRelativeSync(it.updatedAtEpochMs)}" },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onDelete != null) {
                    GlassActionButton(
                        text = "Usuń",
                        icon = Icons.Outlined.DeleteOutline,
                        onClick = {
                            if (!visible) return@GlassActionButton
                            focusManager.clearFocus(force = true)
                            onDelete()
                        },
                        modifier = Modifier.focusProperties { canFocus = false },
                    )
                }
                GlassActionButton(
                    text = "Anuluj",
                    onClick = {
                        if (!visible) return@GlassActionButton
                        focusManager.clearFocus(force = true)
                        onDismiss()
                    },
                    modifier = Modifier.focusProperties { canFocus = false },
                )
                GlassActionButton(
                    text = "Zapisz",
                    enabled = title.isNotBlank() || body.isNotBlank(),
                    accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                    onClick = {
                        if (!visible) return@GlassActionButton
                        focusManager.clearFocus(force = true)
                        onSave(title, body, selectedCourseId, selectedCourseName, pinned)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusProperties { canFocus = false },
                )
            }
        },
    ) {
        GlassTextField(
            value = title,
            onValueChange = { title = it },
            label = "Tytuł",
            placeholder = "np. Kolokwium z Algorytmów",
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { bodyFocusRequester.requestFocus() }),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Powiązany przedmiot (opcjonalnie)",
            style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.inputFill)
                    .border(1.dp, colors.inputBorder, RoundedCornerShape(14.dp))
                    .interactiveClick { courseDropdownExpanded = true }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = selectedCourseName?.takeIf { it.isNotBlank() } ?: "Brak powiązania",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = if (selectedCourseName.isNullOrBlank()) colors.textTertiary else colors.textPrimary,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        GlassTextField(
            value = body,
            onValueChange = { body = it },
            label = "Treść",
            placeholder = "Zapisz zagadnienia, wzory lub notatki z zajęć...",
            singleLine = false,
            minLines = 5,
            maxLines = 12,
            focusRequester = bodyFocusRequester,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.glassSubtleTint)
                .interactiveClick { pinned = !pinned }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Przypnij na górze listy",
                    style = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                )
            }
            Switch(
                checked = pinned,
                onCheckedChange = { pinned = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accent,
                    checkedBorderColor = colors.accent,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.glassSubtleTint,
                    uncheckedBorderColor = colors.borderTop,
                ),
            )
        }
    }

    val onPickCourse: (CourseLinkOption?) -> Unit = { option ->
        selectedCourseId = option?.courseId
        selectedCourseName = option?.courseName
        courseDropdownExpanded = false
    }
    if (isWide) {
        GlassDialog(
            visible = visible && courseDropdownExpanded,
            onDismissRequest = { courseDropdownExpanded = false },
            title = "Przypisz przedmiot",
        ) {
            CoursePickerContent(courseOptions, selectedCourseId, onPickCourse, Modifier.height(380.dp))
        }
    } else if (visible && courseDropdownExpanded) {
        CoursePickerSheet(courseOptions, selectedCourseId, { courseDropdownExpanded = false }, onPickCourse)
    }
}

private fun formatNotesCount(count: Int): String = when {
    count == 1 -> "1 notatka"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "$count notatki"
    else -> "$count notatek"
}

private fun normalizeForSearch(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text.lowercase()) {
        sb.append(
            when (ch) {
                'ą' -> 'a'
                'ć' -> 'c'
                'ę' -> 'e'
                'ł' -> 'l'
                'ń' -> 'n'
                'ó' -> 'o'
                'ś' -> 's'
                'ź', 'ż' -> 'z'
                else -> ch
            },
        )
    }
    return sb.toString()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CoursePickerSheet(
    options: List<CourseLinkOption>,
    selectedCourseId: String?,
    onDismiss: () -> Unit,
    onPick: (CourseLinkOption?) -> Unit,
) {
    val colors = LocalPolslColors.current
    OverlayModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = "Przypisz przedmiot",
            style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        )
        CoursePickerContent(
            options = options,
            selectedCourseId = selectedCourseId,
            onPick = onPick,
            modifier = Modifier.weight(1f, fill = false).heightIn(max = 520.dp).padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun CoursePickerContent(
    options: List<CourseLinkOption>,
    selectedCourseId: String?,
    onPick: (CourseLinkOption?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    var query by remember { mutableStateOf("") }
    val unique = remember(options) { options.distinctBy { it.courseId ?: it.courseName } }
    val filtered = remember(unique, query) {
        val q = normalizeForSearch(query.trim())
        if (q.isEmpty()) unique else unique.filter { normalizeForSearch(it.courseName).contains(q) }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        SubtleSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Szukaj przedmiotu",
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(6.dp))
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "none") {
                CoursePickerRow(
                    name = "Brak powiązania",
                    selected = selectedCourseId == null,
                    muted = true,
                    onClick = { onPick(null) },
                )
            }
            items(filtered, key = { it.courseId ?: it.courseName }) { option ->
                CoursePickerRow(
                    name = option.courseName,
                    selected = option.courseId != null && option.courseId == selectedCourseId,
                    muted = false,
                    onClick = { onPick(option) },
                )
            }
            if (filtered.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = "Nie znaleziono przedmiotu",
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textTertiary),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CoursePickerRow(name: String, selected: Boolean, muted: Boolean, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.accent.copy(alpha = if (colors.isLight) 0.10f else 0.16f) else Color.Transparent)
            .interactiveClick(onClick = onClick)
            .lightRow(hairline = true)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium.copy(
                color = if (selected) colors.accent else if (muted) colors.textSecondary else colors.textPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Outlined.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp))
        }
    }
}

private enum class NotesFilterSegment { ALL, PINNED, COURSE }

/** Notes filters as the same quiet segmented track used in Grades: Wszystkie | Przypięte | Przedmiot ▾. */
@Composable
private fun NotesFilterSwitch(
    isWide: Boolean,
    pinnedOnly: Boolean,
    courseFilter: String?,
    courseTags: List<String>,
    onAll: () -> Unit,
    onPinned: () -> Unit,
    onCourse: (String?) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val selected = when {
        courseFilter != null -> NotesFilterSegment.COURSE
        pinnedOnly -> NotesFilterSegment.PINNED
        else -> NotesFilterSegment.ALL
    }
    val courseLabel = (courseFilter?.let { if (it.length > 18) it.take(17) + "…" else it } ?: "Przedmiot") + " ▾"
    val options = buildList {
        add(NotesFilterSegment.ALL to "Wszystkie")
        add(NotesFilterSegment.PINNED to "Przypięte")
        if (courseTags.isNotEmpty()) add(NotesFilterSegment.COURSE to courseLabel)
    }
    val pick: (String?) -> Unit = {
        menuOpen = false
        onCourse(it)
    }
    Box {
        SubtleSegmentSwitch(
            options = options,
            selected = selected,
            onSelect = {
                when (it) {
                    NotesFilterSegment.ALL -> onAll()
                    NotesFilterSegment.PINNED -> onPinned()
                    NotesFilterSegment.COURSE -> menuOpen = true
                }
            },
            onReselect = { if (it == NotesFilterSegment.COURSE) menuOpen = true },
            itemHorizontalPadding = 12.dp,
        )
        if (isWide) {
            val fade = rememberOverlayFade(menuOpen)
            val shape = RoundedCornerShape(18.dp)
            androidx.compose.material3.DropdownMenu(
                expanded = fade.expanded,
                onDismissRequest = { menuOpen = false },
                containerColor = overlayContainerColor(),
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                shape = shape,
                modifier = Modifier
                    .overlayCard(shape, fade.alpha)
                    .onPreviewKeyEvent {
                        if (it.key == Key.Escape && it.type == KeyEventType.KeyDown) {
                            menuOpen = false
                            true
                        } else false
                    },
                offset = DpOffset(0.dp, 6.dp),
            ) {
                CourseFilterList(
                    courseTags = courseTags,
                    selectedCourse = courseFilter,
                    onPick = pick,
                    rowHeight = 38.dp,
                    modifier = Modifier
                        .widthIn(min = 220.dp, max = 320.dp)
                        .heightIn(max = 340.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        } else if (menuOpen) {
            OverlayModalBottomSheet(onDismissRequest = { menuOpen = false }) {
                Text(
                    "Filtruj po przedmiocie",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
                CourseFilterList(
                    courseTags = courseTags,
                    selectedCourse = courseFilter,
                    onPick = pick,
                    rowHeight = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CourseFilterList(
    courseTags: List<String>,
    selectedCourse: String?,
    onPick: (String?) -> Unit,
    rowHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        CourseFilterRow("Wszystkie przedmioty", null, selectedCourse == null, rowHeight) { onPick(null) }
        Box(
            Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp)
                .background(LocalPolslColors.current.divider),
        )
        courseTags.forEach { tag ->
            CourseFilterRow(tag, courseColor(tag), tag == selectedCourse, rowHeight) { onPick(tag) }
        }
    }
}

@Composable
private fun CourseFilterRow(
    label: String,
    dot: Color?,
    selected: Boolean,
    rowHeight: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val bg = when {
        pressed -> colors.accent.copy(alpha = if (colors.isLight) 0.20f else 0.28f)
        hovered -> colors.accent.copy(alpha = if (colors.isLight) 0.12f else 0.18f)
        selected -> colors.accent.copy(alpha = if (colors.isLight) 0.07f else 0.10f)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(8.dp).clip(CircleShape)
                .background(dot ?: Color.Transparent)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = colors.textPrimary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Outlined.Check, null, tint = colors.accent, modifier = Modifier.size(16.dp))
        }
    }
}
