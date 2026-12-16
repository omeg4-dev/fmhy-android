package io.github.omeg4dev.fmhy.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.omeg4dev.fmhy.browser.download.CheckPolicy
import io.github.omeg4dev.fmhy.browser.download.CheckSlot
import io.github.omeg4dev.fmhy.browser.download.CheckUiText
import io.github.omeg4dev.fmhy.browser.download.DownloadDialogModel
import io.github.omeg4dev.fmhy.browser.download.DownloadOffer
import io.github.omeg4dev.fmhy.browser.download.DownloadOfferText
import io.github.omeg4dev.fmhy.browser.download.DownloadSourceText
import io.github.omeg4dev.fmhy.browser.download.NoticeTone
import io.github.omeg4dev.fmhy.browser.download.ScanError
import io.github.omeg4dev.fmhy.browser.download.ScanLinks
import io.github.omeg4dev.fmhy.browser.download.ScanResult
import io.github.omeg4dev.fmhy.browser.download.ScanResultView
import io.github.omeg4dev.fmhy.browser.download.ScanService
import io.github.omeg4dev.fmhy.browser.download.ScanText
import io.github.omeg4dev.fmhy.browser.download.ScanVerdict
import io.github.omeg4dev.fmhy.browser.download.SourceKind
import io.github.omeg4dev.fmhy.browser.download.SubmitLinkDialog
import io.github.omeg4dev.fmhy.browser.download.UnresolvedAction
import io.github.omeg4dev.fmhy.theme.CalloutColors
import io.github.omeg4dev.fmhy.theme.CalloutStyle
import io.github.omeg4dev.fmhy.theme.LocalCalloutColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadDialog(
    offer: DownloadOffer,
    onConfirm: (allowMobile: Boolean) -> Unit,
    onCancel: () -> Unit,
    checkServices: List<ScanService> = emptyList(),
    readyServices: List<ScanService> = emptyList(),
    onCheckLink: suspend (url: String) -> ScanResult = { error("Not supported") },
    onSubmitLink: suspend (url: String, service: ScanService) -> ScanResult = { _, _ -> error("Not supported") },
    onOpenUrl: (String) -> Unit = {},
    onShowInSection: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var riskStep by remember(offer) { mutableStateOf(false) }
    var chosenAllowMobile by remember(offer) { mutableStateOf(false) }
    var linkCheckResult by remember(offer) { mutableStateOf<ScanResult?>(null) }
    var checkingLink by remember(offer) { mutableStateOf(false) }
    var showSendNoteInline by remember(offer) { mutableStateOf(false) }
    var submittingLink by remember(offer) { mutableStateOf(false) }
    var askSubmitService by remember(offer) { mutableStateOf<ScanService?>(null) }

    askSubmitService?.let { service ->
        SubmitLinkDialog(
            service = service,
            subject = "this link",
            onSubmit = {
                val before = linkCheckResult
                submittingLink = true
                scope.launch {
                    try {
                        val update = onSubmitLink(offer.url, service)
                        linkCheckResult = if (before != null) CheckPolicy.replaceService(before, update, service) else update
                    } catch (_: Exception) {
                    } finally {
                        submittingLink = false
                    }
                }
            },
            onDismiss = { askSubmitService = null },
        )
    }

    if (!riskStep) {
        val callouts = LocalCalloutColors.current
        var sourceExpanded by rememberSaveable(offer.url) { mutableStateOf(false) }
        var resultExpanded by rememberSaveable(offer.url) { mutableStateOf(false) }
        val slot = DownloadDialogModel.checkSlot(
            checkServices = checkServices,
            readyServices = readyServices,
            result = linkCheckResult,
            checking = checkingLink,
            submitting = submittingLink,
            sendNote = showSendNoteInline,
            emphasize = offer.emphasizeLinkCheck,
        )
        val isDangerousLink = linkCheckResult?.verdict == ScanVerdict.DANGEROUS

        fun handleConfirm(allowMobile: Boolean) {
            if (offer.isRisky) {
                chosenAllowMobile = allowMobile
                riskStep = true
            } else {
                onConfirm(allowMobile)
            }
        }

        Dialog(
            onDismissRequest = onCancel,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            // The window fills the screen, so expanding a notice re-lays out content only and never
            // resizes the dialog window (a window relayout on every animation frame made it stutter).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCancel,
                    ),
                contentAlignment = Alignment.Center,
            ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 24.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .semantics { paneTitle = "Download file" },
            ) {
                Column(
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DownloadHeader(offer = offer)
                        Spacer(modifier = Modifier.height(4.dp))

                        val sourceStatus = offer.sourceStatus
                        if (sourceStatus != null) {
                            val style = callouts.forTone(DownloadDialogModel.sourceTone(sourceStatus.kind))
                            val siteBarKind = when (sourceStatus.kind) {
                                SourceKind.STARRED -> SiteBarKind.STARRED
                                SourceKind.LISTED -> SiteBarKind.LISTED
                                SourceKind.NOT_LISTED -> SiteBarKind.NOT_ON_FMHY
                                SourceKind.UNSAFE,
                                SourceKind.LOOKALIKE -> SiteBarKind.UNSAFE
                            }
                            val title = DownloadSourceText.title(sourceStatus.kind, sourceStatus.lookalikeOf) +
                                if (sourceStatus.isMirror) DownloadSourceText.mirrorSuffix else ""
                            val sectionId = DownloadDialogModel.showInSectionId(sourceStatus)

                            NoticeCard(
                                style = style,
                                icon = statusGlyphVector(statusIconSpec(siteBarKind).glyph),
                                title = title,
                                trailing = {
                                    if (sectionId != null) {
                                        TextButton(
                                            onClick = { onShowInSection(sectionId) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .heightIn(min = 32.dp)
                                                .semantics { contentDescription = "Show in section" },
                                            colors = ButtonDefaults.textButtonColors(contentColor = style.accent),
                                        ) {
                                            Text("Show")
                                        }
                                    }
                                },
                                expanded = sourceExpanded,
                                onToggle = { sourceExpanded = !sourceExpanded },
                            ) {
                                if (sourceStatus.differs && sourceStatus.pageHost != null) {
                                    Text(
                                        text = DownloadSourceText.differsLine(sourceStatus.pageHost, sourceStatus.fileHost),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (sourceStatus.pageKind != null && sourceStatus.pageKind != sourceStatus.fileKind) {
                                        Text(
                                            text = "The page: " + DownloadSourceText.title(
                                                sourceStatus.pageKind,
                                                // The host belongs to the file when the file itself is the lookalike.
                                                sourceStatus.lookalikeOf
                                                    .takeIf { sourceStatus.fileKind != SourceKind.LOOKALIKE },
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                                Text(
                                    text = DownloadSourceText.dateLabel(sourceStatus.wikiDateMs),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = DownloadSourceText.REMINDER,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (slot !is CheckSlot.Hidden) {
                            LinkCheckSlot(
                                slot = slot,
                                offer = offer,
                                checkServices = checkServices,
                                readyServices = readyServices,
                                callouts = callouts,
                                resultExpanded = resultExpanded,
                                onToggleResult = { resultExpanded = !resultExpanded },
                                onOpenUrl = onOpenUrl,
                                onSubmit = { askSubmitService = it },
                                onShowSendNote = { showSendNoteInline = true },
                                onCancelSendNote = { showSendNoteInline = false },
                                onConfirmSendNote = {
                                    showSendNoteInline = false
                                    checkingLink = true
                                    scope.launch {
                                        try {
                                            linkCheckResult = onCheckLink(offer.url)
                                        } catch (_: Exception) {
                                        } finally {
                                            checkingLink = false
                                        }
                                    }
                                },
                            )
                        }

                        if (slot is CheckSlot.Result) {
                            val res = slot.result
                            val errorServices = res.services.filter {
                                it.error in setOf(ScanError.BAD_KEY, ScanError.LIMIT, ScanError.OFFLINE)
                            }
                            val submitService = CheckPolicy.linkSubmitService(res, readyServices)
                            if (errorServices.isNotEmpty() || submitService != null) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (serviceRes in errorServices) {
                                        TextButton(
                                            onClick = { onOpenUrl(ScanLinks.linkReport(serviceRes.service, offer.url)) },
                                        ) {
                                            Text("Open website")
                                        }
                                    }
                                    if (submitService != null) {
                                        FilledTonalButton(onClick = { askSubmitService = submitService }) {
                                            Text("Submit for scan")
                                        }
                                    }
                                }
                            }
                        }

                        InfoChips(offer = offer)
                    }

                    DownloadActions(
                        isDangerousLink = isDangerousLink,
                        waitsForWifi = offer.waitsForWifi,
                        onCancel = onCancel,
                        onDownload = ::handleConfirm,
                    )
                }
            }
            }
        }
    } else {
        RiskStepDialog(
            offer = offer,
            onCancel = onCancel,
            onConfirmAnyway = { onConfirm(chosenAllowMobile) },
        )
    }
}

@Composable
private fun DownloadHeader(offer: DownloadOffer) {
    val badge = DownloadDialogModel.fileBadge(offer.fileName)
    val meta = DownloadDialogModel.metaLine(DownloadOfferText.sizeText(offer.totalBytes), offer.host)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                if (badge != null) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = offer.fileName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NoticeCard(
    style: CalloutStyle,
    icon: ImageVector,
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {},
    body: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(16.dp),
        color = style.container,
        border = BorderStroke(1.dp, style.border),
        // AnimatedVisibility below already animates the height; a second size animation doubled the work.
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(style.accent.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = style.accent,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = style.accent,
                    modifier = Modifier.weight(1f),
                )
                trailing()
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Hide details" else "Show details",
                    tint = style.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.padding(start = 34.dp, top = 8.dp, bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    body()
                }
            }
        }
    }
}

@Composable
private fun LinkCheckSlot(
    slot: CheckSlot,
    offer: DownloadOffer,
    checkServices: List<ScanService>,
    readyServices: List<ScanService>,
    callouts: CalloutColors,
    resultExpanded: Boolean,
    onToggleResult: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onSubmit: (ScanService) -> Unit,
    onShowSendNote: () -> Unit,
    onCancelSendNote: () -> Unit,
    onConfirmSendNote: () -> Unit,
) {
    when (slot) {
        CheckSlot.Hidden -> Unit
        is CheckSlot.Result -> {
            val result = slot.result
            val style = callouts.forTone(DownloadDialogModel.resultTone(result))
            val icon = when (result.verdict) {
                ScanVerdict.DANGEROUS,
                ScanVerdict.SUSPICIOUS -> Icons.Default.Warning
                ScanVerdict.NO_FLAGS -> Icons.Default.CheckCircle
                ScanVerdict.UNKNOWN -> Icons.AutoMirrored.Filled.HelpOutline
            }
            val count = DownloadDialogModel.engineCount(result)
            NoticeCard(
                style = style,
                icon = icon,
                title = CheckUiText.linkVerdictTitle(result.verdict),
                trailing = {
                    if (count != null) {
                        Text(
                            text = count,
                            style = MaterialTheme.typography.labelMedium,
                            color = style.accent,
                            modifier = Modifier.padding(end = 2.dp),
                        )
                    }
                },
                expanded = resultExpanded,
                onToggle = onToggleResult,
            ) {
                ScanResultView(
                    result = result,
                    onOpenReport = onOpenUrl,
                    isLink = true,
                    showTitle = false,
                )
            }
        }
        is CheckSlot.Unresolved -> UnresolvedCard(
            result = slot.result,
            actions = DownloadDialogModel.unresolvedActions(slot.result, readyServices),
            offerUrl = offer.url,
            onOpenUrl = onOpenUrl,
            onSubmit = onSubmit,
        )
        is CheckSlot.Idle,
        CheckSlot.SendNote,
        is CheckSlot.Busy -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
            ) {
                if (slot is CheckSlot.Busy) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(22.dp)
                                .padding(2.dp),
                            strokeWidth = 2.5.dp,
                        )
                        Text(
                            text = if (slot.submitting) "Scanning with VirusTotal…" else "Checking link…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    val needsKey = (slot as? CheckSlot.Idle)?.needsKey ?: false
                    val subtitle = checkServices.firstOrNull()
                        ?.let { DownloadDialogModel.linkCheckSubtitle(needsKey, it) }
                        ?: "Not checked yet"
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Link check",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (slot is CheckSlot.Idle) {
                                val onCheckClick = {
                                    if (readyServices.isEmpty()) {
                                        onOpenUrl(ScanLinks.linkReport(checkServices.first(), offer.url))
                                    } else {
                                        onShowSendNote()
                                    }
                                }
                                if (slot.emphasized) {
                                    FilledTonalButton(onClick = onCheckClick) {
                                        Text("Check link")
                                    }
                                } else {
                                    TextButton(onClick = onCheckClick) {
                                        Text("Check link")
                                    }
                                }
                            }
                        }
                        if (slot is CheckSlot.SendNote) {
                            Text(
                                text = CheckUiText.sendNote(readyServices),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(onClick = onCancelSendNote) {
                                    Text("Cancel")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                TextButton(onClick = onConfirmSendNote) {
                                    Text("Send")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A check without a verdict (link nobody scanned yet, key/limit/network error, analysis running) keeps the
 * Link check card: the reason is the subtitle and the next step sits where "Check link" was.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnresolvedCard(
    result: ScanResult,
    actions: List<UnresolvedAction>,
    offerUrl: String,
    onOpenUrl: (String) -> Unit,
    onSubmit: (ScanService) -> Unit,
) {
    val openLabel: (ScanService) -> String = { service ->
        if (actions.count { it is UnresolvedAction.OpenWebsite } > 1) "Open ${service.label}" else "Open website"
    }

    @Composable
    fun ActionButton(action: UnresolvedAction, main: Boolean) {
        when (action) {
            is UnresolvedAction.Submit -> FilledTonalButton(onClick = { onSubmit(action.service) }) {
                Text("Submit for scan")
            }
            is UnresolvedAction.OpenWebsite -> {
                val onClick = { onOpenUrl(ScanLinks.linkReport(action.service, offerUrl)) }
                if (main) {
                    FilledTonalButton(onClick = onClick) { Text(openLabel(action.service)) }
                } else {
                    TextButton(onClick = onClick) { Text(openLabel(action.service)) }
                }
            }
            is UnresolvedAction.Report -> TextButton(onClick = { onOpenUrl(action.url) }) { Text("Full report") }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (result.isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = "Link check",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                actions.firstOrNull()?.let { ActionButton(it, main = true) }
            }
            // Full width under the title row: error texts are long and would be squeezed next to the button.
            Column(modifier = Modifier.padding(start = 34.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (line in DownloadDialogModel.unresolvedLines(result)) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (actions.size > 1) {
                FlowRow(
                    modifier = Modifier.padding(start = 34.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (action in actions.drop(1)) ActionButton(action, main = false)
                }
            }
            Text(
                text = ScanText.REMINDER,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 34.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfoChips(offer: DownloadOffer) {
    var wifiNoteShown by rememberSaveable(offer.url) { mutableStateOf(false) }

    Column(
        modifier = Modifier.padding(top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "Save to: ${offer.folderLabel}"
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = offer.folderLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (offer.waitsForWifi) {
                Surface(
                    onClick = { wifiNoteShown = !wifiNoteShown },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Waits for Wi-Fi",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
        if (offer.waitsForWifi && wifiNoteShown) {
            Text(
                text = DownloadOfferText.WIFI_NOTE,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun DownloadActions(
    isDangerousLink: Boolean,
    waitsForWifi: Boolean,
    onCancel: () -> Unit,
    onDownload: (allowMobile: Boolean) -> Unit,
) {
    Column(modifier = Modifier.padding(top = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            ) {
                Text("Cancel")
            }
            Button(
                onClick = { onDownload(false) },
                modifier = Modifier.weight(1.3f),
                colors = if (isDangerousLink) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) {
                Text(
                    text = if (isDangerousLink) "Download anyway" else "Download",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (waitsForWifi) {
            TextButton(
                onClick = { onDownload(true) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Download now using mobile data")
            }
        }
    }
}

@Composable
private fun RiskStepDialog(
    offer: DownloadOffer,
    onCancel: () -> Unit,
    onConfirmAnyway: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = { Text(DownloadOfferText.RISK_TITLE) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = RiskyDownload.warningMessage(offer.host.ifBlank { "this site" }),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (offer.firmRiskConfirm) {
                    Text(
                        text = DownloadOfferText.UNLISTED_RISK_NOTE,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(onClick = onCancel) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.size(8.dp))
                TextButton(
                    onClick = onConfirmAnyway,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Download anyway")
                }
            }
        },
    )
}

private fun CalloutColors.forTone(tone: NoticeTone): CalloutStyle = when (tone) {
    NoticeTone.TIP -> tip
    NoticeTone.NOTE -> note
    NoticeTone.WARNING -> warning
    NoticeTone.DANGER -> danger
}
