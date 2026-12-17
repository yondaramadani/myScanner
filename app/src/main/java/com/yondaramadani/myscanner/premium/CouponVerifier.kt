package com.yondaramadani.myscanner.premium

import java.security.PublicKey
import java.security.Signature
import java.util.Base64

object CouponVerifier {
    const val PREMIUM_PAYLOAD = "PREMIUM"
    private const val VERSION: Byte = 1
    private const val PREFIX = "MS1."
    private val payloadBytes = PREMIUM_PAYLOAD.toByteArray(Charsets.UTF_8)

    fun isValid(coupon: String, publicKey: PublicKey): Boolean {
        val normalized = coupon.trim().replace("\\s".toRegex(), "")
        if (!normalized.startsWith(PREFIX)) return false
        val raw = decode(normalized.removePrefix(PREFIX)) ?: return false
        if (raw.size < 3 || raw[0] != VERSION) return false
        val payloadLength = raw[1].toInt() and 0xFF
        if (payloadLength <= 0 || raw.size <= 2 + payloadLength) return false
        val payload = raw.copyOfRange(2, 2 + payloadLength)
        val signature = raw.copyOfRange(2 + payloadLength, raw.size)
        if (!payload.contentEquals(payloadBytes) || signature.isEmpty()) return false
        return try {
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(publicKey)
            verifier.update(payload)
            verifier.verify(signature)
        } catch (_: Exception) {
            false
        }
    }

    private fun decode(token: String): ByteArray? {
        if (token.isEmpty()) return null
        val padded = token + "=".repeat((4 - token.length % 4) % 4)
        return try {
            Base64.getUrlDecoder().decode(padded)
        } catch (_: Exception) {
            null
        }
    }
}
