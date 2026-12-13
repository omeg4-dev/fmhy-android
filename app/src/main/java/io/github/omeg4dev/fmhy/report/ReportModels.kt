package io.github.omeg4dev.fmhy.report

import kotlinx.serialization.Serializable

enum class ReportArea(val label: String) {
    PAGE_DOES_NOT_LOAD("Page does not load"),
    LISTS("Lists"),
    SEARCH("Search"),
    DOWNLOADS("Downloads"),
    UPDATE("Update"),
    OTHER("Other"),
}

data class TechnicalInfo(
    val appVersion: String,
    val androidVersion: String,
    val deviceModel: String,
)

@Serializable
enum class CrashKind { CRASH, ANR, NATIVE, LOW_MEMORY, OTHER_EXIT }

@Serializable
data class ThrowableInfo(
    val className: String,
    val message: String? = null,
    val frames: List<String> = emptyList(),
)

@Serializable
data class CrashEnv(
    val versionName: String,
    val versionCode: Int,
    val flavor: String,
    val buildType: String,
    val sdkInt: Int,
    val abi: String,
    val heapMaxMb: Int?,
    val heapUsedMb: Int?,
    val memoryClassMb: Int?,
    val deviceRamMb: Int?,
    val deviceAvailMb: Int?,
    val lowRamDevice: Boolean?,
    val lowMemoryNow: Boolean?,
    val pssKb: Long? = null,
    val rssKb: Long? = null,
    val uptimeMs: Long?,
    val sinceInstallMs: Long?,
)

@Serializable
data class CrashDetails(
    val exceptionClass: String,
    val frames: List<String>,
    val timestamp: Long = System.currentTimeMillis(),
    val kind: CrashKind = CrashKind.CRASH,
    val message: String? = null,
    val thread: String? = null,
    val wrappedIn: List<ThrowableInfo> = emptyList(),
    val suppressed: List<ThrowableInfo> = emptyList(),
    val env: CrashEnv? = null,
    val screen: String? = null,
    val events: List<String> = emptyList(),
    val repeatCount: Int = 1,
    val exitDescription: String? = null,
) {
    companion object {
        private const val MAX_ROOT_FRAMES = 12
        private const val MAX_WRAPPED_FRAMES = 6
        private const val MAX_WRAPPED_COUNT = 3
        private const val MAX_SUPPRESSED_COUNT = 2

        fun from(
            throwable: Throwable,
            appPackage: String = "io.github.omeg4dev.fmhy",
            timestamp: Long = System.currentTimeMillis(),
            thread: String? = null,
            env: CrashEnv? = null,
            screen: String? = null,
            events: List<String> = emptyList(),
        ): CrashDetails {
            val chain = ArrayList<Throwable>(4)
            var current: Throwable? = throwable
            while (current != null && chain.none { it === current }) {
                chain.add(current)
                current = current.cause
            }
            val root = chain.last()
            val wrappedIn = chain
                .dropLast(1)
                .asReversed()
                .take(MAX_WRAPPED_COUNT)
                .map { outer ->
                    ThrowableInfo(
                        className = outer.javaClass.name,
                        message = ReportSanitizer.message(outer.message),
                        frames = FrameSelector.select(outer.stackTrace, appPackage, MAX_WRAPPED_FRAMES),
                    )
                }
            val suppressed = chain
                .asReversed()
                .flatMap { it.suppressed.asList() }
                .take(MAX_SUPPRESSED_COUNT)
                .map { sup ->
                    ThrowableInfo(
                        className = sup.javaClass.name,
                        message = ReportSanitizer.message(sup.message),
                        frames = emptyList(),
                    )
                }
            return CrashDetails(
                exceptionClass = root.javaClass.name,
                frames = FrameSelector.select(root.stackTrace, appPackage, MAX_ROOT_FRAMES),
                timestamp = timestamp,
                kind = CrashKind.CRASH,
                message = ReportSanitizer.message(root.message),
                thread = thread,
                wrappedIn = wrappedIn,
                suppressed = suppressed,
                env = env,
                screen = screen,
                events = events,
            )
        }
    }
}

data class ReportDraft(
    val area: ReportArea,
    val whatWentWrong: String,
    val expected: String = "",
    val includeTechnical: Boolean,
    val includePageUrl: Boolean,
    val pageUrl: String?,
    val isPrivateTab: Boolean,
    val technical: TechnicalInfo?,
    val crash: CrashDetails?,
)

data class IssueLink(
    val url: String,
    val truncated: Boolean,
)

const val DISCORD_PROFILE_URL = "https://discord.com/users/626069774002159619"

enum class ReportAction {
    GITHUB,
    DISCORD,
}

data class ReportRequest(
    val defaultArea: ReportArea = ReportArea.OTHER,
    val pageUrl: String? = null,
    val isPrivateTab: Boolean = false,
    val crash: CrashDetails? = null,
    val emphasizedAction: ReportAction? = null,
)
