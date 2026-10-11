package com.mirabelle.app.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

actual object AuthCredentialStore {
    private const val PREFS_NAME = "mirabelle_auth"
    private const val LEGACY_AUTH_HEADER_KEY = "authorization_header"
    private const val CIPHERTEXT_KEY = "authorization_header_ciphertext"
    private const val IV_KEY = "authorization_header_iv"
    private const val KEY_ALIAS = "mirabelle_auth_header_key"
    private const val KEYSTORE_NAME = "AndroidKeyStore"
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private var context: Context? = null

    fun initialize(context: Context) {
        this.context = context.applicationContext
        ExternalUrlLauncher.initialize(context)
    }

    actual fun loadAuthorizationHeader(): String? {
        val prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return null
        val ciphertext = prefs.getString(CIPHERTEXT_KEY, null)
        val iv = prefs.getString(IV_KEY, null)
        if (!ciphertext.isNullOrBlank() && !iv.isNullOrBlank()) {
            return runCatching { decrypt(ciphertext, iv) }
                .onFailure { clearStoredHeader() }
                .getOrNull()
        }

        val legacyHeader = prefs.getString(LEGACY_AUTH_HEADER_KEY, null)?.takeIf { it.isNotBlank() }
        if (legacyHeader != null) {
            saveAuthorizationHeader(legacyHeader)
            prefs.edit().remove(LEGACY_AUTH_HEADER_KEY).apply()
        }
        return legacyHeader
    }

    actual fun saveAuthorizationHeader(header: String?) {
        if (header.isNullOrBlank()) {
            clearStoredHeader()
        } else {
            val (ciphertext, iv) = encrypt(header)
            context
                ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ?.edit()
                ?.putString(CIPHERTEXT_KEY, ciphertext)
                ?.putString(IV_KEY, iv)
                ?.remove(LEGACY_AUTH_HEADER_KEY)
                ?.apply()
        }
    }

    private fun clearStoredHeader() {
        context
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(CIPHERTEXT_KEY)
            ?.remove(IV_KEY)
            ?.remove(LEGACY_AUTH_HEADER_KEY)
            ?.apply()
    }

    fun readHostedSession(): com.mirabelle.shared.auth.HostedSessionRecord? {
        val prefs = requireNotNull(context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ciphertext = prefs.getString("hosted_ciphertext", null) ?: return null
        val iv = prefs.getString("hosted_iv", null) ?: return null
        return runCatching {
                kotlinx.serialization.json.Json.decodeFromString<
                    com.mirabelle.shared.auth.HostedSessionRecord
                >(
                    decrypt(ciphertext, iv)
                )
            }
            .getOrElse {
                writeHostedSession(null)
                null
            }
    }

    fun writeHostedSession(record: com.mirabelle.shared.auth.HostedSessionRecord?) {
        val edit =
            requireNotNull(context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        if (record == null) {
            edit.remove("hosted_ciphertext").remove("hosted_iv")
        } else {
            val (ciphertext, iv) =
                encrypt(
                    kotlinx.serialization.json.Json.encodeToString(
                        com.mirabelle.shared.auth.HostedSessionRecord.serializer(),
                        record,
                    )
                )
            edit.putString("hosted_ciphertext", ciphertext).putString("hosted_iv", iv)
        }
        check(edit.commit()) { "Could not save the encrypted session" }
    }

    private fun encrypt(header: String): Pair<String, String> {
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        return encode(cipher.doFinal(header.encodeToByteArray())) to encode(cipher.iv)
    }

    private fun decrypt(ciphertext: String, iv: String): String {
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, decode(iv)))
        return cipher.doFinal(decode(ciphertext)).decodeToString()
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_NAME).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let {
            return it
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_NAME)
        generator.init(
            KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(value: String): ByteArray = Base64.decode(value, Base64.NO_WRAP)
}

actual object ExternalUrlLauncher {
    private var context: Context? = null

    fun initialize(context: Context) {
        this.context = context.applicationContext
    }

    actual fun open(url: String) {
        val intent =
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context?.startActivity(intent)
    }
}
