package pl.polslhub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import pl.polslhub.ui.components.GlassPill
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.polslhub.ui.components.GlassActionButton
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
    SettingsRow(
        title = title,
        subtitle = subtitle,
        icon = Icons.Outlined.Info,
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
        Column(modifier = Modifier.fillMaxWidth().padding(PaddingValues(start = SettingsTextIndent, end = 16.dp, bottom = 14.dp))) {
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

/**
 * Small pill for the Settings header: "Aktualizacja 1.6.0" with a dot (or progress / ready / error state).
 * Opens the update details dialog, where download / install are reachable.
 */
@Composable
fun UpdateHeaderPill(update: UpdateUiState, compact: Boolean, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    val version = update.available?.version.orEmpty()
    val phase = update.phase
    val label = when (phase) {
        is UpdatePhase.Idle -> if (compact) version else "Aktualizacja $version"
        is UpdatePhase.Downloading -> if (compact) (phase.progress?.let { "${(it * 100).toInt()}%" } ?: "…") else "Pobieranie" + (phase.progress?.let { " ${(it * 100).toInt()}%" } ?: "…")
        is UpdatePhase.Downloaded -> if (compact) "Gotowe" else "Gotowe do instalacji"
        is UpdatePhase.Installing -> "Instalacja…"
        is UpdatePhase.Error -> if (compact) "Błąd" else "Błąd aktualizacji"
    }
    val dot = if (phase is UpdatePhase.Error) colors.accentRose else colors.accent
    GlassPill(
        onClick = onClick,
        tint = colors.surfaceElevated,
        strongBorder = true,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}

/** Update rows for the settings "ZAAWANSOWANE I INFORMACJE" group: ONE state-driven update row + auto-check toggle. */
@Composable
fun UpdateSettingsRows(
    update: UpdateUiState,
    onCheck: () -> Unit,
    onAutoCheckChange: (Boolean) -> Unit,
    onDownload: () -> Unit = {},
    onInstall: () -> Unit = {},
    onShowDetails: () -> Unit = {},
) {
    if (!update.supported) return
    val colors = LocalPolslColors.current
    val isDevBuild = pl.polslhub.config.AppBuildConfig.VERSION == "1.0.0"
    if (isDevBuild) {
        SettingsRow(
            title = "Aktualizacje",
            subtitle = "Wyłączone w wersji deweloperskiej",
            icon = Icons.Filled.Refresh,
        )
        return
    }
    var checkedOnce by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(update.isChecking) {
        if (update.isChecking) checkedOnce = true
    }
    if (update.showsUpdateCard()) {
        UpdateStatusCard(update = update, onDownload = onDownload, onInstall = onInstall, onShowDetails = onShowDetails)
    } else {
        SettingsRow(
            title = "Sprawdź aktualizacje",
            subtitle = when {
                update.isChecking -> "Sprawdzanie…"
                checkedOnce -> "Masz najnowszą wersję · ${update.currentVersion}"
                else -> "Wersja ${update.currentVersion}"
            },
            icon = Icons.Filled.Refresh,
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
    }
    SettingsDivider()
    SwitchRow(
        title = "Automatycznie sprawdzaj aktualizacje",
        subtitle = "Raz na dobę po uruchomieniu aplikacji (GitHub Releases)",
        icon = Icons.Outlined.Schedule,
        checked = update.autoCheckEnabled,
        onCheckedChange = onAutoCheckChange,
    )
}
