package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM encrypted store for short-lived OAuth tokens.
 * Tokens are never written in plaintext, never synced to Firestore, and never logged.
 */
class SecureTokenStore(context: Context, userId: String) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "dtd_secure_tokens_$userId",
        Context.MODE_PRIVATE,
    )
    private val keyAlias = "dtd_gmail_aes_key_$userId"

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun saveAccessToken(accountEmail: String, accessToken: String, expiresAtMillis: Long = System.currentTimeMillis() + 50 * 60_000L) {
        val keyName = tokenKey(accountEmail)
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val payload = "$expiresAtMillis::$accessToken".toByteArray(Charsets.UTF_8)
            val encrypted = cipher.doFinal(payload)
            val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(encrypted, Base64.NO_WRAP)
            prefs.edit().putString(keyName, encoded).apply()
        }
    }

    fun getAccessToken(accountEmail: String, allowExpired: Boolean = false): String? {
        val raw = prefs.getString(tokenKey(accountEmail), null) ?: return null
        return runCatching {
            val parts = raw.split(":")
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            val plain = String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            val sep = plain.indexOf("::")
            if (sep <= 0) return null
            val expiresAt = plain.substring(0, sep).toLongOrNull() ?: 0L
            val token = plain.substring(sep + 2)
            if (!allowExpired && System.currentTimeMillis() > expiresAt) null else token
        }.getOrNull()
    }

    fun clearToken(accountEmail: String) {
        prefs.edit().remove(tokenKey(accountEmail)).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun tokenKey(email: String): String =
        "tok_" + email.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_")

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
