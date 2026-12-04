package io.github.omeg4dev.fmhy.browser.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class CheckChipTone { OK, WARN, DANGER, NEUTRAL, RUNNING }
enum class CheckChipIcon { SHIELD_CHECK, WARNING, SHIELD_X, SHIELD_UNKNOWN, SPINNER, CLOUD_OFF }
enum class CheckChipAction { SHOW_RESULT, UPLOAD, TOO_BIG, RETRY, OPEN_REPORT }

data class CheckChip(
    val service: ScanService?,
    val icon: CheckChipIcon,
    val tone: CheckChipTone,
    val text: String,          // what the chip says after the service name (or the whole label when service == null)
    val action: CheckChipAction,
)

object CheckChips {
    fun build(
        result: ScanResult,
        readyServices: List<ScanService>,
    ): List<CheckChip> = listOf(buildCombined(result, readyServices))

    private fun buildCombined(
        result: ScanResult,
        readyServices: List<ScanService>,
    ): CheckChip {
        val verdict = result.verdict

        // 1. Worst verdict DANGEROUS or SUSPICIOUS (outer or inner) wins even if another service is pending.
        if (verdict == ScanVerdict.DANGEROUS || verdict == ScanVerdict.SUSPICIOUS) {
            val (icon, tone) = when (verdict) {
                ScanVerdict.DANGEROUS -> CheckChipIcon.SHIELD_X to CheckChipTone.DANGER
                ScanVerdict.SUSPICIOUS -> CheckChipIcon.WARNING to CheckChipTone.WARN
                else -> CheckChipIcon.WARNING to CheckChipTone.WARN
            }
            val outerVerdict = ScanVerdicts.combine(result.services)
            val text = if (outerVerdict != verdict && result.flaggedInner.any { it.verdict == verdict }) {
                "${verdict.label} · inner file"
            } else {
                joinWithCounts(verdict.label, result.services)
            }
            return CheckChip(
                service = null,
                icon = icon,
                tone = tone,
                text = text,
                action = CheckChipAction.SHOW_RESULT,
            )
        }

        // 2a. Analysis pending only at services without a key: the app doesn't poll them, so name the service and
        //     open its report page, where the analysis can still be followed.
        val waitingFor = result.pending.map { it.service }.distinct()
        if (waitingFor.isNotEmpty() && waitingFor.none { it in readyServices } && result.sha256 != null) {
            return CheckChip(
                service = waitingFor.first(),
                icon = CheckChipIcon.SPINNER,
                tone = CheckChipTone.RUNNING,
                text = "Analysis running",
                action = CheckChipAction.OPEN_REPORT,
            )
        }

        // 2. Pending upload analysis or inner archive scan running.
        if (result.pending.isNotEmpty() || result.innerChecking) {
            val text = if (result.pending.isEmpty() && result.innerChecking) {
                "Checking inside"
            } else {
                "Analysis running"
            }
            return CheckChip(
                service = null,
                icon = CheckChipIcon.SPINNER,
                tone = CheckChipTone.RUNNING,
                text = text,
                action = CheckChipAction.SHOW_RESULT,
            )
        }

        // 3. No flags.
        if (verdict == ScanVerdict.NO_FLAGS) {
            return CheckChip(
                service = null,
                icon = CheckChipIcon.SHIELD_CHECK,
                tone = CheckChipTone.OK,
                text = joinWithCounts("No flags", result.services),
                action = CheckChipAction.SHOW_RESULT,
            )
        }

        // 4. All UNKNOWN: surface errors first, otherwise offer upload or plain Unknown.
        val errors = result.services.mapNotNull { it.error }
        if (errors.isNotEmpty()) {
            return if (errors.any { it == ScanError.OFFLINE || it == ScanError.OTHER }) {
                CheckChip(
                    service = null,
                    icon = CheckChipIcon.CLOUD_OFF,
                    tone = CheckChipTone.NEUTRAL,
                    text = "Retry",
                    action = CheckChipAction.RETRY,
                )
            } else {
                val text = when (errors.first()) {
                    ScanError.BAD_KEY -> "Key problem"
                    ScanError.LIMIT -> "Limit reached"
                    ScanError.TOO_BIG -> "Too big"
                    ScanError.OFFLINE, ScanError.OTHER -> "Retry"
                }
                CheckChip(
                    service = null,
                    icon = CheckChipIcon.CLOUD_OFF,
                    tone = CheckChipTone.NEUTRAL,
                    text = text,
                    action = CheckChipAction.SHOW_RESULT,
                )
            }
        }

        val canUpload = CheckPolicy.uploadService(
            check = result,
            readyServices = readyServices,
            checking = false,
            riskyOrUnlisted = false,
        ) != null
        return if (canUpload) {
            CheckChip(
                service = null,
                icon = CheckChipIcon.SHIELD_UNKNOWN,
                tone = CheckChipTone.NEUTRAL,
                text = "Unknown · Upload",
                action = CheckChipAction.UPLOAD,
            )
        } else {
            CheckChip(
                service = null,
                icon = CheckChipIcon.SHIELD_UNKNOWN,
                tone = CheckChipTone.NEUTRAL,
                text = "Unknown",
                action = CheckChipAction.SHOW_RESULT,
            )
        }
    }

