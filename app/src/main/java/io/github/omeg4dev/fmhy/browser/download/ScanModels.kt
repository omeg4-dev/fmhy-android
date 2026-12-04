package io.github.omeg4dev.fmhy.browser.download

import java.io.InputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ScanService(val label: String) {
    VIRUSTOTAL("VirusTotal"),
    HYBRID_ANALYSIS("Hybrid Analysis"),
}

enum class ScanVerdict(val label: String, val rank: Int) {
    NO_FLAGS("No flags", 1),
    SUSPICIOUS("Suspicious", 2),
    DANGEROUS("Dangerous", 3),
    UNKNOWN("Unknown", 0),
}

enum class ScanError {
    BAD_KEY,
    LIMIT,
    OFFLINE,
    TOO_BIG,
    OTHER,
}

enum class ScanKind {
    FILE,
    LINK,
}

data class VtEngineHit(
    val engine: String,
    val category: String,
    val result: String?,
)

data class VtLinkDetails(
    val malicious: Int,
    val suspicious: Int,
    val harmless: Int,
    val undetected: Int,
    val flaggedEngines: List<VtEngineHit>,
    val categories: List<String>,
    val finalUrl: String?,
)

data class VtProgress(
    val reported: Int,
    val total: Int?,
    val completed: Boolean,
)

sealed interface VtPoll {
    data class Running(val reported: Int, val total: Int?) : VtPoll
    data class Done(val result: ServiceResult) : VtPoll
    data class Failed(val result: ServiceResult) : VtPoll
}

data class ServiceResult(
    val service: ScanService,
    val verdict: ScanVerdict,
    val flagged: Int? = null,
    val engines: Int? = null,
    val detail: String? = null,
    val scannedAt: Long? = null,
    val reportUrl: String? = null,
    val error: ScanError? = null,
    val details: VtLinkDetails? = null,
)

data class PendingAnalysis(
    val service: ScanService,
    val analysisId: String,
    val startedAt: Long,
)

data class InnerResult(
    val name: String,
    val sha256: String,
    val services: List<ServiceResult>,
) {
    val verdict: ScanVerdict get() = ScanVerdicts.combine(services)
}

data class ScanResult(
    val kind: ScanKind,
    val sha256: String?,
    val services: List<ServiceResult>,
    val checkedAt: Long,
    val pending: List<PendingAnalysis> = emptyList(),
    val inner: List<InnerResult> = emptyList(),
    val innerIncomplete: Boolean = false,
    val innerChecking: Boolean = false,
) {
    val verdict: ScanVerdict
        get() {
            var worst = ScanVerdicts.combine(services)
            for (item in inner) {
                val v = item.verdict
                if (v.rank > worst.rank) worst = v
            }
            return worst
        }

    val flaggedInner: List<InnerResult>
        get() = inner
            .filter { it.verdict == ScanVerdict.SUSPICIOUS || it.verdict == ScanVerdict.DANGEROUS }
            .sortedByDescending { it.verdict.rank }

    val isRunning: Boolean get() = pending.isNotEmpty()

    fun toJson(): String {
        val dto = ScanResultDto(
            kind = kind.name,
            sha256 = sha256,
            services = services.map { it.toDto() },
            checkedAt = checkedAt,
            pending = pending.map { p ->
                PendingAnalysisDto(
                    service = p.service.name,
                    analysisId = p.analysisId,
                    startedAt = p.startedAt,
                )
            },
            inner = inner.map { item ->
                InnerResultDto(
                    name = item.name,
                    sha256 = item.sha256,
                    services = item.services.map { it.toDto() },
                )
            },
            innerIncomplete = innerIncomplete,
        )
        return jsonCodec.encodeToString(ScanResultDto.serializer(), dto)
    }

    companion object {
        private val jsonCodec = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }

        private fun ServiceResult.toDto() = ServiceResultDto(
            service = service.name,
            verdict = verdict.name,
            flagged = flagged,
            engines = engines,
            detail = detail,
            scannedAt = scannedAt,
            reportUrl = reportUrl,
            error = error?.name,
        )

        private fun ServiceResultDto.toModel(): ServiceResult? {
            val service = try {
                ScanService.valueOf(service)
            } catch (_: Exception) {
                return null
            }
            val verdict = try {
                ScanVerdict.valueOf(verdict)
            } catch (_: Exception) {
                return null
            }
            val error = error?.let {
                try {
                    ScanError.valueOf(it)
                } catch (_: Exception) {
                    return null
                }
            }
            return ServiceResult(
                service = service,
                verdict = verdict,
                flagged = flagged,
                engines = engines,
                detail = detail,
                scannedAt = scannedAt,
                reportUrl = reportUrl,
                error = error,
            )
        }

        fun fromJson(json: String?): ScanResult? {
            if (json.isNullOrBlank()) return null
            return try {
                val dto = jsonCodec.decodeFromString(ScanResultDto.serializer(), json)
                val kind = try {
                    ScanKind.valueOf(dto.kind)
                } catch (_: Exception) {
                    return null
                }
                val validServices = dto.services.mapNotNull { it.toModel() }
                val validPending = dto.pending.mapNotNull { p ->
                    val service = try {
                        ScanService.valueOf(p.service)
                    } catch (_: Exception) {
                        return@mapNotNull null
                    }
                    PendingAnalysis(
                        service = service,
                        analysisId = p.analysisId,
                        startedAt = p.startedAt,
                    )
                }
                val validInner = dto.inner.map { item ->
                    InnerResult(
                        name = item.name,
                        sha256 = item.sha256,
                        services = item.services.mapNotNull { it.toModel() },
                    )
                }
                ScanResult(
                    kind = kind,
                    sha256 = dto.sha256,
                    services = validServices,
                    checkedAt = dto.checkedAt,
                    pending = validPending,
                    inner = validInner,
                    innerIncomplete = dto.innerIncomplete,
                    innerChecking = false,
                )
            } catch (_: Throwable) {
                null
            }
        }
    }
}

