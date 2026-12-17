package com.yondaramadani.myscanner.data

import android.content.Context
import com.yondaramadani.myscanner.scan.BitmapIO
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class ScanRepository(context: Context) {
    private val root = File(context.filesDir, "scans").apply { mkdirs() }

    fun listDocuments(): List<ScanDocument> {
        val dirs = root.listFiles()?.filter { it.isDirectory }.orEmpty()
        return dirs.mapNotNull { readDocument(it) }
            .sortedByDescending { it.updatedAt }
    }

    fun getDocument(id: String): ScanDocument? {
        val dir = File(root, id)
        if (!dir.isDirectory) return null
        return readDocument(dir)
    }

    fun pageFile(document: ScanDocument, index: Int): File {
        return File(File(root, document.id), document.pageFiles[index])
    }

    fun thumbFile(document: ScanDocument): File {
        return File(File(root, document.id), "thumb.jpg")
    }

    fun createDocument(title: String, pageSources: List<File>): ScanDocument {
        require(pageSources.isNotEmpty())
        val id = UUID.randomUUID().toString()
        val dir = File(root, id).apply { mkdirs() }
        val pageNames = pageSources.mapIndexed { index, source ->
            val name = pageName(index)
            source.copyTo(File(dir, name), overwrite = true)
            name
        }
        writeThumb(dir, File(dir, pageNames.first()))
        val now = System.currentTimeMillis()
        val document = ScanDocument(
            id = id,
            title = title.ifBlank { defaultTitle(now) },
            createdAt = now,
            updatedAt = now,
            pageFiles = pageNames,
        )
        writeMeta(dir, document)
        return document
    }

    fun rename(id: String, title: String): ScanDocument? {
        val current = getDocument(id) ?: return null
        val updated = current.copy(
            title = title.ifBlank { current.title },
            updatedAt = System.currentTimeMillis(),
        )
        writeMeta(File(root, id), updated)
        return updated
    }

    fun appendPages(id: String, pageSources: List<File>): ScanDocument? {
        val current = getDocument(id) ?: return null
        if (pageSources.isEmpty()) return current
        val dir = File(root, id)
        val names = current.pageFiles.toMutableList()
        pageSources.forEach { source ->
            val name = pageName(names.size)
            source.copyTo(File(dir, name), overwrite = true)
            names.add(name)
        }
        val updated = current.copy(pageFiles = names, updatedAt = System.currentTimeMillis())
        writeMeta(dir, updated)
        return updated
    }

    fun deletePage(id: String, index: Int): ScanDocument? {
        val current = getDocument(id) ?: return null
        if (index !in current.pageFiles.indices) return current
        val dir = File(root, id)
        File(dir, current.pageFiles[index]).delete()
        val remaining = current.pageFiles.toMutableList().also { it.removeAt(index) }
        if (remaining.isEmpty()) {
            deleteDocument(id)
            return null
        }
        val renamed = remaining.mapIndexed { newIndex, oldName ->
            val newName = pageName(newIndex)
            if (oldName != newName) {
                File(dir, oldName).renameTo(File(dir, newName))
            }
            newName
        }
        writeThumb(dir, File(dir, renamed.first()))
        val updated = current.copy(pageFiles = renamed, updatedAt = System.currentTimeMillis())
        writeMeta(dir, updated)
        return updated
    }

    fun movePage(id: String, from: Int, to: Int): ScanDocument? {
        val current = getDocument(id) ?: return null
        if (from !in current.pageFiles.indices || to !in current.pageFiles.indices || from == to) {
            return current
        }
        val dir = File(root, id)
        val order = current.pageFiles.toMutableList()
        val item = order.removeAt(from)
        order.add(to, item)
        val tempDir = File(dir, "reorder").apply { mkdirs() }
        order.forEachIndexed { index, name ->
            File(dir, name).copyTo(File(tempDir, pageName(index)), overwrite = true)
        }
        current.pageFiles.forEach { File(dir, it).delete() }
        val names = order.indices.map { pageName(it) }
        names.forEach { name ->
            File(tempDir, name).copyTo(File(dir, name), overwrite = true)
        }
        tempDir.deleteRecursively()
        writeThumb(dir, File(dir, names.first()))
        val updated = current.copy(pageFiles = names, updatedAt = System.currentTimeMillis())
        writeMeta(dir, updated)
        return updated
    }

    fun deleteDocument(id: String) {
        File(root, id).deleteRecursively()
    }

    fun defaultTitle(timestamp: Long = System.currentTimeMillis()): String {
        val formatted = SimpleDateFormat("d MMM yyyy HH.mm", Locale("id", "ID")).format(Date(timestamp))
        return "Pindaian $formatted"
    }

    private fun readDocument(dir: File): ScanDocument? {
        val meta = File(dir, "document.json")
        if (!meta.isFile) return null
        return try {
            val json = JSONObject(meta.readText())
            val pagesJson = json.getJSONArray("pages")
            val pages = buildList {
                for (i in 0 until pagesJson.length()) add(pagesJson.getString(i))
            }.filter { File(dir, it).isFile }
            if (pages.isEmpty()) return null
            ScanDocument(
                id = json.getString("id"),
                title = json.getString("title"),
                createdAt = json.getLong("createdAt"),
                updatedAt = json.getLong("updatedAt"),
                pageFiles = pages,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun writeMeta(dir: File, document: ScanDocument) {
        val pages = JSONArray()
        document.pageFiles.forEach { pages.put(it) }
        val json = JSONObject()
            .put("id", document.id)
            .put("title", document.title)
            .put("createdAt", document.createdAt)
            .put("updatedAt", document.updatedAt)
            .put("pages", pages)
        File(dir, "document.json").writeText(json.toString())
    }

    private fun writeThumb(dir: File, page: File) {
        val bitmap = BitmapIO.decodeThumb(page.absolutePath, 360)
        BitmapIO.saveJpeg(bitmap, File(dir, "thumb.jpg"), 80)
        bitmap.recycle()
    }

    private fun pageName(index: Int): String = "page_%03d.jpg".format(index)
}