    private fun joinWithCounts(prefix: String, services: List<ServiceResult>): String {
        val parts = services
            .filter { it.error == null && it.verdict != ScanVerdict.UNKNOWN }
            .map { s ->
                val shortName = when (s.service) {
                    ScanService.VIRUSTOTAL -> "VT"
                    ScanService.HYBRID_ANALYSIS -> "HA"
                }
                val detail = if (s.flagged != null && s.engines != null && s.engines > 0) {
                    "${s.flagged}/${s.engines}"
                } else {
                    s.verdict.label.lowercase()
                }
                "$shortName $detail"
            }
        return if (parts.isEmpty()) prefix else "$prefix · ${parts.joinToString(" · ")}"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheckChipRow(
    chips: List<CheckChip>,
    onClick: (CheckChip) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Chips are a dense row: drop the 48 dp touch-target padding that would stretch the wrap gap.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        BoxWithConstraints(modifier = modifier) {
            val maxChipWidth = maxWidth
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (chip in chips) {
                    CheckChipItem(
                        chip = chip,
                        onClick = { onClick(chip) },
                        maxWidth = maxChipWidth,
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckChipItem(
    chip: CheckChip,
    onClick: () -> Unit,
    maxWidth: Dp,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val (containerColor, contentColor) = chipColors(chip.tone, isDark, MaterialTheme.colorScheme)

    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        onClick = onClick,
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .widthIn(max = maxWidth),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (chip.icon) {
                CheckChipIcon.SHIELD_CHECK -> Icon(
                    imageVector = Icons.Filled.GppGood,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
                CheckChipIcon.WARNING -> Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
                CheckChipIcon.SHIELD_X -> Icon(
                    imageVector = Icons.Filled.GppBad,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
                CheckChipIcon.SHIELD_UNKNOWN -> Icon(
                    imageVector = Icons.Filled.GppMaybe,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
                CheckChipIcon.CLOUD_OFF -> Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
                CheckChipIcon.SPINNER -> CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = contentColor,
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = chip.service?.let { "${it.label} · ${chip.text}" } ?: chip.text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

internal fun chipColors(tone: CheckChipTone, isDark: Boolean, colorScheme: ColorScheme): Pair<Color, Color> {
    return when (tone) {
        CheckChipTone.OK -> if (isDark) {
            Color(0xFF1D3B26) to Color(0xFF9BE0AC)
        } else {
            Color(0xFFDDF3E0) to Color(0xFF14532D)
        }
        CheckChipTone.WARN -> if (isDark) {
            Color(0xFF46330C) to Color(0xFFFFD27A)
        } else {
            Color(0xFFFFEFCC) to Color(0xFF6B4300)
        }
        CheckChipTone.DANGER -> if (isDark) {
            Color(0xFF5A1E1A) to Color(0xFFFFB4AB)
        } else {
            Color(0xFFFCDEDB) to Color(0xFF8C1A12)
        }
        CheckChipTone.RUNNING -> if (isDark) {
            Color(0xFF1B3556) to Color(0xFFA9CCFF)
        } else {
            Color(0xFFDBEAFE) to Color(0xFF0B4A8F)
        }
        CheckChipTone.NEUTRAL -> {
            colorScheme.surfaceVariant to colorScheme.onSurfaceVariant
        }
    }
}
