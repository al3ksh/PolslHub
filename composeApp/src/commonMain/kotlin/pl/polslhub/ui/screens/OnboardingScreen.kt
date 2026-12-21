package pl.polslhub.ui.screens

import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CircleNotifications
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemeMode
import pl.polslhub.demo.DemoModeSupport
import pl.polslhub.platform.NotificationPreferences
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.platform.supportsEmbeddedOutlookWebView
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassCard
import pl.polslhub.ui.components.ProminentCard
import pl.polslhub.ui.components.lightRow
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslShapes
import pl.polslhub.ui.theme.presetBackgroundColor

private enum class OnboardingStep { WELCOME, THEME, USOS, MOODLE, MAIL, NOTIFICATIONS, DONE }

/**
 * First-run introduction ("strefa setupu"). Full-screen; render it above the normal content but
 * BELOW the USOS / Moodle login dialogs so they open on top of it.
 */
@OptIn(ExperimentalAnimationApi::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    state: PolslHubUiState,
    isWide: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectThemeAccent: (ThemeAccent) -> Unit,
    onStartUsosLogin: () -> Unit,
    onOpenMoodleLogin: () -> Unit,
    onOpenOutlookWeb: () -> Unit,
    onUpdateNotificationPrefs: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onSetCloseToTray: (Boolean) -> Unit,
    onSetAutostart: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onFinish: () -> Unit,
    onEnterDemoMode: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPolslColors.current
    val steps = OnboardingStep.entries
    var stepIndex by rememberSaveable { mutableStateOf(0) }
    var goingForward by rememberSaveable { mutableStateOf(true) }
    val step = steps[stepIndex.coerceIn(0, steps.lastIndex)]
    val isLast = step == OnboardingStep.DONE

    fun goTo(index: Int) {
        val target = index.coerceIn(0, steps.lastIndex)
        goingForward = target >= stepIndex
        stepIndex = target
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Fully opaque base so the screen underneath never shows through.
            .background(presetBackgroundColor(state.themePreset))
            .background(
                Brush.verticalGradient(
                    listOf(colors.accent.copy(alpha = 0.10f), Color.Transparent),
                    endY = 900f,
                ),
            )
            // Keep touches from reaching the screen underneath. Merely having a pointer-input handler on
            // this layer makes it the hit target, so siblings below never see events. It must NOT consume
            // anything: a Final-pass consume reaches children as "consumed" on every move, which cancels
            // taps/toggles as soon as a real finger drifts a pixel (the "randomly unresponsive" bug).
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val body: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top bar: segmented progress + skip
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Each segment fills via scaleX in the graphics layer (no per-frame recomposition).
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        steps.forEachIndexed { index, _ ->
                            val fill = animateFloatAsState(
                                targetValue = if (index <= stepIndex) 1f else 0f,
                                animationSpec = tween(360, easing = FastOutSlowInEasing),
                                label = "segment$index",
                            )
                            Box(
                                modifier = Modifier.weight(1f).height(26.dp).clickable { goTo(index) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(colors.textTertiary.copy(alpha = 0.22f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                scaleX = fill.value
                                                transformOrigin = TransformOrigin(0f, 0.5f)
                                            }
                                            .background(colors.accent),
                                    )
                                }
                            }
                        }
                    }
                    // Always laid out (hidden on the last step) so the top bar keeps its height and the
                    // body doesn't jump up when reaching "Gotowe".
                    Text(
                        text = "Pomiń wszystko",
                        style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary),
                        modifier = Modifier
                            .alpha(if (isLast) 0f else 1f)
                            .clip(CircleShape)
                            .clickable(enabled = !isLast, onClick = onFinish)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                // Animated step body
                AnimatedContent(
                    targetState = step,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.TopStart,
                    transitionSpec = {
                        // Direction from the step order itself, purely horizontal, and no container size
                        // animation: the viewport is fixed, only the content slides + fades.
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        (slideInHorizontally(tween(280)) { it / 5 * dir } + fadeIn(tween(220))) togetherWith
                            (slideOutHorizontally(tween(280)) { -it / 5 * dir } + fadeOut(tween(160))) using
                            SizeTransform(clip = false) { _, _ -> snap() }
                    },
                    label = "onboardingStep",
                ) { current ->
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                    ) {
                        when (current) {
                            OnboardingStep.WELCOME -> WelcomeStep(
                                onEnterDemoMode = if (DemoModeSupport.isAvailable && !state.isDemoMode && state.devOptionsUnlocked) onEnterDemoMode else null,
                            )
                            OnboardingStep.THEME -> ThemeStep(
                                selectedMode = state.themeMode,
                                selectedAccent = state.themeAccent,
                                onSelectMode = onSelectThemeMode,
                                onSelectAccent = onSelectThemeAccent,
                            )
                            OnboardingStep.USOS -> UsosStep(state, onStartUsosLogin)
                            OnboardingStep.MOODLE -> MoodleStep(state, onOpenMoodleLogin)
                            OnboardingStep.MAIL -> MailStep(state, onOpenOutlookWeb)
                            OnboardingStep.NOTIFICATIONS -> NotificationsStep(
                                state, onUpdateNotificationPrefs, onSetCloseToTray, onSetAutostart, onSendTestNotification,
                            )
                            OnboardingStep.DONE -> DoneStep(state)
                        }
                    }
                }

                // Bottom navigation
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (stepIndex > 0) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Wstecz",
                            tint = colors.textPrimary,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(colors.glassSubtleTint)
                                .clickable { goTo(stepIndex - 1) }
                                .padding(11.dp),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (!isLast && step != OnboardingStep.WELCOME) {
                        Text(
                            text = "Pomiń krok",
                            style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary),
                            maxLines = 1,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { goTo(stepIndex + 1) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                    GlassActionButton(
                        text = when {
                            isLast -> "Zacznij"
                            step == OnboardingStep.WELCOME -> "Zaczynamy"
                            else -> "Dalej"
                        },
                        icon = if (isLast) Icons.Outlined.TaskAlt else Icons.AutoMirrored.Outlined.ArrowForward,
                        accent = colors.accent,
                        onClick = { if (isLast) onFinish() else goTo(stepIndex + 1) },
                    )
                }
            }
        }

        if (isWide) {
            GlassCard(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(24.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .fillMaxSize(),
                shape = PolslShapes.Hero,
                tint = colors.surfaceElevated,
                contentPadding = PaddingValues(26.dp),
            ) { body() }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) { body() }
        }
    }
}

