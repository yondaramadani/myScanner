package com.yondaramadani.myscanner.data

data class ReceiptMeta(
    val merchant: String? = null,
    val date: String? = null,
    val total: String? = null,
) {
    val hasAny: Boolean get() = !merchant.isNullOrBlank() || !date.isNullOrBlank() || !total.isNullOrBlank()
}

data class ScanDocument(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pageFiles: List<String>,
    val sourceFiles: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val ocrText: String = "",
    val pageOcr: List<String> = emptyList(),
    val receipt: ReceiptMeta = ReceiptMeta(),
) {
    val pageCount: Int get() = pageFiles.size
}
