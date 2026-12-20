package pl.polslhub.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import pl.polslhub.app.ThemePreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.chrisbanes.haze.HazeState
import pl.polslhub.ui.theme.LocalBackdropHazeState
import pl.polslhub.ui.theme.LocalCompactTopEndReserve
import pl.polslhub.ui.theme.LocalPolslColors
import pl.polslhub.ui.theme.readableOn
import pl.polslhub.ui.theme.PolslShapes
import pl.polslhub.ui.theme.floatingGlassBevel
import pl.polslhub.ui.theme.floatingGlassSurface
import pl.polslhub.ui.theme.frostedGlass
import pl.polslhub.ui.theme.presetBackgroundColor

object ActiveTextFieldTracker {
    private var focusedFieldIds by mutableStateOf(emptySet<Int>())
    val isFocused: Boolean get() = focusedFieldIds.isNotEmpty()

    fun setFocused(id: Int, focused: Boolean) {
        focusedFieldIds = if (focused) focusedFieldIds + id else focusedFieldIds - id
    }
}

@Composable
private fun Modifier.trackTextFieldFocus(onFocusChange: (Boolean) -> Unit = {}): Modifier {
    val fieldId = remember { Any().hashCode() }
    DisposableEffect(fieldId) {
        onDispose {
            ActiveTextFieldTracker.setFocused(fieldId, false)
            onFocusChange(false)
        }
    }
    return this.onFocusChanged { state ->
        ActiveTextFieldTracker.setFocused(fieldId, state.isFocused)
        onFocusChange(state.isFocused)
    }
}

