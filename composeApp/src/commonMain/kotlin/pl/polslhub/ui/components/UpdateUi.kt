package pl.polslhub.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.frostedGlass
import pl.polslhub.update.UpdateUiState

/** Dismissible "new version available" card (glass style, shared with the status banner). */
@Composable
fun UpdateBanner(
    state: UpdateUiState,
    hazeState: HazeState?,
    onDetails: () -> Unit,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val release = state.available ?: return
    val colors = LocalPolslColors.current
    Column(
        modifier = modifier
            .frostedGlass(
                hazeState = hazeState,
                shape = RoundedCornerShape(22.dp),
                tint = colors.surfaceElevated,
                bevelBrush = colors.strongBevelBrush,
                blurRadius = 24.dp,
                enableLiveBlur = hazeState != null,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Dostępna wersja ${release.version}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Obecnie: ${state.currentVersion}",
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                )
            }
            if (!state.isBusy) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Zamknij",
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .interactiveClick(onClick = onDismiss)
                        .padding(3.dp),
                )
            }
        }
        val progress = state.downloadProgress
        when {
            progress != null -> {
                Text(
                    text = "Pobieranie… ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.accent,
                    trackColor = colors.glassSubtleTint,
                )
            }
            state.isInstalling -> {
                Text(
                    text = "Uruchamianie instalatora…",
                    style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                )
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.accent,
                    trackColor = colors.glassSubtleTint,
                )
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassActionButton(text = "Szczegóły", compact = true, onClick = onDetails)
                GlassActionButton(
                    text = if (state.opensReleasePage) "Pobierz" else "Aktualizuj",
                    compact = true,
                    accent = colors.accent,
                    onClick = onUpdate,
                )
            }
        }
    }
}

/** Release notes (scrollable) with update / skip actions. */
@Composable
fun UpdateDetailsDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit,
    onSkip: () -> Unit,
) {
    if (!state.showDetails) return
    val release = state.available ?: return
    val colors = LocalPolslColors.current
    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Wersja ${release.version}",
        subtitle = "Obecnie zainstalowana: ${state.currentVersion}",
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.glassSubtleTint)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Text(
                text = release.notes.ifBlank { "Brak opisu zmian." },
                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
            )
        }
        Spacer(modifier = Modifier.size(14.dp))
        val progress = state.downloadProgress
        when {
            progress != null -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Pobieranie aktualizacji… ${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.accent,
                        trackColor = colors.glassSubtleTint,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        GlassActionButton(text = "Pobieraj w tle", compact = true, onClick = onDismiss)
                    }
                }
            }
            state.isInstalling -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Weryfikacja i uruchamianie instalatora…",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.accent,
                        trackColor = colors.glassSubtleTint,
                    )
                }
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassActionButton(text = "Pomiń tę wersję", compact = true, onClick = onSkip)
                    GlassActionButton(
                        text = if (state.opensReleasePage) "Pobierz" else "Aktualizuj",
                        compact = true,
                        accent = colors.accent,
                        onClick = {
                            if (state.opensReleasePage) onDismiss()
                            onUpdate()
                        },
                    )
                }
            }
        }
    }
}
