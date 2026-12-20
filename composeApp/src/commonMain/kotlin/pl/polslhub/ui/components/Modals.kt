package pl.polslhub.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import pl.polslhub.platform.PlatformBackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.polslhub.ui.PolslHubViewModel
import pl.polslhub.model.Lesson
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.model.StudentNote
import pl.polslhub.moodle.PolslMoodleCatalog
import pl.polslhub.ui.AddPlanTab
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.UsosOAuthDialogState
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

@Composable
fun LessonDetailDialog(
    lesson: Lesson,
    onDismiss: () -> Unit,
    onCheckLecturerPlan: ((String) -> Unit)? = null,
    onCheckRoomPlan: ((roomNumber: String, buildingName: String?) -> Unit)? = null,
    onGoToCourses: (() -> Unit)? = null,
    linkedNote: StudentNote? = null,
    onSaveNote: ((
        id: String?,
        title: String,
        body: String,
        lessonId: String?,
        courseId: String?,
        courseName: String?,
        pinned: Boolean,
    ) -> Unit)? = null,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    val style = lessonStyleFor(lesson.classType, colors.isLight)
    val date = DateTimeFormatters.toLocalDate(lesson.startEpochMs)
    val dateLabel = DateTimeFormatters.formatFullDate(date)
    val timeLabel = "${DateTimeFormatters.formatTimeRange(lesson.startEpochMs, lesson.endEpochMs)} · ${DateTimeFormatters.formatDuration(lesson.startEpochMs, lesson.endEpochMs)}"

    val lecturersText = lesson.lecturers?.takeIf { it.isNotBlank() }
    val lecturerList = remember(lecturersText) {
        lecturersText?.let { PolslHubViewModel.splitLecturers(it) }.orEmpty()
    }
    val roomNumber = lesson.room?.trim()?.takeIf { it.isNotEmpty() }
    val locationParts = remember(lesson.room, lesson.building) {
        buildList {
            cleanDetailText(lesson.room)?.let { add("Sala $it") }
            lesson.building?.split('/', '\n')?.mapNotNull { cleanDetailText(it) }?.let { addAll(it) }
        }
    }
    val lecturersDisplay = remember(lecturersText, lecturerList) {
        val parts = lecturerList.mapNotNull { cleanDetailText(it) }
        if (parts.isNotEmpty()) parts.joinToString("\n") else cleanDetailText(lecturersText).orEmpty()
    }
    val showPlanSection = (onCheckLecturerPlan != null && lecturerList.isNotEmpty()) ||
        (onCheckRoomPlan != null && roomNumber != null)

    LessonSheetDialog(
        onDismiss = onDismiss,
        title = lesson.courseName,
        subtitle = dateLabel,
        footer = if (onGoToCourses != null) {
            { closeThen ->
                GlassActionButton(
                    text = "Otwórz kursy Moodle",
                    icon = Icons.Outlined.School,
                    onClick = {
                        focusManager.clearFocus(force = true)
                        // Slide the sheet out, then switch destination + course in one state update.
                        closeThen(onGoToCourses)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusProperties { canFocus = false },
                    accent = if (colors.isLight) colors.accentCoral else colors.accentCoral.copy(alpha = 0.42f),
                )
            }
        } else null,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            lesson.classType?.takeIf { it.isNotBlank() }?.let { type ->
                GlassBadge(
                    text = type,
                    backgroundColor = style.color.copy(alpha = if (colors.isLight) 0.14f else 0.28f),
                    textColor = if (colors.isLight) style.color else colors.textPrimary,
                )
            }
            lesson.groupNo?.let { group ->
                GlassBadge(text = "Grupa $group")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        DetailInfoRow(
            icon = Icons.Outlined.Schedule,
            label = "Godziny",
            value = timeLabel,
        )

        if (locationParts.isNotEmpty()) {
            DetailInfoRow(
                icon = Icons.Outlined.MeetingRoom,
                label = "Miejsce",
                value = locationParts.joinToString(" · "),
            )
        }

        if (lecturersDisplay.isNotEmpty()) {
            DetailInfoRow(
                icon = Icons.Outlined.Person,
                label = "Prowadzący",
                value = lecturersDisplay,
            )
        }

        cleanDetailText(lesson.courseId)?.let { cid ->
            DetailInfoRow(
                icon = Icons.Outlined.School,
                label = "Kod przedmiotu",
                value = cid,
            )
        }

        if (onSaveNote != null) {
            Spacer(modifier = Modifier.height(10.dp))
            InlineLessonNoteCard(
                lesson = lesson,
                linkedNote = linkedNote,
                onSaveNote = onSaveNote,
            )
        }

        if (showPlanSection) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Sprawdź plan",
                style = MaterialTheme.typography.labelMedium.copy(color = colors.textTertiary),
            )
            Spacer(modifier = Modifier.height(8.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onCheckLecturerPlan != null) {
                    lecturerList.forEach { lecturer ->
                        val label = cleanDetailText(PolslHubViewModel.lecturerPlainName(lecturer)) ?: lecturer
                        PlanChip(
                            text = label,
                            icon = Icons.Outlined.Person,
                            onClick = {
                                focusManager.clearFocus(force = true)
                                onDismiss()
                                onCheckLecturerPlan(lecturer)
                            },
                        )
                    }
                }
                if (roomNumber != null && onCheckRoomPlan != null) {
                    PlanChip(
                        text = "Sala ${cleanDetailText(roomNumber) ?: roomNumber}",
                        icon = Icons.Outlined.MeetingRoom,
                        onClick = {
                            focusManager.clearFocus(force = true)
                            onDismiss()
                            onCheckRoomPlan(roomNumber, lesson.building)
                        },
                    )
                }
            }
        }
    }
}

