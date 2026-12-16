package io.github.omeg4dev.fmhy.ui.check

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.omeg4dev.fmhy.browser.LookalikeText
import io.github.omeg4dev.fmhy.browser.WarningReason
import io.github.omeg4dev.fmhy.browser.download.RedirectTraceResult
import io.github.omeg4dev.fmhy.browser.download.ScanError
import io.github.omeg4dev.fmhy.browser.download.ScanLinks
import io.github.omeg4dev.fmhy.browser.download.ScanService
import io.github.omeg4dev.fmhy.browser.download.ScanText
import io.github.omeg4dev.fmhy.browser.download.SubmitLinkDialog
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.safety.SafetyStatus
import io.github.omeg4dev.fmhy.data.safety.Verdict
import io.github.omeg4dev.fmhy.ui.common.Motion
import io.github.omeg4dev.fmhy.ui.common.rememberSaveActions

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CheckResultCard(
    state: CheckRunState,
    verdict: Verdict,
    pending: Boolean,
    sectionTitles: Map<String, String>,
    alternatives: List<Entry>,
    onOpenUrl: (String) -> Unit,
    onOpenPrivate: (String) -> Unit,
    onShowSnackbar: (String) -> Unit,
    onCheckUrl: (String) -> Unit,
    onOpenMatch: ((Entry) -> Unit)?,
    onSubmitVt: () -> Unit,
    onRescanVt: () -> Unit,
    onRetryVt: () -> Unit,
    onSetupVtKey: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val urlToOpen = verdictUrlToOpen(verdict)
    val isInvalid = verdict.status == SafetyStatus.INVALID
    var showSubmitDialog by rememberSaveable(state.input) { mutableStateOf(false) }

    val fmhyDisplay = remember(state.fmhy, verdict, sectionTitles) {
        fmhyStepDisplay(state.fmhy, verdict, sectionTitles)
    }
    val redirectDisplay = remember(state.redirects, state.deliberate, isInvalid) {
        redirectStepDisplay(state.redirects, state.deliberate, verdictInvalid = isInvalid)
    }
    val vtDisplay = remember(state.vt, state.deliberate, isInvalid) {
        vtStepDisplay(state.vt, state.deliberate, verdictInvalid = isInvalid)
    }

    val primaryMatch = verdict.matches.firstOrNull()
    val entryNote = primaryMatch?.description?.trim().orEmpty()
    val showHostButton = remember(verdict, urlToOpen) { showCheckJustHost(verdict, urlToOpen) }
    val fmhyExpandable =
        entryNote.isNotEmpty() || verdict.matches.isNotEmpty() || alternatives.isNotEmpty() || showHostButton
    val fmhyFinishedForInput =
        state.fmhy is StepState.Done && state.fmhy.value.input.trim() == state.input.trim()

    val traceResult = (state.redirects as? StepState.Done)?.value
    val redirectExpandable = traceResult != null && traceResult.hops.isNotEmpty()

    val vtDone = state.vt as? VtStepState.Done
    val vtExpandable = vtDone != null

    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .animateContentSize(Motion.standard()),
            ) {
                VerdictHero(verdict = verdict)

                if (verdict.lookalikes.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    LookalikeBlock(
                        verdict = verdict,
                        onOpenUrl = onOpenUrl,
                        onShowSnackbar = onShowSnackbar,
                    )
                }

                Spacer(Modifier.height(16.dp))

                StepRow(
                    stepId = "fmhy",
                    inputKey = state.input,
                    title = "FMHY list",
                    summary = fmhyDisplay.summary,
                    tone = fmhyDisplay.tone,
                    expandable = fmhyExpandable,
                    finishedForInput = fmhyFinishedForInput,
                ) {
                    FmhyDetails(
                        verdict = verdict,
                        entryNote = entryNote,
                        sectionTitles = sectionTitles,
                        alternatives = alternatives,
                        showHostButton = showHostButton,
                        onOpenUrl = onOpenUrl,
                        onCheckUrl = onCheckUrl,
                        onOpenMatch = onOpenMatch,
                    )
                }

                if (redirectDisplay.visible) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    StepRow(
                        stepId = "redirects",
                        inputKey = state.input,
                        title = "Redirects",
                        summary = redirectDisplay.summary,
                        tone = redirectDisplay.tone,
                        expandable = redirectExpandable,
                        finishedForInput = state.redirects is StepState.Done,
                    ) {
                        if (traceResult != null) {
                            RedirectDetails(
                                result = traceResult,
                                onCopy = { copyUrlToClipboard(context, it, onShowSnackbar) },
                                onCheckUrl = onCheckUrl,
                            )
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                StepRow(
                    stepId = "vt",
                    inputKey = state.input,
                    title = "VirusTotal",
                    summary = vtDisplay.summary,
                    tone = vtDisplay.tone,
                    expandable = vtExpandable,
                    finishedForInput = vtDone != null,
                    neutralIcon = if (state.vt is VtStepState.NoKey) {
                        Icons.Default.VpnKey
                    } else {
                        Icons.AutoMirrored.Filled.HelpOutline
                    },
                    alwaysVisibleContent = when (val vt = state.vt) {
                        VtStepState.NoKey -> ({
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilledTonalButton(onClick = onSetupVtKey) {
                                    Text("Set up key")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val target = state.vtUrl ?: verdict.normalizedUrl ?: verdict.input
                                        onOpenUrl(ScanLinks.linkReport(ScanService.VIRUSTOTAL, target))
                                    },
                                ) {
                                    Text("Open on VirusTotal")
                                }
                            }
                        })
                        is VtStepState.Unknown -> ({
                            FilledTonalButton(onClick = { showSubmitDialog = true }) {
                                Text("Submit for scan")
                            }
                        })
                        is VtStepState.Error -> ({
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                TextButton(onClick = onRetryVt) {
                                    Text("Try again")
                                }
                                if (vt.error == ScanError.BAD_KEY) {
                                    TextButton(onClick = onSetupVtKey) {
                                        Text("Set up key")
                                    }
                                }
                            }
                        })
                        else -> null
                    },
                ) {
                    if (vtDone != null) {
                        VtDetails(vtDone)
                    }
                }

                Spacer(Modifier.height(16.dp))

                CardActions(
                    state = state,
                    verdict = verdict,
                    urlToOpen = urlToOpen,
                    sectionTitles = sectionTitles,
                    onOpenUrl = onOpenUrl,
                    onOpenPrivate = onOpenPrivate,
                    onShowSnackbar = onShowSnackbar,
                    onRescanVt = onRescanVt,
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = checkResultFooter(state.vt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            if (pending) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .align(Alignment.TopCenter),
                )
            }
        }
    }

    if (showSubmitDialog) {
        SubmitLinkDialog(
            service = ScanService.VIRUSTOTAL,
            subject = "this link",
            onSubmit = onSubmitVt,
            onDismiss = { showSubmitDialog = false },
        )
    }
}

