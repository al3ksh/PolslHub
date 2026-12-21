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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemeMode
import pl.polslhub.app.ThemePreset
import pl.polslhub.config.AppBuildConfig
import pl.polslhub.demo.DemoModeSupport
import pl.polslhub.model.MoodleInstance
import pl.polslhub.model.Plan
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
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.GlassPill
import pl.polslhub.ui.components.GlassTextField
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.components.ProminentCard
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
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
    onSelectTheme: (ThemePreset) -> Unit = {},
    onSelectThemeMode: (ThemeMode) -> Unit = {},
    onSelectThemeAccent: (ThemeAccent) -> Unit = {},
    onSelectSyncIntervalDays: (Int) -> Unit,
    onSyncAllNow: () -> Unit,
    onExportIcs: () -> Unit,
    onUpdateNotificationPrefs: ((NotificationPreferences) -> NotificationPreferences) -> Unit = {},
    onSetCloseToTray: (Boolean) -> Unit = {},
    onSetOverlayBlur: (Boolean) -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    onSetAutostartEnabled: (Boolean) -> Unit = {},
    onSaveNotesSyncConfig: (NotesSyncMode, String, String?) -> Unit = { _, _, _ -> },
    onClearNotesSyncToken: () -> Unit = {},
    onReopenOnboarding: () -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    onEnterDemoMode: (() -> Unit)? = null,
    onExitDemoMode: (() -> Unit)? = null,
    onSimulateDemoNotification: (() -> Unit)? = null,
    onLockDevOptions: (() -> Unit)? = null,
    onUnlockDevOptions: () -> Unit = {},
) {
    val colors = LocalPolslColors.current
    var showApiKeysDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var pendingLogout by remember { mutableStateOf<PendingLogout?>(null) }
    var pendingDeletePlan by remember { mutableStateOf<Plan?>(null) }

    val listState = rememberLazyListState()
    val showUpdateCard = state.update.showsUpdateCard()
    val sectionKeys = remember {
        listOf("header", "profile", "moodle", "mail", "plans", "appearance", "notifications", "sync", "advanced")
    }
    val plansIndex = sectionKeys.indexOf("plans")
    LaunchedEffect(scrollTarget, plansIndex) {
        if (scrollTarget == SettingsScrollTarget.PLANS && plansIndex >= 0) {
            snapshotFlow { listState.layoutInfo.totalItemsCount }
                .first { it > plansIndex }
            repeat(2) {
                if (listState.firstVisibleItemIndex == plansIndex && listState.firstVisibleItemScrollOffset == 0) return@repeat
                listState.animateScrollToItem(plansIndex)
            }
            if (listState.firstVisibleItemIndex != plansIndex &&
                ((listState.firstVisibleItemIndex < plansIndex && listState.canScrollForward) ||
                    (listState.firstVisibleItemIndex > plansIndex && listState.canScrollBackward))
            ) {
                listState.scrollToItem(plansIndex)
            }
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
            item(key = "header") {
                LargeTitleHeader(
                    eyebrow = null,
                    title = "Ustawienia",
                    // Phone: back is the floating glass button hosted by App; keep the title row clear of it.
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .padding(end = if (isWide) 0.dp else LocalCompactTopEndReserve.current),
                    trailing = {
                        if (showUpdateCard) {
                            UpdateHeaderPill(update = state.update, compact = !isWide, onClick = onShowUpdateDetails)
                        }
                    },
                )
            }

            // Profile: the one prominent surface (USOS identity + connected services).
            item(key = "profile") {
                ProfileCard(
                    state = state,
                    onLogin = onStartUsosLogin,
                    onLogout = { pendingLogout = PendingLogout.Usos },
                )
            }

            // Moodle
            item(key = "moodle") {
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
                                        onClick = { pendingLogout = PendingLogout.Moodle(inst) },
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Outlook
            item(key = "mail") {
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
                                    onClick = { pendingLogout = PendingLogout.Outlook },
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
            item(key = "plans") {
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
                                        onClick = { pendingDeletePlan = plan },
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }


            // Appearance: one compact row; theme + app icon live in a sheet
            item(key = "appearance") {
                SettingsSection(title = "Wygląd") {
                    AppearanceRow(
                        selectedMode = state.themeMode,
                        selectedAccent = state.themeAccent,
                        isWide = isWide,
                        onSelectMode = onSelectThemeMode,
                        onSelectAccent = onSelectThemeAccent,
                        allowIconSwitch = !state.isDemoMode,
                    )
                    if (PlatformInfo.hasOverlayBlurSetting) {
                        SwitchRow(
                            title = "Rozmycie tła",
                            subtitle = if (PlatformInfo.supportsOverlayBlur) {
                                "Okna i menu rozmywają to, co za nimi"
                            } else {
                                "Wymaga Androida 12+"
                            },
                            icon = Icons.Outlined.BlurOn,
                            checked = state.overlayBlurEnabled && PlatformInfo.supportsOverlayBlur,
                            onCheckedChange = onSetOverlayBlur,
                            enabled = PlatformInfo.supportsOverlayBlur,
                        )
                    }
                }
            }

            // Notifications and system
            item(key = "notifications") {
                SettingsSection(title = "Powiadomienia") {
                    NotificationSettingsContent(
                        prefs = state.notificationPreferences,
                        onUpdate = onUpdateNotificationPrefs,
                        showNotificationStyleOption = PlatformInfo.supportsNotificationStyle,
                        showTrayOption = PlatformInfo.supportsTray,
                        closeToTray = state.closeToTray,
                        onCloseToTrayChange = onSetCloseToTray,
                        showAutostartOption = state.autostartSupported,
                        autostartAvailable = state.autostartAvailable,
                        autostartEnabled = state.autostartEnabled,
                        onAutostartChange = onSetAutostartEnabled,
                        onSendTest = onSendTestNotification,
                    )
                }
            }

            // Sync, export and notes sync
            item(key = "sync") {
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
                        Box(modifier = Modifier.padding(start = SettingsTextIndent, end = 16.dp, bottom = 10.dp)) {
                            SegmentedPillBar(
                                options = AppContainer.ALLOWED_SYNC_INTERVAL_DAYS.map { it to "${it}d" },
                                selected = state.syncIntervalDays,
                                onSelect = onSelectSyncIntervalDays,
                                compact = true,
                            )
                        }
                    }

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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = SettingsTextIndent, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = syncStatusLines.lightCheckLine,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textTertiary,
                                fontSize = 12.sp,
                            ),
                        )
                        Text(
                            text = syncStatusLines.fullSyncLine,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textTertiary,
                                fontSize = 12.sp,
                            ),
                        )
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
                            val tokenFocusRequester = remember { FocusRequester() }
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
            item(key = "advanced") {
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
                            onDownload = onDownloadUpdate,
                            onInstall = onInstallUpdate,
                            onShowDetails = onShowUpdateDetails,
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

            // Developer options: one standalone section, only after the 7-tap unlock (or while demo is active).
            if (DemoModeSupport.isAvailable && (state.devOptionsUnlocked || state.isDemoMode)) {
                item(key = "dev_options") {
                    SettingsSection(title = "Opcje deweloperskie") {
                        if (state.isDemoMode) {
                            SettingsRow(
                                title = "Tryb demo",
                                subtitle = "Aktywny · fikcyjne dane lokalne (brak sieci)",
                                icon = Icons.Outlined.Science,
                                iconTint = colors.accentAmber,
                                trailing = onExitDemoMode?.let { exit ->
                                    {
                                        GlassActionButton(
                                            text = "Wyjdź z trybu demo",
                                            onClick = exit,
                                            compact = true,
                                        )
                                    }
                                },
                            )
                        } else if (onEnterDemoMode != null) {
                            SettingsRow(
                                title = "Tryb demo",
                                subtitle = "Przeglądaj aplikację na fikcyjnych danych bez logowania",
                                icon = Icons.Outlined.Science,
                                iconTint = colors.accentAmber,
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
                                iconTint = colors.accent,
                                onClick = onSimulateDemoNotification,
                            )
                        }
                        if (!state.isDemoMode && onLockDevOptions != null) {
                            SettingsDivider()
                            SettingsRow(
                                title = "Ukryj opcje deweloperskie",
                                icon = Icons.Outlined.Info,
                                iconTint = colors.textSecondary,
                                onClick = onLockDevOptions,
                            )
                        }
                    }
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
        onEmblemTap = if (DemoModeSupport.isAvailable && !state.devOptionsUnlocked) onUnlockDevOptions else null,
        onDismiss = { showAboutDialog = false },
    )

    LogoutConfirmationDialog(
        pendingLogout = pendingLogout,
        onDismiss = { pendingLogout = null },
        onConfirm = { target ->
            pendingLogout = null
            when (target) {
                PendingLogout.Usos -> onLogoutUsos()
                is PendingLogout.Moodle -> onLogoutMoodleInstance(target.instance.id)
                PendingLogout.Outlook -> onLogoutOutlook()
            }
        },
    )

    DeletePlanConfirmationDialog(
        plan = pendingDeletePlan,
        onDismiss = { pendingDeletePlan = null },
        onConfirm = { target ->
            pendingDeletePlan = null
            onDeletePlan(target.id)
        },
    )
}

internal sealed interface PendingLogout {
    data object Usos : PendingLogout
    data class Moodle(val instance: MoodleInstance) : PendingLogout
    data object Outlook : PendingLogout
}

@Composable
internal fun LogoutConfirmationDialog(
    pendingLogout: PendingLogout?,
    onDismiss: () -> Unit,
    onConfirm: (PendingLogout) -> Unit,
) {
    var retained by remember { mutableStateOf(pendingLogout) }
    if (pendingLogout != null) retained = pendingLogout
    val target = retained ?: return

    val (title, subtitle, body) = when (target) {
        PendingLogout.Usos -> Triple(
            "Wylogować z USOS?",
            null,
            "Token sesji USOS oraz nazwa użytkownika zostaną usunięte z tego urządzenia, a synchronizacja z USOS zostanie wstrzymana do ponownego zalogowania. Pobrane plany zajęć, oceny, notatki i własne klucze API pozostaną zapisane lokalnie.",
        )
        is PendingLogout.Moodle -> Triple(
            "Wylogować z Moodle?",
            "${target.instance.displayName} · ${target.instance.slug.uppercase()}",
            "Połączenie z wydziałem „${target.instance.displayName}” (${target.instance.slug.uppercase()}) oraz zapisany token zostaną usunięte. Z urządzenia znikną też pobrane kursy, zadania, oceny i materiały tego wydziału. Twoje notatki pozostaną zachowane.",
        )
        PendingLogout.Outlook -> Triple(
            "Wylogować z Outlooka?",
            null,
            "Tokeny sesji Outlook oraz lokalnie pobrane wiadomości w aplikacji zostaną usunięte z tego urządzenia. Poczta na serwerze Microsoft 365 pozostanie nienaruszona.",
        )
    }

    SettingsDestructiveConfirmDialog(
        visible = pendingLogout != null,
        title = title,
        subtitle = subtitle,
        body = body,
        confirmLabel = "Wyloguj",
        onDismiss = onDismiss,
        onConfirm = { if (pendingLogout != null) onConfirm(target) },
    )
}

@Composable
internal fun DeletePlanConfirmationDialog(
    plan: Plan?,
    onDismiss: () -> Unit,
    onConfirm: (Plan) -> Unit,
) {
    var retained by remember { mutableStateOf(plan) }
    if (plan != null) retained = plan
    val target = retained ?: return

    val kindLabel = when (target.kind) {
        PlanKind.ME -> "Własny"
        PlanKind.LECTURER -> "Prowadzący"
        PlanKind.ROOM -> "Sala"
        PlanKind.GROUP -> "Grupa"
    }
    SettingsDestructiveConfirmDialog(
        visible = plan != null,
        title = "Usunąć plan „${target.name}”?",
        subtitle = kindLabel,
        body = "Zapisane zajęcia i historia zmian tego planu zostaną usunięte z urządzenia. W razie potrzeby możesz dodać go ponownie później.",
        confirmLabel = "Usuń",
        onDismiss = onDismiss,
        onConfirm = { if (plan != null) onConfirm(target) },
    )
}

@Composable
private fun SettingsDestructiveConfirmDialog(
    visible: Boolean,
    title: String,
    subtitle: String?,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalPolslColors.current
    GlassDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        subtitle = subtitle,
    ) {
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassActionButton(text = "Anuluj", onClick = onDismiss)
            GlassActionButton(
                text = confirmLabel,
                onClick = onConfirm,
                accent = colors.accentRose,
            )
        }
    }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (state.isDemoMode) {
                        GlassBadge(
                            text = "DEMO",
                            backgroundColor = colors.accentAmber.copy(alpha = if (colors.isLight) 0.18f else 0.28f),
                            textColor = if (colors.isLight) colors.accentAmber else colors.textPrimary,
                        )
                    }
                }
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
    val focusManager = LocalFocusManager.current
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .interactiveClick {
                focusManager.clearFocus(force = true)
                onClick()
            },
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
