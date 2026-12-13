package io.github.omeg4dev.fmhy.report

import java.text.NumberFormat
import java.util.Locale

object ReportText {
    private const val MAX_CRASH_SECTION_CHARS = 4000
    private const val KB_PER_MB = 1024L
    private const val SECONDS_THRESHOLD = 120L
    private const val MINUTES_THRESHOLD = 120L
    private const val MS_PER_SECOND = 1000L
    private const val SECONDS_PER_MINUTE = 60L
    private const val MINUTES_PER_HOUR = 60L
    private const val EVENTS_HEADER = "Recent events (oldest first):"
    private const val DOT_SEP = " \u00B7 "

    fun build(draft: ReportDraft): String {
        val sb = StringBuilder()

        // 1. ## What happened
        sb.append("## What happened\n")
        sb.append("Area: ").append(draft.area.label).append("\n")
        val whatWentWrong = draft.whatWentWrong.trim()
        if (whatWentWrong.isEmpty()) {
            sb.append("(not described)")
        } else {
            sb.append(whatWentWrong)
        }
        sb.append("\n\n")

        // 2. ## What was expected
        sb.append("## What was expected\n")
        val expected = draft.expected.trim()
        if (expected.isEmpty()) {
            sb.append("(not described)")
        } else {
            sb.append(expected)
        }

        // 3. ## Technical details (only when includeTechnical or crash != null)
        if (draft.includeTechnical || draft.crash != null) {
            sb.append("\n\n")
            if (draft.crash != null) {
                sb.append(buildCrashSection(draft.technical, draft.crash))
            } else {
                val tech = draft.technical
                sb.append("## Technical details\n")
                sb.append("App version: ").append(tech?.appVersion ?: "Unknown").append("\n")
                sb.append("Android version: ").append(tech?.androidVersion ?: "Unknown").append("\n")
                sb.append("Device model: ").append(tech?.deviceModel ?: "Unknown")
            }
        }

        // 4. ## Page (only when includePageUrl && pageUrl != null && !isPrivateTab && crash == null)
        // Private tab: the page address is NEVER included even if includePageUrl is true.
        // Crash reports never contain a page address.
        if (draft.includePageUrl && draft.pageUrl != null && !draft.isPrivateTab && draft.crash == null) {
            sb.append("\n\n## Page\n")
            sb.append("Web address: ").append(draft.pageUrl)
        }

        return sb.toString()
    }

    internal fun buildCrashSection(tech: TechnicalInfo?, crash: CrashDetails): String {
        val lines = ArrayList<String>(48)
        val env = crash.env

        lines.add("## Technical details")
        if (env != null) {
            val variant = listOf(env.flavor, env.buildType)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            val versionSuffix = if (variant.isNotEmpty()) "${env.versionCode}, $variant" else "${env.versionCode}"
            lines.add("App version: ${env.versionName} ($versionSuffix)")
            lines.add("Android version: ${tech?.androidVersion ?: "Unknown"} (API ${env.sdkInt})")
        } else {
            lines.add("App version: ${tech?.appVersion ?: "Unknown"}")
            lines.add("Android version: ${tech?.androidVersion ?: "Unknown"}")
        }
        lines.add("Device model: ${tech?.deviceModel ?: "Unknown"}")
        lines.add("Crash: ${crash.exceptionClass}")

        crash.message?.takeIf { it.isNotBlank() }?.let { lines.add("Message: $it") }
        crash.thread?.takeIf { it.isNotBlank() }?.let { lines.add("Thread: $it") }

        if (crash.frames.isNotEmpty()) {
            lines.add("Where:")
            lines.addAll(crash.frames)
        } else {
            lines.add("Where: (none)")
        }

        for (wrapper in crash.wrappedIn) {
            val msg = wrapper.message?.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
            lines.add("Wrapped in: ${wrapper.className}$msg")
            for (frame in wrapper.frames) {
                lines.add("  $frame")
            }
        }

        for (sup in crash.suppressed) {
            val msg = sup.message?.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
            lines.add("Suppressed: ${sup.className}$msg")
        }

        crash.exitDescription?.takeIf { it.isNotBlank() }?.let { lines.add("Exit reason: $it") }

        if (env != null) {
            formatMemoryLine(env)?.let { lines.add(it) }
            formatExitMemoryLine(env)?.let { lines.add(it) }
            if (env.abi.isNotBlank()) {
                lines.add("CPU ABI: ${env.abi}")
            }
        }

        formatTimingLine(env, crash)?.let { lines.add(it) }
        crash.screen?.takeIf { it.isNotBlank() }?.let { lines.add("Screen: $it") }

        if (crash.events.isNotEmpty()) {
            lines.add(EVENTS_HEADER)
            lines.addAll(crash.events)
        }

        return capCrashSection(lines)
    }

