package com.yondaramadani.myscanner.data

data class ScanDocument(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pageFiles: List<String>,
) {
    val pageCount: Int get() = pageFiles.size
}
