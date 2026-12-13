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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.NotesBlock
import pl.polslhub.ui.util.ReleaseNotesMarkdown
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.sp
import pl.polslhub.update.UpdatePhase
import pl.polslhub.update.UpdateUiState

/** Release notes (scrollable) with download / install / skip actions; opened from the Settings update card. */
@Composable
fun UpdateDetailsDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onSkip: () -> Unit,
) {
    var retainedRelease by remember { mutableStateOf(state.available) }
    if (state.showDetails && state.available != null) {
        retainedRelease = state.available
    }
    val release = retainedRelease ?: return
    val visible = state.showDetails && state.available != null
    val colors = LocalPolslColors.current
    GlassDialog(
        visible = visible,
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
            ReleaseNotesText(notes = release.notes)
        }
        Spacer(modifier = Modifier.size(14.dp))
        val phase = state.phase
        when (phase) {
            is UpdatePhase.Downloading, is UpdatePhase.Installing -> {
                val progress = (phase as? UpdatePhase.Downloading)?.progress
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (phase is UpdatePhase.Downloading) {
                            "Pobieranie…" + (progress?.let { " ${(it * 100).toInt()}%" } ?: "")
                        } else {
                            "Uruchamianie instalatora…"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.accent,
                            trackColor = colors.glassSubtleTint,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.accent,
                            trackColor = colors.glassSubtleTint,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        GlassActionButton(text = "Zamknij", compact = true, onClick = onDismiss)
                    }
                }
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (phase is UpdatePhase.Idle) {
                        GlassActionButton(text = "Pomiń tę wersję", compact = true, onClick = { if (visible) onSkip() })
                    }
                    if (phase is UpdatePhase.Downloaded) {
                        GlassActionButton(
                            text = "Zainstaluj",
                            compact = true,
                            accent = colors.accent,
                            onClick = { if (visible) onInstall() },
                        )
                    } else {
                        GlassActionButton(
                            text = if (phase is UpdatePhase.Error) "Ponów" else "Pobierz",
                            compact = true,
                            accent = colors.accent,
                            onClick = {
                                if (!visible) return@GlassActionButton
                                if (state.opensReleasePage) onDismiss()
                                onDownload()
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Release notes rendered from a small Markdown subset (bullets with hanging indent, bold, code, headings). */
@Composable
fun ReleaseNotesText(notes: String, modifier: Modifier = Modifier) {
    val colors = LocalPolslColors.current
    val blocks = remember(notes, colors.glassSubtleTint) {
        ReleaseNotesMarkdown.parse(notes, codeBackground = colors.glassSubtleTint)
    }
    if (blocks.isEmpty()) {
        Text(
            text = "Brak opisu zmian.",
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
            modifier = modifier,
        )
        return
    }
    val body = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary, lineHeight = 20.sp)
    Column(modifier = modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                is NotesBlock.Gap -> Spacer(modifier = Modifier.size(8.dp))
                is NotesBlock.Heading -> Text(
                    text = block.text,
                    style = (if (block.level <= 1) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall)
                        .copy(color = colors.textPrimary, fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = if (index == 0) 0.dp else 4.dp, bottom = 4.dp),
                )
                is NotesBlock.Paragraph -> Text(text = block.text, style = body)
                is NotesBlock.Bullet -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = (block.level * 16).dp, top = if (index == 0) 0.dp else 3.dp),
                ) {
                    Text(
                        text = block.marker,
                        style = body.copy(color = colors.textSecondary),
                        modifier = Modifier.width(if (block.marker == "•") 16.dp else 24.dp),
                    )
                    Text(text = block.text, style = body, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
