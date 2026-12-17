package com.yondaramadani.myscanner.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.yondaramadani.myscanner.R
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

    fun prepareImages(context: Context, repository: ScanRepository, document: ScanDocument): Intent {
        val exportDir = File(context.cacheDir, "exports/${document.id}").apply {
            deleteRecursively()
            mkdirs()
        }
        val uris = ArrayList<Uri>()
        document.pageFiles.indices.forEach { index ->
            val source = repository.pageFile(document, index)
            val copy = File(exportDir, "${safeFileName(document.title)}_${index + 1}.jpg")
            source.copyTo(copy, overwrite = true)
            uris.add(uriFor(context, copy))
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uris.first())
                clipData = ClipData.newUri(context.contentResolver, document.title, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/jpeg"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                clipData = ClipData.newUri(context.contentResolver, document.title, uris.first()).also { clip ->
                    uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
                }
            }
        }
        intent.putExtra(Intent.EXTRA_SUBJECT, document.title)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return intent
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
