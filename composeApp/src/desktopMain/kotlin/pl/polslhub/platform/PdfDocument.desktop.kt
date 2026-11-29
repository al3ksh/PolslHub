package pl.polslhub.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer

actual fun openPdfDocument(bytes: ByteArray): PdfDocument = DesktopPdfDocument(Loader.loadPDF(bytes))

private class DesktopPdfDocument(private val document: PDDocument) : PdfDocument {
    private val renderer = PDFRenderer(document)
    private val lock = Any()
    @Volatile private var closed = false

    override val pageCount: Int = document.numberOfPages

    override fun pageAspectRatio(index: Int): Float = synchronized(lock) {
        val page = document.getPage(index)
        val box = page.cropBox
        val rotated = page.rotation % 180 != 0
        val w = if (rotated) box.height else box.width
        val h = if (rotated) box.width else box.height
        if (w > 0f) h / w else 1.4142f
    }

    override suspend fun renderPage(index: Int, widthPx: Int): ImageBitmap = withContext(Dispatchers.Default) {
        synchronized(lock) {
            check(!closed) { "Dokument zamknięty" }
            val page = document.getPage(index)
            val box = page.cropBox
            val pageWidthPt = if (page.rotation % 180 != 0) box.height else box.width
            val scale = (widthPx.coerceIn(64, 4096) / pageWidthPt.coerceAtLeast(1f))
            renderer.renderImage(index, scale, ImageType.RGB).toComposeImageBitmap()
        }
    }

    override fun close(): Unit = synchronized(lock) {
        closed = true
        runCatching { document.close() }
    }
}
