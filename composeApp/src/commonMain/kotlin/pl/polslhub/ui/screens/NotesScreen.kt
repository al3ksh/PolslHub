package pl.polslhub.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.polslhub.model.StudentNote
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.GlassCard
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.GlassEmptyState
import pl.polslhub.ui.components.GlassFinderField
import pl.polslhub.ui.components.GlassHeader
import pl.polslhub.ui.components.GlassIconButton
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.GlassTextField
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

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
        val chunkedRows = remember(filteredNotes, columns) {
            filteredNotes.chunked(columns)
        }

        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = if (isWide) 24.dp else 16.dp,
                end = if (isWide) 24.dp else 16.dp,
                top = 12.dp,
                bottom = contentBottomPadding.calculateBottomPadding() + 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!isWide && onBack != null) {
                item {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        GlassPill(
                            onClick = onBack,
                            tint = colors.surfaceElevated,
                            strongBorder = true,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Wróć",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Wróć",
                                style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary),
                            )
                        }
                    }
                }
            }

            item {
                val syncLabel = when (state.notesSyncConfig.mode) {
                    NotesSyncMode.DISABLED -> "Zapis lokalny offline"
                    NotesSyncMode.REST_JSON -> "Sync API"
                    NotesSyncMode.WEBDAV_JSON -> "Sync WebDAV"
                }
                GlassHeader(
                    eyebrow = "ZAPISKI",
                    title = "Notatki",
                    subtitle = "${formatNotesCount(state.notes.size)} · $syncLabel",
                ) {
                    if (isWide && state.notesSyncConfig.mode != NotesSyncMode.DISABLED) {
                        GlassIconButton(
                            icon = Icons.Outlined.Refresh,
                            contentDescription = "Synchronizuj notatki",
                            onClick = onSyncNow,
                            isLoading = state.isNotesSyncing,
                        )
                    }
                    if (isWide) {
                        GlassPill(
                            onClick = { onSelectNote(PolslHubViewModel.NEW_NOTE_ID) },
                            tint = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.36f),
                            strongBorder = true,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = if (colors.isLight) colors.onAccent else colors.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Nowa notatka",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (colors.isLight) colors.onAccent else colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }

            item {
                GlassFinderField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Szukaj notatek po tytule, treści lub przedmiocie...",
                )
            }

            if (state.notes.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChipPill(
                            label = "Wszystkie",
                            selected = quickFilter == NotesQuickFilter.ALL && courseFilter == null,
                            onClick = {
                                quickFilter = NotesQuickFilter.ALL
                                courseFilter = null
                            },
                        )
                        FilterChipPill(
                            label = "Przypięte",
                            selected = quickFilter == NotesQuickFilter.PINNED,
                            onClick = {
                                quickFilter = if (quickFilter == NotesQuickFilter.PINNED) {
                                    NotesQuickFilter.ALL
                                } else {
                                    NotesQuickFilter.PINNED
                                }
                            },
                        )
                        availableCourseTags.forEach { tag ->
                            FilterChipPill(
                                label = tag,
                                selected = courseFilter.equals(tag, ignoreCase = true),
                                onClick = {
                                    courseFilter = if (courseFilter.equals(tag, ignoreCase = true)) null else tag
                                },
                            )
                        }
                    }
                }
            }

            if (filteredNotes.isEmpty()) {
                item {
                    if (state.notes.isEmpty()) {
                        GlassEmptyState(
                            icon = Icons.Outlined.StickyNote2,
                            title = "Brak notatek",
                            message = "Zapisuj ważne terminy kolokwiów, wymagania prowadzących i notatki z wykładów. Działa offline.",
                            actionLabel = "Dodaj pierwszą notatkę",
                            onAction = { onSelectNote(PolslHubViewModel.NEW_NOTE_ID) },
                        )
                    } else {
                        GlassEmptyState(
                            icon = Icons.Outlined.StickyNote2,
                            title = "Brak pasujących notatek",
                            message = "Zmień wyszukiwanie lub wyczyść wybrane filtry.",
                            actionLabel = "Pokaż wszystkie",
                            onAction = {
                                searchQuery = ""
                                quickFilter = NotesQuickFilter.ALL
                                courseFilter = null
                            },
                        )
                    }
                }
            } else {
                items(chunkedRows, key = { row -> row.joinToString("_") { it.id } }) { rowNotes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        rowNotes.forEach { note ->
                            NoteCard(
                                note = note,
                                onOpen = { onSelectNote(note.id) },
                                onTogglePin = { onTogglePin(note.id) },
                                onDelete = { onDeleteNote(note.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat((columns - rowNotes.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (!isWide && state.selectedNoteId == null) {
            val expanded = !listState.isScrollInProgress
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = contentBottomPadding.calculateBottomPadding() + 8.dp)
                    .shadow(10.dp, CircleShape, clip = false),
            ) {
                GlassPill(
                    onClick = { onSelectNote(PolslHubViewModel.NEW_NOTE_ID) },
                    tint = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.55f),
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
                                text = "Nowa",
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
    if (selectedId != null) {
        val editingNote = if (selectedId == PolslHubViewModel.NEW_NOTE_ID) {
            null
        } else {
            state.notes.firstOrNull { it.id == selectedId }
        }
        if (selectedId == PolslHubViewModel.NEW_NOTE_ID || editingNote != null) {
            NoteEditorDialog(
                note = editingNote,
                courseOptions = courseOptions,
                onDismiss = { onSelectNote(null) },
                onSave = { title, body, courseId, courseName, pinned ->
                    onSaveNote(
                        editingNote?.id,
                        title,
                        body,
                        editingNote?.lessonId,
                        courseId,
                        courseName,
                        pinned,
                    )
                    onSelectNote(null)
                },
                onDelete = editingNote?.let { target ->
                    {
                        onDeleteNote(target.id)
                        onSelectNote(null)
                    }
                },
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    GlassPill(
        onClick = onClick,
        tint = if (selected) {
            colors.accent.copy(alpha = if (colors.isLight) 0.16f else 0.34f)
        } else {
            colors.glassPillTint
        },
        strongBorder = selected,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (selected && colors.isLight) colors.accent else colors.textPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NoteCard(
    note: StudentNote,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    GlassCard(
        modifier = modifier,
        tint = if (note.pinned) colors.surfaceElevated else colors.surfaceCard,
        contentPadding = PaddingValues(16.dp),
        onClick = onOpen,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (note.pinned) {
                    GlassBadge(
                        text = "Przypięta",
                        icon = Icons.Filled.PushPin,
                        backgroundColor = colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.28f),
                        textColor = if (colors.isLight) colors.accent else colors.textPrimary,
                    )
                }
                note.courseName?.takeIf { it.isNotBlank() }?.let { course ->
                    GlassBadge(
                        text = course,
                        backgroundColor = colors.glassSubtleTint,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .focusProperties { canFocus = false }
                        .interactiveClick(onClick = onTogglePin),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (note.pinned) "Odepnij" else "Przypnij",
                        tint = if (note.pinned) colors.accent else colors.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .focusProperties { canFocus = false }
                        .interactiveClick(onClick = onDelete),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Usuń notatkę",
                        tint = colors.accentRose,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = note.title.ifBlank { "Bez tytułu" },
            style = MaterialTheme.typography.titleMedium.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (note.body.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = note.body,
                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = DateTimeFormatters.formatRelativeSync(note.updatedAtEpochMs),
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
            )
            if (note.syncedAtEpochMs != null) {
                Icon(
                    imageVector = Icons.Outlined.CloudDone,
                    contentDescription = "Zsynchronizowano",
                    tint = colors.accentEmerald,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun NoteEditorDialog(
    note: StudentNote?,
    courseOptions: List<CourseLinkOption>,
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
    var title by remember(note?.id) { mutableStateOf(note?.title.orEmpty()) }
    var body by remember(note?.id) { mutableStateOf(note?.body.orEmpty()) }
    var selectedCourseId by remember(note?.id) { mutableStateOf(note?.courseId) }
    var selectedCourseName by remember(note?.id) { mutableStateOf(note?.courseName) }
    var pinned by remember(note?.id) { mutableStateOf(note?.pinned ?: false) }
    var courseDropdownExpanded by remember { mutableStateOf(false) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = if (note == null) "Nowa notatka" else "Edytuj notatkę",
        subtitle = note?.let { "Ostatnia zmiana: ${DateTimeFormatters.formatRelativeSync(it.updatedAtEpochMs)}" },
    ) {
        GlassTextField(
            value = title,
            onValueChange = { title = it },
            label = "Tytuł",
            placeholder = "np. Kolokwium z Algorytmów",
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
                        maxLines = 1,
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
            DropdownMenu(
                expanded = courseDropdownExpanded,
                onDismissRequest = { courseDropdownExpanded = false },
                modifier = Modifier.background(colors.dialogSurface),
            ) {
                DropdownMenuItem(
                    text = { Text("Brak powiązania", color = colors.textSecondary) },
                    onClick = {
                        selectedCourseId = null
                        selectedCourseName = null
                        courseDropdownExpanded = false
                    },
                )
                courseOptions.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.courseName,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        onClick = {
                            selectedCourseId = option.courseId
                            selectedCourseName = option.courseName
                            courseDropdownExpanded = false
                        },
                    )
                }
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

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onDelete != null) {
                GlassActionButton(
                    text = "Usuń",
                    icon = Icons.Outlined.DeleteOutline,
                    onClick = {
                        focusManager.clearFocus(force = true)
                        onDelete()
                    },
                    modifier = Modifier.focusProperties { canFocus = false },
                )
            }
            GlassActionButton(
                text = "Anuluj",
                onClick = {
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
                    focusManager.clearFocus(force = true)
                    onSave(title, body, selectedCourseId, selectedCourseName, pinned)
                },
                modifier = Modifier
                    .weight(1f)
                    .focusProperties { canFocus = false },
            )
        }
    }
}

private fun formatNotesCount(count: Int): String = when {
    count == 1 -> "1 notatka"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "$count notatki"
    else -> "$count notatek"
}
