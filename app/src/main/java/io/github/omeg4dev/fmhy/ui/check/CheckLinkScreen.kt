package io.github.omeg4dev.fmhy.ui.check

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.omeg4dev.fmhy.SectionNavKey
import io.github.omeg4dev.fmhy.SettingsPage
import io.github.omeg4dev.fmhy.SettingsPageNavKey
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.safety.SafeGuard
import io.github.omeg4dev.fmhy.data.safety.SafetyStatus
import io.github.omeg4dev.fmhy.di.AppContainer
import io.github.omeg4dev.fmhy.nav.LocalAppNavOrNull
import io.github.omeg4dev.fmhy.nav.Tab
import io.github.omeg4dev.fmhy.ui.common.CriticalNoteDialog
import io.github.omeg4dev.fmhy.ui.common.EmptyState
import io.github.omeg4dev.fmhy.ui.common.Motion
import io.github.omeg4dev.fmhy.ui.common.UnsafeWarningDialog
import io.github.omeg4dev.fmhy.ui.common.displayTitle
import io.github.omeg4dev.fmhy.ui.common.enterStagger
import io.github.omeg4dev.fmhy.ui.common.rememberHaptics
import io.github.omeg4dev.fmhy.ui.common.rememberLinkOpener
import java.net.URI
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class RecentCheck(
    val url: String,
    val status: SafetyStatus,
    val ts: Long = System.currentTimeMillis(),
)

