package pl.polslhub.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Palette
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
import pl.polslhub.config.AppBuildConfig
import pl.polslhub.model.PlanKind
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.platform.AppIconPlatform
import pl.polslhub.platform.NotificationPreferences
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.SettingsScrollTarget
import pl.polslhub.ui.components.AboutAppDialog
import pl.polslhub.ui.components.ApiKeysDialog
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassBadge
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.GlassTextField
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.components.ProminentCard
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
    scrollTarget: SettingsScrollTarget? = null,
    onScrollTargetConsumed: () -> Unit = {},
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

    val listState = rememberLazyListState()
    val plansIndex = if (state.update.showsUpdateCard()) 5 else 4
    LaunchedEffect(scrollTarget) {
        if (scrollTarget == SettingsScrollTarget.PLANS) {
            listState.animateScrollToItem(plansIndex)
            onScrollTargetConsumed()
        }
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 740.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = if (isWide) 24.dp else 16.dp,
                end = if (isWide) 24.dp else 16.dp,
                top = 12.dp,
                bottom = contentBottomPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            item {
                LargeTitleHeader(
                    eyebrow = null,
                    title = "Ustawienia",
                    modifier = Modifier.padding(horizontal = 4.dp),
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

            // Profile: the one prominent surface (USOS identity + connected services).
            item {
                ProfileCard(
                    state = state,
                    onLogin = onStartUsosLogin,
                    onLogout = onLogoutUsos,
                )
            }

            // Update (only when an update is available / in progress)
            if (state.update.showsUpdateCard()) {
                item {
                    SettingsSection(title = "Aktualizacja") {
                        UpdateStatusCard(
                            update = state.update,
                            onDownload = onDownloadUpdate,
                            onInstall = onInstallUpdate,
                            onShowDetails = onShowUpdateDetails,
                        )
                    }
                }
            }

            // Moodle
            item {
                SettingsSection(
                    title = "Moodle",
                    trailingAction = {
                        SectionTextAction(text = "Dodaj wydział", onClick = { onOpenMoodleLogin(null) })
                    },
                ) {
                    if (state.moodleInstances.isEmpty()) {
                        SettingsRow(
                            title = "Brak podłączonych wydziałów",
                            subtitle = "Dodaj wydział, aby widzieć terminy zadań i kursy.",
                            icon = Icons.Outlined.School,
                            iconTint = colors.accentCoral,
                            onClick = { onOpenMoodleLogin(null) },
                        )
                    } else {
                        state.moodleInstances.forEachIndexed { idx, inst ->
                            if (idx > 0) SettingsDivider()
                            val userText = inst.fullName ?: inst.username ?: "Zalogowano"
                            val syncText = DateTimeFormatters.formatRelativeSync(inst.lastSyncedAtEpochMs)
                            SettingsRow(
                                title = inst.displayName,
                                subtitle = "${inst.slug.uppercase()} · $userText · $syncText",
                                icon = Icons.Outlined.School,
                                iconTint = colors.accentCoral,
                                trailing = {
                                    SettingsIconButton(
                                        icon = Icons.Outlined.Refresh,
                                        description = "Synchronizuj wydział",
                                        tint = colors.textSecondary,
                                        onClick = { onSyncMoodleInstance(inst.id) },
                                    )
                                    SettingsIconButton(
                                        icon = Icons.Outlined.DeleteOutline,
                                        description = "Odłącz wydział",
                                        tint = colors.accentRose,
                                        onClick = { onLogoutMoodleInstance(inst.id) },
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Outlook
            item {
                SettingsSection(title = "Poczta") {
                    if (state.isOutlookLoggedIn) {
                        val mailAddress = state.outlookEmail?.takeIf { it.isNotBlank() } ?: "@student.polsl.pl"
                        SettingsRow(
                            title = mailAddress,
                            subtitle = "Outlook · Microsoft 365",
                            icon = Icons.Outlined.Mail,
                            iconTint = colors.accent,
                            trailing = {
                                if (isWide) {
                                    GlassActionButton(
                                        text = "Otwórz Outlook",
                                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                        onClick = onOpenOutlookWeb,
                                        compact = true,
                                    )
                                }
                                SettingsIconButton(
                                    icon = Icons.AutoMirrored.Outlined.Logout,
                                    description = "Wyloguj z Outlooka",
                                    tint = colors.textSecondary,
                                    onClick = onLogoutOutlook,
                                )
                            },
                        )
                    } else {
                        SettingsRow(
                            title = "Poczta studencka",
                            subtitle = "Niepołączono · @student.polsl.pl",
                            icon = Icons.Outlined.Mail,
                            iconTint = colors.textSecondary,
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

            // Plans
            item {
                SettingsSection(
                    title = "Plany zajęć",
                    trailingAction = {
                        SectionTextAction(text = "Dodaj plan", onClick = onOpenAddPlan)
                    },
                ) {
                    state.plans.forEachIndexed { idx, plan ->
                        if (idx > 0) SettingsDivider()
                        val kindLabel = when (plan.kind) {
                            PlanKind.ME -> "Własny"
                            PlanKind.LECTURER -> "Prowadzący"
                            PlanKind.ROOM -> "Sala"
                            PlanKind.GROUP -> "Grupa"
                        }
                        val syncText = DateTimeFormatters.formatRelativeSync(plan.lastSyncedAtEpochMs)
                        SettingsRow(
                            title = plan.name,
                            subtitle = "$kindLabel · Synch.: $syncText",
                            icon = if (plan.isActive) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked,
                            iconTint = if (plan.isActive) colors.accent else colors.textTertiary,
                            onClick = { onSelectPlan(plan.id) },
                            chevron = false,
                            trailing = if (plan.id != "me") {
                                {
                                    SettingsIconButton(
                                        icon = Icons.Outlined.DeleteOutline,
                                        description = "Usuń plan",
                                        tint = colors.accentRose,
                                        onClick = { onDeletePlan(plan.id) },
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }

            // Appearance: theme swatches (5 light + 5 dark) and the app icon
            item {
                val lightPresets = remember { ThemePreset.entries.filter { it.isLight } }
                val darkPresets = remember { ThemePreset.entries.filter { !it.isLight } }
                SettingsSection(title = "Wygląd") {
                    ThemePresetGroup(
                        title = "Jasne",
                        presets = lightPresets,
                        selectedPreset = state.themePreset,
                        onSelectTheme = onSelectTheme,
                    )
                    SettingsDivider(startIndent = 16.dp)
                    ThemePresetGroup(
                        title = "Ciemne",
                        presets = darkPresets,
                        selectedPreset = state.themePreset,
                        onSelectTheme = onSelectTheme,
                    )
                    if (AppIconPlatform.isSupported) {
                        SettingsDivider(startIndent = 16.dp)
                        SettingsRow(
                            title = "Ikona aplikacji",
                            icon = Icons.Outlined.Palette,
                            iconTint = colors.accentCoral,
                            chevron = false,
                        )
                        AppIconPickerRow()
                    }
                }
            }

            // Notifications and system
            item {
                SettingsSection(title = "Powiadomienia") {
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

            // Sync, export and notes sync
            item {
                val focusManager = LocalFocusManager.current
                var selectedMode by remember(state.notesSyncConfig.mode) {
                    mutableStateOf(state.notesSyncConfig.mode)
                }
                var urlInput by remember(state.notesSyncConfig.endpointUrl) {
                    mutableStateOf(state.notesSyncConfig.endpointUrl)
                }
                var tokenInput by remember { mutableStateOf("") }

                SettingsSection(title = "Synchronizacja") {
                    SettingsRow(
                        title = "Odświeżanie planu",
                        subtitle = "Jak często synchronizować w tle",
                        icon = Icons.Outlined.Refresh,
                        iconTint = colors.accent,
                        trailing = if (isWide) {
                            {
                                SegmentedPillBar(
                                    options = AppContainer.ALLOWED_SYNC_INTERVAL_DAYS.map { it to "${it}d" },
                                    selected = state.syncIntervalDays,
                                    onSelect = onSelectSyncIntervalDays,
                                    compact = true,
                                )
                            }
                        } else {
                            null
                        },
                    )
                    if (!isWide) {
                        Box(modifier = Modifier.padding(start = SettingsTextIndent, end = 16.dp, bottom = 12.dp)) {
                            SegmentedPillBar(
                                options = AppContainer.ALLOWED_SYNC_INTERVAL_DAYS.map { it to "${it}d" },
                                selected = state.syncIntervalDays,
                                onSelect = onSelectSyncIntervalDays,
                                compact = true,
                            )
                        }
                    }

                    SettingsDivider(startIndent = 16.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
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

                    SettingsDivider(startIndent = 16.dp)

                    SettingsRow(
                        title = "Synchronizacja notatek",
                        subtitle = "Domyślnie tylko offline · opcjonalnie własny serwer lub WebDAV",
                        icon = Icons.Outlined.CloudSync,
                        iconTint = colors.accentEmerald,
                    )
                    SettingsBlock(verticalSpacing = 12.dp) {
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

            // Advanced and about
            item {
                SettingsSection(title = "Zaawansowane") {
                    val keysStatus = when {
                        state.hasConsumerOverride -> "Własne klucze zapisane"
                        state.hasConsumerCredentials -> "Skonfigurowane"
                        else -> "Wymagają konfiguracji"
                    }
                    SettingsRow(
                        title = "Klucze USOS API",
                        value = keysStatus,
                        icon = Icons.Outlined.Key,
                        iconTint = colors.textSecondary,
                        onClick = { showApiKeysDialog = true },
                    )
                    SettingsDivider()
                    SettingsRow(
                        title = "Pokaż wprowadzenie",
                        icon = Icons.Outlined.School,
                        iconTint = colors.textSecondary,
                        onClick = onReopenOnboarding,
                    )
                    if (state.update.supported) {
                        SettingsDivider()
                        UpdateSettingsRows(
                            update = state.update,
                            onCheck = onCheckUpdates,
                            onAutoCheckChange = onSetAutoCheckUpdates,
                        )
                    }
                    SettingsDivider()
                    SettingsRow(
                        title = "O aplikacji PolslHub",
                        value = "v${AppBuildConfig.VERSION}",
                        icon = Icons.Outlined.Info,
                        iconTint = colors.textSecondary,
                        onClick = { showAboutDialog = true },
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

/** Avatar, name and connected services; the single prominent card of the screen. */
@Composable
private fun ProfileCard(
    state: PolslHubUiState,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val loggedIn = state.isUsosLoggedIn
    val displayName = state.usosUserDisplayName?.takeIf { it.isNotBlank() } ?: if (loggedIn) "Konto USOS" else "Nie zalogowano"
    val services = buildList {
        if (loggedIn) add("USOS")
        if (state.moodleInstances.isNotEmpty()) add("Moodle ${state.moodleInstances.size}")
        if (state.isOutlookLoggedIn) add("Outlook")
    }
    val status = if (services.isEmpty()) "Połącz konto USOS, aby pobrać plan" else services.joinToString(" · ")

    ProminentCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.accent.copy(alpha = if (colors.isLight) 0.16f else 0.30f)),
                contentAlignment = Alignment.Center,
            ) {
                if (loggedIn) {
                    Text(
                        text = computeInitials(state.usosUserDisplayName),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.accent,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Login,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary, fontSize = 13.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (loggedIn) {
                GlassActionButton(
                    text = "Wyloguj",
                    icon = Icons.AutoMirrored.Outlined.Logout,
                    onClick = onLogout,
                    compact = true,
                )
            } else {
                GlassActionButton(
                    text = "Zaloguj",
                    icon = Icons.AutoMirrored.Outlined.Login,
                    onClick = onLogin,
                    accent = if (colors.isLight) colors.accent else colors.accent.copy(alpha = 0.45f),
                    compact = true,
                )
            }
        }
    }
}

/** Quiet accent text action shown on the right of a section caption. */
@Composable
private fun SectionTextAction(text: String, onClick: () -> Unit) {
    val colors = LocalPolslColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(
            color = colors.accent,
            fontWeight = FontWeight.SemiBold,
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun SettingsIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .interactiveClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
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
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                color = colors.textSecondary,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.padding(horizontal = 4.dp),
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
                    Modifier.border(1.5.dp, colors.accent, RoundedCornerShape(14.dp))
                } else {
                    Modifier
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
