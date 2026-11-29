package pl.polslhub.ui.screens

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.polslhub.ui.components.FlatSettingsRow
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.update.UpdateUiState

/** Update rows for the settings "ZAAWANSOWANE I INFORMACJE" group: version, manual check, auto-check toggle. */
@Composable
fun UpdateSettingsRows(
    update: UpdateUiState,
    onCheck: () -> Unit,
    onShowDetails: () -> Unit,
    onAutoCheckChange: (Boolean) -> Unit,
) {
    if (!update.supported) return
    val colors = LocalPolslColors.current
    val available = update.available
    val progress = update.downloadProgress
    val subtitleText = when {
        progress != null -> "Pobieranie wersji ${available?.version.orEmpty()}… ${(progress * 100).toInt()}%"
        update.isInstalling -> "Uruchamianie instalatora…"
        available != null -> "Dostępna wersja ${available.version} (obecnie ${update.currentVersion})"
        else -> "Wersja ${update.currentVersion}"
    }
    FlatSettingsRow(
        title = "Sprawdź aktualizacje",
        subtitle = subtitleText,
        leadingIcon = Icons.Filled.Refresh,
        onClick = if (available != null) onShowDetails else onCheck,
        enabled = !update.isChecking,
        trailing = {
            if (update.isChecking || update.isInstalling) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = colors.accent,
                    strokeWidth = 2.dp,
                )
            } else if (progress != null) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(18.dp),
                    color = colors.accent,
                    trackColor = colors.glassSubtleTint,
                    strokeWidth = 2.dp,
                )
            } else {
                GlassActionButton(
                    text = if (available != null) "Szczegóły" else "Sprawdź",
                    compact = true,
                    accent = if (available != null) colors.accent else null,
                    onClick = if (available != null) onShowDetails else onCheck,
                )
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
