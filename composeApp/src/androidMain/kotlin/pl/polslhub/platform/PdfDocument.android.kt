package pl.polslhub.platform

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

actual fun openPdfDocument(bytes: ByteArray): PdfDocument {
    // PdfRenderer needs a seekable descriptor; java.io.tmpdir points at the app's cache dir on Android.
    val file = File.createTempFile("polslhub-view-", ".pdf")
    file.writeBytes(bytes)
    val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    return try {
        AndroidPdfDocument(PdfRenderer(descriptor), descriptor, file)
    } catch (t: Throwable) {
        descriptor.close()
        file.delete()
        throw t
    }
}

private class AndroidPdfDocument(
    private val renderer: PdfRenderer,
    private val descriptor: ParcelFileDescriptor,
    private val file: File,
) : PdfDocument {
    private val lock = Any()
    private val aspects: FloatArray
    @Volatile private var closed = false

    init {
        aspects = FloatArray(renderer.pageCount) { index ->
            renderer.openPage(index).use { page ->
                if (page.width > 0) page.height.toFloat() / page.width else 1.4142f
            }
        }
    }

    override val pageCount: Int get() = aspects.size

    override fun pageAspectRatio(index: Int): Float = aspects[index]

    override suspend fun renderPage(index: Int, widthPx: Int): ImageBitmap = withContext(Dispatchers.Default) {
        synchronized(lock) {
            check(!closed) { "Dokument zamknięty" }
            val width = widthPx.coerceIn(64, 3000)
            val height = (width * aspects[index]).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            renderer.openPage(index).use { page ->
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
            bitmap.asImageBitmap()
        }
    }

    override fun close(): Unit = synchronized(lock) {
        closed = true
        runCatching { renderer.close() }
        runCatching { descriptor.close() }
        runCatching { file.delete() }
    }
}
