package io.github.omeg4dev.fmhy.browser.download

import io.github.omeg4dev.fmhy.data.safety.SafetyStatus
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

enum class TraceError { TOO_MANY, UNREACHABLE, INVALID }

data class Hop(
    val url: String,
    val host: String,
    val code: Int?,
    val status: SafetyStatus?,
    val flag: HopFlag?,
    val insecure: Boolean,
)

data class RedirectTraceResult(
    val hops: List<Hop>,
    val finalUrl: String?,
    val error: TraceError?,
) {
    val redirectCount: Int get() = (hops.size - 1).coerceAtLeast(0)
}

class RedirectTracer(
    baseClient: OkHttpClient,
    private val checker: HopChecker,
    private val statusOf: suspend (String) -> SafetyStatus?,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val client: OkHttpClient = baseClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .cookieJar(CookieJar.NO_COOKIES)
        .cache(null)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    private data class HopResponse(val code: Int, val location: String?)

    suspend fun trace(url: String): RedirectTraceResult {
        val start = url.toHttpUrlOrNull()
        if (start == null || (start.scheme != "http" && start.scheme != "https")) {
            return RedirectTraceResult(emptyList(), null, TraceError.INVALID)
        }
        return withContext(ioDispatcher) {
            val hops = mutableListOf<Hop>()
            var current: HttpUrl = start
            var insecure = false
            var result: RedirectTraceResult? = null

            while (result == null) {
                coroutineContext.ensureActive()
                val hopUrl = if (hops.isEmpty()) url else current.toString()
                val host = current.host.lowercase().removePrefix("www.")
                val response = fetchHop(current)
                coroutineContext.ensureActive()
                val status = statusOf(hopUrl)
                val flag = checker.check(hopUrl)

                if (response == null) {
                    hops += Hop(
                        url = hopUrl,
                        host = host,
                        code = null,
                        status = status,
                        flag = flag,
                        insecure = insecure,
                    )
                    result = RedirectTraceResult(
                        hops = hops,
                        finalUrl = null,
                        error = TraceError.UNREACHABLE,
                    )
                } else {
                    hops += Hop(
                        url = hopUrl,
                        host = host,
                        code = response.code,
                        status = status,
                        flag = flag,
                        insecure = insecure,
                    )

                    val next = RedirectPath.nextUrl(current, response.location, response.code)
                    if (next == null) {
                        result = RedirectTraceResult(
                            hops = hops,
                            finalUrl = hopUrl,
                            error = null,
                        )
                    } else if (hops.size > RedirectPath.MAX_HOPS) {
                        result = RedirectTraceResult(
                            hops = hops,
                            finalUrl = null,
                            error = TraceError.TOO_MANY,
                        )
                    } else {
                        insecure = RedirectPath.isInsecureDowngrade(current, next)
                        current = next
                    }
                }
            }
            result
        }
    }

    private fun fetchHop(url: HttpUrl): HopResponse? {
        val headRequest = Request.Builder().url(url).head().build()
        try {
            client.newCall(headRequest).execute().use { response ->
                if (response.code != 405 && response.code != 501) {
                    return HopResponse(response.code, response.header("Location"))
                }
            }
        } catch (_: IOException) {
            // Fall through to GET retry once.
        }

        val getRequest = Request.Builder().url(url).get().build()
        return try {
            client.newCall(getRequest).execute().use { response ->
                HopResponse(response.code, response.header("Location"))
            }
        } catch (_: IOException) {
            null
        }
    }
}
