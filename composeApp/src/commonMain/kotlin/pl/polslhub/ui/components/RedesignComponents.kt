package pl.polslhub.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslShapes

// ---------------------------------------------------------------------------------------------
// Shared building blocks of the "calm" redesign (phase 1: Plan). Reusable by the other screens.
// ---------------------------------------------------------------------------------------------

/**
 * Large title header: accent caps eyebrow, ~30sp heavy title, grey subtitle and an optional
 * trailing slot (usually an avatar button).
 *
 * [collapse] returns 0f (expanded) .. 1f (collapsed). It is read in graphicsLayer lambdas only, so
 * driving it from a scroll state never recomposes the header. The layout height is constant on
 * purpose (robust inside pagers/lists): only the subtitle fades and the title shrinks slightly.
 */
@Composable
fun LargeTitleHeader(
    eyebrow: String?,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    collapse: () -> Float = { 0f },
    trailing: (@Composable RowScope.() -> Unit)? = null,
    /**
     * When set, [collapse] shrinks the header to one [compactTitle] line: big title / eyebrow /
     * subtitle fade out, the compact line fades in and the layout height lerps to
     * [COMPACT_HEADER_HEIGHT] (layout + draw phase only, no recomposition).
     */
    compactTitle: String? = null,
) {
    val colors = LocalPolslColors.current
    val compactPx = with(androidx.compose.ui.platform.LocalDensity.current) { COMPACT_HEADER_HEIGHT.roundToPx() }
    val shrink = if (compactTitle == null) Modifier else Modifier
        .layout { measurable, constraints ->
            val p = measurable.measure(constraints.copy(minHeight = 0))
            val f = collapse().coerceIn(0f, 1f)
            val h = (p.height + ((minOf(p.height, compactPx) - p.height) * f)).toInt()
            layout(p.width, h) { p.place(0, 0) }
        }
        .clipToBounds()
    Box(modifier = modifier.fillMaxWidth().then(shrink)) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (compactTitle == null) Modifier
                    else Modifier.graphicsLayer { alpha = (1f - 1.7f * collapse().coerceIn(0f, 1f)).coerceIn(0f, 1f) },
                ),
        ) {
            if (eyebrow != null) {
                Text(
                    text = eyebrow.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.accent,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = colors.textPrimary,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .graphicsLayer {
                        val s = 1f - 0.18f * collapse().coerceIn(0f, 1f)
                        scaleX = s
                        scaleY = s
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    },
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary, fontSize = 13.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .graphicsLayer { alpha = 1f - collapse().coerceIn(0f, 1f) },
                )
            }
        }
        if (trailing != null) {
            Row(
                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = trailing,
            )
        }
    }
    if (compactTitle != null) {
        Text(
            text = compactTitle,
            style = MaterialTheme.typography.titleMedium.copy(
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 8.dp, end = 64.dp)
                .graphicsLayer {
                    alpha = ((collapse().coerceIn(0f, 1f) - 0.35f) / 0.65f).coerceIn(0f, 1f)
                },
        )
    }
    }
}

/** Layout height of a fully collapsed [LargeTitleHeader] that has a compact title. */
val COMPACT_HEADER_HEIGHT = 44.dp

/** Short (<= 5 chars) uppercase label of a class type, e.g. WYK / LAB / ĆW / PROJ / SEM. */
fun typeTagLabel(classType: String?): String {
    val norm = classType?.trim()?.lowercase().orEmpty()
    return when {
        norm.isEmpty() -> "ZAJ"
        norm.startsWith("wyk") -> "WYK"
        norm.startsWith("lab") -> "LAB"
        norm.startsWith("ćw") || norm.startsWith("cw") -> "ĆW"
        norm.startsWith("proj") -> "PROJ"
        norm.startsWith("sem") -> "SEM"
        norm.startsWith("konw") -> "KONW"
        norm.startsWith("egz") -> "EGZ"
        norm.startsWith("kol") -> "KOL"
        else -> norm.take(4).uppercase()
    }
}

/** Small uppercase chip with a ~12% tint of [color]. */
@Composable
fun TypeTag(text: String, color: Color, modifier: Modifier = Modifier, compact: Boolean = false) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            color = color,
            fontSize = if (compact) 8.sp else 10.sp,
            lineHeight = if (compact) 10.sp else 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (compact) 0.2.sp else 0.6.sp,
        ),
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 4.dp else 6.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = if (compact) 3.dp else 6.dp, vertical = if (compact) 1.dp else 2.dp),
    )
}