private fun cleanDetailText(raw: String?): String? =
    raw?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.isNotEmpty() }

@Composable
private fun PlanChip(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    GlassPill(
        modifier = Modifier.focusProperties { canFocus = false },
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 220.dp),
        )
    }
}

/**
 * Height-bounded dialog: fixed header, scrollable body, pinned footer.
 * On narrow screens it is a bottom sheet; on wide ones a centered card.
 */
@Composable
private fun LessonSheetDialog(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String?,
    footer: (@Composable ColumnScope.(closeThen: (() -> Unit) -> Unit) -> Unit)?,
    body: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var dragPx by remember { mutableFloatStateOf(0f) }
    var shown by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        animate(0f, 1f, animationSpec = tween(260, easing = FastOutSlowInEasing)) { v, _ -> shown = v }
    }

    // [then] replaces onDismiss once the slide-out finishes (it must clear the sheet state itself).
    fun close(then: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        focusManager.clearFocus(force = true)
        scope.launch {
            val target = if (sheetHeightPx > 0f) sheetHeightPx else 2000f
            animate(dragPx, target, animationSpec = tween(220, easing = FastOutLinearInEasing)) { v, _ -> dragPx = v }
            if (then != null) then() else onDismiss()
        }
    }

    fun settle(velocityY: Float) {
        if (closing) return
        if (dragPx > sheetHeightPx * 0.25f || velocityY > 1500f) {
            close()
        } else {
            scope.launch {
                animate(dragPx, 0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ -> dragPx = v }
            }
        }
    }

    val nestedConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && dragPx > 0f && !closing) {
                    val new = (dragPx + available.y).coerceAtLeast(0f)
                    val consumed = new - dragPx
                    dragPx = new
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput && !closing) {
                    dragPx += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragPx > 0f && !closing) {
                    settle(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }
    val headerDragState = rememberDraggableState { delta ->
        if (!closing) dragPx = (dragPx + delta).coerceAtLeast(0f)
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    PlatformBackHandler(enabled = !closing) { close() }

    // In-tree overlay (no platform Dialog window) so insets/edge-to-edge behave.
    run {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { e ->
                    if (e.key == Key.Escape && e.type == KeyEventType.KeyDown) { close(); true } else false
                }
                .focusable(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val isSheet = maxWidth < 600.dp
            val shape = if (isSheet) {
                RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            } else {
                RoundedCornerShape(28.dp)
            }
            val overlayInsets = rememberOverlayWindowInsets()
            val statusTop = overlayInsets.statusTop
            val navBottom = overlayInsets.navBottom
            val imeBottom = overlayInsets.imeBottom
            val sheetBottomPad = (maxOf(navBottom + 6.dp, 24.dp) - imeBottom).coerceAtLeast(14.dp)
            val maxSheetHeight = minOf(maxHeight * 0.92f, maxHeight - statusTop - imeBottom - 8.dp)
                .coerceAtLeast(160.dp)
            val scrollState = rememberScrollState()

            val frac = if (sheetHeightPx > 0f) (dragPx / sheetHeightPx).coerceIn(0f, 1f) else 0f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (if (rememberOverlayBlur()) 0.3f else 0.5f) * shown * (1f - frac)))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() },
            )
            Column(
                modifier = Modifier
                    .padding(bottom = imeBottom)
                    .then(if (isSheet) Modifier else Modifier.padding(horizontal = 20.dp, vertical = 24.dp))
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .align(if (isSheet) Alignment.BottomCenter else Alignment.Center)
                    .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                    .graphicsLayer {
                        val h = if (sheetHeightPx > 0f) sheetHeightPx else size.height
                        translationY = dragPx + (1f - shown) * (if (isSheet) h else h * 0.15f)
                        alpha = if (isSheet) 1f else shown
                    }
                    .overlayCard(shape)
                    .border(1.dp, colors.strongBevelBrush, shape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Column(
                    modifier = if (isSheet) {
                        Modifier.draggable(
                            state = headerDragState,
                            orientation = Orientation.Vertical,
                            onDragStopped = { v -> settle(v) },
                        )
                    } else Modifier,
                ) {
                if (isSheet) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(colors.textTertiary.copy(alpha = 0.45f)),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 22.dp, top = if (isSheet) 10.dp else 22.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium.copy(color = colors.textPrimary),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.glassSubtleTint)
                            .border(0.75.dp, colors.borderTop, CircleShape)
                            .focusProperties { canFocus = false }
                            .interactiveClick(onClick = { close() }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Zamknij",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.borderTop.copy(alpha = if (scrollState.canScrollBackward) 1f else 0f)),
                )
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .nestedScroll(nestedConnection)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    content = body,
                )
                if (footer != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.borderTop.copy(alpha = if (scrollState.canScrollForward) 1f else 0.5f)),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 22.dp,
                                end = 22.dp,
                                top = 14.dp,
                                bottom = if (isSheet) sheetBottomPad else 14.dp,
                            ),
                        content = { footer { then -> close(then) } },
                    )
                } else if (isSheet) {
                    Spacer(modifier = Modifier.height(sheetBottomPad))
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

/** Provided by the app root: opens the given note id in the Notes tab (null when unavailable). */
val LocalOpenLessonNote = androidx.compose.runtime.staticCompositionLocalOf<((String) -> Unit)?> { null }

@Composable
fun InlineLessonNoteCard(
    lesson: Lesson,
    linkedNote: StudentNote?,
    onSaveNote: (
        id: String?,
        title: String,
        body: String,
        lessonId: String?,
        courseId: String?,
        courseName: String?,
        pinned: Boolean,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    var editing by remember(lesson.id, linkedNote?.id) { mutableStateOf(false) }
    var expanded by remember(lesson.id, linkedNote?.id) { mutableStateOf(false) }
    val openNote = LocalOpenLessonNote.current
    var draftTitle by remember(lesson.id, linkedNote?.id, linkedNote?.title) {
        mutableStateOf(linkedNote?.title ?: lesson.courseName)
    }
    var draftBody by remember(lesson.id, linkedNote?.id, linkedNote?.body) {
        mutableStateOf(linkedNote?.body.orEmpty())
    }

    val canExpand = !editing && linkedNote != null &&
        (linkedNote.body.isNotBlank() || linkedNote.title.isNotBlank())
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.glassSubtleTint)
            .border(0.75.dp, colors.borderTop, RoundedCornerShape(14.dp))
            .then(if (canExpand) Modifier.interactiveClick { expanded = !expanded } else Modifier)
            .animateContentSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.StickyNote2,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Notatka do zajęć",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }

        if (!editing) {
            if (linkedNote != null) {
                if (linkedNote.title.isNotBlank() && linkedNote.title != lesson.courseName) {
                    Text(
                        text = linkedNote.title,
                        style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary),
                        maxLines = if (expanded) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (linkedNote.body.isNotBlank()) {
                    Text(
                        text = linkedNote.body,
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        maxLines = if (expanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NoteTextAction("Edytuj", Icons.Outlined.Edit) { editing = true }
                    if (openNote != null) {
                        NoteTextAction("Otwórz w Notatkach", Icons.AutoMirrored.Outlined.OpenInNew) {
                            openNote(linkedNote.id)
                        }
                    }
                }
            } else {
                NoteTextAction("Dodaj notatkę", Icons.Outlined.Add) { editing = true }
            }
        } else {
            val bodyFocusRequester = remember { FocusRequester() }
            GlassTextField(
                value = draftTitle,
                onValueChange = { draftTitle = it },
                label = "Tytuł",
                placeholder = lesson.courseName,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { bodyFocusRequester.requestFocus() }),
            )
            GlassTextField(
                value = draftBody,
                onValueChange = { draftBody = it },
                label = "Treść",
                placeholder = "Wpisz notatkę do zajęć...",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                focusRequester = bodyFocusRequester,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassActionButton(
                    text = "Anuluj",
                    compact = true,
                    onClick = {
                        focusManager.clearFocus(force = true)
                        draftTitle = linkedNote?.title ?: lesson.courseName
                        draftBody = linkedNote?.body.orEmpty()
                        editing = false
                    },
                    modifier = Modifier.focusProperties { canFocus = false },
                )
                GlassActionButton(
                    text = "Zapisz",
                    icon = Icons.Outlined.Check,
                    compact = true,
                    enabled = draftTitle.isNotBlank() || draftBody.isNotBlank(),
                    accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                    onClick = {
                        focusManager.clearFocus(force = true)
                        onSaveNote(
                            linkedNote?.id,
                            draftTitle,
                            draftBody,
                            linkedNote?.lessonId ?: lesson.id,
                            linkedNote?.courseId ?: lesson.courseId,
                            linkedNote?.courseName ?: lesson.courseName,
                            linkedNote?.pinned ?: false,
                        )
                        editing = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusProperties { canFocus = false },
                )
            }
        }
    }
}

/** Small flat accent text action (icon + label), no filled background. */
@Composable
private fun NoteTextAction(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                color = colors.accent,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
        )
    }
}

@Composable
fun AssignmentDetailDialog(
    assignment: MoodleAssignment?,
    instanceDisplayName: String?,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    var retainedAssignment by remember { mutableStateOf(assignment) }
    var retainedInstanceName by remember { mutableStateOf(instanceDisplayName) }
    if (assignment != null) {
        retainedAssignment = assignment
        retainedInstanceName = instanceDisplayName
    }
    val target = retainedAssignment ?: return
    val visible = assignment != null
    val colors = LocalPolslColors.current
    val countdown = DateTimeFormatters.countdown(target.dueEpochMs)

    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = target.name,
        subtitle = target.courseName ?: retainedInstanceName,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassBadge(
                text = countdown.compactLabel,
                backgroundColor = if (countdown.isUrgent24h) colors.urgentTint else colors.moodleTint,
            )
            retainedInstanceName?.let { GlassBadge(text = it) }
            if (target.submitted) {
                GlassBadge(
                    text = "Wysłano",
                    backgroundColor = colors.accentEmerald.copy(alpha = if (colors.isLight) 0.14f else 0.28f),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        DetailInfoRow(
            icon = Icons.Outlined.Schedule,
            label = "Termin oddania",
            value = DateTimeFormatters.formatShortDateTime(target.dueEpochMs),
        )

        target.cutoffEpochMs?.let { cutoff ->
            DetailInfoRow(
                icon = Icons.Outlined.Schedule,
                label = "Ostateczne zamknięcie",
                value = DateTimeFormatters.formatShortDateTime(cutoff),
            )
        }

        target.description?.takeIf { it.isNotBlank() }?.let { desc ->
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.glassSubtleTint)
                    .border(0.75.dp, colors.borderTop, RoundedCornerShape(14.dp))
                    .padding(14.dp),
            ) {
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                )
            }
        }

        val url = target.url?.takeIf { it.startsWith("https://platforma.polsl.pl/") }
        if (url != null) {
            Spacer(modifier = Modifier.height(16.dp))
            GlassActionButton(
                text = "Otwórz w Moodle",
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                onClick = { if (visible) onOpenUrl(url) },
                modifier = Modifier.fillMaxWidth(),
                accent = if (colors.isLight) colors.accentCoral else colors.accentCoral.copy(alpha = 0.45f),
            )
        }
    }
}

