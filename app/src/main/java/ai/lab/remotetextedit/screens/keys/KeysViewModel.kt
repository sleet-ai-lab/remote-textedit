package ai.lab.remotetextedit.screens.keys

import ai.lab.remotetextedit.core.AppContainer
import ai.lab.remotetextedit.data.crypto.SecretBox
import ai.lab.remotetextedit.data.model.KeyAlgorithm
import ai.lab.remotetextedit.data.model.SshKeyRecord
import ai.lab.remotetextedit.data.ssh.SshKeyFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The ssh keys the app made.
 */
class KeysViewModel(
    private val container: AppContainer,
    @Suppress("unused") savedState: SavedStateHandle,
) : ViewModel() {

    val keys = container.keyRepository.keys

    /** True while a key is being made. */
    var busy by mutableStateOf(false)
        private set

    /** The last thing that went wrong. */
    var error by mutableStateOf<String?>(null)
        private set

    fun find(id: String?): SshKeyRecord? = container.keyRepository.find(id)

    /**
     * Makes a key pair and puts it away.
     *
     * The private key is written in the openssh format and then locked with
     * the phone's keystore, so it never sits on the disk in the clear.
     */
    fun generate(
        name: String,
        algorithm: KeyAlgorithm,
        passphrase: String?,
        onDone: (SshKeyRecord) -> Unit = {},
    ) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val comment = name.ifBlank { "remote-textedit" }
                val secret = passphrase?.takeIf { it.isNotEmpty() }
                val generated = SshKeyFactory.generate(
                    algorithm = algorithm,
                    comment = comment,
                    passphrase = secret?.toCharArray(),
                )
                val record = SshKeyRecord(
                    name = name.ifBlank { "${algorithm.displayName} key" },
                    algorithm = algorithm,
                    publicKey = generated.publicKey,
                    privateKeyCipher = container.secretBox.encrypt(generated.privateKeyPem.toByteArray()),
                    passphraseCipher = secret?.let {
                        container.secretBox.encrypt(it.toByteArray())
                    },
                    fingerprint = generated.fingerprint,
                )
                container.keyRepository.upsert(record)
                busy = false
                onDone(record)
            } catch (failure: Exception) {
                busy = false
                error = failure.message ?: "the key could not be made"
            }
        }
    }

    /** The private key of a record, in the openssh format, in the clear. */
    fun privateKeyOf(id: String): String? =
        container.keyRepository.privateKeyOf(id)?.toString(Charsets.UTF_8)

    fun delete(id: String) = container.keyRepository.delete(id)

    fun clearError() {
        error = null
    }

    /** The lockbox is only used here, and the app makes it once. */
    @Suppress("unused")
    private fun box(): SecretBox = container.secretBox
}
