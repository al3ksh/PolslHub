package pl.polslhub.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import pl.polslhub.platform.DesktopNotificationStyle
import pl.polslhub.platform.NotificationPreferences
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.SegmentedPillBar
import pl.polslhub.ui.theme.LocalPolslColors

private val QUIET_PRESETS: List<Pair<Int, Int>> = listOf(22 to 7, 23 to 7, 0 to 8)

/**
 * "Powiadomienia i system" settings: per-type switches, deadline lead time, lesson reminders,
 * quiet hours, and (desktop) close-to-tray + Windows autostart.
 */
@Composable
internal fun NotificationSettingsContent(
    prefs: NotificationPreferences,
    onUpdate: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    showNotificationStyleOption: Boolean = false,
    showTrayOption: Boolean,
    closeToTray: Boolean,
    onCloseToTrayChange: (Boolean) -> Unit,
    showAutostartOption: Boolean = false,
    autostartAvailable: Boolean = true,
    autostartEnabled: Boolean = false,
    onAutostartChange: (Boolean) -> Unit = {},
    onSendTest: () -> Unit,
) {
    SwitchRow(
        title = "Zmiany w planie",
        subtitle = "Odwołane, przeniesione i nowe zajęcia",
        icon = Icons.Outlined.EventNote,
        checked = prefs.planChangesEnabled,
        onCheckedChange = { v -> onUpdate { it.copy(planChangesEnabled = v) } },
    )
    SettingsDivider()
    SwitchRow(
        title = "Nowe oceny",
        subtitle = "Wpisy w USOS",
        icon = Icons.Outlined.School,
        checked = prefs.gradesEnabled,
        onCheckedChange = { v -> onUpdate { it.copy(gradesEnabled = v) } },
    )
    SettingsDivider()
    SwitchRow(
        title = "Sprawdziany",
        subtitle = "Punkty, plusy i oceny cząstkowe z USOS",
        icon = Icons.Outlined.School,
        checked = prefs.testsEnabled,
        onCheckedChange = { v -> onUpdate { it.copy(testsEnabled = v) } },
    )
    SettingsDivider()
    SwitchRow(
        title = "Terminy zadań",
        subtitle = "Moodle, ${prefs.deadlineLeadHours} h przed terminem",
        icon = Icons.Outlined.NotificationsActive,
        checked = prefs.deadlinesEnabled,
        onCheckedChange = { v -> onUpdate { it.copy(deadlinesEnabled = v) } },
    )
    AnimatedVisibility(
        visible = prefs.deadlinesEnabled,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        ChoiceRow {
            SegmentedPillBar(
                options = NotificationPreferences.ALLOWED_DEADLINE_LEAD_HOURS.map { it to "${it}h" },
                selected = prefs.deadlineLeadHours,
                onSelect = { h -> onUpdate { it.copy(deadlineLeadHours = h) } },
                compact = true,
            )
        }
    }
    SettingsDivider()
    SwitchRow(
        title = "Poczta",
        subtitle = "Nowe nieprzeczytane wiadomości",
        icon = Icons.Outlined.Mail,
        checked = prefs.mailEnabled,
        onCheckedChange = { v -> onUpdate { it.copy(mailEnabled = v) } },
    )
    SettingsDivider()
    SettingsRow(
        title = "Przypomnienie przed zajęciami",
        subtitle = if (prefs.lessonReminderMinutes > 0) {
            "${prefs.lessonReminderMinutes} min przed startem, dla aktywnego planu"
        } else {
            "Wyłączone, wybierz liczbę minut przed startem"
        },
        icon = Icons.Outlined.Schedule,
    )
    ChoiceRow {
        SegmentedPillBar(
            options = NotificationPreferences.ALLOWED_LESSON_REMINDER_MINUTES.map { m ->
                // Bare numbers (unit is in the subtitle) so all six options fit on a 360dp phone.
                m to if (m == 0) "Wył." else "$m"
            },
            selected = prefs.lessonReminderMinutes,
            onSelect = { m -> onUpdate { it.copy(lessonReminderMinutes = m) } },
            compact = true,
        )
    }
    SettingsDivider()
    SwitchRow(
        title = "Cisza nocna",
        subtitle = "Bez powiadomień ${hourLabel(prefs.quietHoursStart)}–${hourLabel(prefs.quietHoursEnd)}",
        icon = Icons.Outlined.Bedtime,
        checked = prefs.quietHoursEnabled,
        onCheckedChange = { v -> onUpdate { it.copy(quietHoursEnabled = v) } },
    )
    AnimatedVisibility(
        visible = prefs.quietHoursEnabled,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        ChoiceRow {
            val current = prefs.quietHoursStart to prefs.quietHoursEnd
            SegmentedPillBar(
                options = QUIET_PRESETS.map { it to "${hourLabel(it.first)}–${hourLabel(it.second)}" },
                selected = QUIET_PRESETS.firstOrNull { it == current } ?: current,
                onSelect = { (start, end) -> onUpdate { it.copy(quietHoursStart = start, quietHoursEnd = end) } },
                compact = true,
            )
        }
    }
    if (showNotificationStyleOption) {
        SettingsDivider()
        SettingsRow(
            title = "Styl powiadomień",
            subtitle = when (prefs.desktopStyle) {
                DesktopNotificationStyle.SYSTEM -> "Powiadomienia systemowe Windows (domyślnie), dymek w aplikacji gdy się nie uda"
                DesktopNotificationStyle.IN_APP -> "Zawsze wbudowane dymki aplikacji"
            },
            icon = Icons.Outlined.Notifications,
        )
        ChoiceRow {
            SegmentedPillBar(
                options = DesktopNotificationStyle.entries.map { it to it.label },
                selected = prefs.desktopStyle,
                onSelect = { style -> onUpdate { it.copy(desktopStyle = style) } },
                compact = true,
            )
        }
    }
    if (showTrayOption) {
        SettingsDivider()
        SwitchRow(
            title = "Zamykaj do zasobnika",
            subtitle = "Krzyżyk chowa okno, a przypomnienia działają dalej",
            icon = Icons.Outlined.Inventory2,
            checked = closeToTray,
            onCheckedChange = onCloseToTrayChange,
        )
    }
    if (showAutostartOption) {
        SettingsDivider()
        SwitchRow(
            title = "Uruchamiaj z systemem",
            subtitle = if (autostartAvailable) {
                "Startuje zminimalizowana do zasobnika — powiadomienia działają w tle"
            } else {
                "Dostępne tylko w zainstalowanej aplikacji (uruchomiono z Gradle)"
            },
            icon = Icons.Outlined.PowerSettingsNew,
            checked = autostartEnabled,
            enabled = autostartAvailable,
            onCheckedChange = onAutostartChange,
        )
    }
    SettingsDivider(startIndent = 16.dp)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        GlassActionButton(
            text = "Wyślij testowe powiadomienie",
            icon = Icons.Outlined.NotificationsActive,
            onClick = onSendTest,
        )
    }
}

