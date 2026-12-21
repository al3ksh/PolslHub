package pl.polslhub

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.window.Window
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import pl.polslhub.app.ThemeAccent
import pl.polslhub.app.ThemePreset
import pl.polslhub.platform.AppIconPlatform
import pl.polslhub.platform.InAppNotification
import pl.polslhub.platform.NotificationChannelKind
import pl.polslhub.platform.loadDesktopIconImage
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.PolslColors
import pl.polslhub.ui.theme.PolslHubTheme
import java.awt.GraphicsEnvironment
import java.awt.Rectangle

/*
 * Desktop-only toast overlay drawn by PolslHub itself instead of the OS tray balloon
 * (which Windows attributes to "OpenJDK Platform binary" and which can't be animated or themed).
 * It is a small undecorated, transparent, always-on-top utility window (no taskbar entry).
 */

private const val SHADOW_PAD = 14
private const val TOAST_WIDTH = 380
private const val TOAST_HEIGHT = 112
private const val TOAST_VISIBLE_MS = 6_500L

/** Logical (DPI-scaled) work area of the primary screen, i.e. without the taskbar. */
private fun workArea(): Rectangle = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds

private fun overlayWindow(focusable: Boolean, bounds: Rectangle): ComposeWindow =
    ComposeWindow().apply {
        type = java.awt.Window.Type.UTILITY
        isUndecorated = true
        isTransparent = true
        isAlwaysOnTop = true
        isResizable = false
        focusableWindowState = focusable
        isAutoRequestFocus = focusable
        title = "PolslHub"
        setBounds(bounds)
    }

/** Solid version of the dialog surface: the overlay windows have nothing behind them to blur. */
private fun PolslColors.overlaySurface(background: Color): Color = dialogSurface.compositeOver(background).copy(alpha = 0.97f)

/**
 * Shows queued notifications one at a time in the bottom-right corner: slides in, stays for
 * [TOAST_VISIBLE_MS] (paused while hovered), slides out. Clicking it opens the app.
 */
@Composable
fun DesktopToastHost(
    queue: SnapshotStateList<InAppNotification>,
    preset: ThemePreset,
    accent: ThemeAccent = ThemeAccent.BLUE,
    onOpen: (InAppNotification) -> Unit,
) {
    var shown by remember { mutableStateOf<InAppNotification?>(null) }
    var dismissRequested by remember { mutableStateOf(false) }
    var hovered by remember { mutableStateOf(false) }
    val visibility = remember { MutableTransitionState(false) }

    LaunchedEffect(queue) {
        while (true) {
            val next = snapshotFlow { queue.firstOrNull() }.filterNotNull().first()
            dismissRequested = false
            shown = next
            visibility.targetState = true
            var remaining = TOAST_VISIBLE_MS
            while (remaining > 0 && !dismissRequested) {
                delay(100)
                if (!hovered) remaining -= 100
            }
            visibility.targetState = false
            snapshotFlow { visibility.isIdle && !visibility.currentState }.first { it }
            queue.remove(next)
            if (queue.isEmpty()) shown = null
        }
    }

    val toast = shown ?: return
    val area = remember { workArea() }
    val bounds = remember(area) {
        val w = TOAST_WIDTH + SHADOW_PAD * 2
        val h = TOAST_HEIGHT + SHADOW_PAD * 2
        Rectangle(area.x + area.width - w - 6, area.y + area.height - h - 6, w, h)
    }
    Window(
        create = { overlayWindow(focusable = false, bounds = bounds) },
        dispose = { it.dispose() },
    ) {
        PolslHubTheme(preset = preset, backdropHazeState = null, chromeHazeState = null, accent = accent) {
            Box(Modifier.fillMaxSize().padding(SHADOW_PAD.dp), contentAlignment = Alignment.CenterEnd) {
                AnimatedVisibility(
                    visibleState = visibility,
                    enter = slideInHorizontally(tween(320)) { it + SHADOW_PAD * 2 } + fadeIn(tween(220)),
                    exit = slideOutHorizontally(tween(260)) { it + SHADOW_PAD * 2 } + fadeOut(tween(200)),
                ) {
                    ToastCard(
                        toast = toast,
                        preset = preset,
                        onHoverChange = { hovered = it },
                        onClick = {
                            onOpen(toast)
                            dismissRequested = true
                        },
                        onClose = { dismissRequested = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun ToastCard(
    toast: InAppNotification,
    preset: ThemePreset,
    onHoverChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val shape = RoundedCornerShape(20.dp)
    val interaction = remember { MutableInteractionSource() }
    val isHovered by interaction.collectIsHoveredAsState()
    val latestHover by rememberUpdatedState(onHoverChange)
    LaunchedEffect(isHovered) { latestHover(isHovered) }
    val iconVariant by AppIconPlatform.selectedState
    val appIcon = remember(iconVariant) { loadDesktopIconImage(iconVariant, tray = true).toComposeImageBitmap() }
    val surface = colors.overlaySurface(MaterialTheme.colorScheme.background)

    Row(
        modifier = Modifier
            .width(TOAST_WIDTH.dp)
            .height(TOAST_HEIGHT.dp)
            .shadow(14.dp, shape)
            .clip(shape)
            .background(surface)
            .border(0.75.dp, colors.borderTop, shape)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.size(40.dp)) {
            Image(bitmap = appIcon, contentDescription = null, modifier = Modifier.size(40.dp))
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .border(1.5.dp, surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(channelIcon(toast.channel), null, tint = colors.onAccent, modifier = Modifier.size(12.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "PolslHub · ${channelLabel(toast.channel)}",
                color = colors.textTertiary,
                fontSize = 11.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = toast.title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = toast.body,
                color = colors.textSecondary,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Zamknij",
                tint = colors.textSecondary.copy(alpha = if (isHovered) 1f else 0.5f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

private fun channelIcon(channel: NotificationChannelKind): ImageVector = when (channel) {
    NotificationChannelKind.PLAN_CHANGES -> Icons.Outlined.EventNote
    NotificationChannelKind.GRADES -> Icons.Outlined.School
    NotificationChannelKind.DEADLINES -> Icons.Outlined.NotificationsActive
    NotificationChannelKind.MAIL -> Icons.Outlined.Mail
    NotificationChannelKind.LESSONS -> Icons.Outlined.Schedule
    NotificationChannelKind.TESTS -> Icons.Outlined.School
}

private fun channelLabel(channel: NotificationChannelKind): String = when (channel) {
    NotificationChannelKind.PLAN_CHANGES -> "Plan"
    NotificationChannelKind.GRADES -> "Oceny"
    NotificationChannelKind.DEADLINES -> "Terminy"
    NotificationChannelKind.MAIL -> "Poczta"
    NotificationChannelKind.LESSONS -> "Zajęcia"
    NotificationChannelKind.TESTS -> "Sprawdziany"
}
