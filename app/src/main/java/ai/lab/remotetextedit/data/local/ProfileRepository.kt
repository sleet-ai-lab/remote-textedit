package ai.lab.remotetextedit.data.local

import ai.lab.remotetextedit.data.crypto.SecretBox
import ai.lab.remotetextedit.data.model.AuthType
import ai.lab.remotetextedit.data.model.ServerProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/**
 * The list of servers, kept in a json file in the app's own storage.
 */
class ProfileRepository(
    private val store: JsonFileStore,
    private val secretBox: SecretBox,
) {

    private val serializer = ListSerializer(ServerProfile.serializer())
    private val state = MutableStateFlow<List<ServerProfile>>(emptyList())

    init {
        state.value = store.read(serializer, emptyList())
    }

    val profiles: StateFlow<List<ServerProfile>> = state.asStateFlow()

    fun find(id: String?): ServerProfile? = state.value.firstOrNull { it.id == id }

    fun upsert(profile: ServerProfile) {
        val next = state.value.toMutableList()
        val index = next.indexOfFirst { it.id == profile.id }
        if (index >= 0) next[index] = profile else next.add(profile)
        persist(next)
    }

    fun delete(id: String) {
        persist(state.value.filterNot { it.id == id })
    }

    /** Stores the password of a profile, encrypted. */
    fun setPassword(profileId: String, password: String?) {
        val current = find(profileId) ?: return
        val cipher = password?.takeIf { it.isNotEmpty() }?.let { secretBox.encrypt(it.toByteArray()) }
        upsert(current.copy(passwordCipher = cipher))
    }

    /** Reads the password of a profile back, in the clear, for the ssh handshake. */
    fun passwordOf(profileId: String): String? {
        val cipher = find(profileId)?.passwordCipher ?: return null
        return runCatching { secretBox.decrypt(cipher).toString(Charsets.UTF_8) }.getOrNull()
    }

    /** Remembers where the user was last looking on this server. */
    fun rememberDirectory(profileId: String, path: String) {
        val current = find(profileId) ?: return
        if (current.lastDirectory == path) return
        upsert(current.copy(lastDirectory = path))
    }

    /** Remembers the fingerprint of the server's host key. */
    fun rememberHostKey(profileId: String, fingerprint: String) {
        val current = find(profileId) ?: return
        if (current.hostKeyFingerprint == fingerprint) return
        upsert(current.copy(hostKeyFingerprint = fingerprint))
    }

    private fun persist(next: List<ServerProfile>) {
        state.value = next
        store.write(next, serializer)
    }

    companion object {
        fun create(directory: File, secretBox: SecretBox): ProfileRepository =
            ProfileRepository(JsonFileStore(File(directory, "profiles.json")), secretBox)
    }
}

/** Kept so the enum is used from one place in the storage layer too. */
internal fun ServerProfile.usesPassword(): Boolean = authType == AuthType.PASSWORD
