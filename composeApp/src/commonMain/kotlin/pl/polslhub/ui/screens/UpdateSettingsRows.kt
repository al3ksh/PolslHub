package pl.polslhub.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.polslhub.ui.components.FlatSettingsRow
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.update.UpdatePhase
import pl.polslhub.update.UpdateUiState

/** True when the "Aktualizacja" card should be shown in Settings. */
fun UpdateUiState.showsUpdateCard(): Boolean = supported && (available != null || phase !is UpdatePhase.Idle)

/**
 * "Aktualizacja" card content. States: available (Pobierz), downloading (progress),
 * downloaded (Zainstaluj), installing, error (Ponów).
 */
@Composable
fun UpdateStatusCard(
    update: UpdateUiState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onShowDetails: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val version = update.available?.version.orEmpty()
    val phase = update.phase
    val title: String
    val subtitle: String
    when (phase) {
        is UpdatePhase.Idle -> {
            title = "Dostępna wersja $version"
            subtitle = "Obecnie ${update.currentVersion}"
        }
        is UpdatePhase.Downloading -> {
            val pct = phase.progress?.let { " ${(it * 100).toInt()}%" }.orEmpty()
            title = "Pobieranie…$pct"
            subtitle = "Wersja $version"
        }
        is UpdatePhase.Downloaded -> {
            title = "Pobrano — gotowe do instalacji"
            subtitle = "Wersja $version"
        }
        is UpdatePhase.Installing -> {
            title = "Uruchamianie instalatora…"
            subtitle = "Wersja $version"
        }
        is UpdatePhase.Error -> {
            title = "Aktualizacja nie powiodła się"
            subtitle = phase.message
        }
    }
    FlatSettingsRow(
        title = title,
        subtitle = subtitle,
        leadingIcon = Icons.Outlined.Info,
        onClick = if (update.available != null && !update.isBusy) onShowDetails else null,
        trailing = {
            when (phase) {
                is UpdatePhase.Idle -> GlassActionButton(
                    text = "Pobierz",
                    compact = true,
                    accent = colors.accent,
                    onClick = onDownload,
                )
                is UpdatePhase.Downloading, is UpdatePhase.Installing -> CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = colors.accent,
                    strokeWidth = 2.dp,
                )
                is UpdatePhase.Downloaded -> GlassActionButton(
                    text = "Zainstaluj",
                    compact = true,
                    accent = colors.accent,
                    onClick = onInstall,
                )
                is UpdatePhase.Error -> GlassActionButton(
                    text = "Ponów",
                    compact = true,
                    accent = colors.accent,
                    onClick = onDownload,
                )
            }
        },
    )
    if (phase is UpdatePhase.Downloading || phase is UpdatePhase.Installing) {
        val progress = (phase as? UpdatePhase.Downloading)?.progress
        Column(modifier = Modifier.fillMaxWidth().padding(PaddingValues(start = 18.dp, end = 18.dp, bottom = 14.dp))) {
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
        }
    }
}

/** Update rows for the settings "ZAAWANSOWANE I INFORMACJE" group: version, manual check, auto-check toggle. */
@Composable
fun UpdateSettingsRows(
    update: UpdateUiState,
    onCheck: () -> Unit,
    onAutoCheckChange: (Boolean) -> Unit,
) {
    if (!update.supported) return
    val colors = LocalPolslColors.current
    FlatSettingsRow(
        title = "Sprawdź aktualizacje",
        subtitle = "Wersja ${update.currentVersion}",
        leadingIcon = Icons.Filled.Refresh,
        onClick = onCheck,
        enabled = !update.isChecking,
        trailing = {
            if (update.isChecking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = colors.accent,
                    strokeWidth = 2.dp,
                )
            } else {
                GlassActionButton(text = "Sprawdź", compact = true, onClick = onCheck)
            }
        },
    )
    HairlineDivider(startIndent = 52.dp)
    SwitchRow(
        title = "Automatycznie sprawdzaj aktualizacje",
        subtitle = "Raz na dobę po uruchomieniu aplikacji (GitHub Releases)",
        icon = Icons.Filled.Refresh,
        checked = update.autoCheckEnabled,
        onCheckedChange = onAutoCheckChange,
    )
}
