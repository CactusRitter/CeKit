package com.ce.kit.auth

/**
 * Gives an API client a valid access token for one account of the [store]: it loads the saved tokens, lets the
 * provider's own [refresh] (Google's or Microsoft's `freshAccessToken`; null = the user must sign in again) renew them
 * when needed and saves what comes back. Each app decides under which key it keeps an account's tokens.
 */
class TokenProvider(private val store: TokenStore) {
    /**
     * @param forceRefresh the server just refused the token: it is thrown away so that a new one is asked for.
     */
    suspend fun accessToken(key: String, forceRefresh: Boolean = false, refresh: suspend (Tokens) -> Tokens?): String? {
        val current = store.load(key) ?: return null
        val base = if (forceRefresh) current.copy(accessToken = null) else current
        val fresh = refresh(base) ?: return null
        if (fresh !== current) store.save(key, fresh)
        return fresh.accessToken
    }

    /**
     * What proves to a server of ours whose account this is: an OpenID ID token the provider has just signed. It says the
     * address and which app asked for it, and opens nothing (it is not an access token). Null if the user must sign in again.
     */
    suspend fun idToken(key: String, refresh: suspend (Tokens) -> Tokens?): String? {
        val current = store.load(key) ?: return null
        val fresh = refresh(current.copy(accessToken = null)) ?: return null
        store.save(key, fresh)
        return fresh.idToken
    }
}