    private fun formatMemoryLine(env: CrashEnv): String? {
        val parts = ArrayList<String>(2)
        if (env.heapUsedMb != null && env.heapMaxMb != null) {
            val memClass = env.memoryClassMb?.let { " (memory class ${formatInt(it)} MB)" }.orEmpty()
            parts.add("app heap ${formatInt(env.heapUsedMb)} of ${formatInt(env.heapMaxMb)} MB$memClass")
        } else if (env.memoryClassMb != null) {
            parts.add("memory class ${formatInt(env.memoryClassMb)} MB")
        }

        val deviceParts = ArrayList<String>(4)
        env.deviceRamMb?.let { deviceParts.add("device RAM ${formatInt(it)} MB") }
        env.deviceAvailMb?.let { deviceParts.add("${formatInt(it)} MB free") }
        env.lowRamDevice?.let { deviceParts.add("low-RAM device: ${if (it) "yes" else "no"}") }
        env.lowMemoryNow?.let { deviceParts.add("low memory: ${if (it) "yes" else "no"}") }
        if (deviceParts.isNotEmpty()) {
            parts.add(deviceParts.joinToString(", "))
        }

        return if (parts.isEmpty()) null else "Memory: ${parts.joinToString(DOT_SEP)}"
    }

    private fun formatExitMemoryLine(env: CrashEnv): String? {
        val parts = ArrayList<String>(2)
        env.pssKb?.let { parts.add("PSS ${formatInt((it / KB_PER_MB).toInt())} MB") }
        env.rssKb?.let { parts.add("RSS ${formatInt((it / KB_PER_MB).toInt())} MB") }
        return if (parts.isEmpty()) null else "Memory at exit: ${parts.joinToString(", ")}"
    }

    private fun formatTimingLine(env: CrashEnv?, crash: CrashDetails): String? {
        val parts = ArrayList<String>(3)
        env?.uptimeMs?.let { parts.add("${formatDuration(it)} after start") }
        env?.sinceInstallMs?.let { parts.add("installed ${formatDuration(it)} before") }
        if (crash.repeatCount >= 2) {
            parts.add("same crash ${crash.repeatCount} times in a row")
        }
        return if (parts.isEmpty()) null else "Timing: ${parts.joinToString(DOT_SEP)}"
    }

    private fun formatDuration(ms: Long): String {
        val seconds = ms.coerceAtLeast(0L) / MS_PER_SECOND
        if (seconds < SECONDS_THRESHOLD) return "$seconds s"
        val minutes = seconds / SECONDS_PER_MINUTE
        if (minutes < MINUTES_THRESHOLD) return "$minutes min"
        val hours = minutes / MINUTES_PER_HOUR
        return "$hours h"
    }

    private fun formatInt(value: Int): String =
        NumberFormat.getIntegerInstance(Locale.US).format(value)

    private fun capCrashSection(lines: MutableList<String>): String {
        var joined = lines.joinToString("\n")
        while (joined.length > MAX_CRASH_SECTION_CHARS && lines.size > 1) {
            lines.removeAt(lines.lastIndex)
            if (lines.lastOrNull() == EVENTS_HEADER) {
                lines.removeAt(lines.lastIndex)
            }
            joined = lines.joinToString("\n")
        }
        return if (joined.length > MAX_CRASH_SECTION_CHARS) {
            joined.take(MAX_CRASH_SECTION_CHARS)
        } else {
            joined
        }
    }
}