@Composable
private fun StepRow(
    stepId: String,
    inputKey: String,
    title: String,
    summary: String,
    tone: StepTone,
    expandable: Boolean,
    finishedForInput: Boolean,
    neutralIcon: ImageVector = Icons.AutoMirrored.Filled.HelpOutline,
    alwaysVisibleContent: (@Composable () -> Unit)? = null,
    details: (@Composable () -> Unit)? = null,
) {
    var userToggled by rememberSaveable(inputKey, stepId, "toggled") { mutableStateOf(false) }
    var expanded by rememberSaveable(inputKey, stepId, "expanded") {
        mutableStateOf(
            expandable && finishedForInput && (tone == StepTone.WARN || tone == StepTone.DANGER),
        )
    }
    LaunchedEffect(tone, expandable, finishedForInput) {
        if (expandable && finishedForInput && !userToggled && (tone == StepTone.WARN || tone == StepTone.DANGER)) {
            expanded = true
        }
    }

    val desc = "$title: $summary"
    val rowModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .semantics(mergeDescendants = true) {
            contentDescription = desc
            if (expandable) {
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
        }
        .then(
            if (expandable) {
                Modifier.clickable {
                    userToggled = true
                    expanded = !expanded
                }
            } else {
                Modifier
            },
        )
        .padding(horizontal = 0.dp, vertical = 10.dp)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = rowModifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepLeadingSlot(tone = tone, neutralIcon = neutralIcon)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (expandable) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (alwaysVisibleContent != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 36.dp, bottom = 12.dp),
            ) {
                alwaysVisibleContent()
            }
        }

        if (details != null) {
            AnimatedVisibility(
                visible = expandable && expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 36.dp, bottom = 12.dp),
                ) {
                    details()
                }
            }
        }
    }
}

