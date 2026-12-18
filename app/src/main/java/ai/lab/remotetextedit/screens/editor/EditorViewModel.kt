package ai.lab.remotetextedit.screens.editor

import ai.lab.remotetextedit.core.AppContainer
import ai.lab.remotetextedit.data.ssh.RemoteSessionHolder
import ai.lab.remotetextedit.data.ssh.TextCodec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.Charset

/**
 * What the editor shows.
 */
data class EditorState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val path: String = "",
    val value: TextFieldValue = TextFieldValue(),
    val original: String = "",
    val charset: String = "UTF-8",
    val byteOrderMark: Boolean = false,
    val sizeBytes: Long = 0,
    val error: String? = null,
    val savedAtMillis: Long = 0L,
    val wordWrap: Boolean = true,
    val fontSize: Int = 14,
    /** True when the file is only being read and not written to. */
    val preview: Boolean = false,
) {
    /** True when the text on the screen is not the text in the file. */
    val isDirty: Boolean get() = value.text != original

    /** How many lines the file has. */
    val lineCount: Int
        get() = if (value.text.isEmpty()) 0 else value.text.count { it == '\n' } + 1
}

/**
 * The editor of one file on one server.
 */
class EditorViewModel(
    private val container: AppContainer,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val profileId: String = savedState.get<String>("profileId").orEmpty()

    private val path: String = savedState.get<String>("path").orEmpty()

    private val holder = RemoteSessionHolder(container, profileId)

    var state by mutableStateOf(EditorState(path = path))
        private set

    /** The word the find bar is looking for. */
    var findQuery by mutableStateOf("")
        private set

    /** Which of the matches is the one being shown. */
    var matchIndex by mutableStateOf(-1)
        private set

    /** How many times the word being looked for is in the file. */
    val matchCount: Int get() = findRanges(state.value.text, findQuery).size

    init {
        load()
    }

    /** Reads the file and shows it. */
    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            val next = withContext(Dispatchers.IO) {
                try {
                    val fs = holder.open()
                    val bytes = fs.readBytes(path)
                    val decoded = TextCodec.decode(bytes)
                    EditorState(
                        loading = false,
                        saving = false,
                        path = path,
                        value = TextFieldValue(decoded.text),
                        original = decoded.text,
                        charset = decoded.charset.name(),
                        byteOrderMark = decoded.hadByteOrderMark,
                        sizeBytes = bytes.size.toLong(),
                        error = null,
                        savedAtMillis = 0L,
                        wordWrap = state.wordWrap,
                        fontSize = state.fontSize,
                    )
                } catch (failure: Exception) {
                    holder.reset()
                    state.copy(
                        loading = false,
                        error = failure.message ?: "the file could not be read",
                    )
                }
            }
            state = next
        }
    }

    /** Takes what the user typed. */
    fun onValueChange(value: TextFieldValue) {
        state = state.copy(value = value)
        if (findQuery.isNotEmpty()) {
            matchIndex = -1
        }
    }

    /** Writes the file back to the server. */
    fun save() {
        if (state.saving || !state.isDirty) return
        state = state.copy(saving = true, error = null)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val fs = holder.open()
                    val charset = runCatching { Charset.forName(state.charset) }
                        .getOrDefault(Charsets.UTF_8)
                    val bytes = TextCodec.encode(state.value.text, charset, state.byteOrderMark)
                    fs.writeBytes(path, bytes)
                    true
                } catch (failure: Exception) {
                    holder.reset()
                    state = state.copy(error = failure.message ?: "the file could not be written")
                    false
                }
            }
            if (result) {
                state = state.copy(
                    saving = false,
                    original = state.value.text,
                    sizeBytes = state.value.text.toByteArray().size.toLong(),
                    savedAtMillis = System.currentTimeMillis(),
                    error = null,
                )
            } else {
                state = state.copy(saving = false)
            }
        }
    }

    /** Turns the wrapping of long lines on or off. */
    fun setWordWrap(on: Boolean) {
        state = state.copy(wordWrap = on)
    }

    /**
     * Switches between writing the file and only reading it.
     *
     * The preview shows the same plain text, with no cursor and no keyboard.
     */
    fun setPreview(on: Boolean) {
        state = state.copy(preview = on)
    }

    /** Makes the text bigger or smaller. */
    fun setFontSize(size: Int) {
        state = state.copy(fontSize = size.coerceIn(10, 28))
    }

    /** Sets the word the find bar looks for. */
    fun changeFindQuery(query: String) {
        findQuery = query
        matchIndex = if (query.isEmpty()) -1 else 0
        jumpToMatch(0)
    }

    /** Goes to the next place the word is. */
    fun findNext() {
        val ranges = findRanges(state.value.text, findQuery)
        if (ranges.isEmpty()) {
            matchIndex = -1
            return
        }
        val next = if (matchIndex + 1 < ranges.size) matchIndex + 1 else 0
        matchIndex = next
        jumpToMatch(next)
    }

    /** Goes to the place the word was before. */
    fun findPrevious() {
        val ranges = findRanges(state.value.text, findQuery)
        if (ranges.isEmpty()) {
            matchIndex = -1
            return
        }
        val previous = if (matchIndex - 1 >= 0) matchIndex - 1 else ranges.size - 1
        matchIndex = previous
        jumpToMatch(previous)
    }

    /** Closes the find bar. */
    fun clearFind() {
        findQuery = ""
        matchIndex = -1
    }

    private fun jumpToMatch(index: Int) {
        val ranges = findRanges(state.value.text, findQuery)
        val range = ranges.getOrNull(index) ?: return
        state = state.copy(
            value = state.value.copy(selection = androidx.compose.ui.text.TextRange(range.first, range.last + 1)),
        )
    }

    private fun findRanges(text: String, query: String): List<IntRange> {
        if (query.isEmpty()) return emptyList()
        val found = mutableListOf<IntRange>()
        var index = text.indexOf(query, 0, ignoreCase = true)
        while (index >= 0) {
            found += index until (index + query.length)
            index = text.indexOf(query, index + 1, ignoreCase = true)
        }
        return found
    }

    override fun onCleared() {
        holder.close()
        super.onCleared()
    }
}
