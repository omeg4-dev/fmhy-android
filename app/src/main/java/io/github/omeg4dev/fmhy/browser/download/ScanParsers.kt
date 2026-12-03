package io.github.omeg4dev.fmhy.browser.download

import java.time.OffsetDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.longOrNull

object ScanParsers {
    private val json = Json { ignoreUnknownKeys = true }

    fun errorFor(httpCode: Int): ScanError? = when (httpCode) {
        401, 403 -> ScanError.BAD_KEY
        429, 204 -> ScanError.LIMIT
        413 -> ScanError.TOO_BIG
        404 -> null
        in 200..299 -> null
        else -> ScanError.OTHER
    }

    fun vtReport(body: String, reportUrl: String): ServiceResult? {
        return try {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val data = root["data"] as? JsonObject ?: return null
            val attributes = data["attributes"] as? JsonObject ?: return null
            val stats = attributes["last_analysis_stats"] as? JsonObject ?: return null

            val lastAnalysisDateSec = (attributes["last_analysis_date"] as? JsonPrimitive)?.longOrNull
            val scannedAt = lastAnalysisDateSec?.let { it * 1000L }
            val results = attributes["last_analysis_results"] as? JsonObject
            val categories = parseVtCategories(attributes["categories"] as? JsonObject)
            val finalUrl = (attributes["last_final_url"] as? JsonPrimitive)?.contentOrNull

            buildVtResult(
                stats = stats,
                results = results,
                categories = categories,
                finalUrl = finalUrl,
                scannedAt = scannedAt,
                reportUrl = reportUrl,
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun vtAnalysisId(body: String): String? {
        return try {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val data = root["data"] as? JsonObject ?: return null
            (data["id"] as? JsonPrimitive)?.contentOrNull
        } catch (_: Throwable) {
            null
        }
    }

    fun vtUploadUrl(body: String): String? {
        return try {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            (root["data"] as? JsonPrimitive)?.contentOrNull
        } catch (_: Throwable) {
            null
        }
    }

    fun vtAnalysis(body: String, reportUrl: String): ServiceResult? {
        return try {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val data = root["data"] as? JsonObject ?: return null
            val attributes = data["attributes"] as? JsonObject ?: return null
            val status = (attributes["status"] as? JsonPrimitive)?.contentOrNull
            if (status != "completed") return null

            val stats = attributes["stats"] as? JsonObject ?: return null
            val dateSec = (attributes["date"] as? JsonPrimitive)?.longOrNull
            val scannedAt = dateSec?.let { it * 1000L }
            val results = attributes["results"] as? JsonObject

            buildVtResult(
                stats = stats,
                results = results,
                categories = emptyList(),
                finalUrl = null,
                scannedAt = scannedAt,
                reportUrl = reportUrl,
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun vtAnalysisProgress(body: String): VtProgress? {
        return try {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val data = root["data"] as? JsonObject ?: return null
            val attributes = data["attributes"] as? JsonObject ?: return null
            val stats = attributes["stats"] as? JsonObject
            val reported = stats?.values?.sumOf { (it as? JsonPrimitive)?.intOrNull ?: 0 } ?: 0
            val results = attributes["results"] as? JsonObject
            val total = results?.size?.takeIf { it > 0 }
            val completed = (attributes["status"] as? JsonPrimitive)?.contentOrNull == "completed"
            VtProgress(reported = reported, total = total, completed = completed)
        } catch (_: Throwable) {
            null
        }
    }

    private fun buildVtResult(
        stats: JsonObject,
        results: JsonObject?,
        categories: List<String>,
        finalUrl: String?,
        scannedAt: Long?,
        reportUrl: String,
    ): ServiceResult {
        val malicious = (stats["malicious"] as? JsonPrimitive)?.intOrNull ?: 0
        val suspicious = (stats["suspicious"] as? JsonPrimitive)?.intOrNull ?: 0
        val undetected = (stats["undetected"] as? JsonPrimitive)?.intOrNull ?: 0
        val harmless = (stats["harmless"] as? JsonPrimitive)?.intOrNull ?: 0

        val engines = malicious + suspicious + undetected + harmless
        val flagged = malicious + suspicious
        val verdict = ScanVerdicts.fromCounts(malicious, suspicious, engines)
        val details = VtLinkDetails(
            malicious = malicious,
            suspicious = suspicious,
            harmless = harmless,
            undetected = undetected,
            flaggedEngines = parseVtEngineHits(results),
            categories = categories,
            finalUrl = finalUrl,
        )

        return ServiceResult(
            service = ScanService.VIRUSTOTAL,
            verdict = verdict,
            flagged = flagged,
            engines = engines,
            detail = null,
            scannedAt = scannedAt,
            reportUrl = reportUrl,
            error = null,
            details = details,
        )
    }

    private fun parseVtEngineHits(results: JsonObject?): List<VtEngineHit> {
        if (results == null) return emptyList()
        return results.entries.mapNotNull { (key, value) ->
            val entry = value as? JsonObject ?: return@mapNotNull null
            val rawCat = (entry["category"] as? JsonPrimitive)?.contentOrNull?.lowercase()?.trim()
            val category = when (rawCat) {
                "malicious", "suspicious" -> rawCat
                else -> return@mapNotNull null
            }
            val engine = (entry["engine_name"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: key
            val result = (entry["result"] as? JsonPrimitive)?.contentOrNull
            VtEngineHit(engine = engine, category = category, result = result)
        }.sortedWith(
            compareBy<VtEngineHit> { if (it.category == "malicious") 0 else 1 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.engine },
        )
    }

    private fun parseVtCategories(categoriesObj: JsonObject?): List<String> {
        if (categoriesObj == null) return emptyList()
        return categoriesObj.values
            .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    fun haOverview(body: String, reportUrl: String): ServiceResult? {
        return try {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val rawVerdict = (root["verdict"] as? JsonPrimitive)?.contentOrNull
            val verdict = ScanVerdicts.fromHybridVerdict(rawVerdict)

            val threatScore = (root["threat_score"] as? JsonPrimitive)?.intOrNull
            val detail = threatScore?.let { "Threat score $it of 100" }

            val rawDate = (root["last_multi_scan"] as? JsonPrimitive)?.contentOrNull
                ?: (root["analysis_start_time"] as? JsonPrimitive)?.contentOrNull
            val scannedAt = rawDate?.let { dateStr ->
                try {
                    OffsetDateTime.parse(dateStr).toInstant().toEpochMilli()
                } catch (_: Throwable) {
                    null
                }
            }

            ServiceResult(
                service = ScanService.HYBRID_ANALYSIS,
                verdict = verdict,
                flagged = null,
                engines = null,
                detail = detail,
                scannedAt = scannedAt,
                reportUrl = reportUrl,
                error = null,
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun haQuickScanId(body: String): String? {
        return try {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            (root["id"] as? JsonPrimitive)?.contentOrNull
        } catch (_: Throwable) {
            null
        }
    }

    fun haQuickScan(body: String, reportUrl: String): ServiceResult? {
        return try {
            val root = json.parseToJsonElement(body) as? JsonObject ?: return null
            val finished = (root["finished"] as? JsonPrimitive)?.booleanOrNull ?: false
            if (!finished) return null

            val scanners = root["scanners"]?.jsonArray ?: return null

            var malicious = 0
            var suspicious = 0
            var engines = 0

            for (elem in scanners) {
                val scannerObj = elem as? JsonObject ?: continue
                val status = (scannerObj["status"] as? JsonPrimitive)?.contentOrNull?.lowercase()?.trim() ?: continue
                when (status) {
                    "malicious" -> {
                        malicious++
                        engines++
                    }
                    "suspicious" -> {
                        suspicious++
                        engines++
                    }
                    "clean", "no-classification" -> {
                        engines++
                    }
                }
            }

            val flagged = malicious + suspicious
            val verdict = ScanVerdicts.fromCounts(malicious, suspicious, engines)

            ServiceResult(
                service = ScanService.HYBRID_ANALYSIS,
                verdict = verdict,
                flagged = flagged,
                engines = engines,
                detail = null,
                scannedAt = null,
                reportUrl = reportUrl,
                error = null,
            )
        } catch (_: Throwable) {
            null
        }
    }
}
