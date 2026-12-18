package ai.lab.remotetextedit.screens.connections

import ai.lab.remotetextedit.core.AppContainer
import ai.lab.remotetextedit.data.model.AuthType
import ai.lab.remotetextedit.data.model.ServerProfile
import ai.lab.remotetextedit.data.ssh.RemoteFs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the server screen shows.
 */
data class ConnectionForm(
    val label: String = "",
    val host: String = "",
    val port: String = "22",
    val username: String = "",
    val authType: AuthType = AuthType.PUBLIC_KEY,
    val keyId: String? = null,
    val password: String = "",
) {
    val portNumber: Int? get() = port.trim().toIntOrNull()

    val portIsGood: Boolean get() = portNumber in 1..65535

    val hostIsGood: Boolean get() = host.isNotBlank()

    val userIsGood: Boolean get() = username.isNotBlank()

    val authIsGood: Boolean
        get() = when (authType) {
            AuthType.PUBLIC_KEY -> !keyId.isNullOrBlank()
            AuthType.PASSWORD -> password.isNotEmpty()
        }

    val isComplete: Boolean get() = hostIsGood && userIsGood && portIsGood && authIsGood
}

/**
 * The server screen.
 *
 * It fills a form, tries the server out, and saves it.
 */
class ConnectionEditViewModel(
    private val container: AppContainer,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val profileId: String? = savedState.get<String>("profileId")

    private val existing: ServerProfile? = profileId?.let { container.profileRepository.find(it) }

    /**
     * True when this is a server that has not been saved yet.
     *
     * A server that has been removed is a new server as far as this screen
     * is concerned, so the form is shown and not the settings of a server
     * that is not there.
     */
    val isNew: Boolean = existing == null

    /** The keys that can be picked for this server. */
    val keys = container.keyRepository.keys

    var form by mutableStateOf(
        existing?.toForm()
            ?: ConnectionForm(keyId = container.keyRepository.keys.value.firstOrNull()?.id),
    )
        private set

    /** True while the server is being tried out. */
    var testing by mutableStateOf(false)
        private set

    /** The last thing that happened while trying the server out. */
    var message by mutableStateOf<String?>(null)
        private set

    fun update(transform: (ConnectionForm) -> ConnectionForm) {
        form = transform(form)
    }

    /** Saves the form and answers with the id of the server. */
    fun save(): String? {
        val current = form
        if (!current.isComplete) return null
        val port = current.portNumber ?: return null

        val base = existing ?: ServerProfile()
        val saved = base.copy(
            label = current.label.trim(),
            host = current.host.trim(),
            port = port,
            username = current.username.trim(),
            authType = current.authType,
            keyId = current.keyId.takeIf { current.authType == AuthType.PUBLIC_KEY },
        )
        container.profileRepository.upsert(saved)
        if (current.authType == AuthType.PASSWORD) {
            // an empty field means the password that is already stored is
            // kept, so the user does not have to type it again.
            if (current.password.isNotEmpty()) {
                container.profileRepository.setPassword(saved.id, current.password)
            } else if (saved.passwordCipher == null) {
                container.profileRepository.setPassword(saved.id, null)
            }
        } else {
            container.profileRepository.setPassword(saved.id, null)
        }
        return saved.id
    }

    /** Removes the server. */
    fun delete() {
        val id = profileId ?: return
        container.profileRepository.delete(id)
    }

    /** Tries the server out and says whether the login worked. */
    fun test() {
        if (testing) return
        val current = form
        if (!current.hostIsGood || !current.userIsGood || !current.portIsGood) {
            message = "The host, the port and the user name have to be filled in first."
            return
        }
        testing = true
        message = null
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                val probe = (existing ?: ServerProfile()).copy(
                    host = current.host.trim(),
                    port = current.portNumber ?: 22,
                    username = current.username.trim(),
                    authType = current.authType,
                    keyId = current.keyId.takeIf { current.authType == AuthType.PUBLIC_KEY },
                )
                try {
                    val session = container.sshSessionFactory.connect(
                        profile = probe,
                        password = current.password.takeIf {
                            current.authType == AuthType.PASSWORD && it.isNotEmpty()
                        },
                    )
                    val fs = RemoteFs(session)
                    val home = try {
                        fs.homeDirectory()
                    } finally {
                        fs.close()
                        session.disconnect()
                    }
                    "The server answered. The login works. The home folder is $home."
                } catch (failure: Exception) {
                    "It did not work: ${failure.message ?: failure::class.java.simpleName}"
                }
            }
            message = outcome
            testing = false
        }
    }

    fun clearMessage() {
        message = null
    }

    private fun ServerProfile.toForm() = ConnectionForm(
        label = label,
        host = host,
        port = port.toString(),
        username = username,
        authType = authType,
        keyId = keyId,
        password = "",
    )
}
