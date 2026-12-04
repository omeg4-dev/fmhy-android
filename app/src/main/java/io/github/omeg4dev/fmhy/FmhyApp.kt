package io.github.omeg4dev.fmhy

import android.app.Application
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import io.github.omeg4dev.fmhy.browser.download.DownloadService
import io.github.omeg4dev.fmhy.data.AppIcon
import io.github.omeg4dev.fmhy.di.AppContainer
import io.github.omeg4dev.fmhy.di.DefaultAppContainer
import io.github.omeg4dev.fmhy.shortcuts.AppIconSwitcher
import io.github.omeg4dev.fmhy.theme.ChristmasSeason
import io.github.omeg4dev.fmhy.work.NetworkPolicy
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

        val crashFile = java.io.File(filesDir, "crash_report.json")
        val crashPrefs = getSharedPreferences("fmhy_crash", android.content.Context.MODE_PRIVATE)
        val store = io.github.omeg4dev.fmhy.report.CrashReportStore(
            file = crashFile,
            enabled = { crashPrefs.getBoolean("report_offer_crashes", true) },
        )
        crashReportStore = store
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { store.save(io.github.omeg4dev.fmhy.report.CrashDetails.from(e)) }
            previousHandler?.uncaughtException(t, e)
        }

        DebugStrictMode.applyIfRequested()

        container = DefaultAppContainer(this, store)
        container.initialize()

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
                container.visitTracker.onStart()
                DownloadService.clearFinished(this@FmhyApp)
                container.fmhyXSync?.onForeground()
                reconcileChristmas()
            }

            override fun onStop(owner: LifecycleOwner) {
                container.visitTracker.onStop()
                applyPendingIcon()
            }
        })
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
