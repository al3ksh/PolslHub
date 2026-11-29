package pl.polslhub.ui.screens

import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Login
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.polslhub.app.OneUiThemePreset
import pl.polslhub.platform.NotificationPreferences
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.platform.supportsEmbeddedOutlookWebView
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassCard
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslShapes
import pl.polslhub.ui.theme.polslPalette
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
    onSelectTheme: (OneUiThemePreset) -> Unit,
    onStartUsosLogin: () -> Unit,
    onOpenMoodleLogin: () -> Unit,
    onOpenOutlookWeb: () -> Unit,
    onUpdateNotificationPrefs: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onSetCloseToTray: (Boolean) -> Unit,
    onSetAutostart: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onFinish: () -> Unit,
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
            // Swallow pointer events nothing below should react to. Runs in the Final pass and only
            // consumes events children left unconsumed, so scrolling/clicks inside keep working.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Final).changes.forEach { if (!it.isConsumed) it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val body: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top bar: progress dots + skip
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        steps.forEachIndexed { index, _ ->
                            val width by animateDpAsState(if (index == stepIndex) 22.dp else 7.dp)
                            val dot by animateColorAsState(
                                if (index <= stepIndex) colors.accent else colors.textTertiary.copy(alpha = 0.4f),
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = width, height = 7.dp)
                                    .clip(CircleShape)
                                    .background(dot)
                                    .clickable { goTo(index) },
                            )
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
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        when (current) {
                            OnboardingStep.WELCOME -> WelcomeStep()
                            OnboardingStep.THEME -> ThemeStep(state.themePreset, onSelectTheme)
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
// Steps
// ---------------------------------------------------------------------------

@Composable
private fun WelcomeStep() {
    StepHeader(
        icon = Icons.Outlined.School,
        title = "Witaj w PolslHub",
        subtitle = "Twoje centrum studenta Politechniki Śląskiej. Kilka szybkich kroków i wszystko działa. Każdy z nich możesz pominąć i wrócić do niego później w Ustawieniach.",
    )
    FeatureRow(Icons.Outlined.EventNote, "Plan zajęć i zmiany", "Tydzień, dzień i powiadomienia o odwołanych lub przeniesionych zajęciach.")
    FeatureRow(Icons.Outlined.School, "Oceny i sprawdziany", "Wpisy z USOS w jednym miejscu, z informacją o nowościach.")
    FeatureRow(Icons.Outlined.TaskAlt, "Terminy i kursy Moodle", "Zadania z deadline'ami oraz materiały z kursów.")
    FeatureRow(Icons.Outlined.Mail, "Poczta i notatki", "Outlook studencki oraz własne notatki powiązane z zajęciami.")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeStep(selected: OneUiThemePreset, onSelect: (OneUiThemePreset) -> Unit) {
    val colors = LocalPolslColors.current
    StepHeader(
        icon = Icons.Outlined.Palette,
        title = "Wybierz wygląd",
        subtitle = "Motyw zmienia się od razu, więc zobaczysz efekt w tle. Zawsze możesz go zmienić w Ustawieniach.",
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OneUiThemePreset.entries.forEach { preset ->
            val palette = polslPalette(preset)
            val isSelected = preset == selected
            Row(
                modifier = Modifier
                    .clip(PolslShapes.InnerCard)
                    .background(if (isSelected) colors.accent.copy(alpha = 0.18f) else colors.glassSubtleTint)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) colors.accent else colors.borderTop,
                        shape = PolslShapes.InnerCard,
                    )
                    .clickable { onSelect(preset) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(presetBackgroundColor(preset))
                        .border(1.dp, colors.borderTop, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(palette.accent))
                }
                Text(
                    text = preset.displayName,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = colors.textPrimary,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            }
        }
    }
    Text(
        text = selected.subtitle,
        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
    )
}

@Composable
private fun UsosStep(state: PolslHubUiState, onStartUsosLogin: () -> Unit) {
    StepHeader(
        icon = Icons.Outlined.School,
        title = "Połącz z USOS",
        subtitle = "Z USOS pobieramy plan zajęć i oceny.",
    )
    NumberedRow(1, "Kliknij „Zaloguj do USOS”. Otworzy się strona logowania USOS w przeglądarce.")
    NumberedRow(2, "Zaloguj się swoim kontem uczelnianym i zatwierdź dostęp dla aplikacji.")
    NumberedRow(3, "Jeśli USOS pokaże kod PIN, wklej go w oknie aplikacji i potwierdź.")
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

@Composable
private fun MoodleStep(state: PolslHubUiState, onOpenMoodleLogin: () -> Unit) {
    val colors = LocalPolslColors.current
    StepHeader(
        icon = Icons.Outlined.TaskAlt,
        title = "Połącz Moodle",
        subtitle = "Terminy zadań i kursy pochodzą z platformy platforma.polsl.pl. Każdy wydział ma osobną instancję, więc możesz dodać kilka.",
    )
    NumberedRow(1, "Wybierz swój wydział z listy (np. RAU, RM) albo wpisz własny adres.")
    NumberedRow(2, "Podaj login i hasło do Moodle. Hasło nie jest zapisywane, aplikacja trzyma tylko token mobilny.")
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

@Composable
private fun MailStep(state: PolslHubUiState, onOpenOutlookWeb: () -> Unit) {
    StepHeader(
        icon = Icons.Outlined.Mail,
        title = "Poczta studencka",
        subtitle = "Konto @student.polsl.pl działa w Microsoft 365 / Outlook.",
    )
    if (supportsEmbeddedOutlookWebView) {
        NumberedRow(1, "Wejdź w zakładkę Poczta. Outlook Web otworzy się w aplikacji, zaloguj się swoim kontem uczelnianym.")
        NumberedRow(2, "Możesz też otworzyć Outlooka w osobnym oknie lub w przeglądarce.")
    } else {
        NumberedRow(1, "Zaloguj się do Outlooka w przeglądarce kontem @student.polsl.pl.")
        NumberedRow(2, "W zakładce Poczta znajdziesz opcje otwarcia Outlooka oraz zaawansowanej konfiguracji, a także w Ustawieniach.")
    }
    if (state.isOutlookLoggedIn) {
        ConnectedBadge(title = "Poczta połączona", detail = state.outlookEmail)
    }
    GlassActionButton(
        text = "Otwórz Outlook w przeglądarce",
        icon = Icons.AutoMirrored.Outlined.OpenInNew,
        onClick = onOpenOutlookWeb,
    )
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
        icon = Icons.Outlined.Notifications,
        title = "Powiadomienia",
        subtitle = "Wybierz, o czym chcesz być informowany. Szczegóły (cisza nocna, przypomnienia o zajęciach) znajdziesz w Ustawieniach.",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PolslShapes.InnerCard)
            .background(colors.glassSubtleTint)
            .border(1.dp, colors.borderTop, PolslShapes.InnerCard),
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
        icon = Icons.Outlined.CheckCircle,
        title = "Gotowe",
        subtitle = "Tak wygląda Twoja konfiguracja. Resztę ustawisz w dowolnej chwili w Ustawieniach, a wprowadzenie wywołasz ponownie przyciskiem „Pokaż wprowadzenie”.",
    )
    SummaryRow("Motyw", state.themePreset.displayName, true)
    SummaryRow(
        "USOS",
        if (state.isUsosLoggedIn) (state.usosUserDisplayName ?: "połączono") else "nie połączono",
        state.isUsosLoggedIn,
    )
    SummaryRow(
        "Moodle",
        if (state.moodleInstances.isEmpty()) "nie połączono" else state.moodleInstances.joinToString { it.displayName },
        state.moodleInstances.isNotEmpty(),
    )
    SummaryRow(
        "Poczta",
        if (state.isOutlookLoggedIn) (state.outlookEmail ?: "połączono") else "przez Outlook Web / zakładkę Poczta",
        state.isOutlookLoggedIn,
    )
    if (!state.isUsosLoggedIn) {
        Text(
            text = "Bez logowania do USOS plan i oceny będą puste, dopóki się nie połączysz.",
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
        )
    }
}

// ---------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------

@Composable
private fun StepHeader(icon: ImageVector, title: String, subtitle: String) {
    val colors = LocalPolslColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(colors.accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(26.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
            ),
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
        )
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, text: String) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PolslShapes.InnerCard)
            .background(colors.glassSubtleTint)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold),
            )
            Text(text = text, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
        }
    }
}

@Composable
private fun NumberedRow(number: Int, text: String) {
    val colors = LocalPolslColors.current
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape).background(colors.accent.copy(alpha = 0.2f)),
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PolslShapes.InnerCard)
            .background(colors.accentEmerald.copy(alpha = 0.16f))
            .border(1.dp, colors.accentEmerald.copy(alpha = 0.5f), PolslShapes.InnerCard)
            .padding(12.dp),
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

@Composable
private fun SummaryRow(label: String, value: String, ok: Boolean) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PolslShapes.InnerCard)
            .background(colors.glassSubtleTint)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
