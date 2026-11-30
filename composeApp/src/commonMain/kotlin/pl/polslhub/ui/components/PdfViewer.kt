package pl.polslhub.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.polslhub.platform.PdfDocument
import pl.polslhub.platform.openPdfDocument
import pl.polslhub.ui.PdfViewerFile
import pl.polslhub.ui.theme.LocalPolslColors
import kotlin.math.roundToInt

private const val MIN_ZOOM = 0.5f
private const val MAX_ZOOM = 4f

/**
 * Full-window PDF viewer: lazily rendered pages, zoom (buttons, Ctrl+wheel, Ctrl +/-, pinch),
 * Esc/back to close, and a button to save the file to disk.
 */
@Composable
fun PdfViewerDialog(
    file: PdfViewerFile,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        PdfViewerContent(file = file, onClose = onClose, onSave = onSave)
    }
}

@Composable
private fun PdfViewerContent(
    file: PdfViewerFile,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = LocalPolslColors.current
    val docResult by produceState<Result<PdfDocument>?>(initialValue = null, file) {
        value = withContext(Dispatchers.Default) { runCatching { openPdfDocument(file.bytes) } }
    }
    val document = docResult?.getOrNull()
    DisposableEffect(document) {
        onDispose {
            // close() waits for an in-flight render, so keep it off the UI thread.
            document?.let { doc -> CoroutineScope(Dispatchers.Default).launch { doc.close() } }
        }
    }

    var zoom by remember { mutableFloatStateOf(1f) }
    fun zoomBy(factor: Float) {
        zoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
    }
    val listState = rememberLazyListState()
    val currentPage by remember { derivedStateOf { listState.firstVisibleItemIndex + 1 } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (colors.isLight) Color(0xFFE9EBF0) else Color(0xFF0E1016))
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    event.key == Key.Escape -> { onClose(); true }
                    event.isCtrlPressed && (event.key == Key.Equals || event.key == Key.Plus || event.key == Key.NumPadAdd) -> {
                        zoomBy(1.2f); true
                    }
                    event.isCtrlPressed && (event.key == Key.Minus || event.key == Key.NumPadSubtract) -> {
                        zoomBy(1 / 1.2f); true
                    }
                    event.isCtrlPressed && event.key == Key.Zero -> { zoom = 1f; true }
                    else -> false
                }
            },
    ) {
        PdfTopBar(
            fileName = file.fileName,
            pageLabel = document?.let { "Strona $currentPage z ${it.pageCount}" }
                ?: if (docResult?.isFailure == true) "Nie udało się otworzyć" else "Otwieram…",
            zoom = zoom,
            onZoomIn = { zoomBy(1.2f) },
            onZoomOut = { zoomBy(1 / 1.2f) },
            onResetZoom = { zoom = 1f },
            onSave = onSave,
            onClose = onClose,
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Scroll && event.keyboardModifiers.isCtrlPressed) {
                                val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                if (dy != 0f) zoomBy(if (dy < 0f) 1.1f else 1 / 1.1f)
                                event.changes.forEach { it.consume() }
                            } else if (event.changes.count { it.pressed } >= 2) {
                                val change = event.calculateZoom()
                                if (change != 1f) {
                                    zoomBy(change)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            val basePageWidth = (maxWidth - 32.dp).coerceAtMost(860.dp).coerceAtLeast(200.dp)
            val pageWidth = basePageWidth * zoom
            when {
                docResult == null -> PdfLoadingSkeleton(pageWidth = basePageWidth)
                document == null -> PdfErrorState(onSave = onSave)
                else -> {
                    val renderZoom = rememberSettledZoom(zoom)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(rememberScrollState()),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.width(pageWidth + 32.dp).fillMaxHeight(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(count = document.pageCount, key = { it }) { index ->
                                PdfPage(
                                    document = document,
                                    index = index,
                                    pageWidth = pageWidth,
                                    renderWidth = basePageWidth * renderZoom,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Follows [zoom] but only after it stops changing, so pinching doesn't re-render every frame. */
@Composable
private fun rememberSettledZoom(zoom: Float): Float {
    var settled by remember { mutableFloatStateOf(zoom) }
    LaunchedEffect(zoom) {
        delay(220)
        settled = zoom
    }
    return settled
}

@Composable
private fun PdfPage(
    document: PdfDocument,
    index: Int,
    pageWidth: Dp,
    renderWidth: Dp,
) {
    val density = LocalDensity.current
    val aspect = remember(document, index) { document.pageAspectRatio(index) }
    // Round to 128px buckets so tiny zoom differences reuse the bitmap we already have.
    val targetPx = with(density) { ((renderWidth.toPx() / 128f).roundToInt().coerceAtLeast(1) * 128) }
    var bitmap by remember(document, index) { mutableStateOf<ImageBitmap?>(null) }
    var renderedPx by remember(document, index) { mutableStateOf(0) }
    LaunchedEffect(document, index, targetPx) {
        if (renderedPx == targetPx) return@LaunchedEffect
        runCatching { document.renderPage(index, targetPx) }.onSuccess {
            bitmap = it
            renderedPx = targetPx
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = tween(220),
        label = "pdfPageFade",
    )
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .width(pageWidth)
            .aspectRatio(1f / aspect)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Color.White),
    ) {
        if (alpha < 1f) {
            Box(modifier = Modifier.fillMaxSize().shimmer())
        }
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = "Strona ${index + 1}",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha },
            )
        }
    }
}

@Composable
private fun PdfTopBar(
    fileName: String,
    pageLabel: String,
    zoom: Float,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onResetZoom: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalPolslColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.dialogSurface.copy(alpha = 1f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassIconButton(icon = Icons.Outlined.Close, contentDescription = "Zamknij podgląd", onClick = onClose, size = 36.dp)
        Icon(
            imageVector = Icons.Outlined.PictureAsPdf,
            contentDescription = null,
            tint = colors.accentCoral,
            modifier = Modifier.padding(start = 4.dp).size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = fileName,
                style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pageLabel,
                style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary),
                maxLines = 1,
            )
        }
        GlassIconButton(icon = Icons.Outlined.ZoomOut, contentDescription = "Pomniejsz", onClick = onZoomOut, size = 36.dp)
        Text(
            text = "${(zoom * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold),
            modifier = Modifier
                .widthIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .interactiveClick(onClick = onResetZoom)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            maxLines = 1,
        )
        GlassIconButton(icon = Icons.Outlined.ZoomIn, contentDescription = "Powiększ", onClick = onZoomIn, size = 36.dp)
        GlassIconButton(icon = Icons.Outlined.FileDownload, contentDescription = "Zapisz plik", onClick = onSave, size = 36.dp)
    }
}

@Composable
private fun PdfLoadingSkeleton(pageWidth: Dp) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        repeat(2) {
            SkeletonBlock(
                modifier = Modifier.width(pageWidth).aspectRatio(1f / 1.4142f),
                shape = RoundedCornerShape(6.dp),
            )
        }
    }
}

@Composable
private fun PdfErrorState(onSave: () -> Unit) {
    val colors = LocalPolslColors.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Text(
                text = "Nie udało się wyświetlić tego PDF-a w aplikacji.",
                style = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
            )
            GlassActionButton(text = "Zapisz i otwórz zewnętrznie", icon = Icons.Outlined.FileDownload, onClick = onSave)
        }
    }
}

