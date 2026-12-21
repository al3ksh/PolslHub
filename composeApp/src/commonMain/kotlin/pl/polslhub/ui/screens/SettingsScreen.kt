package pl.polslhub.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Power
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.app.ThemePreset
import pl.polslhub.config.AppBuildConfig
import pl.polslhub.demo.DemoModeSupport
import pl.polslhub.model.Plan
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.platform.AppIconPlatform
import pl.polslhub.platform.NotificationPreferences
import pl.polslhub.platform.PlatformBackHandler
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.SettingsCategory
import pl.polslhub.ui.SettingsScrollTarget
import pl.polslhub.ui.components.AboutAppDialog
import pl.polslhub.ui.components.ApiKeysDialog
import pl.polslhub.ui.components.LargeTitleHeader
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.LocalPolslColors

@Composable
fun SettingsScreen(
    state: PolslHubUiState,
    isWide: Boolean,
    contentBottomPadding: PaddingValues,
    onBack: (() -> Unit)? = null,
    scrollTarget: SettingsScrollTarget? = null,
    onScrollTargetConsumed: () -> Unit = {},
    selectedCategory: SettingsCategory? = null,
    onSelectCategory: ((SettingsCategory?) -> Unit)? = null,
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
    var internalCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    val currentCategory = if (onSelectCategory != null) selectedCategory else internalCategory
    val setCategory: (SettingsCategory?) -> Unit = { cat ->
        if (onSelectCategory != null) {
            onSelectCategory(cat)
        } else {
            internalCategory = cat
        }
    }

    var showApiKeysDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var pendingLogout by remember { mutableStateOf<PendingLogout?>(null) }
    var pendingDeletePlan by remember { mutableStateOf<Plan?>(null) }
    var iconRevision by remember { mutableStateOf(0) }

    LaunchedEffect(scrollTarget) {
        if (scrollTarget == SettingsScrollTarget.PLANS) {
            setCategory(SettingsCategory.PLANS)
            onScrollTargetConsumed()
        }
    }

    PlatformBackHandler(enabled = !isWide && currentCategory != null) {
        setCategory(null)
    }

    val iconLabel = if (!state.isDemoMode && AppIconPlatform.isSupported) {
        remember(iconRevision) { AppIconPlatform.current().label }
    } else {
        null
    }

    val showUpdateCard = state.update.showsUpdateCard()
    val categoryItems = remember(state, iconLabel) {
        listOf(
            CategoryNavItem(SettingsCategory.ACCOUNTS, Icons.Outlined.Power, "USOS, Moodle, poczta"),
            CategoryNavItem(SettingsCategory.PLANS, Icons.Outlined.CalendarToday, plansSummary(state.plans)),
            CategoryNavItem(SettingsCategory.NOTIFICATIONS, Icons.Outlined.Notifications, notificationSummary(state.notificationPreferences)),
            CategoryNavItem(SettingsCategory.SYNC, Icons.Outlined.Refresh, "Plan ${syncIntervalLabel(state.syncIntervalDays)}"),
            CategoryNavItem(
                SettingsCategory.APPEARANCE,
                Icons.Outlined.Palette,
                if (iconLabel != null) "${state.themePreset.displayName} · ikona $iconLabel" else state.themePreset.displayName,
            ),
            CategoryNavItem(
                SettingsCategory.ABOUT,
                Icons.Outlined.Info,
                if (state.update.hasPendingUpdate) {
                    "Dostępna ${state.update.available?.version.orEmpty()}"
                } else {
                    "Wersja ${AppBuildConfig.VERSION}"
                },
                showDot = state.update.hasPendingUpdate,
            ),
        )
    }

    val renderCategoryContent: @Composable (SettingsCategory) -> Unit = { category ->
        when (category) {
            SettingsCategory.ACCOUNTS -> AccountsSettingsContent(
                state = state,
                isWide = isWide,
                onStartUsosLogin = onStartUsosLogin,
                onRequestLogout = { pendingLogout = it },
                onOpenMoodleLogin = onOpenMoodleLogin,
                onSyncMoodleInstance = onSyncMoodleInstance,
                onOpenMailSetup = onOpenMailSetup,
                onOpenOutlookWeb = onOpenOutlookWeb,
            )
            SettingsCategory.PLANS -> PlansSettingsContent(
                state = state,
                isWide = isWide,
                onSelectPlan = onSelectPlan,
                onOpenAddPlan = onOpenAddPlan,
                onSyncAllNow = onSyncAllNow,
                onExportIcs = onExportIcs,
                onRequestDeletePlan = { pendingDeletePlan = it },
            )
            SettingsCategory.NOTIFICATIONS -> NotificationSettingsContent(
                prefs = state.notificationPreferences,
                isWide = isWide,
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
            SettingsCategory.SYNC -> SyncSettingsContent(
                state = state,
                isWide = isWide,
                onSelectSyncIntervalDays = onSelectSyncIntervalDays,
                onSyncAllNow = onSyncAllNow,
                onSaveNotesSyncConfig = onSaveNotesSyncConfig,
                onClearNotesSyncToken = onClearNotesSyncToken,
            )
            SettingsCategory.APPEARANCE -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SettingsCard {
                    Column(modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)) {
                        AppearanceContent(
                            selectedPreset = state.themePreset,
                            onSelectTheme = onSelectTheme,
                            onIconChanged = { iconRevision += 1 },
                            allowIconSwitch = !state.isDemoMode,
                        )
                    }
                }
                if (PlatformInfo.hasOverlayBlurSetting) {
                    SettingsCard {
                        SwitchRow(
                            title = "Rozmycie tła",
                            subtitle = if (PlatformInfo.supportsOverlayBlur) {
                                "Okna i menu rozmywają to, co za nimi"
                            } else {
                                "Wymaga Androida 12+"
                            },
                            checked = state.overlayBlurEnabled && PlatformInfo.supportsOverlayBlur,
                            onCheckedChange = onSetOverlayBlur,
                            enabled = PlatformInfo.supportsOverlayBlur,
                        )
                    }
                }
            }
            SettingsCategory.ABOUT -> AboutSettingsContent(
                state = state,
                onCheckUpdates = onCheckUpdates,
                onShowUpdateDetails = onShowUpdateDetails,
                onDownloadUpdate = onDownloadUpdate,
                onInstallUpdate = onInstallUpdate,
                onSetAutoCheckUpdates = onSetAutoCheckUpdates,
                onReopenOnboarding = onReopenOnboarding,
                onOpenApiKeys = { showApiKeysDialog = true },
                onOpenAboutDialog = { showAboutDialog = true },
                onOpenUrl = onOpenUrl,
                onEnterDemoMode = onEnterDemoMode,
                onExitDemoMode = onExitDemoMode,
                onSimulateDemoNotification = onSimulateDemoNotification,
                onLockDevOptions = onLockDevOptions,
                onUnlockDevOptions = onUnlockDevOptions,
            )
        }
    }

    if (isWide) {
        val activeCategory = currentCategory ?: SettingsCategory.ACCOUNTS
        val paneScroll = rememberScrollState()
        LaunchedEffect(activeCategory) { paneScroll.scrollTo(0) }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Row(modifier = Modifier.widthIn(max = 1120.dp).fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(304.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = 14.dp,
                            end = 14.dp,
                            top = 24.dp,
                            bottom = contentBottomPadding.calculateBottomPadding() + 24.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Ustawienia",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = colors.textPrimary,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                        )
                        if (showUpdateCard) {
                            UpdateHeaderPill(update = state.update, compact = true, onClick = onShowUpdateDetails)
                        }
                    }

                    SettingsHeroCard(
                        state = state,
                        compact = true,
                        onLogin = onStartUsosLogin,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        categoryItems.forEach { item ->
                            val selected = item.category == activeCategory
                            SettingsDesktopNavRow(
                                item = item,
                                selected = selected,
                                onClick = { setCategory(item.category) },
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(colors.divider),
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(paneScroll)
                        .padding(
                            start = 32.dp,
                            end = 32.dp,
                            top = 28.dp,
                            bottom = contentBottomPadding.calculateBottomPadding() + 28.dp,
                        ),
                ) {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        Text(
                            text = activeCategory.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                color = colors.textPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.padding(bottom = 18.dp),
                        )
                        renderCategoryContent(activeCategory)
                    }
                }
            }
        }
    } else {
        AnimatedContent(
            targetState = currentCategory,
            transitionSpec = { fadeIn(tween(150)).togetherWith(fadeOut(tween(100))) },
            label = "settings_category",
            modifier = Modifier.fillMaxSize(),
        ) { target ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = contentBottomPadding.calculateBottomPadding() + 24.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LargeTitleHeader(
                    eyebrow = null,
                    title = target?.title ?: "Ustawienia",
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .padding(end = LocalCompactTopEndReserve.current),
                    trailing = {
                        if (target == null && showUpdateCard) {
                            UpdateHeaderPill(update = state.update, compact = true, onClick = onShowUpdateDetails)
                        }
                    },
                )

                if (target == null) {
                    SettingsHeroCard(
                        state = state,
                        compact = false,
                        onLogin = onStartUsosLogin,
                    )

                    SettingsCard {
                        SettingsOverviewRow(categoryItems[0]) { setCategory(SettingsCategory.ACCOUNTS) }
                        SettingsDivider()
                        SettingsOverviewRow(categoryItems[1]) { setCategory(SettingsCategory.PLANS) }
                    }

                    SettingsCard {
                        SettingsOverviewRow(categoryItems[2]) { setCategory(SettingsCategory.NOTIFICATIONS) }
                        SettingsDivider()
                        SettingsOverviewRow(categoryItems[3]) { setCategory(SettingsCategory.SYNC) }
                        SettingsDivider()
                        SettingsOverviewRow(categoryItems[4]) { setCategory(SettingsCategory.APPEARANCE) }
                    }

                    SettingsCard {
                        SettingsOverviewRow(categoryItems[5]) { setCategory(SettingsCategory.ABOUT) }
                    }
                } else {
                    renderCategoryContent(target)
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
