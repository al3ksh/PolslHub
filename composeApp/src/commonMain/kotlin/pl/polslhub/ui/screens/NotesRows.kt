package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.polslhub.model.StudentNote
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.ProminentCard
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.components.lightRow
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

internal class NoteGroup(
    val label: String,
    /** Rendered as a [ProminentNote] above [rest] (single-column layouts only). */
    val prominent: StudentNote?,
    val rest: List<StudentNote>,
)

/** Pinned first, then by age: "Dziś", "Ostatnie 7 dni", "Starsze". Input order is preserved. */
internal fun groupNotes(notes: List<StudentNote>, prominentFirstPinned: Boolean): List<NoteGroup> {
    if (notes.isEmpty()) return emptyList()
    val now = DateTimeFormatters.nowMs()
    val todayStart = DateTimeFormatters.dayBounds(DateTimeFormatters.today(now)).first
    val weekStart = todayStart - 6L * 24L * 3_600_000L
    val pinned = notes.filter { it.pinned }
    val rest = notes.filterNot { it.pinned }
    val out = mutableListOf<NoteGroup>()
    if (pinned.isNotEmpty()) {
        out += if (prominentFirstPinned) {
            NoteGroup("Przypięte", pinned.first(), pinned.drop(1))
        } else {
            NoteGroup("Przypięte", null, pinned)
        }
    }
    val today = rest.filter { it.updatedAtEpochMs >= todayStart }
    val week = rest.filter { it.updatedAtEpochMs in weekStart until todayStart }
    val older = rest.filter { it.updatedAtEpochMs < weekStart }
    if (today.isNotEmpty()) out += NoteGroup("Dziś", null, today)
    if (week.isNotEmpty()) out += NoteGroup("Ostatnie 7 dni", null, week)
    if (older.isNotEmpty()) out += NoteGroup("Starsze", null, older)
    return out
}