/**
 * Scrolls the enclosing scrollable container so the whole input (including its label and a small
 * bottom margin) stays visible above the software keyboard both on initial focus and while the IME
 * inset changes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.bringIntoViewOnFocusAndIme(isFocused: Boolean): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val imeBottomPx = with(density) { rememberOverlayWindowInsets().imeBottom.roundToPx() }
    val bottomBufferPx = with(density) { 12.dp.toPx() }
    LaunchedEffect(isFocused, imeBottomPx) {
        if (isFocused) {
            withFrameNanos { }
            val targetRect = if (fieldSize.width > 0 && fieldSize.height > 0) {
                Rect(0f, 0f, fieldSize.width.toFloat(), fieldSize.height.toFloat() + bottomBufferPx)
            } else {
                null
            }
            requester.bringIntoView(targetRect)
        }
    }
    return this
        .onSizeChanged { fieldSize = it }
        .bringIntoViewRequester(requester)
}

data class LessonTypeStyle(
    val color: Color,
    val shortBadge: String,
)

fun lessonStyleFor(classType: String?, isLight: Boolean = false): LessonTypeStyle {
    val norm = classType?.trim()?.lowercase().orEmpty()
    return when {
        norm.startsWith("wyk") -> LessonTypeStyle(
            color = if (isLight) Color(0xFF2563EB) else Color(0xFF3B9BFF),
            shortBadge = "W",
        )
        norm.startsWith("lab") -> LessonTypeStyle(
            color = if (isLight) Color(0xFF059669) else Color(0xFF2DD4A0),
            shortBadge = "Lab",
        )
        norm.startsWith("ćw") || norm.startsWith("cw") -> LessonTypeStyle(
            color = if (isLight) Color(0xFF7C3AED) else Color(0xFFA78BFA),
            shortBadge = "Ćw",
        )
        norm.startsWith("proj") -> LessonTypeStyle(
            color = if (isLight) Color(0xFFD97706) else Color(0xFFF59E0B),
            shortBadge = "Proj",
        )
        norm.startsWith("sem") || norm.startsWith("konw") -> LessonTypeStyle(
            color = if (isLight) Color(0xFF0891B2) else Color(0xFF22D3EE),
            shortBadge = if (norm.startsWith("konw")) "Konw" else "Sem",
        )
        norm.startsWith("egz") || norm.startsWith("kol") -> LessonTypeStyle(
            color = if (isLight) Color(0xFFE11D48) else Color(0xFFFB7185),
            shortBadge = if (norm.startsWith("kol")) "Kol" else "Egz",
        )
        else -> LessonTypeStyle(
            color = if (isLight) Color(0xFF3B82F6) else Color(0xFF60A5FA),
            shortBadge = classType?.trim()?.take(4)?.takeIf { it.isNotEmpty() } ?: "Zaj",
        )
    }
}

@Composable
fun Modifier.interactiveClick(
    enabled: Boolean = true,
    onClick: (() -> Unit)?,
): Modifier {
    if (onClick == null) return this
    val colors = LocalPolslColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    return this
        .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
        .hoverable(interactionSource = interactionSource, enabled = enabled)
        .then(if (hovered && enabled) Modifier.background(colors.hoverFill) else Modifier)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
}

@Composable
fun GlassGroupCard(
    modifier: Modifier = Modifier,
    shape: Shape = PolslShapes.Card,
    tint: Color? = null,
    hazeState: HazeState? = LocalBackdropHazeState.current,
    blurRadius: Dp = 24.dp,
    enableLiveBlur: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPolslColors.current
    val resolvedTint = tint ?: colors.surfaceGlass
    Column(
        modifier = modifier
            .frostedGlass(
                hazeState = hazeState,
                shape = shape,
                tint = resolvedTint,
                bevelBrush = colors.bevelBrush,
                blurRadius = blurRadius,
                enableLiveBlur = enableLiveBlur,
            )
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun FlatSettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .interactiveClick(enabled = enabled, onClick = onClick)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingContent != null) {
            leadingContent()
            Spacer(modifier = Modifier.width(14.dp))
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = leadingIconTint ?: colors.accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = if (enabled) colors.textPrimary else colors.textTertiary,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = trailing,
            )
        }
    }
}

@Composable
fun HairlineDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 0.dp,
) {
    val colors = LocalPolslColors.current
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent),
        thickness = 0.75.dp,
        color = colors.divider,
    )
}

@Composable
fun <T> SegmentedPillBar(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .frostedGlass(
                hazeState = LocalBackdropHazeState.current,
                shape = CircleShape,
                tint = colors.glassPillTint,
                bevelBrush = SolidColor(colors.textPrimary.copy(alpha = 0.10f)),
                blurRadius = 20.dp,
                sheen = false,
            )
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val selection by animateFloatAsState(
                targetValue = if (isSelected) 1f else 0f,
                animationSpec = tween(180),
                label = "segmentSelection",
            )
            val activeBg = (
                when {
                    colors.isLight -> colors.accent
                    colors.preset == ThemePreset.GRAPHITE -> Color.White.copy(alpha = 0.16f)
                    else -> colors.glassActivePillTint
                }
                ).let { it.copy(alpha = it.alpha * selection) }
            val activeText = if (colors.isLight) {
                readableOn(colors.accent)
            } else {
                colors.textPrimary
            }
            val darkSelectionBevel = remember(colors.isLight, colors.textPrimary, selection) {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.24f * selection),
                        Color.White.copy(alpha = 0.08f * selection),
                        Color.White.copy(alpha = 0.14f * selection),
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .then(
                        if (selection > 0f) {
                            Modifier
                                .background(activeBg, CircleShape)
                                .then(
                                    if (!colors.isLight) {
                                        Modifier.border(
                                            0.75.dp,
                                            darkSelectionBevel,
                                            CircleShape,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                        } else {
                            Modifier
                        },
                    )
                    .interactiveClick {
                        if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(value)
                    }
                    .padding(
                        horizontal = if (compact) 11.dp else 14.dp,
                        vertical = if (compact) 6.dp else 7.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (compact) 12.sp else 13.sp,
                        color = if (isSelected) activeText else colors.textSecondary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = PolslShapes.Card,
    tint: Color? = null,
    hazeState: HazeState? = LocalBackdropHazeState.current,
    blurRadius: Dp = 24.dp,
    enableLiveBlur: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPolslColors.current
    val resolvedTint = tint ?: colors.surfaceGlass
    val baseModifier = modifier.frostedGlass(
        hazeState = hazeState,
        shape = shape,
        tint = resolvedTint,
        bevelBrush = colors.bevelBrush,
        blurRadius = blurRadius,
        enableLiveBlur = enableLiveBlur,
    )
    Column(
        modifier = baseModifier
            .interactiveClick(enabled = onClick != null, onClick = onClick)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    strongBorder: Boolean = false,
    hazeState: HazeState? = LocalBackdropHazeState.current,
    blurRadius: Dp = 22.dp,
    enableLiveBlur: Boolean = false,
    backgroundColor: Color = Color.Transparent,
    contentPadding: PaddingValues = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalPolslColors.current
    val resolvedTint = tint ?: colors.glassPillTint
    Row(
        modifier = modifier
            .frostedGlass(
                hazeState = hazeState,
                shape = PolslShapes.Pill,
                tint = resolvedTint,
                bevelBrush = if (enableLiveBlur) {
                    if (strongBorder) colors.strongBevelBrush else colors.bevelBrush
                } else {
                    // Non-live (inside sheets/cards): clean flat hairline instead of a gradient bevel.
                    SolidColor(colors.textPrimary.copy(alpha = if (strongBorder) 0.16f else 0.10f))
                },
                blurRadius = blurRadius,
                enableLiveBlur = enableLiveBlur,
                backgroundColor = backgroundColor,
                sheen = false,
            )
            .interactiveClick(enabled = onClick != null, onClick = onClick)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    tint: Color? = null,
    hazeState: HazeState? = LocalBackdropHazeState.current,
    enableLiveBlur: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    val resolvedTint = tint ?: colors.glassPillTint
    Box(
        modifier = modifier
            .size(size)
            .floatingGlassSurface(
                colors = colors,
                hazeState = hazeState,
                shape = CircleShape,
                enableLiveBlur = enableLiveBlur,
                fallbackTint = resolvedTint,
                // Haze only samples inside the effect bounds, so a 28dp radius on a ~34dp circle
                // averages everything into a flat fill (looks solid). Scale the radius to the button.
                blurRadius = (size.value * 0.28f).coerceIn(6f, 28f).dp,
                liveBlurTintAlpha = if (colors.isLight) 0.34f else 0.26f,
            )
            .interactiveClick(enabled = enabled && !isLoading) {
                focusManager.clearFocus(force = true)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = colors.textPrimary,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) colors.textPrimary else colors.textTertiary,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
fun GlassBadge(
    text: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    textColor: Color? = null,
    icon: ImageVector? = null,
) {
    val colors = LocalPolslColors.current
    val bg = backgroundColor ?: colors.glassSubtleTint
    val fg = textColor ?: colors.textPrimary
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg, CircleShape)
            .border(0.75.dp, colors.textPrimary.copy(alpha = 0.10f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                color = fg,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GlassHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp + pl.polslhub.ui.theme.LocalCompactTopStartReserve.current, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (eyebrow.isNotBlank()) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.textTertiary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge.copy(color = colors.textPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Row(
            modifier = Modifier.padding(end = LocalCompactTopEndReserve.current),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = trailing,
        )
    }
}

@Composable
fun <T> GlassSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedPillBar(
        options = options,
        selected = selected,
        onSelect = onSelect,
        modifier = modifier,
    )
}

@Composable
fun GlassFinderField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions: KeyboardActions? = null,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val resolvedActions = keyboardActions ?: KeyboardActions(
        onSearch = { focusManager.clearFocus(force = true) },
        onDone = { focusManager.clearFocus(force = true) },
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewOnFocusAndIme(isFocused)
            .frostedGlass(
                hazeState = LocalBackdropHazeState.current,
                shape = CircleShape,
                tint = colors.surfaceCard,
                bevelBrush = colors.bevelBrush,
                blurRadius = 24.dp,
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(19.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge.copy(color = colors.textTertiary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = keyboardOptions,
                keyboardActions = resolvedActions,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .trackTextFieldFocus { isFocused = it },
            )
        }
        if (query.isNotEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Wyczyść",
                tint = colors.textSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .focusProperties { canFocus = false }
                    .interactiveClick { onQueryChange("") },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester? = null,
) {
    val colors = LocalPolslColors.current
    var isFocused by remember { mutableStateOf(false) }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val caretRequester = remember { BringIntoViewRequester() }
    val imeBottomPx = with(LocalDensity.current) { rememberOverlayWindowInsets().imeBottom.roundToPx() }
    val lineBufferPx = with(LocalDensity.current) { 16.dp.toPx() }
    if (!singleLine) {
        // Multi-line body: keep the line being typed (the last one) visible above the keyboard.
        LaunchedEffect(isFocused, value, textLayout, imeBottomPx) {
            val layout = textLayout
            if (isFocused && layout != null && layout.lineCount > 0) {
                val last = layout.lineCount - 1
                caretRequester.bringIntoView(
                    Rect(0f, layout.getLineTop(last), 1f, layout.getLineBottom(last) + lineBufferPx),
                )
            }
        }
    }
    Column(modifier = modifier.fillMaxWidth().bringIntoViewOnFocusAndIme(isFocused)) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.inputFill)
                .border(1.dp, colors.inputBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textTertiary),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                minLines = minLines,
                maxLines = maxLines,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accent),
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                onTextLayout = { textLayout = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .bringIntoViewRequester(caretRequester)
                    .trackTextFieldFocus { isFocused = it },
            )
        }
    }
}

@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    title: String,
    subtitle: String? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = GlassDialog(
    visible = true,
    onDismissRequest = onDismissRequest,
    title = title,
    subtitle = subtitle,
    footer = footer,
    content = content,
)

/**
 * Frosted dialog window with fade and subtle scale transitions on both open and close.
 * Pass [visible] instead of conditionally omitting the call so the exit animation can finish
 * before the dialog leaves composition.
 *
 * The card respects status bar and IME insets (shrinking to fit above the soft keyboard), keeps
 * its header (and optional [footer]) pinned, and scrolls [content] vertically when constrained.
 */
