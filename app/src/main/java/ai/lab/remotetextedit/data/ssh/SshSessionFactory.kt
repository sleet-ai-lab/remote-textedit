package ai.lab.remotetextedit.data.ssh

import ai.lab.remotetextedit.data.local.KeyRepository
import ai.lab.remotetextedit.data.local.ProfileRepository
import ai.lab.remotetextedit.data.model.AuthType
import ai.lab.remotetextedit.data.model.ServerProfile
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.UserInfo
import java.io.File
import java.util.Properties

/**
 * Opens the ssh sessions.
 *
 * The host key of a server is remembered the way openssh remembers it: the
 * first time a server is met its key is written down, and from then on a
 * different key is refused. A server that has genuinely been rebuilt has to
 * be let in by hand.
 */
class SshSessionFactory(
    private val keyRepository: KeyRepository,
    private val profileRepository: ProfileRepository,
    private val knownHostsFile: File,
) {

    /**
     * Opens a session and completes the handshake.
     *
     * [password] is there for the case where the password has not been
     * saved yet and the server is being tried out.
     */
    fun connect(
        profile: ServerProfile,
        timeoutMillis: Int = 20_000,
        password: String? = null,
    ): Session {
        require(profile.host.isNotBlank()) { "the server needs a host" }
        require(profile.username.isNotBlank()) { "the server needs a user name" }

        val jsch = JSch()
        knownHostsFile.parentFile?.mkdirs()
        if (!knownHostsFile.exists()) knownHostsFile.writeText("")
        jsch.setKnownHosts(knownHostsFile.absolutePath)

        when (profile.authType) {
            AuthType.PUBLIC_KEY -> {
                val keyId = profile.keyId
                require(!keyId.isNullOrBlank()) { "no key is chosen for this server" }
                val privateKey = keyRepository.privateKeyOf(keyId)
                    ?: error("the key for this server is gone")
                val passphrase = keyRepository.passphraseOf(keyId)
                jsch.addIdentity(keyId, privateKey, null, passphrase)
            }

            AuthType.PASSWORD -> {
                val stored = password ?: profileRepository.passwordOf(profile.id)
                require(!stored.isNullOrEmpty()) { "no password is stored for this server" }
            }
        }

        val session = jsch.getSession(profile.username, profile.host, profile.port)
        session.timeout = timeoutMillis
        session.setConfig(
            Properties().apply {
                setProperty("StrictHostKeyChecking", "ask")
                setProperty(
                    "PreferredAuthentications",
                    if (profile.authType == AuthType.PUBLIC_KEY) {
                        "publickey"
                    } else {
                        "password,keyboard-interactive"
                    },
                )
                setProperty("ServerAliveInterval", "15000")
                setProperty("ServerAliveCountMax", "3")
            },
        )

        val password = if (profile.authType == AuthType.PASSWORD) {
            password ?: profileRepository.passwordOf(profile.id)
        } else {
            null
        }
        if (password != null) {
            // the library asks the session for the password before it asks
            // the user info, and the session only has one if it is given it
            // here.
            session.setPassword(password)
        }
        session.userInfo = TrustOnFirstUseUserInfo(password)
        session.connect(timeoutMillis)
        return session
    }

    /**
     * The answers the ssh library asks for.
     *
     * A server that has not been met before is let in and its key is
     * written down. A server whose key has changed is refused.
     */
    private inner class TrustOnFirstUseUserInfo(private val password: String?) : UserInfo {

        override fun getPassphrase(): String? = null

        override fun getPassword(): String? = password

        override fun promptPassword(message: String?): Boolean = password != null

        override fun promptPassphrase(message: String?): Boolean = false

        override fun promptYesNo(message: String?): Boolean {
            val text = message ?: return false
            // the library asks two different questions here: one for a server
            // that has never been seen, and one for a server whose key has
            // changed. only the first one may be answered yes.
            return text.contains("can't be established")
        }

        override fun showMessage(message: String?) = Unit
    }

    companion object {
        /** The file the host keys are remembered in. */
        fun knownHostsFile(directory: File): File = File(directory, "known_hosts")
    }
}
