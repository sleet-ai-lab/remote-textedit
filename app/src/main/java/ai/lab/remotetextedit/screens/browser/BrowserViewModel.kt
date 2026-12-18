package ai.lab.remotetextedit.screens.browser

import ai.lab.remotetextedit.core.AppContainer
import ai.lab.remotetextedit.data.model.StarEntry
import ai.lab.remotetextedit.data.ssh.RemoteEntry
import ai.lab.remotetextedit.data.ssh.RemoteSessionHolder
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
 * What the file browser shows.
 */
data class BrowserState(
    val loading: Boolean = true,
    val path: String = "",
    val entries: List<RemoteEntry> = emptyList(),
    val parent: String? = null,
    val error: String? = null,
)

/**
 * The file browser of one server.
 */
class BrowserViewModel(
    private val container: AppContainer,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val profileId: String = savedState.get<String>("profileId").orEmpty()

    private val initialPath: String = savedState.get<String>("path").orEmpty()

    private val holder = RemoteSessionHolder(container, profileId)

    var state by mutableStateOf(BrowserState())
        private set

    /** The stars of this server. */
    val stars = container.starRepository.stars

    init {
        load(initialPath.ifBlank { "~" })
    }

    /** Opens a folder and shows what is in it. */
    fun load(path: String) {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            val next = withContext(Dispatchers.IO) {
                try {
                    val fs = holder.open()
                    val resolved = fs.resolve(path)
                    val entries = fs.list(resolved)
                    val parent = fs.parentOf(resolved).takeIf { it != resolved && it.isNotBlank() }
                    BrowserState(
                        loading = false,
                        path = resolved,
                        entries = entries,
                        parent = parent,
                        error = null,
                    )
                } catch (failure: Exception) {
                    holder.reset()
                    BrowserState(
                        loading = false,
                        path = path,
                        entries = emptyList(),
                        parent = null,
                        error = failure.message ?: "the server could not be reached",
                    )
                }
            }
            state = next
            if (next.error == null && next.path.isNotBlank()) {
                container.profileRepository.rememberDirectory(profileId, next.path)
            }
        }
    }

    /** Shows the same folder again. */
    fun refresh() = load(state.path.ifBlank { initialPath.ifBlank { "~" } })

    /** Goes one folder up. */
    fun goUp() {
        val parent = state.parent ?: return
        load(parent)
    }

    /** Puts a star on a file or a folder, or takes it away. */
    fun toggleStar(entry: RemoteEntry) {
        container.starRepository.toggle(
            StarEntry(
                profileId = profileId,
                path = entry.path,
                name = entry.name,
                isDirectory = entry.isDirectory,
            ),
        )
    }

    /** Makes an empty file and answers with its path. */
    fun createFile(name: String, onCreated: (String) -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) {
                try {
                    val fs = holder.open()
                    val target = if (trimmed.contains('/')) {
                        trimmed
                    } else {
                        "${state.path}/$trimmed"
                    }
                    fs.createFile(target)
                    target
                } catch (failure: Exception) {
                    holder.reset()
                    state = state.copy(error = failure.message ?: "the file could not be made")
                    null
                }
            }
            if (path != null) {
                load(state.path)
                onCreated(path)
            }
        }
    }

    override fun onCleared() {
        holder.close()
        super.onCleared()
    }
}