@Composable
internal fun SwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val colors = LocalPolslColors.current
    val haptics = LocalHapticFeedback.current
    val toggle: (Boolean) -> Unit = { value ->
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onCheckedChange(value)
    }
    SettingsRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        enabled = enabled,
        onClick = if (enabled) ({ toggle(!checked) }) else null,
        trailing = {
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = toggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accent,
                    checkedBorderColor = colors.accent,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.glassSubtleTint,
                    uncheckedBorderColor = colors.borderTop,
                    disabledCheckedThumbColor = colors.onAccent.copy(alpha = 0.6f),
                    disabledCheckedTrackColor = colors.accent.copy(alpha = 0.35f),
                    disabledCheckedBorderColor = colors.accent.copy(alpha = 0.35f),
                    disabledUncheckedThumbColor = colors.textTertiary,
                    disabledUncheckedTrackColor = colors.glassSubtleTint,
                    disabledUncheckedBorderColor = colors.borderTop.copy(alpha = 0.5f),
                ),
            )
        },
    )
}

/** Indented row for a pill selector that belongs to the setting above it. */
@Composable
private fun ChoiceRow(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Scroll first, pad inside: chips scroll to the card edge and keep end padding when fully scrolled.
            .horizontalScroll(rememberScrollState())
            .padding(start = SettingsTextIndent, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        content()
    }
}

private fun hourLabel(hour: Int): String = "${hour.toString().padStart(2, '0')}:00"
