package ai.lab.remotetextedit.data.ssh

import ai.lab.remotetextedit.core.AppContainer
import ai.lab.remotetextedit.data.model.ServerProfile
import com.jcraft.jsch.Session
import java.io.Closeable

/**
 * Keeps one ssh session open so that a screen does not pay for the
 * handshake every time it looks at a file.
 */
class RemoteSessionHolder(
    private val container: AppContainer,
    private val profileId: String,
) : Closeable {

    private var session: Session? = null
    private var fs: RemoteFs? = null

    /** The profile the session belongs to. */
    val profile: ServerProfile?
        get() = container.profileRepository.find(profileId)

    /**
     * The file system of the server, opening a session if there is not one
     * already.
     */
    fun open(): RemoteFs {
        val current = fs
        val open = session
        if (current != null && open != null && open.isConnected && current.channelIsOpen()) {
            return current
        }
        reset()
        val profile = profile
            ?: error("this server is not saved any more")
        val fresh = container.sshSessionFactory.connect(profile)
        session = fresh
        return RemoteFs(fresh).also { fs = it }
    }

    /** Throws the session away, so the next call opens a new one. */
    fun reset() {
        runCatching { fs?.close() }
        runCatching { session?.disconnect() }
        fs = null
        session = null
    }

    override fun close() = reset()
}