/** Long-press / right-click actions backed by existing view-model callbacks only. */
@Composable
internal fun noteActions(
    note: StudentNote,
    onTogglePin: (String) -> Unit,
    onDelete: (String) -> Unit,
): List<LongPressAction> {
    val clipboard = LocalClipboardManager.current
    return listOf(
        LongPressAction(
            label = if (note.pinned) "Odepnij" else "Przypnij",
            icon = if (note.pinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
            onClick = { onTogglePin(note.id) },
        ),
        LongPressAction(
            label = "Kopiuj treść",
            icon = Icons.Outlined.ContentCopy,
            onClick = {
                val text = listOf(note.title, note.body).filter { it.isNotBlank() }.joinToString("\n\n")
                clipboard.setText(AnnotatedString(text))
            },
        ),
        LongPressAction(
            label = "Usuń",
            icon = Icons.Outlined.DeleteOutline,
            destructive = true,
            onClick = { onDelete(note.id) },
        ),
    )
}

@Composable
internal fun courseColor(name: String?): Color {
    val c = LocalPolslColors.current
    if (name.isNullOrBlank()) return c.textTertiary
    val palette = listOf(c.accent, c.accentAmber, c.accentEmerald, c.accentBlue, c.accentRose)
    return palette[(name.lowercase().hashCode() and Int.MAX_VALUE) % palette.size]
}

private val Tabular = TextStyle(fontFeatureSettings = "tnum")

private fun Modifier.selectedLeftAccentBar(color: Color, insetY: Dp = 8.dp): Modifier =
    drawBehind {
        val barW = 3.dp.toPx()
        val insetPx = insetY.toPx()
        val barH = (size.height - insetPx * 2f).coerceAtLeast(0f)
        drawRoundRect(
            color = color,
            topLeft = Offset(-barW, insetPx),
            size = Size(barW * 2f, barH),
            cornerRadius = CornerRadius(barW, barW),
        )
    }

/** Light list row: title, one/two line preview, subject with colour dot, relative date. No card. */
@Composable
internal fun NoteRow(
    note: StudentNote,
    onOpen: () -> Unit,
    actions: List<LongPressAction>,
    modifier: Modifier = Modifier,
    enableHover: Boolean = false,
    selected: Boolean = false,
) {
    val colors = LocalPolslColors.current
    if (!enableHover) {
        LongPressMenuBox(
            actions = actions,
            onClick = onOpen,
            modifier = modifier,
            shape = RoundedCornerShape(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .lightRow(hairline = true)
                    .padding(horizontal = 4.dp, vertical = 12.dp),
            ) {
                NoteRowContent(note = note, selected = false)
            }
        }
        return
    }

    val rowShape = RoundedCornerShape(10.dp)
    val selectedBg = colors.accent.copy(alpha = if (colors.isLight) 0.10f else 0.14f)
    val accentColor = colors.accent
    // The hover/selection tile is rounded, so a hairline under it would read as a second border.
    Column(modifier = modifier) {
        LongPressMenuBox(
            actions = actions,
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth(),
            shape = rowShape,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .then(
                        if (selected) {
                            Modifier.background(selectedBg).selectedLeftAccentBar(accentColor)
                        } else {
                            Modifier
                        },
                    )
                    .padding(start = 12.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            ) {
                NoteRowContent(note = note, selected = selected)
            }
        }
    }
}

@Composable
private fun NoteRowContent(note: StudentNote, selected: Boolean) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = note.title.ifBlank { "Bez tytułu" },
            style = MaterialTheme.typography.titleSmall.copy(
                color = if (selected) colors.accent else colors.textPrimary,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (note.pinned) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = "Przypięta",
                tint = colors.accent,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = DateTimeFormatters.formatRelativeSync(note.updatedAtEpochMs),
            style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary).merge(Tabular),
            maxLines = 1,
        )
    }
    if (note.body.isNotBlank()) {
        Text(
            text = note.body.trim().replace(Regex("\\s*\\n\\s*"), " · "),
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
    SubjectLine(note, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun SubjectLine(note: StudentNote, modifier: Modifier = Modifier) {
    val colors = LocalPolslColors.current
    val course = note.courseName?.takeIf { it.isNotBlank() }
    if (course == null) return
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (course != null) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(courseColor(course)))
            Spacer(Modifier.width(6.dp))
            Text(
                text = course,
                style = MaterialTheme.typography.labelMedium.copy(color = colors.textTertiary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/** The one prominent note (most recent pinned). */
@Composable
internal fun ProminentNote(
    note: StudentNote,
    onOpen: () -> Unit,
    actions: List<LongPressAction>,
    enableHover: Boolean = false,
    selected: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val cardShape = RoundedCornerShape(20.dp)
    val accentColor = colors.accent
    LongPressMenuBox(
        actions = actions,
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
    ) {
        ProminentCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (enableHover && selected) {
                            Modifier
                                .border(1.dp, accentColor.copy(alpha = 0.45f), cardShape)
                                .drawBehind {
                                    val barW = 3.dp.toPx()
                                    val insetY = 12.dp.toPx()
                                    val barH = (size.height - insetY * 2f).coerceAtLeast(0f)
                                    drawRoundRect(
                                        color = accentColor,
                                        topLeft = Offset(-barW, insetY),
                                        size = Size(barW * 2f, barH),
                                        cornerRadius = CornerRadius(barW, barW),
                                    )
                                }
                        } else {
                            Modifier
                        },
                    )
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = note.title.ifBlank { "Bez tytułu" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = if (enableHover && selected) colors.accent else colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "Przypięta",
                        tint = colors.accent,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (note.body.isNotBlank()) {
                    Text(
                        text = note.body.trim(),
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val course = note.courseName?.takeIf { it.isNotBlank() }
                    if (course != null) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(courseColor(course)))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = course,
                            style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Text(
                        text = DateTimeFormatters.formatRelativeSync(note.updatedAtEpochMs),
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary).merge(Tabular),
                    )
                }
            }
        }
    }
}

/** Flat filter chip: accent tint when selected, faint fill otherwise. */
@Composable
internal fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
            color = if (selected) colors.accent else colors.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.accent.copy(alpha = 0.14f) else colors.glassSubtleTint)
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}
