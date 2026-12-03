package io.github.omeg4dev.fmhy.browser.download

import io.github.omeg4dev.fmhy.browser.WarningReason
import io.github.omeg4dev.fmhy.data.safety.SafetyStatus
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class RedirectTraceTest {

    private lateinit var server: MockWebServer
    private val client = OkHttpClient()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun followsRedirectChainToFinalUrl() = runTest {
        val url0 = server.url("/start").toString()
        val url1 = server.url("/mid").toString()
        val url2 = server.url("/end").toString()

        server.enqueue(MockResponse.Builder().code(301).addHeader("Location", "/mid").build())
        server.enqueue(MockResponse.Builder().code(302).addHeader("Location", url2).build())
        server.enqueue(MockResponse.Builder().code(200).build())

        val tracer = RedirectTracer(
            baseClient = client,
            checker = HopChecker { null },
            statusOf = { SafetyStatus.NO_DATA },
        )
        val result = tracer.trace(url0)

        assertNull(result.error)
        assertEquals(url2, result.finalUrl)
        assertEquals(2, result.redirectCount)
        assertEquals(3, result.hops.size)
        assertEquals(listOf(url0, url1, url2), result.hops.map { it.url })
        assertEquals(listOf<Int?>(301, 302, 200), result.hops.map { it.code })
    }

    @Test
    fun selfLoopStopsAtMaxHopsWithTooMany() = runTest {
        val loopUrl = server.url("/loop").toString()
        repeat(RedirectPath.MAX_HOPS + 2) {
            server.enqueue(MockResponse.Builder().code(302).addHeader("Location", "/loop").build())
        }

        val tracer = RedirectTracer(
            baseClient = client,
            checker = HopChecker { null },
            statusOf = { null },
        )
        val result = tracer.trace(loopUrl)

        assertEquals(TraceError.TOO_MANY, result.error)
        assertNull(result.finalUrl)
        assertEquals(RedirectPath.MAX_HOPS + 1, result.hops.size)
        assertEquals(RedirectPath.MAX_HOPS, result.redirectCount)
    }

    @Test
    fun head405RetriesOnceWithGet() = runTest {
        val url = server.url("/only-get").toString()
        server.enqueue(MockResponse.Builder().code(405).build())
        server.enqueue(MockResponse.Builder().code(200).body("hello body").build())

        val tracer = RedirectTracer(
            baseClient = client,
            checker = HopChecker { null },
            statusOf = { SafetyStatus.LISTED },
        )
        val result = tracer.trace(url)

        assertNull(result.error)
        assertEquals(url, result.finalUrl)
        assertEquals(1, result.hops.size)
        assertEquals(200, result.hops[0].code)
        assertEquals(SafetyStatus.LISTED, result.hops[0].status)

        val req1 = server.takeRequest()
        val req2 = server.takeRequest()
        assertEquals("HEAD", req1.method)
        assertEquals("GET", req2.method)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun serverShutDownReturnsUnreachableWithNullCode() = runTest {
        val url = server.url("/down").toString()
        server.close()

        val tracer = RedirectTracer(
            baseClient = client,
            checker = HopChecker { null },
            statusOf = { SafetyStatus.NO_DATA },
        )
        val result = tracer.trace(url)

        assertEquals(TraceError.UNREACHABLE, result.error)
        assertNull(result.finalUrl)
        assertEquals(1, result.hops.size)
        assertNull(result.hops[0].code)
        assertEquals(url, result.hops[0].url)
    }

    @Test
    fun attachesCheckerFlagAndStatusToMatchingHop() = runTest {
        val url0 = server.url("/safe").toString()
        val url1 = server.url("/flagged").toString()

        server.enqueue(MockResponse.Builder().code(302).addHeader("Location", "/flagged").build())
        server.enqueue(MockResponse.Builder().code(200).build())

        val expectedFlag = HopFlag("localhost", url1, WarningReason.UNSAFE)
        val tracer = RedirectTracer(
            baseClient = client,
            checker = HopChecker { u -> if (u == url1) expectedFlag else null },
            statusOf = { u -> if (u == url1) SafetyStatus.UNSAFE else SafetyStatus.STARRED },
        )
        val result = tracer.trace(url0)

        assertNull(result.error)
        assertEquals(2, result.hops.size)
        assertNull(result.hops[0].flag)
        assertEquals(SafetyStatus.STARRED, result.hops[0].status)
        assertEquals(expectedFlag, result.hops[1].flag)
        assertEquals(SafetyStatus.UNSAFE, result.hops[1].status)
    }

    @Test
    fun invalidInputReturnsInvalid() = runTest {
        val tracer = RedirectTracer(
            baseClient = client,
            checker = HopChecker { null },
            statusOf = { null },
        )

        for (bad in listOf("", "not a url", "ftp://example.com/file.zip", "javascript:alert(1)")) {
            val result = tracer.trace(bad)
            assertEquals(TraceError.INVALID, result.error)
            assertNull(result.finalUrl)
            assertEquals(0, result.hops.size)
            assertEquals(0, result.redirectCount)
        }
    }
}
