package io.github.omeg4dev.fmhy.ui.check

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.safety.SafetyStatus
import io.github.omeg4dev.fmhy.data.safety.Verdict
import io.github.omeg4dev.fmhy.ui.common.Motion

@Composable
fun VerdictCard(
    verdict: Verdict,
    modifier: Modifier = Modifier,
    onOpenUrl: (String) -> Unit,
    onCopy: (() -> Unit)? = null,
    onOpenInFmhy: (() -> Unit)? = null,
    onShowSnackbar: (String) -> Unit = {},
    onCheckHost: ((String) -> Unit)? = null,
    /** Section id -> title, for the "Section › heading" breadcrumb of each match. */
    sectionTitles: Map<String, String> = emptyMap(),
    /** Tap on a match: jump to its place in the lists. Null opens the entry's link instead. */
    onOpenMatch: ((Entry) -> Unit)? = null,
    /** A (new) check is running or pending: slim progress bar on top, content stays visible. */
    checking: Boolean = false,
) {
    val context = LocalContext.current
    val urlToOpen = verdictUrlToOpen(verdict)
    val canCheckHost = onCheckHost != null && remember(verdict, urlToOpen) { showCheckJustHost(verdict, urlToOpen) }

    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
                    .animateContentSize(Motion.standard())
            ) {
                VerdictHero(verdict = verdict)

                // Lookalikes warning block (for NO_DATA and DOMAIN_LISTED)
                if (verdict.lookalikes.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    LookalikeBlock(
                        verdict = verdict,
                        onOpenUrl = onOpenUrl,
                        onShowSnackbar = onShowSnackbar,
                    )
                }

                // Matched entries: name, Section > heading breadcrumb, star
                if (verdict.matches.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    val headerText = if (verdict.status == SafetyStatus.DOMAIN_LISTED) {
                        "Listed pages on this domain"
                    } else {
                        "Found on FMHY"
                    }
                    Text(
                        text = headerText,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(8.dp))

                    var showAllMatches by remember(verdict.input) { mutableStateOf(false) }
                    val displayedMatches = if (showAllMatches) verdict.matches else verdict.matches.take(5)

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        displayedMatches.forEach { matchEntry ->
                            MatchRow(
                                entry = matchEntry,
                                sectionTitle = sectionTitles[matchEntry.sectionId],
                                onClick = { onOpenMatch?.invoke(matchEntry) ?: onOpenUrl(matchEntry.url) },
                            )
                        }
                    }

                    if (verdict.matches.size > 5 && !showAllMatches) {
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = { showAllMatches = true }) {
                            Text("Show all ${verdict.matches.size}")
                        }
                    }
                }

                // "Check just <host>" button if a path was given on NO_DATA or DOMAIN_LISTED
                val targetHost = verdict.host
                if (canCheckHost && !targetHost.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { onCheckHost(targetHost) }) {
                        Text("Check just $targetHost")
                    }
                }

                // Buttons: Open and Copy (and optional Open in FMHY)
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (verdict.status != SafetyStatus.INVALID) {
                        Button(onClick = { onOpenUrl(urlToOpen) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Open")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (onCopy != null) {
                                onCopy()
                            } else {
                                try {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clip = ClipData.newPlainText("URL", urlToOpen)
                                    clipboard?.setPrimaryClip(clip)
                                    onShowSnackbar("Copied to clipboard")
                                } catch (_: Exception) {}
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Copy")
                    }

                    if (onOpenInFmhy != null) {
                        FilledTonalButton(onClick = onOpenInFmhy) {
                            Text("Open in FMHY")
                        }
                    }
                }

                // Footer text
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Based on FMHY's lists and FMHY SafeGuard",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            if (checking) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp).align(Alignment.TopCenter),
                )
            }
        }
    }
}
