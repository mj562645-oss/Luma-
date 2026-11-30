package com.luma.core.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Small secrets store backed by the Android Keystore. Implemented by [AndroidKeystoreSecretStore]. */
interface SecretStore {
    fun put(key: String, value: ByteArray)
    fun get(key: String): ByteArray?
    fun contains(key: String): Boolean
    fun remove(key: String)
    fun clear()
}

/**
 * AES-256-GCM secrets, with the key held inside the Android Keystore.
 *
 * The key never leaves the Keystore and is never serialised, so the ciphertext stored in
 * the app's private preferences file is useless without this device and this install.
 * Luma OS keeps almost nothing here today (there is no account and therefore no token),
 * but the assistant IPC contract needs a home for a future pairing secret that is not a
 * plain `SharedPreferences` string.
 *
 * Every operation fails soft: a Keystore error returns `null`/`false` instead of
 * crashing, and the caller re-creates the secret.
 */
class AndroidKeystoreSecretStore(
    context: Context,
    private val alias: String = DEFAULT_ALIAS,
) : SecretStore {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun put(key: String, value: ByteArray) {
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(value)
            val iv = cipher.iv ?: return
            val editor = preferences.edit()
            editor.putString(storageKey(key), encode(iv) + IV_SEPARATOR + encode(encrypted))
            editor.apply()
        }
    }

    override fun get(key: String): ByteArray? {
        val stored = preferences.getString(storageKey(key), null) ?: return null
        val separatorIndex = stored.indexOf(IV_SEPARATOR)
        if (separatorIndex <= 0) return null
        return runCatching {
            val iv = decode(stored.substring(0, separatorIndex))
            val encrypted = decode(stored.substring(separatorIndex + IV_SEPARATOR.length))
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(encrypted)
        }.getOrNull()
    }

    override fun contains(key: String): Boolean = preferences.contains(storageKey(key))

    override fun remove(key: String) {
        preferences.edit().remove(storageKey(key)).apply()
    }

    override fun clear() {
        val editor = preferences.edit()
        preferences.all.keys.filter { it.startsWith(KEY_PREFIX) }.forEach { editor.remove(it) }
        editor.apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }

        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .build()

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    private fun storageKey(key: String): String = KEY_PREFIX + key

    private fun encode(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.NO_PADDING)

    private fun decode(text: String): ByteArray =
        Base64.decode(text, Base64.NO_WRAP or Base64.NO_PADDING)

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val DEFAULT_ALIAS = "luma.master.v1"
        const val PREFERENCES_NAME = "luma_secure_store"
        const val KEY_PREFIX = "secret."
        const val IV_SEPARATOR = ":"
        const val GCM_TAG_BITS = 128
        const val KEY_SIZE_BITS = 256
    }
}

/**
 * Verifies that a calling package is signed with the certificate Luma trusts.
 *
 * This is the basis of the Luma Assistant trust model. The assistant's bound service is
 * exported (another process must be able to bind it) but protected by a `signature`
 * level permission; every request is additionally checked here so a same-device app
 * cannot impersonate the assistant even if the platform check were bypassed.
 */
class PackageSignatureVerifier(private val context: Context) {

    /**
     * @param packageName the package claiming to be the caller
     * @param trustedCertificateSha256 lowercase hex SHA-256 of the accepted signing cert
     */
    fun isTrusted(packageName: String, trustedCertificateSha256: String): Boolean {
        if (trustedCertificateSha256.isBlank()) return false
        val actual = certificateSha256(packageName) ?: return false
        return actual.equals(trustedCertificateSha256, ignoreCase = true)
    }

    /** SHA-256 of the package's current signing certificate as lowercase hex, or `null`. */
    fun certificateSha256(packageName: String): String? {
        val signature = runCatching { firstSignature(packageName) }.getOrNull() ?: return null
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.digest(signature.toByteArray())
                .joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xff) }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun firstSignature(packageName: String): android.content.pm.Signature? {
        val packageManager = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo
                ?.apkContentsSigners
                ?.firstOrNull()
        } else {
            packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                .signatures
                ?.firstOrNull()
        }
    }
}
