package com.ce.kit.share

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.ce.kit.net.KeyVault

/** Where the key of the box is kept: sealed by Android's own key store ([PhoneSecrets]), except in the tests. */
interface Secrets {
    fun load(name: String): String?
    fun save(name: String, value: String)
    fun clear(name: String)
}

/** [alias]: the key in Android's key store; [prefsName]: the file with what it seals (leave it out of Android's own backup). */
class PhoneSecrets(context: Context, alias: String, prefsName: String) : Secrets {
    private val vault = KeyVault(alias)
    private val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    override fun load(name: String): String? = runCatching { prefs.getString("$name.secret", null)?.let(vault::decrypt) }.getOrNull()
    override fun save(name: String, value: String) { prefs.edit().putString("$name.secret", vault.encrypt(value)).commit() }
    override fun clear(name: String) { prefs.edit().remove("$name.secret").commit() }
}

/** What the person calls this device, or its model. */
fun deviceName(context: Context): String =
    Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() } ?: Build.MODEL
