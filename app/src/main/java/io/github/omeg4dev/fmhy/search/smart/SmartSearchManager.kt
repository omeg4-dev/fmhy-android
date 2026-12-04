package io.github.omeg4dev.fmhy.search.smart

import android.util.Log
import io.github.omeg4dev.fmhy.BuildConfig
import io.github.omeg4dev.fmhy.data.DatasetStore
import io.github.omeg4dev.fmhy.data.SettingsRepository
import io.github.omeg4dev.fmhy.data.search.smart.EntryVectorIndex
import io.github.omeg4dev.fmhy.data.search.smart.SemanticRanker
import io.github.omeg4dev.fmhy.data.search.smart.StaticEmbedder
import io.github.omeg4dev.fmhy.data.search.smart.StaticModel
import io.github.omeg4dev.fmhy.data.search.smart.StaticModelFile
import io.github.omeg4dev.fmhy.net.ProxyIOException
import io.github.omeg4dev.fmhy.work.NetworkKind
import io.github.omeg4dev.fmhy.work.NetworkMonitor
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

sealed interface SmartState {
    data object NotInstalled : SmartState
    data class Downloading(val bytes: Long, val total: Long) : SmartState
    data class Indexing(val done: Int, val total: Int) : SmartState
    data class Ready(val sizeBytes: Long) : SmartState
    data class Failed(val message: String, val sizeBytes: Long = 0L) : SmartState
}

/**
 * Manages the opt-in static embedding model download, SHA-256 verification, gunzip extraction,
 * on-device entry vector indexing, and lazy loading of [SemanticRanker].
 */
