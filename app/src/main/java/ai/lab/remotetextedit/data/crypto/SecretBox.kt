package ai.lab.remotetextedit.data.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The lockbox for everything the app must not write down in the clear:
 * the private keys and the server passwords.
 *
 * The key that does the work lives in the android keystore, which means it
 * is held by the platform and not by the app's own storage. The app can only
 * ask the keystore to use it, and only while the screen is unlocked.
 */
class SecretBox {

    private val alias = "remote-textedit.master.v1"

    private val keyStore: KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun masterKey(): SecretKey {
        val existing = keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    /** Encrypts [plain] and returns it as one base64 blob. */
    fun encrypt(plain: ByteArray): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey())
        val iv = cipher.iv
        val body = cipher.doFinal(plain)
        val out = ByteArray(1 + iv.size + body.size)
        out[0] = iv.size.toByte()
        iv.copyInto(out, 1)
        body.copyInto(out, 1 + iv.size)
        return Base64.getEncoder().encodeToString(out)
    }

    /** Opens a blob that came out of [encrypt]. */
    fun decrypt(blob: String): ByteArray {
        val raw = Base64.getDecoder().decode(blob)
        require(raw.isNotEmpty()) { "empty secret" }
        val ivSize = raw[0].toInt() and 0xFF
        require(ivSize in 1..raw.size - 2) { "corrupt secret" }
        val iv = raw.copyOfRange(1, 1 + ivSize)
        val body = raw.copyOfRange(1 + ivSize, raw.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, masterKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(body)
    }
}
