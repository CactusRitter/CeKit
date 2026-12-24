package com.ce.kit.net

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * The key of a closed box on the server `ce-sync` (see Ce/sync-worker): whoever has it can read what is inside. It goes from
 * one device to another only by its [code], never through the server, which sees neither the names nor the contents.
 */
class BoxKey private constructor(val id: String, private val secret: ByteArray) {
    /** What the server asks for to let somebody read. It says nothing about the key of the contents. */
    val read: String by lazy { encode(derive("read")) }
    /** For a box where every device writes: who has the code can also change what is inside. */
    val write: String by lazy { encode(derive("write")) }
    private val contents by lazy { SecretKeySpec(derive("contents"), "AES") }
    private val names by lazy { derive("names") }

    /** The name [name] has on the server. */
    fun name(name: String): String = encode(hmac(names, name))

    /** What the other device scans. */
    fun code(app: String): String = "$app:$VERSION:$id${encode(secret)}"

    fun seal(name: String, plain: ByteArray): ByteArray {
        val packed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(plain) } }.toByteArray()
        val cipher = Cipher.getInstance(AES).apply { init(Cipher.ENCRYPT_MODE, contents, GCMParameterSpec(128, random(NONCE))); updateAAD(bound(name)) }
        return cipher.iv + cipher.doFinal(packed)
    }

    /** Throws [IOException] if it was not sealed with this key, for this name, exactly as it is. */
    fun open(name: String, sealed: ByteArray): ByteArray = try {
        val cipher = Cipher.getInstance(AES).apply { init(Cipher.DECRYPT_MODE, contents, GCMParameterSpec(128, sealed, 0, NONCE)); updateAAD(bound(name)) }
        GZIPInputStream(ByteArrayInputStream(cipher.doFinal(sealed, NONCE, sealed.size - NONCE))).use { it.readBytes() }
    } catch (e: GeneralSecurityException) {
        throw IOException("a sealed part could not be opened", e)
    } catch (e: IllegalArgumentException) {
        throw IOException("a sealed part is cut short", e)
    }

    // Tied to its box and its name: the server cannot hand out one part in place of another.
    private fun bound(name: String) = "$id/$name".toByteArray()
    private fun derive(what: String) = hmac(secret, what)

    companion object {
        private const val VERSION = 1
        private const val AES = "AES/GCM/NoPadding"
        private const val NONCE = 12

        fun random(size: Int) = ByteArray(size).also { SecureRandom().nextBytes(it) }
        fun encode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        private fun hmac(key: ByteArray, text: String) = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(text.toByteArray())

        fun new() = BoxKey(encode(random(16)), random(32))

        /** The key in a scanned or pasted [code], or null if it is not one of [app]. */
        fun of(code: String, app: String): BoxKey? {
            val found = Regex("^${Regex.escape(app)}:$VERSION:([A-Za-z0-9_-]{22})([A-Za-z0-9_-]{43})$").matchEntire(code.trim()) ?: return null
            return runCatching { BoxKey(found.groupValues[1], Base64.getUrlDecoder().decode(found.groupValues[2])) }.getOrNull()
        }
    }
}

/** The box is no longer there, or no longer lets this device in: trying again changes nothing. */
class BoxGoneException(status: Int) : IOException("the box answered $status")

/** A box on the server at [base]. [writer] is the secret that lets this device write; without it, it only reads. */
class Box(private val http: OkHttpClient, private val base: String, private val appKey: String, private val key: BoxKey, private val writer: String? = null) {
    /** Makes the box on the server; if it is already there and it is this one's, nothing happens. */
    suspend fun create() { ask("PUT", null, JSONObject().put("read", sha(key.read)).toString().toRequestBody(JSON)) { } }

    /** What there is, by its name on the server ([BoxKey.name]), each with a mark that changes when it does. */
    suspend fun list(): Map<String, String> = ask("GET", null) { body -> JSONObject(body.toString(Charsets.UTF_8)).let { o -> o.keys().asSequence().associateWith(o::getString) } }

    suspend fun get(name: String): ByteArray = key.open(name, ask("GET", key.name(name)) { it })
    /** Returns the mark it now has in [list]. */
    suspend fun put(name: String, plain: ByteArray): String =
        ask("PUT", key.name(name), key.seal(name, plain).toRequestBody(BYTES)) { JSONObject(it.toString(Charsets.UTF_8)).optString("tag") }

    /** Takes out what has this name on the server. */
    suspend fun remove(hidden: String) { ask("DELETE", hidden) { } }

    /** Empties and closes the box, for every device. */
    suspend fun erase() { ask("DELETE", null) { } }

    private suspend fun <T> ask(method: String, hidden: String?, body: RequestBody? = null, read: (ByteArray) -> T): T = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("$base/v1/${key.id}" + (hidden?.let { "/$it" } ?: "")).method(method, body)
            .header("X-App", appKey).header("Authorization", "Bearer " + (writer ?: key.read)).build()
        http.newCall(request).execute().use { answer ->
            if (answer.code == 403 || answer.code == 404) throw BoxGoneException(answer.code)
            if (!answer.isSuccessful) throw IOException("the server answered ${answer.code}")
            read(answer.body.bytes())
        }
    }

    private fun sha(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        val JSON = "application/json".toMediaType()
        val BYTES = "application/octet-stream".toMediaType()
    }
}
