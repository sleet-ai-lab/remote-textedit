package ai.lab.remotetextedit.data.ssh

/**
 * One file or folder on the server.
 */
data class RemoteEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val isLink: Boolean,
    val size: Long,
    val modifiedAtMillis: Long,
    val permissions: String,
) {
    val isFile: Boolean get() = !isDirectory
}
