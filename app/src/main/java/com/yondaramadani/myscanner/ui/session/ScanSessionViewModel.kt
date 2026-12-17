package com.yondaramadani.myscanner.ui.session

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yondaramadani.myscanner.data.ScanRepository
import com.yondaramadani.myscanner.scan.BitmapIO
import com.yondaramadani.myscanner.scan.BookSplitter
import com.yondaramadani.myscanner.scan.CaptureMode
import com.yondaramadani.myscanner.scan.CurvatureCorrector
import com.yondaramadani.myscanner.scan.DocumentDetector
import com.yondaramadani.myscanner.scan.IdCardGuide
import com.yondaramadani.myscanner.scan.PerspectiveCorrector
import com.yondaramadani.myscanner.scan.Quad
import com.yondaramadani.myscanner.scan.ScanCleaner
import com.yondaramadani.myscanner.scan.ScanEnhancer
import com.yondaramadani.myscanner.scan.ScanMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class AfterCapture { NONE, CROP, REVIEW }

data class ScanSessionState(
    val busy: Boolean = false,
    val status: String? = null,
    val rawBitmap: Bitmap? = null,
    val quad: Quad? = null,
    val extraQuads: List<Quad> = emptyList(),
    val baseWarpedBitmap: Bitmap? = null,
    val warpedBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val mode: ScanMode = ScanMode.COLOR,
    val captureMode: CaptureMode = CaptureMode.DOCUMENT,
    val cleanup: Boolean = false,
    val dewarp: Boolean = false,
    val applyToAll: Boolean = false,
    val pageFiles: List<String> = emptyList(),
    val sourceFiles: List<String> = emptyList(),
    val appendToDocumentId: String? = null,
    val title: String = "",
    val tags: List<String> = emptyList(),
    val afterCapture: AfterCapture = AfterCapture.NONE,
    val error: String? = null,
)

class ScanSessionViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ScanRepository(application)
    private val sessionDir = File(application.cacheDir, "session")
    private val _state = MutableStateFlow(ScanSessionState())
    val state: StateFlow<ScanSessionState> = _state.asStateFlow()

    fun beginNewScan() {
        clearBitmaps()
        sessionDir.deleteRecursively()
        sessionDir.mkdirs()
        _state.value = ScanSessionState(title = repository.defaultTitle())
    }

    fun beginAppend(documentId: String) {
        clearBitmaps()
        sessionDir.deleteRecursively()
        sessionDir.mkdirs()
        _state.value = ScanSessionState(appendToDocumentId = documentId)
    }

    fun setCaptureMode(mode: CaptureMode) {
        val scanMode = when (mode) {
            CaptureMode.WHITEBOARD -> ScanMode.WHITEBOARD
            CaptureMode.ID_CARD -> ScanMode.COLOR
            else -> _state.value.mode
        }
        _state.update { it.copy(captureMode = mode, mode = scanMode) }
    }

    fun onPhotoCaptured(path: String) {
        processImage(path)
    }

    fun consumeAfterCapture() {
        _state.update { it.copy(afterCapture = AfterCapture.NONE) }
    }

    fun onPhotoImported(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, status = "detecting", error = null) }
            try {
                val path = withContext(Dispatchers.IO) {
                    val dest = File(getApplication<Application>().cacheDir, "import_${System.currentTimeMillis()}.jpg")
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Foto tidak dapat dibuka")
                    dest.absolutePath
                }
                processImage(path)
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, status = null, error = error.message ?: "Impor foto gagal")
                }
            }
        }
    }

    fun updateQuad(quad: Quad) {
        _state.update { it.copy(quad = quad) }
    }

    fun updateTitle(title: String) {
        _state.update { it.copy(title = title) }
    }

    fun updateTags(tags: List<String>) {
        _state.update { it.copy(tags = tags) }
    }

    fun setApplyToAll(enabled: Boolean) {
        _state.update { it.copy(applyToAll = enabled) }
    }

    fun rotateCapture() {
        val bitmap = _state.value.rawBitmap ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, status = "detecting", error = null) }
            try {
                val result = withContext(Dispatchers.Default) {
                    val rotated = BitmapIO.rotate(bitmap, 90)
                    val quad = detectForMode(rotated, _state.value.captureMode)
                    rotated to quad
                }
                if (result.first !== bitmap) bitmap.recycle()
                _state.update {
                    it.copy(busy = false, status = null, rawBitmap = result.first, quad = result.second)
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, status = null, error = error.message ?: "Putar gagal")
                }
            }
        }
    }

    fun confirmCrop() {
        val bitmap = _state.value.rawBitmap ?: return
        val quad = _state.value.quad ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, status = "correcting", error = null) }
            try {
                val warped = withContext(Dispatchers.Default) {
                    PerspectiveCorrector.warp(bitmap, quad)
                }
                _state.value.baseWarpedBitmap?.recycle()
                _state.update { it.copy(baseWarpedBitmap = warped) }
                rebuildPreview()
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, status = null, error = error.message ?: "Koreksi gagal")
                }
            }
        }
    }

    fun setDewarp(enabled: Boolean) {
        _state.update { it.copy(dewarp = enabled) }
        viewModelScope.launch { rebuildPreview() }
    }

    fun setCleanup(enabled: Boolean) {
        _state.update { it.copy(cleanup = enabled) }
        viewModelScope.launch { rebuildPreview() }
    }

    fun rotateResult() {
        val base = _state.value.baseWarpedBitmap ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, status = "processing", error = null) }
            try {
                val rotated = withContext(Dispatchers.Default) { BitmapIO.rotate(base, 90) }
                if (rotated !== base) base.recycle()
                _state.update { it.copy(baseWarpedBitmap = rotated) }
                if (_state.value.applyToAll) rotateSessionPages()
                rebuildPreview()
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, status = null, error = error.message ?: "Putar gagal")
                }
            }
        }
    }

    fun setMode(mode: ScanMode) {
        _state.update { it.copy(mode = mode) }
        viewModelScope.launch {
            rebuildPreview()
            if (_state.value.applyToAll) applyModeToSessionPages(mode)
        }
    }

    fun rotateSessionPages() {
        viewModelScope.launch {
            val pages = _state.value.pageFiles
            val sources = _state.value.sourceFiles
            withContext(Dispatchers.IO) {
                pages.forEach { rotateJpeg(it) }
                sources.forEach { rotateJpeg(it) }
            }
            _state.update { it.copy(pageFiles = pages.toList()) }
        }
    }

    suspend fun acceptCurrentPage(): Boolean {
        val preview = _state.value.previewBitmap ?: return false
        val source = _state.value.warpedBitmap ?: _state.value.baseWarpedBitmap
        _state.update { it.copy(busy = true, status = "processing", error = null) }
        return try {
            val saved = withContext(Dispatchers.IO) {
                sessionDir.mkdirs()
                val out = File(sessionDir, "page_${UUID.randomUUID()}.jpg")
                BitmapIO.saveJpeg(preview, out, 92)
                val sourceOut = File(sessionDir, "source_${UUID.randomUUID()}.jpg")
                if (source != null) BitmapIO.saveJpeg(source, sourceOut, 92)
                out to sourceOut
            }
            clearCaptureBitmaps()
            _state.update {
                it.copy(
                    busy = false,
                    status = null,
                    pageFiles = it.pageFiles + saved.first.absolutePath,
                    sourceFiles = it.sourceFiles + saved.second.absolutePath,
                    rawBitmap = null,
                    quad = null,
                    extraQuads = emptyList(),
                    baseWarpedBitmap = null,
                    warpedBitmap = null,
                    previewBitmap = null,
                )
            }
            true
        } catch (error: Exception) {
            _state.update {
                it.copy(busy = false, status = null, error = error.message ?: "Halaman gagal disimpan")
            }
            false
        }
    }

    fun deleteSessionPage(index: Int) {
        val pages = _state.value.pageFiles
        val sources = _state.value.sourceFiles
        if (index !in pages.indices) return
        File(pages[index]).delete()
        sources.getOrNull(index)?.let { File(it).delete() }
        _state.update {
            it.copy(
                pageFiles = pages.filterIndexed { i, _ -> i != index },
                sourceFiles = sources.filterIndexed { i, _ -> i != index },
            )
        }
    }

    fun moveSessionPage(from: Int, to: Int) {
        val pages = _state.value.pageFiles.toMutableList()
        val sources = _state.value.sourceFiles.toMutableList()
        if (from !in pages.indices || to !in pages.indices || from == to) return
        val page = pages.removeAt(from)
        pages.add(to, page)
        if (from in sources.indices) {
            val source = sources.removeAt(from)
            sources.add(to.coerceAtMost(sources.size), source)
        }
        _state.update { it.copy(pageFiles = pages, sourceFiles = sources) }
    }

    fun discardCurrentCapture() {
        clearCaptureBitmaps()
        _state.update {
            it.copy(
                rawBitmap = null,
                quad = null,
                extraQuads = emptyList(),
                baseWarpedBitmap = null,
                warpedBitmap = null,
                previewBitmap = null,
                busy = false,
                afterCapture = AfterCapture.NONE,
            )
        }
    }

    suspend fun finishSession(): String? {
        val pages = _state.value.pageFiles.map { File(it) }.filter { it.isFile }
        val sources = _state.value.sourceFiles.map { File(it) }.filter { it.isFile }
        if (pages.isEmpty()) return null
        _state.update { it.copy(busy = true, status = "processing") }
        return try {
            val id = withContext(Dispatchers.IO) {
                val appendId = _state.value.appendToDocumentId
                if (appendId != null) {
                    repository.appendPages(appendId, pages, sources)?.id
                } else {
                    val title = _state.value.title.ifBlank { repository.defaultTitle() }
                    repository.createDocument(title, pages, sources, _state.value.tags).id
                }
            }
            discardSession()
            id
        } catch (error: Exception) {
            _state.update {
                it.copy(busy = false, status = null, error = error.message ?: "Gagal menyimpan")
            }
            null
        }
    }

    fun discardSession() {
        clearBitmaps()
        sessionDir.deleteRecursively()
        _state.value = ScanSessionState()
    }

    fun defaultTitle(): String = repository.defaultTitle()

    private fun processImage(path: String) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, status = "detecting", error = null, afterCapture = AfterCapture.NONE) }
            try {
                val bitmap = withContext(Dispatchers.Default) { BitmapIO.decode(path, 2200) }
                val mode = _state.value.captureMode
                val quads = withContext(Dispatchers.Default) { detectAllForMode(bitmap, mode) }
                if (mode == CaptureMode.MULTI_RECEIPT && quads.size >= 2) {
                    autoAcceptQuads(bitmap, quads, _state.value.mode)
                    return@launch
                }
                if (mode == CaptureMode.BOOK) {
                    val spread = quads.firstOrNull() ?: DocumentDetector.detect(bitmap)
                    val spine = withContext(Dispatchers.Default) { BookSplitter.spineX(bitmap, spread) }
                    val split = BookSplitter.splitBySpine(spread, spine)
                    autoAcceptQuads(bitmap, listOf(split.first, split.second), _state.value.mode)
                    return@launch
                }
                val quad = quads.firstOrNull() ?: detectForMode(bitmap, mode)
                clearCaptureBitmaps()
                _state.update {
                    it.copy(
                        busy = false,
                        status = null,
                        rawBitmap = bitmap,
                        quad = quad,
                        extraQuads = emptyList(),
                        baseWarpedBitmap = null,
                        warpedBitmap = null,
                        previewBitmap = null,
                        afterCapture = AfterCapture.CROP,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, status = null, error = error.message ?: "Foto gagal diproses")
                }
            }
        }
    }

    private suspend fun autoAcceptQuads(bitmap: Bitmap, quads: List<Quad>, mode: ScanMode) {
        val savedPages = ArrayList<String>()
        val savedSources = ArrayList<String>()
        withContext(Dispatchers.Default) {
            sessionDir.mkdirs()
            quads.forEach { quad ->
                var warped = PerspectiveCorrector.warp(bitmap, quad)
                if (_state.value.dewarp) {
                    val straight = CurvatureCorrector.straighten(warped)
                    if (straight !== warped) {
                        warped.recycle()
                        warped = straight
                    }
                }
                var working = warped
                if (_state.value.cleanup) {
                    val cleaned = ScanCleaner.clean(working)
                    if (cleaned !== working) working = cleaned
                }
                val preview = ScanEnhancer.enhance(working, mode)
                val page = File(sessionDir, "page_${UUID.randomUUID()}.jpg")
                val source = File(sessionDir, "source_${UUID.randomUUID()}.jpg")
                BitmapIO.saveJpeg(preview, page, 92)
                BitmapIO.saveJpeg(warped, source, 92)
                savedPages.add(page.absolutePath)
                savedSources.add(source.absolutePath)
                if (preview !== working) preview.recycle()
                if (working !== warped) working.recycle()
                warped.recycle()
            }
        }
        bitmap.recycle()
        clearCaptureBitmaps()
        _state.update {
            it.copy(
                busy = false,
                status = null,
                pageFiles = it.pageFiles + savedPages,
                sourceFiles = it.sourceFiles + savedSources,
                rawBitmap = null,
                quad = null,
                extraQuads = emptyList(),
                afterCapture = AfterCapture.REVIEW,
            )
        }
    }

    private suspend fun rebuildPreview() {
        val base = _state.value.baseWarpedBitmap ?: return
        val mode = _state.value.mode
        val dewarp = _state.value.dewarp
        val cleanup = _state.value.cleanup
        _state.update { it.copy(busy = true, status = "processing", error = null) }
        try {
            val result = withContext(Dispatchers.Default) {
                var warped = base
                var ownedWarp = false
                if (dewarp) {
                    val straight = CurvatureCorrector.straighten(base)
                    if (straight !== base) {
                        warped = straight
                        ownedWarp = true
                    }
                }
                var working = warped
                var ownedWorking = ownedWarp
                if (cleanup) {
                    val cleaned = ScanCleaner.clean(working)
                    if (cleaned !== working) {
                        working = cleaned
                        ownedWorking = true
                    }
                }
                val preview = ScanEnhancer.enhance(working, mode)
                if (ownedWorking && working !== warped) working.recycle()
                Triple(warped, preview, ownedWarp)
            }
            val previousWarped = _state.value.warpedBitmap
            if (previousWarped != null && previousWarped !== _state.value.baseWarpedBitmap && previousWarped !== result.first) {
                previousWarped.recycle()
            }
            _state.value.previewBitmap?.recycle()
            _state.update {
                it.copy(
                    busy = false,
                    status = null,
                    warpedBitmap = result.first,
                    previewBitmap = result.second,
                )
            }
        } catch (error: Exception) {
            _state.update {
                it.copy(busy = false, status = null, error = error.message ?: "Peningkatan gagal")
            }
        }
    }

    private suspend fun applyModeToSessionPages(mode: ScanMode) {
        val pages = _state.value.pageFiles
        val sources = _state.value.sourceFiles
        withContext(Dispatchers.Default) {
            pages.forEachIndexed { index, path ->
                val sourcePath = sources.getOrNull(index) ?: path
                val bitmap = BitmapIO.decode(sourcePath, 2000)
                val enhanced = ScanEnhancer.enhance(bitmap, mode)
                BitmapIO.saveJpeg(enhanced, File(path), 92)
                if (enhanced !== bitmap) enhanced.recycle()
                bitmap.recycle()
            }
        }
    }

    private fun detectForMode(bitmap: Bitmap, mode: CaptureMode): Quad {
        return when (mode) {
            CaptureMode.ID_CARD -> IdCardGuide.prefer(DocumentDetector.detectOrNull(bitmap), bitmap.width, bitmap.height)
            else -> DocumentDetector.detect(bitmap)
        }
    }

    private fun detectAllForMode(bitmap: Bitmap, mode: CaptureMode): List<Quad> {
        return when (mode) {
            CaptureMode.MULTI_RECEIPT -> DocumentDetector.detectAll(bitmap, maxPages = 6)
            CaptureMode.ID_CARD -> listOf(detectForMode(bitmap, mode))
            else -> listOfNotNull(DocumentDetector.detectOrNull(bitmap))
        }
    }

    private fun rotateJpeg(path: String) {
        val file = File(path)
        if (!file.isFile) return
        val bitmap = BitmapIO.decode(path, 2200)
        val rotated = BitmapIO.rotate(bitmap, 90)
        BitmapIO.saveJpeg(rotated, file, 92)
        if (rotated !== bitmap) rotated.recycle()
        bitmap.recycle()
    }

    private fun clearCaptureBitmaps() {
        val state = _state.value
        state.rawBitmap?.recycle()
        if (state.warpedBitmap != null && state.warpedBitmap !== state.baseWarpedBitmap) {
            state.warpedBitmap.recycle()
        }
        state.baseWarpedBitmap?.recycle()
        state.previewBitmap?.recycle()
    }

    private fun clearBitmaps() {
        clearCaptureBitmaps()
    }
}
