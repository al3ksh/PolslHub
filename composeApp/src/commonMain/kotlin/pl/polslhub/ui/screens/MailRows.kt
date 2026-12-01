package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Subject
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.model.MailMessage
import pl.polslhub.ui.components.LongPressAction
import pl.polslhub.ui.components.LongPressMenuBox
import pl.polslhub.ui.components.lightRow
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

internal fun unreadLabel(n: Int): String = when {
    n == 1 -> "nieprzeczytana"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "nieprzeczytane"
    else -> "nieprzeczytanych"
}

private sealed interface MailListItem {
    data class Header(val title: String) : MailListItem
    data class Row(val message: MailMessage, val hairline: Boolean) : MailListItem
}

private fun groupMail(messages: List<MailMessage>): List<MailListItem> {
    val today = DateTimeFormatters.today()
    val yesterdayEpochDay = today.toEpochDays() - 1
    val out = ArrayList<MailListItem>(messages.size + 3)
    var last: String? = null
    messages.forEachIndexed { index, m ->
        val day = DateTimeFormatters.toLocalDate(m.receivedEpochMs).toEpochDays()
        val group = when {
            day >= today.toEpochDays() -> "Dziś"
            day == yesterdayEpochDay -> "Wczoraj"
            else -> "Wcześniej"
        }
        if (group != last) {
            out += MailListItem.Header(group)
            last = group
        }
        val nextSame = messages.getOrNull(index + 1)?.let { n ->
            val nd = DateTimeFormatters.toLocalDate(n.receivedEpochMs).toEpochDays()
            val ng = when {
                nd >= today.toEpochDays() -> "Dziś"
                nd == yesterdayEpochDay -> "Wczoraj"
                else -> "Wcześniej"
            }
            ng == group
        } ?: false
        out += MailListItem.Row(m, hairline = nextSame)
    }
    return out
}

/** Flat phone inbox: grouped by day, hairline separated rows, no cards. */
@Composable
internal fun MailPhoneInbox(
    messages: List<MailMessage>,
    contentBottomPadding: PaddingValues,
    onSelectMessage: (MailMessage?) -> Unit,
    onOpenMailInBrowser: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val items = remember(messages) { groupMail(messages) }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = contentBottomPadding.calculateBottomPadding() + 18.dp),
    ) {
        items(
            items,
            key = { if (it is MailListItem.Row) it.message.id else (it as MailListItem.Header).title },
            contentType = { if (it is MailListItem.Row) 1 else 0 },
        ) { item ->
            when (item) {
                is MailListItem.Header -> Text(
                    text = item.title.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.textTertiary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        fontSize = 11.sp,
                    ),
                    modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 4.dp),
                )
                is MailListItem.Row -> MailMessageListRow(
                    message = item.message,
                    selected = false,
                    hairline = item.hairline,
                    onClick = { onSelectMessage(item.message) },
                    onOpenInBrowser = { onOpenMailInBrowser(item.message.webLink) },
                )
            }
        }
    }
}

private fun mailTimeLabel(epochMs: Long): String {
    val day = DateTimeFormatters.toLocalDate(epochMs)
    return if (day >= DateTimeFormatters.today()) {
        DateTimeFormatters.formatTime(epochMs)
    } else {
        DateTimeFormatters.formatShortDate(day)
    }
}

internal fun senderInitials(name: String): String {
    val parts = name.trim().split(' ', '.', '-').filter { it.isNotEmpty() && it[0].isLetter() }
    val letters = when {
        parts.isEmpty() -> name.trim().take(1)
        parts.size == 1 -> parts[0].take(1)
        else -> parts.first().take(1) + parts.last().take(1)
    }
    return letters.uppercase()
}

@Composable
internal fun MailAvatar(name: String, size: androidx.compose.ui.unit.Dp, unread: Boolean) {
    val colors = LocalPolslColors.current
    val tint = if (unread) colors.accent else colors.textSecondary
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.copy(alpha = if (colors.isLight) 0.12f else 0.20f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = senderInitials(name),
            style = MaterialTheme.typography.labelLarge.copy(
                color = tint,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.34f).sp,
            ),
            maxLines = 1,
        )
    }
}

@Composable
internal fun MailMessageListRow(
    message: MailMessage,
    selected: Boolean,
    hairline: Boolean,
    onClick: () -> Unit,
    onOpenInBrowser: () -> Unit,
    isWide: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val clipboard = LocalClipboardManager.current
    val isUnread = !message.isRead
    val actions = remember(message.id, message.webLink) {
        buildList {
            add(LongPressAction("Otwórz w Outlooku", Icons.AutoMirrored.Outlined.OpenInNew, onClick = onOpenInBrowser))
            if (message.senderEmail.isNotBlank()) {
                add(
                    LongPressAction("Kopiuj nadawcę", Icons.Outlined.Person) {
                        clipboard.setText(AnnotatedString(message.senderEmail))
                    },
                )
            }
            add(
                LongPressAction("Kopiuj temat", Icons.Outlined.Subject) {
                    clipboard.setText(AnnotatedString(message.subject))
                },
            )
        }
    }
    val rowShape = if (isWide) RectangleShape else RoundedCornerShape(14.dp)
    LongPressMenuBox(
        actions = actions,
        onClick = onClick,
        shape = rowShape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isWide) {
                        Modifier.wideHoverRow(enabled = true, selected = selected, showHandCursor = true)
                    } else if (selected) {
                        Modifier.background(colors.glassActivePillTint)
                    } else {
                        Modifier
                    },
                )
                .lightRow(hairline)
                .padding(
                    start = if (isWide) 28.dp else 6.dp,
                    end = if (isWide) 16.dp else 6.dp,
                    top = if (isWide) 12.dp else 11.dp,
                    bottom = if (isWide) 12.dp else 11.dp,
                ),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MailAvatar(message.senderName, 40.dp, isUnread)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = if (isUnread) colors.textPrimary else colors.textSecondary,
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 15.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (message.hasAttachments) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = "Załącznik",
                            tint = colors.textTertiary,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = mailTimeLabel(message.receivedEpochMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isUnread) colors.accent else colors.textTertiary,
                            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = message.subject,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isUnread) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                        )
                    }
                }

                if (message.preview.isNotBlank()) {
                    Text(
                        text = message.preview,
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textTertiary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Phone reader is flat (no card); the wide split view keeps the glass card. */
@Composable
internal fun MailReaderSurface(
    flat: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    if (flat) {
        Column(modifier = modifier, content = content)
    } else {
        pl.polslhub.ui.components.GlassGroupCard(
            modifier = modifier,
            shape = RoundedCornerShape(22.dp),
            tint = LocalPolslColors.current.surfaceCard,
            content = content,
        )
    }
}
