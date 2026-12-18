package ai.lab.remotetextedit.screens.servers

import ai.lab.remotetextedit.core.AppContainer
import ai.lab.remotetextedit.data.model.ServerProfile
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

/**
 * The list of servers.
 */
class ServersViewModel(
    private val container: AppContainer,
    @Suppress("unused") savedState: SavedStateHandle,
) : ViewModel() {

    val profiles = container.profileRepository.profiles

    val keys = container.keyRepository.keys

    fun profileById(id: String): ServerProfile? = container.profileRepository.find(id)

    fun delete(id: String) = container.profileRepository.delete(id)
}
