package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.model.Plan
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.SettingsCategory
import pl.polslhub.ui.components.FlatTextAction
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

internal data class CategoryNavItem(
    val category: SettingsCategory,
    val icon: ImageVector,
    val subtitle: String,
    val showDot: Boolean = false,
)

@Composable
internal fun SettingsOverviewRow(
    item: CategoryNavItem,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    SettingsRow(
        title = item.category.title,
        subtitle = item.subtitle,
        icon = item.icon,
        onClick = onClick,
        chevron = true,
        maxSubtitleLines = 1,
        trailing = if (item.showDot) {
            {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colors.accent),
                )
            }
        } else {
            null
        },
    )
}

@Composable
internal fun SettingsDesktopNavRow(
    item: CategoryNavItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val bg = if (selected) {
        colors.accent.copy(alpha = if (colors.isLight) 0.11f else 0.16f)
    } else {
        Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = colors.textPrimary,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.category.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.textSecondary,
                    fontSize = 12.5.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.showDot) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
            )
        }
    }
}

@Composable
internal fun SettingsHeroCard(
    state: PolslHubUiState,
    compact: Boolean,
    onLogin: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val loggedIn = state.isUsosLoggedIn
    val displayName = state.usosUserDisplayName?.takeIf { it.isNotBlank() }
        ?: if (loggedIn) "Konto USOS" else "Nie zalogowano"
    val latestSyncMs = remember(
        state.lastManualSyncAtEpochMs,
        state.lastLightSyncAtEpochMs,
        state.lastFullSyncAtEpochMs,
    ) {
        listOfNotNull(
            state.lastManualSyncAtEpochMs,
            state.lastLightSyncAtEpochMs,
            state.lastFullSyncAtEpochMs,
        ).maxOrNull()
    }
    val syncStateText = when {
        state.isSyncing -> "Synchronizacja…"
        state.lastBackgroundSyncFailed -> "Błąd synchronizacji"
        latestSyncMs != null -> "Wszystko aktualne"
        !loggedIn -> "Połącz konto USOS"
        else -> "Brak synchronizacji"
    }
    val syncTimeText = latestSyncMs?.let { DateTimeFormatters.formatRelativeSync(it) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 104.dp else 122.dp)
            .clip(RoundedCornerShape(if (compact) 18.dp else 22.dp))
            .background(colors.surfaceCard)
            .padding(start = if (compact) 14.dp else 18.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colors.textPrimary,
                        fontSize = if (compact) 16.sp else 19.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (state.isDemoMode) {
                    Text(
                        text = "Demo",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colors.textSecondary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.glassSubtleTint)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = syncStateText,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (state.lastBackgroundSyncFailed) colors.accentRose else colors.textPrimary,
                    fontSize = 13.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (syncTimeText != null) {
                Text(
                    text = syncTimeText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (!loggedIn) {
                FlatTextAction(
                    text = "Zaloguj",
                    onClick = onLogin,
                    modifier = Modifier.offset(x = (-8).dp).padding(top = 2.dp),
                )
            }
        }
        SettingsHeroArt(
            modifier = Modifier
                .height(if (compact) 84.dp else 104.dp)
                .padding(end = 4.dp),
        )
    }
}

internal fun plansSummary(plans: List<Plan>): String {
    if (plans.isEmpty()) return "Brak zapisanych planów"
    val primary = plans.firstOrNull { it.isActive } ?: plans.first()
    val others = plans.size - 1
    return when {
        others <= 0 -> primary.name
        others == 1 -> "${primary.name} i 1 inny"
        others in 2..4 -> "${primary.name} i $others inne"
        else -> "${primary.name} i $others innych"
    }
}
