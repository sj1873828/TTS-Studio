package com.example.browser

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64

class WebAuthCache private constructor(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("browser_http_auth_cache", Context.MODE_PRIVATE)

    fun saveCredentials(host: String, realm: String?, user: String, pass: String) {
        val key = buildKey(host, realm)
        val combined = "$user:$pass"
        val encoded = Base64.encodeToString(combined.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        prefs.edit().putString(key, encoded).apply()
    }

    fun getCredentials(host: String, realm: String?): Pair<String, String>? {
        val key = buildKey(host, realm)
        var encoded = prefs.getString(key, null)
        if (encoded == null && !realm.isNullOrBlank()) {
            // Fallback to host only
            encoded = prefs.getString(buildKey(host, null), null)
        }
        if (encoded.isNullOrBlank()) return null
        return try {
            val decoded = String(Base64.decode(encoded, Base64.NO_WRAP), Charsets.UTF_8)
            val parts = decoded.split(":", limit = 2)
            if (parts.size == 2) Pair(parts[0], parts[1]) else null
        } catch (_: Exception) {
            null
        }
    }

    fun clearCredentials(host: String, realm: String?) {
        val key = buildKey(host, realm)
        prefs.edit().remove(key).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun buildKey(host: String, realm: String?): String {
        val cleanHost = host.trim().lowercase()
        val cleanRealm = realm?.trim()?.lowercase() ?: ""
        return if (cleanRealm.isNotBlank()) "auth_${cleanHost}_$cleanRealm" else "auth_$cleanHost"
    }

    companion object {
        @Volatile
        private var INSTANCE: WebAuthCache? = null

        fun getInstance(context: Context): WebAuthCache {
            return INSTANCE ?: synchronized(this) {
                val instance = WebAuthCache(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