@Composable
fun GlassDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    subtitle: String? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPolslColors.current
    val focusManager = LocalFocusManager.current
    val anim = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(visible) }
    if (visible) shown = true
    LaunchedEffect(visible) {
        if (visible) {
            anim.animateTo(1f, tween(durationMillis = 180, easing = FastOutSlowInEasing))
        } else if (shown) {
            anim.animateTo(0f, tween(durationMillis = 150, easing = FastOutSlowInEasing))
            shown = false
        }
    }
    if (!shown) return
    TrackActiveOverlay()

    val dismissSafely = {
        if (visible) {
            focusManager.clearFocus(force = true)
            onDismissRequest()
        }
    }
    val blurActive = rememberOverlayBlur()
    val bodyScrollState = rememberScrollState()
    Dialog(
        onDismissRequest = dismissSafely,
        properties = platformOverlayDialogProperties(),
    ) {
        ConfigureOverlayDialogWindow()
        // Read insets inside the Dialog window composition so Android uses the dialog window's own IME insets.
        val overlayInsets = rememberOverlayWindowInsets()
        val imeAboveNav = (overlayInsets.imeBottom - overlayInsets.navBottom).coerceAtLeast(0.dp)
        val verticalMargin = (24.dp - imeAboveNav * 0.25f).coerceIn(12.dp, 24.dp)
        AnimatedOverlayWindowDim(blurActive = blurActive, alpha = { anim.value })
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { dismissSafely() } }
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = overlayInsets.statusTop + verticalMargin,
                    bottom = overlayInsets.bottomClearance + verticalMargin,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val progress = anim.value
                        val s = 0.95f + 0.05f * progress
                        scaleX = s
                        scaleY = s
                    }
                    .overlayCard(PolslShapes.Dialog, alpha = { anim.value })
                    .border(1.dp, colors.strongBevelBrush, PolslShapes.Dialog)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(horizontal = 22.dp, vertical = 20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium.copy(color = colors.textPrimary),
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.glassSubtleTint)
                            .border(0.75.dp, colors.borderTop, CircleShape)
                            .focusProperties { canFocus = false }
                            .interactiveClick(onClick = dismissSafely),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Zamknij",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(if (bodyScrollState.canScrollBackward) colors.borderTop else Color.Transparent),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(bodyScrollState),
                    content = content,
                )
                if (footer != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(if (bodyScrollState.canScrollForward) colors.borderTop else Color.Transparent),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        content = footer,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedOverlayWindowDim(blurActive: Boolean, alpha: () -> Float) {
    val target = if (blurActive) 0.2f else 0.6f
    OverlayWindowDim(target * alpha())
}

@Composable
fun GlassActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    accent: Color? = null,
    compact: Boolean = false,
) {
    val colors = LocalPolslColors.current
    val isPrimary = enabled && accent != null
    val cardBackdrop = remember(colors.preset, colors.surfaceCard) {
        colors.surfaceCard.compositeOver(presetBackgroundColor(colors.preset))
    }
    val fill = when {
        !enabled -> colors.glassSubtleTint
        accent != null -> accent
        else -> colors.glassSubtleTint
    }
    val fg = when {
        !enabled -> colors.textTertiary
        // Evaluate contrast against the composited fill (handles both solid and translucent accents, e.g. Graphite).
        accent != null -> readableOn(accent, backdrop = cardBackdrop)
        else -> colors.textPrimary
    }
    // Flat style: solid/translucent fill + clean hairline (no gradient sheen or bevel).
    val borderColor = when {
        isPrimary -> if (fg == Color.White) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
        else -> colors.textPrimary.copy(alpha = 0.10f)
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(fill, CircleShape)
            .border(0.85.dp, borderColor, CircleShape)
            .interactiveClick(enabled = enabled && !isLoading, onClick = onClick)
            .padding(
                horizontal = if (compact) 14.dp else 17.dp,
                vertical = if (compact) 8.dp else 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                color = fg,
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(7.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(7.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                color = fg,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
        )
    }
}

private data class GearClockPalette(
    val bg: Color,
    val fg: Color,
    val pivot: Color,
    val border: Color? = null,
)

private fun gearClockPaletteFor(preset: ThemePreset): GearClockPalette = when (preset) {
    ThemePreset.LIGHT -> GearClockPalette(
        bg = Color(0xFF1D4ED8),
        fg = Color.White,
        pivot = Color(0xFFF59E0B),
    )
    ThemePreset.LIGHT_PEACH -> GearClockPalette(
        bg = Color(0xFFEA580C),
        fg = Color(0xFFFFFBF7),
        pivot = Color(0xFFFDE047),
    )
    ThemePreset.LIGHT_MINT -> GearClockPalette(
        bg = Color(0xFF059669),
        fg = Color(0xFFF7FCFA),
        pivot = Color(0xFFFCD34D),
    )
    ThemePreset.LIGHT_LAVENDER -> GearClockPalette(
        bg = Color(0xFF7C3AED),
        fg = Color(0xFFFAF8FF),
        pivot = Color(0xFFFDE047),
    )
    ThemePreset.LIGHT_PAPER -> GearClockPalette(
        bg = Color(0xFFB45309),
        fg = Color(0xFFFFFDF8),
        pivot = Color(0xFFFDE68A),
    )
    ThemePreset.OBSIDIAN -> GearClockPalette(
        bg = Color(0xFF121620),
        fg = Color(0xFFE2E8F0),
        pivot = Color(0xFF60A5FA),
        border = Color(0xFF2A3346),
    )
    ThemePreset.GRAPHITE -> GearClockPalette(
        bg = Color(0xFF202020),
        fg = Color(0xFFF4F4F5),
        pivot = Color(0xFFD4D4D8),
    )
    ThemePreset.MIDNIGHT -> GearClockPalette(
        bg = Color(0xFF0F2144),
        fg = Color(0xFFF1F5F9),
        pivot = Color(0xFF60A5FA),
    )
    ThemePreset.EMERALD -> GearClockPalette(
        bg = Color(0xFF0C2923),
        fg = Color(0xFFECFDF5),
        pivot = Color(0xFF34D399),
    )
    ThemePreset.AMETHYST -> GearClockPalette(
        bg = Color(0xFF1D1138),
        fg = Color(0xFFF5F3FF),
        pivot = Color(0xFFA78BFA),
    )
}

/**
 * Crisp theme-adaptive 12-tooth gear-clock emblem for PolslHub (no official university logo).
 */
@Composable
fun PolslHubGeometricEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    preset: ThemePreset = LocalPolslColors.current.preset,
) {
    val palette = gearClockPaletteFor(preset)
    Canvas(modifier = modifier.size(size)) {
        val s = minOf(this.size.width, this.size.height)
        val cx = s * 0.5f
        val cy = s * 0.5f
        val corner = CornerRadius(s * 0.23f, s * 0.23f)

        // Flat squircle background
        drawRoundRect(
            color = palette.bg,
            size = Size(s, s),
            cornerRadius = corner,
        )
        palette.border?.let { borderColor ->
            val strokeW = (s * 0.028f).coerceAtLeast(1f)
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(strokeW * 0.5f, strokeW * 0.5f),
                size = Size(s - strokeW, s - strokeW),
                cornerRadius = corner,
                style = Stroke(width = strokeW),
            )
        }

        // 12-tooth engineering gear ring (EvenOdd outer gear + inner dial hole)
        val rOuter = s * 0.395f
        val rRoot = s * 0.335f
        val rInner = s * 0.255f
        val toothHalfAngle = 6.2
        val baseHalfAngle = 8.2
        val outerRect = Rect(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter)
        val rootRect = Rect(cx - rRoot, cy - rRoot, cx + rRoot, cy + rRoot)
        val innerRect = Rect(cx - rInner, cy - rInner, cx + rInner, cy + rInner)

        val gearPath = Path().apply {
            fillType = PathFillType.EvenOdd
            for (k in 0 until 12) {
                val centerDeg = -90.0 + k * 30.0
                val a1 = centerDeg - baseHalfAngle
                val a2 = centerDeg - toothHalfAngle
                val a3 = centerDeg + toothHalfAngle
                val a4 = centerDeg + baseHalfAngle

                val p1x = cx + (rRoot * cos(a1 * PI / 180.0)).toFloat()
                val p1y = cy + (rRoot * sin(a1 * PI / 180.0)).toFloat()
                if (k == 0) {
                    moveTo(p1x, p1y)
                } else {
                    arcTo(
                        rect = rootRect,
                        startAngleDegrees = (centerDeg - 30.0 + baseHalfAngle).toFloat(),
                        sweepAngleDegrees = (30.0 - 2.0 * baseHalfAngle).toFloat(),
                        forceMoveTo = false,
                    )
                }

                val p2x = cx + (rOuter * cos(a2 * PI / 180.0)).toFloat()
                val p2y = cy + (rOuter * sin(a2 * PI / 180.0)).toFloat()
                lineTo(p2x, p2y)

                arcTo(
                    rect = outerRect,
                    startAngleDegrees = a2.toFloat(),
                    sweepAngleDegrees = (a3 - a2).toFloat(),
                    forceMoveTo = false,
                )

                val p4x = cx + (rRoot * cos(a4 * PI / 180.0)).toFloat()
                val p4y = cy + (rRoot * sin(a4 * PI / 180.0)).toFloat()
                lineTo(p4x, p4y)
            }
            arcTo(
                rect = rootRect,
                startAngleDegrees = (-90.0 + 11 * 30.0 + baseHalfAngle).toFloat(),
                sweepAngleDegrees = (30.0 - 2.0 * baseHalfAngle).toFloat(),
                forceMoveTo = false,
            )
            close()
            addOval(innerRect)
        }
        drawPath(path = gearPath, color = palette.fg)

        // Subtle 60° pie wedge (90-minute block from 12 o'clock to 2 o'clock)
        val wedgePath = Path().apply {
            moveTo(cx, cy)
            lineTo(cx, cy - rInner)
            arcTo(
                rect = innerRect,
                startAngleDegrees = -90f,
                sweepAngleDegrees = 60f,
                forceMoveTo = false,
            )
            close()
        }
        drawPath(path = wedgePath, color = palette.fg.copy(alpha = 0.20f))

        // Crisp rounded clock hands (12 o'clock + ~2 o'clock)
        val handStroke = s * 0.044f
        drawLine(
            color = palette.fg,
            start = Offset(cx, cy),
            end = Offset(cx, cy - s * 0.165f),
            strokeWidth = handStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = palette.fg,
            start = Offset(cx, cy),
            end = Offset(cx + s * 0.135f, cy - s * 0.075f),
            strokeWidth = handStroke,
            cap = StrokeCap.Round,
        )

        // Solid accent circular pivot dot
        drawCircle(
            color = palette.pivot,
            radius = s * 0.042f,
            center = Offset(cx, cy),
        )
    }
}
