package com.yondaramadani.myscanner.ocr

data class ReceiptFields(
    val merchant: String? = null,
    val date: String? = null,
    val total: String? = null,
) {
    val hasAny: Boolean get() = !merchant.isNullOrBlank() || !date.isNullOrBlank() || !total.isNullOrBlank()
}

object ReceiptExtractor {
    private val dateRegex = Regex(
        """\b(\d{1,2}[./-]\d{1,2}[./-]\d{2,4}|\d{1,2}\s+(?:Jan(?:uari)?|Feb(?:ruari)?|Mar(?:et)?|Apr(?:il)?|Mei|Jun(?:i)?|Jul(?:i)?|Agu(?:stus)?|Sep(?:tember)?|Okt(?:ober)?|Nov(?:ember)?|Des(?:ember)?)\s+\d{2,4})\b""",
        RegexOption.IGNORE_CASE,
    )
    private val totalKeyword = Regex(
        """\b(grand\s*total|total\s*bayar|total\s*harga|jumlah|tagihan|bayar|total|amount\s*due)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val amountRegex = Regex(
        """(?:Rp\.?\s*)?(\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{2})?|\d+[.,]\d{2}|\d{4,})""",
        RegexOption.IGNORE_CASE,
    )
    private val skipMerchant = Regex(
        """\b(struk|kwitansi|invoice|receipt|npwp|telp|telepon|jl\.?|jalan|kasir|thank|terima\s*kasih|www\.|http)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun extract(text: String): ReceiptFields {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return ReceiptFields()
        return ReceiptFields(
            merchant = findMerchant(lines),
            date = findDate(text),
            total = findTotal(lines),
        )
    }

    private fun findMerchant(lines: List<String>): String? {
        return lines.firstOrNull { line ->
            line.length in 3..48 &&
                line.any { it.isLetter() } &&
                !dateRegex.containsMatchIn(line) &&
                !totalKeyword.containsMatchIn(line) &&
                !skipMerchant.containsMatchIn(line) &&
                line.count { it.isDigit() } <= line.length / 2
        }
    }

    private fun findDate(text: String): String? {
        return dateRegex.find(text)?.value
    }

    private fun findTotal(lines: List<String>): String? {
        var fallback: String? = null
        for (line in lines.asReversed()) {
            val amount = amountRegex.findAll(line).lastOrNull()?.value ?: continue
            if (totalKeyword.containsMatchIn(line)) return normalizeAmount(amount)
            if (fallback == null && looksLikeMoney(amount)) fallback = normalizeAmount(amount)
        }
        return fallback
    }

    private fun looksLikeMoney(amount: String): Boolean {
        return amount.contains("Rp", ignoreCase = true) ||
            amount.contains('.') ||
            amount.contains(',') ||
            amount.filter { it.isDigit() }.length >= 4
    }

    private fun normalizeAmount(raw: String): String {
        val cleaned = raw.replace(Regex("""\s+"""), " ").trim()
        return if (cleaned.startsWith("Rp", ignoreCase = true)) cleaned else "Rp $cleaned"
    }
}
