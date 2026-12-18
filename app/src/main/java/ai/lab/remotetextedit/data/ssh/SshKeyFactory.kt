package ai.lab.remotetextedit.data.ssh

import ai.lab.remotetextedit.data.model.KeyAlgorithm
import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Base64

/**
 * Makes the ssh key pairs.
 *
 * The keys are made in the openssh format, so the public key can be pasted
 * straight into the server's `authorized_keys` and the private key can be
 * used by the app itself without a conversion step.
 */
object SshKeyFactory {

    /** What came out of a generation run. */
    data class Generated(
        val algorithm: KeyAlgorithm,
        val publicKey: String,
        val privateKeyPem: String,
        val fingerprint: String,
    )

    /**
     * Makes a new key pair.
     *
     * When [passphrase] is given, the private key is written encrypted with
     * it; when it is not, the private key is written in the clear, which is
     * what the app itself wants because the phone's keystore is what keeps
     * it safe.
     */
    fun generate(
        algorithm: KeyAlgorithm,
        comment: String,
        passphrase: CharArray? = null,
    ): Generated {
        val jsch = JSch.getInstance()
        val pair: KeyPair = when (algorithm) {
            KeyAlgorithm.ED25519 -> KeyPair.genKeyPair(jsch, KeyPair.ED25519)
            KeyAlgorithm.ECDSA_P256 -> KeyPair.genKeyPair(jsch, KeyPair.ECDSA, 256)
            KeyAlgorithm.RSA_4096 -> KeyPair.genKeyPair(jsch, KeyPair.RSA, 4096)
            KeyAlgorithm.RSA_2048 -> KeyPair.genKeyPair(jsch, KeyPair.RSA, 2048)
        }
        pair.setPublicKeyComment(comment)

        val publicOut = ByteArrayOutputStream()
        pair.writePublicKey(publicOut, comment)

        val privateOut = ByteArrayOutputStream()
        val passphraseBytes = passphrase?.let { String(it).toByteArray(Charsets.UTF_8) }
        pair.writeOpenSSHv1PrivateKey(privateOut, passphraseBytes)

        return Generated(
            algorithm = algorithm,
            publicKey = publicOut.toString(Charsets.UTF_8.name()).trim(),
            privateKeyPem = privateOut.toString(Charsets.UTF_8.name()),
            fingerprint = fingerprintOf(pair.getPublicKeyBlob()),
        )
    }

    /** The `SHA256:...` fingerprint of a public key blob, the way ssh-keygen prints it. */
    fun fingerprintOf(blob: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(blob)
        val encoded = Base64.getEncoder().withoutPadding().encodeToString(digest)
        return "SHA256:$encoded"
    }
}