// ---------------------------------------------------------------------------
// Steps (each emits staggered children into the scrolling Column)
// ---------------------------------------------------------------------------

private val TOTAL_STEPS = OnboardingStep.entries.size

@Composable
private fun WelcomeStep(
    onEnterDemoMode: (() -> Unit)? = null,
) {
    StepHeader(
        step = OnboardingStep.WELCOME,
        title = "Witaj w PolslHub",
        subtitle = "Twoje centrum studenta Politechniki Śląskiej. Kilka szybkich kroków i wszystko działa. Każdy z nich możesz pominąć i wrócić do niego później w Ustawieniach.",
    )
    Hero(1) { WelcomeHero() }
    FeatureRow(2, Icons.Outlined.EventNote, "Plan zajęć i zmiany", "Tydzień, dzień i powiadomienia o odwołanych lub przeniesionych zajęciach.")
    FeatureRow(3, Icons.Outlined.School, "Oceny i sprawdziany", "Wpisy z USOS w jednym miejscu, z informacją o nowościach.")
    FeatureRow(4, Icons.Outlined.TaskAlt, "Terminy i kursy Moodle", "Zadania z deadline'ami oraz materiały z kursów.")
    FeatureRow(5, Icons.Outlined.Mail, "Poczta i notatki", "Outlook studencki oraz własne notatki powiązane z zajęciami.", hairline = false)
    if (DemoModeSupport.isAvailable && onEnterDemoMode != null) {
        ActionSlot(6) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
            ) {
                GlassActionButton(
                    text = "Tryb demo (dev)",
                    icon = Icons.Outlined.Science,
                    onClick = onEnterDemoMode,
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun ThemeStep(
    selectedMode: ThemeMode,
    selectedAccent: ThemeAccent,
    onSelectMode: (ThemeMode) -> Unit,
    onSelectAccent: (ThemeAccent) -> Unit,
) {
    val colors = LocalPolslColors.current
    StepHeader(
        step = OnboardingStep.THEME,
        title = "Wybierz wygląd",
        subtitle = "Motyw zmienia się od razu, więc zobaczysz efekt w tle. Zawsze możesz go zmienić w Ustawieniach.",
    )
    Column(
        modifier = Modifier.reveal(1).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceCard)
                .padding(14.dp),
        ) {
            Text(
                text = "Motyw",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier.padding(bottom = 10.dp),
            )
            ThemeModePicker(selectedMode = selectedMode, onSelectMode = onSelectMode)
            Text(
                text = selectedMode.hint(colors.isLight, PlatformInfo.systemThemeSubject),
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                modifier = Modifier.padding(top = 9.dp),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceCard)
                .padding(14.dp),
        ) {
            Text(
                text = "Akcent",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier.padding(bottom = 10.dp),
            )
            ThemeAccentDots(
                selectedAccent = selectedAccent,
                isLight = colors.isLight,
                onSelectAccent = onSelectAccent,
            )
            Text(
                text = selectedAccent.displayName,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                modifier = Modifier.padding(top = 9.dp),
            )
        }
    }
}

@Composable
private fun UsosStep(state: PolslHubUiState, onStartUsosLogin: () -> Unit) {
    StepHeader(
        step = OnboardingStep.USOS,
        title = "Połącz z USOS",
        subtitle = "Z USOS pobieramy plan zajęć i oceny.",
    )
    Hero(1) { PlanHero() }
    NumberedRow(2, 1, "Kliknij „Zaloguj do USOS”. Otworzy się strona logowania USOS w przeglądarce.")
    NumberedRow(3, 2, "Zaloguj się swoim kontem uczelnianym i zatwierdź dostęp dla aplikacji.")
    NumberedRow(4, 3, "Jeśli USOS pokaże kod PIN, wklej go w oknie aplikacji i potwierdź.", hairline = false)
    ActionSlot(5) {
        if (state.isUsosLoggedIn) {
            ConnectedBadge(
                title = "Połączono z USOS",
                detail = state.usosUserDisplayName,
            )
        } else {
            GlassActionButton(
                text = "Zaloguj do USOS",
                icon = Icons.Outlined.Login,
                accent = LocalPolslColors.current.accent,
                onClick = onStartUsosLogin,
            )
        }
    }
}

@Composable
private fun MoodleStep(state: PolslHubUiState, onOpenMoodleLogin: () -> Unit) {
    val colors = LocalPolslColors.current
    StepHeader(
        step = OnboardingStep.MOODLE,
        title = "Połącz Moodle",
        subtitle = "Terminy zadań i kursy pochodzą z platformy platforma.polsl.pl. Każdy wydział ma osobną instancję, więc możesz dodać kilka.",
    )
    Hero(1) { RingHero() }
    NumberedRow(2, 1, "Wybierz swój wydział z listy (np. RAU, RM) albo wpisz własny adres.")
    NumberedRow(3, 2, "Podaj login i hasło do Moodle. Hasło nie jest zapisywane, aplikacja trzyma tylko token mobilny.", hairline = false)
    ActionSlot(4) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.moodleInstances.forEach { instance ->
                ConnectedBadge(title = instance.displayName, detail = instance.fullName ?: instance.baseUrl)
            }
            GlassActionButton(
                text = if (state.moodleInstances.isEmpty()) "Połącz Moodle" else "Dodaj kolejny wydział",
                icon = Icons.Outlined.Login,
                accent = if (state.moodleInstances.isEmpty()) colors.accent else null,
                onClick = onOpenMoodleLogin,
            )
        }
    }
}

