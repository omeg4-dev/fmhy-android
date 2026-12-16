package io.github.omeg4dev.fmhy.browser.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ScanResultView(
    result: ScanResult,
    onOpenReport: (String) -> Unit,
    modifier: Modifier = Modifier,
    isLink: Boolean = false,
    /** False when a surrounding card already shows the verdict title (download dialog notice). */
    showTitle: Boolean = true,
) {
    val titleText = if (isLink) {
        CheckUiText.linkVerdictTitle(result.verdict)
    } else {
        CheckUiText.verdictTitle(result.verdict)
    }

    val (titleColor, icon) = when (result.verdict) {
        ScanVerdict.DANGEROUS -> MaterialTheme.colorScheme.error to Icons.Default.Warning
        ScanVerdict.SUSPICIOUS -> MaterialTheme.colorScheme.tertiary to Icons.Default.Warning
        ScanVerdict.NO_FLAGS -> MaterialTheme.colorScheme.onSurface to Icons.Default.CheckCircle
        ScanVerdict.UNKNOWN -> MaterialTheme.colorScheme.onSurface to Icons.AutoMirrored.Filled.HelpOutline
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Title line
        if (showTitle) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = titleColor,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                )
            }
        }

        // When running
        if (result.isRunning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                text = CheckUiText.ANALYSIS_RUNNING,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        // One block per ServiceResult
        for (serviceResult in result.services) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = serviceResult.service.label,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = CheckUiText.serviceLine(serviceResult),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (serviceResult.scannedAt != null) {
                    val dateStr = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
                        .format(Instant.ofEpochMilli(serviceResult.scannedAt).atZone(ZoneId.systemDefault()))
                    Text(
                        text = "Scanned $dateStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (serviceResult.reportUrl != null) {
                    TextButton(
                        onClick = { onOpenReport(serviceResult.reportUrl) },
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Text("Full report")
                    }
                }
            }
        }

        // Inner archive files section
        if (result.inner.isNotEmpty() || result.innerChecking) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Inside the archive",
                    style = MaterialTheme.typography.labelLarge,
                )
                val count = result.inner.size
                val baseSummary = "Checked $count ${if (count == 1) "file" else "files"}"
                val summary = if (result.innerIncomplete) {
                    "$baseSummary · some files were too big or too many to check"
                } else {
                    baseSummary
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (result.innerChecking) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                val sortedInner = result.inner.sortedByDescending { it.verdict.rank }
                for (inner in sortedInner.take(10)) {
                    val innerColor = when (inner.verdict) {
                        ScanVerdict.DANGEROUS -> MaterialTheme.colorScheme.error
                        ScanVerdict.SUSPICIOUS -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = inner.name,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = inner.verdict.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = innerColor,
                        )
                    }
                }
                if (sortedInner.size > 10) {
                    Text(
                        text = "+${sortedInner.size - 10} more",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Last line always
        Text(
            text = ScanText.REMINDER,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