class SmartSearchManager(
    private val dir: File,
    private val datasetStore: DatasetStore,
    private val okHttpClient: OkHttpClient,
    private val settingsRepository: SettingsRepository,
    private val networkMonitor: NetworkMonitor,
    private val appScope: CoroutineScope,
    private val enabled: Boolean = BuildConfig.SMART_SEARCH_ENABLED,
    private val isDebug: Boolean = BuildConfig.DEBUG,
    private val debugUrlProvider: () -> String? = ::readDebugUrlOverride,
    private val modelUrl: String = URL,
    private val expectedSha256: String = SHA256,
    private val expectedSizeBytes: Long = SIZE_BYTES,
    private val maxModelBytes: Long = MAX_MODEL_BYTES,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val _state = MutableStateFlow<SmartState>(SmartState.NotInstalled)
    val state: StateFlow<SmartState> = _state.asStateFlow()

    private val jobMutex = Mutex()
    private val rankerMutex = Mutex()

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var cachedRanker: SemanticRanker? = null

    @Volatile
    private var cachedIndex: EntryVectorIndex? = null

    @Volatile
    private var started = false

    private val modelFile: File get() = File(dir, MODEL_FILE_NAME)
    private val vectorsFile: File get() = File(dir, VECTORS_FILE_NAME)
    private val partFile: File get() = File(dir, PART_FILE_NAME)

    /** Inspects existing files on IO without parsing the model, and subscribes to dataset syncs. */
    fun start() {
        if (!enabled || started) return
        started = true
        appScope.launch(ioDispatcher) {
            if (modelFile.exists()) {
                _state.value = SmartState.Ready(folderSize())
            }
            datasetStore.changes.drop(1).collect {
                if (datasetStore.isAvailable && modelFile.exists()) {
                    val cur = _state.value
                    if (cur !is SmartState.Downloading && cur !is SmartState.Indexing) {
                        runIndexUpdate(showIndexingState = false)
                    }
                }
            }
        }
    }

    /** Downloads and extracts the model (if needed), verifies SHA-256, and indexes entries. */
    fun download(useMobileData: Boolean): Job? {
        if (!enabled) return null
        val job = appScope.launch(ioDispatcher) {
            val wifiOnly = settingsRepository.dataUsagePrefs.first().appDataWifiOnly
            val kind = networkMonitor.kind.value
            if (wifiOnly && kind == NetworkKind.MOBILE && !useMobileData) {
                return@launch
            }
            jobMutex.withLock {
                performDownloadAndIndex()
            }
        }
        activeJob = job
        return job
    }

    /**
     * Returns a ready [SemanticRanker], lazily reading the model from disk on first use on
     * [ioDispatcher]. Returns null when not installed or while downloading/first indexing.
     */
    suspend fun ranker(): SemanticRanker? {
        if (!enabled) return null
        cachedRanker?.let { return it }
        val curState = _state.value
        if (curState is SmartState.Downloading || curState is SmartState.Indexing) return null
        return rankerMutex.withLock {
            cachedRanker?.let { return@withLock it }
            val model = withContext(ioDispatcher) {
                if (!modelFile.exists()) return@withContext null
                try {
                    StaticModelFile.read(modelFile)
                } catch (e: IOException) {
                    logW("Corrupt smart search model: ${e.message}", e)
                    null
                }
            } ?: return@withLock null
            val embedder = StaticEmbedder(model)
            val index = EntryVectorIndex(vectorsFile, embedder, computeDispatcher)
            val ranker = SemanticRanker(embedder, index)
            cachedIndex = index
            if (datasetStore.isAvailable) {
                val version = try {
                    datasetStore.version()
                } catch (_: IllegalStateException) {
                    null
                }
                if (version != null) {
                    val (upToDate, missingVectors) = withContext(ioDispatcher) {
                        index.isDiskUpToDate(version) to !vectorsFile.exists()
                    }
                    if (!upToDate) {
                        appScope.launch(ioDispatcher) {
                            runIndexUpdate(showIndexingState = missingVectors, preloadedModel = model)
                        }
                        if (missingVectors) {
                            return@withLock null
                        }
                    }
                }
            }
            cachedRanker = ranker
            ranker
        }
    }

    /** Cancels any active work, deletes the smart-search folder, and resets `searchSmart`. */
    suspend fun remove() {
        withContext(NonCancellable + ioDispatcher) {
            val running = activeJob
            activeJob = null
            running?.cancelAndJoin()
            jobMutex.withLock {
                rankerMutex.withLock {
                    cachedRanker = null
                    cachedIndex = null
                }
                dir.deleteRecursively()
                _state.value = SmartState.NotInstalled
                settingsRepository.updateHome { it.copy(searchSmart = false) }
            }
        }
    }

    private suspend fun performDownloadAndIndex() {
        val tmpModelFile = File(dir, "$MODEL_FILE_NAME.tmp")
        var deletePartOnFailure = false
        try {
            if (!dir.exists() && !dir.mkdirs()) {
                throw IOException("Could not create smart search directory")
            }
            tmpModelFile.delete()

            val resolved = resolveUrl()
            val parsedUrl = resolved.url.toHttpUrlOrNull()
                ?: throw IOException("Invalid smart search model URL")
            if (!isAllowedUrl(parsedUrl, resolved.allowLoopbackHttp)) {
                throw IOException("Smart search download requires HTTPS")
            }

            if (!modelFile.exists()) {
                downloadGz(parsedUrl, resolved.allowLoopbackHttp)
                deletePartOnFailure = true
                if (!verifySha256(partFile, expectedSha256)) {
                    throw IOException("Smart search model SHA-256 verification failed")
                }
                extractAndValidateModel(partFile, tmpModelFile)
                moveAtomically(tmpModelFile, modelFile)
                partFile.delete()
            }

            val model = withContext(ioDispatcher) { StaticModelFile.read(modelFile) }
            val embedder = StaticEmbedder(model)
            val index = EntryVectorIndex(vectorsFile, embedder, computeDispatcher)
            rankerMutex.withLock {
                cachedIndex = index
            }
            if (datasetStore.isAvailable) {
                updateIndexWithProgress(index, showIndexingState = true)
            }
            rankerMutex.withLock {
                cachedRanker = SemanticRanker(embedder, index)
            }
            _state.value = SmartState.Ready(folderSize())
        } catch (e: CancellationException) {
            tmpModelFile.delete()
            throw e
        } catch (e: IOException) {
            handleSetupFailure(e, tmpModelFile, deletePartOnFailure)
        } catch (e: IllegalStateException) {
            handleSetupFailure(e, tmpModelFile, deletePartOnFailure)
        }
    }

    private fun handleSetupFailure(e: Exception, tmpModelFile: File, deletePartOnFailure: Boolean) {
        logE("Smart search setup failed: ${e.message}", e)
        tmpModelFile.delete()
        if (deletePartOnFailure) {
            partFile.delete()
        }
        val msg = (e as? ProxyIOException ?: e.cause as? ProxyIOException)?.message
            ?: e.message
            ?: "Smart search download failed"
        _state.value = SmartState.Failed(msg, folderSize())
    }

    private suspend fun downloadGz(url: HttpUrl, allowLoopbackHttp: Boolean) {
        val callClient = okHttpClient.newBuilder()
            .callTimeout(0, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        var downloadedBytes = 0L
        val requestBuilder = Request.Builder().url(url)
        if (partFile.exists() && partFile.length() > 0) {
            downloadedBytes = partFile.length()
            requestBuilder.header("Range", "bytes=$downloadedBytes-")
        }
        _state.value = SmartState.Downloading(downloadedBytes, expectedSizeBytes)

        callClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                if (response.code == 416) {
                    partFile.delete()
                    val freshReq = Request.Builder().url(url).build()
                    callClient.newCall(freshReq).execute().use { freshResp ->
                        if (!freshResp.isSuccessful) {
                            throw IOException("Server returned HTTP ${freshResp.code}")
                        }
                        streamToPart(freshResp, 0L, append = false, allowLoopbackHttp = allowLoopbackHttp)
                    }
                } else {
                    throw IOException("Server returned HTTP ${response.code}")
                }
            } else {
                val append = response.code == 206
                val startOffset = if (append) downloadedBytes else 0L
                streamToPart(response, startOffset, append, allowLoopbackHttp)
            }
        }
    }

    private suspend fun streamToPart(
        response: Response,
        startOffset: Long,
        append: Boolean,
        allowLoopbackHttp: Boolean,
    ) {
        if (!isAllowedUrl(response.request.url, allowLoopbackHttp)) {
            throw IOException("Smart search download left HTTPS")
        }
        val body = response.body
        val limit = maxOf(expectedSizeBytes * 2L, MAX_DOWNLOAD_BYTES)
        val announced = body.contentLength()
        if (announced > 0 && startOffset + announced > limit) {
            throw IOException("Smart search file is larger than expected")
        }
        val total = when {
            expectedSizeBytes > 0 -> expectedSizeBytes
            announced > 0 -> announced + startOffset
            else -> -1L
        }

        var currentBytes = startOffset
        var lastUpdateMs = System.currentTimeMillis()
        var lastFraction = if (total > 0) currentBytes.toFloat() / total else 0f

        FileOutputStream(partFile, append).use { out ->
            body.byteStream().use { input ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    currentCoroutineContext().ensureActive()
                    if (currentBytes + read > limit) {
                        throw IOException("Smart search file is larger than expected")
                    }
                    out.write(buffer, 0, read)
                    currentBytes += read

                    val now = System.currentTimeMillis()
                    val fraction = if (total > 0) currentBytes.toFloat() / total else 0f
                    if (now - lastUpdateMs >= PROGRESS_INTERVAL_MS || (fraction - lastFraction) >= PROGRESS_MIN_STEP) {
                        _state.value = SmartState.Downloading(currentBytes, total)
                        lastUpdateMs = now
                        lastFraction = fraction
                    }
                }
                out.flush()
            }
        }
        _state.value = SmartState.Downloading(currentBytes, total)
    }

    private suspend fun extractAndValidateModel(gzFile: File, tmpModelFile: File) {
        withContext(computeDispatcher) {
            GZIPInputStream(gzFile.inputStream().buffered()).use { gz ->
                tmpModelFile.outputStream().buffered().use { out ->
                    val buf = ByteArray(16 * 1024)
                    var n: Int
                    var written = 0L
                    while (gz.read(buf).also { n = it } != -1) {
                        currentCoroutineContext().ensureActive()
                        written += n
                        if (written > maxModelBytes) {
                            throw IOException("Smart search model is larger than $maxModelBytes bytes unpacked")
                        }
                        out.write(buf, 0, n)
                    }
                    out.flush()
                }
            }
            StaticModelFile.read(tmpModelFile)
        }
    }

    private suspend fun runIndexUpdate(showIndexingState: Boolean, preloadedModel: StaticModel? = null) {
        jobMutex.withLock {
            if (!modelFile.exists() || !datasetStore.isAvailable) return@withLock
            try {
                val existingIndex = rankerMutex.withLock { cachedIndex }
                val index = existingIndex ?: run {
                    val model = preloadedModel ?: withContext(ioDispatcher) { StaticModelFile.read(modelFile) }
                    val embedder = StaticEmbedder(model)
                    EntryVectorIndex(vectorsFile, embedder, computeDispatcher).also { idx ->
                        rankerMutex.withLock {
                            cachedIndex = idx
                            cachedRanker = SemanticRanker(embedder, idx)
                        }
                    }
                }
                updateIndexWithProgress(index, showIndexingState)
                val needRanker = rankerMutex.withLock { cachedRanker == null }
                if (needRanker) {
                    val model = preloadedModel ?: withContext(ioDispatcher) { StaticModelFile.read(modelFile) }
                    rankerMutex.withLock {
                        if (cachedRanker == null) {
                            cachedRanker = SemanticRanker(StaticEmbedder(model), index)
                        }
                    }
                }
                _state.value = SmartState.Ready(folderSize())
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                handleIndexFailure(e, showIndexingState)
            } catch (e: IllegalStateException) {
                handleIndexFailure(e, showIndexingState)
            }
        }
    }

    private fun handleIndexFailure(e: Exception, showIndexingState: Boolean) {
        logW("Smart search index update failed: ${e.message}", e)
        if (showIndexingState) {
            _state.value = SmartState.Failed(e.message ?: "Indexing failed", folderSize())
        }
    }

    private suspend fun updateIndexWithProgress(index: EntryVectorIndex, showIndexingState: Boolean) {
        if (showIndexingState) {
            val total = runCatching { datasetStore.entryCount() }.getOrDefault(0)
            _state.value = SmartState.Indexing(0, total)
        }
        var lastUpdateMs = 0L
        var lastFraction = 0f
        index.update(datasetStore) { done, total ->
            if (showIndexingState) {
                val now = System.currentTimeMillis()
                val fraction = if (total > 0) done.toFloat() / total else 1f
                if (done == total || now - lastUpdateMs >= 100L || (fraction - lastFraction) >= 0.01f) {
                    _state.value = SmartState.Indexing(done, total)
                    lastUpdateMs = now
                    lastFraction = fraction
                }
            }
        }
    }

    private data class ResolvedUrl(val url: String, val allowLoopbackHttp: Boolean)

    private fun resolveUrl(): ResolvedUrl {
        if (isDebug) {
            val override = debugUrlProvider()?.trim()?.takeIf { it.isNotEmpty() }
            if (override != null) {
                return ResolvedUrl(override, allowLoopbackHttp = true)
            }
        }
        return ResolvedUrl(modelUrl, allowLoopbackHttp = false)
    }

    private fun folderSize(): Long =
        dir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L

    companion object {
        const val URL =
            "https://github.com/omeg4-dev/fmhy-android/releases/download/smart-search-v1/smart-search-v1.bin.gz"
        const val SHA256 = "1af07bbd09c1509cbcd540f3f13234e90bf85f3495d2d78456b7f6fa68faef03"
        const val SIZE_BYTES = 6_917_109L

        internal const val MODEL_FILE_NAME = "smart-search-v1.bin"
        internal const val VECTORS_FILE_NAME = "vectors.bin"
        internal const val PART_FILE_NAME = "smart-search-v1.bin.gz.part"
        internal const val DEBUG_URL_PROPERTY = "debug.fmhy.smart_url"

        private const val TAG = "SmartSearchManager"
        private const val PROGRESS_INTERVAL_MS = 250L
        private const val PROGRESS_MIN_STEP = 0.01f
        private const val MAX_DOWNLOAD_BYTES = 32L * 1024L * 1024L

        /** Cap on the unpacked model (the real one is ~7.9 MB); bounds disk use whatever the .gz holds. */
        private const val MAX_MODEL_BYTES = 64L * 1024L * 1024L

        private fun logW(msg: String, tr: Throwable? = null) {
            runCatching {
                if (tr != null) Log.w(TAG, msg, tr) else Log.w(TAG, msg)
            }
        }

        private fun logE(msg: String, tr: Throwable? = null) {
            runCatching {
                if (tr != null) Log.e(TAG, msg, tr) else Log.e(TAG, msg)
            }
        }

        internal fun isAllowedUrl(url: HttpUrl, allowLoopbackHttp: Boolean): Boolean {
            if (url.isHttps) return true
            return allowLoopbackHttp && url.scheme == "http" && url.host == "127.0.0.1"
        }

        private fun readDebugUrlOverride(): String? = runCatching {
            val process = Runtime.getRuntime().exec(arrayOf("getprop", DEBUG_URL_PROPERTY))
            try {
                process.inputStream.bufferedReader().use { it.readLine() }
            } finally {
                process.destroy()
            }
        }.getOrNull()

        private fun verifySha256(file: File, expectedHex: String): Boolean {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buf = ByteArray(16 * 1024)
                var n: Int
                while (input.read(buf).also { n = it } != -1) {
                    digest.update(buf, 0, n)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(Locale.US, it) }
            return actual.equals(expectedHex, ignoreCase = true)
        }

        private fun moveAtomically(src: File, dst: File) {
            try {
                Files.move(
                    src.toPath(),
                    dst.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }
}