@Composable
fun UsosOAuthDialog(
    dialogState: UsosOAuthDialogState,
    hasConsumerCredentials: Boolean,
    onStartLogin: (forcePinMode: Boolean) -> Unit,
    onSubmitPin: (String) -> Unit,
    onReopenBrowser: () -> Unit,
    onSaveConsumerKeys: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val visible = dialogState !is UsosOAuthDialogState.Hidden
    var retainedState by remember { mutableStateOf(dialogState) }
    if (visible) retainedState = dialogState

    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "Logowanie do USOS",
        subtitle = "Logowanie odbywa się przez stronę CAS Politechniki Śląskiej. Aplikacja nie poznaje Twojego hasła.",
    ) {
        val colors = LocalPolslColors.current
        val focusManager = LocalFocusManager.current
        var pinInput by remember { mutableStateOf("") }
        var consumerKeyInput by remember { mutableStateOf("") }
        var consumerSecretInput by remember { mutableStateOf("") }
        val consumerSecretFocusRequester = remember { FocusRequester() }
        var showKeysForm by remember(hasConsumerCredentials) { mutableStateOf(!hasConsumerCredentials) }
        LaunchedEffect(visible) {
            if (visible) {
                pinInput = ""
                consumerKeyInput = ""
                consumerSecretInput = ""
                showKeysForm = !hasConsumerCredentials
            }
        }

        when (val activeState = retainedState) {
            UsosOAuthDialogState.Hidden -> Unit
            UsosOAuthDialogState.Starting -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = colors.accent,
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = "Przygotowuję połączenie z USOS...",
                        style = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    )
                }
            }

            is UsosOAuthDialogState.AwaitingVerification -> {
                Text(
                    text = if (activeState.isLoopbackMode) {
                        "Otwarto przeglądarkę. Zaloguj się przez CAS PŚ i kliknij „Zezwól” — powrót do PolslHub nastąpi automatycznie."
                    } else {
                        "Zaloguj się w otwartej przeglądarce przez CAS PŚ i potwierdź zgodę."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                )
                Spacer(modifier = Modifier.height(12.dp))
                GlassActionButton(
                    text = "Otwórz stronę logowania ponownie",
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    onClick = onReopenBrowser,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (activeState.allowManualPin) {
                    Spacer(modifier = Modifier.height(16.dp))
                    GlassTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it },
                        label = "Kod weryfikacyjny (PIN) — jeśli USOS wyświetlił PIN",
                        placeholder = "np. 12345678",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus(force = true)
                                if (pinInput.isNotBlank()) onSubmitPin(pinInput)
                            },
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassActionButton(
                            text = "Zatwierdź PIN",
                            icon = Icons.Outlined.Check,
                            onClick = {
                                focusManager.clearFocus(force = true)
                                onSubmitPin(pinInput)
                            },
                            enabled = pinInput.isNotBlank(),
                            accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f),
                        )
                        if (activeState.isLoopbackMode) {
                            GlassActionButton(
                                text = "Tryb PIN",
                                onClick = { onStartLogin(true) },
                            )
                        }
                    }
                }
            }

            UsosOAuthDialogState.Exchanging -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = colors.accentEmerald,
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = "Zapisuję sesję USOS...",
                        style = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    )
                }
            }

            is UsosOAuthDialogState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.urgentTint)
                        .border(1.dp, colors.accentRose.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    Text(
                        text = activeState.message,
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))

                if (showKeysForm || !hasConsumerCredentials) {
                    GlassTextField(
                        value = consumerKeyInput,
                        onValueChange = { consumerKeyInput = it },
                        label = "USOS Consumer Key (z usosapi.polsl.pl/developers/)",
                        placeholder = "Wklej Consumer Key",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { consumerSecretFocusRequester.requestFocus() },
                        ),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassTextField(
                        value = consumerSecretInput,
                        onValueChange = { consumerSecretInput = it },
                        label = "USOS Consumer Secret",
                        placeholder = "Wklej Consumer Secret",
                        visualTransformation = PasswordVisualTransformation(),
                        focusRequester = consumerSecretFocusRequester,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus(force = true)
                                if (consumerKeyInput.isNotBlank() && consumerSecretInput.isNotBlank()) {
                                    onSaveConsumerKeys(consumerKeyInput, consumerSecretInput)
                                    onStartLogin(false)
                                }
                            },
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassActionButton(
                        text = "Zapisz klucze i zaloguj",
                        icon = Icons.Outlined.Key,
                        onClick = {
                            focusManager.clearFocus(force = true)
                            onSaveConsumerKeys(consumerKeyInput, consumerSecretInput)
                            onStartLogin(false)
                        },
                        enabled = consumerKeyInput.isNotBlank() && consumerSecretInput.isNotBlank(),
                        accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassActionButton(
                            text = "Spróbuj ponownie",
                            onClick = { onStartLogin(false) },
                            accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f),
                        )
                        GlassActionButton(
                            text = "Klucze API",
                            onClick = { showKeysForm = true },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddPlanDialog(
    state: PolslHubUiState,
    onDismiss: () -> Unit,
    onSelectTab: (AddPlanTab) -> Unit,
    onTeacherQueryChange: (String) -> Unit,
    onSearchTeachers: () -> Unit,
    onAddLecturer: (pl.polslhub.usos.UsosTeacherSearchItem) -> Unit,
    onSelectBuilding: (String) -> Unit,
    onAddRoom: (pl.polslhub.usos.UsosRoomDto, String?) -> Unit,
    onAddGroup: (unitId: String, groupNumber: String, displayName: String) -> Unit,
) {
    val visible = state.showAddPlanDialog
    var retainedState by remember { mutableStateOf(state) }
    if (visible) retainedState = state

    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "Dodaj dodatkowy plan",
        subtitle = "Pobierz plan prowadzącego, sali lub grupy zajęciowej z USOS.",
    ) {
        val activeState = retainedState
        val colors = LocalPolslColors.current
        val focusManager = LocalFocusManager.current
        var unitIdInput by remember { mutableStateOf("") }
        var groupNumberInput by remember { mutableStateOf("") }
        var groupNameInput by remember { mutableStateOf("") }
        LaunchedEffect(visible) {
            if (visible) {
                unitIdInput = ""
                groupNumberInput = ""
                groupNameInput = ""
            }
        }

        SegmentedPillBar(
            options = AddPlanTab.entries.map { it to it.label },
            selected = activeState.addPlanTab,
            onSelect = {
                focusManager.clearFocus(force = true)
                onSelectTab(it)
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(16.dp))

        when (activeState.addPlanTab) {
            AddPlanTab.LECTURER -> {
                GlassTextField(
                    value = activeState.teacherQuery,
                    onValueChange = onTeacherQueryChange,
                    label = "Nazwisko lub imię prowadzącego",
                    placeholder = "np. Kowalski",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(onSearch = {
                        focusManager.clearFocus(force = true)
                        onSearchTeachers()
                    }),
                )
                Spacer(modifier = Modifier.height(10.dp))
                GlassActionButton(
                    text = "Szukaj w USOS",
                    icon = Icons.Outlined.Search,
                    onClick = {
                        focusManager.clearFocus(force = true)
                        onSearchTeachers()
                    },
                    isLoading = activeState.isSearchingTeachers,
                    accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.42f),
                    modifier = Modifier.fillMaxWidth(),
                )
                activeState.teacherSearchError?.let { err ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = err, style = MaterialTheme.typography.bodyMedium.copy(color = colors.accentAmber))
                }
                if (activeState.teacherResults.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.glassSubtleTint)
                            .border(0.75.dp, colors.borderTop, RoundedCornerShape(16.dp))
                            .verticalScroll(rememberScrollState()),
                    ) {
                        activeState.teacherResults.forEachIndexed { idx, teacher ->
                            if (idx > 0) HairlineDivider()
                            FlatSettingsRow(
                                title = teacher.displayName,
                                subtitle = "ID: ${teacher.userId}",
                                leadingIcon = Icons.Outlined.Person,
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    onAddLecturer(teacher)
                                },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }

            AddPlanTab.ROOM -> {
                var roomFilter by remember(activeState.showAddPlanDialog, activeState.initialRoomSearchQuery) {
                    mutableStateOf(activeState.initialRoomSearchQuery.orEmpty())
                }
                SubtleSearchField(
                    query = roomFilter,
                    onQueryChange = { roomFilter = it },
                    placeholder = "Szukaj numeru sali (np. 102, 412)...",
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (activeState.isLoadingBuildings) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.accent, strokeWidth = 2.dp)
                        Text("Pobieram listę budynków...", style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary))
                    }
                }
                activeState.roomSearchError?.let { err ->
                    Text(text = err, style = MaterialTheme.typography.bodyMedium.copy(color = colors.accentAmber))
                }
                if (activeState.buildings.isNotEmpty()) {
                    Text("Wybierz budynek:", style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary))
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .heightIn(max = 150.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.glassSubtleTint)
                            .border(0.75.dp, colors.borderTop, RoundedCornerShape(16.dp))
                            .verticalScroll(rememberScrollState()),
                    ) {
                        activeState.buildings.forEachIndexed { idx, building ->
                            if (idx > 0) HairlineDivider()
                            val selected = building.id == activeState.selectedBuildingId
                            val buildingName = building.name?.localized() ?: building.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (selected) Modifier.background(colors.glassActivePillTint) else Modifier)
                                    .interactiveClick { onSelectBuilding(building.id) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.Apartment, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(buildingName, style = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                if (activeState.selectedBuildingId != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val selectedBuildingName = activeState.buildings.firstOrNull { it.id == activeState.selectedBuildingId }?.name?.localized()
                    if (activeState.isLoadingRooms) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.accent, strokeWidth = 2.dp)
                            Text("Pobieram sale...", style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary))
                        }
                    } else if (activeState.buildingRooms.isNotEmpty()) {
                        val filteredRooms = remember(activeState.buildingRooms, roomFilter) {
                            val q = roomFilter.trim().lowercase()
                            if (q.isEmpty()) {
                                activeState.buildingRooms
                            } else {
                                activeState.buildingRooms.filter { r ->
                                    r.number.lowercase().contains(q) ||
                                        r.type?.lowercase()?.contains(q) == true
                                }
                            }
                        }
                        Text("Wybierz salę (${filteredRooms.size}):", style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary))
                        Spacer(modifier = Modifier.height(8.dp))
                        if (filteredRooms.isEmpty()) {
                            Text(
                                text = "Brak sal pasujących do „${roomFilter.trim()}” w tym budynku.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 180.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.glassSubtleTint)
                                    .border(0.75.dp, colors.borderTop, RoundedCornerShape(16.dp))
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                filteredRooms.forEachIndexed { idx, room ->
                                    if (idx > 0) HairlineDivider()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .interactiveClick {
                                                focusManager.clearFocus(force = true)
                                                onAddRoom(room, selectedBuildingName)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Outlined.MeetingRoom, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Sala ${room.number}", style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary))
                                        }
                                        room.capacity?.let { cap ->
                                            Text("$cap miejsc", style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (roomFilter.isNotBlank() && activeState.buildings.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Wybierz budynek powyżej, aby przefiltrować sale dla „${roomFilter.trim()}”.",
                        style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                    )
                }
            }

            AddPlanTab.GROUP -> {
                val groupNumberFocusRequester = remember { FocusRequester() }
                val groupNameFocusRequester = remember { FocusRequester() }
                GlassTextField(
                    value = unitIdInput,
                    onValueChange = { unitIdInput = it },
                    label = "ID jednostki zajęć (unit_id z USOS)",
                    placeholder = "np. 123456",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { groupNumberFocusRequester.requestFocus() },
                    ),
                )
                Spacer(modifier = Modifier.height(10.dp))
                GlassTextField(
                    value = groupNumberInput,
                    onValueChange = { groupNumberInput = it },
                    label = "Numer grupy",
                    placeholder = "np. 1",
                    focusRequester = groupNumberFocusRequester,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { groupNameFocusRequester.requestFocus() },
                    ),
                )
                Spacer(modifier = Modifier.height(10.dp))
                GlassTextField(
                    value = groupNameInput,
                    onValueChange = { groupNameInput = it },
                    label = "Nazwa planu (opcjonalnie)",
                    placeholder = "np. Algorytmy - gr. 1",
                    focusRequester = groupNameFocusRequester,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus(force = true)
                            if (unitIdInput.isNotBlank() && groupNumberInput.toIntOrNull() != null) {
                                onAddGroup(unitIdInput, groupNumberInput, groupNameInput)
                            }
                        },
                    ),
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassActionButton(
                    text = "Dodaj plan grupy",
                    icon = Icons.Outlined.Groups,
                    onClick = {
                        focusManager.clearFocus(force = true)
                        onAddGroup(unitIdInput, groupNumberInput, groupNameInput)
                    },
                    enabled = unitIdInput.isNotBlank() && groupNumberInput.toIntOrNull() != null,
                    accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun MoodleLoginDialog(
    visible: Boolean,
    preselectedSlug: String?,
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onLogin: (slugOrUrl: String, displayName: String, username: String, password: String) -> Unit,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    val defaultPreset = remember(preselectedSlug) {
        preselectedSlug?.let { PolslMoodleCatalog.findBySlug(it) }
            ?: PolslMoodleCatalog.presets.firstOrNull { it.slug == "rau" }
            ?: PolslMoodleCatalog.presets.first()
    }
    var filter by remember { mutableStateOf("") }
    var selectedPreset by remember(preselectedSlug) { mutableStateOf(defaultPreset) }
    var customSlug by remember(preselectedSlug) { mutableStateOf(preselectedSlug ?: defaultPreset.slug) }
    var useCustom by remember { mutableStateOf(false) }
    // The faculty picker collapses once a faculty is chosen so the login fields stay above the keyboard.
    var pickerOpen by remember { mutableStateOf(true) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val usernameFocusRequester = remember { FocusRequester() }
    val passwordFocusRequester = remember { FocusRequester() }
    LaunchedEffect(visible) {
        if (visible) {
            filter = ""
            selectedPreset = defaultPreset
            customSlug = preselectedSlug ?: defaultPreset.slug
            useCustom = false
            pickerOpen = true
            username = ""
            password = ""
        }
    }
    val canSubmit = username.isNotBlank() && password.isNotBlank() && (!useCustom || customSlug.isNotBlank())
    val submitLogin = {
        focusManager.clearFocus(force = true)
        if (canSubmit && !isSubmitting) {
            val targetSlug = if (useCustom) customSlug else selectedPreset.slug
            val display = if (useCustom) "" else selectedPreset.displayName
            onLogin(targetSlug, display, username, password)
        }
    }

    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "Połącz wydział Moodle",
        subtitle = "platforma.polsl.pl · Zapisywany jest wyłącznie token mobilny (bez hasła).",
        footer = {
            GlassActionButton(
                text = "Zaloguj i połącz",
                icon = Icons.Outlined.Check,
                isLoading = isSubmitting,
                enabled = canSubmit,
                accent = if (colors.isLight) colors.accentCoral else colors.accentCoral.copy(alpha = 0.48f),
                onClick = submitLogin,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusProperties { canFocus = false },
            )
        },
    ) {
        val filteredPresets = remember(filter) {
            val q = filter.trim().lowercase()
            if (q.isEmpty()) {
                PolslMoodleCatalog.presets
            } else {
                PolslMoodleCatalog.presets.filter {
                    it.slug.contains(q) || it.displayName.lowercase().contains(q)
                }
            }
        }
        if (pickerOpen && !useCustom) {
            SubtleSearchField(
                query = filter,
                onQueryChange = { filter = it },
                placeholder = "Szukaj wydziału (np. rau, rm, sjo...)",
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .heightIn(max = 170.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.glassSubtleTint)
                    .border(0.75.dp, colors.borderTop, RoundedCornerShape(16.dp))
                    .verticalScroll(rememberScrollState()),
            ) {
                filteredPresets.forEachIndexed { idx, preset ->
                    if (idx > 0) HairlineDivider()
                    val isSelected = !useCustom && selectedPreset.slug == preset.slug
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isSelected) Modifier.background(colors.glassActivePillTint) else Modifier)
                            .interactiveClick {
                                useCustom = false
                                selectedPreset = preset
                                customSlug = preset.slug
                                pickerOpen = false
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassBadge(
                            text = preset.slug.uppercase(),
                            backgroundColor = if (isSelected) colors.accentCoral.copy(alpha = if (colors.isLight) 0.16f else 0.38f) else colors.glassSubtleTint,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (useCustom) "Własny adres platforma.polsl.pl" else "Wybrany: ${selectedPreset.baseUrl}",
                style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                modifier = Modifier.weight(1f),
            )
            GlassPill(
                onClick = {
                    if (useCustom) {
                        useCustom = false
                        pickerOpen = true
                    } else if (!pickerOpen) {
                        pickerOpen = true
                    } else {
                        useCustom = true
                    }
                },
            ) {
                Text(
                    text = if (useCustom || !pickerOpen) "Zmień wydział" else "Własny slug",
                    style = MaterialTheme.typography.labelMedium.copy(color = colors.textPrimary),
                )
            }
        }

        if (useCustom) {
            Spacer(modifier = Modifier.height(8.dp))
            GlassTextField(
                value = customSlug,
                onValueChange = { customSlug = it },
                label = "Slug lub URL na platforma.polsl.pl",
                placeholder = "np. rau lub https://platforma.polsl.pl/rau",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { usernameFocusRequester.requestFocus() },
                ),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        GlassTextField(
            value = username,
            onValueChange = { username = it },
            label = "Login Moodle (PŚ)",
            placeholder = "np. jkowalski",
            focusRequester = usernameFocusRequester,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(
                onNext = { passwordFocusRequester.requestFocus() },
            ),
        )
        Spacer(modifier = Modifier.height(10.dp))
        GlassTextField(
            value = password,
            onValueChange = { password = it },
            label = "Hasło Moodle",
            placeholder = "Hasło nie jest zapisywane",
            visualTransformation = PasswordVisualTransformation(),
            focusRequester = passwordFocusRequester,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submitLogin() }),
        )

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.urgentTint)
                    .border(1.dp, colors.accentRose.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text(text = errorMessage, style = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary))
            }
        }
    }
}

