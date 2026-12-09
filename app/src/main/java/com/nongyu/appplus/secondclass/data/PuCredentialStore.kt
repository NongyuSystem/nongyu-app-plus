package com.nongyu.appplus.secondclass.data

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
 * i川农（PU）账号密码与「自动登录」开关的本地加密存储（Keystore AES/GCM）。
 */
class PuCredentialStore(context: Context) {

    data class StoredCredential(
        val loginName: String,
        val password: String,
        val autoLogin: Boolean,
    )

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): StoredCredential? {
        val accEnc = prefs.getString(KEY_ACCOUNT, null) ?: return null
        val pwdEnc = prefs.getString(KEY_PASSWORD, null) ?: return null
        val autoLogin = prefs.getBoolean(KEY_AUTO_LOGIN, false)
        return runCatching {
            StoredCredential(
                loginName = decrypt(accEnc),
                password = decrypt(pwdEnc),
                autoLogin = autoLogin,
            )
        }.onFailure {
            clear()
        }.getOrNull()
    }

    fun save(loginName: String, password: String, autoLogin: Boolean) {
        if (loginName.isBlank() || password.isBlank()) return
        runCatching {
            val accEnc = encrypt(loginName)
            val pwdEnc = encrypt(password)
            prefs.edit()
                .putString(KEY_ACCOUNT, accEnc)
                .putString(KEY_PASSWORD, pwdEnc)
                .putBoolean(KEY_AUTO_LOGIN, autoLogin)
                .apply()
        }
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_ACCOUNT)
            .remove(KEY_PASSWORD)
            .remove(KEY_AUTO_LOGIN)
            .apply()
    }

    private fun obtainKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)
            ?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, obtainKey())
        val iv = cipher.iv
        require(iv.size == IV_SIZE)
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + body, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val raw = Base64.decode(stored, Base64.NO_WRAP)
        require(raw.size > IV_SIZE)
        val iv = raw.copyOfRange(0, IV_SIZE)
        val body = raw.copyOfRange(IV_SIZE, raw.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, obtainKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }

    companion object {
        private const val PREFS_NAME = "nongyu_pu_cred"
        private const val KEY_ACCOUNT = "account"
        private const val KEY_PASSWORD = "password"
        private const val KEY_AUTO_LOGIN = "auto_login"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "nongyu_pu_cred_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        private const val GCM_TAG_BITS = 128
    }
}