@Composable
private fun MailStep(state: PolslHubUiState, onOpenOutlookWeb: () -> Unit) {
    StepHeader(
        step = OnboardingStep.MAIL,
        title = "Poczta studencka",
        subtitle = "Konto @student.polsl.pl działa w Microsoft 365 / Outlook.",
    )
    Hero(1) { MailHero() }
    if (supportsEmbeddedOutlookWebView) {
        NumberedRow(2, 1, "Wejdź w zakładkę Poczta. Outlook Web otworzy się w aplikacji, zaloguj się swoim kontem uczelnianym.")
        NumberedRow(3, 2, "Możesz też otworzyć Outlooka w osobnym oknie lub w przeglądarce.", hairline = false)
    } else {
        NumberedRow(2, 1, "Zaloguj się do Outlooka w przeglądarce kontem @student.polsl.pl.")
        NumberedRow(3, 2, "W zakładce Poczta znajdziesz opcje otwarcia Outlooka oraz zaawansowanej konfiguracji, a także w Ustawieniach.", hairline = false)
    }
    ActionSlot(4) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.isOutlookLoggedIn) {
                ConnectedBadge(title = "Poczta połączona", detail = state.outlookEmail)
            }
            GlassActionButton(
                text = "Otwórz Outlook w przeglądarce",
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                onClick = onOpenOutlookWeb,
            )
        }
    }
}

@Composable
private fun NotificationsStep(
    state: PolslHubUiState,
    onUpdate: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onSetCloseToTray: (Boolean) -> Unit,
    onSetAutostart: (Boolean) -> Unit,
    onSendTest: () -> Unit,
) {
    val colors = LocalPolslColors.current
    StepHeader(
        step = OnboardingStep.NOTIFICATIONS,
        title = "Powiadomienia",
        subtitle = "Wybierz, o czym chcesz być informowany. Szczegóły (cisza nocna, przypomnienia o zajęciach) znajdziesz w Ustawieniach.",
    )
    Hero(1) { BellHero() }
    // The settings rows bring their own padding (ChoiceRow etc.), so they live in a quiet tinted group.
    Column(
        modifier = Modifier
            .reveal(2)
            .fillMaxWidth()
            .clip(PolslShapes.InnerCard)
            .background(colors.glassSubtleTint),
    ) {
        NotificationSettingsContent(
            prefs = state.notificationPreferences,
            onUpdate = onUpdate,
            showTrayOption = PlatformInfo.supportsTray,
            closeToTray = state.closeToTray,
            onCloseToTrayChange = onSetCloseToTray,
            showAutostartOption = state.autostartSupported,
            autostartEnabled = state.autostartEnabled,
            onAutostartChange = onSetAutostart,
            onSendTest = onSendTest,
        )
    }
}

