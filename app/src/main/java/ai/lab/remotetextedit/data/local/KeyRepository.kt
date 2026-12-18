package ai.lab.remotetextedit.data.local

import ai.lab.remotetextedit.data.crypto.SecretBox
import ai.lab.remotetextedit.data.model.SshKeyRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/**
 * The ssh keys the app made, kept in a json file in the app's own storage.
 *
 * The private key is stored in the openssh format, encrypted, and the whole
 * blob is then encrypted again with the keystore key.
 */
class KeyRepository(
    private val store: JsonFileStore,
    private val secretBox: SecretBox,
) {

    private val serializer = ListSerializer(SshKeyRecord.serializer())
    private val state = MutableStateFlow<List<SshKeyRecord>>(emptyList())

    init {
        state.value = store.read(serializer, emptyList())
    }

    val keys: StateFlow<List<SshKeyRecord>> = state.asStateFlow()

    fun find(id: String?): SshKeyRecord? = state.value.firstOrNull { it.id == id }

    fun upsert(record: SshKeyRecord) {
        val next = state.value.toMutableList()
        val index = next.indexOfFirst { it.id == record.id }
        if (index >= 0) next[index] = record else next.add(record)
        persist(next)
    }

    fun delete(id: String) {
        persist(state.value.filterNot { it.id == id })
    }

    /** The private key of a record, in the openssh format, in the clear. */
    fun privateKeyOf(id: String): ByteArray? {
        val record = find(id) ?: return null
        return runCatching { secretBox.decrypt(record.privateKeyCipher) }.getOrNull()
    }

    /** The passphrase that opens the private key, in the clear. */
    fun passphraseOf(id: String): ByteArray? {
        val cipher = find(id)?.passphraseCipher ?: return null
        return runCatching { secretBox.decrypt(cipher) }.getOrNull()
    }

    private fun persist(next: List<SshKeyRecord>) {
        state.value = next
        store.write(next, serializer)
    }

    companion object {
        fun create(directory: File, secretBox: SecretBox): KeyRepository =
            KeyRepository(JsonFileStore(File(directory, "keys.json")), secretBox)
    }
}