@Composable
fun ApiKeysDialog(
    visible: Boolean,
    hasConsumerCredentials: Boolean,
    hasConsumerOverride: Boolean,
    onSaveConsumerKeys: (String, String) -> Unit,
    onClearConsumerOverride: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    var keyInput by remember { mutableStateOf("") }
    var secretInput by remember { mutableStateOf("") }
    val secretFocusRequester = remember { FocusRequester() }
    LaunchedEffect(visible) {
        if (visible) {
            keyInput = ""
            secretInput = ""
        }
    }
    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "Klucze USOS API",
        subtitle = when {
            hasConsumerOverride -> "Własne klucze są zapisane bezpiecznie w magazynie systemu."
            hasConsumerCredentials -> "Domyślne klucze aplikacji są skonfigurowane."
            else -> "Wygeneruj parę Consumer Key / Secret na usosapi.polsl.pl/developers/."
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassActionButton(
                    text = "Zapisz klucze",
                    icon = Icons.Outlined.Check,
                    enabled = keyInput.isNotBlank() && secretInput.isNotBlank(),
                    accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                    modifier = Modifier
                        .weight(1f)
                        .focusProperties { canFocus = false },
                    onClick = {
                        focusManager.clearFocus(force = true)
                        onSaveConsumerKeys(keyInput, secretInput)
                        onDismiss()
                    },
                )
                if (hasConsumerOverride) {
                    GlassActionButton(
                        text = "Przywróć domyślne",
                        modifier = Modifier.focusProperties { canFocus = false },
                        onClick = {
                            focusManager.clearFocus(force = true)
                            onClearConsumerOverride()
                            onDismiss()
                        },
                    )
                }
            }
        },
    ) {
        GlassTextField(
            value = keyInput,
            onValueChange = { keyInput = it },
            label = "Nowy Consumer Key",
            placeholder = "Wpisz Consumer Key",
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Ascii,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(
                onNext = { secretFocusRequester.requestFocus() },
            ),
        )
        Spacer(modifier = Modifier.height(10.dp))
        GlassTextField(
            value = secretInput,
            onValueChange = { secretInput = it },
            label = "Nowy Consumer Secret",
            placeholder = "Wpisz Consumer Secret",
            visualTransformation = PasswordVisualTransformation(),
            focusRequester = secretFocusRequester,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus(force = true)
                    if (keyInput.isNotBlank() && secretInput.isNotBlank()) {
                        onSaveConsumerKeys(keyInput, secretInput)
                        onDismiss()
                    }
                },
            ),
        )
    }
}