@Composable
private fun DoneStep(state: PolslHubUiState) {
    val colors = LocalPolslColors.current
    StepHeader(
        step = OnboardingStep.DONE,
        title = "Gotowe",
        subtitle = "Tak wygląda Twoja konfiguracja. Resztę ustawisz w dowolnej chwili w Ustawieniach, a wprowadzenie wywołasz ponownie przyciskiem „Pokaż wprowadzenie”.",
    )
    Hero(1) { DoneHero() }
    SummaryRow(
        2,
        "Motyw",
        "${state.themeMode.label(PlatformInfo.systemThemeModeLabel)} · ${state.themeAccent.displayName}",
        true,
    )
    SummaryRow(
        3,
        "USOS",
        if (state.isUsosLoggedIn) (state.usosUserDisplayName ?: "połączono") else "nie połączono",
        state.isUsosLoggedIn,
    )
    SummaryRow(
        4,
        "Moodle",
        if (state.moodleInstances.isEmpty()) "nie połączono" else state.moodleInstances.joinToString { it.displayName },
        state.moodleInstances.isNotEmpty(),
    )
    SummaryRow(
        5,
        "Poczta",
        if (state.isOutlookLoggedIn) (state.outlookEmail ?: "połączono") else "przez Outlook Web / zakładkę Poczta",
        state.isOutlookLoggedIn,
        hairline = false,
    )
    if (!state.isUsosLoggedIn) {
        Text(
            text = "Bez logowania do USOS plan i oceny będą puste, dopóki się nie połączysz.",
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
            modifier = Modifier.padding(top = 14.dp).reveal(6),
        )
    }
}

// ---------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------

/** Large-title header of a step: accent caps eyebrow, 30sp heavy title, grey wrapped subtitle. */
@Composable
private fun StepHeader(step: OnboardingStep, title: String, subtitle: String) {
    val colors = LocalPolslColors.current
    Column(modifier = Modifier.reveal(0).padding(bottom = 16.dp)) {
        Text(
            text = if (step == OnboardingStep.WELCOME) "START" else "KROK ${step.ordinal} Z ${TOTAL_STEPS - 1}",
            style = MaterialTheme.typography.labelMedium.copy(
                color = colors.accent,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                fontSize = 11.sp,
            ),
            maxLines = 1,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(
                color = colors.textPrimary,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.6).sp,
            ),
            modifier = Modifier.padding(top = 2.dp),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary, fontSize = 14.sp),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun Hero(index: Int, content: @Composable () -> Unit) {
    Box(modifier = Modifier.reveal(index).fillMaxWidth().padding(bottom = 10.dp)) { content() }
}

@Composable
private fun ActionSlot(index: Int, content: @Composable () -> Unit) {
    Box(modifier = Modifier.reveal(index).fillMaxWidth().padding(top = 16.dp)) { content() }
}

@Composable
private fun FeatureRow(index: Int, icon: ImageVector, title: String, text: String, hairline: Boolean = true) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier
            .reveal(index)
            .fillMaxWidth()
            .lightRow(hairline, inset = 0.dp)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(colors.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold),
            )
            Text(text = text, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
        }
    }
}

@Composable
private fun NumberedRow(index: Int, number: Int, text: String, hairline: Boolean = true) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier.reveal(index).fillMaxWidth().lightRow(hairline, inset = 0.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelMedium.copy(color = colors.accent, fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ConnectedBadge(title: String, detail: String?) {
    val colors = LocalPolslColors.current
    ProminentCard(modifier = Modifier.fillMaxWidth(), tint = colors.accentEmerald) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = colors.accentEmerald, modifier = Modifier.size(22.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold),
                )
                detail?.takeIf { it.isNotBlank() }?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(index: Int, label: String, value: String, ok: Boolean, hairline: Boolean = true) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier.reveal(index).fillMaxWidth().lightRow(hairline, inset = 0.dp).padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.CircleNotifications,
            contentDescription = null,
            tint = if (ok) colors.accentEmerald else colors.textTertiary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold),
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
            maxLines = 2,
            modifier = Modifier.widthIn(max = 260.dp),
            textAlign = TextAlign.End,
        )
    }
}
