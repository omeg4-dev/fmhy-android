package io.github.omeg4dev.fmhy.report

/**
 * Strips URLs, emails, IPs, filesystem paths, host names, and token-like substrings from
 * exception messages, exit descriptions, and breadcrumbs before they enter a crash report.
 */
object ReportSanitizer {
    private const val MAX_LENGTH = 200

    private val URL_REGEX = Regex("""[a-zA-Z][a-zA-Z0-9+.-]*://\S+""")
    private val EMAIL_REGEX = Regex("""[^\s@]+@[^\s@]+\.[a-zA-Z]{2,}""")
    private val IP_REGEX = Regex("""\b\d{1,3}(\.\d{1,3}){3}(:\d+)?\b""")
    private val PATH_REGEX = Regex("""(?<![\w.])/(?:[^\s/:,;]+/)+[^\s/:,;]*""")
    private val HOST_REGEX = Regex("""\b(?:[a-z0-9-]+\.)+[a-z]{2,24}\b""")
    private val TOKEN_REGEX = Regex("""[A-Za-z0-9_+/=-]{24,}""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    private val ALLOWED_PACKAGE_ROOTS = listOf(
        "java.",
        "javax.",
        "kotlin.",
        "kotlinx.",
        "android.",
        "androidx.",
        "dalvik.",
        "libcore.",
        "sun.",
        "okhttp3.",
        "okio.",
        "org.json.",
        "com.google.",
        "io.github.omeg4dev.",
    )

    @Suppress("TooGenericExceptionCaught")
    fun message(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return try {
            var s = raw
            s = URL_REGEX.replace(s, "<url>")
            s = EMAIL_REGEX.replace(s, "<email>")
            s = IP_REGEX.replace(s, "<ip>")
            s = PATH_REGEX.replace(s, "<path>")
            s = HOST_REGEX.replace(s) { match ->
                val value = match.value
                if (ALLOWED_PACKAGE_ROOTS.any { value.startsWith(it) }) value else "<host>"
            }
            s = TOKEN_REGEX.replace(s, "<token>")
            s = WHITESPACE_REGEX.replace(s, " ").trim()
            if (s.isEmpty()) {
                null
            } else if (s.length > MAX_LENGTH) {
                s.take(MAX_LENGTH) + "\u2026"
            } else {
                s
            }
        } catch (_: Throwable) {
            null
        }
    }
}
