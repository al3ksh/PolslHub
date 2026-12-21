package pl.polslhub.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.HideSource
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.app.AppContainer
import pl.polslhub.config.AppBuildConfig
import pl.polslhub.demo.DemoModeSupport
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.FlatTextAction
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassTextField
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.update.UpdateCheckOutcome
import pl.polslhub.update.UpdatePhase

private const val RELEASES_URL = "https://github.com/al3ksh/PolslHub/releases"

private enum class SyncPickerKind {
    INTERVAL,
    NOTES_MODE,
}

/** "Synchronizacja" category page: refresh interval, notes backup config, manual sync trigger, status note. */
@Composable
internal fun SyncSettingsContent(
    state: PolslHubUiState,
    isWide: Boolean,
    onSelectSyncIntervalDays: (Int) -> Unit,
    onSyncAllNow: () -> Unit,
    onSaveNotesSyncConfig: (NotesSyncMode, String, String?) -> Unit,
    onClearNotesSyncToken: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    var openPicker by remember { mutableStateOf<SyncPickerKind?>(null) }
    var selectedMode by remember(state.notesSyncConfig.mode) { mutableStateOf(state.notesSyncConfig.mode) }
    var urlInput by remember(state.notesSyncConfig.endpointUrl) { mutableStateOf(state.notesSyncConfig.endpointUrl) }
    var tokenInput by remember { mutableStateOf("") }

    val syncStatusLines = remember(
        state.lastLightSyncAtEpochMs,
        state.lastFullSyncAtEpochMs,
        state.lastBackgroundSyncFailed,
        state.todayDate,
    ) {
        DateTimeFormatters.formatSyncStatus(
            lastLightSyncAtEpochMs = state.lastLightSyncAtEpochMs,
            lastFullSyncAtEpochMs = state.lastFullSyncAtEpochMs,
            lastBackgroundSyncFailed = state.lastBackgroundSyncFailed,
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsCard {
            SettingsPickerRow(
                title = "Odświeżanie planu",
                valueLabel = syncIntervalLabel(state.syncIntervalDays),
                onClick = { openPicker = SyncPickerKind.INTERVAL },
            )
            SettingsDivider(startIndent = 16.dp)
            SettingsPickerRow(
                title = "Notatki",
                subtitle = "Gdzie trzymać kopię",
                valueLabel = notesModeLabel(selectedMode),
                onClick = { openPicker = SyncPickerKind.NOTES_MODE },
            )

            if (selectedMode != NotesSyncMode.DISABLED) {
                val tokenFocusRequester = remember { FocusRequester() }
                SettingsDivider(startIndent = 16.dp)
                SettingsBlock(verticalSpacing = 12.dp) {
                    GlassTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = "Adres serwera (URL)",
                        placeholder = "https://notes.twoja-domena.pl/notes lub http://malinka.local:8080/notes",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { tokenFocusRequester.requestFocus() },
                        ),
                    )
                    GlassTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = "Token autoryzacji (opcjonalny)",
                        placeholder = "Bearer token lub user:hasło dla WebDAV",
                        visualTransformation = PasswordVisualTransformation(),
                        focusRequester = tokenFocusRequester,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus(force = true) },
                        ),
                    )
                    if (state.notesSyncConfig.hasToken) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Token zapisany",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            FlatTextAction(
                                text = "Usuń token",
                                onClick = {
                                    tokenInput = ""
                                    onClearNotesSyncToken()
                                },
                                modifier = Modifier.focusProperties { canFocus = false },
                            )
                        }
                    }
                    GlassActionButton(
                        text = "Zapisz i synchronizuj",
                        icon = Icons.Outlined.Refresh,
                        isLoading = state.isNotesSyncing,
                        enabled = urlInput.isNotBlank(),
                        accent = colors.accent,
                        onClick = {
                            focusManager.clearFocus(force = true)
                            val tokenToSave = tokenInput.takeIf { it.isNotBlank() }
                            onSaveNotesSyncConfig(selectedMode, urlInput, tokenToSave)
                            tokenInput = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusProperties { canFocus = false },
                    )
                    state.lastNotesSyncError?.takeIf { it.isNotBlank() }?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelMedium.copy(color = colors.accentRose),
                        )
                    } ?: state.lastNotesSyncAtEpochMs?.let { syncedAt ->
                        Text(
                            text = "Ostatnia synchronizacja notatek: ${DateTimeFormatters.formatRelativeSync(syncedAt)}",
                            style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                        )
                    }
                    Text(
                        text = "Gotowy skrypt serwera na Raspberry Pi znajdziesz w docs/RASPBERRY_SYNC_SERVER.md",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                    )
                }
            }
        }

        SettingsCard {
            SettingsActionLinkRow(
                text = "Synchronizuj teraz",
                icon = Icons.Outlined.Refresh,
                isLoading = state.isSyncing,
                onClick = onSyncAllNow,
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = syncStatusLines.lightCheckLine,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary, fontSize = 13.sp),
            )
            Text(
                text = syncStatusLines.fullSyncLine,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textTertiary, fontSize = 12.5.sp),
            )
        }
    }

    SettingsOptionSheet(
        visible = openPicker == SyncPickerKind.INTERVAL,
        isWide = isWide,
        title = "Odświeżanie planu",
        options = AppContainer.ALLOWED_SYNC_INTERVAL_DAYS.map { it to syncIntervalLabel(it) },
        selected = state.syncIntervalDays,
        onSelect = onSelectSyncIntervalDays,
        onDismiss = { openPicker = null },
    )

    SettingsOptionSheet(
        visible = openPicker == SyncPickerKind.NOTES_MODE,
        isWide = isWide,
        title = "Notatki",
        subtitle = "Gdzie trzymać kopię",
        options = listOf(
            NotesSyncMode.DISABLED to notesModeLabel(NotesSyncMode.DISABLED),
            NotesSyncMode.WEBDAV_JSON to notesModeLabel(NotesSyncMode.WEBDAV_JSON),
            NotesSyncMode.REST_JSON to notesModeLabel(NotesSyncMode.REST_JSON),
        ),
        selected = selectedMode,
        onSelect = { newMode ->
            selectedMode = newMode
            if (newMode == NotesSyncMode.DISABLED && state.notesSyncConfig.mode != NotesSyncMode.DISABLED) {
                focusManager.clearFocus(force = true)
                onSaveNotesSyncConfig(NotesSyncMode.DISABLED, urlInput, null)
            }
        },
        onDismiss = { openPicker = null },
    )
}

