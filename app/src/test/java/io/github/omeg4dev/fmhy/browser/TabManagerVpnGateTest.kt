package io.github.omeg4dev.fmhy.browser

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Message
import android.webkit.WebResourceRequest
import io.github.omeg4dev.fmhy.browser.adblock.AdblockService
import io.github.omeg4dev.fmhy.browser.adblock.ScriptletLibrary
import io.github.omeg4dev.fmhy.data.Appearance
import io.github.omeg4dev.fmhy.data.BlockingPrefs
import io.github.omeg4dev.fmhy.data.BrowserPrefs
import io.github.omeg4dev.fmhy.data.DataPrefs
import io.github.omeg4dev.fmhy.data.DataUsagePrefs
import io.github.omeg4dev.fmhy.data.HomePrefs
import io.github.omeg4dev.fmhy.data.NotificationPrefs
import io.github.omeg4dev.fmhy.data.PrivacyPrefs
import io.github.omeg4dev.fmhy.data.ProtectionPrefs
import io.github.omeg4dev.fmhy.data.SettingsRepository
import io.github.omeg4dev.fmhy.data.user.UserStore
import io.github.omeg4dev.fmhy.work.VpnMonitor
import io.github.omeg4dev.fmhy.work.VpnState
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TabManagerVpnGateTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private class TestSettingsRepository : SettingsRepository {
        override val lastVisitTs: Flow<Long> get() = error("Not needed")
        override suspend fun setLastVisitTs(ts: Long) {}
        override val recentSearches: Flow<List<String>> get() = error("Not needed")
        override suspend fun addRecentSearch(query: String) {}
        override suspend fun removeRecentSearch(query: String) {}
        override suspend fun clearRecentSearches() {}

        override val appearance: Flow<Appearance> = MutableStateFlow(Appearance())
        override suspend fun setThemeMode(mode: io.github.omeg4dev.fmhy.data.ThemeMode) {}
        override suspend fun setColorSource(source: io.github.omeg4dev.fmhy.data.ColorSource) {}
        override suspend fun setPureBlack(enabled: Boolean) {}
        override suspend fun setAccentSeed(argb: Int) {}
        override suspend fun setSectionLayout(layout: io.github.omeg4dev.fmhy.data.SectionLayout) {}
        override suspend fun setTextScale(scale: Float) {}
        override suspend fun setSectionOrder(order: io.github.omeg4dev.fmhy.data.SectionOrder) {}
        override suspend fun setShowRandomPick(show: Boolean) {}
        override suspend fun setStarredOnly(starredOnly: Boolean) {}
        override suspend fun setShowIndexes(showIndexes: Boolean) {}
        override suspend fun setHapticFeedback(enabled: Boolean) {}
        override suspend fun setWebsiteStyle(enabled: Boolean) {}
        override suspend fun setAppIcon(icon: io.github.omeg4dev.fmhy.data.AppIcon) {}
        override suspend fun setBottomBarStyle(style: io.github.omeg4dev.fmhy.nav.BottomBarStyle) {}

        override val homePrefs: Flow<HomePrefs> = MutableStateFlow(HomePrefs())
        override suspend fun updateHome(f: (HomePrefs) -> HomePrefs) {}

        override val browserPrefs: Flow<BrowserPrefs> = MutableStateFlow(BrowserPrefs())
        override suspend fun updateBrowser(f: (BrowserPrefs) -> BrowserPrefs) {}

        override val blockingPrefs: Flow<BlockingPrefs> = MutableStateFlow(BlockingPrefs())
        override suspend fun updateBlocking(f: (BlockingPrefs) -> BlockingPrefs) {}

        override val protectionPrefs: Flow<ProtectionPrefs> = MutableStateFlow(ProtectionPrefs())
        override suspend fun updateProtection(f: (ProtectionPrefs) -> ProtectionPrefs) {}

        override val privacyPrefs: Flow<PrivacyPrefs> = MutableStateFlow(PrivacyPrefs())
        override suspend fun updatePrivacy(f: (PrivacyPrefs) -> PrivacyPrefs) {}

        override val notificationPrefs: Flow<NotificationPrefs> = MutableStateFlow(NotificationPrefs())
        override suspend fun updateNotifications(f: (NotificationPrefs) -> NotificationPrefs) {}

        override val dataPrefs: Flow<DataPrefs> = MutableStateFlow(DataPrefs())
        override suspend fun updateData(f: (DataPrefs) -> DataPrefs) {}

        override val onboardingVersion: Flow<Int> = MutableStateFlow(0)
        override suspend fun setOnboardingVersion(v: Int) {}
    }

    private fun createTabManager(vpnMonitor: VpnMonitor): TabManager {
        val context = ContextWrapper(null)

        val dbFile = File(tmp.root, "test_user.db")
        val userStore = UserStore(dbFile)
        val settingsRepo = TestSettingsRepository()
        val scriptletLib = ScriptletLibrary { null }
        val updater = object : io.github.omeg4dev.fmhy.browser.adblock.AdblockUpdater {
            override suspend fun update(
                enabled: Set<String>,
                customRules: String,
                force: Boolean,
                onProgress: (io.github.omeg4dev.fmhy.data.adblock.FilterListProgress) -> Unit,
            ): io.github.omeg4dev.fmhy.data.adblock.FilterEngine = error("")
            override suspend fun rebuild(
                enabled: Set<String>,
                customRules: String,
                onProgress: (io.github.omeg4dev.fmhy.data.adblock.FilterListProgress) -> Unit,
            ): io.github.omeg4dev.fmhy.data.adblock.FilterEngine = error("")
            override fun loadEngine(): io.github.omeg4dev.fmhy.data.adblock.FilterEngine? = null
            override fun states(): Map<String, io.github.omeg4dev.fmhy.data.adblock.ListState> = emptyMap()
        }
        val adblockService = AdblockService(
            settingsRepository = settingsRepo,
            updater = updater,
            scriptletLibrary = scriptletLib,
            coroutineScope = CoroutineScope(Dispatchers.Unconfined),
        )
        val hooks = object : BrowserHooks {
            override val siteBadge: @androidx.compose.runtime.Composable (
                TabState,
                () -> Unit,
                @androidx.compose.runtime.Composable (SiteStatusDot?) -> Unit,
            ) -> Unit = { _, _, badge -> badge(null) }
            override fun handleCreateWindow(
                context: Context,
                tab: TabState,
                isUserGesture: Boolean,
                resultMsg: Message?,
                openNewTab: (url: String) -> Unit,
            ): Boolean = false

            override fun onDownloadStart(
                context: Context,
                record: TabRecord,
                url: String,
                userAgent: String,
                contentDisposition: String,
                mimeType: String,
                contentLength: Long,
            ) {}

            override fun shouldOverrideNavigation(
                context: Context,
                tab: TabState,
                request: WebResourceRequest,
                onAskOpenExternal: (Intent, String) -> Unit,
            ): Boolean = false
        }

        return TabManager(
            appContext = context,
            settingsRepository = settingsRepo,
            userStore = userStore,
            adblockService = adblockService,
            scriptletLibrary = scriptletLib,
            browserHooks = hooks,
            appScope = CoroutineScope(Dispatchers.Unconfined),
            vpnMonitor = vpnMonitor,
        )
    }

    @Test
    fun testTabManagerVpnGateLifecycle() = runTest {
        val monitor = VpnMonitor(initial = VpnState.INACTIVE)
        val tabManager = createTabManager(monitor)

        // (1) blocksWithoutVpn("https://a.com", 1) is false while pref is off
        assertFalse(tabManager.blocksWithoutVpn("https://a.com", 1))

        // (2) after protection pref blockWithoutVpn = true is set, it is true with INACTIVE
        tabManager.currentProtectionPrefs = ProtectionPrefs(blockWithoutVpn = true, showVpnState = true)
        assertTrue(tabManager.blocksWithoutVpn("https://a.com", 1))

        // (3) allowWithoutVpnOnce(1) -> false
        tabManager.allowWithoutVpnOnce(1)
        assertFalse(tabManager.blocksWithoutVpn("https://a.com", 1))

        // (4) monitor.setStateForTesting(ACTIVE) then back to INACTIVE -> override cleared, true again
        monitor.setStateForTesting(VpnState.ACTIVE)
        assertFalse(tabManager.blocksWithoutVpn("https://a.com", 1))
        monitor.setStateForTesting(VpnState.INACTIVE)
        assertTrue(tabManager.blocksWithoutVpn("https://a.com", 1))

        // (5) closeTab(1) removes the override
        tabManager.allowWithoutVpnOnce(1)
        assertFalse(tabManager.blocksWithoutVpn("https://a.com", 1))
        tabManager.closeTab(1)
        assertTrue(tabManager.blocksWithoutVpn("https://a.com", 1))
    }
}
