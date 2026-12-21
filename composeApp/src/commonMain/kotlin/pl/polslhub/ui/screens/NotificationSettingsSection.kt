package pl.polslhub.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import pl.polslhub.platform.DesktopNotificationStyle
import pl.polslhub.platform.NotificationPreferences

private val QUIET_PRESETS: List<Pair<Int, Int>> = listOf(22 to 7, 23 to 7, 0 to 8)

private enum class NotificationPickerKind {
    DEADLINE_LEAD,
    LESSON_REMINDER,
    QUIET_HOURS,
    DESKTOP_STYLE,
}

/**
 * "Powiadomienia" category content: per-type switches, lead times, quiet hours,
 * desktop-only style / tray / autostart options, and test notification trigger.
 */
@Composable
internal fun NotificationSettingsContent(
    prefs: NotificationPreferences,
    isWide: Boolean = false,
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
    var openPicker by remember { mutableStateOf<NotificationPickerKind?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        SettingsSection(title = "O czym") {
            SwitchRow(
                title = "Zmiany w planie",
                subtitle = "Odwołane, przeniesione i nowe zajęcia",
                checked = prefs.planChangesEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(planChangesEnabled = v) } },
            )
            SettingsDivider(startIndent = 16.dp)
            SwitchRow(
                title = "Nowe oceny",
                subtitle = "Wpisy w USOS",
                checked = prefs.gradesEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(gradesEnabled = v) } },
            )
            SettingsDivider(startIndent = 16.dp)
            SwitchRow(
                title = "Sprawdziany",
                subtitle = "Punkty, plusy i oceny cząstkowe z USOS",
                checked = prefs.testsEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(testsEnabled = v) } },
            )
            SettingsDivider(startIndent = 16.dp)
            SwitchRow(
                title = "Nowa poczta",
                subtitle = "Nowe nieprzeczytane wiadomości",
                checked = prefs.mailEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(mailEnabled = v) } },
            )
            SettingsDivider(startIndent = 16.dp)
            SwitchRow(
                title = "Terminy zadań",
                subtitle = "Moodle, przypomnienia przed terminem",
                checked = prefs.deadlinesEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(deadlinesEnabled = v) } },
            )
            AnimatedVisibility(
                visible = prefs.deadlinesEnabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    SettingsDivider(startIndent = 16.dp)
                    SettingsPickerRow(
                        title = "Przed terminem",
                        valueLabel = "${prefs.deadlineLeadHours} h",
                        onClick = { openPicker = NotificationPickerKind.DEADLINE_LEAD },
                    )
                }
            }
        }

        SettingsSection(title = "Kiedy") {
            SettingsPickerRow(
                title = "Przed zajęciami",
                valueLabel = lessonReminderLabel(prefs.lessonReminderMinutes),
                onClick = { openPicker = NotificationPickerKind.LESSON_REMINDER },
            )
            SettingsDivider(startIndent = 16.dp)
            SwitchRow(
                title = "Cisza nocna",
                subtitle = "${hourLabel(prefs.quietHoursStart)}–${hourLabel(prefs.quietHoursEnd)}",
                checked = prefs.quietHoursEnabled,
                onCheckedChange = { v -> onUpdate { it.copy(quietHoursEnabled = v) } },
            )
            AnimatedVisibility(
                visible = prefs.quietHoursEnabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    SettingsDivider(startIndent = 16.dp)
                    SettingsPickerRow(
                        title = "Godziny ciszy",
                        valueLabel = "${hourLabel(prefs.quietHoursStart)}–${hourLabel(prefs.quietHoursEnd)}",
                        onClick = { openPicker = NotificationPickerKind.QUIET_HOURS },
                    )
                }
            }
        }

        if (showNotificationStyleOption || showTrayOption || showAutostartOption) {
            SettingsSection(title = "Na tym komputerze") {
                var needsDivider = false
                if (showNotificationStyleOption) {
                    SettingsPickerRow(
                        title = "Styl powiadomień",
                        subtitle = when (prefs.desktopStyle) {
                            DesktopNotificationStyle.SYSTEM -> "Powiadomienia systemowe Windows, dymek w aplikacji gdy się nie uda"
                            DesktopNotificationStyle.IN_APP -> "Zawsze wbudowane dymki aplikacji"
                        },
                        valueLabel = prefs.desktopStyle.label,
                        onClick = { openPicker = NotificationPickerKind.DESKTOP_STYLE },
                    )
                    needsDivider = true
                }
                if (showTrayOption) {
                    if (needsDivider) SettingsDivider(startIndent = 16.dp)
                    SwitchRow(
                        title = "Zamykaj do zasobnika",
                        subtitle = "Krzyżyk chowa okno, a przypomnienia działają dalej",
                        checked = closeToTray,
                        onCheckedChange = onCloseToTrayChange,
                    )
                    needsDivider = true
                }
                if (showAutostartOption) {
                    if (needsDivider) SettingsDivider(startIndent = 16.dp)
                    SwitchRow(
                        title = "Uruchamiaj z systemem",
                        subtitle = if (autostartAvailable) {
                            "Startuje zminimalizowana do zasobnika"
                        } else {
                            "Dostępne tylko w zainstalowanej aplikacji"
                        },
                        checked = autostartEnabled,
                        enabled = autostartAvailable,
                        onCheckedChange = onAutostartChange,
                    )
                }
            }
        }

        SettingsCard {
            SettingsActionLinkRow(
                text = "Wyślij testowe powiadomienie",
                icon = Icons.Outlined.NotificationsActive,
                onClick = onSendTest,
            )
        }
    }

    SettingsOptionSheet(
        visible = openPicker == NotificationPickerKind.DEADLINE_LEAD,
        isWide = isWide,
        title = "Przed terminem",
        options = NotificationPreferences.ALLOWED_DEADLINE_LEAD_HOURS.map { it to "$it h" },
        selected = prefs.deadlineLeadHours,
        onSelect = { h -> onUpdate { it.copy(deadlineLeadHours = h) } },
        onDismiss = { openPicker = null },
    )

    SettingsOptionSheet(
        visible = openPicker == NotificationPickerKind.LESSON_REMINDER,
        isWide = isWide,
        title = "Przed zajęciami",
        options = NotificationPreferences.ALLOWED_LESSON_REMINDER_MINUTES.map { it to lessonReminderLabel(it) },
        selected = prefs.lessonReminderMinutes,
        onSelect = { m -> onUpdate { it.copy(lessonReminderMinutes = m) } },
        onDismiss = { openPicker = null },
    )

    val currentQuiet = prefs.quietHoursStart to prefs.quietHoursEnd
    SettingsOptionSheet(
        visible = openPicker == NotificationPickerKind.QUIET_HOURS,
        isWide = isWide,
        title = "Godziny ciszy",
        options = QUIET_PRESETS.map { it to "${hourLabel(it.first)}–${hourLabel(it.second)}" },
        selected = QUIET_PRESETS.firstOrNull { it == currentQuiet } ?: currentQuiet,
        onSelect = { (start, end) -> onUpdate { it.copy(quietHoursStart = start, quietHoursEnd = end) } },
        onDismiss = { openPicker = null },
    )

    SettingsOptionSheet(
        visible = openPicker == NotificationPickerKind.DESKTOP_STYLE,
        isWide = isWide,
        title = "Styl powiadomień",
        options = DesktopNotificationStyle.entries.map { it to it.label },
        selected = prefs.desktopStyle,
        onSelect = { style -> onUpdate { it.copy(desktopStyle = style) } },
        onDismiss = { openPicker = null },
    )
}

internal fun notificationSummary(prefs: NotificationPreferences): String {
    val enabledCount = listOf(
        prefs.planChangesEnabled,
        prefs.gradesEnabled,
        prefs.testsEnabled,
        prefs.mailEnabled,
        prefs.deadlinesEnabled,
    ).count { it }
    val base = "$enabledCount z 5 włączone"
    return if (prefs.quietHoursEnabled) {
        "$base, cisza ${prefs.quietHoursStart}–${prefs.quietHoursEnd}"
    } else {
        base
    }
}

private fun lessonReminderLabel(minutes: Int): String = if (minutes == 0) "Wył." else "$minutes min"

private fun hourLabel(hour: Int): String = "${hour.toString().padStart(2, '0')}:00"
