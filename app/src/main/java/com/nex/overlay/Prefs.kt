package com.nex.overlay

import android.content.Context
import android.net.Uri

object Prefs {
    const val DEFAULT_URL = "https://www.google.com"

    private fun sp(c: Context) = c.getSharedPreferences("nex_overlay", Context.MODE_PRIVATE)

    fun url(c: Context): String = sp(c).getString("url", DEFAULT_URL) ?: DEFAULT_URL

    fun setUrl(c: Context, v: String) {
        sp(c).edit().putString("url", v).apply()
    }

    fun bar(c: Context): Boolean = sp(c).getBoolean("bar", true)

    fun setBar(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("bar", v).apply()
    }

    fun round(c: Context): Boolean = sp(c).getBoolean("round", true)

    fun setRound(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("round", v).apply()
    }

    fun normalize(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return DEFAULT_URL
        val lower = t.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) return t
        val looksLikeHost = !t.contains(' ') && (t.contains('.') || lower.startsWith("localhost"))
        return if (looksLikeHost) "https://$t"
        else "https://www.google.com/search?q=" + Uri.encode(t)
    }
}
