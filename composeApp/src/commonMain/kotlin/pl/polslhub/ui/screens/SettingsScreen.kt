package pl.polslhub.ui.screens

import pl.polslhub.config.AppBuildConfig
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.platform.NotificationPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemePreset
import pl.polslhub.model.PlanKind
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.AboutAppDialog
import pl.polslhub.ui.components.ApiKeysDialog
import pl.polslhub.ui.components.FlatSettingsRow
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.GlassGroupCard
import pl.polslhub.ui.components.GlassHeader
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.GlassTextField
import pl.polslhub.ui.components.HairlineDivider
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

@Composable
fun SettingsScreen(
    state: PolslHubUiState,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onBack: (() -> Unit)? = null,
    onCheckUpdates: () -> Unit = {},
    onShowUpdateDetails: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onSetAutoCheckUpdates: (Boolean) -> Unit = {},
    onStartUsosLogin: () -> Unit,
    onLogoutUsos: () -> Unit,
    onSaveConsumerKeys: (String, String) -> Unit,
    onClearConsumerOverride: () -> Unit,
    onSelectPlan: (String) -> Unit,
    onDeletePlan: (String) -> Unit,
    onOpenAddPlan: () -> Unit,
    onOpenMoodleLogin: (String?) -> Unit,
    onSyncMoodleInstance: (String) -> Unit,
    onLogoutMoodleInstance: (String) -> Unit,
    onOpenMailSetup: () -> Unit,
    onLogoutOutlook: () -> Unit,
    onOpenOutlookWeb: () -> Unit,
    onSelectTheme: (ThemePreset) -> Unit,
    onSelectSyncIntervalDays: (Int) -> Unit,
    onSyncAllNow: () -> Unit,
    onExportIcs: () -> Unit,
    onUpdateNotificationPrefs: ((NotificationPreferences) -> NotificationPreferences) -> Unit = {},
    onSetCloseToTray: (Boolean) -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    onSetAutostartEnabled: (Boolean) -> Unit = {},
    onSaveNotesSyncConfig: (NotesSyncMode, String, String?) -> Unit = { _, _, _ -> },
    onClearNotesSyncToken: () -> Unit = {},
    onReopenOnboarding: () -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
) {
    val colors = LocalPolslColors.current
    var showApiKeysDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 740.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = if (isWide) 24.dp else 16.dp,
                end = if (isWide) 24.dp else 16.dp,
                top = 12.dp,
                bottom = contentBottomPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                GlassHeader(
                    eyebrow = "",
                    title = "Ustawienia",
                    subtitle = "Konta, plany zajęć, wygląd i synchronizacja",
                    trailing = {
                        // Phone: back sits on the title row (right), like the actions on other screens.
                        if (!isWide && onBack != null) {
                            GlassPill(
                                onClick = onBack,
                                tint = colors.surfaceElevated,
                                strongBorder = true,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Wróć",
                                    style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary),
                                )
                            }
                        }
                    },
                )
            }

            // 0. Aktualizacja (only when an update is available / in progress)
            if (state.update.showsUpdateCard()) {
                item {
                    SettingsGroupBlock(title = "AKTUALIZACJA") {
                        UpdateStatusCard(
                            update = state.update,
                            onDownload = onDownloadUpdate,
                            onInstall = onInstallUpdate,
                            onShowDetails = onShowUpdateDetails,
                        )
                    }
                }
            }

            // 1. Konto USOS
            item {
                SettingsGroupBlock(title = "KONTO USOS") {
                    val displayName = state.usosUserDisplayName?.takeIf { it.isNotBlank() } ?: "Konto USOS"
                    val initials = computeInitials(state.usosUserDisplayName)
                    val statusText = if (state.isUsosLoggedIn) "Połączono · usosapi.polsl.pl" else "Niepołączono"

                    FlatSettingsRow(
                        title = displayName,
                        subtitle = statusText,
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (state.isUsosLoggedIn) {
                                            colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.28f)
                                        } else {
                                            colors.glassSubtleTint
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = if (state.isUsosLoggedIn) colors.accent else colors.textSecondary,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        },
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (state.isUsosLoggedIn) colors.accentEmerald else colors.textTertiary),
                                )
                                if (state.isUsosLoggedIn) {
                                    GlassActionButton(
                                        text = "Wyloguj",
                                        icon = Icons.AutoMirrored.Outlined.Logout,
                                        onClick = onLogoutUsos,
                                        compact = true,
                                    )
                                } else {
                                    GlassActionButton(
                                        text = "Zaloguj",
                                        icon = Icons.AutoMirrored.Outlined.Login,
                                        onClick = onStartUsosLogin,
                                        accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                                        compact = true,
                                    )
                                }
                            }
                        },
                    )
                }
            }

            // 2. Platforma Moodle
            item {
                SettingsGroupBlock(
                    title = "PLATFORMA MOODLE",
                    trailingAction = {
                        GlassPill(
                            onClick = { onOpenMoodleLogin(null) },
                            tint = colors.accentCoral.copy(alpha = if (colors.isLight) 0.14f else 0.26f),
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = if (colors.isLight) colors.accentCoral else colors.textPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Dodaj wydział",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (colors.isLight) colors.accentCoral else colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    },
                ) {
                    if (state.moodleInstances.isEmpty()) {
                        FlatSettingsRow(
                            title = "Brak podłączonych wydziałów",
                            subtitle = "Dodaj wydział, aby widzieć terminy zadań i kursy.",
                            leadingIcon = Icons.Outlined.School,
                            leadingIconTint = colors.accentCoral,
                            onClick = { onOpenMoodleLogin(null) },
                        )
                    } else {
                        state.moodleInstances.forEachIndexed { idx, inst ->
                            if (idx > 0) HairlineDivider(startIndent = 18.dp)
                            val userText = inst.fullName ?: inst.username ?: "Zalogowano"
                            val syncText = DateTimeFormatters.formatRelativeSync(inst.lastSyncedAtEpochMs)
                            FlatSettingsRow(
                                title = inst.displayName,
                                subtitle = "${inst.slug.uppercase()} · $userText · $syncText",
                                trailing = {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .interactiveClick { onSyncMoodleInstance(inst.id) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = "Synchronizuj wydział",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .interactiveClick { onLogoutMoodleInstance(inst.id) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Odłącz wydział",
                                            tint = colors.accentRose,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // 3. Poczta Outlook
            item {
                SettingsGroupBlock(title = "POCZTA OUTLOOK") {
                    if (state.isOutlookLoggedIn) {
                        val mailAddress = state.outlookEmail?.takeIf { it.isNotBlank() } ?: "@student.polsl.pl"
                        FlatSettingsRow(
                            title = mailAddress,
                            subtitle = "Połączono · Microsoft 365",
                            leadingIcon = Icons.Outlined.Mail,
                            leadingIconTint = colors.accent,
                            trailing = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentEmerald),
                                )
                                if (isWide) {
                                    GlassActionButton(
                                        text = "Otwórz Outlook",
                                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                        onClick = onOpenOutlookWeb,
                                        compact = true,
                                    )
                                }
                                GlassActionButton(
                                    text = "Wyloguj",
                                    icon = Icons.AutoMirrored.Outlined.Logout,
                                    onClick = onLogoutOutlook,
                                    compact = true,
                                )
                            },
                        )
                    } else {
                        FlatSettingsRow(
                            title = "Poczta studencka",
                            subtitle = "Niepołączono · @student.polsl.pl",
                            leadingIcon = Icons.Outlined.Mail,
                            leadingIconTint = colors.textSecondary,
                            trailing = {
                                GlassActionButton(
                                    text = "Konfiguruj",
                                    onClick = onOpenMailSetup,
                                    accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                                    compact = true,
                                )
                            },
                        )
                    }
                }
            }

            // 4. Plany zajęć
            item {
                SettingsGroupBlock(
                    title = "PLANY ZAJĘĆ",
                    trailingAction = {
                        GlassPill(
                            onClick = onOpenAddPlan,
                            tint = colors.accent.copy(alpha = if (colors.isLight) 0.14f else 0.26f),
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = if (colors.isLight) colors.accent else colors.textPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Dodaj plan",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (colors.isLight) colors.accent else colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    },
                ) {
                    state.plans.forEachIndexed { idx, plan ->
                        if (idx > 0) HairlineDivider(startIndent = 52.dp)
                        val kindLabel = when (plan.kind) {
                            PlanKind.ME -> "Własny"
                            PlanKind.LECTURER -> "Prowadzący"
                            PlanKind.ROOM -> "Sala"
                            PlanKind.GROUP -> "Grupa"
                        }
                        val syncText = DateTimeFormatters.formatRelativeSync(plan.lastSyncedAtEpochMs)
                        FlatSettingsRow(
                            title = plan.name,
                            subtitle = "$kindLabel · Synch.: $syncText",
                            leadingIcon = if (plan.isActive) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked,
                            leadingIconTint = if (plan.isActive) colors.accent else colors.textTertiary,
                            onClick = { onSelectPlan(plan.id) },
                            trailing = if (plan.id != "me") {
                                {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .interactiveClick { onDeletePlan(plan.id) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Usuń plan",
                                            tint = colors.accentRose,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }

            // 5. Wygląd (5 Jasnych + 5 Ciemnych)
            item {
                val lightPresets = remember { ThemePreset.entries.filter { it.isLight } }
                val darkPresets = remember { ThemePreset.entries.filter { !it.isLight } }
                SettingsGroupBlock(title = "WYGLĄD") {
                    ThemePresetGroup(
                        title = "JASNE",
                        presets = lightPresets,
                        selectedPreset = state.themePreset,
                        onSelectTheme = onSelectTheme,
                    )
                    HairlineDivider(startIndent = 14.dp)
                    ThemePresetGroup(
                        title = "CIEMNE",
                        presets = darkPresets,
                        selectedPreset = state.themePreset,
                        onSelectTheme = onSelectTheme,
                    )
                }
            }

            // 6. Powiadomienia i system
            item {
                SettingsGroupBlock(title = "POWIADOMIENIA I SYSTEM") {
                    NotificationSettingsContent(
                        prefs = state.notificationPreferences,
                        onUpdate = onUpdateNotificationPrefs,
                        showTrayOption = PlatformInfo.supportsTray,
                        closeToTray = state.closeToTray,
                        onCloseToTrayChange = onSetCloseToTray,
                        showAutostartOption = state.autostartSupported,
                        autostartEnabled = state.autostartEnabled,
                        onAutostartChange = onSetAutostartEnabled,
                        onSendTest = onSendTestNotification,
                    )
                }
            }

            // 7. Synchronizacja i eksport (plan, eksport .ics, synchronizacja notatek)
            item {
                val focusManager = LocalFocusManager.current
                var selectedMode by remember(state.notesSyncConfig.mode) {
                    mutableStateOf(state.notesSyncConfig.mode)
                }
                var urlInput by remember(state.notesSyncConfig.endpointUrl) {
                    mutableStateOf(state.notesSyncConfig.endpointUrl)
                }
                var tokenInput by remember { mutableStateOf("") }

                SettingsGroupBlock(title = "SYNCHRONIZACJA I EKSPORT") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Automatyczne odświeżanie planu",
                                    style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary),
                                )
                                Text(
                                    text = "Częstotliwość synchronizacji w tle",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                                )
                            }
                            if (isWide) {
                                Spacer(modifier = Modifier.width(12.dp))
                                SegmentedPillBar(
                                    options = AppContainer.ALLOWED_SYNC_INTERVAL_DAYS.map { it to "${it}d" },
                                    selected = state.syncIntervalDays,
                                    onSelect = onSelectSyncIntervalDays,
                                    compact = true,
                                )
                            }
                        }
                        if (!isWide) {
                            SegmentedPillBar(
                                options = AppContainer.ALLOWED_SYNC_INTERVAL_DAYS.map { it to "${it}d" },
                                selected = state.syncIntervalDays,
                                onSelect = onSelectSyncIntervalDays,
                                compact = true,
                            )
                        }
                    }

                    HairlineDivider(startIndent = 18.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassActionButton(
                            text = "Synchronizuj teraz",
                            icon = Icons.Outlined.Refresh,
                            isLoading = state.isSyncing,
                            onClick = onSyncAllNow,
                            accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                            modifier = Modifier.weight(1f),
                        )
                        GlassActionButton(
                            text = "Eksportuj .ics",
                            icon = Icons.Outlined.FileDownload,
                            isLoading = state.isExportingIcs,
                            enabled = state.activePlanLessons.isNotEmpty(),
                            onClick = onExportIcs,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    HairlineDivider(startIndent = 18.dp)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudSync,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Synchronizacja notatek",
                                    style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary),
                                )
                                Text(
                                    text = "Domyślnie wyłącznie offline · opcjonalnie własny serwer lub WebDAV",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                                )
                            }
                        }

                        SegmentedPillBar(
                            options = listOf(
                                NotesSyncMode.DISABLED to "Tylko lokalnie",
                                NotesSyncMode.REST_JSON to "API POST",
                                NotesSyncMode.WEBDAV_JSON to "WebDAV",
                            ),
                            selected = selectedMode,
                            onSelect = { newMode ->
                                selectedMode = newMode
                                if (newMode == NotesSyncMode.DISABLED && state.notesSyncConfig.mode != NotesSyncMode.DISABLED) {
                                    focusManager.clearFocus(force = true)
                                    onSaveNotesSyncConfig(NotesSyncMode.DISABLED, urlInput, null)
                                }
                            },
                            compact = !isWide,
                        )

                        if (selectedMode != NotesSyncMode.DISABLED) {
                            GlassTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                label = "Adres serwera (URL)",
                                placeholder = "https://notes.twoja-domena.pl/notes lub http://malinka.local:8080/notes",
                            )

                            GlassTextField(
                                value = tokenInput,
                                onValueChange = { tokenInput = it },
                                label = "Token autoryzacji (opcjonalny)",
                                placeholder = "Bearer token lub user:hasło dla WebDAV",
                                visualTransformation = PasswordVisualTransformation(),
                            )

                            if (state.notesSyncConfig.hasToken) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    GlassBadge(
                                        text = "Token zapisany",
                                        backgroundColor = colors.accentEmerald.copy(alpha = if (colors.isLight) 0.14f else 0.26f),
                                        textColor = if (colors.isLight) colors.accentEmerald else colors.textPrimary,
                                    )
                                    GlassActionButton(
                                        text = "Usuń token",
                                        compact = true,
                                        onClick = {
                                            tokenInput = ""
                                            onClearNotesSyncToken()
                                        },
                                        modifier = Modifier.focusProperties { canFocus = false },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                GlassActionButton(
                                    text = "Zapisz i synchronizuj",
                                    icon = Icons.Outlined.Refresh,
                                    isLoading = state.isNotesSyncing,
                                    enabled = urlInput.isNotBlank(),
                                    accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                                    onClick = {
                                        focusManager.clearFocus(force = true)
                                        val tokenToSave = tokenInput.takeIf { it.isNotBlank() }
                                        onSaveNotesSyncConfig(selectedMode, urlInput, tokenToSave)
                                        tokenInput = ""
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusProperties { canFocus = false },
                                )
                            }

                            state.lastNotesSyncError?.takeIf { it.isNotBlank() }?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.labelMedium.copy(color = colors.accentRose),
                                )
                            } ?: state.lastNotesSyncAtEpochMs?.let { syncedAt ->
                                Text(
                                    text = "Ostatnia synchronizacja: ${DateTimeFormatters.formatRelativeSync(syncedAt)}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                                )
                            }

                            Text(
                                text = "Gotowy skrypt serwera na Raspberry Pi znajdziesz w docs/RASPBERRY_SYNC_SERVER.md",
                                style = MaterialTheme.typography.labelSmall.copy(color = colors.textTertiary),
                            )
                        }
                    }
                }
            }

            // 7. Zaawansowane i informacje
            item {
                SettingsGroupBlock(title = "ZAAWANSOWANE I INFORMACJE") {
                    val keysStatus = when {
                        state.hasConsumerOverride -> "Własne klucze zapisane"
                        state.hasConsumerCredentials -> "Skonfigurowane"
                        else -> "Wymagają konfiguracji"
                    }
                    FlatSettingsRow(
                        title = "Klucze USOS API",
                        subtitle = keysStatus,
                        leadingIcon = Icons.Outlined.Key,
                        onClick = { showApiKeysDialog = true },
                        trailing = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                    HairlineDivider(startIndent = 52.dp)
                    FlatSettingsRow(
                        title = "Pokaż wprowadzenie",
                        subtitle = "Ponownie otwórz ekran powitalny",
                        leadingIcon = Icons.Outlined.School,
                        onClick = onReopenOnboarding,
                        trailing = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                    if (state.update.supported) {
                        HairlineDivider(startIndent = 52.dp)
                        UpdateSettingsRows(
                            update = state.update,
                            onCheck = onCheckUpdates,
                            onAutoCheckChange = onSetAutoCheckUpdates,
                        )
                    }
                    HairlineDivider(startIndent = 52.dp)
                    FlatSettingsRow(
                        title = "O aplikacji PolslHub",
                        subtitle = "v${AppBuildConfig.VERSION} · Dane wyłącznie lokalnie",
                        leadingIcon = Icons.Outlined.Info,
                        onClick = { showAboutDialog = true },
                        trailing = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }
        }
    }

    ApiKeysDialog(
        visible = showApiKeysDialog,
        hasConsumerCredentials = state.hasConsumerCredentials,
        hasConsumerOverride = state.hasConsumerOverride,
        onSaveConsumerKeys = onSaveConsumerKeys,
        onClearConsumerOverride = onClearConsumerOverride,
        onDismiss = { showApiKeysDialog = false },
    )

    AboutAppDialog(
        visible = showAboutDialog,
        onOpenUrl = onOpenUrl,
        onDismiss = { showAboutDialog = false },
    )
}

@Composable
private fun SettingsGroupBlock(
    title: String,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = LocalPolslColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = colors.textTertiary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
            )
            trailingAction?.invoke()
        }
        GlassGroupCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun ThemePresetGroup(
    title: String,
    presets: List<ThemePreset>,
    selectedPreset: ThemePreset,
    onSelectTheme: (ThemePreset) -> Unit,
) {
    val colors = LocalPolslColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                color = colors.textTertiary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            ),
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = if (maxWidth >= 440.dp) 5 else 3
            val rows = presets.chunked(columns)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPresets.forEach { preset ->
                            ThemeSwatchTile(
                                preset = preset,
                                selected = preset == selectedPreset,
                                onClick = { onSelectTheme(preset) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat((columns - rowPresets.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchTile(
    preset: ThemePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val swatchColors = when (preset) {
        ThemePreset.LIGHT -> listOf(Color(0xFFEEF3FA), Color(0xFFBFDBFE), Color(0xFF2563EB))
        ThemePreset.LIGHT_PEACH -> listOf(Color(0xFFEAF2FF), Color(0xFFFCE6D8), Color(0xFFEA580C))
        ThemePreset.LIGHT_MINT -> listOf(Color(0xFFECF8F4), Color(0xFFA7F3D0), Color(0xFF059669))
        ThemePreset.LIGHT_LAVENDER -> listOf(Color(0xFFF4EFFD), Color(0xFFDDD6FE), Color(0xFF7C3AED))
        ThemePreset.LIGHT_PAPER -> listOf(Color(0xFFF7F4ED), Color(0xFFEADBC4), Color(0xFFB45309))
        ThemePreset.OBSIDIAN -> listOf(Color(0xFF040507), Color(0xFF11141B), Color(0xFF60A5FA))
        ThemePreset.GRAPHITE -> listOf(Color(0xFF101010), Color(0xFF1E1E1E), Color(0xFF2C2C2C))
        ThemePreset.MIDNIGHT -> listOf(Color(0xFF070D1C), Color(0xFF0E2046), Color(0xFF60A5FA))
        ThemePreset.EMERALD -> listOf(Color(0xFF051210), Color(0xFF0B221D), Color(0xFF34D399))
        ThemePreset.AMETHYST -> listOf(Color(0xFF0B0714), Color(0xFF180F2D), Color(0xFFA78BFA))
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (selected) {
                    Modifier
                        .background(colors.glassActivePillTint)
                        .border(1.5.dp, colors.accent, RoundedCornerShape(14.dp))
                } else {
                    Modifier.background(colors.glassSubtleTint)
                },
            )
            .interactiveClick(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(swatchColors))
                .border(
                    width = 1.dp,
                    color = if (preset.isLight) Color(0xFF0F172A).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.45f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Wybrano",
                    tint = if (preset.isLight) Color(0xFF0F172A) else Color.White,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Text(
            text = preset.displayName,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (selected) colors.textPrimary else colors.textSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun computeInitials(displayName: String?): String {
    val clean = displayName?.trim().orEmpty()
    if (clean.isEmpty()) return "U"
    val parts = clean.split(' ')
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.endsWith(".") && it.first().isLetter() }
    return when {
        parts.size >= 2 -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
        parts.size == 1 -> parts.first().take(2).uppercase()
        else -> "U"
    }
}
