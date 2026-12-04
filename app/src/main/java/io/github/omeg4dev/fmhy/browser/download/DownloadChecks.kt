package io.github.omeg4dev.fmhy.browser.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import io.github.omeg4dev.fmhy.BuildConfig
import io.github.omeg4dev.fmhy.browser.BrowserActivity
import io.github.omeg4dev.fmhy.data.CheckPrefs
import io.github.omeg4dev.fmhy.data.SettingsRepository
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

// A key with characters that can't go into an HTTP header makes OkHttp throw IllegalArgumentException.
private fun errorOf(e: Exception): ScanError = when (e) {
    is ScanException -> e.error
    is IllegalArgumentException -> ScanError.BAD_KEY
    else -> ScanError.OTHER
}

sealed interface CheckSource {
    val fileName: String
    val size: Long
    fun open(): InputStream

    data class OfFile(val file: File, override val fileName: String) : CheckSource {
        override val size: Long get() = file.length()
        override fun open(): InputStream = file.inputStream()
    }

    data class OfUri(
        val context: Context,
        val uri: Uri,
        override val fileName: String,
        override val size: Long,
    ) : CheckSource {
        override fun open(): InputStream = context.contentResolver.openInputStream(uri)
            ?: throw FileNotFoundException("Cannot open stream for $uri")
    }
}

