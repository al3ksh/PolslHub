package pl.polslhub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.polslhub.model.MoodleInstance
import pl.polslhub.model.Plan
import pl.polslhub.model.PlanKind
import pl.polslhub.ui.PolslHubUiState
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.util.DateTimeFormatters

internal sealed interface PendingLogout {
    data object Usos : PendingLogout
    data class Moodle(val instance: MoodleInstance) : PendingLogout
    data object Outlook : PendingLogout
}

private sealed interface AccountSheetTarget {
    data object Usos : AccountSheetTarget
    data class Moodle(val instance: MoodleInstance) : AccountSheetTarget
    data object Outlook : AccountSheetTarget
}

/** "Konta" category page: USOS, Moodle instances, and Outlook mail. Destructive actions live in item sheets. */
@Composable
internal fun AccountsSettingsContent(
    state: PolslHubUiState,
    isWide: Boolean,
    onStartUsosLogin: () -> Unit,
    onRequestLogout: (PendingLogout) -> Unit,
    onOpenMoodleLogin: (String?) -> Unit,
    onSyncMoodleInstance: (String) -> Unit,
    onOpenMailSetup: () -> Unit,
    onOpenOutlookWeb: () -> Unit,
) {
    var sheetTarget by remember { mutableStateOf<AccountSheetTarget?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        SettingsSection(title = "USOS") {
            if (state.isUsosLoggedIn) {
                val displayName = state.usosUserDisplayName?.takeIf { it.isNotBlank() } ?: "Konto USOS"
                val subtitle = if (state.isDemoMode) "Połączono · tryb demo" else "Połączono"
                SettingsItemRow(
                    title = displayName,
                    subtitle = subtitle,
                    icon = Icons.Outlined.School,
                    moreDescription = "Opcje konta USOS",
                    onClick = { sheetTarget = AccountSheetTarget.Usos },
                )
            } else {
                SettingsActionLinkRow(
                    text = "Zaloguj się do USOS",
                    subtitle = "Połącz konto, aby pobrać plan i oceny",
                    icon = Icons.AutoMirrored.Outlined.Login,
                    isAccentLink = true,
                    onClick = onStartUsosLogin,
                )
            }
        }

        SettingsSection(title = "Moodle") {
            if (state.moodleInstances.isEmpty()) {
                SettingsRow(
                    title = "Brak podłączonych wydziałów",
                    subtitle = "Dodaj wydział, aby widzieć terminy zadań i kursy.",
                    icon = Icons.Outlined.MenuBook,
                    onClick = { onOpenMoodleLogin(null) },
                )
                SettingsDivider(startIndent = 16.dp)
            } else {
                state.moodleInstances.forEachIndexed { idx, inst ->
                    if (idx > 0) SettingsDivider()
                    val userText = inst.fullName ?: inst.username ?: "Zalogowano"
                    val syncText = DateTimeFormatters.formatRelativeSync(inst.lastSyncedAtEpochMs)
                    SettingsItemRow(
                        title = inst.displayName,
                        subtitle = "${inst.slug.uppercase()} · $userText · $syncText",
                        icon = Icons.Outlined.MenuBook,
                        moreDescription = "Opcje wydziału ${inst.slug.uppercase()}",
                        onClick = { sheetTarget = AccountSheetTarget.Moodle(inst) },
                    )
                }
                SettingsDivider()
            }
            SettingsActionLinkRow(
                text = "Dodaj wydział",
                icon = Icons.Outlined.Add,
                onClick = { onOpenMoodleLogin(null) },
            )
        }

        SettingsSection(title = "Poczta") {
            if (state.isOutlookLoggedIn) {
                val mailAddress = state.outlookEmail?.takeIf { it.isNotBlank() } ?: "@student.polsl.pl"
                SettingsItemRow(
                    title = mailAddress,
                    subtitle = "Outlook · Microsoft 365",
                    icon = Icons.Outlined.Mail,
                    moreDescription = "Opcje poczty",
                    onClick = { sheetTarget = AccountSheetTarget.Outlook },
                )
            } else {
                SettingsRow(
                    title = "Poczta studencka",
                    subtitle = "Niepołączono · @student.polsl.pl",
                    icon = Icons.Outlined.Mail,
                    value = "Konfiguruj",
                    onClick = onOpenMailSetup,
                )
            }
        }
    }

    val target = sheetTarget
    val sheetTitle: String
    val sheetSubtitle: String?
    val sheetActions: List<SettingsActionSpec>
    when (target) {
        AccountSheetTarget.Usos -> {
            sheetTitle = state.usosUserDisplayName?.takeIf { it.isNotBlank() } ?: "Konto USOS"
            sheetSubtitle = if (state.isDemoMode) "Połączono · tryb demo" else "Połączono"
            sheetActions = listOf(
                SettingsActionSpec(
                    label = "Wyloguj z USOS",
                    icon = Icons.Outlined.LinkOff,
                    isDestructive = true,
                    onClick = { onRequestLogout(PendingLogout.Usos) },
                ),
            )
        }
        is AccountSheetTarget.Moodle -> {
            val inst = target.instance
            sheetTitle = inst.displayName
            sheetSubtitle = "${inst.slug.uppercase()} · ${DateTimeFormatters.formatRelativeSync(inst.lastSyncedAtEpochMs)}"
            sheetActions = listOf(
                SettingsActionSpec(
                    label = "Odśwież",
                    icon = Icons.Outlined.Refresh,
                    onClick = { onSyncMoodleInstance(inst.id) },
                ),
                SettingsActionSpec(
                    label = "Odłącz wydział",
                    icon = Icons.Outlined.LinkOff,
                    isDestructive = true,
                    onClick = { onRequestLogout(PendingLogout.Moodle(inst)) },
                ),
            )
        }
        AccountSheetTarget.Outlook -> {
            sheetTitle = state.outlookEmail?.takeIf { it.isNotBlank() } ?: "@student.polsl.pl"
            sheetSubtitle = "Outlook · Microsoft 365"
            sheetActions = buildList {
                if (isWide) {
                    add(
                        SettingsActionSpec(
                            label = "Otwórz Outlook",
                            icon = Icons.AutoMirrored.Outlined.OpenInNew,
                            onClick = onOpenOutlookWeb,
                        ),
                    )
                }
                add(
                    SettingsActionSpec(
                        label = "Odłącz pocztę",
                        icon = Icons.Outlined.LinkOff,
                        isDestructive = true,
                        onClick = { onRequestLogout(PendingLogout.Outlook) },
                    ),
                )
            }
        }
        null -> {
            sheetTitle = ""
            sheetSubtitle = null
            sheetActions = emptyList()
        }
    }

    SettingsItemActionsSheet(
        visible = target != null,
        isWide = isWide,
        title = sheetTitle,
        subtitle = sheetSubtitle,
        actions = sheetActions,
        onDismiss = { sheetTarget = null },
    )
}

