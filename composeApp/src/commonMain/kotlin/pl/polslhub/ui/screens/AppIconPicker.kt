package pl.polslhub.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.polslhub.platform.AppIconPlatform
import pl.polslhub.platform.AppIconVariant
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Text shown before the launcher icon is switched (the launcher may drop the old home-screen shortcut). */
internal const val APP_ICON_CHANGE_WARNING =
    "Po zmianie ikona może zniknąć z ekranu głównego — w razie potrzeby dodaj ją ponownie z listy aplikacji."

/**
 * "Ikona aplikacji" picker: a grid of icon previews, the selected one marked with an accent
 * ring. Where the platform may lose the home-screen shortcut (no tray = phone) a confirmation is shown
 * first; the change is applied on confirm. Renders nothing when [AppIconPlatform.isSupported] is false.
 */
@Composable
internal fun AppIconPickerRow(
    modifier: Modifier = Modifier,
    initialSelected: AppIconVariant = AppIconPlatform.current(),
    onChanged: () -> Unit = {},
) {
    if (!AppIconPlatform.isSupported) return
    var selected by remember { mutableStateOf(initialSelected) }
    var pending by remember { mutableStateOf<AppIconVariant?>(null) }
    val needsConfirm = !PlatformInfo.supportsTray

    fun commit(variant: AppIconVariant) {
        if (AppIconPlatform.apply(variant)) {
            selected = variant
            onChanged()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        val columns = if (maxWidth >= 430.dp) 6 else 3
        val rows = AppIconVariant.entries.chunked(columns)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { rowVariants ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    rowVariants.forEach { variant ->
                        AppIconChoice(
                            variant = variant,
                            selected = variant == selected,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (variant == selected) return@AppIconChoice
                                if (needsConfirm) pending = variant else commit(variant)
                            },
                        )
                    }
                    repeat((columns - rowVariants.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    var retainedPending by remember { mutableStateOf(pending) }
    if (pending != null) retainedPending = pending
    retainedPending?.let { variant ->
        GlassDialog(
            visible = pending != null,
            onDismissRequest = { pending = null },
            title = "Zmienić ikonę?",
            subtitle = "Ikona: ${variant.label}",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AppIconPreview(variant, size = 56.dp)
                Text(
                    text = APP_ICON_CHANGE_WARNING,
                    style = MaterialTheme.typography.bodyMedium.copy(color = LocalPolslColors.current.textSecondary),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassActionButton(
                    text = "Anuluj",
                    onClick = { pending = null },
                    modifier = Modifier.weight(1f),
                )
                GlassActionButton(
                    text = "Zmień",
                    accent = LocalPolslColors.current.accent,
                    onClick = {
                        if (pending != null) {
                            commit(variant)
                            pending = null
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AppIconChoice(
    variant: AppIconVariant,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalPolslColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .interactiveClick(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 6.dp),
    ) {
        AppIconPreview(
            variant = variant,
            size = 56.dp,
            modifier = Modifier.then(
                if (selected) {
                    Modifier.border(2.5.dp, colors.accent, RoundedCornerShape(16.dp))
                } else {
                    Modifier.border(0.75.dp, colors.divider, RoundedCornerShape(16.dp))
                },
            ),
        )
        Text(
            text = variant.label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) colors.textPrimary else colors.textSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** The launcher icon drawn from [AppIconVariant] colours (rounded square, gear, clock hands, pivot dot). */
@Composable
internal fun AppIconPreview(variant: AppIconVariant, size: Dp, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.27f)),
    ) {
        drawAppIcon(variant)
    }
}

private fun DrawScope.drawAppIcon(variant: AppIconVariant) {
    val bg = Color(variant.background)
    val gear = Color(variant.gear)
    val pivot = Color(variant.pivot)
    val s = size.minDimension
    val c = Offset(s / 2f, s / 2f)
    drawRect(color = bg, size = Size(s, s))

    val rOuter = s * 0.395f
    val rRoot = s * 0.335f
    val rInner = s * 0.255f
    val toothHalf = 6.2
    val baseHalf = 8.2
    val path = Path().apply { fillType = PathFillType.EvenOdd }
    for (k in 0 until 12) {
        val centre = -90.0 + k * 30.0
        val angles = listOf(centre - baseHalf to rRoot, centre - toothHalf to rOuter, centre + toothHalf to rOuter, centre + baseHalf to rRoot)
        angles.forEachIndexed { i, (deg, r) ->
            val x = c.x + (r * cos(deg * PI / 180.0)).toFloat()
            val y = c.y + (r * sin(deg * PI / 180.0)).toFloat()
            if (k == 0 && i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
    }
    path.close()
    path.addOval(androidx.compose.ui.geometry.Rect(c, rInner))
    drawPath(path, gear)

    val stroke = Stroke(width = s * 0.032f, cap = StrokeCap.Round)
    drawLine(gear, c, Offset(c.x, c.y - s * 0.12f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    drawLine(gear, c, Offset(c.x + s * 0.095f, c.y - s * 0.055f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    drawCircle(pivot, radius = s * 0.036f, center = c)
}