class DownloadChecks(
    private val context: Context,
    private val scope: CoroutineScope,
    baseClient: OkHttpClient,
    private val settings: SettingsRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val linkPollDelayMs: Long = 5_000L,
    private val vtSpacingMs: Long = 15_000L,
    private val vtLimitWaitMs: Long = 60_000L,
    private val clientFor: ((ScanService) -> ScanClient)? = null,
) {
    val prefs: StateFlow<CheckPrefs> = settings.checkPrefs.stateIn(
        scope,
        SharingStarted.Eagerly,
        CheckPrefs(),
    )

    private val vtClient by lazy {
        VirusTotalClient(
            baseClient = baseClient,
            apiKey = { prefs.value.virusTotalKey },
            clock = clock,
        )
    }

    private val haClient by lazy {
        HybridAnalysisClient(
            baseClient = baseClient,
            apiKey = { prefs.value.hybridKey },
            clock = clock,
        )
    }

    private val runner by lazy {
        ScanRunner(
            clientFor = ::client,
            clock = clock,
            vtSpacingMs = vtSpacingMs,
            vtLimitWaitMs = vtLimitWaitMs,
        )
    }

    fun client(service: ScanService): ScanClient = clientFor?.invoke(service) ?: when (service) {
        ScanService.VIRUSTOTAL -> vtClient
        ScanService.HYBRID_ANALYSIS -> haClient
    }

    suspend fun checkLink(url: String, services: List<ScanService>): ScanResult =
        runner.checkLink(url, services)

    suspend fun fingerprint(source: CheckSource, onProgress: (Long) -> Unit = {}): String = withContext(Dispatchers.IO) {
        source.open().use { stream ->
            FileHash.sha256(
                input = stream,
                totalBytes = source.size,
                onProgress = onProgress,
                isActive = { coroutineContext.isActive },
            )
        }
    }

    suspend fun checkFile(sha256: String, services: List<ScanService>): ScanResult =
        runner.checkFile(sha256, services)

    suspend fun checkInner(
        source: CheckSource,
        result: ScanResult,
        services: List<ScanService>,
        onUpdate: (ScanResult) -> Unit,
    ): ScanResult = runner.checkInner(source::open, result, services, onUpdate)

    suspend fun upload(
        source: CheckSource,
        sha256: String,
        service: ScanService,
        previous: ScanResult?,
    ): ScanResult {
        val existingServices = previous?.services?.filter { it.service != service } ?: emptyList()
        val existingPending = previous?.pending?.filter { it.service != service } ?: emptyList()
        val kind = previous?.kind ?: ScanKind.FILE
        val existingInner = previous?.inner ?: emptyList()
        val existingInnerIncomplete = previous?.innerIncomplete ?: false

        return try {
            debugLog("upload ${service.name} name=${source.fileName} size=${source.size}")
            val pendingAnalysis = client(service).upload(
                fileName = source.fileName,
                size = source.size,
                open = source::open,
            )
            debugLog("upload ${service.name} accepted, analysis=${pendingAnalysis.analysisId}")
            ScanResult(
                kind = kind,
                sha256 = sha256,
                services = existingServices,
                checkedAt = clock(),
                pending = existingPending + pendingAnalysis,
                inner = existingInner,
                innerIncomplete = existingInnerIncomplete,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            debugLog("upload ${service.name} failed: ${errorOf(e)}")
            val errResult = ServiceResult(
                service = service,
                verdict = ScanVerdict.UNKNOWN,
                error = errorOf(e),
            )
            ScanResult(
                kind = kind,
                sha256 = sha256,
                services = existingServices + errResult,
                checkedAt = clock(),
                pending = existingPending,
                inner = existingInner,
                innerIncomplete = existingInnerIncomplete,
            )
        }
    }

    /** Asks [service] to scan [url], then waits for the verdict. Failures come back as an error result. */
    suspend fun submitLink(url: String, service: ScanService): ScanResult {
        val reportUrl = ScanLinks.linkReport(service, url)
        debugLog("submit ${service.name} url=$url")
        val pending = try {
            client(service).submitLink(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            debugLog("submit ${service.name} failed: ${errorOf(e)}")
            return ScanResult(ScanKind.LINK, null, listOf(failed(service, errorOf(e))), clock())
        }
        debugLog("submit ${service.name} accepted, analysis=${pending.analysisId}")
        // Link scans are not key-gated: without a key they fail instead of waiting.
        val done = runner.awaitPending(
            ScanResult(ScanKind.LINK, null, emptyList(), clock(), pending = listOf(pending)),
            pollEveryMs = 5_000L,
            ready = null,
            log = ::debugLog,
        )
        return done.copy(services = done.services.map { it.copy(reportUrl = reportUrl) })
    }

    /** Submits [url] to VirusTotal and polls with live progress callbacks until done, failed, or timed out. */
    suspend fun submitLinkWithProgress(
        url: String,
        onProgress: (reported: Int, total: Int?) -> Unit,
    ): ServiceResult {
        val reportUrl = ScanLinks.linkReport(ScanService.VIRUSTOTAL, url)
        val vt = client(ScanService.VIRUSTOTAL) as VirusTotalClient
        val pending = try {
            vt.submitLink(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ScanException) {
            return ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, reportUrl = reportUrl, error = e.error)
        } catch (e: Exception) {
            return ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, reportUrl = reportUrl, error = errorOf(e))
        }

        val maxWaitMs = 20 * 60 * 1000L
        val start = clock()
        while (true) {
            if (clock() - start >= maxWaitMs) {
                return ServiceResult(
                    service = ScanService.VIRUSTOTAL,
                    verdict = ScanVerdict.UNKNOWN,
                    detail = "VirusTotal is taking longer than usual.",
                    reportUrl = reportUrl,
                    error = null,
                )
            }
            val poll = try {
                vt.pollLinkAnalysis(pending, url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return ServiceResult(ScanService.VIRUSTOTAL, ScanVerdict.UNKNOWN, reportUrl = reportUrl, error = errorOf(e))
            }
            when (poll) {
                is VtPoll.Running -> {
                    onProgress(poll.reported, poll.total)
                    if (clock() - start >= maxWaitMs) {
                        return ServiceResult(
                            service = ScanService.VIRUSTOTAL,
                            verdict = ScanVerdict.UNKNOWN,
                            detail = "VirusTotal is taking longer than usual.",
                            reportUrl = reportUrl,
                            error = null,
                        )
                    }
                    delay(linkPollDelayMs)
                }
                is VtPoll.Done -> {
                    val full = guarded(ScanService.VIRUSTOTAL) { vt.lookupLink(url) }
                    return if (full != null && full.error == null && full.verdict != ScanVerdict.UNKNOWN) {
                        full
                    } else {
                        poll.result
                    }
                }
                is VtPoll.Failed -> return poll.result
            }
        }
    }

    /**
     * Waits for the file analyses in [result]. A service without a key (cleared or switched off) is not polled:
     * its analysis stays pending and polling resumes once the key is back, also after an app restart.
     */
    suspend fun awaitPending(result: ScanResult, pollEveryMs: Long = 30_000L): ScanResult =
        runner.awaitPending(result, pollEveryMs, ready = prefs.map { it.readyServices }, log = ::debugLog)

    // Debug builds only: lets an emulator test see that a submit or upload reached the service.
    private fun debugLog(msg: String) {
        if (BuildConfig.DEBUG) Log.d("FmhyScan", msg)
    }

    /** Clients map HTTP and network failures themselves; anything else must not crash the app. */
    // Clients map HTTP and network failures themselves; anything else must not crash the app.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun guarded(service: ScanService, call: suspend () -> ServiceResult?): ServiceResult? = try {
        call()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        failed(service, errorOf(e))
    }

    private fun failed(service: ScanService, error: ScanError) =
        ServiceResult(service = service, verdict = ScanVerdict.UNKNOWN, error = error)


    fun notifyAnalysisDone(id: Int, fileName: String?, result: ScanResult) {
        if (DownloadService.isAppInForeground()) return
        try {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (!nm.areNotificationsEnabled()) return
            nm.createNotificationChannel(
                NotificationChannel(
                    DownloadService.FILE_CHECKS_CHANNEL_ID,
                    "File checks",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
            val open = PendingIntent.getActivity(
                context,
                id,
                Intent(context, BrowserActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    .putExtra(DownloadService.EXTRA_OPEN_DOWNLOADS, true),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val builder = Notification.Builder(context, DownloadService.FILE_CHECKS_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Analysis finished")
                .setContentText("${fileName ?: "File"}: ${result.verdict.label}")
                .setContentIntent(open)
                .setAutoCancel(true)
            nm.notify(id, builder.build())
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }

    fun trackInBackground(result: ScanResult, fileName: String?) {
        scope.launch {
            val finalResult = awaitPending(result)
            notifyAnalysisDone(7900, fileName, finalResult)
        }
    }
}

internal class ScanRunner(
    private val clientFor: (ScanService) -> ScanClient,
    private val clock: () -> Long = System::currentTimeMillis,
    private val vtSpacingMs: Long = 15_000L,
    private val vtLimitWaitMs: Long = 60_000L,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun checkLink(url: String, services: List<ScanService>): ScanResult = ScanResult(
        kind = ScanKind.LINK,
        sha256 = null,
        services = lookupParallel(services) { it.lookupLink(url) },
        checkedAt = clock(),
    )

    suspend fun checkFile(sha256: String, services: List<ScanService>): ScanResult = ScanResult(
        kind = ScanKind.FILE,
        sha256 = sha256,
        services = lookupParallel(services) { it.lookupFile(sha256) },
        checkedAt = clock(),
    )

    /**
     * Polls every pending analysis until all are done or [maxWaitMs] has passed. With [ready] set, a service that
     * is not in it is not polled and its analysis stays pending; when only such analyses are left this suspends
     * until one of their services is ready again, then restarts the timeout. With [ready] null every service is
     * polled with whatever key it has.
     */
    suspend fun awaitPending(
        result: ScanResult,
        pollEveryMs: Long = 30_000L,
        ready: Flow<List<ScanService>>?,
        maxWaitMs: Long = 20 * 60 * 1000L,
        log: (String) -> Unit = {},
    ): ScanResult {
        var start = clock()
        var current = result

        while (current.pending.isNotEmpty()) {
            val remainingPending = mutableListOf<PendingAnalysis>()
            val updatedServices = current.services.toMutableList()
            val readyNow = ready?.first()

            for (pending in current.pending) {
                val name = pending.service.name
                if (readyNow != null && pending.service !in readyNow) {
                    log("poll $name skipped: no key")
                    remainingPending.add(pending)
                } else if (clock() - start >= maxWaitMs) {
                    updatedServices.removeAll { it.service == pending.service }
                    updatedServices.add(
                        ServiceResult(
                            service = pending.service,
                            verdict = ScanVerdict.UNKNOWN,
                            detail = "Analysis is taking longer than usual. Check again later.",
                            reportUrl = current.sha256?.let { ScanLinks.fileReport(pending.service, it) },
                            error = null,
                        ),
                    )
                } else {
                    val pollResult = guardedPoll(pending, current.sha256)
                    when {
                        pollResult == null -> {
                            log("poll $name running")
                            remainingPending.add(pending)
                        }
                        // The key was removed while this request was in flight: keep the analysis, not the 401.
                        pollResult.error == ScanError.BAD_KEY && ready != null &&
                            pending.service !in ready.first() -> {
                            log("poll $name key removed mid-poll, kept pending")
                            remainingPending.add(pending)
                        }
                        else -> {
                            log("poll $name done verdict=${pollResult.verdict} error=${pollResult.error}")
                            updatedServices.removeAll { it.service == pending.service }
                            updatedServices.add(pollResult)
                        }
                    }
                }
            }

            current = current.copy(
                services = updatedServices,
                checkedAt = clock(),
                pending = remainingPending,
            )

            if (current.pending.isEmpty()) break
            val waiting = current.pending.map { it.service }.toSet()
            val readyAfter = ready?.first()
            if (readyAfter != null && waiting.none { it in readyAfter }) {
                log("waiting for a key: ${waiting.joinToString { it.name }}")
                ready.first { list -> list.any { it in waiting } }
                log("key back, polling resumes")
                start = clock()
            } else if (clock() - start < maxWaitMs) {
                delay(pollEveryMs)
            }
        }
        return current
    }

    // Clients map HTTP and network failures themselves; anything else must not crash the app.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun guardedPoll(pending: PendingAnalysis, sha256: String?): ServiceResult? = try {
        clientFor(pending.service).poll(pending, sha256)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ServiceResult(
            service = pending.service,
            verdict = ScanVerdict.UNKNOWN,
            error = errorOf(e),
        )
    }

    suspend fun checkInner(
        open: () -> InputStream,
        result: ScanResult,
        services: List<ScanService>,
        onUpdate: (ScanResult) -> Unit,
    ): ScanResult {
        val listing = withContext(ioDispatcher) {
            open().use { stream ->
                ArchiveScan.list(stream, isActive = { coroutineContext.isActive })
            }
        }
        val incomplete = listing.incomplete || listing.skipped > 0
        onUpdate(result.copy(innerChecking = true))

        val files = listing.files
        if (files.isEmpty()) {
            return result.copy(
                inner = emptyList(),
                innerIncomplete = incomplete,
                innerChecking = false,
            )
        }

        val accumulated = mutableListOf<InnerResult>()
        coroutineScope {
            val haDeferreds = if (ScanService.HYBRID_ANALYSIS in services) {
                files.map { file ->
                    async { lookupFile(ScanService.HYBRID_ANALYSIS, file.sha256) }
                }
            } else {
                emptyList()
            }

            val vtDeferreds = if (ScanService.VIRUSTOTAL in services) {
                List(files.size) { CompletableDeferred<ServiceResult>() }
            } else {
                emptyList()
            }

            if (ScanService.VIRUSTOTAL in services) {
                launch {
                    for ((index, file) in files.withIndex()) {
                        if (index > 0 && vtSpacingMs > 0L) {
                            delay(vtSpacingMs)
                        }
                        var vtRes = lookupFile(ScanService.VIRUSTOTAL, file.sha256)
                        if (vtRes.error == ScanError.LIMIT) {
                            if (vtLimitWaitMs > 0L) {
                                delay(vtLimitWaitMs)
                            }
                            vtRes = lookupFile(ScanService.VIRUSTOTAL, file.sha256)
                        }
                        vtDeferreds[index].complete(vtRes)
                    }
                }
            }

            for ((index, file) in files.withIndex()) {
                val serviceResults = services.map { service ->
                    when (service) {
                        ScanService.VIRUSTOTAL -> vtDeferreds[index].await()
                        ScanService.HYBRID_ANALYSIS -> haDeferreds[index].await()
                    }
                }
                accumulated.add(InnerResult(file.name, file.sha256, serviceResults))
                onUpdate(result.copy(inner = accumulated.toList(), innerChecking = true))
            }
        }

        return result.copy(
            inner = accumulated.toList(),
            innerIncomplete = incomplete,
            innerChecking = false,
        )
    }

    private suspend fun lookupParallel(
        services: List<ScanService>,
        call: suspend (ScanClient) -> ServiceResult,
    ): List<ServiceResult> = coroutineScope {
        services.map { service ->
            async {
                guarded(service) { call(clientFor(service)) } ?: failed(service, ScanError.OTHER)
            }
        }.awaitAll()
    }

    private suspend fun lookupFile(service: ScanService, sha256: String): ServiceResult =
        guarded(service) { clientFor(service).lookupFile(sha256) } ?: failed(service, ScanError.OTHER)

    // Clients map HTTP and network failures themselves; anything else must not crash the app.
    @Suppress("TooGenericExceptionCaught")
    private suspend fun guarded(service: ScanService, call: suspend () -> ServiceResult?): ServiceResult? = try {
        call()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        failed(service, errorOf(e))
    }

    private fun failed(service: ScanService, error: ScanError) =
        ServiceResult(service = service, verdict = ScanVerdict.UNKNOWN, error = error)

    private fun errorOf(e: Exception): ScanError = when (e) {
        is ScanException -> e.error
        is IllegalArgumentException -> ScanError.BAD_KEY
        else -> ScanError.OTHER
    }
}