private const val POLSLHUB_REPO_URL = "https://github.com/al3ksh/PolslHub"

@Composable
fun AboutAppDialog(
    visible: Boolean,
    onOpenUrl: (String) -> Unit = {},
    /** Hidden: tapping the emblem 7 times fires this (developer-options unlock). */
    onEmblemTap: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = LocalPolslColors.current
    var emblemTaps by remember { mutableStateOf(0) }
    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "O aplikacji PolslHub",
        subtitle = "Wersja ${pl.polslhub.config.AppBuildConfig.VERSION} · Made by al3ksh",
    ) {
        Row(
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = onEmblemTap != null,
            ) {
                emblemTaps += 1
                if (emblemTaps >= 7) {
                    emblemTaps = 0
                    onEmblemTap?.invoke()
                }
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PolslHubGeometricEmblem(size = 46.dp)
            Column {
                Text(
                    text = "PolslHub",
                    style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary),
                )
                Text(
                    text = "Prywatny asystent USOS i Moodle · dane wyłącznie lokalnie.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Security,
                contentDescription = null,
                tint = colors.accentEmerald,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = "Brak własnego serwera i telemetrii — połączenia sieciowe trafiają wyłącznie do oficjalnych serwerów PŚ (usosapi.polsl.pl, usoscas.polsl.pl oraz platforma.polsl.pl). Nie jest to oficjalna aplikacja Politechniki Śląskiej.",
                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.glassSubtleTint)
                .border(0.75.dp, colors.borderTop, RoundedCornerShape(14.dp))
                .interactiveClick { onOpenUrl(POLSLHUB_REPO_URL) }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Kod źródłowy na GitHubie",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(
                    text = "github.com/al3ksh/PolslHub · Made by al3ksh",
                    style = MaterialTheme.typography.labelMedium.copy(color = colors.accent),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Otwórz repozytorium GitHub",
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.glassSubtleTint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(17.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium.copy(color = colors.textTertiary))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}
