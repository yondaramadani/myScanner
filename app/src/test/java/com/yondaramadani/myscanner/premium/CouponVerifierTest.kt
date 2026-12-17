package com.yondaramadani.myscanner.premium

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class CouponVerifierTest {
    @Test
    fun validCouponUnlocksPremiumPayload() {
        val keys = newKeyPair()
        val coupon = signCoupon(keys.private, CouponVerifier.PREMIUM_PAYLOAD)
        assertTrue(CouponVerifier.isValid(coupon, keys.public))
    }

    @Test
    fun invalidCouponIsRejected() {
        val keys = newKeyPair()
        assertFalse(CouponVerifier.isValid("bukan-kupon", keys.public))
        assertFalse(CouponVerifier.isValid("", keys.public))
        assertFalse(CouponVerifier.isValid("MS1.abc", keys.public))
    }

    @Test
    fun tamperedCouponIsRejected() {
        val keys = newKeyPair()
        val coupon = signCoupon(keys.private, CouponVerifier.PREMIUM_PAYLOAD)
        val tampered = coupon.dropLast(2) + "aa"
        assertFalse(CouponVerifier.isValid(tampered, keys.public))
    }

    @Test
    fun couponSignedForAnotherPayloadIsRejected() {
        val keys = newKeyPair()
        val coupon = signCoupon(keys.private, "GRATIS")
        assertFalse(CouponVerifier.isValid(coupon, keys.public))
    }

    @Test
    fun couponFromAnotherKeyIsRejected() {
        val owner = newKeyPair()
        val other = newKeyPair()
        val coupon = signCoupon(other.private, CouponVerifier.PREMIUM_PAYLOAD)
        assertFalse(CouponVerifier.isValid(coupon, owner.public))
    }

    @Test
    fun generatedOwnerCouponMatchesBundledPublicKey() {
        val coupon = System.getenv("MYSCANNER_TEST_COUPON").orEmpty()
        assumeTrue("Owner coupon is checked only when MYSCANNER_TEST_COUPON is set", coupon.isNotBlank())
        val pemFile = listOf(
            File("src/main/res/raw/coupon_public.pem"),
            File("app/src/main/res/raw/coupon_public.pem"),
        ).first { it.isFile }
        val publicKey = CouponKeys.parsePublicKey(pemFile.readText())
        assertTrue(CouponVerifier.isValid(coupon, publicKey))
        assertFalse(CouponVerifier.isValid(coupon.dropLast(1) + "x", publicKey))
    }

    private fun newKeyPair() = KeyPairGenerator.getInstance("EC").run {
        initialize(ECGenParameterSpec("secp256r1"))
        generateKeyPair()
    }

    private fun signCoupon(privateKey: java.security.PrivateKey, payload: String): String {
        val payloadBytes = payload.toByteArray(Charsets.UTF_8)
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(privateKey)
        signer.update(payloadBytes)
        val signature = signer.sign()
        val blob = byteArrayOf(1, payloadBytes.size.toByte()) + payloadBytes + signature
        val token = Base64.getUrlEncoder().withoutPadding().encodeToString(blob)
        return "MS1.$token"
    }
}