@Serializable
private data class ScanResultDto(
    val kind: String,
    val sha256: String? = null,
    val services: List<ServiceResultDto> = emptyList(),
    val checkedAt: Long,
    val pending: List<PendingAnalysisDto> = emptyList(),
    val inner: List<InnerResultDto> = emptyList(),
    val innerIncomplete: Boolean = false,
)

@Serializable
private data class InnerResultDto(
    val name: String,
    val sha256: String,
    val services: List<ServiceResultDto> = emptyList(),
)

@Serializable
private data class ServiceResultDto(
    val service: String,
    val verdict: String,
    val flagged: Int? = null,
    val engines: Int? = null,
    val detail: String? = null,
    val scannedAt: Long? = null,
    val reportUrl: String? = null,
    val error: String? = null,
)

@Serializable
private data class PendingAnalysisDto(
    val service: String,
    val analysisId: String,
    val startedAt: Long,
)

object ScanText {
    const val REMINDER = "“No flags” is not a guarantee, and “unknown” does not mean safe."

    fun engines(flagged: Int, engines: Int) = "$flagged of $engines engines flagged this"

    fun error(service: ScanService, e: ScanError): String = when (e) {
        ScanError.BAD_KEY -> "The ${service.label} key isn't valid. Check it in settings or open the ${service.label} website instead."
        ScanError.LIMIT -> "Your free ${service.label} key has reached its usage limit. Try again later or open the ${service.label} website instead."
        ScanError.OFFLINE -> "Couldn't reach ${service.label}. Check your connection."
        ScanError.TOO_BIG -> "This file is too big to upload to ${service.label}. Open the ${service.label} website instead."
        ScanError.OTHER -> "${service.label} couldn't check this right now."
    }

    const val UNKNOWN_FILE = "Not known to this service yet."
}

interface ScanClient {
    val service: ScanService
    val maxUploadBytes: Long
    suspend fun lookupFile(sha256: String): ServiceResult
    suspend fun lookupLink(url: String): ServiceResult
    suspend fun upload(fileName: String, size: Long, open: () -> InputStream): PendingAnalysis
    /** Asks the service to scan a web address it hasn't seen yet. */
    suspend fun submitLink(url: String): PendingAnalysis
    suspend fun poll(pending: PendingAnalysis, sha256: String?): ServiceResult?
}

class ScanException(val error: ScanError) : Exception(error.name)
