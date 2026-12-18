package ai.lab.remotetextedit.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

/** A fresh identifier for anything the app stores. */
fun newId(): String = UUID.randomUUID().toString()

/** How the app proves who it is to the server. */
@Serializable
enum class AuthType {
    PUBLIC_KEY,
    PASSWORD,
}

/** The key kinds the app can make. */
@Serializable
enum class KeyAlgorithm(val displayName: String) {
    ED25519("ED25519"),
    ECDSA_P256("ECDSA (NIST P-256)"),
    RSA_4096("RSA 4096"),
    RSA_2048("RSA 2048"),
}

/**
 * One server the app can talk to.
 *
 * The password is never written down in the clear: [passwordCipher] holds the
 * encrypted blob, and the plain text only ever exists inside the process.
 */
@Serializable
data class ServerProfile(
    val id: String = newId(),
    val label: String = "",
    val host: String = "",
    val port: Int = 22,
    val username: String = "",
    val authType: AuthType = AuthType.PUBLIC_KEY,
    val keyId: String? = null,
    val passwordCipher: String? = null,
    val hostKeyFingerprint: String? = null,
    val lastDirectory: String = "~",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val displayName: String
        get() = label.ifBlank { "$username@$host" }

    val endpoint: String
        get() = if (port == 22) host else "$host:$port"
}

/**
 * One ssh key pair the app made.
 *
 * [privateKeyCipher] holds the openssh format private key, encrypted with a
 * key that never leaves the phone's keystore.
 */
@Serializable
data class SshKeyRecord(
    val id: String = newId(),
    val name: String = "",
    val algorithm: KeyAlgorithm = KeyAlgorithm.ED25519,
    val publicKey: String = "",
    val privateKeyCipher: String = "",
    val passphraseCipher: String? = null,
    val fingerprint: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * A file or a folder the user marked as worth keeping.
 */
@Serializable
data class StarEntry(
    val id: String = newId(),
    val profileId: String,
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val starredAt: Long = System.currentTimeMillis(),
)