/** "O aplikacji" category page: hero art (7-tap dev unlock), updates, links, USOS keys, and dev options. */
@Composable
internal fun AboutSettingsContent(
    state: PolslHubUiState,
    onCheckUpdates: () -> Unit,
    onShowUpdateDetails: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onReopenOnboarding: () -> Unit,
    onOpenApiKeys: () -> Unit,
    onOpenAboutDialog: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onEnterDemoMode: (() -> Unit)?,
    onExitDemoMode: (() -> Unit)?,
    onSimulateDemoNotification: (() -> Unit)?,
    onLockDevOptions: (() -> Unit)?,
    onUnlockDevOptions: () -> Unit,
) {
    val colors = LocalPolslColors.current
    var artTaps by remember { mutableStateOf(0) }
    val canUnlockDev = DemoModeSupport.isAvailable && !state.devOptionsUnlocked

    val statusText = when {
        !state.update.supported -> "Prywatny asystent USOS i Moodle"
        state.update.currentVersion == "1.0.0" -> "Wersja deweloperska"
        state.update.phase is UpdatePhase.Downloaded -> "Pobrano aktualizację ${state.update.available?.version.orEmpty()}"
        state.update.available != null -> "Dostępna wersja ${state.update.available.version}"
        state.update.isChecking -> "Sprawdzanie aktualizacji…"
        state.update.lastCheck == UpdateCheckOutcome.UP_TO_DATE -> "Masz najnowszą wersję"
        state.update.lastCheck == UpdateCheckOutcome.FAILED -> "Nie udało się sprawdzić aktualizacji"
        else -> "Prywatny asystent USOS i Moodle"
    }

    val keysStatus = when {
        state.hasConsumerOverride -> "Własne klucze zapisane"
        state.hasConsumerCredentials -> "Skonfigurowane"
        else -> "Wymagają konfiguracji"
    }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SettingsHeroArt(
                modifier = Modifier
                    .height(148.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = canUnlockDev,
                    ) {
                        artTaps += 1
                        if (artTaps >= 7) {
                            artTaps = 0
                            onUnlockDevOptions()
                        }
                    },
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "PolslHub ${AppBuildConfig.VERSION}",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                ),
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        SettingsCard {
            if (state.update.supported) {
                UpdateSettingsRows(
                    update = state.update,
                    onCheck = onCheckUpdates,
                    onAutoCheckChange = onSetAutoCheckUpdates,
                    onDownload = onDownloadUpdate,
                    onInstall = onInstallUpdate,
                    onShowDetails = onShowUpdateDetails,
                )
                SettingsDivider()
            }
            SettingsActionLinkRow(
                text = "Co nowego",
                icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                onClick = {
                    if (state.update.available != null) {
                        onShowUpdateDetails()
                    } else {
                        onOpenUrl(RELEASES_URL)
                    }
                },
            )
            SettingsDivider()
            SettingsActionLinkRow(
                text = "Pokaż wprowadzenie",
                icon = Icons.Outlined.PlayArrow,
                onClick = onReopenOnboarding,
            )
            SettingsDivider()
            SettingsRow(
                title = "Klucze USOS API",
                value = keysStatus,
                icon = Icons.Outlined.Key,
                onClick = onOpenApiKeys,
            )
            SettingsDivider()
            SettingsActionLinkRow(
                text = "Prywatność i kod źródłowy",
                icon = Icons.Outlined.Info,
                onClick = onOpenAboutDialog,
            )
        }

        if (DemoModeSupport.isAvailable && (state.devOptionsUnlocked || state.isDemoMode)) {
            SettingsSection(title = "Opcje deweloperskie") {
                if (state.isDemoMode) {
                    SettingsRow(
                        title = "Tryb demo",
                        subtitle = "Aktywny · fikcyjne dane lokalne (brak sieci)",
                        icon = Icons.Outlined.Science,
                        trailing = onExitDemoMode?.let { exit ->
                            { FlatTextAction(text = "Wyjdź z trybu demo", onClick = exit) }
                        },
                    )
                } else if (onEnterDemoMode != null) {
                    SettingsRow(
                        title = "Tryb demo",
                        subtitle = "Przeglądaj aplikację na fikcyjnych danych bez logowania",
                        icon = Icons.Outlined.Science,
                        onClick = onEnterDemoMode,
                    )
                }
                if (onSimulateDemoNotification != null) {
                    SettingsDivider()
                    SettingsRow(
                        title = "Symuluj powiadomienie",
                        subtitle = if (state.isDemoMode) {
                            "Wysyła prawdziwe powiadomienie z fikcyjnych danych"
                        } else {
                            "Wysyła przykładowe powiadomienie systemowe (bez zapisu w historii)"
                        },
                        icon = Icons.Outlined.NotificationsActive,
                        onClick = onSimulateDemoNotification,
                    )
                }
                if (!state.isDemoMode && onLockDevOptions != null) {
                    SettingsDivider()
                    SettingsRow(
                        title = "Ukryj opcje deweloperskie",
                        icon = Icons.Outlined.HideSource,
                        onClick = onLockDevOptions,
                    )
                }
            }
        }
    }
}

internal fun syncIntervalLabel(days: Int): String = when (days) {
    1 -> "codziennie"
    3 -> "co 3 dni"
    7 -> "co tydzień"
    14 -> "co 2 tygodnie"
    else -> "co $days dni"
}

private fun notesModeLabel(mode: NotesSyncMode): String = when (mode) {
    NotesSyncMode.DISABLED -> "tylko tutaj"
    NotesSyncMode.WEBDAV_JSON -> "WebDAV"
    NotesSyncMode.REST_JSON -> "własny serwer"
}
