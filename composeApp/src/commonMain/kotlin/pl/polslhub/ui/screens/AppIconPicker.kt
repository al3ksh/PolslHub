package pl.polslhub.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.polslhub.platform.AppIconPlatform
import pl.polslhub.platform.AppIconVariant
import pl.polslhub.platform.PlatformInfo
import pl.polslhub.ui.components.GlassActionButton
import pl.polslhub.ui.components.GlassDialog
import pl.polslhub.ui.components.POLSL_GEAR_PATH_DATA
import pl.polslhub.ui.components.interactiveClick
import pl.polslhub.ui.theme.LocalPolslColors

/** Text shown before the launcher icon is switched (the launcher may drop the old home-screen shortcut). */
internal const val APP_ICON_CHANGE_WARNING =
    "Po zmianie ikona może zniknąć z ekranu głównego — w razie potrzeby dodaj ją ponownie z listy aplikacji."

private val cachedIconGearPath: Path by lazy {
    PathParser().parsePathString(POLSL_GEAR_PATH_DATA).toPath().apply {
        fillType = PathFillType.EvenOdd
    }
}

/**
 * "Ikona aplikacji" picker: the four selectable icons in one row (Czarna, Biała, Klasyczna, Ciemna).
 * Where the platform may lose the home-screen shortcut (no tray = phone) a confirmation is shown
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

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppIconVariant.entries.forEach { variant ->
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
        Box(
            modifier = Modifier
                .then(
                    if (selected) {
                        Modifier.border(2.dp, colors.accent, RoundedCornerShape(19.dp))
                    } else {
                        Modifier
                    },
                )
                .padding(3.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppIconPreview(variant = variant, size = 58.dp)
        }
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

/** Launcher icon preview drawn with the exact geometry of `res/drawable/ic_launcher_monochrome.xml`. */
@Composable
internal fun AppIconPreview(variant: AppIconVariant, size: Dp, modifier: Modifier = Modifier) {
    val colors = LocalPolslColors.current
    val shape = RoundedCornerShape(size * 0.27f)
    val needsEdge = (!colors.isLight && (variant == AppIconVariant.DEFAULT || variant == AppIconVariant.DARK)) ||
        (colors.isLight && variant == AppIconVariant.WHITE)
    Canvas(
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(
                if (needsEdge) {
                    Modifier.border(
                        width = 1.dp,
                        color = if (colors.isLight) Color(0xFF0F172A).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.14f),
                        shape = shape,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        drawAppIcon(variant)
    }
}

private fun DrawScope.drawAppIcon(variant: AppIconVariant) {
    val bg = Color(variant.background)
    val gear = Color(variant.gear)
    val pivot = variant.pivot?.let(::Color)
    val s = size.minDimension
    drawRect(color = bg, size = Size(s, s))

    // Map viewport [18..90] (72 units centered at 54,54) to the preview square.
    val viewSpan = 72f
    val scale = s / viewSpan
    val originOffset = 54f - viewSpan / 2f
    with(drawContext.canvas) {
        save()
        scale(scale, scale)
        translate(-originOffset, -originOffset)
        drawPath(path = cachedIconGearPath, color = gear)

        if (pivot != null) {
            val rInner = 19.38f
            val innerRect = Rect(54f - rInner, 54f - rInner, 54f + rInner, 54f + rInner)
            val wedge = Path().apply {
                moveTo(54f, 54f)
                lineTo(54f, 54f - rInner)
                arcTo(innerRect, startAngleDegrees = -90f, sweepAngleDegrees = 60f, forceMoveTo = false)
                close()
            }
            drawPath(wedge, color = gear.copy(alpha = 0.20f))
        }

        drawLine(
            color = gear,
            start = Offset(54f, 54f),
            end = Offset(54f, 41.46f),
            strokeWidth = 3.344f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = gear,
            start = Offset(54f, 54f),
            end = Offset(64.26f, 48.30f),
            strokeWidth = 3.344f,
            cap = StrokeCap.Round,
        )

        if (pivot != null) {
            drawCircle(color = pivot, radius = 3.192f, center = Offset(54f, 54f))
        }
        restore()
    }
}