/** [TypeTag] coloured and labelled from a lesson's class type (see [lessonStyleFor]). */
@Composable
fun LessonTypeTag(classType: String?, modifier: Modifier = Modifier, compact: Boolean = false) {
    val colors = LocalPolslColors.current
    TypeTag(typeTagLabel(classType), lessonStyleFor(classType, colors.isLight).color, modifier, compact)
}

/**
 * The only "prominent" surface of the redesign: soft accent tint, no shadow, 20dp corners. Use it
 * for the single most important item of a screen (e.g. the next lesson).
 */
@Composable
fun ProminentCard(
    modifier: Modifier = Modifier,
    tint: Color = LocalPolslColors.current.accent,
    shape: Shape = RoundedCornerShape(20.dp),
    content: @Composable () -> Unit,
) {
    val colors = LocalPolslColors.current
    Box(
        modifier = modifier
            .clip(shape)
            .background(tint.copy(alpha = if (colors.isLight) 0.10f else 0.18f)),
    ) { content() }
}

/**
 * Lightweight list row look: no shadow, optional hairline along the bottom edge. The hairline starts at
 * the row content ([inset]) so it never runs into the rounded corners of a row highlight. Rows that react
 * to hover on wide screens have no hairline: under a highlight it reads as a second border.
 */
@Composable
fun Modifier.lightRow(hairline: Boolean = false, inset: Dp = PolslShapes.RowInset): Modifier {
    if (!hairline) return this
    val color = LocalPolslColors.current.divider
    return this.drawBehind {
        drawLine(
            color = color,
            start = Offset(inset.toPx(), size.height),
            end = Offset(size.width - inset.toPx(), size.height),
            strokeWidth = 1f,
        )
    }
}


// ---------------------------------------------------------------------------------------------
// Long-press / context menu
// ---------------------------------------------------------------------------------------------

/**
 * One entry of [LongPressMenuBox]. A [destructive] entry is drawn red below a divider.
 * Optional [shortcut] (e.g. "N", "M", "R", "C") is shown as a right-aligned hint and triggers
 * the action while the menu is open.
 */
data class LongPressAction(
    val label: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val shortcut: String? = null,
    val onClick: () -> Unit,
)

