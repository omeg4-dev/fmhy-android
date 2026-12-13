package io.github.omeg4dev.fmhy.report

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.annotation.RequiresApi
import java.io.InputStream

object ExitReasons {
    private const val PREF_EXIT_SEEN_TS = "exit_seen_ts"
    private const val MAX_REASONS = 10
    private const val MAX_ANR_TRACE_BYTES = 2 * 1024 * 1024
    private const val MAX_ANR_FRAMES = 12
    private const val APP_PACKAGE = "io.github.omeg4dev.fmhy"

    @RequiresApi(Build.VERSION_CODES.R)
    fun kindFor(reason: Int, importance: Int): CrashKind? = when (reason) {
        ApplicationExitInfo.REASON_ANR -> CrashKind.ANR
        ApplicationExitInfo.REASON_CRASH_NATIVE -> CrashKind.NATIVE
        ApplicationExitInfo.REASON_LOW_MEMORY -> {
            if (importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE) {
                CrashKind.LOW_MEMORY
            } else {
                null
            }
        }
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE,
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> CrashKind.OTHER_EXIT
        else -> null
    }

    @Suppress("TooGenericExceptionCaught")
    internal fun parseAnrMainFrames(
        input: InputStream,
        appPackage: String = APP_PACKAGE,
    ): List<String> {
        return try {
            input.use { stream ->
                BoundedInputStream(stream, MAX_ANR_TRACE_BYTES).bufferedReader().use { reader ->
                    val collected = ArrayList<String>()
                    var inMain = false
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (!inMain) {
                            if (line.startsWith("\"main\"")) {
                                inMain = true
                            }
                        } else if (line.isBlank()) {
                            break
                        } else {
                            val trimmed = line.trimStart()
                            if (trimmed.startsWith("at ")) {
                                val frame = trimmed.removePrefix("at ").trim()
                                if (frame.isNotEmpty()) {
                                    collected.add(frame)
                                }
                            }
                        }
                    }
                    FrameSelector.select(collected, appPackage, MAX_ANR_FRAMES)
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    @Suppress("TooGenericExceptionCaught")
    fun checkAndRecord(
        context: Context,
        prefs: SharedPreferences,
        store: CrashReportStore,
        staticEnv: StaticCrashEnv?,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            val reasons = am.getHistoricalProcessExitReasons(context.packageName, 0, MAX_REASONS)
            val maxTs = reasons.maxOfOrNull { it.timestamp }

            if (!prefs.contains(PREF_EXIT_SEEN_TS)) {
                prefs.edit().putLong(PREF_EXIT_SEEN_TS, maxTs ?: 0L).apply()
                return
            }

            val seenTs = prefs.getLong(PREF_EXIT_SEEN_TS, 0L)
            val best = reasons
                .asSequence()
                .filter { it.timestamp > seenTs }
                .mapNotNull { info ->
                    kindFor(info.reason, info.importance)?.let { kind -> info to kind }
                }
                .maxByOrNull { (info, _) -> info.timestamp }

            if (best != null && store.peek() == null) {
                val (info, kind) = best
                val exceptionClass = when (kind) {
                    CrashKind.ANR -> "ANR"
                    CrashKind.NATIVE -> "Native crash"
                    CrashKind.LOW_MEMORY -> "Killed (low memory)"
                    CrashKind.OTHER_EXIT -> "Killed (${info.reason})"
                    CrashKind.CRASH -> "Crash"
                }
                val frames = if (kind == CrashKind.ANR) {
                    runCatching { info.traceInputStream?.let { parseAnrMainFrames(it) } }
                        .getOrNull()
                        .orEmpty()
                } else {
                    emptyList()
                }
                val env = staticEnv?.toCrashEnv(
                    heapMaxMb = null,
                    heapUsedMb = null,
                    deviceAvailMb = null,
                    lowMemoryNow = null,
                    pssKb = info.pss.takeIf { it > 0L },
                    rssKb = info.rss.takeIf { it > 0L },
                    uptimeMs = null,
                    sinceInstallMs = staticEnv.firstInstallTimeMs?.let { (info.timestamp - it).coerceAtLeast(0L) },
                )
                store.save(
                    CrashDetails(
                        exceptionClass = exceptionClass,
                        frames = frames,
                        timestamp = info.timestamp,
                        kind = kind,
                        env = env,
                        screen = null,
                        events = emptyList(),
                        exitDescription = ReportSanitizer.message(info.description),
                    ),
                )
            }

            if (maxTs != null && maxTs > seenTs) {
                prefs.edit().putLong(PREF_EXIT_SEEN_TS, maxTs).apply()
            }
        } catch (_: Throwable) {
            // Best-effort exit reason scan; ignore system/IO failures.
        }
    }

    private class BoundedInputStream(
        private val delegate: InputStream,
        private var remaining: Int,
    ) : InputStream() {
        override fun read(): Int {
            if (remaining <= 0) return -1
            val b = delegate.read()
            if (b >= 0) remaining--
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (remaining <= 0) return -1
            val toRead = minOf(len, remaining)
            val count = delegate.read(b, off, toRead)
            if (count > 0) remaining -= count
            return count
        }

        override fun close() {
            delegate.close()
        }
    }
}