/** "Plany zajęć" category page: list of saved plans (actions in sheet), add plan, and .ics export. */
@Composable
internal fun PlansSettingsContent(
    state: PolslHubUiState,
    isWide: Boolean,
    onSelectPlan: (String) -> Unit,
    onOpenAddPlan: () -> Unit,
    onSyncAllNow: () -> Unit,
    onExportIcs: () -> Unit,
    onRequestDeletePlan: (Plan) -> Unit,
) {
    val colors = LocalPolslColors.current
    var sheetPlan by remember { mutableStateOf<Plan?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsCard {
            state.plans.forEachIndexed { idx, plan ->
                if (idx > 0) SettingsDivider()
                val kindLabel = planKindLabel(plan.kind)
                val syncText = DateTimeFormatters.formatRelativeSync(plan.lastSyncedAtEpochMs)
                val subtitle = if (plan.isActive) "Wyświetlany, $syncText" else "$kindLabel, $syncText"
                SettingsItemRow(
                    title = plan.name,
                    subtitle = subtitle,
                    icon = if (plan.isActive) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    iconTint = if (plan.isActive) colors.accent else colors.textSecondary,
                    moreDescription = "Opcje planu ${plan.name}",
                    onClick = { sheetPlan = plan },
                )
            }
            if (state.plans.isNotEmpty()) {
                SettingsDivider()
            }
            SettingsActionLinkRow(
                text = "Dodaj plan",
                icon = Icons.Outlined.Add,
                onClick = onOpenAddPlan,
            )
        }

        SettingsCard {
            SettingsActionLinkRow(
                text = "Eksportuj do kalendarza (.ics)",
                icon = Icons.Outlined.FileDownload,
                isLoading = state.isExportingIcs,
                enabled = state.activePlanLessons.isNotEmpty(),
                onClick = onExportIcs,
            )
        }
    }

    val plan = sheetPlan
    val actions = if (plan != null) {
        buildList {
            if (!plan.isActive) {
                add(
                    SettingsActionSpec(
                        label = "Pokaż ten plan",
                        icon = Icons.Outlined.Visibility,
                        onClick = { onSelectPlan(plan.id) },
                    ),
                )
            }
            add(
                SettingsActionSpec(
                    label = "Odśwież",
                    icon = Icons.Outlined.Refresh,
                    onClick = onSyncAllNow,
                ),
            )
            if (plan.id != "me") {
                add(
                    SettingsActionSpec(
                        label = "Usuń plan",
                        icon = Icons.Outlined.DeleteOutline,
                        isDestructive = true,
                        onClick = { onRequestDeletePlan(plan) },
                    ),
                )
            }
        }
    } else {
        emptyList()
    }

    SettingsItemActionsSheet(
        visible = plan != null,
        isWide = isWide,
        title = plan?.name.orEmpty(),
        subtitle = plan?.let { "${planKindLabel(it.kind)}, ${DateTimeFormatters.formatRelativeSync(it.lastSyncedAtEpochMs)}" },
        actions = actions,
        onDismiss = { sheetPlan = null },
    )
}

internal fun planKindLabel(kind: PlanKind): String = when (kind) {
    PlanKind.ME -> "Własny"
    PlanKind.LECTURER -> "Prowadzący"
    PlanKind.ROOM -> "Sala"
    PlanKind.GROUP -> "Grupa"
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

    SettingsDestructiveConfirmDialog(
        visible = plan != null,
        title = "Usunąć plan „${target.name}”?",
        subtitle = planKindLabel(target.kind),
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