/**
 * Wraps [content] so that:
 *  - tap -> [onClick];
 *  - long press (touch / mouse) or right click (desktop) -> haptic LongPress, the content is pressed
 *    in slightly (never past its own bounds) and a rounded popup menu with [actions] opens anchored to the content.
 * The hover and open highlights are drawn only here, in [shape]; [content] must not add its own.
 * Empty [actions] degrades to a plain clickable with hover + hand cursor.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LongPressMenuBox(
    actions: List<LongPressAction>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = PolslShapes.Row,
    content: @Composable () -> Unit,
) {
    val colors = LocalPolslColors.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset(24.dp, 0.dp)) }
    var boxHeightPx by remember { mutableStateOf(0) }
    val scale = animateFloatAsState(
        targetValue = if (expanded) 0.985f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "lpScale",
    )
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOpenLongPressMenu by rememberUpdatedState {
        menuOffset = DpOffset(24.dp, 0.dp)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        expanded = true
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .onSizeChanged { boxHeightPx = it.height }
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .then(
                    when {
                        expanded -> Modifier
                            .clip(shape)
                            .background(colors.dialogSurface.copy(alpha = 1f))
                            .border(1.dp, colors.accent.copy(alpha = 0.35f), shape)
                        hovered -> Modifier
                            .clip(shape)
                            .background(colors.hoverFill)
                        else -> Modifier
                    },
                )
                .then(
                    if (actions.isEmpty()) Modifier else Modifier.pointerInput(actions.isNotEmpty()) {
                        // Desktop right click opens the same menu near the pointer.
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                                    val pos = ev.changes.firstOrNull()?.position
                                    ev.changes.forEach { it.consume() }
                                    menuOffset = if (pos != null) {
                                        with(density) {
                                            DpOffset(pos.x.toDp(), (pos.y - boxHeightPx).toDp())
                                        }
                                    } else {
                                        DpOffset(24.dp, 0.dp)
                                    }
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    expanded = true
                                }
                            }
                        }
                    },
                )
                .clip(shape)
                .pointerHoverIcon(PointerIcon.Hand)
                .hoverable(interactionSource = interaction)
                .then(
                    if (actions.isEmpty()) {
                        Modifier.clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = latestOnClick,
                        )
                    } else {
                        // Frame-clock long-press detection so a slow frame (e.g. heavy blur or GC pause)
                        // never turns a short tap into a spurious long-press while still opening the menu
                        // immediately after longPressTimeoutMillis of held frame time.
                        Modifier
                            .semantics(mergeDescendants = true) {
                                onClick(action = { latestOnClick(); true })
                                onLongClick(action = { latestOpenLongPressMenu(); true })
                            }
                            .pointerInput(true) {
                                coroutineScope {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = true)
                                        if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                                        val longPressNanos = viewConfiguration.longPressTimeoutMillis * 1_000_000L
                                        var longPressed = false
                                        val longPressJob = launch {
                                            val startFrameNanos = withFrameNanos { it }
                                            while (true) {
                                                val nowNanos = withFrameNanos { it }
                                                if (nowNanos - startFrameNanos >= longPressNanos) {
                                                    longPressed = true
                                                    latestOpenLongPressMenu()
                                                    break
                                                }
                                            }
                                        }
                                        var upOrNull: PointerInputChange? = null
                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Main)
                                                if (event.changes.all { it.changedToUp() }) {
                                                    upOrNull = event.changes.firstOrNull()
                                                    break
                                                }
                                                val cancelled = event.changes.any { change ->
                                                    change.isConsumed ||
                                                        change.isOutOfBounds(size, extendedTouchPadding) ||
                                                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                                                }
                                                if (cancelled) break
                                                val consumeCheck = awaitPointerEvent(PointerEventPass.Final)
                                                if (consumeCheck.changes.any { it.isConsumed }) break
                                            }
                                        } finally {
                                            longPressJob.cancel()
                                        }
                                        val up = upOrNull
                                        if (up != null && !up.isConsumed) {
                                            up.consume()
                                            if (!longPressed) {
                                                latestOnClick()
                                            }
                                        }
                                    }
                                }
                            }
                    },
                ),
        ) { content() }

        if (actions.isNotEmpty()) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = overlayContainerColor(),
                shadowElevation = 0.dp,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.overlayCard(RoundedCornerShape(18.dp)),
                offset = menuOffset,
            ) {
                val menuFocusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) {
                    runCatching { menuFocusRequester.requestFocus() }
                }
                Column(
                    modifier = Modifier
                        .widthIn(min = 220.dp)
                        .padding(horizontal = 4.dp)
                        .focusRequester(menuFocusRequester)
                        .focusable()
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.type != KeyEventType.KeyDown ||
                                keyEvent.isCtrlPressed ||
                                keyEvent.isAltPressed ||
                                keyEvent.isMetaPressed
                            ) {
                                false
                            } else if (keyEvent.key == Key.Escape) {
                                expanded = false
                                true
                            } else {
                                val pressedChar = keyEvent.utf16CodePoint
                                    .takeIf { it > 0 }
                                    ?.let { Char(it).uppercaseChar().toString() }
                                val matched = actions.firstOrNull { action ->
                                    val sc = action.shortcut?.trim()?.uppercase()
                                    !sc.isNullOrEmpty() && (sc == pressedChar || matchesShortcutKey(sc, keyEvent.key))
                                }
                                if (matched != null) {
                                    expanded = false
                                    matched.onClick()
                                    true
                                } else {
                                    false
                                }
                            }
                        },
                ) {
                    actions.forEach { action ->
                        if (action.destructive) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp),
                                color = colors.divider,
                            )
                        }
                        val fg = if (action.destructive) colors.accentRose else colors.textPrimary
                        val itemInteraction = remember(action.label) { MutableInteractionSource() }
                        val itemHovered by itemInteraction.collectIsHoveredAsState()
                        val itemBg = if (itemHovered) {
                            if (action.destructive) {
                                colors.accentRose.copy(alpha = if (colors.isLight) 0.10f else 0.16f)
                            } else {
                                colors.accent.copy(alpha = if (colors.isLight) 0.12f else 0.18f)
                            }
                        } else {
                            Color.Transparent
                        }
                        DropdownMenuItem(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(itemBg)
                                .pointerHoverIcon(PointerIcon.Hand),
                            interactionSource = itemInteraction,
                            text = {
                                Text(
                                    action.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = if (itemHovered && !action.destructive) colors.textPrimary else fg,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                            },
                            leadingIcon = {
                                Icon(action.icon, null, tint = fg, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = action.shortcut?.let { hint ->
                                {
                                    Text(
                                        text = hint,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.textTertiary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }
                            },
                            onClick = {
                                expanded = false
                                action.onClick()
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun matchesShortcutKey(shortcut: String, key: Key): Boolean = when (shortcut) {
    "A" -> key == Key.A
    "B" -> key == Key.B
    "C" -> key == Key.C
    "D" -> key == Key.D
    "E" -> key == Key.E
    "F" -> key == Key.F
    "G" -> key == Key.G
    "H" -> key == Key.H
    "I" -> key == Key.I
    "J" -> key == Key.J
    "K" -> key == Key.K
    "L" -> key == Key.L
    "M" -> key == Key.M
    "N" -> key == Key.N
    "O" -> key == Key.O
    "P" -> key == Key.P
    "Q" -> key == Key.Q
    "R" -> key == Key.R
    "S" -> key == Key.S
    "T" -> key == Key.T
    "U" -> key == Key.U
    "V" -> key == Key.V
    "W" -> key == Key.W
    "X" -> key == Key.X
    "Y" -> key == Key.Y
    "Z" -> key == Key.Z
    "0" -> key == Key.Zero
    "1" -> key == Key.One
    "2" -> key == Key.Two
    "3" -> key == Key.Three
    "4" -> key == Key.Four
    "5" -> key == Key.Five
    "6" -> key == Key.Six
    "7" -> key == Key.Seven
    "8" -> key == Key.Eight
    "9" -> key == Key.Nine
    else -> false
}

// ---------------------------------------------------------------------------------------------
// Short text helpers (lesson location / teachers)
// ---------------------------------------------------------------------------------------------

private val FACULTY_ABBREVIATIONS = listOf(
    "materiałowej" to "WIMiC",
    "automatyki" to "AEI",
    "elektryczny" to "WE",
    "budownictwa" to "WB",
    "architektury" to "WA",
    "chemiczny" to "WCh",
    "górnictwa" to "WGIBP",
    "środowiska i energetyki" to "WIŚiE",
    "biomedycznej" to "WIB",
    "matematyki stosowanej" to "WMS",
    "mechaniczny technologiczny" to "MT",
    "inżynierii mechanicznej" to "MT",
    "organizacji i zarządzania" to "WOiZ",
    "transportu" to "WTiIL",
)

/** "Wydział Inżynierii Materiałowej i Cyfr…" -> "WIMiC"; unknown faculties -> acronym of capital words. */
fun shortFaculty(building: String?): String? {
    val b = building?.trim()?.trimEnd('…', '.')?.takeIf { it.isNotEmpty() } ?: return null
    val lower = b.lowercase()
    FACULTY_ABBREVIATIONS.firstOrNull { lower.contains(it.first) }?.let { return it.second }
    if (lower.startsWith("wydział") || lower.startsWith("wydzial")) {
        val acr = b.split(' ', ',').drop(1)
            .filter { it.isNotEmpty() && it[0].isUpperCase() }
            .joinToString("") { it.take(1) }
        if (acr.length >= 2) return "W$acr"
    }
    return b
}