@Composable
private fun StepLeadingSlot(
    tone: StepTone,
    neutralIcon: ImageVector,
) {
    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (tone) {
            StepTone.RUNNING -> CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
            )
            StepTone.OK -> Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            StepTone.WARN -> Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = WarningOrange,
                modifier = Modifier.size(24.dp),
            )
            StepTone.DANGER -> Icon(
                imageVector = Icons.Default.Dangerous,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(24.dp),
            )
            StepTone.NEUTRAL -> Icon(
                imageVector = neutralIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(24.dp),
            )
            StepTone.IDLE -> Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant, CircleShape),
            )
        }
    }
}

@Composable
private fun FmhyDetails(
    verdict: Verdict,
    entryNote: String,
    sectionTitles: Map<String, String>,
    alternatives: List<Entry>,
    showHostButton: Boolean,
    onOpenUrl: (String) -> Unit,
    onCheckUrl: (String) -> Unit,
    onOpenMatch: ((Entry) -> Unit)?,
) {
    val hasNote = entryNote.isNotEmpty()
    val hasMatches = verdict.matches.isNotEmpty()
    val hasAlternatives = alternatives.isNotEmpty()
    val targetHost = verdict.host

    Column(modifier = Modifier.fillMaxWidth()) {
        if (hasNote) {
            Text(
                text = entryNote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (hasMatches) {
            if (hasNote) Spacer(Modifier.height(12.dp))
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

        if (hasAlternatives) {
            if (hasNote || hasMatches) Spacer(Modifier.height(12.dp))
            Text(
                text = "Alternatives",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                alternatives.take(5).forEach { alt ->
                    MatchRow(
                        entry = alt,
                        sectionTitle = sectionTitles[alt.sectionId],
                        onClick = { onOpenMatch?.invoke(alt) ?: onOpenUrl(alt.url) },
                    )
                }
            }
        }

        if (showHostButton && !targetHost.isNullOrBlank()) {
            if (hasNote || hasMatches || hasAlternatives) Spacer(Modifier.height(8.dp))
            TextButton(onClick = { onCheckUrl(targetHost) }) {
                Text("Check just $targetHost")
            }
        }
    }
}

@Composable
private fun RedirectDetails(
    result: RedirectTraceResult,
    onCopy: (String) -> Unit,
    onCheckUrl: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            result.hops.forEach { hop ->
                val sharedHost = result.hops.count { it.host == hop.host } > 1
                val hopLabel = if (sharedHost) "${hop.url.substringBefore("://")}://${hop.host}" else hop.host
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val (hopIcon, hopTint) = verdictIconAndTint(hop.status ?: SafetyStatus.NO_DATA)
                        Icon(
                            imageVector = hopIcon,
                            contentDescription = null,
                            tint = hopTint,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = hopLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (hop.code != null) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = hop.code.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                    if (hop.flag != null) {
                        val flagColor = if (hop.flag.reason == WarningReason.UNSAFE) {
                            MaterialTheme.colorScheme.error
                        } else {
                            WarningOrange
                        }
                        Text(
                            text = hopFlagLabel(hop.flag.reason, LookalikeText.hostOf(hop.flag.lookalikes)),
                            style = MaterialTheme.typography.labelSmall,
                            color = flagColor,
                            modifier = Modifier.padding(start = 24.dp),
                        )
                    }
                    if (hop.insecure) {
                        Text(
                            text = "Switches to an insecure connection",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningOrange,
                            modifier = Modifier.padding(start = 24.dp),
                        )
                    }
                }
            }
        }

        val finalUrl = result.finalUrl
        if (finalUrl != null && result.redirectCount > 0) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Final address",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = finalUrl,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onCopy(finalUrl) }) {
                    Text("Copy")
                }
                TextButton(onClick = { onCheckUrl(finalUrl) }) {
                    Text("Check this address")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VtDetails(vtDone: VtStepState.Done) {
    val details = vtDone.result.details
    val hits = details?.flaggedEngines.orEmpty()
    val categories = details?.categories.orEmpty()

    Column(modifier = Modifier.fillMaxWidth()) {
        if (hits.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                hits.forEach { hit ->
                    val hitColor = if (hit.category == "malicious") {
                        MaterialTheme.colorScheme.error
                    } else {
                        WarningOrange
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = hit.engine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = hit.result ?: hit.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = hitColor,
                        )
                    }
                }
            }
        } else {
            Text(
                text = "No engine flagged this link.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (categories.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Categories",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = categories.joinToString(" \u00b7 "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = ScanText.REMINDER,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardActions(
    state: CheckRunState,
    verdict: Verdict,
    urlToOpen: String,
    sectionTitles: Map<String, String>,
    onOpenUrl: (String) -> Unit,
    onOpenPrivate: (String) -> Unit,
    onShowSnackbar: (String) -> Unit,
    onRescanVt: () -> Unit,
) {
    val context = LocalContext.current
    val saveActions = rememberSaveActions(onShowSnackbar = onShowSnackbar)
    val primaryMatch = verdict.matches.firstOrNull()
    val canSave = (verdict.status == SafetyStatus.STARRED || verdict.status == SafetyStatus.LISTED) &&
        primaryMatch != null

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (verdict.status != SafetyStatus.INVALID) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(onClick = { onOpenUrl(urlToOpen) }, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Open", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(onClick = { onOpenPrivate(urlToOpen) }, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Private tab", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActionButton(
                icon = Icons.Default.Share,
                label = "Share",
                onClick = {
                    val crumb = primaryMatch?.let { matchBreadcrumb(sectionTitles[it.sectionId], it.headingPath) }.orEmpty()
                    val shareText = CheckShareText.build(
                        url = urlToOpen,
                        fmhyTitle = verdictTitle(verdict.status),
                        crumb = crumb,
                        vt = (state.vt as? VtStepState.Done)?.result,
                        finalUrl = (state.redirects as? StepState.Done)?.value?.finalUrl,
                    )
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    val chooser = Intent.createChooser(sendIntent, "Share result").apply {
                        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    try {
                        context.startActivity(chooser)
                    } catch (_: Exception) {
                        onShowSnackbar("No app to share with")
                    }
                },
                modifier = Modifier.weight(1f),
            )
            if (canSave) {
                val isSaved = saveActions.isSaved(primaryMatch)
                ActionButton(
                    icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    label = if (isSaved) "Saved" else "Save",
                    onClick = { saveActions.toggle(primaryMatch) },
                    modifier = Modifier.weight(1f),
                )
            }
            ActionButton(
                icon = Icons.Default.ContentCopy,
                label = "Copy",
                onClick = { copyUrlToClipboard(context, urlToOpen, onShowSnackbar) },
                modifier = Modifier.weight(1f),
            )
        }

        val showReport = state.vtUrl != null || state.vt is VtStepState.NoKey
        val showRescan = state.vt is VtStepState.Done || state.vt is VtStepState.Error
        if (showReport || showRescan) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showReport) {
                    ActionButton(
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        label = "VirusTotal report",
                        onClick = { onOpenUrl(vtReportUrl(state, verdict)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (showRescan) {
                    ActionButton(
                        icon = Icons.Default.Refresh,
                        label = "Rescan",
                        onClick = onRescanVt,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Secondary action: outlined, chip-shaped, stretched to share its row; content stays centred. */
@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun copyUrlToClipboard(
    context: Context,
    url: String,
    onShowSnackbar: (String) -> Unit,
) {
    try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = ClipData.newPlainText("URL", url)
        clipboard?.setPrimaryClip(clip)
        onShowSnackbar("Copied to clipboard")
    } catch (_: Exception) {}
}
