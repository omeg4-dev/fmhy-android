package io.github.omeg4dev.fmhy.report

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class CrashReportStore(
    val file: File,
    private val enabled: () -> Boolean = { true },
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _updates = MutableStateFlow(0)
    val updates: StateFlow<Int> = _updates.asStateFlow()

    fun save(details: CrashDetails) {
        if (!enabled()) return
        runCatching {
            val previous = readPreviousOrNull()
            val repeatCount = computeRepeatCount(previous, details)
            val parent = file.parentFile
            if (parent != null && !parent.exists()) {
                parent.mkdirs()
            }
            val text = json.encodeToString(details.copy(repeatCount = repeatCount))
            file.writeText(text)
            _updates.update { it + 1 }
        }
    }

    fun peek(): CrashDetails? {
        if (!enabled()) return null
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<CrashDetails>(file.readText())
        }.getOrNull()
    }

    fun clear() {
        runCatching {
            if (file.exists()) {
                file.delete()
            }
            _updates.update { it + 1 }
        }
    }

    private fun readPreviousOrNull(): CrashDetails? {
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString<CrashDetails>(file.readText())
        }.getOrNull()
    }

    private fun computeRepeatCount(previous: CrashDetails?, current: CrashDetails): Int {
        if (previous == null) return 1
        val sameSignature = previous.kind == current.kind &&
            previous.exceptionClass == current.exceptionClass &&
            previous.frames.firstOrNull() == current.frames.firstOrNull()
        val ageMs = current.timestamp - previous.timestamp
        return if (sameSignature && ageMs in 0 until REPEAT_WINDOW_MS) {
            previous.repeatCount + 1
        } else {
            1
        }
    }

    private companion object {
        const val REPEAT_WINDOW_MS = 10L * 60L * 1000L
    }
}
