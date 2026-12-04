package io.github.omeg4dev.fmhy.browser.download

import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import kotlin.coroutines.cancellation.CancellationException

data class InnerFile(val name: String, val size: Long, val sha256: String)

data class ArchiveListing(
    val files: List<InnerFile>,
    val skipped: Int,
    val incomplete: Boolean,
)

data class ArchiveLimits(
    val maxFiles: Int = 20,
    val maxTotalBytes: Long = 100L shl 20,
    val maxFileBytes: Long = 50L shl 20,
)

object ArchiveScan {
    private const val READ_BUFFER_SIZE = 8192
    private const val CANCEL_CHECK_BYTES = 1L shl 20

    private val DEX_REGEX = Regex("""classes\d*\.dex""")
    private val PRIORITY_1_EXTENSIONS = setOf(
        "exe", "dll", "msi", "scr", "com", "bat", "cmd", "ps1", "vbs", "js", "jar", "sh",
    )

    private data class Candidate(val priority: Int, val file: InnerFile)

    /** Lists and hashes risky inner files from a zip stream without touching disk. */
    fun list(
        input: InputStream,
        limits: ArchiveLimits = ArchiveLimits(),
        isActive: () -> Boolean = { true },
    ): ArchiveListing {
        val hashed = mutableListOf<Candidate>()
        var p01Count = 0
        var skipped = 0
        var incomplete = false
        var totalBytes = 0L
        var bytesSinceCheck = 0L
        val buffer = ByteArray(READ_BUFFER_SIZE)

        try {
            val zis = ZipInputStream(input)
            while (true) {
                if (!isActive()) {
                    throw CancellationException("Archive scan cancelled")
                }
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) continue

                val priority = candidatePriority(entry.name) ?: continue
                if (priority == 2 && p01Count >= limits.maxFiles) {
                    skipped++
                    continue
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var entryBytes = 0L
                var abandonedForSize = false
                var stopReading = false

                while (true) {
                    if (bytesSinceCheck >= CANCEL_CHECK_BYTES) {
                        if (!isActive()) {
                            throw CancellationException("Archive scan cancelled")
                        }
                        bytesSinceCheck = 0L
                    }
                    val remainingTotal = limits.maxTotalBytes - totalBytes
                    if (remainingTotal <= 0L) {
                        val probe = zis.read(buffer, 0, 1)
                        if (probe == -1) break
                        incomplete = true
                        stopReading = true
                        break
                    }
                    val toRead = minOf(buffer.size.toLong(), remainingTotal).toInt()
                    val read = zis.read(buffer, 0, toRead)
                    if (read == -1) break

                    totalBytes += read
                    entryBytes += read
                    bytesSinceCheck += read

                    if (entryBytes > limits.maxFileBytes) {
                        abandonedForSize = true
                        skipped++
                        break
                    }
                    digest.update(buffer, 0, read)
                }

                if (stopReading) break
                if (!abandonedForSize) {
                    val sha = digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it) }
                    hashed.add(Candidate(priority, InnerFile(entry.name, entryBytes, sha)))
                    if (priority <= 1) {
                        p01Count++
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: ZipException) {
            incomplete = true
        } catch (_: IOException) {
            incomplete = true
        } catch (_: IllegalArgumentException) {
            incomplete = true
        }

        val sorted = hashed.sortedWith(
            compareBy<Candidate> { it.priority }.thenByDescending { it.file.size },
        )
        val maxKeep = limits.maxFiles.coerceAtLeast(0)
        val selected = if (sorted.size > maxKeep) {
            skipped += sorted.size - maxKeep
            sorted.take(maxKeep).map { it.file }
        } else {
            sorted.map { it.file }
        }

        return ArchiveListing(
            files = selected,
            skipped = skipped,
            incomplete = incomplete,
        )
    }

    private fun candidatePriority(entryName: String): Int? {
        val segment = entryName.substringAfterLast('/').substringAfterLast('\\').lowercase()
        if (segment.isEmpty()) return null
        val ext = segment.substringAfterLast('.', "")
        return when {
            DEX_REGEX.matches(segment) || ext == "apk" || ext == "xapk" -> 0
            ext in PRIORITY_1_EXTENSIONS -> 1
            ext == "so" -> 2
            else -> null
        }
    }
}
