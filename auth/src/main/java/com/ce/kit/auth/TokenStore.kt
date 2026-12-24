package com.ce.kit.auth

import android.content.Context
import com.ce.kit.net.KeyVault

/**
 * OAuth tokens of one account. [idToken] is there only when they have just been issued (see [TokenProvider.idToken]); it is
 * not saved.
 */
data class Tokens(val refreshToken: String?, val accessToken: String?, val expiresAtMillis: Long, val idToken: String? = null)

/**
 * Keeps OAuth tokens encrypted with an AES-GCM key that lives in the Android Keystore
 * (it never leaves secure hardware). Tokens are never written in plain text nor logged.
 * [alias] (Keystore) and [prefsName] are required and per app: changing either signs every user out.
 */
class TokenStore(context: Context, alias: String, prefsName: String) {
    private val vault = KeyVault(alias)
    private val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    fun save(accountId: String, tokens: Tokens) {
        prefs.edit()
            .putString("$accountId.refresh", tokens.refreshToken?.let(vault::encrypt))
            .putString("$accountId.access", tokens.accessToken?.let(vault::encrypt))
            .putLong("$accountId.expires", tokens.expiresAtMillis)
            .apply()
    }

    fun load(accountId: String): Tokens? {
        val refresh = prefs.getString("$accountId.refresh", null)
        val access = prefs.getString("$accountId.access", null)
        if (refresh == null && access == null) return null
        return try {
            Tokens(refresh?.let(vault::decrypt), access?.let(vault::decrypt), prefs.getLong("$accountId.expires", 0L))
        } catch (_: Exception) {
            null // key lost or data corrupted: the account will ask to sign in again
        }
    }

    fun clear(accountId: String) {
        prefs.edit().remove("$accountId.refresh").remove("$accountId.access").remove("$accountId.expires")
            .remove("$accountId.secret").apply()
    }

    /** One more encrypted value for an account (the IMAP settings with the password). */
    fun saveSecret(accountId: String, value: String) {
        prefs.edit().putString("$accountId.secret", vault.encrypt(value)).apply()
    }

    fun loadSecret(accountId: String): String? = try {
        prefs.getString("$accountId.secret", null)?.let(vault::decrypt)
    } catch (_: Exception) {
        null
    }
}
