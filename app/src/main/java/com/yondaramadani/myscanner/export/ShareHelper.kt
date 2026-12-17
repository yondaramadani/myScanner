package com.yondaramadani.myscanner.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.yondaramadani.myscanner.data.ScanDocument
import com.yondaramadani.myscanner.data.ScanRepository
import com.yondaramadani.myscanner.scan.BitmapIO
import java.io.File

data class ShareOptions(
    val pageSize: PdfPageSize = PdfPageSize.A4,
    val compress: Boolean = false,
    val collage: Boolean = false,
    val password: String = "",
)

object ShareHelper {
    const val LARGE_FILE_BYTES = 4L * 1024L * 1024L

    fun preparePdf(
        context: Context,
        repository: ScanRepository,
        document: ScanDocument,
        options: ShareOptions = ShareOptions(),
    ): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val pdf = File(exportDir, safeFileName(document.title) + ".pdf")
        val pages = document.pageFiles.indices.map { repository.pageFile(document, it) }
        val writeOptions = PdfWriteOptions(
            pageSize = options.pageSize,
            compress = options.compress,
            collage = options.collage,
            pageTexts = document.pageOcr,
        )
        if (options.password.isBlank()) {
            PdfExporter.write(pages, pdf, writeOptions)
        } else {
            val plain = File(exportDir, safeFileName(document.title) + "_plain.pdf")
            PdfExporter.write(pages, plain, writeOptions)
            PdfEncryptor.protect(context, plain, pdf, options.password)
            plain.delete()
        }
        val uri = uriFor(context, pdf)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, document.title)
            putExtra(Intent.EXTRA_TITLE, document.title)
            clipData = ClipData.newUri(context.contentResolver, document.title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun prepareImage(
        context: Context,
        repository: ScanRepository,
        document: ScanDocument,
        pageIndex: Int,
        compress: Boolean = false,
    ): Intent {
        val index = pageIndex.coerceIn(0, document.pageCount - 1)
        val exportDir = File(context.cacheDir, "exports/${document.id}").apply { mkdirs() }
        val source = repository.pageFile(document, index)
        val copy = File(exportDir, "${safeFileName(document.title)}_${index + 1}.jpg")
        if (compress || source.length() > LARGE_FILE_BYTES) {
            val bitmap = BitmapIO.decode(source.absolutePath, if (compress) 1200 else 1600)
            BitmapIO.saveJpeg(bitmap, copy, if (compress) 72 else 82)
            bitmap.recycle()
        } else {
            source.copyTo(copy, overwrite = true)
        }
        val uri = uriFor(context, copy)
        val subject = if (document.pageCount > 1) {
            "${document.title} (${index + 1})"
        } else {
            document.title
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            clipData = ClipData.newUri(context.contentResolver, subject, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun pageFileSize(repository: ScanRepository, document: ScanDocument, pageIndex: Int): Long {
        val index = pageIndex.coerceIn(0, document.pageCount - 1)
        return repository.pageFile(document, index).length()
    }

    fun documentImageBytes(repository: ScanRepository, document: ScanDocument): Long {
        return document.pageFiles.indices.sumOf { repository.pageFile(document, it).length() }
    }

    fun openShareSheet(context: Context, intent: Intent, chooserTitle: String) {
        launchChooser(context, intent, chooserTitle)
    }

    fun compressBitmap(bitmap: Bitmap, maxSide: Int = 1200): Bitmap {
        return BitmapIO.scaleDown(bitmap, maxSide)
    }

    private fun uriFor(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun launchChooser(context: Context, intent: Intent, title: String) {
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun safeFileName(title: String): String {
        val cleaned = title.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_')
        return cleaned.ifBlank { "pindaian" }.take(40)
    }
}
