package ai.lab.remotetextedit.data.ssh

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable

/**
 * The server's file system, reached over sftp.
 *
 * The channel is opened once and kept open, because opening one is the
 * expensive part of the ssh handshake's file side.
 */
class RemoteFs(private val session: Session) : Closeable {

    private var channel: ChannelSftp? = null

    private fun sftp(): ChannelSftp {
        val existing = channel
        if (existing != null && existing.isConnected) return existing
        val fresh = (session.openChannel("sftp") as ChannelSftp).apply { connect(CHANNEL_TIMEOUT) }
        channel = fresh
        return fresh
    }

    /** Whether the sftp channel is still open. */
    fun channelIsOpen(): Boolean = channel?.isConnected == true

    /** The folder the user is dropped into when the server is opened. */
    fun homeDirectory(): String = sftp().realpath(".")

    /** Turns `~` and `~/...` into the real path on the server. */
    fun resolve(path: String): String {
        val trimmed = path.trim()
        if (trimmed.isEmpty() || trimmed == "~") return homeDirectory()
        if (trimmed.startsWith("~/")) return homeDirectory() + trimmed.substring(1)
        return trimmed
    }

    /** The folder a path sits in. */
    fun parentOf(path: String): String {
        val resolved = resolve(path)
        val index = resolved.lastIndexOf('/')
        return if (index <= 0) "/" else resolved.substring(0, index)
    }

    /** The last piece of a path. */
    fun nameOf(path: String): String {
        val resolved = resolve(path)
        val index = resolved.lastIndexOf('/')
        return if (index < 0) resolved else resolved.substring(index + 1)
    }

    /** The files and folders inside a folder, folders first. */
    fun list(path: String): List<RemoteEntry> {
        val resolved = resolve(path)
        val entries = sftp().ls(resolved)
        return entries.asSequence()
            .filter { it.filename != "." && it.filename != ".." }
            .map { toEntry(it, resolved) }
            .sortedWith(
                compareByDescending<RemoteEntry> { it.isDirectory }
                    .thenBy { it.name.lowercase() },
            )
            .toList()
    }

    /** What is known about one path, or nothing when it is not there. */
    fun stat(path: String): RemoteEntry? = runCatching {
        val resolved = resolve(path)
        val attrs = sftp().stat(resolved)
        RemoteEntry(
            name = nameOf(resolved),
            path = resolved,
            isDirectory = attrs.isDir,
            isLink = attrs.isLink,
            size = attrs.size,
            modifiedAtMillis = attrs.mTime.toLong() * 1000,
            permissions = formatPermissions(attrs.permissions, attrs.isDir),
        )
    }.getOrNull()

    /** Whether a path is there. */
    fun exists(path: String): Boolean = stat(path) != null

    /** The bytes of a file. */
    fun readBytes(path: String): ByteArray {
        val resolved = resolve(path)
        val out = ByteArrayOutputStream()
        sftp().get(resolved, out)
        return out.toByteArray()
    }

    /**
     * Writes a file.
     *
     * The bytes go into a scratch file first and are then moved over the
     * real one, so a save that is cut short leaves the old file intact.
     */
    fun writeBytes(path: String, bytes: ByteArray) {
        val target = resolve(path)
        val scratch = "$target.remote-textedit.tmp"
        runCatching { sftp().rm(scratch) }
        sftp().put(ByteArrayInputStream(bytes), escape(scratch))
        try {
            sftp().rename(escape(scratch), escape(target))
        } catch (failure: Exception) {
            // some servers will not move a file over one that is already
            // there, so the old one is taken away and the move is tried again.
            runCatching { sftp().rm(target) }
            sftp().rename(escape(scratch), escape(target))
        }
    }

    /** Makes an empty file. */
    fun createFile(path: String) = writeBytes(path, ByteArray(0))

    /** Makes a folder. */
    fun createDirectory(path: String) {
        val resolved = resolve(path)
        if (exists(resolved)) return
        sftp().mkdir(resolved)
    }

    /** Takes a file or a folder away. */
    fun delete(path: String) {
        val resolved = resolve(path)
        sftp().rm(resolved)
    }

    /** Moves a file or a folder. */
    fun rename(from: String, to: String) = sftp().rename(escape(resolve(from)), escape(resolve(to)))

    override fun close() {
        runCatching { channel?.disconnect() }
        channel = null
    }

    private fun toEntry(entry: ChannelSftp.LsEntry, parent: String): RemoteEntry {
        val name = entry.filename
        val attrs = entry.attrs
        val path = if (parent.endsWith("/")) parent + name else "$parent/$name"
        return RemoteEntry(
            name = name,
            path = path,
            isDirectory = attrs.isDir,
            isLink = attrs.isLink,
            size = attrs.size,
            modifiedAtMillis = attrs.mTime.toLong() * 1000,
            permissions = formatPermissions(attrs.permissions, attrs.isDir),
        )
    }

    /**
     * Hides the wildcards in a path from the ssh library.
     *
     * The library reads a path as a pattern when it writes or moves a file,
     * so a file whose name holds a `*` would be taken for a pattern and the
     * write would land somewhere else. Only the calls that read a path as a
     * pattern need this.
     */
    private fun escape(path: String): String = path
        .replace("*", "\\*")
        .replace("?", "\\?")

    companion object {
        private const val CHANNEL_TIMEOUT = 20_000

        /** Turns the number the server sends into the letters ls shows. */
        fun formatPermissions(permissions: Int, isDirectory: Boolean): String {
            val type = when {
                isDirectory -> 'd'
                permissions and 0xF000 == 0xA000 -> 'l'
                else -> '-'
            }
            val sb = StringBuilder(10)
            sb.append(type)
            sb.append(if (permissions and 0x400 != 0) 'r' else '-')
            sb.append(if (permissions and 0x200 != 0) 'w' else '-')
            sb.append(if (permissions and 0x100 != 0) 'x' else '-')
            sb.append(if (permissions and 0x040 != 0) 'r' else '-')
            sb.append(if (permissions and 0x020 != 0) 'w' else '-')
            sb.append(if (permissions and 0x010 != 0) 'x' else '-')
            sb.append(if (permissions and 0x004 != 0) 'r' else '-')
            sb.append(if (permissions and 0x002 != 0) 'w' else '-')
            sb.append(if (permissions and 0x001 != 0) 'x' else '-')
            return sb.toString()
        }

        /** A short message for a failure that came out of the ssh library. */
        fun describe(failure: Throwable): String = when (failure) {
            is SftpException -> when (failure.id) {
                ChannelSftp.SSH_FX_NO_SUCH_FILE -> "there is nothing at that path"
                ChannelSftp.SSH_FX_PERMISSION_DENIED -> "the server said no"
                ChannelSftp.SSH_FX_OP_UNSUPPORTED -> "the server does not do that"
                else -> failure.message ?: "the server said no"
            }

            else -> failure.message ?: failure::class.java.simpleName
        }
    }
}
