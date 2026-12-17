package com.yondaramadani.myscanner.premium

import android.content.Context

class PremiumStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isPremium(): Boolean = prefs.getBoolean(KEY_UNLOCKED, false)

    fun unlock() {
        prefs.edit().putBoolean(KEY_UNLOCKED, true).apply()
    }

    companion object {
        private const val PREFS = "premium"
        private const val KEY_UNLOCKED = "unlocked"
    }
}
