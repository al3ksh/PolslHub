package pl.polslhub.ui

import pl.polslhub.config.AppBuildConfig
import pl.polslhub.demo.DemoDataSeeder
import pl.polslhub.demo.DemoModeSupport
import pl.polslhub.platform.NotificationBridge
import pl.polslhub.platform.NotificationChannelKind
import pl.polslhub.update.UpdateController
import pl.polslhub.update.UpdateUiState
import pl.polslhub.platform.NotificationPreferences
import pl.polslhub.platform.OutlookWebViewSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import pl.polslhub.AppDestination
import pl.polslhub.app.AppContainer
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemeMode
import pl.polslhub.app.ThemePreset
import pl.polslhub.mail.OUTLOOK_WEB_URL
import pl.polslhub.mail.OutlookAdminConsentRequiredException
import pl.polslhub.mail.OutlookRepository
import pl.polslhub.mail.PkceHelper
import pl.polslhub.model.AppNotification
import pl.polslhub.model.Lesson
import pl.polslhub.model.MailMessage
import pl.polslhub.model.MoodleAssignment
import pl.polslhub.model.MoodleCourse
import pl.polslhub.model.MoodleGrade
import io.ktor.http.decodeURLPart
import pl.polslhub.model.MoodleInstance
import pl.polslhub.model.MoodleModule
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanChange
import pl.polslhub.model.PlanKind
import pl.polslhub.model.StudentNote
import pl.polslhub.model.SyncResult
import pl.polslhub.model.UsosGrade
import pl.polslhub.model.UsosTestNode
import pl.polslhub.notes.NotesSyncConfig
import pl.polslhub.notes.NotesSyncMode
import pl.polslhub.platform.DesktopAutostart
import pl.polslhub.platform.InAppNotificationSource
import pl.polslhub.platform.LocalOAuth2ServerHandle
import pl.polslhub.platform.LocalOAuthServerHandle
import pl.polslhub.platform.SyncTrigger
import pl.polslhub.platform.looksLikePdf
import pl.polslhub.ui.util.DateTimeFormatters
import pl.polslhub.usos.UsosBuildingDto
import pl.polslhub.usos.UsosOAuthClient
import pl.polslhub.usos.UsosRoomDto
import pl.polslhub.usos.UsosTeacherSearchItem

enum class ScheduleViewMode(val label: String) {
    DAY("Dziś"),
    WEEK("Tydzień"),
}

enum class DeadlineFilter(val label: String) {
    ALL("Wszystkie"),
    NEXT_24H("24h"),
    NEXT_7D("Tydzień"),
}

/** Sections of the Settings screen that can be scrolled to on open. */
enum class SettingsScrollTarget { PLANS }

/** Top-level categories of the Settings screen. */
enum class SettingsCategory(val title: String) {
    ACCOUNTS("Konta"),
    PLANS("Plany zajęć"),
    NOTIFICATIONS("Powiadomienia"),
    SYNC("Synchronizacja"),
    APPEARANCE("Wygląd"),
    ABOUT("O aplikacji"),
}

enum class GradesTab(val label: String) {
    USOS("USOS"),
    TESTS("Sprawdziany"),
    MOODLE("Moodle"),
}

enum class AddPlanTab(val label: String) {
    LECTURER("Prowadzący"),
    ROOM("Sala"),
    GROUP("Grupa"),
}

sealed interface UsosOAuthDialogState {
    data object Hidden : UsosOAuthDialogState
    data object Starting : UsosOAuthDialogState
    data class AwaitingVerification(
        val requestToken: String,
        val requestTokenSecret: String,
        val authorizeUrl: String,
        val isLoopbackMode: Boolean,
        val allowManualPin: Boolean,
    ) : UsosOAuthDialogState

    data object Exchanging : UsosOAuthDialogState
    data class Error(val message: String) : UsosOAuthDialogState
}

data class UiBannerMessage(
    val id: Long,
    val text: String,
    val isError: Boolean = false,
    val authRequiredProvider: String? = null,
    val actions: List<BannerAction> = emptyList(),
)

/** A tappable action chip shown inside a banner (e.g. "Pokaż w folderze"). */
class BannerAction(val label: String, val onClick: () -> Unit)

/** A downloaded file shown in the in-app PDF viewer. Identity equality on purpose (holds raw bytes). */
class PdfViewerFile(
    val fileName: String,
    val bytes: ByteArray,
    val mimeType: String?,
)

data class PolslHubUiState(
    val currentDestination: AppDestination = AppDestination.TIMETABLE,
    val previousDestination: AppDestination = AppDestination.TIMETABLE,
    val previousBeforeNotes: AppDestination = AppDestination.TIMETABLE,
    val scheduleMode: ScheduleViewMode = ScheduleViewMode.DAY,
    val scheduleModeUserSelected: Boolean = false,
    val selectedDate: LocalDate = DateTimeFormatters.today(),
    val todayDate: LocalDate = DateTimeFormatters.today(),
    /** Bumped when "Plan" is re-tapped while open: phone Day timeline scrolls to now. */
    val scrollToNowTick: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeAccent: ThemeAccent = ThemeAccent.BLUE,
    val themePreset: ThemePreset = ThemePreset.OBSIDIAN,
    val syncIntervalDays: Int = AppContainer.DEFAULT_SYNC_INTERVAL_DAYS,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val closeToTray: Boolean = true,
    val overlayBlurEnabled: Boolean = true,
    /** Hidden developer options (demo mode) unlocked by tapping the app emblem 7 times in About. */
    val devOptionsUnlocked: Boolean = false,
    val isSyncing: Boolean = false,
    /** When the last manual "sync everything" finished (success or not), for "checked at HH:mm" feedback. */
    val lastManualSyncAtEpochMs: Long? = null,
    val lastLightSyncAtEpochMs: Long? = null,
    val lastFullSyncAtEpochMs: Long? = null,
    val lastBackgroundSyncFailed: Boolean = false,
    val isExportingIcs: Boolean = false,

    // USOS auth & config
    val isUsosLoggedIn: Boolean = false,
    val usosUserDisplayName: String? = null,
    /** One-shot: Settings opens this category when navigated to via shortcut, then clears it. */
    val settingsScrollTarget: SettingsScrollTarget? = null,
    /** Selected category inside Settings (null = overview list on phone, default pane on desktop). */
    val settingsCategory: SettingsCategory? = null,
    val hasConsumerCredentials: Boolean = false,
    val hasConsumerOverride: Boolean = false,
    val oauthDialogState: UsosOAuthDialogState = UsosOAuthDialogState.Hidden,

    // Timetable & Changes
    val plans: List<Plan> = emptyList(),
    val activePlan: Plan? = null,
    val activePlanLessons: List<Lesson> = emptyList(),
    /** Read-only, non-persisted plan currently previewed (e.g. a lecturer's timetable). */
    val previewPlan: Plan? = null,
    val pdfViewer: PdfViewerFile? = null,
    val previewLessons: List<Lesson> = emptyList(),
    val isLoadingPreview: Boolean = false,
    val changes: List<PlanChange> = emptyList(),
    val unseenChangesCount: Int = 0,
    /** Notification history ("Powiadomienia"), newest first, max ~200. */
    val notificationHistory: List<AppNotification> = emptyList(),
    val unseenNotificationsCount: Int = 0,
    /** Entries unseen when the notifications screen was opened (kept highlighted while it stays open). */
    val highlightedNotificationIds: Set<Long> = emptySet(),
    val highlightedChangeIds: Set<Long> = emptySet(),

    // USOS Grades & Sprawdziany
    val usosGrades: List<UsosGrade> = emptyList(),
    val newUsosGradesCount: Int = 0,
    val usosTestNodes: List<UsosTestNode> = emptyList(),
    val crstestsScopeMissing: Boolean = false,

    // Student Notes & Self-Hosted Sync
    val notes: List<StudentNote> = emptyList(),
    val notesSyncConfig: NotesSyncConfig = NotesSyncConfig(NotesSyncMode.DISABLED, "", false),
    val isNotesSyncing: Boolean = false,
    val lastNotesSyncError: String? = null,
    val lastNotesSyncAtEpochMs: Long? = null,
    val selectedNoteId: String? = null,

    // Desktop Autostart & Command Palette & Room Search
    val autostartSupported: Boolean = DesktopAutostart.isSupported,
    val autostartAvailable: Boolean = DesktopAutostart.isAvailable,
    val autostartEnabled: Boolean = false,
    val showCommandPalette: Boolean = false,
    val initialRoomSearchQuery: String? = null,

    // Moodle
    val moodleInstances: List<MoodleInstance> = emptyList(),
    val moodleCourses: List<MoodleCourse> = emptyList(),
    val moodleAssignments: List<MoodleAssignment> = emptyList(),
    val moodleGrades: List<MoodleGrade> = emptyList(),
    val deadlineFilter: DeadlineFilter = DeadlineFilter.ALL,
    val selectedDeadlineInstanceId: String? = null,
    val gradesTab: GradesTab = GradesTab.USOS,
    val courseSearchQuery: String = "",
    val selectedCourseKey: String? = null,
    val modulesByCourseKey: Map<String, List<MoodleModule>> = emptyMap(),
    val loadingCourseKeys: Set<String> = emptySet(),
    val downloadingModuleIds: Set<String> = emptySet(),
    val isMoodleLoginSubmitting: Boolean = false,
    val moodleLoginError: String? = null,
    val showMoodleLoginDialog: Boolean = false,
    val moodleReauthSlug: String? = null,

    // Outlook Mail
    val isOutlookLoggedIn: Boolean = false,
    val outlookEmail: String? = null,
    val outlookClientId: String = "",
    val outlookAuthInProgress: Boolean = false,
    val outlookAdminConsentBlocked: Boolean = false,
    val mailMessages: List<MailMessage> = emptyList(),
    val unreadMailCount: Int = 0,
    val selectedMailMessage: MailMessage? = null,
    val isLoadingMailBody: Boolean = false,
    val isRefreshingMail: Boolean = false,
    val mailUnreadOnlyFilter: Boolean = false,
    val mailSearchQuery: String = "",

    // Add Plan Search
    val showAddPlanDialog: Boolean = false,
    val addPlanTab: AddPlanTab = AddPlanTab.LECTURER,
    val teacherQuery: String = "",
    val teacherResults: List<UsosTeacherSearchItem> = emptyList(),
    val isSearchingTeachers: Boolean = false,
    val teacherSearchError: String? = null,
    val buildings: List<UsosBuildingDto> = emptyList(),
    val isLoadingBuildings: Boolean = false,
    val selectedBuildingId: String? = null,
    val buildingRooms: List<UsosRoomDto> = emptyList(),
    val isLoadingRooms: Boolean = false,
    val roomSearchError: String? = null,

    // Modals & Banners
    val inspectedLesson: Lesson? = null,
    val inspectedAssignment: MoodleAssignment? = null,
    val banner: UiBannerMessage? = null,

    // First-run setup ("strefa setupu")
    val showOnboarding: Boolean = false,

    // Developer demo mode (isolated fake data, debug/dev runs only)
    val isDemoMode: Boolean = false,

    // In-app updater (GitHub Releases)
    val update: UpdateUiState = UpdateUiState(currentVersion = AppBuildConfig.VERSION),
)