/**
 * "Sala 4001 (OLIMP)" + "Wydział Inżynierii Materiałowej…" -> "4001 OLIMP · WIMiC".
 * A parenthesised number (capacity, e.g. "1083 (175)") is dropped; a parenthesised name is kept.
 */
fun shortLocation(room: String?, building: String?): String {
    val roomShort = room?.trim()
        ?.removePrefix("Sala ")?.removePrefix("sala ")?.removePrefix("s. ")
        ?.let { raw ->
            Regex("""\(([^)]*)\)""").replace(raw) { m ->
                val inner = m.groupValues[1].trim()
                if (inner.all { it.isDigit() } ) "" else inner
            }
        }
        ?.replace(Regex("\\s+"), " ")?.trim()
        ?.takeIf { it.isNotEmpty() }
    return listOfNotNull(roomShort, shortFaculty(building)).joinToString(" · ")
}

/** Room number only (what "Kopiuj salę" puts on the clipboard), without capacity. */
fun roomForClipboard(room: String?): String? =
    room?.trim()?.removePrefix("Sala ")?.replace(Regex("""\s*\(\s*\d+\s*\)"""), "")?.trim()?.takeIf { it.isNotEmpty() }

private val TITLE_TOKENS = setOf("dr", "prof", "mgr", "inż", "hab", "lic", "doc", "ks", "zw", "nadzw", "dyd", "hon")

/** "Dr inż. Adam Opara, Dr hab. Jan Kowalski" -> "dr inż. A. Opara +1". */
fun shortTeachers(lecturers: String?): String? {
    val parts = lecturers?.split(',', ';')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    if (parts.isEmpty()) return null
    val first = parts.first().split(' ').filter { it.isNotEmpty() }
    val titles = first.takeWhile { it.trimEnd('.').lowercase() in TITLE_TOKENS }
    val names = first.drop(titles.size)
    val short = when {
        names.size >= 2 -> "${names.first().take(1)}. ${names.last()}"
        names.size == 1 -> names.first()
        else -> ""
    }
    val head = (titles.map { it.lowercase() } + short).filter { it.isNotEmpty() }.joinToString(" ")
    return if (parts.size > 1) "$head +${parts.size - 1}" else head
}
