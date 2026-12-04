package io.github.omeg4dev.fmhy.browser.download

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadChecksTest {

    private class FakeScanClient(
        override val service: ScanService,
        override val maxUploadBytes: Long = 32L shl 20,
        private val onLookupFile: suspend (String) -> ServiceResult = {
            ServiceResult(service, ScanVerdict.UNKNOWN)
        },
        private val onLookupLink: suspend (String) -> ServiceResult = {
            ServiceResult(service, ScanVerdict.UNKNOWN)
        },
        private val onPoll: suspend (PendingAnalysis) -> ServiceResult? = { null },
    ) : ScanClient {
        var polls = 0
        override suspend fun lookupFile(sha256: String): ServiceResult = onLookupFile(sha256)
        override suspend fun lookupLink(url: String): ServiceResult = onLookupLink(url)
        override suspend fun upload(fileName: String, size: Long, open: () -> InputStream): PendingAnalysis =
            PendingAnalysis(service, "id", 0L)
        override suspend fun submitLink(url: String): PendingAnalysis =
            PendingAnalysis(service, "id", 0L)
        override suspend fun poll(pending: PendingAnalysis, sha256: String?): ServiceResult? {
            polls++
            return onPoll(pending)
        }
    }

    private fun buildZip(entries: List<Pair<String, ByteArray>>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun checkFileRunsServicesInParallelAndKeepsOrder() = runTest {
        val vtGate = CompletableDeferred<Unit>()
        val haStarted = CompletableDeferred<Unit>()

        val vtClient = FakeScanClient(
            service = ScanService.VIRUSTOTAL,
            onLookupFile = {
                vtGate.await()
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, 0, 70)
            },
        )
        val haClient = FakeScanClient(
            service = ScanService.HYBRID_ANALYSIS,
            onLookupFile = {
                haStarted.complete(Unit)
                ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.SUSPICIOUS)
            },
        )
        val runner = ScanRunner(
            clientFor = { if (it == ScanService.VIRUSTOTAL) vtClient else haClient },
            clock = { 1234L },
        )

        val deferred = async {
            runner.checkFile("sha", listOf(ScanService.VIRUSTOTAL, ScanService.HYBRID_ANALYSIS))
        }
        // HA must start without waiting for VT to finish
        haStarted.await()
        assertFalse(deferred.isCompleted)
        vtGate.complete(Unit)

        val result = deferred.await()
        assertEquals(listOf(ScanService.VIRUSTOTAL, ScanService.HYBRID_ANALYSIS), result.services.map { it.service })
        assertEquals(ScanVerdict.SUSPICIOUS, result.verdict)
    }

    @Test
    fun checkInnerFlagsResultWhenInnerHashIsDangerousAndStreamsUpdates() = runTest {
        val cleanBytes = "clean-dex".toByteArray()
        val evilBytes = "evil-exe".toByteArray()
        val evilSha = FileHash.sha256(ByteArrayInputStream(evilBytes))
        val zipBytes = buildZip(
            listOf(
                "classes.dex" to cleanBytes,
                "payload.exe" to evilBytes,
            ),
        )

        val vtClient = FakeScanClient(
            service = ScanService.VIRUSTOTAL,
            onLookupFile = { sha ->
                if (sha == evilSha) {
                    ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.DANGEROUS, 10, 70)
                } else {
                    ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, 0, 70)
                }
            },
        )
        val haClient = FakeScanClient(
            service = ScanService.HYBRID_ANALYSIS,
            onLookupFile = { ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.UNKNOWN) },
        )

        val runner = ScanRunner(
            clientFor = { if (it == ScanService.VIRUSTOTAL) vtClient else haClient },
            vtSpacingMs = 0L,
            vtLimitWaitMs = 0L,
        )

        val outer = ScanResult(
            kind = ScanKind.FILE,
            sha256 = "outer-sha",
            services = listOf(
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN),
                ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.UNKNOWN),
            ),
            checkedAt = 100L,
        )
        val updates = mutableListOf<ScanResult>()
        val final = runner.checkInner(
            open = { ByteArrayInputStream(zipBytes) },
            result = outer,
            services = listOf(ScanService.VIRUSTOTAL, ScanService.HYBRID_ANALYSIS),
            onUpdate = { updates.add(it) },
        )

        assertTrue(updates.first().innerChecking)
        assertEquals(0, updates.first().inner.size)
        assertEquals(3, updates.size)
        assertEquals(1, updates[1].inner.size)
        assertEquals(2, updates[2].inner.size)

        assertFalse(final.innerChecking)
        assertFalse(final.innerIncomplete)
        assertEquals(ScanVerdict.DANGEROUS, final.verdict)
        assertEquals(listOf("payload.exe"), final.flaggedInner.map { it.name })
    }

    @Test
    fun checkInnerRetriesVtLimitOnceAndAppliesSpacing() = runTest {
        val b1 = "file1".toByteArray()
        val b2 = "file2".toByteArray()
        val sha1 = FileHash.sha256(ByteArrayInputStream(b1))
        val sha2 = FileHash.sha256(ByteArrayInputStream(b2))
        val zipBytes = buildZip(listOf("classes.dex" to b1, "a.exe" to b2))

        var sha1Calls = 0
        var sha2Calls = 0
        val vtClient = FakeScanClient(
            service = ScanService.VIRUSTOTAL,
            onLookupFile = { sha ->
                when (sha) {
                    sha1 -> {
                        sha1Calls++
                        if (sha1Calls == 1) {
                            ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.LIMIT)
                        } else {
                            ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, 0, 70)
                        }
                    }
                    sha2 -> {
                        sha2Calls++
                        ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.LIMIT)
                    }
                    else -> ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN)
                }
            },
        )

        val runner = ScanRunner(
            clientFor = { vtClient },
            vtSpacingMs = 15_000L,
            vtLimitWaitMs = 60_000L,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        val outer = ScanResult(ScanKind.FILE, "outer", listOf(ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN)), 1L)

        val job = async {
            runner.checkInner(
                open = { ByteArrayInputStream(zipBytes) },
                result = outer,
                services = listOf(ScanService.VIRUSTOTAL),
                onUpdate = {},
            )
        }

        // First call runs immediately, hits LIMIT, waits 60s
        runCurrent()
        assertEquals(1, sha1Calls)
        assertEquals(0, sha2Calls)

        // Advance 60s -> retry succeeds for sha1; then 15s spacing before sha2
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(2, sha1Calls)
        assertEquals(0, sha2Calls)

        advanceTimeBy(15_000L)
        runCurrent()
        assertEquals(1, sha2Calls)

        // sha2 hits LIMIT, waits 60s, retries once, still LIMIT -> does not retry a 2nd time
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(2, sha2Calls)

        val final = job.await()
        assertEquals(ScanVerdict.NO_FLAGS, final.inner[0].verdict)
        assertEquals(ScanError.LIMIT, final.inner[1].services.single().error)
    }

    private fun pendingFile(vararg services: ScanService) = ScanResult(
        kind = ScanKind.FILE,
        sha256 = "sha",
        services = emptyList(),
        checkedAt = 0L,
        pending = services.map { PendingAnalysis(it, "a-${it.name}", 0L) },
    )

    @Test
    fun noKeyMeansNoPollAndPendingKeptUntilKeyReturns() = runTest {
        val vt = FakeScanClient(
            service = ScanService.VIRUSTOTAL,
            onPoll = { ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.NO_FLAGS, flagged = 0, engines = 61) },
        )
        val runner = ScanRunner(clientFor = { vt }, clock = { testScheduler.currentTime })
        val ready = MutableStateFlow(emptyList<ScanService>())

        val job = async { runner.awaitPending(pendingFile(ScanService.VIRUSTOTAL), 30_000L, ready) }
        advanceTimeBy(30 * 60 * 1000L)
        runCurrent()
        assertEquals(0, vt.polls)
        assertFalse(job.isCompleted)

        ready.value = listOf(ScanService.VIRUSTOTAL)
        val done = job.await()
        assertEquals(1, vt.polls)
        assertTrue(done.pending.isEmpty())
        assertEquals(ScanVerdict.NO_FLAGS, done.verdict)
        // Time spent without a key does not count toward the 20-minute limit.
        assertNull(done.services.single().detail)
    }

    @Test
    fun readyServiceIsPolledWhileServiceWithoutKeyStaysPending() = runTest {
        val vt = FakeScanClient(service = ScanService.VIRUSTOTAL)
        val ha = FakeScanClient(
            service = ScanService.HYBRID_ANALYSIS,
            onPoll = { ServiceResult(ScanService.HYBRID_ANALYSIS, ScanVerdict.NO_FLAGS) },
        )
        val runner = ScanRunner(
            clientFor = { if (it == ScanService.VIRUSTOTAL) vt else ha },
            clock = { testScheduler.currentTime },
        )
        val ready = MutableStateFlow(listOf(ScanService.HYBRID_ANALYSIS))

        val job = async {
            runner.awaitPending(pendingFile(ScanService.VIRUSTOTAL, ScanService.HYBRID_ANALYSIS), 30_000L, ready)
        }
        advanceTimeBy(5 * 60 * 1000L)
        runCurrent()
        assertEquals(1, ha.polls)
        assertEquals(0, vt.polls)
        assertFalse(job.isCompleted)
        job.cancel()
    }

    @Test
    fun keyRemovedDuringPollKeepsPendingInsteadOfKeyProblem() = runTest {
        val ready = MutableStateFlow(listOf(ScanService.VIRUSTOTAL))
        val vt = FakeScanClient(
            service = ScanService.VIRUSTOTAL,
            onPoll = {
                ready.value = emptyList()
                ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.BAD_KEY)
            },
        )
        val runner = ScanRunner(clientFor = { vt }, clock = { testScheduler.currentTime })

        val job = async { runner.awaitPending(pendingFile(ScanService.VIRUSTOTAL), 30_000L, ready) }
        advanceTimeBy(5 * 60 * 1000L)
        runCurrent()
        assertEquals(1, vt.polls)
        assertFalse(job.isCompleted)
        job.cancel()
    }

    @Test
    fun linkScanWithoutKeyGatingStillFailsWithKeyProblem() = runTest {
        val vt = FakeScanClient(
            service = ScanService.VIRUSTOTAL,
            onPoll = { ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, error = ScanError.BAD_KEY) },
        )
        val runner = ScanRunner(clientFor = { vt }, clock = { testScheduler.currentTime })

        val done = runner.awaitPending(pendingFile(ScanService.VIRUSTOTAL), 5_000L, ready = null)
        assertEquals(1, vt.polls)
        assertTrue(done.pending.isEmpty())
        assertEquals(ScanError.BAD_KEY, done.services.single().error)
    }
}