@OptIn(ExperimentalCoroutinesApi::class)
class PolslHubViewModel(
    private val container: AppContainer,
    private val clockMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    externalScope: CoroutineScope? = null,
    initialSystemIsDark: Boolean = true,
) : AutoCloseable {

    private val scope: CoroutineScope = externalScope ?: CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ownsScope: Boolean = externalScope == null
    private var systemIsDark: Boolean = initialSystemIsDark

    private val restoredScheduleMode: ScheduleViewMode? =
        ScheduleViewMode.entries.firstOrNull { it.name == container.getScheduleViewModeName() }

    private val initialSyncStatus = container.getSyncStatus()
    private val initialThemePreference = container.getThemePreference()

    private val _uiState = MutableStateFlow(
        PolslHubUiState(
            scheduleMode = restoredScheduleMode ?: ScheduleViewMode.DAY,
            scheduleModeUserSelected = restoredScheduleMode != null,
            selectedDate = DateTimeFormatters.today(clockMillis()),
            todayDate = DateTimeFormatters.today(clockMillis()),
            themeMode = initialThemePreference.mode,
            themeAccent = initialThemePreference.accent,
            themePreset = initialThemePreference.mode.resolvePreset(initialSystemIsDark),
            syncIntervalDays = container.getSyncIntervalDays(),
            lastLightSyncAtEpochMs = initialSyncStatus.lastLightSyncAtEpochMs,
            lastFullSyncAtEpochMs = initialSyncStatus.lastFullSyncAtEpochMs,
            lastBackgroundSyncFailed = initialSyncStatus.lastBackgroundSyncFailed,
            notificationPreferences = container.getNotificationPreferences(),
            closeToTray = container.getCloseToTray(),
            overlayBlurEnabled = container.getOverlayBlurEnabled(),
            devOptionsUnlocked = container.getDevOptionsUnlocked(),
            autostartSupported = DesktopAutostart.isSupported,
            autostartAvailable = DesktopAutostart.isAvailable,
            autostartEnabled = DesktopAutostart.isEnabled(),
            crstestsScopeMissing = container.getCrstestsScopeMissing(),
            isDemoMode = container.isDemoMode,
        ),
    )
    val uiState: StateFlow<PolslHubUiState> = _uiState.asStateFlow()

    private var oauthAwaitJob: Job? = null
    private var localOAuthServer: LocalOAuthServerHandle? = null
    private var oauth2LoginJob: Job? = null
    private var localOAuth2Server: LocalOAuth2ServerHandle? = null
    private var courseObserverJob: Job? = null
    private var previewJob: Job? = null
    private var pendingNotificationSelectJob: Job? = null
    private var onboardingDecided = false
    private var demoNotificationIndex = 0

    private val updateController = UpdateController(
        scope = scope,
        httpClient = container.httpClient,
        installer = container.updateInstaller,
        settings = container.updateSettings,
        currentVersion = AppBuildConfig.VERSION,
        openUrl = { container.platformBridge.openBrowser(it) },
        clockMillis = clockMillis,
        onMessage = { text, isError -> showBanner(text, isError) },
    )

    init {
        observeDatabaseState()
        refreshAuthMetadata()
        observeDesktopInAppNotifications()
        observeNotificationHistory()
        scope.launch {
            container.syncStatus.collect { syncStatus ->
                _uiState.update {
                    it.copy(
                        lastLightSyncAtEpochMs = syncStatus.lastLightSyncAtEpochMs,
                        lastFullSyncAtEpochMs = syncStatus.lastFullSyncAtEpochMs,
                        lastBackgroundSyncFailed = syncStatus.lastBackgroundSyncFailed,
                    )
                }
            }
        }
        scope.launch { updateController.state.collect { u -> _uiState.update { it.copy(update = u) } } }
    }

    fun autoCheckForUpdates() {
        if (container.isDemoMode) return
        updateController.autoCheck()
    }
    fun checkForUpdatesNow() {
        if (container.isDemoMode) {
            showBanner("Tryb demo: sprawdzanie aktualizacji jest wyłączone.")
            return
        }
        updateController.checkNow()
    }
    fun setAutoCheckUpdates(enabled: Boolean) = updateController.setAutoCheckEnabled(enabled)
    fun skipUpdateVersion() = updateController.skipVersion()
    fun showUpdateDetails(show: Boolean) = updateController.showDetails(show)
    fun startUpdateDownload() = updateController.startDownload()
    fun installUpdate() = updateController.install()

    private fun observeNotificationHistory() {
        scope.launch {
            container.notificationHistory.entries.collect { entries ->
                val onScreen = _uiState.value.currentDestination == AppDestination.CHANGES
                val freshIds = if (onScreen) entries.filter { !it.seen }.map { it.id }.toSet() else emptySet()
                _uiState.update {
                    it.copy(
                        notificationHistory = entries,
                        unseenNotificationsCount = if (onScreen) 0 else entries.count { e -> !e.seen },
                        highlightedNotificationIds = it.highlightedNotificationIds + freshIds,
                    )
                }
                if (onScreen && freshIds.isNotEmpty()) container.notificationHistory.markAllSeen()
            }
        }
    }

    fun clearNotificationHistory() {
        container.notificationHistory.clear()
        _uiState.update { it.copy(highlightedNotificationIds = emptySet()) }
    }

    private fun observeDatabaseState() {
        val usos = container.usosRepository
        val moodle = container.moodleRepository
        val outlook = container.outlookRepository
        val notesRepo = container.notesRepository

        val lessonsFlow: Flow<List<Lesson>> = usos.observeActivePlan()
            .flatMapLatest { plan ->
                if (plan == null) {
                    flowOf(emptyList())
                } else {
                    usos.observeLessonsInRange(plan.id, 0L, Long.MAX_VALUE)
                }
            }

        val usosStateFlow = combine(
            usos.observeAllPlans(),
            usos.observeActivePlan(),
            lessonsFlow,
            usos.observeAllChanges(),
            usos.observeUnseenChangesCount(),
        ) { plans, activePlan, lessons, changes, unseenCount ->
            UsosSnapshot(plans, activePlan, lessons, changes, unseenCount.toInt())
        }

        val gradesAndMoodleFlow = combine(
            usos.observeAllGrades(),
            usos.observeNewGradesCount(),
            moodle.observeInstances(),
            moodle.observeCourses(),
            moodle.observeAllAssignments(),
        ) { usosGrades, newGradesCount, instances, courses, assignments ->
            MoodleSnapshotA(usosGrades, newGradesCount.toInt(), instances, courses, assignments)
        }

        val mailFlow = combine(
            outlook.observeInboxMessages(),
            outlook.observeUnreadCount(),
        ) { messages, unreadCount ->
            messages to unreadCount.toInt()
        }

        val testsAndNotesFlow = combine(
            usos.observeAllTestNodes(),
            notesRepo.observeActiveNotes(),
        ) { testNodes, notes ->
            testNodes to notes
        }

        scope.launch {
            combine(
                usosStateFlow,
                gradesAndMoodleFlow,
                moodle.observeGrades(),
                mailFlow,
                testsAndNotesFlow,
            ) { usosSnap, moodleA, moodleGrades, mailSnap, testsAndNotes ->
                Quint(usosSnap, moodleA, moodleGrades, mailSnap, testsAndNotes)
            }.collect { (usosSnap, moodleA, moodleGrades, mailSnap, testsAndNotes) ->
                val activeChanges = usosSnap.activePlan?.let { active ->
                    usosSnap.changes.filter { it.planId == active.id }
                } ?: usosSnap.changes

                val (mailMessages, unreadMailCount) = mailSnap
                val (testNodes, notes) = testsAndNotes

                _uiState.update { current ->
                    val refreshedSelectedMail = current.selectedMailMessage?.let { sel ->
                        mailMessages.firstOrNull { it.id == sel.id } ?: sel
                    }
                    val refreshedSelectedNoteId = current.selectedNoteId?.takeIf { selId ->
                        selId == NEW_NOTE_ID || notes.any { it.id == selId }
                    }
                    current.copy(
                        plans = usosSnap.plans,
                        activePlan = usosSnap.activePlan,
                        activePlanLessons = usosSnap.lessons,
                        changes = activeChanges,
                        unseenChangesCount = usosSnap.unseenCount,
                        usosGrades = moodleA.usosGrades,
                        newUsosGradesCount = moodleA.newGradesCount,
                        usosTestNodes = testNodes,
                        notes = notes,
                        selectedNoteId = refreshedSelectedNoteId,
                        moodleInstances = moodleA.instances,
                        moodleCourses = moodleA.courses,
                        moodleAssignments = moodleA.assignments,
                        moodleGrades = moodleGrades,
                        mailMessages = mailMessages,
                        unreadMailCount = unreadMailCount,
                        selectedMailMessage = refreshedSelectedMail,
                        todayDate = DateTimeFormatters.today(clockMillis()),
                    )
                }
            }
        }
    }

    private fun observeDesktopInAppNotifications() {
        val source = container.platformBridge as? InAppNotificationSource ?: return
        scope.launch {
            source.notifications.collect { notif ->
                showBanner("${notif.title}: ${notif.body}", isError = false)
            }
        }
    }

    fun refreshAuthMetadata() {
        scope.launch {
            val loggedIn = container.oauthClient.isLoggedIn()
            val hasCreds = container.oauthClient.hasConsumerCredentials()
            val hasOverride = !container.secretStore.get(UsosOAuthClient.KEY_CONSUMER_KEY).isNullOrBlank()
            val cachedUser = runCatching {
                container.database.settingQueries.selectSetting(KEY_USOS_USER_NAME).executeAsOneOrNull()
            }.getOrNull()

            val outlookLoggedIn = container.outlookRepository.isLoggedIn()
            val outlookEmail = if (outlookLoggedIn) container.outlookRepository.getAccountEmail() else null
            val outlookClientId = container.outlookRepository.getClientId().orEmpty()
            val notesConfig = container.notesRepository.getSyncConfig()

            _uiState.update {
                it.copy(
                    isUsosLoggedIn = loggedIn,
                    hasConsumerCredentials = hasCreds,
                    hasConsumerOverride = hasOverride,
                    usosUserDisplayName = if (loggedIn) cachedUser else null,
                    isOutlookLoggedIn = outlookLoggedIn,
                    outlookEmail = outlookEmail,
                    outlookClientId = outlookClientId,
                    notesSyncConfig = notesConfig,
                )
            }

            decideOnboardingOnce(loggedIn || outlookLoggedIn)

            if (loggedIn && cachedUser.isNullOrBlank()) {
                fetchAndCacheUsosUserName()
            }
        }
    }

    /**
     * Runs once per process: a stored flag wins; otherwise existing installs (already logged in
     * anywhere, or with a Moodle instance) are marked completed so they are never forced through
     * the intro, and fresh installs see it.
     */
    private fun decideOnboardingOnce(anyLogin: Boolean) {
        if (onboardingDecided) return
        onboardingDecided = true
        val stored = container.getOnboardingCompleted()
        val existingInstall = anyLogin || runCatching { container.moodleRepository.getInstances().isNotEmpty() }
            .getOrDefault(false)
        when {
            stored == true -> Unit
            existingInstall -> container.setOnboardingCompleted(true)
            else -> _uiState.update { it.copy(showOnboarding = true) }
        }
    }

    fun completeOnboarding() {
        container.setOnboardingCompleted(true)
        _uiState.update { it.copy(showOnboarding = false) }
    }

    /** Settings -> "Pokaż wprowadzenie". */
    fun reopenOnboarding() {
        _uiState.update { it.copy(showOnboarding = true) }
    }

    private suspend fun fetchAndCacheUsosUserName() {
        if (container.isDemoMode) return
        runCatching {
            val user = container.usosApiClient.getCurrentUser()
            val display = user.fullDisplayName().takeIf { it.isNotBlank() }
            if (display != null) {
                container.database.settingQueries.upsertSetting(KEY_USOS_USER_NAME, display)
                _uiState.update { it.copy(usosUserDisplayName = display) }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Navigation & View Preferences
    // -------------------------------------------------------------------------

    fun openSettingsAt(section: SettingsScrollTarget) {
        val category = when (section) {
            SettingsScrollTarget.PLANS -> SettingsCategory.PLANS
        }
        selectDestination(AppDestination.SETTINGS)
        _uiState.update { it.copy(settingsScrollTarget = section, settingsCategory = category) }
    }

    fun selectSettingsCategory(category: SettingsCategory?) {
        _uiState.update { it.copy(settingsCategory = category) }
    }

    fun consumeSettingsScrollTarget() {
        _uiState.update { it.copy(settingsScrollTarget = null) }
    }

    fun selectDestination(destination: AppDestination) {
        val wasOnChanges = _uiState.value.currentDestination == AppDestination.CHANGES
        if (destination == AppDestination.SETTINGS) {
            if (DesktopAutostart.isSupported) {
                scope.launch(Dispatchers.IO) {
                    val available = DesktopAutostart.isAvailable
                    val enabled = DesktopAutostart.isEnabled()
                    _uiState.update {
                        it.copy(autostartAvailable = available, autostartEnabled = enabled)
                    }
                }
            }
        }
        if (destination == AppDestination.CHANGES && !wasOnChanges) {
            val snapshot = _uiState.value
            _uiState.update {
                it.copy(
                    highlightedNotificationIds = snapshot.notificationHistory.filter { n -> !n.seen }.map { n -> n.id }.toSet(),
                    highlightedChangeIds = snapshot.changes.filter { c -> !c.seen }.map { c -> c.id }.toSet(),
                    unseenNotificationsCount = 0,
                )
            }
            container.notificationHistory.markAllSeen()
            if (snapshot.unseenChangesCount > 0) container.usosRepository.markAllChangesSeen()
        } else if (destination != AppDestination.CHANGES && wasOnChanges) {
            _uiState.update { it.copy(highlightedNotificationIds = emptySet(), highlightedChangeIds = emptySet()) }
        }
        _uiState.update { current ->
            val prevSettings = if (destination == AppDestination.SETTINGS) {
                if (current.currentDestination != AppDestination.SETTINGS) {
                    current.currentDestination
                } else {
                    current.previousDestination
                }
            } else {
                destination
            }
            val prevNotes = if (destination == AppDestination.NOTES) {
                if (current.currentDestination != AppDestination.NOTES &&
                    current.currentDestination != AppDestination.SETTINGS
                ) {
                    current.currentDestination
                } else {
                    current.previousBeforeNotes
                }
            } else if (destination != AppDestination.SETTINGS) {
                destination
            } else {
                current.previousBeforeNotes
            }
            current.copy(
                currentDestination = destination,
                previousDestination = prevSettings,
                previousBeforeNotes = prevNotes,
                settingsCategory = if (destination == AppDestination.SETTINGS) current.settingsCategory else null,
            )
        }
    }

    fun goBackFromSettings() {
        _uiState.update { current ->
            val target = if (current.previousDestination != AppDestination.SETTINGS) {
                current.previousDestination
            } else {
                AppDestination.TIMETABLE
            }
            current.copy(currentDestination = target)
        }
    }

    fun goBackFromNotes() {
        _uiState.update { current ->
            val target = if (current.previousBeforeNotes != AppDestination.NOTES &&
                current.previousBeforeNotes != AppDestination.SETTINGS
            ) {
                current.previousBeforeNotes
            } else {
                AppDestination.TIMETABLE
            }
            current.copy(currentDestination = target)
        }
    }

    /** [persist] = false for programmatic switches (e.g. drilling into a day) that must not become the saved choice. */
    fun selectScheduleMode(mode: ScheduleViewMode, persist: Boolean = true) {
        _uiState.update { it.copy(scheduleMode = mode, scheduleModeUserSelected = true) }
        if (persist) container.setScheduleViewModeName(mode.name)
    }

    fun applyResponsiveDefaultScheduleMode(isWide: Boolean) {
        _uiState.update { current ->
            if (current.scheduleModeUserSelected) {
                current
            } else {
                current.copy(
                    scheduleMode = if (isWide) ScheduleViewMode.WEEK else ScheduleViewMode.DAY,
                )
            }
        }
    }

    fun selectDate(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun shiftDate(days: Int) {
        _uiState.update { it.copy(selectedDate = it.selectedDate.plus(days, DateTimeUnit.DAY)) }
    }

    fun jumpToToday() {
        val today = DateTimeFormatters.today(clockMillis())
        _uiState.update { it.copy(selectedDate = today, todayDate = today, scrollToNowTick = it.scrollToNowTick + 1) }
    }

    fun unlockDevOptions() {
        if (_uiState.value.devOptionsUnlocked) return
        container.setDevOptionsUnlocked(true)
        _uiState.update { it.copy(devOptionsUnlocked = true) }
        showBanner("Opcje deweloperskie włączone")
    }

    fun lockDevOptions() {
        container.setDevOptionsUnlocked(false)
        _uiState.update { it.copy(devOptionsUnlocked = false) }
    }

    fun setOverlayBlurEnabled(enabled: Boolean) {
        container.setOverlayBlurEnabled(enabled)
        _uiState.update { it.copy(overlayBlurEnabled = enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        container.setThemeMode(mode)
        _uiState.update {
            it.copy(
                themeMode = mode,
                themePreset = mode.resolvePreset(systemIsDark),
            )
        }
    }

    fun setThemeAccent(accent: ThemeAccent) {
        container.setThemeAccent(accent)
        _uiState.update { it.copy(themeAccent = accent) }
    }

    fun setSystemDark(isDark: Boolean) {
        if (systemIsDark == isDark) return
        systemIsDark = isDark
        _uiState.update {
            if (it.themeMode == ThemeMode.SYSTEM) {
                it.copy(themePreset = it.themeMode.resolvePreset(isDark))
            } else {
                it
            }
        }
    }

    fun setThemePreset(preset: ThemePreset) {
        val mode = if (preset == ThemePreset.LIGHT) ThemeMode.LIGHT else ThemeMode.DARK
        container.setThemePreset(preset)
        _uiState.update { it.copy(themeMode = mode, themePreset = preset) }
    }

    fun setSyncIntervalDays(days: Int) {
        container.setSyncIntervalDays(days)
        val saved = container.getSyncIntervalDays()
        _uiState.update { it.copy(syncIntervalDays = saved) }
        showBanner("Synchronizacja w tle ustawiona co $saved dni.")
    }

    fun selectDeadlineFilter(filter: DeadlineFilter) {
        _uiState.update { it.copy(deadlineFilter = filter) }
    }

    fun selectDeadlineInstance(instanceId: String?) {
        _uiState.update { it.copy(selectedDeadlineInstanceId = instanceId) }
    }

    fun selectGradesTab(tab: GradesTab) {
        _uiState.update { it.copy(gradesTab = tab) }
    }

    fun updateCourseSearchQuery(query: String) {
        _uiState.update { it.copy(courseSearchQuery = query) }
    }

    fun inspectLesson(lesson: Lesson?) {
        _uiState.update { it.copy(inspectedLesson = lesson) }
    }

    fun inspectAssignment(assignment: MoodleAssignment?) {
        _uiState.update { it.copy(inspectedAssignment = assignment) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun updateNotificationPreferences(transform: (NotificationPreferences) -> NotificationPreferences) {
        val updated = transform(_uiState.value.notificationPreferences)
        _uiState.update { it.copy(notificationPreferences = updated) }
        scope.launch(Dispatchers.Default) { container.setNotificationPreferences(updated) }
    }

    fun setCloseToTray(enabled: Boolean) {
        _uiState.update { it.copy(closeToTray = enabled) }
        scope.launch(Dispatchers.Default) { container.setCloseToTray(enabled) }
    }

    /** Fires a sample notification so the user can check how it looks on this device. */
    fun sendTestNotification() {
        container.platformBridge.showNotification(
            title = "PolslHub: test powiadomienia",
            body = "Tak będą wyglądać przypomnienia o zajęciach i terminach.",
            notificationId = 1999,
        )
    }

    /**
     * Developer demo action: records a fake notification into the local history and emits a real
     * platform notification so tapping behavior and appearance can be tested offline.
     */
    fun simulateDemoNotification() {
        val inDemo = container.isDemoMode
        if (!DemoModeSupport.isAvailable || !(inDemo || _uiState.value.devOptionsUnlocked)) return
        val samples = DemoDataSeeder.simulatedNotifications
        val sample = samples[demoNotificationIndex % samples.size]
        val notificationId = DemoDataSeeder.SIMULATED_NOTIFICATION_ID_BASE + (demoNotificationIndex % samples.size)
        demoNotificationIndex++
        val nowMs = clockMillis()
        val historyTarget = when (sample.channel) {
            NotificationChannelKind.PLAN_CHANGES, NotificationChannelKind.LESSONS -> "timetable"
            NotificationChannelKind.GRADES, NotificationChannelKind.TESTS -> "grades"
            NotificationChannelKind.DEADLINES -> "deadlines"
            NotificationChannelKind.MAIL -> "mail"
        }
        // Outside demo mode only the platform notification is fired; never write fake rows into real history.
        if (inDemo) {
            container.notificationHistory.record(
                channel = sample.channel,
                title = sample.title,
                body = sample.body,
                timestampMs = nowMs,
                target = historyTarget,
            )
        }
        val nb = container.platformBridge as? NotificationBridge
        if (nb != null) {
            nb.showNotification(
                title = sample.title,
                body = sample.body,
                notificationId = notificationId,
                channel = sample.channel,
                targetId = sample.targetId,
            )
        } else {
            container.platformBridge.showNotification(
                title = sample.title,
                body = sample.body,
                notificationId = notificationId,
            )
        }
        showBanner("Wysłano symulowane powiadomienie: ${sample.title}")
    }

    /** Navigates to a notification's destination tab and optionally selects/inspects its item. */
    fun openNotificationTarget(
        destination: AppDestination,
        itemId: String? = null,
        channel: NotificationChannelKind? = null,
        markSeen: Boolean = true,
    ) {
        pendingNotificationSelectJob?.cancel()
        pendingNotificationSelectJob = null
        if (markSeen) {
            markNotificationTargetSeen(destination, channel)
        }
        // Clear any previously open modal inspection sheets so they don't stay stuck over the new target.
        _uiState.update { it.copy(inspectedLesson = null, inspectedAssignment = null) }
        if (destination == AppDestination.TIMETABLE && _uiState.value.previewPlan != null) {
            closePlanPreview()
        }
        selectDestination(destination)
        if (destination == AppDestination.GRADES) {
            resolveGradesTab(itemId, channel)?.let(::selectGradesTab)
        } else if (destination == AppDestination.SETTINGS) {
            resolveSettingsCategory(itemId)?.let(::selectSettingsCategory)
        }
        if (itemId.isNullOrBlank()) return
        if (!trySelectNotificationItem(_uiState.value, destination, itemId)) {
            pendingNotificationSelectJob = scope.launch {
                withTimeoutOrNull(5_000L) {
                    _uiState.first { trySelectNotificationItem(it, destination, itemId) }
                }
            }
        }
    }

    private fun markNotificationTargetSeen(
        destination: AppDestination,
        channel: NotificationChannelKind?,
    ) {
        if (channel != null) {
            container.notificationHistory.markChannelSeen(channel)
        } else {
            val targetKey = when (destination) {
                AppDestination.TIMETABLE -> "timetable"
                AppDestination.GRADES -> "grades"
                AppDestination.DEADLINES -> "deadlines"
                AppDestination.MAIL -> "mail"
                else -> null
            }
            if (targetKey != null) {
                container.notificationHistory.markTargetSeen(targetKey)
            }
        }
        // Mark unconditionally (do not gate on _uiState.value.unseenChangesCount > 0) so cold-start
        // launches also clear unseen plan changes before the DB flow emits its first snapshot.
        if (destination == AppDestination.TIMETABLE &&
            (channel == null || channel == NotificationChannelKind.PLAN_CHANGES)
        ) {
            container.usosRepository.markAllChangesSeen()
        }
    }

    private fun resolveGradesTab(
        itemId: String?,
        channel: NotificationChannelKind?,
    ): GradesTab? = when {
        itemId.equals("tests", ignoreCase = true) ||
            itemId.equals(GradesTab.TESTS.name, ignoreCase = true) -> GradesTab.TESTS
        itemId.equals("moodle", ignoreCase = true) ||
            itemId.equals(GradesTab.MOODLE.name, ignoreCase = true) -> GradesTab.MOODLE
        itemId.equals("usos", ignoreCase = true) ||
            itemId.equals(GradesTab.USOS.name, ignoreCase = true) -> GradesTab.USOS
        channel == NotificationChannelKind.TESTS -> GradesTab.TESTS
        channel == NotificationChannelKind.GRADES -> GradesTab.USOS
        else -> null
    }

    private fun resolveSettingsCategory(itemId: String?): SettingsCategory? = when {
        itemId.equals("accounts", ignoreCase = true) ||
            itemId.equals("konta", ignoreCase = true) ||
            itemId.equals(SettingsCategory.ACCOUNTS.name, ignoreCase = true) -> SettingsCategory.ACCOUNTS
        itemId.equals("plans", ignoreCase = true) ||
            itemId.equals("plany", ignoreCase = true) ||
            itemId.equals(SettingsCategory.PLANS.name, ignoreCase = true) -> SettingsCategory.PLANS
        itemId.equals("notifications", ignoreCase = true) ||
            itemId.equals("powiadomienia", ignoreCase = true) ||
            itemId.equals(SettingsCategory.NOTIFICATIONS.name, ignoreCase = true) -> SettingsCategory.NOTIFICATIONS
        itemId.equals("sync", ignoreCase = true) ||
            itemId.equals("synchronizacja", ignoreCase = true) ||
            itemId.equals(SettingsCategory.SYNC.name, ignoreCase = true) -> SettingsCategory.SYNC
        itemId.equals("appearance", ignoreCase = true) ||
            itemId.equals("wyglad", ignoreCase = true) ||
            itemId.equals("look", ignoreCase = true) ||
            itemId.equals(SettingsCategory.APPEARANCE.name, ignoreCase = true) -> SettingsCategory.APPEARANCE
        itemId.equals("about", ignoreCase = true) ||
            itemId.equals("o_aplikacji", ignoreCase = true) ||
            itemId.equals(SettingsCategory.ABOUT.name, ignoreCase = true) -> SettingsCategory.ABOUT
        else -> null
    }

    private fun trySelectNotificationItem(
        state: PolslHubUiState,
        destination: AppDestination,
        itemId: String,
    ): Boolean = when (destination) {
        AppDestination.DEADLINES -> {
            val match = state.moodleAssignments.firstOrNull { it.id == itemId }
            if (match != null) {
                inspectAssignment(match)
                true
            } else {
                false
            }
        }
        AppDestination.MAIL -> {
            val match = state.mailMessages.firstOrNull { it.id == itemId }
            if (match != null) {
                selectMailMessage(match)
                true
            } else {
                false
            }
        }
        AppDestination.COURSES -> {
            val match = state.moodleCourses.firstOrNull {
                it.id == itemId || "${it.instanceId}:${it.courseId}" == itemId
            }
            if (match != null) {
                selectCourse(match)
                true
            } else {
                false
            }
        }
        AppDestination.TIMETABLE -> {
            if (itemId.startsWith("date:")) {
                val parsed = runCatching { LocalDate.parse(itemId.removePrefix("date:")) }.getOrNull()
                if (parsed != null) {
                    selectDate(parsed)
                    inspectLesson(null)
                }
                true
            } else {
                val match = state.activePlanLessons.firstOrNull { it.id == itemId }
                if (match != null) {
                    selectDate(DateTimeFormatters.toLocalDate(match.startEpochMs))
                    inspectLesson(match)
                    true
                } else {
                    false
                }
            }
        }
        else -> true
    }

    // -------------------------------------------------------------------------
    // Sync & Export
    // -------------------------------------------------------------------------

    fun syncAllNow() {
        if (container.isDemoMode) {
            showBanner("Tryb demo: wszystkie dane są lokalne (brak połączenia z siecią).")
            return
        }
        if (_uiState.value.isSyncing) return
        scope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            try {
                val report = container.syncCoordinator.syncAll(SyncTrigger.MANUAL)
                if (container.oauthClient.isLoggedIn()) {
                    fetchAndCacheUsosUserName()
                }
                if (report.mailResult is SyncResult.AuthRequired) {
                    if (report.mailResult.provider == OutlookRepository.PROVIDER_OUTLOOK_ADMIN_CONSENT) {
                        _uiState.update { it.copy(outlookAdminConsentBlocked = true) }
                    }
                }
                report.crstestsResult?.let { testsRes ->
                    _uiState.update { it.copy(crstestsScopeMissing = testsRes.missingScope) }
                }
                when (val nr = report.notesResult) {
                    is SyncResult.Success -> {
                        _uiState.update {
                            it.copy(lastNotesSyncAtEpochMs = nr.syncedAtEpochMs, lastNotesSyncError = null)
                        }
                    }
                    is SyncResult.Error -> {
                        _uiState.update { it.copy(lastNotesSyncError = nr.message) }
                    }
                    else -> Unit
                }
                when (val sched = report.scheduleResult) {
                    is SyncResult.Success -> {
                        val gradesSync = report.gradesResult?.syncResult
                        when (gradesSync) {
                            is SyncResult.AuthRequired -> {
                                showBanner(
                                    text = gradesSync.reason,
                                    isError = true,
                                    authRequiredProvider = gradesSync.provider,
                                )
                            }
                            is SyncResult.Error -> {
                                showBanner(
                                    text = "Zsynchronizowano plan, ale błąd ocen USOS: ${gradesSync.message}",
                                    isError = true,
                                )
                            }
                            is SyncResult.Partial -> {
                                showBanner(
                                    text = gradesSync.warnings.firstOrNull()
                                        ?: "Zsynchronizowano plan, ale wystąpił problem z częścią ocen USOS.",
                                    isError = true,
                                )
                            }
                            else -> {
                                val extras = buildList {
                                    if (report.newChangesCount > 0) add("${report.newChangesCount} zmian w planie")
                                    if (report.newGradesCount > 0) add("${report.newGradesCount} nowych ocen")
                                    if (report.upcoming24hCount > 0) add("${report.upcoming24hCount} pilnych terminów")
                                    if (report.newUnreadMailCount > 0) add("${report.newUnreadMailCount} nowych wiadomości")
                                }
                                val suffix = if (extras.isNotEmpty()) " (${extras.joinToString(", ")})" else ""
                                showBanner("Zsynchronizowano plan i dane$suffix.")
                            }
                        }
                    }
                    is SyncResult.Partial -> {
                        showBanner(sched.warnings.firstOrNull() ?: "Częściowa synchronizacja zakończona.")
                    }
                    is SyncResult.AuthRequired -> {
                        val moodleOk = report.moodleResult is SyncResult.Success
                        val message = if (moodleOk) {
                            "Odświeżono Moodle. ${sched.reason}"
                        } else {
                            sched.reason
                        }
                        showBanner(
                            text = message,
                            isError = true,
                            authRequiredProvider = sched.provider,
                        )
                    }
                    is SyncResult.Error -> {
                        showBanner(sched.message, isError = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                showBanner(e.message ?: "Błąd podczas synchronizacji.", isError = true)
            } finally {
                _uiState.update {
                    it.copy(isSyncing = false, lastManualSyncAtEpochMs = DateTimeFormatters.nowMs())
                }
            }
        }
    }

    fun exportActivePlanToIcs() {
        val active = _uiState.value.activePlan ?: return
        if (_uiState.value.isExportingIcs) return
        scope.launch {
            _uiState.update { it.copy(isExportingIcs = true) }
            try {
                val exported = container.usosRepository.exportPlanToIcs(active.id)
                if (exported == null) {
                    showBanner("Brak planu do wyeksportowania.", isError = true)
                } else {
                    val (filename, content) = exported
                    val ok = container.platformBridge.exportIcs(filename, content)
                    if (ok) {
                        showBanner("Wyeksportowano kalendarz: $filename")
                    } else {
                        showBanner("Anulowano lub nie udało się zapisać pliku .ics.", isError = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                showBanner(e.message ?: "Błąd eksportu .ics.", isError = true)
            } finally {
                _uiState.update { it.copy(isExportingIcs = false) }
            }
        }
    }

    // -------------------------------------------------------------------------
    // USOS OAuth 1.0a Flow (Android Custom Tabs + Desktop Loopback / PIN)
    // -------------------------------------------------------------------------

    fun startUsosLogin(forcePinMode: Boolean = false) {
        if (container.isDemoMode) {
            showBanner("Tryb demo: logowanie do USOS jest wyłączone.")
            return
        }
        cancelPendingOAuthSession()
        scope.launch {
            if (!container.oauthClient.hasConsumerCredentials()) {
                _uiState.update {
                    it.copy(
                        oauthDialogState = UsosOAuthDialogState.Error(
                            "Brak kluczy aplikacji USOS API. Uzupełnij Consumer Key i Consumer Secret poniżej (z usosapi.polsl.pl/developers/).",
                        ),
                    )
                }
                return@launch
            }

            _uiState.update { it.copy(oauthDialogState = UsosOAuthDialogState.Starting) }
            try {
                val provider = container.oauthCallbackProvider
                val serverHandle = if (!forcePinMode && provider.supportsCallbackUri && provider.defaultCallbackUri == UsosOAuthClient.CALLBACK_OOB) {
                    runCatching { provider.startLocalCallbackServer() }.getOrNull()
                } else {
                    null
                }
                localOAuthServer = serverHandle

                val callbackUri = when {
                    serverHandle != null -> serverHandle.callbackUrl
                    !forcePinMode && provider.supportsCallbackUri -> provider.defaultCallbackUri
                    else -> UsosOAuthClient.CALLBACK_OOB
                }

                val requestTokenResult = container.oauthClient.fetchRequestToken(callbackUri)
                _uiState.update {
                    it.copy(
                        oauthDialogState = UsosOAuthDialogState.AwaitingVerification(
                            requestToken = requestTokenResult.requestToken,
                            requestTokenSecret = requestTokenResult.requestTokenSecret,
                            authorizeUrl = requestTokenResult.authorizeUrl,
                            isLoopbackMode = serverHandle != null,
                            allowManualPin = callbackUri == UsosOAuthClient.CALLBACK_OOB || serverHandle != null,
                        ),
                    )
                }

                container.platformBridge.openBrowser(requestTokenResult.authorizeUrl)

                oauthAwaitJob = scope.launch {
                    val callbackResult = if (serverHandle != null) {
                        serverHandle.awaitCallback(timeoutMs = 300_000L)
                    } else if (callbackUri != UsosOAuthClient.CALLBACK_OOB) {
                        provider.incomingCallbacks.first { it.oauthToken == requestTokenResult.requestToken }
                    } else {
                        null
                    }

                    if (callbackResult != null) {
                        completeUsosOAuthExchange(
                            requestToken = requestTokenResult.requestToken,
                            requestTokenSecret = requestTokenResult.requestTokenSecret,
                            verifier = callbackResult.oauthVerifier,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                cancelPendingOAuthSession()
                _uiState.update {
                    it.copy(
                        oauthDialogState = UsosOAuthDialogState.Error(
                            e.message ?: "Nie udało się rozpocząć logowania USOS.",
                        ),
                    )
                }
            }
        }
    }

    fun submitUsosPin(pin: String) {
        val current = _uiState.value.oauthDialogState as? UsosOAuthDialogState.AwaitingVerification ?: return
        val cleanPin = pin.trim()
        if (cleanPin.isEmpty()) {
            showBanner("Wpisz kod weryfikacyjny (PIN) z przeglądarki.", isError = true)
            return
        }
        scope.launch {
            completeUsosOAuthExchange(
                requestToken = current.requestToken,
                requestTokenSecret = current.requestTokenSecret,
                verifier = cleanPin,
            )
        }
    }

    fun reopenUsosAuthorizeBrowser() {
        val current = _uiState.value.oauthDialogState as? UsosOAuthDialogState.AwaitingVerification ?: return
        container.platformBridge.openBrowser(current.authorizeUrl)
    }

    fun dismissUsosLoginDialog() {
        cancelPendingOAuthSession()
        _uiState.update { it.copy(oauthDialogState = UsosOAuthDialogState.Hidden) }
    }

    private suspend fun completeUsosOAuthExchange(
        requestToken: String,
        requestTokenSecret: String,
        verifier: String,
    ) {
        _uiState.update { it.copy(oauthDialogState = UsosOAuthDialogState.Exchanging) }
        try {
            container.oauthClient.exchangeAccessToken(
                requestToken = requestToken,
                requestTokenSecret = requestTokenSecret,
                verifier = verifier,
            )
            cancelPendingOAuthSession()
            container.setCrstestsScopeMissing(false)
            _uiState.update {
                it.copy(
                    isUsosLoggedIn = true,
                    crstestsScopeMissing = false,
                    oauthDialogState = UsosOAuthDialogState.Hidden,
                )
            }
            fetchAndCacheUsosUserName()
            showBanner("Zalogowano do USOS. Pobieram plan zajęć i oceny...")
            syncAllNow()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            _uiState.update {
                it.copy(
                    oauthDialogState = UsosOAuthDialogState.Error(
                        e.message ?: "Autoryzacja USOS nie powiodła się.",
                    ),
                )
            }
        }
    }

    private fun cancelPendingOAuthSession() {
        oauthAwaitJob?.cancel()
        oauthAwaitJob = null
        runCatching { localOAuthServer?.close() }
        localOAuthServer = null
    }

    fun logoutUsos() {
        scope.launch {
            container.oauthClient.logout(revokeOnServer = false)
            runCatching { container.database.settingQueries.deleteSetting(KEY_USOS_USER_NAME) }
            container.setCrstestsScopeMissing(false)
            container.resetCrstestsBaseline()
            _uiState.update {
                it.copy(
                    isUsosLoggedIn = false,
                    usosUserDisplayName = null,
                    crstestsScopeMissing = false,
                )
            }
            showBanner("Wylogowano z konta USOS.")
        }
    }

    fun saveConsumerCredentials(key: String, secret: String) {
        val cleanKey = key.trim()
        val cleanSecret = secret.trim()
        if (cleanKey.isEmpty() || cleanSecret.isEmpty()) {
            showBanner("Podaj oba klucze: Consumer Key i Consumer Secret.", isError = true)
            return
        }
        scope.launch {
            container.oauthClient.setConsumerCredentialsOverride(cleanKey, cleanSecret)
            refreshAuthMetadata()
            showBanner("Zapisano klucze aplikacji USOS w bezpiecznym magazynie.")
        }
    }

    fun clearConsumerCredentialsOverride() {
        scope.launch {
            container.oauthClient.clearConsumerCredentialsOverride()
            refreshAuthMetadata()
            showBanner("Usunięto własne nadpisanie kluczy USOS.")
        }
    }

    // -------------------------------------------------------------------------
    // Plans, Changes, Grades
    // -------------------------------------------------------------------------

    fun selectActivePlan(planId: String) {
        if (_uiState.value.previewPlan != null) closePlanPreview()
        container.usosRepository.setActivePlan(planId)
        container.rescheduleLessonReminders()
        val selected = _uiState.value.plans.firstOrNull { it.id == planId }
        if (selected != null && selected.lastSyncedAtEpochMs == null) {
            syncAllNow()
        }
    }

    fun deletePlan(planId: String) {
        if (planId == "me") return
        container.usosRepository.deletePlan(planId)
        showBanner("Usunięto dodatkowy plan.")
    }

    fun markAllChangesSeen() {
        container.usosRepository.markAllChangesSeen()
    }

    fun markChangeSeen(changeId: Long) {
        container.usosRepository.markChangeSeen(changeId)
    }

    fun markAllUsosGradesSeen() {
        container.usosRepository.markAllGradesSeen()
    }

    fun refreshGrades() {
        if (container.isDemoMode) {
            showBanner("Tryb demo: oceny są lokalne (brak połączenia z siecią).")
            return
        }
        if (_uiState.value.isSyncing) return
        scope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            try {
                when (_uiState.value.gradesTab) {
                    GradesTab.USOS -> {
                        val res = container.usosRepository.syncGrades()
                        when (val sr = res.syncResult) {
                            is SyncResult.Success -> {
                                val msg = when {
                                    res.totalGradesCount == 0 ->
                                        "Odświeżono oceny USOS (brak wpisów dla obecnego i poprzednich semestrów)."
                                    res.newGradesCount > 0 ->
                                        "Odświeżono oceny USOS (${res.totalGradesCount} łącznie, ${res.newGradesCount} nowych)."
                                    else ->
                                        "Odświeżono oceny USOS (${res.totalGradesCount} łącznie)."
                                }
                                showBanner(msg)
                            }
                            is SyncResult.Partial -> {
                                showBanner(
                                    sr.warnings.firstOrNull()
                                        ?: "Częściowo pobrano oceny USOS (${res.totalGradesCount}).",
                                    isError = true,
                                )
                            }
                            is SyncResult.AuthRequired -> {
                                showBanner(sr.reason, isError = true, authRequiredProvider = sr.provider)
                            }
                            is SyncResult.Error -> {
                                showBanner(sr.message, isError = true)
                            }
                        }
                    }
                    GradesTab.TESTS -> {
                        refreshCrstestsInternal()
                    }
                    GradesTab.MOODLE -> {
                        val instances = container.moodleRepository.getInstances()
                        if (instances.isEmpty()) {
                            showBanner("Dodaj najpierw wydział Moodle, aby pobrać oceny.", isError = true)
                        } else {
                            when (val sr = container.moodleRepository.syncAllInstances(includeCourseContents = false)) {
                                is SyncResult.Success -> showBanner("Odświeżono oceny i kursy Moodle.")
                                is SyncResult.Partial -> showBanner(
                                    sr.warnings.firstOrNull() ?: "Częściowo odświeżono Moodle.",
                                    isError = true,
                                )
                                is SyncResult.AuthRequired -> showBanner(
                                    sr.reason,
                                    isError = true,
                                    authRequiredProvider = sr.provider,
                                )
                                is SyncResult.Error -> showBanner(sr.message, isError = true)
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                showBanner(e.message ?: "Błąd podczas odświeżania ocen.", isError = true)
            } finally {
                _uiState.update { it.copy(isSyncing = false) }
            }
        }
    }

    fun refreshCrstests() {
        if (container.isDemoMode) {
            showBanner("Tryb demo: sprawdziany są lokalne (brak połączenia z siecią).")
            return
        }
        if (_uiState.value.isSyncing) return
        scope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            try {
                refreshCrstestsInternal()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                showBanner(e.message ?: "Błąd podczas odświeżania sprawdzianów.", isError = true)
            } finally {
                _uiState.update { it.copy(isSyncing = false) }
            }
        }
    }

    private suspend fun refreshCrstestsInternal() {
        val res = container.usosRepository.syncCrstests()
        container.setCrstestsScopeMissing(res.missingScope)
        _uiState.update { it.copy(crstestsScopeMissing = res.missingScope) }
        when (val sr = res.syncResult) {
            is SyncResult.Success -> {
                showBanner(
                    if (res.totalNodesCount == 0) {
                        "Odświeżono sprawdziany USOS (brak wpisów)."
                    } else {
                        "Odświeżono sprawdziany USOS (${res.totalNodesCount} elementów)."
                    },
                )
            }
            is SyncResult.Partial -> {
                showBanner(sr.warnings.firstOrNull() ?: "Częściowo pobrano sprawdziany USOS.", isError = true)
            }
            is SyncResult.AuthRequired -> {
                if (res.missingScope) {
                    showBanner("Sprawdziany USOS wymagają odświeżenia zgody (zakres crstests).", isError = true)
                } else {
                    showBanner(sr.reason, isError = true, authRequiredProvider = sr.provider)
                }
            }
            is SyncResult.Error -> {
                showBanner(sr.message, isError = true)
            }
        }
    }

    fun reauthorizeUsosForCrstests() {
        startUsosLogin(forcePinMode = false)
    }

    fun openAddPlanDialog(tab: AddPlanTab = AddPlanTab.LECTURER) {
        _uiState.update {
            it.copy(
                showAddPlanDialog = true,
                addPlanTab = tab,
                initialRoomSearchQuery = null,
                teacherSearchError = null,
                roomSearchError = null,
            )
        }
        if (_uiState.value.buildings.isEmpty()) {
            loadBuildings()
        }
    }

    fun selectAddPlanTab(tab: AddPlanTab) {
        _uiState.update { it.copy(addPlanTab = tab) }
        if (tab == AddPlanTab.ROOM && _uiState.value.buildings.isEmpty()) {
            loadBuildings()
        }
    }

    fun openRoomPlanLookup(roomNumber: String, buildingName: String? = null) {
        val cleanRoom = roomNumber.trim()
        _uiState.update {
            it.copy(
                inspectedLesson = null,
                showAddPlanDialog = true,
                addPlanTab = AddPlanTab.ROOM,
                initialRoomSearchQuery = cleanRoom.ifEmpty { null },
                teacherSearchError = null,
                roomSearchError = null,
            )
        }
        if (_uiState.value.buildings.isEmpty()) {
            loadBuildings(preferredBuildingName = buildingName)
        } else if (!buildingName.isNullOrBlank()) {
            findMatchingBuildingId(_uiState.value.buildings, buildingName)?.let { matchedId ->
                if (_uiState.value.selectedBuildingId != matchedId) {
                    selectBuilding(matchedId)
                }
            }
        }
    }

    fun openLecturerPlanLookup(lecturersRaw: String) {
        val surname = extractFirstLecturerSurname(lecturersRaw)
        _uiState.update {
            it.copy(
                inspectedLesson = null,
                showAddPlanDialog = true,
                addPlanTab = AddPlanTab.LECTURER,
                initialRoomSearchQuery = null,
                teacherQuery = surname,
                teacherResults = emptyList(),
                teacherSearchError = null,
                roomSearchError = null,
            )
        }
        if (surname.length >= 2) {
            searchTeachers()
        }
    }

    fun dismissAddPlanDialog() {
        _uiState.update { it.copy(showAddPlanDialog = false, initialRoomSearchQuery = null) }
    }

    fun updateTeacherQuery(query: String) {
        _uiState.update { it.copy(teacherQuery = query) }
    }

    fun searchTeachers() {
        if (container.isDemoMode) {
            _uiState.update { it.copy(teacherSearchError = "Tryb demo: wyszukiwanie prowadzących jest wyłączone.") }
            return
        }
        val query = _uiState.value.teacherQuery.trim()
        if (query.length < 2) {
            _uiState.update { it.copy(teacherSearchError = "Wpisz co najmniej 2 znaki nazwiska.") }
            return
        }
        scope.launch {
            _uiState.update { it.copy(isSearchingTeachers = true, teacherSearchError = null) }
            container.usosRepository.searchTeachers(query)
                .onSuccess { items ->
                    _uiState.update {
                        it.copy(
                            teacherResults = items,
                            isSearchingTeachers = false,
                            teacherSearchError = if (items.isEmpty()) "Brak wyników dla \"$query\"." else null,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSearchingTeachers = false,
                            teacherSearchError = err.message ?: "Błąd wyszukiwania prowadzących.",
                        )
                    }
                }
        }
    }

    fun loadBuildings(preferredBuildingName: String? = null) {
        if (container.isDemoMode) {
            _uiState.update { it.copy(roomSearchError = "Tryb demo: wyszukiwanie sal jest wyłączone.") }
            return
        }
        scope.launch {
            _uiState.update { it.copy(isLoadingBuildings = true, roomSearchError = null) }
            container.usosRepository.getBuildings()
                .onSuccess { list ->
                    val sorted = list.sortedBy { b -> b.name?.localized() ?: b.id }
                    _uiState.update {
                        it.copy(
                            buildings = sorted,
                            isLoadingBuildings = false,
                        )
                    }
                    if (!preferredBuildingName.isNullOrBlank()) {
                        findMatchingBuildingId(sorted, preferredBuildingName)?.let { matchedId ->
                            selectBuilding(matchedId)
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingBuildings = false,
                            roomSearchError = err.message ?: "Nie udało się pobrać listy budynków.",
                        )
                    }
                }
        }
    }

    private fun findMatchingBuildingId(
        buildings: List<UsosBuildingDto>,
        buildingName: String,
    ): String? {
        val q = buildingName.trim().lowercase()
        if (q.isEmpty()) return null
        return buildings.firstOrNull { b ->
            val localized = b.name?.localized()?.trim()?.lowercase().orEmpty()
            b.id.equals(q, ignoreCase = true) ||
                localized == q ||
                (localized.isNotEmpty() && (localized.contains(q) || q.contains(localized)))
        }?.id
    }

    fun selectBuilding(buildingId: String) {
        if (container.isDemoMode) {
            _uiState.update { it.copy(roomSearchError = "Tryb demo: wyszukiwanie sal jest wyłączone.") }
            return
        }
        _uiState.update { it.copy(selectedBuildingId = buildingId, isLoadingRooms = true, roomSearchError = null) }
        scope.launch {
            container.usosRepository.getBuildingRooms(buildingId)
                .onSuccess { building ->
                    _uiState.update {
                        it.copy(
                            buildingRooms = building.rooms.sortedBy { r -> r.number },
                            isLoadingRooms = false,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingRooms = false,
                            roomSearchError = err.message ?: "Nie udało się pobrać sal budynku.",
                        )
                    }
                }
        }
    }

    /** Shows a lecturer's timetable read-only, without adding it to the saved plans. */
    fun previewLecturerPlan(teacher: UsosTeacherSearchItem) {
        if (container.isDemoMode) {
            showBanner("Tryb demo: podgląd obcych planów wymaga połączenia z USOS.")
            return
        }
        previewJob?.cancel()
        _uiState.update {
            it.copy(
                showAddPlanDialog = false,
                inspectedLesson = null,
                currentDestination = AppDestination.TIMETABLE,
                previewPlan = Plan(
                    id = "preview:lecturer:${teacher.userId}",
                    name = teacher.displayName,
                    kind = PlanKind.LECTURER,
                    source = teacher.userId,
                    isActive = false,
                    lastSyncedAtEpochMs = null,
                ),
                previewLessons = emptyList(),
                isLoadingPreview = true,
            )
        }
        previewJob = scope.launch {
            val result = container.usosRepository.fetchLecturerPreview(teacher.userId, teacher.displayName)
            if (result.error != null) {
                _uiState.update { it.copy(previewPlan = null, previewLessons = emptyList(), isLoadingPreview = false) }
                showBanner(result.error, isError = true)
            } else {
                _uiState.update {
                    it.copy(previewPlan = result.plan, previewLessons = result.lessons, isLoadingPreview = false)
                }
            }
        }
    }

    fun closePlanPreview() {
        previewJob?.cancel()
        previewJob = null
        _uiState.update { it.copy(previewPlan = null, previewLessons = emptyList(), isLoadingPreview = false, inspectedLesson = null) }
    }

    /** Persists the currently previewed lecturer timetable as a saved, active plan. */
    fun savePreviewedPlan() {
        val preview = _uiState.value.previewPlan ?: return
        closePlanPreview()
        val plan = container.usosRepository.addLecturerPlan(
            userId = preview.source,
            displayName = preview.name,
            activate = true,
        )
        syncSinglePlan(plan.id, "Zapisano plan: ${plan.name}")
    }

    fun addLecturerPlan(teacher: UsosTeacherSearchItem) {
        val plan = container.usosRepository.addLecturerPlan(
            userId = teacher.userId,
            displayName = teacher.displayName,
            activate = true,
        )
        _uiState.update { it.copy(showAddPlanDialog = false) }
        syncSinglePlan(plan.id, "Dodano plan: ${plan.name}")
    }

    fun addRoomPlan(room: UsosRoomDto, buildingName: String?) {
        val label = if (!buildingName.isNullOrBlank()) {
            "Sala ${room.number} ($buildingName)"
        } else {
            "Sala ${room.number}"
        }
        val plan = container.usosRepository.addRoomPlan(
            roomId = room.id,
            displayName = label,
            activate = true,
        )
        _uiState.update { it.copy(showAddPlanDialog = false) }
        syncSinglePlan(plan.id, "Dodano plan: ${plan.name}")
    }

    fun addGroupPlan(unitId: String, groupNumberText: String, displayName: String) {
        if (container.isDemoMode) {
            showBanner("Tryb demo: dodawanie planów z USOS jest wyłączone.")
            return
        }
        val groupNo = groupNumberText.trim().toIntOrNull()
        if (unitId.isBlank() || groupNo == null || groupNo <= 0) {
            showBanner("Podaj poprawne ID jednostki (unit_id) oraz numer grupy.", isError = true)
            return
        }
        val plan = container.usosRepository.addGroupPlan(
            unitId = unitId.trim(),
            groupNumber = groupNo,
            displayName = displayName.trim().ifEmpty { "Grupa $groupNo ($unitId)" },
            activate = true,
        )
        _uiState.update { it.copy(showAddPlanDialog = false) }
        syncSinglePlan(plan.id, "Dodano plan: ${plan.name}")
    }

    private fun syncSinglePlan(planId: String, successPrefix: String) {
        if (container.isDemoMode) {
            showBanner("Tryb demo: synchronizacja planu jest wyłączona.")
            return
        }
        scope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            try {
                when (val result = container.usosRepository.syncPlan(planId)) {
                    is SyncResult.Success -> showBanner("$successPrefix — pobrano ${result.itemsUpdated} zajęć.")
                    is SyncResult.Partial -> showBanner(result.warnings.firstOrNull() ?: successPrefix)
                    is SyncResult.AuthRequired -> showBanner(result.reason, isError = true, authRequiredProvider = result.provider)
                    is SyncResult.Error -> showBanner(result.message, isError = true)
                }
            } finally {
                _uiState.update { it.copy(isSyncing = false) }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Moodle
    // -------------------------------------------------------------------------

    fun openMoodleLoginDialog(preselectedSlug: String? = null) {
        _uiState.update {
            it.copy(
                showMoodleLoginDialog = true,
                moodleReauthSlug = preselectedSlug,
                moodleLoginError = null,
            )
        }
    }

    fun dismissMoodleLoginDialog() {
        _uiState.update {
            it.copy(
                showMoodleLoginDialog = false,
                moodleLoginError = null,
                moodleReauthSlug = null,
            )
        }
    }

    fun loginMoodle(
        slugOrUrl: String,
        displayName: String,
        username: String,
        password: String,
    ) {
        if (container.isDemoMode) {
            _uiState.update { it.copy(moodleLoginError = "Tryb demo: logowanie do Moodle jest wyłączone.") }
            return
        }
        if (_uiState.value.isMoodleLoginSubmitting) return
        scope.launch {
            _uiState.update { it.copy(isMoodleLoginSubmitting = true, moodleLoginError = null) }
            val result = container.moodleRepository.loginAndSaveInstance(
                slug = slugOrUrl,
                displayName = displayName,
                baseUrl = slugOrUrl,
                username = username,
                password = password,
            )
            result.onSuccess { instance ->
                _uiState.update {
                    it.copy(
                        isMoodleLoginSubmitting = false,
                        showMoodleLoginDialog = false,
                        moodleReauthSlug = null,
                        moodleLoginError = null,
                    )
                }
                showBanner("Połączono Moodle: ${instance.displayName}. Synchronizuję kursy i terminy...")
                syncMoodleInstance(instance.id)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isMoodleLoginSubmitting = false,
                        moodleLoginError = err.message ?: "Logowanie do Moodle nie powiodło się.",
                    )
                }
            }
        }
    }

    fun syncMoodleInstance(instanceId: String) {
        if (container.isDemoMode) {
            showBanner("Tryb demo: dane Moodle są lokalne (brak połączenia z siecią).")
            return
        }
        scope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            try {
                when (val result = container.moodleRepository.syncInstance(instanceId, includeCourseContents = false)) {
                    is SyncResult.Success -> showBanner("Zsynchronizowano Moodle (${result.itemsUpdated} elementów).")
                    is SyncResult.Partial -> showBanner(result.warnings.firstOrNull() ?: "Zsynchronizowano Moodle z ostrzeżeniami.")
                    is SyncResult.AuthRequired -> showBanner(result.reason, isError = true, authRequiredProvider = result.provider)
                    is SyncResult.Error -> showBanner(result.message, isError = true)
                }
            } finally {
                _uiState.update { it.copy(isSyncing = false) }
            }
        }
    }

    fun logoutMoodleInstance(instanceId: String) {
        scope.launch {
            container.moodleRepository.logoutAndRemoveInstance(instanceId)
            _uiState.update { state ->
                val remainingCourses = state.selectedCourseKey?.let { key ->
                    if (key.startsWith("$instanceId:")) null else key
                }
                state.copy(
                    selectedCourseKey = remainingCourses,
                    modulesByCourseKey = state.modulesByCourseKey.filterKeys { !it.startsWith("$instanceId:") },
                )
            }
            showBanner("Odłączono instancję Moodle.")
        }
    }

    fun selectCourse(course: MoodleCourse?) {
        courseObserverJob?.cancel()
        if (course == null) {
            _uiState.update { it.copy(selectedCourseKey = null) }
            return
        }

        val key = courseKey(course.instanceId, course.courseId)
        _uiState.update { it.copy(selectedCourseKey = key) }
        startCourseObserver(course)
    }

    /**
     * "Otwórz kursy Moodle" from the lesson sheet: closes the sheet, switches to COURSES and preselects
     * the matching course in ONE state update, so the destination crossfade lands directly on the course
     * detail (one match), on the list filtered to the matches (several), or on the plain list (none).
     */
    fun openCoursesForInspectedLesson() {
        openCoursesForLessonInternal(_uiState.value.inspectedLesson)
    }

    /** Single-call variant for the long-press menu: no dependence on a prior inspectLesson() state update. */
    fun openCoursesForLesson(lesson: Lesson) {
        openCoursesForLessonInternal(lesson)
    }

    private fun openCoursesForLessonInternal(lesson: Lesson?) {
        val snapshot = _uiState.value
        val name = lesson?.courseName?.trim()?.lowercase().orEmpty()
        val matches = if (name.isEmpty()) {
            emptyList()
        } else {
            snapshot.moodleCourses.filter {
                it.fullName.lowercase().contains(name) || it.shortName.lowercase().contains(name)
            }
        }
        val single = matches.singleOrNull()
        courseObserverJob?.cancel()
        val key = single?.let { courseKey(it.instanceId, it.courseId) }
        val cached = single?.let { container.moodleRepository.getCourseModules(it.instanceId, it.courseId) }
        _uiState.update { current ->
            current.copy(
                inspectedLesson = null,
                currentDestination = AppDestination.COURSES,
                previousDestination = AppDestination.COURSES,
                previousBeforeNotes = AppDestination.COURSES,
                selectedCourseKey = key,
                courseSearchQuery = if (matches.size > 1) lesson?.courseName?.trim().orEmpty() else "",
                modulesByCourseKey = if (key != null && !cached.isNullOrEmpty()) {
                    current.modulesByCourseKey + (key to cached)
                } else {
                    current.modulesByCourseKey
                },
            )
        }
        if (single != null) startCourseObserver(single)
    }

    private fun startCourseObserver(course: MoodleCourse) {
        val key = courseKey(course.instanceId, course.courseId)
        courseObserverJob = scope.launch {
            container.moodleRepository.observeCourseModules(course.instanceId, course.courseId)
                .collectLatest { modules ->
                    _uiState.update { state ->
                        state.copy(modulesByCourseKey = state.modulesByCourseKey + (key to modules))
                    }
                }
        }

        val cached = container.moodleRepository.getCourseModules(course.instanceId, course.courseId)
        val cacheCurrent = container.moodleRepository.isCourseHtmlCacheCurrent(course.instanceId, course.courseId)
        if (cached.isEmpty() || !cacheCurrent) {
            refreshCourseContentsInternal(
                instanceId = course.instanceId,
                courseId = course.courseId,
                silentOnError = cached.isNotEmpty(),
            )
        }
    }

    fun refreshCourseContents(instanceId: String, courseId: Long) {
        refreshCourseContentsInternal(instanceId = instanceId, courseId = courseId, silentOnError = false)
    }

    private fun refreshCourseContentsInternal(
        instanceId: String,
        courseId: Long,
        silentOnError: Boolean,
    ) {
        if (container.isDemoMode) {
            if (!silentOnError) showBanner("Tryb demo: materiały kursu są lokalne.")
            return
        }
        val key = courseKey(instanceId, courseId)
        if (key in _uiState.value.loadingCourseKeys) return
        scope.launch {
            _uiState.update { it.copy(loadingCourseKeys = it.loadingCourseKeys + key) }
            try {
                when (val result = container.moodleRepository.syncCourseContents(instanceId, courseId)) {
                    is SyncResult.Success -> Unit
                    is SyncResult.Partial -> if (!silentOnError) {
                        showBanner(result.warnings.firstOrNull() ?: "Częściowo pobrano materiały.")
                    }
                    is SyncResult.AuthRequired -> if (!silentOnError) {
                        showBanner(result.reason, isError = true, authRequiredProvider = result.provider)
                    }
                    is SyncResult.Error -> if (!silentOnError) {
                        showBanner(result.message, isError = true)
                    }
                }
            } finally {
                _uiState.update { it.copy(loadingCourseKeys = it.loadingCourseKeys - key) }
            }
        }
    }

    /** Small in-memory cache of recently fetched module files so Save after Open (or vice versa) needs no second download. */
    private val recentModuleFiles = LinkedHashMap<String, ByteArray>()

    private suspend fun fetchModuleBytes(module: MoodleModule, fileUrl: String): Result<ByteArray> {
        val key = "${module.instanceId}|${module.id}|$fileUrl"
        synchronized(recentModuleFiles) { recentModuleFiles[key] }?.let { return Result.success(it) }
        return container.moodleRepository.downloadCourseFile(module.instanceId, fileUrl).onSuccess { bytes ->
            if (bytes.size <= 25 * 1024 * 1024) {
                synchronized(recentModuleFiles) {
                    recentModuleFiles[key] = bytes
                    while (recentModuleFiles.size > 3) recentModuleFiles.remove(recentModuleFiles.keys.first())
                }
            }
        }
    }

    /** Download button: really saves the file into Downloads and offers "Pokaż w folderze" / "Otwórz". */
    fun saveModuleFileToDownloads(module: MoodleModule) {
        val fileUrl = module.fileUrl ?: return
        if (module.id in _uiState.value.downloadingModuleIds) return
        scope.launch {
            _uiState.update { it.copy(downloadingModuleIds = it.downloadingModuleIds + module.id) }
            try {
                fetchModuleBytes(module, fileUrl)
                    .onSuccess { bytes ->
                        val filename = module.fileName?.takeIf { it.isNotBlank() } ?: "${module.moduleName}.bin"
                        val saver = container.fileSaver
                        val saved = saver.saveToDownloads(filename, bytes, module.mimeType)
                        if (saved != null) {
                            showBanner(
                                "Zapisano w Pobranych: ${saved.displayName}",
                                actions = listOf(
                                    BannerAction("Pokaż w folderze") {
                                        dismissBanner()
                                        saver.revealDownload(saved)
                                    },
                                    BannerAction("Otwórz") {
                                        dismissBanner()
                                        saver.openDownload(saved)
                                    },
                                ),
                            )
                        } else if (saver.saveAndOpenFile(filename, bytes, module.mimeType)) {
                            showBanner("Zapisano plik: $filename")
                        } else {
                            showBanner("Nie udało się zapisać pliku $filename.", isError = true)
                        }
                    }
                    .onFailure { err ->
                        showBanner(err.message ?: "Nie udało się pobrać pliku.", isError = true)
                    }
            } finally {
                _uiState.update { it.copy(downloadingModuleIds = it.downloadingModuleIds - module.id) }
            }
        }
    }

    fun downloadAndOpenModuleFile(module: MoodleModule) {
        val fileUrl = module.fileUrl ?: return
        if (module.id in _uiState.value.downloadingModuleIds) return
        scope.launch {
            _uiState.update { it.copy(downloadingModuleIds = it.downloadingModuleIds + module.id) }
            try {
                val downloadResult = fetchModuleBytes(module, fileUrl)
                downloadResult.onSuccess { bytes ->
                    val filename = module.fileName ?: "${module.moduleName}.bin"
                    if (looksLikePdf(filename, module.mimeType, bytes)) {
                        openPdfViewer(filename, bytes, module.mimeType)
                        return@onSuccess
                    }
                    val opened = container.fileSaver.saveAndOpenFile(
                        filename = filename,
                        bytes = bytes,
                        mimeType = module.mimeType,
                    )
                    if (opened) {
                        showBanner("Pobrano plik: $filename")
                    } else {
                        showBanner("Anulowano lub nie udało się zapisać pliku $filename.", isError = true)
                    }
                }.onFailure { err ->
                    showBanner(err.message ?: "Nie udało się pobrać pliku.", isError = true)
                }
            } finally {
                _uiState.update { it.copy(downloadingModuleIds = it.downloadingModuleIds - module.id) }
            }
        }
    }

    /**
     * Opens a link from Moodle content. Moodle file links (`pluginfile.php`) need a session the
     * system browser doesn't have, so they are fetched through the authenticated web-service
     * endpoint and opened locally; everything else goes to the browser.
     */
    fun openMoodleUrl(url: String) {
        val instance = findMoodleInstanceForUrl(url)
        val wsFileUrl = instance?.let { toWebServiceFileUrl(url, it.baseUrl) }
        if (instance == null || wsFileUrl == null) {
            if (container.isDemoMode) {
                showBanner("Tryb demo: link zewnętrzny nie został otwarty.")
            } else {
                container.platformBridge.openBrowser(url)
            }
            return
        }
        val fileName = url.substringBefore('?').substringBefore('#')
            .substringAfterLast('/')
            .let { runCatching { it.decodeURLPart() }.getOrDefault(it) }
            .ifBlank { "plik-moodle" }
        val downloadKey = "url:$wsFileUrl"
        if (downloadKey in _uiState.value.downloadingModuleIds) return
        scope.launch {
            _uiState.update { it.copy(downloadingModuleIds = it.downloadingModuleIds + downloadKey) }
            showBanner("Pobieram plik: $fileName…")
            try {
                container.moodleRepository.downloadCourseFile(instance.id, wsFileUrl)
                    .onSuccess { bytes ->
                        if (looksLikePdf(fileName, null, bytes)) {
                            openPdfViewer(fileName, bytes, "application/pdf")
                            return@onSuccess
                        }
                        val opened = container.fileSaver.saveAndOpenFile(
                            filename = fileName,
                            bytes = bytes,
                            mimeType = null,
                        )
                        if (opened) {
                            showBanner("Pobrano plik: $fileName")
                        } else {
                            showBanner("Anulowano lub nie udało się zapisać pliku $fileName.", isError = true)
                        }
                    }
                    .onFailure { err ->
                        showBanner(err.message ?: "Nie udało się pobrać pliku z Moodle.", isError = true)
                    }
            } finally {
                _uiState.update { it.copy(downloadingModuleIds = it.downloadingModuleIds - downloadKey) }
            }
        }
    }

    private fun openPdfViewer(fileName: String, bytes: ByteArray, mimeType: String?) {
        _uiState.update {
            val banner = it.banner?.takeUnless { b -> b.text.startsWith("Pobieram plik") }
            it.copy(pdfViewer = PdfViewerFile(fileName, bytes, mimeType), banner = banner)
        }
    }

    fun closePdfViewer() {
        _uiState.update { it.copy(pdfViewer = null) }
    }

    /** Saves the file currently shown in the PDF viewer to disk and opens it in the system app. */
    fun saveViewedPdf() {
        val file = _uiState.value.pdfViewer ?: return
        scope.launch {
            val saved = container.fileSaver.saveAndOpenFile(
                filename = file.fileName,
                bytes = file.bytes,
                mimeType = file.mimeType ?: "application/pdf",
            )
            if (saved) showBanner("Zapisano plik: ${file.fileName}")
        }
    }

    private fun findMoodleInstanceForUrl(url: String): MoodleInstance? =
        _uiState.value.moodleInstances
            .filter { url.startsWith(it.baseUrl.trimEnd('/') + "/", ignoreCase = true) }
            .maxByOrNull { it.baseUrl.length }

    /** Maps `<base>/pluginfile.php/...` or `<base>/webservice/pluginfile.php/...` to the token-accepting form. */
    private fun toWebServiceFileUrl(url: String, baseUrl: String): String? {
        val base = baseUrl.trimEnd('/')
        val rest = url.substring(base.length)
        return when {
            rest.startsWith("/webservice/pluginfile.php/", ignoreCase = true) -> url
            rest.startsWith("/pluginfile.php/", ignoreCase = true) -> "$base/webservice$rest"
            else -> null
        }
    }

    // -------------------------------------------------------------------------
    // Outlook Mail (@student.polsl.pl)
    // -------------------------------------------------------------------------

    fun updateMailSearchQuery(query: String) {
        _uiState.update { it.copy(mailSearchQuery = query) }
    }

    fun setMailUnreadOnlyFilter(unreadOnly: Boolean) {
        _uiState.update { it.copy(mailUnreadOnlyFilter = unreadOnly) }
    }

    fun startOutlookLogin(clientIdInput: String) {
        if (container.isDemoMode) {
            showBanner("Tryb demo: logowanie do Outlooka jest wyłączone.")
            return
        }
        val cleanClientId = clientIdInput.trim()
        if (cleanClientId.isEmpty()) {
            showBanner("Podaj identyfikator Client ID aplikacji Microsoft Entra.", isError = true)
            return
        }
        cancelPendingOAuth2Session()
        oauth2LoginJob = scope.launch {
            _uiState.update {
                it.copy(
                    outlookClientId = cleanClientId,
                    outlookAuthInProgress = true,
                    outlookAdminConsentBlocked = false,
                )
            }
            try {
                container.outlookRepository.setClientId(cleanClientId)
                val verifier = PkceHelper.generateVerifier()
                val challenge = PkceHelper.computeChallenge(verifier)
                val stateToken = PkceHelper.generateState()

                val provider = container.oauthCallbackProvider
                val serverHandle = runCatching { provider.startLocalOAuth2Server() }.getOrNull()
                localOAuth2Server = serverHandle
                val redirectUri = serverHandle?.callbackUrl ?: provider.defaultOAuth2RedirectUri

                val authorizeUrl = container.outlookRepository.buildAuthorizeUrl(
                    clientId = cleanClientId,
                    redirectUri = redirectUri,
                    codeChallenge = challenge,
                    state = stateToken,
                )
                container.platformBridge.openBrowser(authorizeUrl)

                val callbackResult = if (serverHandle != null) {
                    serverHandle.awaitCallback(timeoutMs = 180_000L)
                } else {
                    withTimeoutOrNull(180_000L) {
                        provider.incomingOAuth2Callbacks.first { it.state == stateToken }
                    }
                }

                if (callbackResult == null) {
                    showBanner("Przekroczono czas oczekiwania na logowanie Outlook.", isError = true)
                    return@launch
                }

                val code = container.outlookRepository.extractAuthorizationCode(
                    result = callbackResult,
                    expectedState = stateToken,
                )
                val syncResult = container.outlookRepository.completeOAuthLogin(
                    clientId = cleanClientId,
                    code = code,
                    redirectUri = redirectUri,
                    codeVerifier = verifier,
                )

                val loggedIn = container.outlookRepository.isLoggedIn()
                val email = if (loggedIn) container.outlookRepository.getAccountEmail() else null

                when (syncResult) {
                    is SyncResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isOutlookLoggedIn = loggedIn,
                                outlookEmail = email,
                                outlookAdminConsentBlocked = false,
                            )
                        }
                        showBanner("Połączono pocztę ${email ?: "@student.polsl.pl"} (${syncResult.itemsUpdated} wiadomości).")
                    }
                    is SyncResult.Partial -> {
                        _uiState.update {
                            it.copy(
                                isOutlookLoggedIn = loggedIn,
                                outlookEmail = email,
                            )
                        }
                        showBanner(syncResult.warnings.firstOrNull() ?: "Połączono pocztę z ostrzeżeniami.")
                    }
                    is SyncResult.AuthRequired -> {
                        val isAdminBlocked = syncResult.provider == OutlookRepository.PROVIDER_OUTLOOK_ADMIN_CONSENT
                        _uiState.update {
                            it.copy(
                                isOutlookLoggedIn = loggedIn && !isAdminBlocked,
                                outlookEmail = email,
                                outlookAdminConsentBlocked = isAdminBlocked,
                            )
                        }
                        showBanner(syncResult.reason, isError = true)
                    }
                    is SyncResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isOutlookLoggedIn = loggedIn,
                                outlookEmail = email,
                            )
                        }
                        showBanner(syncResult.message, isError = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutlookAdminConsentRequiredException) {
                _uiState.update {
                    it.copy(
                        outlookAdminConsentBlocked = true,
                        isOutlookLoggedIn = false,
                    )
                }
                showBanner(e.message ?: "Administrator uczelni wymaga zatwierdzenia dostępu aplikacji.", isError = true)
            } catch (e: Throwable) {
                showBanner(e.message ?: "Logowanie przez Outlook nie powiodło się.", isError = true)
            } finally {
                cancelPendingOAuth2Session(cancelJob = false)
                _uiState.update { it.copy(outlookAuthInProgress = false) }
            }
        }
    }

    fun refreshMail() {
        if (container.isDemoMode) {
            showBanner("Tryb demo: skrzynka pocztowa jest lokalna.")
            return
        }
        if (_uiState.value.isRefreshingMail) return
        scope.launch {
            _uiState.update { it.copy(isRefreshingMail = true) }
            try {
                when (val result = container.outlookRepository.syncInbox()) {
                    is SyncResult.Success -> {
                        _uiState.update { it.copy(outlookAdminConsentBlocked = false) }
                        showBanner("Odświeżono pocztę (${result.itemsUpdated} wiadomości).")
                    }
                    is SyncResult.Partial -> {
                        showBanner(result.warnings.firstOrNull() ?: "Częściowo odświeżono pocztę.")
                    }
                    is SyncResult.AuthRequired -> {
                        val isAdminBlocked = result.provider == OutlookRepository.PROVIDER_OUTLOOK_ADMIN_CONSENT
                        _uiState.update {
                            it.copy(
                                outlookAdminConsentBlocked = isAdminBlocked,
                                isOutlookLoggedIn = if (isAdminBlocked) false else container.outlookRepository.isLoggedIn(),
                            )
                        }
                        showBanner(result.reason, isError = true)
                    }
                    is SyncResult.Error -> {
                        showBanner(result.message, isError = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                showBanner(e.message ?: "Błąd odświeżania poczty.", isError = true)
            } finally {
                _uiState.update { it.copy(isRefreshingMail = false) }
            }
        }
    }

    fun selectMailMessage(message: MailMessage?) {
        if (message == null) {
            _uiState.update { it.copy(selectedMailMessage = null, isLoadingMailBody = false) }
            return
        }
        _uiState.update {
            it.copy(
                selectedMailMessage = message,
                isLoadingMailBody = message.bodyText == null && !container.isDemoMode,
            )
        }
        if (message.bodyText != null || container.isDemoMode) return

        scope.launch {
            container.outlookRepository.fetchMessageBody(message.id)
                .onSuccess { updated ->
                    _uiState.update { current ->
                        if (current.selectedMailMessage?.id == updated.id) {
                            current.copy(selectedMailMessage = updated, isLoadingMailBody = false)
                        } else {
                            current
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update { current ->
                        if (current.selectedMailMessage?.id == message.id) {
                            current.copy(isLoadingMailBody = false)
                        } else {
                            current
                        }
                    }
                    showBanner(err.message ?: "Nie udało się pobrać treści wiadomości.", isError = true)
                }
        }
    }

    fun logoutOutlook() {
        cancelPendingOAuth2Session()
        scope.launch {
            container.outlookRepository.logout(clearClientId = false)
            if (!container.isDemoMode) {
                OutlookWebViewSession.clear()
            }
            _uiState.update {
                it.copy(
                    isOutlookLoggedIn = false,
                    outlookEmail = null,
                    outlookAuthInProgress = false,
                    outlookAdminConsentBlocked = false,
                    selectedMailMessage = null,
                    isLoadingMailBody = false,
                    mailUnreadOnlyFilter = false,
                    mailSearchQuery = "",
                )
            }
            showBanner("Wylogowano z poczty Outlook.")
        }
    }

    fun openOutlookWeb() {
        if (container.isDemoMode) {
            showBanner("Tryb demo: Outlook Web jest wyłączony.")
            return
        }
        container.platformBridge.openBrowser(OUTLOOK_WEB_URL)
    }

    fun openMailInBrowser(webLink: String?) {
        if (container.isDemoMode) {
            showBanner("Tryb demo: link zewnętrzny nie został otwarty.")
            return
        }
        val url = webLink?.trim()?.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        } ?: OUTLOOK_WEB_URL
        container.platformBridge.openBrowser(url)
    }

    private fun cancelPendingOAuth2Session(cancelJob: Boolean = true) {
        if (cancelJob) {
            oauth2LoginJob?.cancel()
            oauth2LoginJob = null
        }
        runCatching { localOAuth2Server?.close() }
        localOAuth2Server = null
    }

    private fun showBanner(
        text: String,
        isError: Boolean = false,
        authRequiredProvider: String? = null,
        actions: List<BannerAction> = emptyList(),
    ) {
        _uiState.update {
            it.copy(
                banner = UiBannerMessage(
                    id = clockMillis(),
                    text = text,
                    isError = isError,
                    authRequiredProvider = authRequiredProvider,
                    actions = actions,
                ),
            )
        }
    }

    // -------------------------------------------------------------------------
    // Notes, Self-Hosted Sync, Autostart & Command Palette
    // -------------------------------------------------------------------------

    /** Closes the lesson details and opens the given note in the Notes tab. */
    fun openNoteFromLesson(noteId: String) {
        inspectLesson(null)
        selectDestination(AppDestination.NOTES)
        selectNote(noteId)
    }

    fun selectNote(id: String?) {
        _uiState.update { it.copy(selectedNoteId = id) }
    }

    fun saveNote(
        id: String? = null,
        title: String,
        body: String,
        lessonId: String? = null,
        courseId: String? = null,
        courseName: String? = null,
        pinned: Boolean = false,
    ) {
        val cleanTitle = title.trim()
        val cleanBody = body.trimEnd()
        if (cleanTitle.isEmpty() && cleanBody.isBlank()) {
            showBanner("Wpisz tytuł lub treść notatki.", isError = true)
            return
        }
        val finalTitle = cleanTitle.ifEmpty {
            cleanBody.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(60) ?: "Notatka"
        }
        container.notesRepository.saveNote(
            id = id,
            title = finalTitle,
            body = cleanBody,
            lessonId = lessonId,
            courseId = courseId,
            courseName = courseName,
            pinned = pinned,
        )
        showBanner("Zapisano notatkę.")
    }

    fun toggleNotePin(id: String) {
        container.notesRepository.togglePin(id)
    }

    fun deleteNote(id: String) {
        container.notesRepository.deleteNote(id)
        _uiState.update { current ->
            if (current.selectedNoteId == id) current.copy(selectedNoteId = null) else current
        }
        showBanner("Usunięto notatkę.")
    }

    fun saveNotesSyncConfig(
        mode: NotesSyncMode,
        url: String,
        tokenInput: String? = null,
    ) {
        scope.launch {
            try {
                container.notesRepository.saveSyncConfig(
                    mode = mode,
                    url = url,
                    token = tokenInput,
                )
                val updatedConfig = container.notesRepository.getSyncConfig()
                _uiState.update {
                    it.copy(
                        notesSyncConfig = updatedConfig,
                        lastNotesSyncError = null,
                    )
                }
                if (mode == NotesSyncMode.DISABLED) {
                    showBanner("Zapisano lokalny tryb notatek.")
                } else {
                    syncNotesNow()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val msg = e.message ?: "Nie udało się zapisać konfiguracji synchronizacji notatek."
                _uiState.update { it.copy(lastNotesSyncError = msg) }
                showBanner(msg, isError = true)
            }
        }
    }

    fun clearNotesSyncToken() {
        scope.launch {
            container.notesRepository.clearSyncToken()
            val updatedConfig = container.notesRepository.getSyncConfig()
            _uiState.update { it.copy(notesSyncConfig = updatedConfig) }
            showBanner("Usunięto token synchronizacji notatek.")
        }
    }

    fun syncNotesNow() {
        if (container.isDemoMode) {
            showBanner("Tryb demo: notatki są zapisywane tylko lokalnie.")
            return
        }
        if (_uiState.value.isNotesSyncing) return
        scope.launch {
            _uiState.update { it.copy(isNotesSyncing = true, lastNotesSyncError = null) }
            try {
                when (val result = container.notesRepository.syncWithServer()) {
                    is SyncResult.Success -> {
                        _uiState.update {
                            it.copy(
                                lastNotesSyncAtEpochMs = result.syncedAtEpochMs,
                                lastNotesSyncError = null,
                            )
                        }
                        showBanner(
                            result.message ?: "Zsynchronizowano notatki (${result.itemsUpdated}).",
                        )
                    }
                    is SyncResult.Partial -> {
                        val msg = result.warnings.firstOrNull() ?: "Częściowo zsynchronizowano notatki."
                        _uiState.update { it.copy(lastNotesSyncError = msg) }
                        showBanner(msg, isError = true)
                    }
                    is SyncResult.AuthRequired -> {
                        _uiState.update { it.copy(lastNotesSyncError = result.reason) }
                        showBanner(result.reason, isError = true)
                    }
                    is SyncResult.Error -> {
                        _uiState.update { it.copy(lastNotesSyncError = result.message) }
                        showBanner(result.message, isError = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val msg = e.message ?: "Błąd synchronizacji notatek."
                _uiState.update { it.copy(lastNotesSyncError = msg) }
                showBanner(msg, isError = true)
            } finally {
                _uiState.update { it.copy(isNotesSyncing = false) }
            }
        }
    }

    fun setAutostartEnabled(enabled: Boolean) {
        if (container.isDemoMode) {
            showBanner("Tryb demo: zmiana autostartu jest wyłączona.")
            return
        }
        if (!DesktopAutostart.isAvailable) {
            _uiState.update {
                it.copy(
                    autostartAvailable = false,
                    autostartEnabled = DesktopAutostart.isEnabled(),
                )
            }
            showBanner(
                "Autostart jest dostępny tylko w zainstalowanej aplikacji (uruchomiono z Gradle).",
                isError = true,
            )
            return
        }
        val ok = DesktopAutostart.setEnabled(enabled)
        val actual = DesktopAutostart.isEnabled()
        _uiState.update { it.copy(autostartEnabled = actual) }
        if (ok) {
            showBanner(
                if (enabled) {
                    "Włączono uruchamianie z systemem (w zasobniku)."
                } else {
                    "Wyłączono uruchamianie z systemem."
                },
            )
        } else {
            showBanner(
                "Nie udało się zapisać ustawienia autostartu w rejestrze.",
                isError = true,
            )
        }
    }

    fun openCommandPalette() {
        _uiState.update { it.copy(showCommandPalette = true) }
    }

    fun closeCommandPalette() {
        _uiState.update { it.copy(showCommandPalette = false) }
    }

    override fun close() {
        cancelPendingOAuthSession()
        cancelPendingOAuth2Session()
        courseObserverJob?.cancel()
        if (ownsScope) {
            scope.cancel()
        }
    }

    companion object {
        const val KEY_USOS_USER_NAME = "usos_user_name"
        const val NEW_NOTE_ID = "__new__"

        fun courseKey(instanceId: String, courseId: Long): String = "$instanceId:$courseId"

        internal fun extractFirstLecturerSurname(lecturersRaw: String): String {
            val firstLecturer = lecturersRaw
                .substringBefore(',')
                .substringBefore(';')
                .substringBefore('\n')
                .trim()
            if (firstLecturer.isEmpty()) return ""
            return lecturerNameTokens(firstLecturer).lastOrNull() ?: firstLecturer
        }

        /**
         * Splits a raw USOS lecturers string into individual lecturers. Segments that hold
         * only titles (e.g. ", prof. PŚ") are glued back onto the preceding lecturer.
         */
        internal fun splitLecturers(lecturersRaw: String): List<String> {
            val result = mutableListOf<String>()
            lecturersRaw.split(',', ';', '\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { segment ->
                    if (lecturerNameTokens(segment).isEmpty() && result.isNotEmpty()) {
                        result[result.lastIndex] = result.last() + ", " + segment
                    } else {
                        result += segment
                    }
                }
            return result
        }

        /** "Prof. dr hab. Marek Sikora" -> "Marek Sikora". */
        internal fun lecturerPlainName(lecturer: String): String =
            lecturerNameTokens(lecturer).joinToString(" ").ifEmpty { lecturer.trim() }

        private val LECTURER_TITLE_TOKENS =
            setOf("prof", "dr", "hab", "inż", "inz", "mgr", "lic", "lek", "wet", "arch", "pś", "ps")

        private fun lecturerNameTokens(lecturer: String): List<String> =
            lecturer
                .split(Regex("\\s+"))
                .filter { token ->
                    val cleaned = token.trim('.', ',', ';', ':')
                    cleaned.isNotEmpty() && !token.contains('.') && cleaned.lowercase() !in LECTURER_TITLE_TOKENS
                }
                .map { it.trim('.', ',', ';', ':') }
    }
}

private data class Quint<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
)

private data class UsosSnapshot(
    val plans: List<Plan>,
    val activePlan: Plan?,
    val lessons: List<Lesson>,
    val changes: List<PlanChange>,
    val unseenCount: Int,
)

private data class MoodleSnapshotA(
    val usosGrades: List<UsosGrade>,
    val newGradesCount: Int,
    val instances: List<MoodleInstance>,
    val courses: List<MoodleCourse>,
    val assignments: List<MoodleAssignment>,
)
