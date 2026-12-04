package io.github.omeg4dev.fmhy.ui.check

import java.net.URI

private val WEB_URL_FALLBACK_REGEX = Regex(
    """https?://[^\s<>"{}|\\^`]+|(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\.)+[a-zA-Z]{2,}(?::\d{1,5})?(?:/[^\s<>"{}|\\^`]*)?"""
)

// An explicit http(s) link wins over any scheme-less match: Patterns.WEB_URL needs a dotted host, so it skips
// http://localhost:8793/x.apk and would take the file name x.apk as the domain.
private val SCHEME_URL_REGEX = Regex("""https?://[^\s<>"{}|\\^`]+""", RegexOption.IGNORE_CASE)

private fun String.trimUrlEnd(): String = trimEnd('.', ',', ';', '!', '?', ')')

fun looksLikeUrl(query: String): Boolean {
    val trimmed = query.trim()
    if (trimmed.isEmpty() || trimmed.contains(' ') || trimmed.contains('\t') || trimmed.contains('\n')) {
        return false
    }
    val hasScheme = trimmed.contains("://")
    val hasDot = trimmed.contains('.')
    val isLocalhost = trimmed.equals("localhost", ignoreCase = true) ||
        trimmed.startsWith("localhost:", ignoreCase = true) ||
        trimmed.startsWith("localhost/", ignoreCase = true)

    if (!hasScheme && !hasDot && !isLocalhost) {
        return false
    }

    val urlWithScheme = if (!hasScheme) "https://$trimmed" else trimmed
    return try {
        val uri = URI(urlWithScheme)
        val host = uri.host?.trim()
        if (host.isNullOrEmpty() || host.contains(' ') || host.contains('%')) {
            false
        } else {
            host.contains('.') || host.equals("localhost", ignoreCase = true)
        }
    } catch (_: Exception) {
        false
    }
}

fun extractFirstUrl(text: String): String {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return ""

    SCHEME_URL_REGEX.findAll(trimmed)
        .map { it.value.trimUrlEnd() }
        .firstOrNull { it.substringAfter("://").isNotEmpty() }
        ?.let { return it }

    val pattern = try {
        android.util.Patterns.WEB_URL
    } catch (_: Throwable) {
        null
    }

    if (pattern != null) {
        val matcher = pattern.matcher(trimmed)
        if (matcher.find()) {
            return matcher.group().trimUrlEnd()
        }
    } else {
        val match = WEB_URL_FALLBACK_REGEX.find(trimmed)
        if (match != null) {
            return match.value.trimUrlEnd()
        }
    }
    return trimmed
}
