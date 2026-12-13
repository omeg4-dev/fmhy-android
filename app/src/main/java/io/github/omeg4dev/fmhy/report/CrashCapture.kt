package io.github.omeg4dev.fmhy.report

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.SystemClock
import io.github.omeg4dev.fmhy.BuildConfig

private const val BYTES_PER_MB = 1024L * 1024L

data class StaticCrashEnv(
    val versionName: String,
    val versionCode: Int,
    val flavor: String,
    val buildType: String,
    val sdkInt: Int,
    val abi: String,
    val memoryClassMb: Int?,
    val lowRamDevice: Boolean?,
    val deviceRamMb: Int?,
    val firstInstallTimeMs: Long?,
    val startElapsedRealtimeMs: Long?,
) {
    fun toCrashEnv(
        heapMaxMb: Int?,
        heapUsedMb: Int?,
        deviceAvailMb: Int?,
        lowMemoryNow: Boolean?,
        pssKb: Long? = null,
        rssKb: Long? = null,
        uptimeMs: Long?,
        sinceInstallMs: Long?,
    ): CrashEnv = CrashEnv(
        versionName = versionName,
        versionCode = versionCode,
        flavor = flavor,
        buildType = buildType,
        sdkInt = sdkInt,
        abi = abi,
        heapMaxMb = heapMaxMb,
        heapUsedMb = heapUsedMb,
        memoryClassMb = memoryClassMb,
        deviceRamMb = deviceRamMb,
        deviceAvailMb = deviceAvailMb,
        lowRamDevice = lowRamDevice,
        lowMemoryNow = lowMemoryNow,
        pssKb = pssKb,
        rssKb = rssKb,
        uptimeMs = uptimeMs,
        sinceInstallMs = sinceInstallMs,
    )
}

object CrashCapture {
    fun buildStaticEnv(context: Context): StaticCrashEnv? = runCatching {
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        }.getOrNull()

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val totalRamMb = if (am != null) {
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            memInfo.totalMem.takeIf { it > 0L }?.let { (it / BYTES_PER_MB).toInt() }
        } else {
            null
        }

        StaticCrashEnv(
            versionName = pkgInfo?.versionName ?: BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            flavor = BuildConfig.FLAVOR,
            buildType = BuildConfig.BUILD_TYPE,
            sdkInt = Build.VERSION.SDK_INT,
            abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
            memoryClassMb = am?.memoryClass,
            lowRamDevice = am?.isLowRamDevice,
            deviceRamMb = totalRamMb,
            firstInstallTimeMs = pkgInfo?.firstInstallTime?.takeIf { it > 0L },
            startElapsedRealtimeMs = Process.getStartElapsedRealtime(),
        )
    }.getOrNull()

    @Suppress("TooGenericExceptionCaught")
    fun capture(
        context: Context,
        staticEnv: StaticCrashEnv?,
        thread: Thread,
        throwable: Throwable,
    ): CrashDetails? {
        return try {
            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()
            val runtime = Runtime.getRuntime()
            val maxHeapMb = runtime.maxMemory()
                .takeIf { it in 1L until Long.MAX_VALUE }
                ?.let { (it / BYTES_PER_MB).toInt() }
            val usedHeapMb = ((runtime.totalMemory() - runtime.freeMemory())
                .coerceAtLeast(0L) / BYTES_PER_MB)
                .toInt()

            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = if (am != null) {
                ActivityManager.MemoryInfo().apply { am.getMemoryInfo(this) }
            } else {
                null
            }
            val availMb = memInfo?.availMem?.let { (it / BYTES_PER_MB).toInt() }
            val lowMemoryNow = memInfo?.lowMemory

            val env = staticEnv?.toCrashEnv(
                heapMaxMb = maxHeapMb,
                heapUsedMb = usedHeapMb,
                deviceAvailMb = availMb,
                lowMemoryNow = lowMemoryNow,
                uptimeMs = staticEnv.startElapsedRealtimeMs?.let { (nowElapsed - it).coerceAtLeast(0L) },
                sinceInstallMs = staticEnv.firstInstallTimeMs?.let { (nowWall - it).coerceAtLeast(0L) },
            )

            CrashDetails.from(
                throwable = throwable,
                timestamp = nowWall,
                thread = thread.name,
                env = env,
                screen = Breadcrumbs.screen,
                events = Breadcrumbs.snapshot(nowElapsed),
            )
        } catch (_: Throwable) {
            try {
                CrashDetails.from(throwable)
            } catch (_: Throwable) {
                null
            }
        }
    }
}
