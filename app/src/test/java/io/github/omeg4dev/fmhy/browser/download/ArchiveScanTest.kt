package io.github.omeg4dev.fmhy.browser.download

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.cancellation.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveScanTest {

    private fun buildZip(entries: List<Pair<String, ByteArray>>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                if (!name.endsWith("/")) {
                    zos.write(bytes)
                }
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun picksCandidatesAndIgnoresNonCandidatesWithMatchingSha256() {
        val dexBytes = "dex-content".toByteArray()
        val exeBytes = "exe-content".toByteArray()
        val soBytes = "so-content".toByteArray()
        val apkBytes = "apk-content".toByteArray()
        val zipBytes = buildZip(
            listOf(
                "res/drawable/icon.png" to "png".toByteArray(),
                "AndroidManifest.xml" to "xml".toByteArray(),
                "readme.txt" to "txt".toByteArray(),
                "assets/" to ByteArray(0),
                "classes.dex" to dexBytes,
                "tools/helper.EXE" to exeBytes,
                "lib/arm64-v8a/libnative.so" to soBytes,
                "assets/nested.apk" to apkBytes,
            ),
        )

        val listing = ArchiveScan.list(ByteArrayInputStream(zipBytes))
        assertFalse(listing.incomplete)
        assertEquals(0, listing.skipped)
        assertEquals(
            setOf("classes.dex", "tools/helper.EXE", "lib/arm64-v8a/libnative.so", "assets/nested.apk"),
            listing.files.map { it.name }.toSet(),
        )

        val byName = listing.files.associateBy { it.name }
        assertEquals(FileHash.sha256(ByteArrayInputStream(dexBytes)), byName["classes.dex"]!!.sha256)
        assertEquals(dexBytes.size.toLong(), byName["classes.dex"]!!.size)
        assertEquals(FileHash.sha256(ByteArrayInputStream(exeBytes)), byName["tools/helper.EXE"]!!.sha256)
        assertEquals(FileHash.sha256(ByteArrayInputStream(soBytes)), byName["lib/arm64-v8a/libnative.so"]!!.sha256)
        assertEquals(FileHash.sha256(ByteArrayInputStream(apkBytes)), byName["assets/nested.apk"]!!.sha256)
    }

    @Test
    fun capsAtMaxFilesWithPriorityOrdering() {
        val entries = mutableListOf<Pair<String, ByteArray>>()
        // 15 priority-2 .so files (large)
        for (i in 1..15) {
            entries.add("lib/lib$i.so" to ByteArray(200 + i) { i.toByte() })
        }
        // 10 priority-1 .exe files
        for (i in 1..10) {
            entries.add("bin/app$i.exe" to ByteArray(50 + i) { (i + 20).toByte() })
        }
        // 5 priority-0 .dex files
        for (i in 1..5) {
            entries.add("classes$i.dex" to ByteArray(10 + i) { (i + 40).toByte() })
        }
        // 10 more priority-2 .so files after 15 p0/p1 exist (still < 20, so hashed, then trimmed)
        // Plus add 10 more priority-1 .dll files so p01 >= 20, then a trailing .so skipped early
        for (i in 1..6) {
            entries.add("bin/extra$i.dll" to ByteArray(30 + i) { (i + 60).toByte() })
        }
        entries.add("lib/trailing_skipped.so" to ByteArray(500) { 99 })

        val zipBytes = buildZip(entries)
        val listing = ArchiveScan.list(ByteArrayInputStream(zipBytes))

        assertFalse(listing.incomplete)
        assertEquals(20, listing.files.size)
        // Total candidates: 15 (.so) + 10 (.exe) + 5 (.dex) + 6 (.dll) + 1 (trailing .so) = 37
        assertEquals(17, listing.skipped)
        // All 5 dex and all 16 p1 (10 exe + 6 dll) -> 21 p0/p1, so top 20 are 5 dex + 15 largest p1; 0 .so files kept
        assertEquals(5, listing.files.count { it.name.endsWith(".dex") })
        assertEquals(15, listing.files.count { it.name.endsWith(".exe") || it.name.endsWith(".dll") })
        assertEquals(0, listing.files.count { it.name.endsWith(".so") })
    }

    @Test
    fun perFileCapSkipsBigEntryWithoutSettingIncomplete() {
        val smallDex = ByteArray(100) { 1 }
        val bigExe = ByteArray(500) { 2 }
        val smallSh = ByteArray(80) { 3 }
        val zipBytes = buildZip(
            listOf(
                "classes.dex" to smallDex,
                "huge.exe" to bigExe,
                "run.sh" to smallSh,
            ),
        )

        val listing = ArchiveScan.list(
            ByteArrayInputStream(zipBytes),
            limits = ArchiveLimits(maxFileBytes = 200L),
        )
        assertFalse(listing.incomplete)
        assertEquals(1, listing.skipped)
        assertEquals(listOf("classes.dex", "run.sh"), listing.files.map { it.name })
    }

    @Test
    fun totalCapStopsAndSetsIncomplete() {
        val first = ByteArray(100) { 1 }
        val second = ByteArray(100) { 2 }
        val third = ByteArray(100) { 3 }
        val zipBytes = buildZip(
            listOf(
                "classes.dex" to first,
                "a.exe" to second,
                "b.exe" to third,
            ),
        )

        val listing = ArchiveScan.list(
            ByteArrayInputStream(zipBytes),
            limits = ArchiveLimits(maxTotalBytes = 250L),
        )
        assertTrue(listing.incomplete)
        assertEquals(listOf("classes.dex", "a.exe"), listing.files.map { it.name })
    }

    @Test
    fun corruptBytesReturnPartialIncompleteWithoutThrowing() {
        val good = ByteArray(64) { 7 }
        val firstOnlyZip = buildZip(listOf("classes.dex" to good))
        val secondPayload = ByteArray(512) { (it * 31 + 7).toByte() }
        val fullZip = buildZip(
            listOf(
                "classes.dex" to good,
                "second.exe" to secondPayload,
            ),
        )
        // Truncate inside the second entry's compressed stream (after the first entry is complete)
        val cutAt = firstOnlyZip.size - 10 // before central directory of firstOnlyZip, well into second entry
        val truncated = fullZip.copyOf((cutAt + 20).coerceAtMost(fullZip.size - 120))

        val listing = ArchiveScan.list(ByteArrayInputStream(truncated))
        assertTrue(listing.incomplete)
        assertEquals(listOf("classes.dex"), listing.files.map { it.name })
    }

    @Test
    fun nestedApkIsHashedAndNotOpened() {
        val innerApkBytes = buildZip(
            listOf(
                "inside_nested.exe" to "evil".toByteArray(),
            ),
        )
        val outerZip = buildZip(
            listOf(
                "payload/app.apk" to innerApkBytes,
            ),
        )

        val listing = ArchiveScan.list(ByteArrayInputStream(outerZip))
        assertFalse(listing.incomplete)
        assertEquals(0, listing.skipped)
        assertEquals(1, listing.files.size)
        assertEquals("payload/app.apk", listing.files[0].name)
        assertEquals(FileHash.sha256(ByteArrayInputStream(innerApkBytes)), listing.files[0].sha256)
        assertTrue(listing.files.none { it.name.contains("inside_nested.exe") })
    }

    @Test(expected = CancellationException::class)
    fun cancellationCheckThrowsCancellationException() {
        val zipBytes = buildZip(listOf("classes.dex" to ByteArray(16)))
        ArchiveScan.list(ByteArrayInputStream(zipBytes), isActive = { false })
    }
}
