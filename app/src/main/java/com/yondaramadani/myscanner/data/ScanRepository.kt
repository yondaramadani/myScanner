package com.yondaramadani.myscanner.data

import android.content.Context
import android.graphics.Bitmap
import com.yondaramadani.myscanner.scan.BitmapIO
import com.yondaramadani.myscanner.scan.ScanEnhancer
import com.yondaramadani.myscanner.scan.ScanMode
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

    fun sourceFile(document: ScanDocument, index: Int): File? {
        val name = document.sourceFiles.getOrNull(index) ?: return null
        val file = File(File(root, document.id), name)
        return file.takeIf { it.isFile }
    }

    fun thumbFile(document: ScanDocument): File {
        return File(File(root, document.id), "thumb.jpg")
    }

    fun createDocument(
        title: String,
        pageSources: List<File>,
        warpedSources: List<File> = emptyList(),
        tags: List<String> = emptyList(),
    ): ScanDocument {
        require(pageSources.isNotEmpty())
        val id = UUID.randomUUID().toString()
        val dir = File(root, id).apply { mkdirs() }
        val pageNames = pageSources.mapIndexed { index, source ->
            val name = pageName(index)
            source.copyTo(File(dir, name), overwrite = true)
            name
        }
        val sourceNames = warpedSources.mapIndexedNotNull { index, source ->
            if (!source.isFile || index >= pageNames.size) return@mapIndexedNotNull null
            val name = sourceName(index)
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
            sourceFiles = sourceNames,
            tags = normalizeTags(tags),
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

    fun setTags(id: String, tags: List<String>): ScanDocument? {
        val current = getDocument(id) ?: return null
        val updated = current.copy(tags = normalizeTags(tags), updatedAt = System.currentTimeMillis())
        writeMeta(File(root, id), updated)
        return updated
    }

    fun saveOcr(id: String, pageTexts: List<String>, receipt: ReceiptMeta): ScanDocument? {
        val current = getDocument(id) ?: return null
        val combined = pageTexts.mapIndexed { index, text ->
            if (pageTexts.size == 1) text.trim() else "Halaman ${index + 1}\n${text.trim()}"
        }.filter { it.isNotBlank() }.joinToString("\n\n")
        val updated = current.copy(
            ocrText = combined,
            pageOcr = pageTexts,
            receipt = receipt,
            updatedAt = System.currentTimeMillis(),
        )
        writeMeta(File(root, id), updated)
        return updated
    }

    fun appendPages(id: String, pageSources: List<File>, warpedSources: List<File> = emptyList()): ScanDocument? {
        val current = getDocument(id) ?: return null
        if (pageSources.isEmpty()) return current
        val dir = File(root, id)
        val names = current.pageFiles.toMutableList()
        val sources = current.sourceFiles.toMutableList()
        pageSources.forEachIndexed { offset, source ->
            val name = pageName(names.size)
            source.copyTo(File(dir, name), overwrite = true)
            names.add(name)
            val warped = warpedSources.getOrNull(offset)
            if (warped != null && warped.isFile) {
                val sourceName = sourceName(sources.size)
                warped.copyTo(File(dir, sourceName), overwrite = true)
                sources.add(sourceName)
            }
        }
        val updated = current.copy(
            pageFiles = names,
            sourceFiles = sources,
            updatedAt = System.currentTimeMillis(),
        )
        writeMeta(dir, updated)
        return updated
    }

    fun replacePage(id: String, index: Int, bitmap: Bitmap): ScanDocument? {
        val current = getDocument(id) ?: return null
        if (index !in current.pageFiles.indices) return current
        val dir = File(root, id)
        BitmapIO.saveJpeg(bitmap, File(dir, current.pageFiles[index]), 92)
        if (index == 0) writeThumb(dir, File(dir, current.pageFiles.first()))
        val updated = current.copy(updatedAt = System.currentTimeMillis())
        writeMeta(dir, updated)
        return updated
    }

    fun rotateAll(id: String, degrees: Int = 90): ScanDocument? {
        val current = getDocument(id) ?: return null
        val dir = File(root, id)
        current.pageFiles.forEachIndexed { index, name ->
            rotateFile(File(dir, name), degrees)
            current.sourceFiles.getOrNull(index)?.let { rotateFile(File(dir, it), degrees) }
        }
        writeThumb(dir, File(dir, current.pageFiles.first()))
        val updated = current.copy(updatedAt = System.currentTimeMillis())
        writeMeta(dir, updated)
        return updated
    }

    fun applyModeToAll(id: String, mode: ScanMode): ScanDocument? {
        val current = getDocument(id) ?: return null
        val dir = File(root, id)
        current.pageFiles.forEachIndexed { index, name ->
            val source = sourceFile(current, index) ?: File(dir, name)
            val bitmap = BitmapIO.decode(source.absolutePath, 2000)
            val enhanced = ScanEnhancer.enhance(bitmap, mode)
            BitmapIO.saveJpeg(enhanced, File(dir, name), 92)
            if (enhanced !== bitmap) enhanced.recycle()
            bitmap.recycle()
        }
        writeThumb(dir, File(dir, current.pageFiles.first()))
        val updated = current.copy(updatedAt = System.currentTimeMillis())
        writeMeta(dir, updated)
        return updated
    }

    fun merge(targetId: String, sourceId: String): ScanDocument? {
        if (targetId == sourceId) return getDocument(targetId)
        val target = getDocument(targetId) ?: return null
        val source = getDocument(sourceId) ?: return null
        val pages = source.pageFiles.indices.map { pageFile(source, it) }
        val warped = source.pageFiles.indices.mapNotNull { sourceFile(source, it) }
        val merged = appendPages(targetId, pages, warped) ?: return null
        val tags = normalizeTags(target.tags + source.tags)
        val withTags = setTags(targetId, tags) ?: merged
        deleteDocument(sourceId)
        return withTags
    }

    fun deletePage(id: String, index: Int): ScanDocument? {
        val current = getDocument(id) ?: return null
        if (index !in current.pageFiles.indices) return current
        val dir = File(root, id)
        File(dir, current.pageFiles[index]).delete()
        current.sourceFiles.getOrNull(index)?.let { File(dir, it).delete() }
        val remaining = current.pageFiles.toMutableList().also { it.removeAt(index) }
        val remainingSources = current.sourceFiles.toMutableList().also {
            if (index in it.indices) it.removeAt(index)
        }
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
        val renamedSources = remainingSources.mapIndexed { newIndex, oldName ->
            val newName = sourceName(newIndex)
            if (oldName != newName) {
                File(dir, oldName).renameTo(File(dir, newName))
            }
            newName
        }
        writeThumb(dir, File(dir, renamed.first()))
        val updated = current.copy(
            pageFiles = renamed,
            sourceFiles = renamedSources,
            updatedAt = System.currentTimeMillis(),
        )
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
        val sourceOrder = current.sourceFiles.toMutableList()
        if (from in sourceOrder.indices && to in 0..sourceOrder.size) {
            val sourceItem = sourceOrder.removeAt(from)
            sourceOrder.add(to.coerceAtMost(sourceOrder.size), sourceItem)
        }
        rewriteOrdered(dir, order, ::pageName)
        if (sourceOrder.isNotEmpty()) rewriteOrdered(dir, sourceOrder, ::sourceName)
        val names = order.indices.map { pageName(it) }
        val sourceNames = sourceOrder.indices.map { sourceName(it) }
        writeThumb(dir, File(dir, names.first()))
        val updated = current.copy(
            pageFiles = names,
            sourceFiles = if (sourceNames.size == names.size) sourceNames else current.sourceFiles,
            updatedAt = System.currentTimeMillis(),
        )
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

    private fun rewriteOrdered(dir: File, order: List<String>, namer: (Int) -> String) {
        val tempDir = File(dir, "reorder-${namer(0)}").apply { mkdirs() }
        order.forEachIndexed { index, name ->
            val file = File(dir, name)
            if (file.isFile) file.copyTo(File(tempDir, namer(index)), overwrite = true)
        }
        order.forEach { File(dir, it).delete() }
        order.indices.forEach { index ->
            val name = namer(index)
            val temp = File(tempDir, name)
            if (temp.isFile) temp.copyTo(File(dir, name), overwrite = true)
        }
        tempDir.deleteRecursively()
    }

    private fun rotateFile(file: File, degrees: Int) {
        if (!file.isFile) return
        val bitmap = BitmapIO.decode(file.absolutePath, 2200)
        val rotated = BitmapIO.rotate(bitmap, degrees)
        BitmapIO.saveJpeg(rotated, file, 92)
        if (rotated !== bitmap) rotated.recycle()
        bitmap.recycle()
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
            val sources = json.optJSONArray("sources")?.let { array ->
                buildList {
                    for (i in 0 until array.length()) add(array.getString(i))
                }.filter { File(dir, it).isFile }
            }.orEmpty()
            val tags = json.optJSONArray("tags")?.let { array ->
                buildList {
                    for (i in 0 until array.length()) add(array.getString(i))
                }
            }.orEmpty()
            val pageOcr = json.optJSONArray("pageOcr")?.let { array ->
                buildList {
                    for (i in 0 until array.length()) add(array.getString(i))
                }
            }.orEmpty()
            val receiptJson = json.optJSONObject("receipt")
            ScanDocument(
                id = json.getString("id"),
                title = json.getString("title"),
                createdAt = json.getLong("createdAt"),
                updatedAt = json.getLong("updatedAt"),
                pageFiles = pages,
                sourceFiles = sources,
                tags = tags,
                ocrText = json.optString("ocrText"),
                pageOcr = pageOcr,
                receipt = ReceiptMeta(
                    merchant = receiptJson?.optString("merchant")?.ifBlank { null },
                    date = receiptJson?.optString("date")?.ifBlank { null },
                    total = receiptJson?.optString("total")?.ifBlank { null },
                ),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun writeMeta(dir: File, document: ScanDocument) {
        val pages = JSONArray()
        document.pageFiles.forEach { pages.put(it) }
        val sources = JSONArray()
        document.sourceFiles.forEach { sources.put(it) }
        val tags = JSONArray()
        document.tags.forEach { tags.put(it) }
        val pageOcr = JSONArray()
        document.pageOcr.forEach { pageOcr.put(it) }
        val receipt = JSONObject()
            .put("merchant", document.receipt.merchant.orEmpty())
            .put("date", document.receipt.date.orEmpty())
            .put("total", document.receipt.total.orEmpty())
        val json = JSONObject()
            .put("id", document.id)
            .put("title", document.title)
            .put("createdAt", document.createdAt)
            .put("updatedAt", document.updatedAt)
            .put("pages", pages)
            .put("sources", sources)
            .put("tags", tags)
            .put("ocrText", document.ocrText)
            .put("pageOcr", pageOcr)
            .put("receipt", receipt)
        File(dir, "document.json").writeText(json.toString())
    }

    private fun writeThumb(dir: File, page: File) {
        val bitmap = BitmapIO.decodeThumb(page.absolutePath, 360)
        BitmapIO.saveJpeg(bitmap, File(dir, "thumb.jpg"), 80)
        bitmap.recycle()
    }

    private fun pageName(index: Int): String = "page_%03d.jpg".format(index)

    private fun sourceName(index: Int): String = "source_%03d.jpg".format(index)

    private fun normalizeTags(tags: List<String>): List<String> {
        return tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
}
