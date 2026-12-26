package com.yanlisdefteri.data.settings

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface KeyCipher {
    fun encrypt(plain: String): String

    /** Anahtar kaybolmuş ya da metin bozuksa null; kullanıcıdan yeniden istenir. */
    fun decrypt(encrypted: String): String?
}

/** AES/GCM; çıktı "IV uzunluğu, IV, şifreli metin" baytlarının Base64 biçimidir. */
class AesGcmKeyCipher(
    private val discard: () -> Unit,
    private val key: () -> SecretKey,
) : KeyCipher {
    override fun encrypt(plain: String): String =
        try {
            seal(plain)
        } catch (ignored: UnrecoverableKeyException) {
            sealWithNewKey(plain)
        } catch (ignored: InvalidKeyException) {
            sealWithNewKey(plain)
        }

    // Bozuk anahtar kaydı kalırsa bir daha hiç şifrelenemez.
    private fun sealWithNewKey(plain: String): String {
        discard()
        return seal(plain)
    }

    private fun seal(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val bytes = byteArrayOf(iv.size.toByte()) + iv + cipher.doFinal(plain.toByteArray())
        return Base64.getEncoder().encodeToString(bytes)
    }

    override fun decrypt(encrypted: String): String? =
        try {
            open(Base64.getDecoder().decode(encrypted))
        } catch (ignored: GeneralSecurityException) {
            null
        } catch (ignored: IllegalArgumentException) {
            null
        } catch (ignored: ProviderException) {
            null
        } catch (ignored: IOException) {
            null
        }

    private fun open(bytes: ByteArray): String? {
        val ivSize = bytes.firstOrNull()?.toInt() ?: 0
        if (ivSize <= 0 || bytes.size <= ivSize + 1) return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 1, ivSize))
        return String(cipher.doFinal(bytes, ivSize + 1, bytes.size - ivSize - 1))
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}

/** Anahtar malzemesi Android Keystore'da üretilir ve oradan hiç çıkmaz. */
object AndroidKeystoreKey {
    private const val PROVIDER = "AndroidKeyStore"
    private const val ALIAS = "yanlisdefteri_api_key"
    private const val KEY_BITS = 256

    @Synchronized
    fun delete() = keyStore().deleteEntry(ALIAS)

    @Synchronized
    fun get(): SecretKey {
        val store = keyStore()
        val existing = store.getKey(ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        val spec =
            KeyGenParameterSpec
                .Builder(ALIAS, purposes)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(spec)
            generateKey()
        }
    }

    private fun keyStore() = KeyStore.getInstance(PROVIDER).apply { load(null) }
}
