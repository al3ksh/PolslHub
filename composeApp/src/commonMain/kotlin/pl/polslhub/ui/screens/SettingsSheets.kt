package pl.polslhub.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.OverlayModalBottomSheet
import pl.polslhub.ui.theme.LocalPolslColors

internal data class SettingsActionSpec(
    val label: String,
    val icon: ImageVector,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Shared overlay for picking one option from a list (bottom sheet on phone, [GlassDialog] on desktop).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> SettingsOptionSheet(
    visible: Boolean,
    isWide: Boolean,
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null,
) {
    val colors = LocalPolslColors.current
    if (isWide) {
        GlassDialog(
            visible = visible,
            onDismissRequest = onDismiss,
            title = title,
            subtitle = subtitle,
        ) {
            Column {
                options.forEach { (value, label) ->
                    SettingsActionLinkRow(
                        text = label,
                        isSelected = value == selected,
                        useRegularWeight = true,
                        onClick = {
                            onSelect(value)
                            onDismiss()
                        },
                    )
                }
            }
        }
    } else if (visible) {
        OverlayModalBottomSheet(onDismissRequest = onDismiss) {
            SettingsSheetHeader(title = title, subtitle = subtitle, titleColor = colors.textPrimary, subtitleColor = colors.textSecondary)
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 14.dp)) {
                options.forEach { (value, label) ->
                    SettingsActionLinkRow(
                        text = label,
                        isSelected = value == selected,
                        useRegularWeight = true,
                        onClick = {
                            onSelect(value)
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

/**
 * Shared overlay for per-item actions (bottom sheet on phone, [GlassDialog] on desktop).
 * Retains the last non-null content while animating out on desktop.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsItemActionsSheet(
    visible: Boolean,
    isWide: Boolean,
    title: String,
    subtitle: String?,
    actions: List<SettingsActionSpec>,
    onDismiss: () -> Unit,
) {
    val colors = LocalPolslColors.current
    var retained by remember { mutableStateOf(Triple(title, subtitle, actions)) }
    if (visible) retained = Triple(title, subtitle, actions)
    val (shownTitle, shownSubtitle, shownActions) = retained

    if (isWide) {
        GlassDialog(
            visible = visible,
            onDismissRequest = onDismiss,
            title = shownTitle,
            subtitle = shownSubtitle,
        ) {
            Column {
                shownActions.forEach { action ->
                    SettingsActionLinkRow(
                        text = action.label,
                        icon = action.icon,
                        isDestructive = action.isDestructive,
                        onClick = {
                            onDismiss()
                            action.onClick()
                        },
                    )
                }
            }
        }
    } else if (visible) {
        OverlayModalBottomSheet(onDismissRequest = onDismiss) {
            SettingsSheetHeader(
                title = shownTitle,
                subtitle = shownSubtitle,
                titleColor = colors.textPrimary,
                subtitleColor = colors.textSecondary,
            )
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 14.dp)) {
                shownActions.forEach { action ->
                    SettingsActionLinkRow(
                        text = action.label,
                        icon = action.icon,
                        isDestructive = action.isDestructive,
                        onClick = {
                            onDismiss()
                            action.onClick()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSheetHeader(
    title: String,
    subtitle: String?,
    titleColor: Color,
    subtitleColor: Color,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                color = titleColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = subtitleColor,
                    fontSize = 13.sp,
                ),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
