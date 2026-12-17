package com.yondaramadani.myscanner.premium

import android.content.Context
import com.yondaramadani.myscanner.R
import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

object CouponKeys {
    fun loadBundledPublicKey(context: Context): PublicKey {
        val pem = context.resources.openRawResource(R.raw.coupon_public).bufferedReader().use { it.readText() }
        return parsePublicKey(pem)
    }

    fun parsePublicKey(pem: String): PublicKey {
        val cleaned = pem
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace("\\s".toRegex(), "")
        val der = Base64.getDecoder().decode(cleaned)
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(der))
    }
}
