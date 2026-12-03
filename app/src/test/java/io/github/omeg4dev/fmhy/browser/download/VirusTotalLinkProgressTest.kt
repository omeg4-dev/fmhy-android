package io.github.omeg4dev.fmhy.browser.download

import android.content.ContextWrapper
import io.github.omeg4dev.fmhy.data.CheckPrefs
import io.github.omeg4dev.fmhy.data.SettingsRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class VirusTotalLinkProgressTest {

    private lateinit var server: MockWebServer
    private lateinit var rewriteClient: OkHttpClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val baseUrl = server.url("/")
        rewriteClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val newUrl = req.url.newBuilder()
                    .scheme(baseUrl.scheme)
                    .host(baseUrl.host)
                    .port(baseUrl.port)
                    .build()
                chain.proceed(req.newBuilder().url(newUrl).build())
            }
            .build()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun fakeSettings(vtKey: String = "test-key"): SettingsRepository {
        val checkFlow = MutableStateFlow(CheckPrefs(virusTotalKey = vtKey))
        return Proxy.newProxyInstance(
            SettingsRepository::class.java.classLoader,
            arrayOf(SettingsRepository::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getCheckPrefs" -> checkFlow
                else -> error("Unexpected call: ${method.name}")
            }
        } as SettingsRepository
    }

    @Test
    fun pollLinkAnalysis_mapsRunningDoneAndErrors() = runTest {
        var now = 100_000L
        val client = VirusTotalClient(
            baseClient = rewriteClient,
            apiKey = { "key" },
            clock = { now.also { now += 20_000L } },
        )
        val pending = PendingAnalysis(ScanService.VIRUSTOTAL, "an-1", 100_000L)
        val url = "https://example.org/item"

        server.enqueue(
            MockResponse.Builder()
                .code(200)
                .body("""{"data":{"attributes":{"status":"queued","stats":{"harmless":2},"results":{"a":{},"b":{},"c":{}}}}}""")
                .build(),
        )
        assertEquals(VtPoll.Running(2, 3), client.pollLinkAnalysis(pending, url))

        server.enqueue(
            MockResponse.Builder()
                .code(200)
                .body("""{"data":{"attributes":{"status":"completed","stats":{"malicious":1,"suspicious":0,"harmless":9,"undetected":0},"results":{"e1":{"category":"malicious","result":"bad","engine_name":"E1"}}}}}""")
                .build(),
        )
        val done = client.pollLinkAnalysis(pending, url)
        assertTrue(done is VtPoll.Done)
        val doneRes = (done as VtPoll.Done).result
        assertEquals(ScanVerdict.SUSPICIOUS, doneRes.verdict)
        assertEquals(ScanLinks.linkReport(ScanService.VIRUSTOTAL, url), doneRes.reportUrl)
        assertEquals(1, doneRes.details?.flaggedEngines?.size)

        server.enqueue(MockResponse.Builder().code(429).body("{}").build())
        val limited = client.pollLinkAnalysis(pending, url)
        assertTrue(limited is VtPoll.Failed)
        assertEquals(ScanError.LIMIT, (limited as VtPoll.Failed).result.error)

        server.enqueue(MockResponse.Builder().code(200).body("not-json").build())
        val malformed = client.pollLinkAnalysis(pending, url)
        assertTrue(malformed is VtPoll.Failed)
        assertEquals(ScanError.OTHER, (malformed as VtPoll.Failed).result.error)

        server.close()
        val offline = client.pollLinkAnalysis(pending, url)
        assertTrue(offline is VtPoll.Failed)
        assertEquals(ScanError.OFFLINE, (offline as VtPoll.Failed).result.error)
    }

    @Test
    fun submitLinkWithProgress_reportsProgressThenEnrichesWithLookup() = runTest {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var now = 1_000_000L
            val checks = DownloadChecks(
                context = ContextWrapper(null),
                scope = scope,
                baseClient = rewriteClient,
                settings = fakeSettings(),
                clock = { now.also { now += 20_000L } },
                linkPollDelayMs = 1L,
            )

            // 1. submitLink
            server.enqueue(MockResponse.Builder().code(200).body("""{"data":{"id":"analysis-42"}}""").build())
            // 2. poll 1 -> running 5/10
            server.enqueue(
                MockResponse.Builder()
                    .code(200)
                    .body("""{"data":{"attributes":{"status":"queued","stats":{"harmless":5},"results":${"{"}${(1..10).joinToString(",") { "\"e$it\":{}" }}${"}"}}}}""")
                    .build(),
            )
            // 3. poll 2 -> completed
            server.enqueue(
                MockResponse.Builder()
                    .code(200)
                    .body("""{"data":{"attributes":{"status":"completed","stats":{"malicious":0,"suspicious":0,"harmless":10,"undetected":0},"results":{}}}}""")
                    .build(),
            )
            // 4. lookupLink enrichment (has categories and last_final_url)
            server.enqueue(
                MockResponse.Builder()
                    .code(200)
                    .body("""{"data":{"attributes":{"last_analysis_stats":{"malicious":0,"suspicious":0,"harmless":10,"undetected":0},"categories":{"V":"News"},"last_final_url":"https://final.example/"}}}""")
                    .build(),
            )

            val progressEvents = mutableListOf<Pair<Int, Int?>>()
            val result = checks.submitLinkWithProgress("https://short.example/") { r, t ->
                progressEvents += r to t
            }

            assertEquals(listOf(5 to 10), progressEvents)
            assertNull(result.error)
            assertEquals(ScanVerdict.NO_FLAGS, result.verdict)
            assertEquals(listOf("News"), result.details?.categories)
            assertEquals("https://final.example/", result.details?.finalUrl)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun submitLinkWithProgress_timesOutAfter20MinutesAndCanBeCancelled() = runTest {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var now = 0L
            val checks = DownloadChecks(
                context = ContextWrapper(null),
                scope = scope,
                baseClient = rewriteClient,
                settings = fakeSettings(),
                clock = {
                    val cur = now
                    now += 15 * 60_000L
                    cur
                },
                linkPollDelayMs = 1L,
            )

            server.enqueue(MockResponse.Builder().code(200).body("""{"data":{"id":"an-slow"}}""").build())
            server.enqueue(
                MockResponse.Builder()
                    .code(200)
                    .body("""{"data":{"attributes":{"status":"queued","stats":{},"results":{}}}}""")
                    .build(),
            )

            val timeoutRes = checks.submitLinkWithProgress("https://slow.example") { _, _ -> }
            assertEquals(ScanVerdict.UNKNOWN, timeoutRes.verdict)
            assertNull(timeoutRes.error)
            assertEquals("VirusTotal is taking longer than usual.", timeoutRes.detail)

            // Cancellation stops polling
            val cancelChecks = DownloadChecks(
                context = ContextWrapper(null),
                scope = scope,
                baseClient = rewriteClient,
                settings = fakeSettings(),
                clock = { 100L },
                linkPollDelayMs = 60_000L,
            )
            server.enqueue(MockResponse.Builder().code(200).body("""{"data":{"id":"an-cancel"}}""").build())
            server.enqueue(
                MockResponse.Builder()
                    .code(200)
                    .body("""{"data":{"attributes":{"status":"queued","stats":{},"results":{}}}}""")
                    .build(),
            )
            var cancelled = false
            val job = launch {
                try {
                    cancelChecks.submitLinkWithProgress("https://cancel.example") { _, _ -> }
                } catch (_: CancellationException) {
                    cancelled = true
                }
            }
            testScheduler.advanceTimeBy(100)
            job.cancel()
            job.join()
            assertTrue(cancelled)
            assertNotNull(timeoutRes.reportUrl)
        } finally {
            scope.cancel()
        }
    }
}
