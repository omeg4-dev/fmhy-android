package io.github.omeg4dev.fmhy

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import io.github.omeg4dev.fmhy.browser.BrowserActivity
import io.github.omeg4dev.fmhy.browser.download.DownloadService
import io.github.omeg4dev.fmhy.data.AppIcon
import io.github.omeg4dev.fmhy.di.AppContainer
import io.github.omeg4dev.fmhy.di.DefaultAppContainer
import io.github.omeg4dev.fmhy.report.Breadcrumbs
import io.github.omeg4dev.fmhy.report.CrashCapture
import io.github.omeg4dev.fmhy.report.ExitReasons
import io.github.omeg4dev.fmhy.shortcuts.AppIconSwitcher
import io.github.omeg4dev.fmhy.theme.ChristmasSeason
import io.github.omeg4dev.fmhy.work.NetworkPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class FmhyApp : Application() {

    lateinit var container: AppContainer
        private set

    lateinit var crashReportStore: io.github.omeg4dev.fmhy.report.CrashReportStore
        private set

    @Volatile
    private var pendingIcon: AppIcon? = null

    override fun onCreate() {
        super.onCreate()
        Breadcrumbs.add("start")

        val staticEnv = CrashCapture.buildStaticEnv(this)
        val crashFile = java.io.File(filesDir, "crash_report.json")
        val crashPrefs = getSharedPreferences("fmhy_crash", android.content.Context.MODE_PRIVATE)
        val store = io.github.omeg4dev.fmhy.report.CrashReportStore(
            file = crashFile,
            enabled = { crashPrefs.getBoolean("report_offer_crashes", true) },
        )
        crashReportStore = store
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                CrashCapture.capture(this@FmhyApp, staticEnv, t, e)?.let(store::save)
            }
            previousHandler?.uncaughtException(t, e)
        }

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) {
                when (activity) {
                    is MainActivity -> Breadcrumbs.onMainActivityResumed()
                    is BrowserActivity -> {
                        Breadcrumbs.add("activity Browser")
                        Breadcrumbs.screen = "Browser"
                    }
                    is CheckLinkActivity -> {
                        Breadcrumbs.add("activity CheckLink")
                        Breadcrumbs.screen = "CheckLink"
                    }
                    else -> {
                        Breadcrumbs.add("activity Other")
                        Breadcrumbs.screen = "Other"
                    }
                }
            }
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })

        DebugStrictMode.applyIfRequested()

        container = DefaultAppContainer(this, store)
        container.initialize()

        launchExitReasonsScan(crashPrefs, store, staticEnv)

        ProcessLifecycleOwner.get().lifecycleScope.launch {
            try {
                container.settingsRepository.reportOfferCrashes.collect { enabled ->
                    crashPrefs.edit().putBoolean("report_offer_crashes", enabled).apply()
                    if (!enabled) {
                        store.clear()
                    }
                }
            } catch (e: Exception) {
                Log.e("FmhyApp", "Failed to mirror crash reporting pref: ${e.message}", e)
            }
        }

        ProcessLifecycleOwner.get().lifecycleScope.launch {
            try {
                container.isInitialized.first { it }
                val hasBuiltIn = container.hasBuiltInWiki
                val hasLocal = container.hasLocalWiki
                val dataUsage = container.settingsRepository.dataUsagePrefs.first()
                val currentKind = container.networkMonitor.kind.value

                if (NetworkPolicy.firstWikiNeedsAsk(
                    hasBuiltInWiki = hasBuiltIn,
                    hasLocalWiki = hasLocal,
                    switchOn = dataUsage.appDataWifiOnly,
                    kind = currentKind,
                )) {
                    container.firstWikiNeedsMobilePermission.value = true
                    return@launch
                }

                val allowedInitially = NetworkPolicy.allowed(
                    switchOn = dataUsage.appDataWifiOnly,
                    kind = currentKind,
                    overrideThisTime = false,
                )
                if (!allowedInitially) {
                    container.isSyncWaitingForWifi.value = true
                    combine(
                        container.settingsRepository.dataUsagePrefs,
                        container.networkMonitor.kind,
                    ) { prefs, kind ->
                        NetworkPolicy.allowed(
                            switchOn = prefs.appDataWifiOnly,
                            kind = kind,
                            overrideThisTime = false,
                        )
                    }.first { allowed -> allowed }
                    container.isSyncWaitingForWifi.value = false
                }

                container.sync(force = false)
            } catch (e: Exception) {
                Log.e("FmhyApp", "Launch sync failed: ${e.message}", e)
            }
        }

        ProcessLifecycleOwner.get().lifecycleScope.launch {
            try {
                combine(
                    container.settingsRepository.notificationPrefs,
                    container.settingsRepository.dataUsagePrefs,
                ) { notif, dataUsage ->
                    notif to dataUsage.appDataWifiOnly
                }.collect { (prefs, appDataWifiOnly) ->
                    io.github.omeg4dev.fmhy.work.UpdateScheduler.apply(this@FmhyApp, prefs, appDataWifiOnly)
                }
            } catch (e: Exception) {
                Log.e("FmhyApp", "Failed to schedule updates: ${e.message}", e)
            }
        }

        ProcessLifecycleOwner.get().lifecycleScope.launch {
            try {
                combine(
                    container.settingsRepository.updatePrefs,
                    container.settingsRepository.dataUsagePrefs,
                ) { u, d ->
                    AppUpdateScheduleKey(
                        autoCheck = u.autoCheck,
                        notify = u.notify,
                        interval = u.interval,
                        appDataWifiOnly = d.appDataWifiOnly,
                    ) to (u to d.appDataWifiOnly)
                }
                    .distinctUntilChanged { old, new -> old.first == new.first }
                    .collect { (_, pair) ->
                        val (u, w) = pair
                        io.github.omeg4dev.fmhy.work.AppUpdateScheduler.apply(this@FmhyApp, u, w)
                    }
            } catch (e: Exception) {
                Log.e("FmhyApp", "Failed to schedule app update checks: ${e.message}", e)
            }
        }

        reconcileChristmas()

        ProcessLifecycleOwner.get().lifecycleScope.launch {
            try {
                container.settingsRepository.appearance
                    .map { it.appIcon }
                    .distinctUntilChanged()
                    .collect { icon -> pendingIcon = icon }
            } catch (e: Exception) {
                Log.e("FmhyApp", "Failed to observe app icon: ${e.message}", e)
            }
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                Breadcrumbs.add("foreground")
                container.visitTracker.onStart()
                DownloadService.clearFinished(this@FmhyApp)
                container.fmhyXSync?.onForeground()
                reconcileChristmas()
            }

            override fun onStop(owner: LifecycleOwner) {
                Breadcrumbs.add("background")
                container.visitTracker.onStop()
                applyPendingIcon()
            }
        })
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        Breadcrumbs.add("trim memory " + level)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        Breadcrumbs.add("low memory")
    }

    @Suppress("InjectDispatcher")
    private fun launchExitReasonsScan(
        crashPrefs: android.content.SharedPreferences,
        store: io.github.omeg4dev.fmhy.report.CrashReportStore,
        staticEnv: io.github.omeg4dev.fmhy.report.StaticCrashEnv?,
    ) {
        ProcessLifecycleOwner.get().lifecycleScope.launch(Dispatchers.IO) {
            container.isInitialized.first { it }
            ExitReasons.checkAndRecord(this@FmhyApp, crashPrefs, store, staticEnv)
        }
    }

    private fun applyPendingIcon() {
        val icon = pendingIcon ?: return
        @Suppress("TooGenericExceptionCaught")
        try {
            AppIconSwitcher.apply(this, icon)
        } catch (e: Exception) {
            Log.e("FmhyApp", "Failed to apply app icon: ${e.message}", e)
        }
    }

    private fun reconcileChristmas() {
        ProcessLifecycleOwner.get().lifecycleScope.launch {
            @Suppress("TooGenericExceptionCaught")
            try {
                container.settingsRepository.reconcileChristmas(ChristmasSeason.today())
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e("FmhyApp", "Failed to reconcile Christmas mode: ${e.message}", e)
            }
        }
    }
}

private data class AppUpdateScheduleKey(
    val autoCheck: Boolean,
    val notify: Boolean,
    val interval: io.github.omeg4dev.fmhy.data.UpdateCheckInterval,
    val appDataWifiOnly: Boolean,
)
