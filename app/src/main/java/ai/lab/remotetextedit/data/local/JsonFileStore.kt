package ai.lab.remotetextedit.data.local

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json
import java.io.File

/**
 * A json file on disk that the app reads whole and writes whole.
 *
 * The write goes to a scratch file first and is then moved over the real
 * one, so a write that is cut short leaves the old file intact instead of a
 * half written one.
 */
class JsonFileStore(private val file: File) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun <T> read(serializer: DeserializationStrategy<T>, fallback: T): T {
        if (!file.exists()) return fallback
        return runCatching {
            json.decodeFromString(serializer, file.readText())
        }.getOrElse {
            // a file that cannot be read is kept aside rather than thrown
            // away, so nothing the user typed is silently destroyed.
            runCatching { file.copyTo(File(file.parentFile, "${file.name}.broken"), overwrite = true) }
            fallback
        }
    }

    fun <T> write(value: T, serializer: SerializationStrategy<T>) {
        file.parentFile?.mkdirs()
        val scratch = File(file.parentFile, "${file.name}.tmp")
        scratch.writeText(json.encodeToString(serializer, value))
        if (!scratch.renameTo(file)) {
            file.writeText(scratch.readText())
            scratch.delete()
        }
    }
}