private const val PUSH_TRANSITION_MS = 220L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckLinkScreen(
    initialQuery: String = "",
    container: AppContainer,
    onBack: () -> Unit,
    onShowSnackbar: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val linkOpener = rememberLinkOpener(container, onShowSnackbar)
    val haptics = rememberHaptics()
    val coroutineScope = rememberCoroutineScope()

    val run = remember { LinkCheckRun(coroutineScope, linkCheckDeps(container)) }
    val runState by run.state.collectAsStateWithLifecycle()
    val datasetChanges by container.datasetStore.changes.collectAsStateWithLifecycle()
    val datasetAvailable = remember(datasetChanges) { container.datasetStore.isAvailable }

    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var sectionTitles by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var alternatives by remember { mutableStateOf<List<Entry>>(emptyList()) }
    val nav = LocalAppNavOrNull.current

    var clipboardHost by remember { mutableStateOf<String?>(null) }
    var clipboardUrl by remember { mutableStateOf<String?>(null) }

    var recentChecks by remember { mutableStateOf<List<RecentCheck>>(emptyList()) }

    val verdict = (runState.fmhy as? StepState.Done)?.value

    // Load recent checks from UserStore
    LaunchedEffect(Unit) {
        val rawJson = container.userStore.get("check_recent")
        if (!rawJson.isNullOrEmpty()) {
            try {
                val stored = Json.decodeFromString<List<RecentCheck>>(rawJson)
                // Older versions saved every typing stage; clean those out once.
                val pruned = pruneRecentChecks(stored)
                recentChecks = pruned
                if (pruned.size != stored.size) {
                    container.userStore.put("check_recent", Json.encodeToString(pruned))
                }
            } catch (_: Exception) {}
        }
    }

    fun saveRecentCheck(checkedUrl: String, verdictStatus: SafetyStatus) {
        if (verdictStatus == SafetyStatus.INVALID) return
        val updated = listOf(RecentCheck(checkedUrl, verdictStatus, System.currentTimeMillis())) +
            recentChecks.filterNot { it.url.equals(checkedUrl, ignoreCase = true) }
        val trimmed = updated.take(10)
        recentChecks = trimmed
        coroutineScope.launch {
            try {
                container.userStore.put("check_recent", Json.encodeToString(trimmed))
            } catch (_: Exception) {}
        }
    }

    fun clearRecents() {
        recentChecks = emptyList()
        coroutineScope.launch {
            try {
                container.userStore.put("check_recent", "[]")
            } catch (_: Exception) {}
        }
    }

    fun triggerVerdictHaptics(status: SafetyStatus) {
        when (status) {
            SafetyStatus.FMHY_SITE,
            SafetyStatus.STARRED,
            SafetyStatus.LISTED,
            SafetyStatus.DOMAIN_LISTED -> haptics.success()
            SafetyStatus.UNSAFE,
            SafetyStatus.POTENTIALLY_UNSAFE -> haptics.error()
            else -> haptics.tick()
        }
    }

    fun runImmediateCheck(targetUrl: String) {
        val trimmed = targetUrl.trim()
        if (trimmed.isEmpty()) {
            run.clear()
            return
        }
        if (!container.datasetStore.isAvailable) return

        run.deliberate(trimmed)
        coroutineScope.launch {
            val doneState = run.state.first { state ->
                state.input != trimmed ||
                    (state.fmhy is StepState.Done && state.fmhy.value.input == trimmed)
            }
            if (doneState.input == trimmed && doneState.fmhy is StepState.Done) {
                val v = doneState.fmhy.value
                saveRecentCheck(trimmed, v.status)
                triggerVerdictHaptics(v.status)
            }
        }
    }

    // Read clipboard on screen start only
    LaunchedEffect(Unit) {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val item = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
            val text = item?.text?.toString()?.trim()
            if (!text.isNullOrEmpty()) {
                val extracted = extractFirstUrl(text)
                if (looksLikeUrl(extracted)) {
                    val norm = SafeGuard.normalizeUrl(extracted)
                    val host = if (norm != null) {
                        try { URI(norm).host?.lowercase()?.removePrefix("www.") } catch (_: Exception) { null }
                    } else null
                    if (!host.isNullOrEmpty()) {
                        clipboardHost = host
                        clipboardUrl = extracted
                    }
                }
            }
        } catch (_: Exception) {
            // Ignore clipboard errors
        }
    }

    // Autofocus when initial is empty. Wait for the push transition (220 ms slide): focusing a field
    // that is still sliding in makes the tab pager scroll sideways to reveal it and flashes the
    // Search tab over this screen.
    LaunchedEffect(Unit) {
        if (initialQuery.isEmpty()) {
            delay(PUSH_TRANSITION_MS + 40)
            focusRequester.requestFocus()
        }
    }

    // Section titles for the "Section > heading" breadcrumbs
    LaunchedEffect(datasetAvailable) {
        if (datasetAvailable) {
            try {
                sectionTitles = container.datasetStore.sections().associate { it.id to it.displayTitle }
            } catch (_: Exception) {}
        }
    }

    // A link handed in by share/intent counts as a deliberate check: run all steps and save history.
    var initialChecked by rememberSaveable(initialQuery) { mutableStateOf(false) }
    LaunchedEffect(initialQuery, datasetAvailable) {
        val trimmed = initialQuery.trim()
        if (!initialChecked && trimmed.isNotEmpty() && datasetAvailable) {
            initialChecked = true
            runImmediateCheck(trimmed)
        }
    }

    // While typing, check FMHY debounced 400 ms. Typing stages never trigger network steps or save
    // history; only deliberate checks (Go / Check / Paste / recent / "check host" / shared link) do.
    LaunchedEffect(query, datasetAvailable) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            run.clear()
            return@LaunchedEffect
        }
        delay(400)
        val cur = run.state.value
        if (trimmed == cur.input && cur.deliberate) return@LaunchedEffect
        if (datasetAvailable) {
            run.typed(trimmed)
        }
    }

    // Alternatives from the same heading for STARRED/LISTED/FMHY_SITE matches
    val primaryMatch = verdict?.matches?.firstOrNull()
    val allowAlternatives = verdict?.status == SafetyStatus.STARRED ||
        verdict?.status == SafetyStatus.LISTED ||
        verdict?.status == SafetyStatus.FMHY_SITE
    LaunchedEffect(primaryMatch?.id, allowAlternatives, datasetAvailable) {
        val m = primaryMatch
        alternatives = if (m == null || !allowAlternatives || !datasetAvailable) {
            emptyList()
        } else {
            try {
                container.datasetStore.entriesForSection(m.sectionId)
                    .filter { it.headingId == m.headingId && it.id != m.id }
                    .sortedWith(compareByDescending<Entry> { it.tier.value }.thenBy { it.ord })
                    .take(5)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    fun openMatch(entry: Entry) {
        val navState = nav ?: return
        coroutineScope.launch {
            val anchor = try {
                entry.headingId?.let { hid ->
                    container.datasetStore.headings(entry.sectionId).firstOrNull { it.id == hid }?.anchor
                }
            } catch (_: Exception) { null }
            navState.select(Tab.BROWSE)
            navState.push(SectionNavKey(entry.sectionId, anchor = anchor, focusEntryId = entry.id))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Check a link") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(8.dp))

            // URL input field with trailing filled tonal "Check" button
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .focusRequester(focusRequester),
                placeholder = { Text("Enter a link like example.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                    autoCorrectEnabled = false,
                    capitalization = KeyboardCapitalization.None,
                ),
                keyboardActions = KeyboardActions(
                    onGo = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        runImmediateCheck(query)
                    }
                ),
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear input")
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                runImmediateCheck(query)
                            },
                            modifier = Modifier.height(40.dp),
                        ) {
                            Text("Check")
                        }
                    }
                },
            )

            // Paste chip: when clipboard holds a URL and the field is empty
            if (clipboardHost != null && query.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                AssistChip(
                    onClick = {
                        val target = clipboardUrl ?: clipboardHost ?: ""
                        query = target
                        runImmediateCheck(target)
                    },
                    label = { Text("Paste $clipboardHost") },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Status: dataset not ready
            if (!datasetAvailable) {
                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Loading FMHY data\u2026",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Results: one card that stays mounted while typing; only its content changes.
            // Dimmed + slim progress bar while the next check is pending.
            val shown = verdict
            if (shown != null) {
                val pending = runState.fmhy is StepState.Running ||
                    runState.input.trim() != shown.input.trim() ||
                    query.trim() != shown.input.trim()
                val dim by animateFloatAsState(
                    targetValue = if (pending) 0.55f else 1f,
                    animationSpec = Motion.standard(Motion.SHORT),
                    label = "verdictDim",
                )
                Spacer(Modifier.height(16.dp))
                CheckResultCard(
                    state = runState,
                    verdict = shown,
                    pending = pending,
                    sectionTitles = sectionTitles,
                    alternatives = alternatives,
                    onOpenUrl = { linkOpener.openUrl(it) },
                    onOpenPrivate = { linkOpener.openUrlPrivate(it) },
                    onShowSnackbar = onShowSnackbar,
                    onCheckUrl = { target ->
                        query = target
                        runImmediateCheck(target)
                    },
                    onOpenMatch = if (nav != null) ({ e: Entry -> openMatch(e) }) else null,
                    onSubmitVt = { run.submit() },
                    onRescanVt = { run.rescan() },
                    onRetryVt = { run.retryVt() },
                    onSetupVtKey = {
                        nav?.push(
                            SettingsPageNavKey(
                                page = SettingsPage.DOWNLOADS,
                                focusSetting = "downloads.virustotal_key",
                            ),
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .enterStagger()
                        .graphicsLayer { alpha = dim },
                )
            }

            // When query is empty: Recent checks or EmptyState
            if (query.isEmpty() && verdict == null) {
                Spacer(Modifier.height(16.dp))
                if (recentChecks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Recent checks",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(onClick = { clearRecents() }) {
                            Text("Clear")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        recentChecks.forEach { item ->
                            val (iconVector, iconTint) = verdictIconAndTint(item.status)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        query = item.url
                                        runImmediateCheck(item.url)
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = iconVector,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(24.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = item.url,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                } else {
                    EmptyState(
                        icon = Icons.Outlined.TravelExplore,
                        title = "Check any link",
                        body = "Paste a link to see what FMHY says about it. You can also share links to this app from any other app.",
                    )
                }
            }

            // Help text below
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Share any link to FMHY, or select a link and pick \u201cCheck with FMHY\u201d.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    UnsafeWarningDialog(linkOpener)
    CriticalNoteDialog(linkOpener)
}
