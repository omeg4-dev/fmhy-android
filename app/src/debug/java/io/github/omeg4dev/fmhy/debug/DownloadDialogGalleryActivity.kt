package io.github.omeg4dev.fmhy.debug

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.omeg4dev.fmhy.browser.DownloadDialog
import io.github.omeg4dev.fmhy.browser.download.DownloadOffer
import io.github.omeg4dev.fmhy.browser.download.DownloadSourceStatus
import io.github.omeg4dev.fmhy.browser.download.ScanError
import io.github.omeg4dev.fmhy.browser.download.ScanKind
import io.github.omeg4dev.fmhy.browser.download.ScanResult
import io.github.omeg4dev.fmhy.browser.download.ScanService
import io.github.omeg4dev.fmhy.browser.download.ScanVerdict
import io.github.omeg4dev.fmhy.browser.download.ServiceResult
import io.github.omeg4dev.fmhy.browser.download.SourceKind
import io.github.omeg4dev.fmhy.data.Appearance
import io.github.omeg4dev.fmhy.data.ThemeMode
import io.github.omeg4dev.fmhy.theme.ACCENT_PALETTES
import io.github.omeg4dev.fmhy.theme.CHRISTMAS_PALETTE
import io.github.omeg4dev.fmhy.theme.FMHYTheme
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay

class DownloadDialogGalleryActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val stateName = intent.getStringExtra("state").orEmpty().ifBlank { "listed" }
        val dark = intent.getBooleanExtra("dark", false)
        val seedName = intent.getStringExtra("seed").orEmpty()
        val seed = (ACCENT_PALETTES + CHRISTMAS_PALETTE)
            .firstOrNull { it.name.equals(seedName, ignoreCase = true) }
            ?.seed ?: ACCENT_PALETTES.first().seed
        val spec = buildGallerySpec(stateName)

        setContent {
            FMHYTheme(
                appearance = Appearance(
                    themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
                    accentSeed = seed,
                ),
            ) {
                var dialogVisible by remember { mutableStateOf(true) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center,
                ) {
                    if (dialogVisible) {
                        DownloadDialog(
                            offer = spec.offer,
                            onConfirm = { allowMobile ->
                                Log.i(TAG, "confirm allowMobile=$allowMobile")
                                dialogVisible = false
                            },
                            onCancel = {
                                Log.i(TAG, "cancel")
                                dialogVisible = false
                            },
                            checkServices = spec.checkServices,
                            readyServices = spec.readyServices,
                            onCheckLink = spec.onCheckLink,
                            onSubmitLink = spec.onSubmitLink,
                            onOpenUrl = { url -> Log.i(TAG, "open $url") },
                            onShowInSection = { id -> Log.i(TAG, "section $id") },
                        )
                    } else {
                        Text(text = "closed")
                    }
                }
            }
        }
    }

    private data class GallerySpec(
        val offer: DownloadOffer,
        val checkServices: List<ScanService>,
        val readyServices: List<ScanService>,
        val onCheckLink: suspend (String) -> ScanResult,
        val onSubmitLink: suspend (String, ScanService) -> ScanResult,
    )

    private fun buildGallerySpec(state: String): GallerySpec {
        val vtOnly = listOf(ScanService.VIRUSTOTAL)
        val listedStatus = DownloadSourceStatus(
            kind = SourceKind.LISTED,
            isMirror = false,
            fileHost = "github.com",
            pageHost = "github.com",
            differs = false,
            fileKind = SourceKind.LISTED,
            pageKind = SourceKind.LISTED,
            entryId = "gallery-entry",
            wikiDateMs = DEC_14_2026_MS,
            lookalikeOf = null,
        )
        val listedOffer = makeOffer(
            fileName = "Seal-1.13.1-universal-release.apk",
            totalBytes = 25_800_000L,
            host = "github.com",
            isRisky = true,
            status = listedStatus,
        )
        val lookalikeOffer = makeOffer(
            fileName = "Photo_Editor_Pro_2026_Full_x64_setup_repack_v3.exe",
            totalBytes = 3_300_000_000L,
            host = "filecr-mirror.top",
            isRisky = true,
            status = DownloadSourceStatus(
                kind = SourceKind.LOOKALIKE,
                isMirror = false,
                fileHost = "cdn7.filecr-mirror.top",
                pageHost = "filecr-mirror.top",
                differs = true,
                fileKind = SourceKind.LOOKALIKE,
                pageKind = SourceKind.NOT_LISTED,
                entryId = null,
                wikiDateMs = DEC_14_2026_MS,
                lookalikeOf = "filecr.com",
            ),
        )

        val defaultCheck: suspend (String) -> ScanResult = {
            delay(CHECK_DELAY_MS)
            ScanResult(
                kind = ScanKind.LINK,
                sha256 = null,
                services = listOf(
                    ServiceResult(
                        service = ScanService.VIRUSTOTAL,
                        verdict = ScanVerdict.NO_FLAGS,
                        flagged = 0,
                        engines = 94,
                        scannedAt = DEC_16_2026_MS,
                        reportUrl = "https://www.virustotal.com/gui/url/abc",
                    ),
                ),
                checkedAt = DEC_16_2026_MS,
            )
        }
        val defaultSubmit: suspend (String, ScanService) -> ScanResult = { _, service ->
            Log.i(TAG, "submit ${service.name}")
            delay(CHECK_DELAY_MS)
            ScanResult(
                kind = ScanKind.LINK,
                sha256 = null,
                services = listOf(
                    ServiceResult(
                        service = service,
                        verdict = ScanVerdict.NO_FLAGS,
                        flagged = 0,
                        engines = 94,
                        scannedAt = DEC_16_2026_MS,
                        reportUrl = "https://www.virustotal.com/gui/url/abc",
                    ),
                ),
                checkedAt = DEC_16_2026_MS,
            )
        }

        val offer = when (state) {
            "starred" -> listedOffer.copy(
                sourceStatus = listedStatus.copy(
                    kind = SourceKind.STARRED,
                    fileKind = SourceKind.STARRED,
                    pageKind = SourceKind.STARRED,
                ),
            )
            "notlisted" -> makeOffer(
                fileName = "setup.zip",
                totalBytes = 12_400_000L,
                host = "files.example.net",
                isRisky = false,
                status = DownloadSourceStatus(
                    kind = SourceKind.NOT_LISTED,
                    isMirror = false,
                    fileHost = "files.example.net",
                    pageHost = "files.example.net",
                    differs = false,
                    fileKind = SourceKind.NOT_LISTED,
                    pageKind = SourceKind.NOT_LISTED,
                    entryId = null,
                    wikiDateMs = DEC_14_2026_MS,
                    lookalikeOf = null,
                ),
            )
            "lookalike", "result" -> lookalikeOffer
            "unsafe" -> makeOffer(
                fileName = "installer.exe",
                totalBytes = 8_400_000L,
                host = "bad.example",
                isRisky = true,
                status = DownloadSourceStatus(
                    kind = SourceKind.UNSAFE,
                    isMirror = false,
                    fileHost = "bad.example",
                    pageHost = "bad.example",
                    differs = false,
                    fileKind = SourceKind.UNSAFE,
                    pageKind = SourceKind.UNSAFE,
                    entryId = null,
                    wikiDateMs = DEC_14_2026_MS,
                    lookalikeOf = null,
                ),
            )
            "wifi" -> listedOffer.copy(waitsForWifi = true)
            "longname" -> listedOffer.copy(
                url = "https://a-very-long-subdomain.of-a-very-long-download-host.example.com/" + LONG_FILE_NAME,
                fileName = LONG_FILE_NAME,
                host = "a-very-long-subdomain.of-a-very-long-download-host.example.com",
                waitsForWifi = true,
                sourceStatus = listedStatus.copy(
                    fileHost = "a-very-long-subdomain.of-a-very-long-download-host.example.com",
                    pageHost = "a-very-long-subdomain.of-a-very-long-download-host.example.com",
                ),
            )
            else -> listedOffer
        }

        val ready = if (state == "nokey") emptyList() else vtOnly
        val onCheck: suspend (String) -> ScanResult = when (state) {
            "scanning" -> { _ -> awaitCancellation() }
            "result" -> { _ ->
                delay(CHECK_DELAY_MS)
                ScanResult(
                    kind = ScanKind.LINK,
                    sha256 = null,
                    services = listOf(
                        ServiceResult(
                            service = ScanService.VIRUSTOTAL,
                            verdict = ScanVerdict.DANGEROUS,
                            flagged = 12,
                            engines = 94,
                            scannedAt = DEC_16_2026_MS,
                            reportUrl = "https://www.virustotal.com/gui/url/abc",
                        ),
                    ),
                    checkedAt = DEC_16_2026_MS,
                )
            }
            "error" -> { _ ->
                ScanResult(
                    kind = ScanKind.LINK,
                    sha256 = null,
                    services = listOf(
                        ServiceResult(
                            service = ScanService.VIRUSTOTAL,
                            verdict = ScanVerdict.UNKNOWN,
                            error = ScanError.LIMIT,
                        ),
                    ),
                    checkedAt = DEC_16_2026_MS,
                )
            }
            "unknown" -> { _ ->
                ScanResult(
                    kind = ScanKind.LINK,
                    sha256 = null,
                    services = listOf(
                        ServiceResult(
                            service = ScanService.VIRUSTOTAL,
                            verdict = ScanVerdict.UNKNOWN,
                        ),
                    ),
                    checkedAt = DEC_16_2026_MS,
                )
            }
            else -> defaultCheck
        }

        return GallerySpec(
            offer = offer,
            checkServices = vtOnly,
            readyServices = ready,
            onCheckLink = onCheck,
            onSubmitLink = defaultSubmit,
        )
    }

    private fun makeOffer(
        fileName: String,
        totalBytes: Long,
        host: String,
        isRisky: Boolean,
        status: DownloadSourceStatus,
        waitsForWifi: Boolean = false,
    ) = DownloadOffer(
        url = "https://$host/$fileName",
        fileName = fileName,
        totalBytes = totalBytes,
        mimeType = "application/octet-stream",
        host = host,
        referer = null,
        userAgent = null,
        isPrivate = false,
        isRisky = isRisky,
        waitsForWifi = waitsForWifi,
        folderLabel = "Download/FMHY",
        interstitial = null,
        needsConfirmation = true,
        sourceStatus = status,
    )

    companion object {
        private const val TAG = "DLGALLERY"
        private const val CHECK_DELAY_MS = 300L
        private val LONG_FILE_NAME = "very_long_release_archive_filename_without_any_spaces_".repeat(3).take(136) + ".apk"
        private val DEC_14_2026_MS = LocalDate.of(2026, 12, 14)
            .atTime(12, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        private val DEC_16_2026_MS = LocalDate.of(2026, 12, 16)
            .atTime(12, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }
}
