package com.nongyu.appplus.secondclass.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nongyu.appplus.net.core.NongyuLogger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * i川农（PU 平台）`x-access-token` 的**加密持久存储**。
 *
 * 结构照抄 [com.nongyu.appplus.webvpn.data.WebVpnCredentialStore]：
 * DataStore 落盘 + 自管 Keystore AES/GCM，惰性打开、读取容错、损坏容错。
 * 三个必须分开的标识（见 WebVpnCredentialStore 类注释）：
 * - DataStore：`nongyu_secure_pu`（不同文件）
 * - Keystore 别名：`nongyu_pu_token_aead_key`（不同别名）
 * - 存的内容：PU token（不是账号密码，不是会话令牌）
 *
 * ## 安全边界
 * - 明文只在内存短暂存在；落盘永远是 base64(IV ‖ ciphertext)；
 * - **绝不打印 token、绝不进日志**；
 * - 提供 [clear] 供退出登录 / token 失效时清除。
 *
 * @param context 用 `applicationContext`，防泄漏。
 */
class PuTokenStore(
    private val context: Context,
    private val logger: NongyuLogger = NongyuLogger.Noop,
) {

    @Volatile
    private var opened = false

    private fun ensureReady(): Boolean {
        if (opened) return true
        synchronized(this) {
            if (opened) return true
            return try {
                obtainKey()
                opened = true
                true
            } catch (e: GeneralSecurityException) {
                logged("PU token 存储打开失败，按未保存处理", e)
                false
            } catch (e: IOException) {
                logged("PU token 存储打开失败（IO），按未保存处理", e)
                false
            } catch (e: RuntimeException) {
                logged("PU token 存储打开失败（运行时），按未保存处理", e)
                false
            }
        }
    }

    /** 读取已保存的 token；没有任何有效记录时返回 `null`。 */
    fun read(): String? {
        if (!ensureReady()) return null
        return try {
            val enc = runBlocking {
                context.puTokenDataStore.data.first()[stringPreferencesKey(KEY_TOKEN)]
            }
            if (enc.isNullOrEmpty()) null else decrypt(enc)
        } catch (e: GeneralSecurityException) {
            logged("PU token 解密失败，视为未保存并清空", e)
            clearQuietly()
            null
        } catch (e: IOException) {
            logged("PU token 读取失败（IO/文件损坏），视为未保存", e)
            clearQuietly()
            null
        } catch (e: RuntimeException) {
            logged("PU token 解密失败（运行时），视为未保存并清空", e)
            clearQuietly()
            null
        }
    }

    /** 加密保存 token。失败不抛，只记日志。 */
    fun save(token: String) {
        if (token.isBlank()) return
        if (!ensureReady()) {
            logged("PU token 存储不可用，未保存", null)
            return
        }
        try {
            val enc = encrypt(token)
            runBlocking { context.puTokenDataStore.edit { it[stringPreferencesKey(KEY_TOKEN)] = enc } }
            logged("PU token 已加密保存", null)
        } catch (e: GeneralSecurityException) {
            logged("PU token 加密失败，未保存", e)
        } catch (e: IOException) {
            logged("PU token 写入失败（IO），未保存", e)
        } catch (e: RuntimeException) {
            logged("PU token 加密失败（运行时），未保存", e)
        }
    }

    /** 删除 token（退出登录 / token 失效时调用）。 */
    fun clear() {
        if (!ensureReady()) return
        clearQuietly()
    }

    private fun clearQuietly() {
        try {
            runBlocking { context.puTokenDataStore.edit { it.remove(stringPreferencesKey(KEY_TOKEN)) } }
        } catch (e: IOException) {
            logged("清空 PU token 失败（IO）", e)
        } catch (e: RuntimeException) {
            logged("清空 PU token 失败", e)
        }
    }

    // ---------------- 加密层（与 WebVpnCredentialStore 完全一致） ----------------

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
        require(iv.size == IV_SIZE) { "GCM IV 长度异常：${iv.size}" }
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + body, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val raw = Base64.decode(stored, Base64.NO_WRAP)
        require(raw.size > IV_SIZE) { "密文长度不足以容纳 IV" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            obtainKey(),
            GCMParameterSpec(GCM_TAG_BITS, raw.copyOfRange(0, IV_SIZE)),
        )
        return String(cipher.doFinal(raw.copyOfRange(IV_SIZE, raw.size)), Charsets.UTF_8)
    }

    private fun logged(message: String, throwable: Throwable?) {
        // 只记动作结果，绝不记 token 值。
        logger.log(NongyuLogger.Level.INFO, message, throwable)
    }

    companion object {
        const val DATASTORE_NAME: String = "nongyu_secure_pu"
        /** 必须与其它凭据（会话 / WebVPN）别名不同。 */
        const val KEY_ALIAS: String = "nongyu_pu_token_aead_key"
        const val KEY_TOKEN: String = "pu_token"
        val BACKUP_EXCLUDE_PATH: String get() = "datastore/$DATASTORE_NAME.preferences_pb"

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        private const val GCM_TAG_BITS = 128
    }
}

/** DataStore 必须全局唯一（同名重复创建会抛异常），放文件级。 */
private val Context.puTokenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = PuTokenStore.DATASTORE_NAME,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)
