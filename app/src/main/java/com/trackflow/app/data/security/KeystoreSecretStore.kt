package com.trackflow.app.data.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SecretStore {
    val hasToken: StateFlow<Boolean>
    suspend fun token(): String?
    suspend fun saveToken(token: String)
    suspend fun clear()
}

/**
 * GitHub tokens are encrypted with an AES-256-GCM key that never leaves the
 * Android Keystore. Only the IV + ciphertext are written to private storage.
 * There is deliberately no plaintext fallback.
 */
class KeystoreSecretStore(context: Context) : SecretStore {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val hasTokenState = MutableStateFlow(prefs.contains(KEY_CIPHERTEXT))
    override val hasToken: StateFlow<Boolean> = hasTokenState.asStateFlow()

    override suspend fun token(): String? = withContext(Dispatchers.IO) {
        val payload = prefs.getString(KEY_CIPHERTEXT, null) ?: return@withContext null
        runCatching {
            val parts = payload.split(':')
            require(parts.size == 2)
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrElse {
            // A key can be invalidated (for example after a lock-screen change).
            // Never fall back to plaintext; clear the unusable credential instead.
            clearBlocking()
            null
        }
    }

    override suspend fun saveToken(token: String) = withContext(Dispatchers.IO) {
        require(token.isNotBlank()) { "Token must not be blank" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val payload = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        prefs.edit().putString(KEY_CIPHERTEXT, payload).apply()
        hasTokenState.value = true
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        clearBlocking()
    }

    private fun clearBlocking() {
        prefs.edit().remove(KEY_CIPHERTEXT).apply()
        hasTokenState.value = false
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFS_NAME = "trackflow_secure_credentials"
        const val KEY_CIPHERTEXT = "github_token_ciphertext"
        const val KEY_ALIAS = "trackflow_github_token_key"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
