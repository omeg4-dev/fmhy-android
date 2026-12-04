package io.github.omeg4dev.fmhy.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.omeg4dev.fmhy.data.adblock.FilterListCatalog
import io.github.omeg4dev.fmhy.data.model.ChangeKind
import io.github.omeg4dev.fmhy.nav.BottomBarStyle
import io.github.omeg4dev.fmhy.theme.CHRISTMAS_PALETTE
import io.github.omeg4dev.fmhy.ui.home.HomeBlock
import io.github.omeg4dev.fmhy.ui.home.HomeLayout
import io.github.omeg4dev.fmhy.ui.whatsnew.WhatsNewFilterPrefs
import io.github.omeg4dev.fmhy.ui.whatsnew.WhatsNewPeriod
import io.github.omeg4dev.fmhy.ui.whatsnew.WhatsNewScope
import io.github.omeg4dev.fmhy.ui.whatsnew.resolveInitialFilters
import io.github.omeg4dev.fmhy.update.ReleaseInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRepositoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private fun createRepository(testScope: TestScope): Pair<DefaultSettingsRepository, androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>> {
        val testFile = tmpFolder.newFile("test_settings_${System.nanoTime()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope.backgroundScope,
            produceFile = { testFile },
        )
        return DefaultSettingsRepository(dataStore) to dataStore
    }

    @Test
    fun testHomePrefsRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        val customBlocks = HomeLayout.default()
            .withEnabled(HomeBlock.PINNED, true)
            .withEnabled(HomeBlock.RANDOM_PICK, false)
            .move(0, 3)
        val expected = HomePrefs(blocks = customBlocks, newBadges = false)
        repo.updateHome { expected }
        assertEquals(expected, repo.homePrefs.first())
    }

    @Test
    fun testNewBadgesLegacyDaysMapping() = runTest {
        val (repo, rawStore) = createRepository(this)
        val key = intPreferencesKey("home_new_badge_days")

        // absent -> On
        assertTrue(repo.homePrefs.first().newBadges)

        // raw 0 -> Off
        rawStore.edit { it[key] = 0 }
        assertFalse(repo.homePrefs.first().newBadges)

        // raw 3 -> On
        rawStore.edit { it[key] = 3 }
        assertTrue(repo.homePrefs.first().newBadges)

        // raw 7 -> On
        rawStore.edit { it[key] = 7 }
        assertTrue(repo.homePrefs.first().newBadges)

        // raw 14 -> On
        rawStore.edit { it[key] = 14 }
        assertTrue(repo.homePrefs.first().newBadges)

        // writing Off stores 0
        repo.updateHome { it.copy(newBadges = false) }
        assertEquals(0, rawStore.data.first()[key])

        // writing On stores 7
        repo.updateHome { it.copy(newBadges = true) }
        assertEquals(7, rawStore.data.first()[key])
    }

    @Test
    fun testHomePrefsLegacyMigration() = runTest {
        val legacyPersonalHome = booleanPreferencesKey("home_personal_home")
        val legacyShowRandomPick = booleanPreferencesKey("show_random_pick")
        val (repo, rawStore) = createRepository(this)

        rawStore.edit {
            it[legacyPersonalHome] = true
            it[legacyShowRandomPick] = false
        }

        val initial = repo.homePrefs.first()
        assertTrue(initial.blocks.isEnabled(HomeBlock.PINNED))
        assertFalse(initial.blocks.isEnabled(HomeBlock.RANDOM_PICK))
        assertEquals(true, initial.personalHome)

        // After updateHome { it }, the new KEY_HOME_BLOCKS is written
        repo.updateHome { it }

        // Even if legacy keys change afterwards, the new key wins
        rawStore.edit {
            it[legacyPersonalHome] = false
            it[legacyShowRandomPick] = true
        }

        val afterUpdate = repo.homePrefs.first()
        assertTrue(afterUpdate.blocks.isEnabled(HomeBlock.PINNED))
        assertFalse(afterUpdate.blocks.isEnabled(HomeBlock.RANDOM_PICK))
        assertEquals(true, afterUpdate.personalHome)
    }

    @Test
    fun testBrowserPrefsRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        val expected = BrowserPrefs(
            openLinksWith = OpenLinksWith.CUSTOM_TAB,
            siteBar = false,
            deadSiteRescue = false,
            maxTabs = 20,
            restoreTabs = true,
            searchEngine = SearchEngine.STARTPAGE,
            javascript = false,
            forceDark = false,
            desktopByDefault = true,
            textZoomFollowsApp = false,
            fullscreenOrientation = FullscreenOrientation.LANDSCAPE,
            pictureInPicture = false,
            autoPip = false,
            keepScreenOn = false,
            doubleTapSeek = false,
            defaultSpeed = 1.5f,
            autoplay = AutoplayMode.BLOCK,
        )
        repo.updateBrowser { expected }
        assertEquals(expected, repo.browserPrefs.first())
    }

    @Test
    fun fullscreenOrientationMigratesFromLegacyBoolean() = runTest {
        val legacy = booleanPreferencesKey("browser_video_auto_rotate")
        val (repoOn, storeOn) = createRepository(this)
        storeOn.edit { it[legacy] = true }
        assertEquals(FullscreenOrientation.AUTO, repoOn.browserPrefs.first().fullscreenOrientation)

        val (repoOff, storeOff) = createRepository(this)
        storeOff.edit { it[legacy] = false }
        assertEquals(FullscreenOrientation.FOLLOW_PHONE, repoOff.browserPrefs.first().fullscreenOrientation)

        val (repoNone, _) = createRepository(this)
        assertEquals(FullscreenOrientation.AUTO, repoNone.browserPrefs.first().fullscreenOrientation)
    }

    @Test
    fun newFullscreenOrientationKeyWinsOverLegacyBoolean() {
        assertEquals(
            FullscreenOrientation.LANDSCAPE,
            resolveFullscreenOrientation("LANDSCAPE", legacyRotate = false),
        )
        assertEquals(
            FullscreenOrientation.AUTO,
            resolveFullscreenOrientation("garbage", legacyRotate = true),
        )
    }

    @Test
    fun testBlockingPrefsRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        val expected = BlockingPrefs(
            adblock = false,
            enabledLists = setOf("easylist", "peter-lowe"),
            customRules = "||example.com^\n@@||allowed.com^",
            allowlist = setOf("trusted.com", "myportal.org"),
            showBlockedCount = false,
            elementHiding = false,
            scriptlets = false,
            autoUpdateLists = false,
        )
        repo.updateBlocking { expected }
        assertEquals(expected, repo.blockingPrefs.first())
    }

    @Test
    fun testProtectionPrefsRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        assertTrue(repo.protectionPrefs.first().criticalNoteWarning)

        val expected = ProtectionPrefs(
            unsafeWarning = false,
            criticalNoteWarning = false,
            potentiallyUnsafeWarning = false,
            popupBlocker = false,
            redirectGuard = false,
            blockAppLinks = false,
            askBeforeDownload = false,
            warnRiskyDownloads = false,
            safeBrowsing = false,
            proxyMode = ProxyMode.CUSTOM,
            proxyType = ProxyType.HTTP,
            proxyHost = "127.0.0.1",
            proxyPort = 8080,
            proxyAllowJavaScript = true,
        )
        repo.updateProtection { expected }
        assertEquals(expected, repo.protectionPrefs.first())
    }

    @Test
    fun testProtectionProxyUnknownEnumFallbacks() = runTest {
        val (repo, rawStore) = createRepository(this)
        assertEquals(ProxyMode.OFF, repo.protectionPrefs.first().proxyMode)
        assertEquals(ProxyType.SOCKS5, repo.protectionPrefs.first().proxyType)

        // Present but unreadable mode must treat as CUSTOM with invalid values (fail closed)
        rawStore.edit {
            it[stringPreferencesKey("protection_proxy_mode")] = "FUTURE_MODE"
            it[stringPreferencesKey("protection_proxy_type")] = "FUTURE_TYPE"
            it[stringPreferencesKey("protection_proxy_host")] = "proxy.example"
            it[intPreferencesKey("protection_proxy_port")] = 8080
        }
        val prefs = repo.protectionPrefs.first()
        assertEquals(ProxyMode.CUSTOM, prefs.proxyMode)
        assertEquals(ProxyType.SOCKS5, prefs.proxyType)
        assertEquals("", prefs.proxyHost)
        assertEquals(0, prefs.proxyPort)
        val resolved = io.github.omeg4dev.fmhy.net.ProxyEndpoint.resolve(prefs)
        assertTrue(resolved != null && resolved.invalid)
    }

    @Test
    fun testPrivacyPrefsRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        val expected = PrivacyPrefs(
            blockThirdPartyCookies = false,
            hideCookieBanners = true,
            clearDataOnExit = true,
            privateTabsByDefault = true,
            sendGpc = false,
        )
        repo.updatePrivacy { expected }
        assertEquals(expected, repo.privacyPrefs.first())
    }

    @Test
    fun testNotificationPrefsRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        val expected = NotificationPrefs(
            useTracker = false,
            enabled = true,
            notifyFollowed = false,
            watchSaved = false,
            notifyNewPosts = false,
            interval = UpdateInterval.WEEKLY,
        )
        repo.updateNotifications { expected }
        assertEquals(expected, repo.notificationPrefs.first())
    }

    @Test
    fun testDataUsagePrefsRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        val expected = DataUsagePrefs(
            downloadWifiOnly = true,
            browseWifiOnly = true,
            appDataWifiOnly = true,
        )
        repo.updateDataUsage { expected }
        assertEquals(expected, repo.dataUsagePrefs.first())
    }

    @Test
    fun dataUsageMigratesFromLegacyNotificationWifiOnly() = runTest {
        val legacy = androidx.datastore.preferences.core.booleanPreferencesKey("notifications_wifi_only")
        val (repoOn, storeOn) = createRepository(this)
        storeOn.edit { it[legacy] = true }
        assertTrue(repoOn.dataUsagePrefs.first().appDataWifiOnly)

        val (repoOverride, storeOverride) = createRepository(this)
        storeOverride.edit {
            it[legacy] = true
            it[androidx.datastore.preferences.core.booleanPreferencesKey("data_usage_app_data_wifi_only")] = false
        }
        assertFalse(repoOverride.dataUsagePrefs.first().appDataWifiOnly)
    }

    @Test
    fun testDataPrefsRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        val expected = DataPrefs(
            syncOnLaunch = false,
            keepHistory = false,
        )
        repo.updateData { expected }
        assertEquals(expected, repo.dataPrefs.first())
    }

    @Test
    fun testOnboardingVersionRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        assertEquals(0, repo.onboardingVersion.first())
        repo.setOnboardingVersion(42)
        assertEquals(42, repo.onboardingVersion.first())
    }

    @Test
    fun testAppIconRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        assertEquals(AppIcon.DEFAULT, repo.appearance.first().appIcon)
        repo.setAppIcon(AppIcon.UWU)
        assertEquals(AppIcon.UWU, repo.appearance.first().appIcon)
    }

    @Test
    fun hiddenAppIconFallsBackToDefault() = runTest {
        val (repo, _) = createRepository(this)
        repo.setAppIcon(AppIcon.BLACK)
        assertEquals(AppIcon.DEFAULT, repo.appearance.first().appIcon)
        repo.setAppIcon(AppIcon.BLUE_LIGHT)
        assertEquals(AppIcon.BLUE_LIGHT, repo.appearance.first().appIcon)
    }

    @Test
    fun testBottomBarStyleRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        assertEquals(BottomBarStyle.CLASSIC, repo.appearance.first().bottomBarStyle)
        repo.setBottomBarStyle(BottomBarStyle.FLOATING)
        assertEquals(BottomBarStyle.FLOATING, repo.appearance.first().bottomBarStyle)
    }

    @Test
    fun testMigration_whenOpenInExternalBrowserIsTrue_andOpenLinksWithAbsent_yieldsExternal() = runTest {
        val (repo, dataStore) = createRepository(this)
        dataStore.edit { prefs ->
            prefs[booleanPreferencesKey("open_in_external_browser")] = true
        }
        assertEquals(OpenLinksWith.EXTERNAL, repo.browserPrefs.first().openLinksWith)
    }

    @Test
    fun testMigration_whenOpenInExternalBrowserIsFalse_andOpenLinksWithAbsent_yieldsInApp() = runTest {
        val (repo, dataStore) = createRepository(this)
        dataStore.edit { prefs ->
            prefs[booleanPreferencesKey("open_in_external_browser")] = false
        }
        assertEquals(OpenLinksWith.IN_APP, repo.browserPrefs.first().openLinksWith)
    }

    @Test
    fun testMigration_whenBothAbsent_yieldsInApp() = runTest {
        val (repo, _) = createRepository(this)
        assertEquals(OpenLinksWith.IN_APP, repo.browserPrefs.first().openLinksWith)
    }

    @Test
    fun testMigration_leavesOldKeyInStorage() = runTest {
        val (repo, dataStore) = createRepository(this)
        val oldKey = booleanPreferencesKey("open_in_external_browser")
        dataStore.edit { prefs ->
            prefs[oldKey] = true
        }
        repo.updateBrowser { it.copy(siteBar = false) }
        val prefs = dataStore.data.first()
        assertTrue(prefs.contains(oldKey))
        assertEquals(true, prefs[oldKey])
    }

    @Test
    fun testCookieCoupling_updatePrivacyToTrue_addsCookieList() = runTest {
        val (repo, _) = createRepository(this)
        assertFalse(repo.blockingPrefs.first().enabledLists.contains(FilterListCatalog.COOKIE_LIST_ID))
        assertFalse(repo.privacyPrefs.first().hideCookieBanners)

        repo.updatePrivacy { it.copy(hideCookieBanners = true) }
        assertTrue(repo.privacyPrefs.first().hideCookieBanners)
        assertTrue(repo.blockingPrefs.first().enabledLists.contains(FilterListCatalog.COOKIE_LIST_ID))
    }

    @Test
    fun testCookieCoupling_updatePrivacyToFalse_removesCookieList() = runTest {
        val (repo, _) = createRepository(this)
        repo.updatePrivacy { it.copy(hideCookieBanners = true) }
        assertTrue(repo.blockingPrefs.first().enabledLists.contains(FilterListCatalog.COOKIE_LIST_ID))

        repo.updatePrivacy { it.copy(hideCookieBanners = false) }
        assertFalse(repo.privacyPrefs.first().hideCookieBanners)
        assertFalse(repo.blockingPrefs.first().enabledLists.contains(FilterListCatalog.COOKIE_LIST_ID))
    }

    @Test
    fun testCookieCoupling_updateBlockingAddCookieList_setsHideCookieBannersTrue() = runTest {
        val (repo, _) = createRepository(this)
        assertFalse(repo.privacyPrefs.first().hideCookieBanners)

        repo.updateBlocking { it.copy(enabledLists = it.enabledLists + FilterListCatalog.COOKIE_LIST_ID) }
        assertTrue(repo.privacyPrefs.first().hideCookieBanners)
        assertTrue(repo.blockingPrefs.first().enabledLists.contains(FilterListCatalog.COOKIE_LIST_ID))
    }

    @Test
    fun testCookieCoupling_updateBlockingRemoveCookieList_setsHideCookieBannersFalse() = runTest {
        val (repo, _) = createRepository(this)
        repo.updateBlocking { it.copy(enabledLists = it.enabledLists + FilterListCatalog.COOKIE_LIST_ID) }
        assertTrue(repo.privacyPrefs.first().hideCookieBanners)

        repo.updateBlocking { it.copy(enabledLists = it.enabledLists - FilterListCatalog.COOKIE_LIST_ID) }
        assertFalse(repo.privacyPrefs.first().hideCookieBanners)
        assertFalse(repo.blockingPrefs.first().enabledLists.contains(FilterListCatalog.COOKIE_LIST_ID))
    }

    @Test
    fun testUnknownEnumStringFallsBackToDefault() = runTest {
        val (repo, dataStore) = createRepository(this)
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("browser_open_links_with")] = "INVALID_CHOICE"
            prefs[stringPreferencesKey("browser_search_engine")] = "INVALID_ENGINE"
            prefs[stringPreferencesKey("notifications_interval")] = "INVALID_INTERVAL"
            prefs[stringPreferencesKey("app_icon")] = "INVALID_ICON"
        }
        val browser = repo.browserPrefs.first()
        assertEquals(OpenLinksWith.IN_APP, browser.openLinksWith)
        assertEquals(SearchEngine.DUCKDUCKGO, browser.searchEngine)

        val notif = repo.notificationPrefs.first()
        assertEquals(UpdateInterval.DAILY, notif.interval)

        val app = repo.appearance.first()
        assertEquals(AppIcon.DEFAULT, app.appIcon)
    }

    @Test
    fun testFollowNotifyPromptShownRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        assertFalse(repo.followNotifyPromptShown.first())
        repo.setFollowNotifyPromptShown(true)
        assertTrue(repo.followNotifyPromptShown.first())
    }

    @Test
    fun testHomePrefsGestureDefaultsAndPersist() = runTest {
        val (repo, _) = createRepository(this)
        val defaultPrefs = repo.homePrefs.first()
        assertFalse(defaultPrefs.swipeToBookmark)
        assertFalse(defaultPrefs.swapTapHold)
        assertTrue(defaultPrefs.swipeBetweenScreens)

        repo.updateHome { it.copy(swipeToBookmark = true, swapTapHold = true, swipeBetweenScreens = false) }
        val updated = repo.homePrefs.first()
        assertTrue(updated.swipeToBookmark)
        assertTrue(updated.swapTapHold)
        assertFalse(updated.swipeBetweenScreens)
    }

    @Test
    fun testSearchTapTargetDefaultPersistAndInvalidFallback() = runTest {
        val (repo, rawStore) = createRepository(this)
        assertEquals(SearchTapTarget.SITE, repo.homePrefs.first().searchTapTarget)

        repo.updateHome { it.copy(searchTapTarget = SearchTapTarget.SECTION) }
        assertEquals(SearchTapTarget.SECTION, repo.homePrefs.first().searchTapTarget)

        rawStore.edit {
            it[stringPreferencesKey("home_search_tap_target")] = "bogus"
        }
        assertEquals(SearchTapTarget.SITE, repo.homePrefs.first().searchTapTarget)
    }

    @Test
    fun testWebsiteCategoryNamesDefaultOnAndPersist() = runTest {
        val (repo, _) = createRepository(this)
        assertTrue(repo.homePrefs.first().websiteCategoryNames)

        repo.updateHome { it.copy(websiteCategoryNames = false) }
        assertFalse(repo.homePrefs.first().websiteCategoryNames)
    }

    @Test
    fun testShowNsfwLinkDefaultOffAndPersist() = runTest {
        val (repo, _) = createRepository(this)
        assertFalse(repo.homePrefs.first().showNsfwLink)

        repo.updateHome { it.copy(showNsfwLink = true) }
        assertTrue(repo.homePrefs.first().showNsfwLink)

        repo.updateHome { it.copy(swipeToBookmark = true) }
        assertTrue(repo.homePrefs.first().showNsfwLink)

        repo.updateHome { it.copy(showNsfwLink = false) }
        assertFalse(repo.homePrefs.first().showNsfwLink)
    }

    @Test
    fun testGestureHintShownRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        assertFalse(repo.gestureHintShown.first())
        repo.setGestureHintShown(true)
        assertTrue(repo.gestureHintShown.first())
    }

    @Test
    fun testScreenSwipeHintShownRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        assertFalse(repo.screenSwipeHintShown.first())
        repo.setScreenSwipeHintShown(true)
        assertTrue(repo.screenSwipeHintShown.first())
    }

    @Test
    fun testWebsiteStyleDefaultsAndPersist() = runTest {
        val (repo, _) = createRepository(this)
        val initialAppearance = repo.appearance.first()
        assertFalse(initialAppearance.websiteStyle)

        repo.setWebsiteStyle(true)
        val updatedAppearance = repo.appearance.first()
        assertTrue(updatedAppearance.websiteStyle)
        assertEquals(initialAppearance.copy(websiteStyle = true), updatedAppearance)
    }

    @Test
    fun testUpdatePrefsRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        val defaultPrefs = repo.updatePrefs.first()
        assertEquals(UpdatePrefs(), defaultPrefs)
        assertEquals(true, defaultPrefs.notify)
        assertEquals(UpdateCheckInterval.H12, defaultPrefs.interval)
        assertNull(defaultPrefs.notifiedVersion)
        assertNull(defaultPrefs.knownRelease)

        val release = ReleaseInfo(
            version = "0.7.0",
            notes = "Test notes",
            apkUrl = "https://example.com/app.apk",
            apkSize = 123456L,
            pageUrl = "https://example.com/releases/0.7.0",
        )

        val expected = UpdatePrefs(
            autoCheck = false,
            lastCheckMs = 123456789L,
            laterUntilMs = 987654321L,
            skippedVersion = "0.6.0",
            installExplained = true,
            knownAvailable = "0.7.0",
            knownRelease = release,
            notify = false,
            interval = UpdateCheckInterval.WEEK,
            notifiedVersion = "1.2.0",
        )
        repo.updateUpdatePrefs { expected }
        assertEquals(expected, repo.updatePrefs.first())

        // Test clearing skippedVersion, knownAvailable, knownRelease, and notifiedVersion (null values)
        repo.updateUpdatePrefs {
            it.copy(
                skippedVersion = null,
                knownAvailable = null,
                knownRelease = null,
                notifiedVersion = null,
            )
        }
        val cleared = repo.updatePrefs.first()
        assertEquals(
            expected.copy(
                skippedVersion = null,
                knownAvailable = null,
                knownRelease = null,
                notifiedVersion = null,
            ),
            cleared,
        )
    }

    @Test
    fun testUpdatePrefsGarbageIntervalFallback() = runTest {
        val (repo, rawStore) = createRepository(this)
        val keyUpdateInterval = stringPreferencesKey("update_interval")

        rawStore.edit {
            it[keyUpdateInterval] = "INVALID_GARBAGE_INTERVAL"
        }

        val prefs = repo.updatePrefs.first()
        assertEquals(UpdateCheckInterval.H12, prefs.interval)

        // Also test the internal parse helper directly
        assertEquals(UpdateCheckInterval.H12, parseUpdateCheckInterval("INVALID_GARBAGE"))
        assertEquals(UpdateCheckInterval.H12, parseUpdateCheckInterval(null))
        assertEquals(UpdateCheckInterval.WEEK, parseUpdateCheckInterval("WEEK"))
    }

    @Test
    fun testDownloadPrefsRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        val defaultPrefs = repo.downloadPrefs.first()
        assertEquals(DownloadPrefs(), defaultPrefs)

        val expected = DownloadPrefs(
            folderUri = "content://com.android.externalstorage.documents/tree/primary%3ADownload",
            folderFallbackNotified = true,
        )
        repo.updateDownloadPrefs { expected }
        assertEquals(expected, repo.downloadPrefs.first())

        // Set uri null -> reads null
        repo.updateDownloadPrefs { it.copy(folderUri = null) }
        val cleared = repo.downloadPrefs.first()
        assertEquals(expected.copy(folderUri = null), cleared)
    }

    @Test
    fun testCheckPrefsFmhyDownloadStatus() = runTest {
        val (repo, _) = createRepository(this)

        // Default is true
        val defaultPrefs = repo.checkPrefs.first()
        assertTrue(defaultPrefs.fmhyDownloadStatus)

        // Set other values
        repo.updateCheckPrefs {
            it.copy(
                virusTotalOn = true,
                virusTotalKey = "dummy-vt-key",
                hybridOn = true,
                hybridKey = "dummy-ha-key",
                holdUntilChecked = true,
                autoCheckRisky = false,
            )
        }
        val withExisting = repo.checkPrefs.first()
        assertTrue(withExisting.fmhyDownloadStatus)
        assertTrue(withExisting.virusTotalOn)
        assertEquals("dummy-vt-key", withExisting.virusTotalKey)

        // Written false persists
        repo.updateCheckPrefs { it.copy(fmhyDownloadStatus = false) }
        val updated = repo.checkPrefs.first()
        assertFalse(updated.fmhyDownloadStatus)

        // Existing values survived
        assertTrue(updated.virusTotalOn)
        assertEquals("dummy-vt-key", updated.virusTotalKey)
        assertTrue(updated.hybridOn)
        assertEquals("dummy-ha-key", updated.hybridKey)
        assertTrue(updated.holdUntilChecked)
        assertFalse(updated.autoCheckRisky)
    }

    @Test
    fun testCheckPrefsAllDownloadsAndAutoUploadRoundTrip() = runTest {
        val (repo, dataStore) = createRepository(this)

        val defaults = repo.checkPrefs.first()
        assertFalse(defaults.checkAllDownloads)
        assertFalse(defaults.autoUpload)
        assertFalse(defaults.autoUploadAsked)

        repo.updateCheckPrefs {
            it.copy(
                checkAllDownloads = true,
                autoUpload = true,
                autoUploadAsked = true,
            )
        }

        val restarted = DefaultSettingsRepository(dataStore)
        val restored = restarted.checkPrefs.first()
        assertTrue(restored.checkAllDownloads)
        assertTrue(restored.autoUpload)
        assertTrue(restored.autoUploadAsked)
    }

    @Test
    fun testWhatsNewFilterPrefsFreshDefaults() = runTest {
        val (repo, _) = createRepository(this)
        assertEquals(WhatsNewFilterPrefs(), repo.whatsNewFilterPrefs.first())
    }

    @Test
    fun testWhatsNewFilterPrefsRoundTripRestart() = runTest {
        val (repo, dataStore) = createRepository(this)
        val custom = WhatsNewFilterPrefs(
            remember = true,
            period = WhatsNewPeriod.DAY,
            types = setOf(ChangeKind.ADDED),
            scope = WhatsNewScope.Sections(setOf("x")),
        )
        repo.updateWhatsNewFilterPrefs { custom }

        val restartedRepo = DefaultSettingsRepository(dataStore)
        assertEquals(custom, restartedRepo.whatsNewFilterPrefs.first())
    }

    @Test
    fun testWhatsNewFilterPrefsPreselectedLeavesStoreUntouched() = runTest {
        val (repo, _) = createRepository(this)
        val custom = WhatsNewFilterPrefs(
            remember = true,
            period = WhatsNewPeriod.DAY,
            types = setOf(ChangeKind.ADDED),
            scope = WhatsNewScope.Sections(setOf("x")),
        )
        repo.updateWhatsNewFilterPrefs { custom }

        val stored = repo.whatsNewFilterPrefs.first()
        val resolved = resolveInitialFilters(stored, "following", null, null)

        assertEquals(WhatsNewScope.Following, resolved.scope)
        assertEquals(custom, repo.whatsNewFilterPrefs.first())
    }

    @Test
    fun testSavedViewPrefsDefaults() = runTest {
        val (repo, _) = createRepository(this)
        assertEquals(SavedViewPrefs(sort = SavedSort.RECENT, groupBySection = false), repo.savedViewPrefs.first())
    }

    @Test
    fun testSavedViewPrefsRoundTripRestart() = runTest {
        val (repo, dataStore) = createRepository(this)
        val custom = SavedViewPrefs(sort = SavedSort.SECTION, groupBySection = true)
        repo.updateSavedViewPrefs { custom }

        val restartedRepo = DefaultSettingsRepository(dataStore)
        assertEquals(custom, restartedRepo.savedViewPrefs.first())

        restartedRepo.updateSavedViewPrefs { it.copy(sort = SavedSort.A_Z, groupBySection = false) }
        val restartedAgain = DefaultSettingsRepository(dataStore)
        assertEquals(
            SavedViewPrefs(sort = SavedSort.A_Z, groupBySection = false),
            restartedAgain.savedViewPrefs.first(),
        )
    }

    @Test
    fun testSavedViewPrefsUnknownSortFallsBackToRecent() = runTest {
        val (repo, rawStore) = createRepository(this)
        rawStore.edit {
            it[stringPreferencesKey("saved_sort")] = "FUTURE_SORT_ORDER"
            it[booleanPreferencesKey("saved_group_by_section")] = true
        }
        assertEquals(
            SavedViewPrefs(sort = SavedSort.RECENT, groupBySection = true),
            repo.savedViewPrefs.first(),
        )
    }

    @Test
    fun testChristmasAskedAndIconPromptRoundTrip() = runTest {
        val (repo, _) = createRepository(this)
        assertEquals(ChristmasPrefs(), repo.christmasPrefs.first())

        repo.markChristmasAsked(2026)
        repo.markChristmasIconPrompted(2026)

        assertEquals(
            ChristmasPrefs(mode = false, askedSeason = 2026, iconPromptSeason = 2026),
            repo.christmasPrefs.first(),
        )
    }

    @Test
    fun testChristmasApplyPaletteTwiceKeepsOriginalPrev() = runTest {
        val (repo, rawStore) = createRepository(this)
        val blueSeed = 0xFF1E88E5.toInt()
        repo.setAccentSeed(blueSeed)
        repo.setColorSource(ColorSource.MATERIAL_YOU)

        repo.applyChristmasPalette()
        repo.applyChristmasPalette()

        val appearance = repo.appearance.first()
        assertEquals(CHRISTMAS_PALETTE.seed, appearance.accentSeed)
        assertEquals(ColorSource.FMHY, appearance.colorSource)
        assertEquals(blueSeed, rawStore.data.first()[SettingsKeys.KEY_CHRISTMAS_PREV_SEED])
        assertEquals(ColorSource.MATERIAL_YOU.name, rawStore.data.first()[SettingsKeys.KEY_CHRISTMAS_PREV_COLOR_SOURCE])

        repo.restoreChristmasPalette()
        val restored = repo.appearance.first()
        assertEquals(blueSeed, restored.accentSeed)
        assertEquals(ColorSource.MATERIAL_YOU, restored.colorSource)
    }

    @Test
    fun testChristmasEnableThenDisableRestoresSeedMaterialYouAndIcon() = runTest {
        val (repo, _) = createRepository(this)
        val greenSeed = 0xFF43A047.toInt()
        repo.setAccentSeed(greenSeed)
        repo.setColorSource(ColorSource.MATERIAL_YOU)
        repo.setAppIcon(AppIcon.BLUE_LIGHT)

        repo.enableChristmas()
        assertTrue(repo.christmasPrefs.first().mode)
        assertEquals(CHRISTMAS_PALETTE.seed, repo.appearance.first().accentSeed)
        assertEquals(ColorSource.FMHY, repo.appearance.first().colorSource)
        assertEquals(AppIcon.CHRISTMAS, repo.appearance.first().appIcon)

        repo.disableChristmas()
        assertFalse(repo.christmasPrefs.first().mode)
        assertEquals(greenSeed, repo.appearance.first().accentSeed)
        assertEquals(ColorSource.MATERIAL_YOU, repo.appearance.first().colorSource)
        assertEquals(AppIcon.BLUE_LIGHT, repo.appearance.first().appIcon)
    }

    @Test
    fun testChristmasDisableKeepsUserPickedPaletteAndIcon() = runTest {
        val (repo, _) = createRepository(this)
        val initialSeed = 0xFF7C5CFF.toInt()
        val pickedSeed = 0xFF00897B.toInt()
        repo.setAccentSeed(initialSeed)
        repo.setAppIcon(AppIcon.DEFAULT)

        repo.enableChristmas()
        repo.setAccentSeed(pickedSeed)
        repo.setAppIcon(AppIcon.RED)

        repo.disableChristmas()
        assertFalse(repo.christmasPrefs.first().mode)
        assertEquals(pickedSeed, repo.appearance.first().accentSeed)
        assertEquals(AppIcon.RED, repo.appearance.first().appIcon)
    }

    @Test
    fun testReconcileChristmasInAndOutOfSeason() = runTest {
        val (repo, rawStore) = createRepository(this)
        val origSeed = 0xFF1E88E5.toInt()
        repo.setAccentSeed(origSeed)
        repo.setColorSource(ColorSource.MATERIAL_YOU)
        repo.setAppIcon(AppIcon.GREEN)

        repo.enableChristmas()

        // In season -> does nothing
        repo.reconcileChristmas(java.time.LocalDate.of(2026, 12, 10))
        assertTrue(repo.christmasPrefs.first().mode)
        assertEquals(CHRISTMAS_PALETTE.seed, repo.appearance.first().accentSeed)
        assertEquals(AppIcon.CHRISTMAS, repo.appearance.first().appIcon)

        // Out of season -> restores palette + clears mode, but keeps CHRISTMAS icon and PREV icon
        repo.reconcileChristmas(java.time.LocalDate.of(2027, 1, 10))
        assertFalse(repo.christmasPrefs.first().mode)
        assertEquals(origSeed, repo.appearance.first().accentSeed)
        assertEquals(ColorSource.MATERIAL_YOU, repo.appearance.first().colorSource)
        assertEquals(AppIcon.CHRISTMAS, repo.appearance.first().appIcon)
        assertEquals(AppIcon.GREEN.name, rawStore.data.first()[SettingsKeys.KEY_CHRISTMAS_PREV_ICON])

        // Explicit restoreChristmasIcon() afterwards restores the saved previous icon
        repo.restoreChristmasIcon()
        assertEquals(AppIcon.GREEN, repo.appearance.first().appIcon)
    }

    @Test
    fun testChristmasRestoreInvalidOrHiddenPrevIconFallsBackToDefault() = runTest {
        val (repo, rawStore) = createRepository(this)
        rawStore.edit {
            it[SettingsKeys.KEY_APP_ICON] = AppIcon.CHRISTMAS.name
            it[SettingsKeys.KEY_CHRISTMAS_PREV_ICON] = AppIcon.BLACK.name
        }
        repo.restoreChristmasIcon()
        assertEquals(AppIcon.DEFAULT, repo.appearance.first().appIcon)

        rawStore.edit {
            it[SettingsKeys.KEY_APP_ICON] = AppIcon.CHRISTMAS.name
            it[SettingsKeys.KEY_CHRISTMAS_PREV_ICON] = "NON_EXISTENT_ICON"
        }
        repo.restoreChristmasIcon()
        assertEquals(AppIcon.DEFAULT, repo.appearance.first().appIcon)
    }
}
