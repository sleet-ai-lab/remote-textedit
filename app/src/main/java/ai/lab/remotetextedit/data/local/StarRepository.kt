package ai.lab.remotetextedit.data.local

import ai.lab.remotetextedit.data.model.StarEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/**
 * The files and folders the user starred.
 *
 * The stars live on the phone, so the list is there even when the server is
 * not reachable. They can be pushed to the server as well, which keeps them
 * in step between phones.
 */
class StarRepository(private val store: JsonFileStore) {

    private val serializer = ListSerializer(StarEntry.serializer())
    private val state = MutableStateFlow<List<StarEntry>>(emptyList())

    init {
        state.value = store.read(serializer, emptyList())
    }

    val stars: StateFlow<List<StarEntry>> = state.asStateFlow()

    fun isStarred(profileId: String, path: String): Boolean =
        state.value.any { it.profileId == profileId && it.path == path }

    fun entryFor(profileId: String, path: String): StarEntry? =
        state.value.firstOrNull { it.profileId == profileId && it.path == path }

    /** Adds the star, or takes it away when it is already there. */
    fun toggle(entry: StarEntry): Boolean {
        val existing = entryFor(entry.profileId, entry.path)
        return if (existing != null) {
            persist(state.value.filterNot { it.id == existing.id })
            false
        } else {
            persist(state.value + entry)
            true
        }
    }

    fun remove(id: String) {
        persist(state.value.filterNot { it.id == id })
    }

    /** Adds every star that is not there yet. */
    fun merge(entries: List<StarEntry>) {
        val known = state.value.map { it.profileId to it.path }.toSet()
        val fresh = entries.filter { (it.profileId to it.path) !in known }
        if (fresh.isEmpty()) return
        persist(state.value + fresh)
    }

    fun forProfile(profileId: String): List<StarEntry> =
        state.value.filter { it.profileId == profileId }.sortedBy { it.name.lowercase() }

    private fun persist(next: List<StarEntry>) {
        state.value = next
        store.write(next, serializer)
    }

    companion object {
        fun create(directory: File): StarRepository =
            StarRepository(JsonFileStore(File(directory, "stars.json")))
    }
}
