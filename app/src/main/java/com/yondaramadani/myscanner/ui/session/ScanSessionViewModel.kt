package com.yondaramadani.myscanner.ui.session

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yondaramadani.myscanner.data.ScanRepository
import com.yondaramadani.myscanner.scan.BitmapIO
import com.yondaramadani.myscanner.scan.DocumentDetector
import com.yondaramadani.myscanner.scan.PerspectiveCorrector
import com.yondaramadani.myscanner.scan.Quad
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

data class ScanSessionState(
    val busy: Boolean = false,
    val status: String? = null,
    val rawBitmap: Bitmap? = null,
    val quad: Quad? = null,
    val warpedBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val mode: ScanMode = ScanMode.COLOR,
    val pageFiles: List<String> = emptyList(),
    val appendToDocumentId: String? = null,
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
        _state.value = ScanSessionState()
    }

    fun beginAppend(documentId: String) {
        clearBitmaps()
        sessionDir.deleteRecursively()
        sessionDir.mkdirs()
        _state.value = ScanSessionState(appendToDocumentId = documentId)
    }

    fun onPhotoCaptured(path: String) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, status = "detecting", error = null) }
            try {
                val result = withContext(Dispatchers.Default) {
                    val bitmap = BitmapIO.decode(path, 2200)
                    val quad = DocumentDetector.detect(bitmap)
                    bitmap to quad
                }
                clearCaptureBitmaps()
                _state.update {
                    it.copy(
                        busy = false,
                        status = null,
                        rawBitmap = result.first,
                        quad = result.second,
                        warpedBitmap = null,
                        previewBitmap = null,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, status = null, error = error.message ?: "Foto gagal diproses")
                }
            }
        }
    }

    fun updateQuad(quad: Quad) {
        _state.update { it.copy(quad = quad) }
    }

    fun confirmCrop() {
        val bitmap = _state.value.rawBitmap ?: return
        val quad = _state.value.quad ?: return
        val mode = _state.value.mode
        viewModelScope.launch {
            _state.update { it.copy(busy = true, status = "correcting", error = null) }
            try {
                val warped = withContext(Dispatchers.Default) {
                    PerspectiveCorrector.warp(bitmap, quad)
                }
                val preview = withContext(Dispatchers.Default) {
                    ScanEnhancer.enhance(warped, mode)
                }
                _state.value.warpedBitmap?.recycle()
                _state.value.previewBitmap?.recycle()
                _state.update {
                    it.copy(
                        busy = false,
                        status = null,
                        warpedBitmap = warped,
                        previewBitmap = preview,
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, status = null, error = error.message ?: "Koreksi gagal")
                }
            }
        }
    }

    fun setMode(mode: ScanMode) {
        val warped = _state.value.warpedBitmap ?: return
        if (_state.value.mode == mode && _state.value.previewBitmap != null) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, status = "processing", mode = mode, error = null) }
            try {
                val preview = withContext(Dispatchers.Default) {
                    ScanEnhancer.enhance(warped, mode)
                }
                _state.value.previewBitmap?.recycle()
                _state.update { it.copy(busy = false, status = null, previewBitmap = preview, mode = mode) }
            } catch (error: Exception) {
                _state.update {
                    it.copy(busy = false, status = null, error = error.message ?: "Peningkatan gagal")
                }
            }
        }
    }

    suspend fun acceptCurrentPage(): Boolean {
        val preview = _state.value.previewBitmap ?: return false
        _state.update { it.copy(busy = true, status = "processing", error = null) }
        return try {
            val file = withContext(Dispatchers.IO) {
                sessionDir.mkdirs()
                val out = File(sessionDir, "page_${UUID.randomUUID()}.jpg")
                BitmapIO.saveJpeg(preview, out, 92)
                out
            }
            clearCaptureBitmaps()
            _state.update {
                it.copy(
                    busy = false,
                    status = null,
                    pageFiles = it.pageFiles + file.absolutePath,
                    rawBitmap = null,
                    quad = null,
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

    suspend fun finishSession(title: String?): String? {
        val pages = _state.value.pageFiles.map { File(it) }.filter { it.isFile }
        if (pages.isEmpty()) return null
        _state.update { it.copy(busy = true, status = "processing") }
        return try {
            val id = withContext(Dispatchers.IO) {
                val appendId = _state.value.appendToDocumentId
                if (appendId != null) {
                    repository.appendPages(appendId, pages)?.id
                } else {
                    repository.createDocument(title ?: repository.defaultTitle(), pages).id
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

    fun repository(): ScanRepository = repository

    private fun clearCaptureBitmaps() {
        _state.value.rawBitmap?.recycle()
        _state.value.warpedBitmap?.recycle()
        _state.value.previewBitmap?.recycle()
    }

    private fun clearBitmaps() {
        clearCaptureBitmaps()
    }
}
