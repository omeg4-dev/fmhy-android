package io.github.omeg4dev.fmhy.search.smart

import androidx.sqlite.execSQL
import io.github.omeg4dev.fmhy.data.AppIcon
import io.github.omeg4dev.fmhy.data.Appearance
import io.github.omeg4dev.fmhy.data.BlockingPrefs
import io.github.omeg4dev.fmhy.data.BrowserPrefs
import io.github.omeg4dev.fmhy.data.ColorSource
import io.github.omeg4dev.fmhy.data.DataPrefs
import io.github.omeg4dev.fmhy.data.DataUsagePrefs
import io.github.omeg4dev.fmhy.data.DatasetStore
import io.github.omeg4dev.fmhy.data.HomePrefs
import io.github.omeg4dev.fmhy.data.NotificationPrefs
import io.github.omeg4dev.fmhy.data.PrivacyPrefs
import io.github.omeg4dev.fmhy.data.ProtectionPrefs
import io.github.omeg4dev.fmhy.data.SectionLayout
import io.github.omeg4dev.fmhy.data.SectionOrder
import io.github.omeg4dev.fmhy.data.SettingsRepository
import io.github.omeg4dev.fmhy.data.ThemeMode
import io.github.omeg4dev.fmhy.nav.BottomBarStyle
import io.github.omeg4dev.fmhy.work.NetworkKind
import io.github.omeg4dev.fmhy.work.NetworkMonitor
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SmartSearchManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeSettingsRepository : SettingsRepository {
        private val _lastVisit = MutableStateFlow(0L)
        override val lastVisitTs: Flow<Long> = _lastVisit.asStateFlow()
        override suspend fun setLastVisitTs(ts: Long) { _lastVisit.value = ts }

        private val _recents = MutableStateFlow<List<String>>(emptyList())
        override val recentSearches: Flow<List<String>> = _recents.asStateFlow()
        override suspend fun addRecentSearch(query: String) {}
        override suspend fun removeRecentSearch(query: String) {}
        override suspend fun clearRecentSearches() {}

        private val _appearance = MutableStateFlow(Appearance())
        override val appearance: Flow<Appearance> = _appearance.asStateFlow()
        override suspend fun setThemeMode(mode: ThemeMode) {}
        override suspend fun setColorSource(source: ColorSource) {}
        override suspend fun setPureBlack(enabled: Boolean) {}
        override suspend fun setAccentSeed(argb: Int) {}
        override suspend fun setSectionLayout(layout: SectionLayout) {}
        override suspend fun setTextScale(scale: Float) {}
        override suspend fun setSectionOrder(order: SectionOrder) {}
        override suspend fun setShowRandomPick(show: Boolean) {}
        override suspend fun setStarredOnly(starredOnly: Boolean) {}
        override suspend fun setShowIndexes(showIndexes: Boolean) {}
        override suspend fun setHapticFeedback(enabled: Boolean) {}
        override suspend fun setWebsiteStyle(enabled: Boolean) {}
        override suspend fun setAppIcon(icon: AppIcon) {}
        override suspend fun setBottomBarStyle(style: BottomBarStyle) {}

        private val _home = MutableStateFlow(HomePrefs())
        override val homePrefs: Flow<HomePrefs> = _home.asStateFlow()
        override suspend fun updateHome(f: (HomePrefs) -> HomePrefs) { _home.value = f(_home.value) }

        private val _browser = MutableStateFlow(BrowserPrefs())
        override val browserPrefs: Flow<BrowserPrefs> = _browser.asStateFlow()
        override suspend fun updateBrowser(f: (BrowserPrefs) -> BrowserPrefs) {}

        private val _blocking = MutableStateFlow(BlockingPrefs())
        override val blockingPrefs: Flow<BlockingPrefs> = _blocking.asStateFlow()
        override suspend fun updateBlocking(f: (BlockingPrefs) -> BlockingPrefs) {}

        private val _protection = MutableStateFlow(ProtectionPrefs())
        override val protectionPrefs: Flow<ProtectionPrefs> = _protection.asStateFlow()
        override suspend fun updateProtection(f: (ProtectionPrefs) -> ProtectionPrefs) {}

        private val _privacy = MutableStateFlow(PrivacyPrefs())
        override val privacyPrefs: Flow<PrivacyPrefs> = _privacy.asStateFlow()
        override suspend fun updatePrivacy(f: (PrivacyPrefs) -> PrivacyPrefs) {}

        private val _notifications = MutableStateFlow(NotificationPrefs())
        override val notificationPrefs: Flow<NotificationPrefs> = _notifications.asStateFlow()
        override suspend fun updateNotifications(f: (NotificationPrefs) -> NotificationPrefs) {}

        private val _data = MutableStateFlow(DataPrefs())
        override val dataPrefs: Flow<DataPrefs> = _data.asStateFlow()
        override suspend fun updateData(f: (DataPrefs) -> DataPrefs) {}

        private val _dataUsage = MutableStateFlow(DataUsagePrefs())
        override val dataUsagePrefs: Flow<DataUsagePrefs> = _dataUsage.asStateFlow()
        override suspend fun updateDataUsage(f: (DataUsagePrefs) -> DataUsagePrefs) { _dataUsage.value = f(_dataUsage.value) }

        private val _onboarding = MutableStateFlow(0)
        override val onboardingVersion: Flow<Int> = _onboarding.asStateFlow()
        override suspend fun setOnboardingVersion(v: Int) { _onboarding.value = v }
    }

    private fun buildValidGzModel(): Pair<ByteArray, String> {
        val modelId = "potion-base-8M@test".toByteArray(Charsets.UTF_8)
        val tokens = listOf("[UNK]", "anime", "free")
        val dim = 4
        val bodySize = 4 + 12 + 2 + modelId.size + tokens.sumOf { 2 + it.toByteArray().size } + tokens.size * 4 + tokens.size * dim
        val buf = ByteBuffer.allocate(bodySize).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("FMSS".toByteArray(Charsets.US_ASCII))
        buf.putInt(1)
        buf.putInt(tokens.size)
        buf.putInt(dim)
        buf.putShort(modelId.size.toShort())
        buf.put(modelId)
        for (t in tokens) {
            val b = t.toByteArray(Charsets.UTF_8)
            buf.putShort(b.size.toShort())
            buf.put(b)
        }
        repeat(tokens.size) { buf.putFloat(1f / 127f) }
        // [UNK], anime, free vectors
        buf.put(byteArrayOf(0, 0, 0, 127))
        buf.put(byteArrayOf(127, 0, 0, 0))
        buf.put(byteArrayOf(0, 127, 0, 0))

        val gzOut = ByteArrayOutputStream()
        GZIPOutputStream(gzOut).use { it.write(buf.array()) }
        val gzBytes = gzOut.toByteArray()
        val sha = MessageDigest.getInstance("SHA-256").digest(gzBytes).joinToString("") { "%02x".format(it) }
        return gzBytes to sha
    }

    private fun createDatasetStore(name: String): DatasetStore {
        val dbFile = tempFolder.newFile(name)
        dbFile.delete()
        val sql = checkNotNull(
            DatasetStore::class.java.classLoader?.getResourceAsStream("dataset.sql")
                ?: Thread.currentThread().contextClassLoader?.getResourceAsStream("dataset.sql")
        ).bufferedReader().use { it.readText() }
        DatasetStore.initDatabase(dbFile, sql)
        return DatasetStore(dbFile).also { store ->
            kotlinx.coroutines.runBlocking {
                store.withConnection { conn ->
                    conn.execSQL("INSERT INTO meta (key, value) VALUES ('schema', '5');")
                    conn.execSQL("INSERT INTO meta (key, value) VALUES ('version', '1');")
                    conn.execSQL("INSERT INTO sections (id, title, description, file, ord) VALUES ('video', 'Video', '', 'video.md', 1);")
                    conn.execSQL(
                        "INSERT INTO entries (num, id, section_id, heading_id, ord, name, url, original_url, description, tags, heading_path, tier, is_inline_more, is_base64, mirrors, extra_links, first_seen, last_changed, starred_at) " +
                            "VALUES (1, 'e1', 'video', NULL, 1, 'Anime Site', 'https://anime.example', NULL, 'Free streaming', '', 'Video > Anime', 0, 0, 0, '[]', '[]', 1000, 1000, NULL);"
                    )
                }
            }
        }
    }

    private fun fakeClient(handler: (okhttp3.Request) -> Response): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain -> handler(chain.request()) })
            .build()

    @Test
    fun downloadProgressReachesTotalAndBecomesReady() = runTest {
        val (gzBytes, sha) = buildValidGzModel()
        val dir = File(tempFolder.root, "smart_ok")
        val store = createDatasetStore("ok.db")
        val settings = FakeSettingsRepository()
        val net = NetworkMonitor(initialKind = NetworkKind.WIFI)
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher)

        val client = fakeClient { req ->
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(gzBytes.toResponseBody("application/gzip".toMediaType()))
                .build()
        }

        val manager = SmartSearchManager(
            dir = dir,
            datasetStore = store,
            okHttpClient = client,
            settingsRepository = settings,
            networkMonitor = net,
            appScope = scope,
            enabled = true,
            isDebug = false,
            expectedSha256 = sha,
            expectedSizeBytes = gzBytes.size.toLong(),
            ioDispatcher = dispatcher,
            computeDispatcher = dispatcher,
        )

        val observed = mutableListOf<SmartState>()
        val collectJob = launch(dispatcher) { manager.state.collect { observed.add(it) } }

        manager.download(useMobileData = false)?.join()
        collectJob.cancel()

        val downloadStates = observed.filterIsInstance<SmartState.Downloading>()
        assertTrue("Expected Downloading states", downloadStates.isNotEmpty())
        assertEquals(gzBytes.size.toLong(), downloadStates.last().bytes)
        assertEquals(gzBytes.size.toLong(), downloadStates.last().total)

        val finalState = manager.state.value
        assertTrue("Expected Ready, got $finalState", finalState is SmartState.Ready)
        assertTrue(File(dir, SmartSearchManager.MODEL_FILE_NAME).exists())
        assertTrue(File(dir, SmartSearchManager.VECTORS_FILE_NAME).exists())
        assertFalse(File(dir, SmartSearchManager.PART_FILE_NAME).exists())
        assertNotNull(manager.ranker())
        store.close()
    }

    @Test
    fun oversizedUnpackedModelFailsAndLeavesNoFiles() = runTest {
        // 2 MiB of zeros gzips to a few KB; with a 1 MiB cap the unpack must stop.
        val gzBytes = ByteArrayOutputStream().also { bos ->
            GZIPOutputStream(bos).use { it.write(ByteArray(2 * 1024 * 1024)) }
        }.toByteArray()
        val sha = MessageDigest.getInstance("SHA-256").digest(gzBytes).joinToString("") { "%02x".format(it) }
        val dir = File(tempFolder.root, "smart_bomb")
        val store = createDatasetStore("bomb.db")
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val client = fakeClient { req ->
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(gzBytes.toResponseBody("application/gzip".toMediaType()))
                .build()
        }
        val manager = SmartSearchManager(
            dir = dir,
            datasetStore = store,
            okHttpClient = client,
            settingsRepository = FakeSettingsRepository(),
            networkMonitor = NetworkMonitor(initialKind = NetworkKind.WIFI),
            appScope = CoroutineScope(dispatcher),
            enabled = true,
            isDebug = false,
            expectedSha256 = sha,
            expectedSizeBytes = gzBytes.size.toLong(),
            maxModelBytes = 1024L * 1024L,
            ioDispatcher = dispatcher,
            computeDispatcher = dispatcher,
        )

        manager.download(useMobileData = false)?.join()

        val state = manager.state.value
        assertTrue("Expected Failed, got $state", state is SmartState.Failed)
        assertTrue((state as SmartState.Failed).message.contains("larger than"))
        val remaining = dir.listFiles()?.toList().orEmpty()
        assertTrue("Expected no files left, found $remaining", remaining.isEmpty())
        store.close()
    }

    @Test
    fun wrongShaTransitionsToFailedAndLeavesNoFiles() = runTest {
        val (gzBytes, _) = buildValidGzModel()
        val dir = File(tempFolder.root, "smart_bad_sha")
        val store = createDatasetStore("bad_sha.db")
        val settings = FakeSettingsRepository()
        val net = NetworkMonitor(initialKind = NetworkKind.WIFI)
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher)

        val client = fakeClient { req ->
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(gzBytes.toResponseBody("application/gzip".toMediaType()))
                .build()
        }

        val manager = SmartSearchManager(
            dir = dir,
            datasetStore = store,
            okHttpClient = client,
            settingsRepository = settings,
            networkMonitor = net,
            appScope = scope,
            enabled = true,
            isDebug = false,
            expectedSha256 = "0".repeat(64),
            expectedSizeBytes = gzBytes.size.toLong(),
            ioDispatcher = dispatcher,
            computeDispatcher = dispatcher,
        )

        manager.download(useMobileData = false)?.join()

        val state = manager.state.value
        assertTrue("Expected Failed, got $state", state is SmartState.Failed)
        assertEquals(0L, (state as SmartState.Failed).sizeBytes)
        val remaining = dir.listFiles()?.toList().orEmpty()
        assertTrue("Expected no files left, found $remaining", remaining.isEmpty())
        assertNull(manager.ranker())
        store.close()
    }

    @Test
    fun resumeSendsRangeHeaderAndHandles416() = runTest {
        val (gzBytes, sha) = buildValidGzModel()
        val dir = File(tempFolder.root, "smart_resume").apply { mkdirs() }
        val partFile = File(dir, SmartSearchManager.PART_FILE_NAME)
        val split = gzBytes.size / 2
        partFile.writeBytes(gzBytes.copyOfRange(0, split))

        val store = createDatasetStore("resume.db")
        val settings = FakeSettingsRepository()
        val net = NetworkMonitor(initialKind = NetworkKind.WIFI)
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher)

        var seenRangeHeader: String? = null
        val client = fakeClient { req ->
            val range = req.header("Range")
            seenRangeHeader = range
            if (range == "bytes=$split-") {
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(206)
                    .message("Partial Content")
                    .body(gzBytes.copyOfRange(split, gzBytes.size).toResponseBody("application/gzip".toMediaType()))
                    .build()
            } else {
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(416)
                    .message("Range Not Satisfiable")
                    .body(ByteArray(0).toResponseBody())
                    .build()
            }
        }

        val manager = SmartSearchManager(
            dir = dir,
            datasetStore = store,
            okHttpClient = client,
            settingsRepository = settings,
            networkMonitor = net,
            appScope = scope,
            enabled = true,
            isDebug = false,
            expectedSha256 = sha,
            expectedSizeBytes = gzBytes.size.toLong(),
            ioDispatcher = dispatcher,
            computeDispatcher = dispatcher,
        )

        manager.download(useMobileData = false)?.join()
        assertEquals("bytes=$split-", seenRangeHeader)
        assertTrue("Expected Ready after resume, got ${manager.state.value}", manager.state.value is SmartState.Ready)
        store.close()
    }

    @Test
    fun removeDeletesFolderAndClearsSearchSmart() = runTest {
        val (gzBytes, sha) = buildValidGzModel()
        val dir = File(tempFolder.root, "smart_remove")
        val store = createDatasetStore("remove.db")
        val settings = FakeSettingsRepository()
        settings.updateHome { it.copy(searchSmart = true) }
        val net = NetworkMonitor(initialKind = NetworkKind.WIFI)
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher)

        val client = fakeClient { req ->
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(gzBytes.toResponseBody("application/gzip".toMediaType()))
                .build()
        }

        val manager = SmartSearchManager(
            dir = dir,
            datasetStore = store,
            okHttpClient = client,
            settingsRepository = settings,
            networkMonitor = net,
            appScope = scope,
            enabled = true,
            isDebug = false,
            expectedSha256 = sha,
            expectedSizeBytes = gzBytes.size.toLong(),
            ioDispatcher = dispatcher,
            computeDispatcher = dispatcher,
        )

        manager.download(useMobileData = false)?.join()
        assertTrue(manager.state.value is SmartState.Ready)
        assertTrue(dir.exists())

        manager.remove()

        assertFalse(dir.exists())
        assertEquals(SmartState.NotInstalled, manager.state.value)
        assertFalse(settings.homePrefs.first().searchSmart)
        assertNull(manager.ranker())
        store.close()
    }

    @Test
    fun wifiOnlyBlocksMobileWithoutOverrideAndDisabledNeverDownloads() = runTest {
        val (gzBytes, sha) = buildValidGzModel()
        val dir = File(tempFolder.root, "smart_net")
        val store = createDatasetStore("net.db")
        val settings = FakeSettingsRepository()
        settings.updateDataUsage { it.copy(appDataWifiOnly = true) }
        val net = NetworkMonitor(initialKind = NetworkKind.MOBILE)
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher)

        var requests = 0
        val client = fakeClient { req ->
            requests++
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(gzBytes.toResponseBody("application/gzip".toMediaType()))
                .build()
        }

        val disabledManager = SmartSearchManager(
            dir = dir,
            datasetStore = store,
            okHttpClient = client,
            settingsRepository = settings,
            networkMonitor = net,
            appScope = scope,
            enabled = false,
            expectedSha256 = sha,
            expectedSizeBytes = gzBytes.size.toLong(),
            ioDispatcher = dispatcher,
            computeDispatcher = dispatcher,
        )
        assertNull(disabledManager.download(useMobileData = true))
        assertEquals(0, requests)

        val manager = SmartSearchManager(
            dir = dir,
            datasetStore = store,
            okHttpClient = client,
            settingsRepository = settings,
            networkMonitor = net,
            appScope = scope,
            enabled = true,
            expectedSha256 = sha,
            expectedSizeBytes = gzBytes.size.toLong(),
            ioDispatcher = dispatcher,
            computeDispatcher = dispatcher,
        )
        manager.download(useMobileData = false)?.join()
        assertEquals(0, requests)
        assertEquals(SmartState.NotInstalled, manager.state.value)

        manager.download(useMobileData = true)?.join()
        assertEquals(1, requests)
        assertTrue(manager.state.value is SmartState.Ready)

        // Fresh manager with existing model + vectors on disk loads lazily when ranker() is called
        val lazyManager = SmartSearchManager(
            dir = dir,
            datasetStore = store,
            okHttpClient = client,
            settingsRepository = settings,
            networkMonitor = net,
            appScope = scope,
            enabled = true,
            expectedSha256 = sha,
            expectedSizeBytes = gzBytes.size.toLong(),
            ioDispatcher = dispatcher,
            computeDispatcher = dispatcher,
        )
        lazyManager.start()
        assertTrue(lazyManager.state.value is SmartState.Ready)
        assertNotNull(lazyManager.ranker())
        store.close()
    }
}
