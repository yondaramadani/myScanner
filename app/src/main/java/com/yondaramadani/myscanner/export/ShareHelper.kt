package com.yondaramadani.myscanner.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.yondaramadani.myscanner.data.ScanDocument
import com.yondaramadani.myscanner.data.ScanRepository
import java.io.File

object ShareHelper {
    fun preparePdf(context: Context, repository: ScanRepository, document: ScanDocument): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val pdf = File(exportDir, safeFileName(document.title) + ".pdf")
        val pages = document.pageFiles.indices.map { repository.pageFile(document, it) }
        PdfExporter.write(pages, pdf)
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
    ): Intent {
        val index = pageIndex.coerceIn(0, document.pageCount - 1)
        val exportDir = File(context.cacheDir, "exports/${document.id}").apply { mkdirs() }
        val source = repository.pageFile(document, index)
        val copy = File(exportDir, "${safeFileName(document.title)}_${index + 1}.jpg")
        source.copyTo(copy, overwrite = true)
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

    fun openShareSheet(context: Context, intent: Intent, chooserTitle: String) {
        launchChooser(context, intent, chooserTitle)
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
