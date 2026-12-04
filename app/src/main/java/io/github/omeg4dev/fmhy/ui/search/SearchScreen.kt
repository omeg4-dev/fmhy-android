package io.github.omeg4dev.fmhy.ui.search

import androidx.compose.material3.ListItemDefaults
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Tune as TuneIcon
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import io.github.omeg4dev.fmhy.data.search.QueryAssist
import io.github.omeg4dev.fmhy.data.search.QueryEdit
import io.github.omeg4dev.fmhy.data.search.QuerySuggestion
import io.github.omeg4dev.fmhy.data.search.SuggestionKind
import io.github.omeg4dev.fmhy.data.search.SearchHit
import io.github.omeg4dev.fmhy.ui.common.LocalGesturePrefs
import io.github.omeg4dev.fmhy.ui.common.Motion
import io.github.omeg4dev.fmhy.ui.common.RowAction
import io.github.omeg4dev.fmhy.ui.common.rememberHaptics
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.omeg4dev.fmhy.BuildConfig
import io.github.omeg4dev.fmhy.data.BrowserPrefs
import io.github.omeg4dev.fmhy.data.DataUsagePrefs
import io.github.omeg4dev.fmhy.data.link.CrossLinks
import io.github.omeg4dev.fmhy.SectionNavKey
import io.github.omeg4dev.fmhy.data.search.CategoryHit
import io.github.omeg4dev.fmhy.data.search.MatchMode
import io.github.omeg4dev.fmhy.di.AppContainer
import io.github.omeg4dev.fmhy.search.smart.SmartSearchManager
import io.github.omeg4dev.fmhy.search.smart.SmartState
import io.github.omeg4dev.fmhy.work.NetworkKind
import io.github.omeg4dev.fmhy.nav.LocalAppNav
import io.github.omeg4dev.fmhy.nav.LocalBottomBarPadding
import io.github.omeg4dev.fmhy.nav.Tab
import io.github.omeg4dev.fmhy.ui.common.CrossfadeContent
import io.github.omeg4dev.fmhy.ui.common.EmptyState
import io.github.omeg4dev.fmhy.ui.common.EntryRow
import io.github.omeg4dev.fmhy.ui.common.HEADING_PATH_SEPARATOR
import io.github.omeg4dev.fmhy.ui.common.LocalSnackbarHost
import io.github.omeg4dev.fmhy.ui.common.SkeletonRows
import io.github.omeg4dev.fmhy.ui.common.SwipeToSave
import io.github.omeg4dev.fmhy.ui.common.UnsafeWarningDialog
import io.github.omeg4dev.fmhy.ui.common.CriticalNoteDialog
import io.github.omeg4dev.fmhy.ui.common.enterStaggerOrdered
import io.github.omeg4dev.fmhy.ui.common.rememberListEntrance
import io.github.omeg4dev.fmhy.ui.common.parseHighlight
import io.github.omeg4dev.fmhy.ui.common.rememberLinkOpener
import io.github.omeg4dev.fmhy.ui.common.displayTitle
import io.github.omeg4dev.fmhy.ui.common.sectionDisplayTitle
import io.github.omeg4dev.fmhy.ui.common.sectionIcon
import io.github.omeg4dev.fmhy.ui.check.VerdictCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import java.util.Locale
import java.util.Objects
import kotlinx.coroutines.launch

private enum class SearchContentMode {
    RECENT,
    SEARCHING,
    EMPTY,
    RESULTS,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    container: AppContainer,
    onBack: () -> Unit,
    showBack: Boolean = true,
    onShowSnackbar: (String) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    fun hideKeyboard() {
        keyboardController?.hide()
        focusManager.clearFocus()
    }
    val nav = LocalAppNav.current
    val resultsListState = rememberLazyListState()
    val entrance = rememberListEntrance(remember(state.categories, state.groups) { Objects.hash(state.categories, state.groups) })
    val scope = rememberCoroutineScope()
    var showFiltersSheet by remember { mutableStateOf(false) }
    var showSmartConfirmDialog by remember { mutableStateOf(false) }
    var categoriesExpanded by rememberSaveable(state.query) { mutableStateOf(false) }

    // New results start at the top: LazyList otherwise keeps the old position by key (BUG-11). The last shown
    // result set is saved, so coming back to the same results (e.g. from an opened category) keeps the position.
    var shownResults by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(state.categories, state.groups) {
        if (state.categories.isEmpty() && state.groups.isEmpty()) return@LaunchedEffect
        val results = Objects.hash(state.categories, state.groups)
        if (results == shownResults) return@LaunchedEffect
        shownResults = results
        if (resultsListState.firstVisibleItemIndex != 0 || resultsListState.firstVisibleItemScrollOffset != 0) {
            resultsListState.scrollToItem(0)
        }
    }

    val linkOpener = rememberLinkOpener(container, onShowSnackbar)

    val browserPrefs by container.settingsRepository.browserPrefs.collectAsStateWithLifecycle(initialValue = BrowserPrefs())
    val dataUsagePrefs by container.settingsRepository.dataUsagePrefs.collectAsStateWithLifecycle(initialValue = DataUsagePrefs())
    val networkKind by remember(container) {
        runCatching { container.networkMonitor.kind }.getOrElse { MutableStateFlow(NetworkKind.NONE) }
    }.collectAsStateWithLifecycle()
    val liveQuery = viewModel.queryText
    val encodedQuery = remember(liveQuery) {
        val plain = QueryEdit.split(liveQuery).free.trim()
        try {
            java.net.URLEncoder.encode(plain, "UTF-8")
        } catch (_: Exception) {
            plain
        }
    }
    val searchUrl = "${browserPrefs.searchEngine.queryUrl}$encodedQuery"

    val snackbarHostState = remember { SnackbarHostState() }
    val bottomBarPadding = LocalBottomBarPadding.current

    val contentMode = when {
        !state.hasSearched -> SearchContentMode.RECENT
        state.isSearching -> SearchContentMode.SEARCHING
        state.total == 0 && state.verdict == null && state.categories.isEmpty() -> SearchContentMode.EMPTY
        else -> SearchContentMode.RESULTS
    }

    val trySuggestions = remember {
        listOf(
            "stremio" to "Just a name: matches title, description and link",
            "in:video anime" to "Search inside one section",
            "is:starred adblock" to "Only FMHY's starred picks",
            "site:github.com" to "Only links on one website",
            "\"free movies\"" to "An exact phrase",
            "player -android" to "Leave out results with a word",
        )
    }

    val haptics = rememberHaptics()
    val raw = viewModel.queryText
    val split = remember(raw) { QueryEdit.split(raw) }
    var field by remember { mutableStateOf(fieldValueFor(split.free)) }
    var fieldFocused by remember { mutableStateOf(false) }
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val searchEnabled by viewModel.searchEnabled.collectAsStateWithLifecycle()

    // The query can change from outside the field (filter sheet, recent search, Try rows, Clear).
    LaunchedEffect(raw) {
        // Read the live query, not the keyed one: keystrokes may already have moved on (stale effect resets the caret/text).
        val current = QueryEdit.split(viewModel.queryText).free
        if (current != field.free) field = fieldValueFor(current)
    }
    LaunchedEffect(field.text, field.selection) {
        viewModel.onCaretChange(field.free, field.freeCursor)
    }

    fun onFieldChange(new: TextFieldValue) {
        val edit = applyFieldEdit(QueryEdit.split(viewModel.queryText).pills, field, new)
        field = edit.value
        if (edit.raw != viewModel.queryText) viewModel.onQueryChange(edit.raw)
    }

    fun pickSuggestion(sug: QuerySuggestion) {
        val partial = QueryAssist.partialAt(field.free, field.freeCursor) ?: return
        val (text, caret) = QueryAssist.apply(field.free, partial, sug)
        onFieldChange(TextFieldValue(SENTINEL + text, TextRange(caret + 1)))
    }

    val activeFilterCount = state.filterCount

    LaunchedEffect(nav) {
        nav.searchFocusRequests.collect {
            val forced = nav.consumeSearchFocusForced()
            if (forced || viewModel.queryText.isEmpty()) {
                focusRequester.requestFocus()
            }
        }
    }

    LaunchedEffect(nav) {
        nav.reselect.filter { it == Tab.SEARCH }.collect {
            resultsListState.animateScrollToItem(0)
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomBarPadding),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { _ ->
        CompositionLocalProvider(LocalSnackbarHost provides snackbarHostState) {
            Column(modifier = Modifier.fillMaxSize()) {
            // Top area: Surface 52dp tall, 16dp horizontal margin, 8dp top with status-bar inset
            Surface(
                shape = SearchBarShape,
                color = searchBarContainerColor(),
                border = searchBarBorder(focused = fieldFocused),
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) {
                SearchBarField(
                    value = field,
                    onValueChange = ::onFieldChange,
                    pills = split.pills,
                    sections = state.availableSections,
                    onRemovePill = { viewModel.removePill(it.text) },
                    onClear = { viewModel.onQueryChange("") },
                    onSearch = {
                        viewModel.onSearchSubmitted(viewModel.queryText)
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    },
                    showBack = showBack,
                    onBack = onBack,
                    onFocusChange = { fieldFocused = it },
                    focusRequester = focusRequester,
                    enabled = searchEnabled,
                )
            }
            if (!searchEnabled && (split.pills.isNotEmpty() || field.free.isNotEmpty())) {
                Text(
                    SEARCH_SYNC_HINT,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 32.dp, end = 16.dp, top = 6.dp),
                )
            }

            // Filters row under search field (horizontal scroll, 16dp padding, 8dp gaps)
            val scrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = activeFilterCount > 0,
                    onClick = { showFiltersSheet = true },
                    leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                    label = { Text(if (activeFilterCount > 0) "Filters · $activeFilterCount" else "Filters") },
                )

                val nextMode = when (state.mode) {
                    MatchMode.FUZZY -> MatchMode.EXACT
                    MatchMode.EXACT -> if (BuildConfig.SMART_SEARCH_ENABLED) MatchMode.SMART else MatchMode.FUZZY
                    MatchMode.SMART -> MatchMode.FUZZY
                }
                val modeLabel = when (state.mode) {
                    MatchMode.FUZZY -> "Fuzzy"
                    MatchMode.EXACT -> "Exact"
                    MatchMode.SMART -> "Smart"
                }
                val modeIcon = when (state.mode) {
                    MatchMode.FUZZY -> Icons.Outlined.AutoFixHigh
                    MatchMode.EXACT -> Icons.Outlined.FormatQuote
                    MatchMode.SMART -> Icons.Outlined.Psychology
                }
                val modeDescription = when (state.mode) {
                    MatchMode.FUZZY -> "Fuzzy match, tap for exact"
                    MatchMode.EXACT -> if (BuildConfig.SMART_SEARCH_ENABLED) "Exact match, tap for smart search" else "Exact match, tap for fuzzy"
                    MatchMode.SMART -> "Smart search, tap for fuzzy"
                }
                FilterChip(
                    selected = state.mode != MatchMode.FUZZY,
                    onClick = {
                        haptics.toggle(nextMode != MatchMode.FUZZY)
                        if (nextMode == MatchMode.SMART &&
                            (state.smartState is SmartState.NotInstalled || state.smartState is SmartState.Failed)
                        ) {
                            showSmartConfirmDialog = true
                        } else {
                            viewModel.setMode(nextMode)
                        }
                    },
                    leadingIcon = {
                        Icon(modeIcon, contentDescription = null)
                    },
                    label = { Text(modeLabel) },
                    modifier = Modifier.semantics {
                        contentDescription = modeDescription
                    },
                )
            }

            if (BuildConfig.SMART_SEARCH_ENABLED && state.mode == MatchMode.SMART && state.smartState !is SmartState.Ready) {
                SmartSearchStatusLine(
                    smartState = state.smartState,
                    onRetry = { showSmartConfirmDialog = true },
                )
            }

            HorizontalDivider(thickness = 0.5.dp)

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CrossfadeContent(
                targetState = contentMode,
                modifier = Modifier.fillMaxSize(),
            ) { mode ->
                when (mode) {
                    SearchContentMode.RECENT -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 24.dp + bottomBarPadding),
                        ) {
                            if (state.recentSearches.isNotEmpty()) {
                                item(key = "hdr_recent") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                                    ) {
                                        Text(
                                            text = "Recent",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = { viewModel.clearRecentSearches() }) {
                                            Text("Clear all")
                                        }
                                    }
                                }

                                items(state.recentSearches, key = { "recent_$it" }) { recent ->
                                    ListItem(
                                        leadingContent = { Icon(Icons.Default.History, contentDescription = null) },
                                        headlineContent = { Text(recent) },
                                        trailingContent = {
                                            IconButton(onClick = { viewModel.removeRecentSearch(recent) }) {
                                                Icon(Icons.Default.Close, contentDescription = "Remove")
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.selectRecentSearch(recent)
                                                keyboardController?.hide()
                                                focusManager.clearFocus()
                                            },
                                    )
                                }
                            }

                            item(key = "hdr_try") {
                                Text(
                                    text = "Try",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                                )
                            }

                            items(trySuggestions, key = { "try_${it.first}" }) { (example, meaning) ->
                                TryRow(
                                    example = example,
                                    meaning = meaning,
                                    onClick = { viewModel.setQuery(example) },
                                )
                            }
                        }
                    }
                    SearchContentMode.SEARCHING -> {
                        SkeletonRows(count = 6, modifier = Modifier.padding(top = 16.dp))
                    }
                    SearchContentMode.EMPTY -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                EmptyState(
                                    icon = Icons.Outlined.SearchOff,
                                    title = "No sites match “${state.query.trim()}”",
                                    body = "Try fewer words or another spelling.",
                                    actionLabel = "Search the web",
                                    onAction = { linkOpener.openUrl(searchUrl) },
                                )
                                state.suggestion?.let { suggestion ->
                                    TextButton(onClick = {
                                        viewModel.setQuery(suggestion)
                                    }) {
                                        Text(
                                            text = buildAnnotatedString {
                                                append("Did you mean ")
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(suggestion) }
                                                append("?")
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    SearchContentMode.RESULTS -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (state.total > 0) {
                                Text(
                                    text = if (state.total >= 200) "200+ results" else "${"%,d".format(state.total)} results",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }

                            LazyColumn(
                                state = resultsListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 24.dp + bottomBarPadding),
                            ) {
                                if (state.verdict != null) {
                                    item(key = "hdr_verdict_card") {
                                        VerdictCard(
                                            verdict = state.verdict!!,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                            onOpenUrl = { linkOpener.openUrl(it) },
                                            onShowSnackbar = onShowSnackbar,
                                        )
                                    }
                                }

                                if (state.total == 0 && state.verdict != null) {
                                    item(key = "no_search_results_under_verdict") {
                                        EmptyState(
                                            icon = Icons.Outlined.SearchOff,
                                            title = "No sites match “${state.query.trim()}”",
                                            body = "Try fewer words or another spelling.",
                                            actionLabel = "Search the web",
                                            onAction = { linkOpener.openUrl(searchUrl) },
                                        )
                                    }
                                }

                                val block = categoryBlock(state.categories, categoriesExpanded)
                                if (block.rows.isNotEmpty()) {
                                    item(key = "hdr_categories") {
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            color = MaterialTheme.colorScheme.surface,
                                        ) {
                                            Text(
                                                text = "Categories",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp),
                                            )
                                        }
                                    }
                                    itemsIndexed(
                                        block.rows,
                                        key = { _, c -> "cat_${c.heading?.id ?: c.section.id}" },
                                    ) { _, cat ->
                                        CategoryRow(
                                            hit = cat,
                                            query = state.query,
                                            onClick = {
                                                hideKeyboard()
                                                nav.select(Tab.BROWSE)
                                                nav.push(SectionNavKey(cat.section.id, anchor = cat.heading?.anchor))
                                            },
                                        )
                                    }
                                    if (block.toggleLabel != null) {
                                        item(key = "cat_toggle") {
                                            TextButton(
                                                onClick = { categoriesExpanded = !categoriesExpanded },
                                                modifier = Modifier.padding(start = 8.dp),
                                            ) {
                                                Icon(
                                                    if (categoriesExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(block.toggleLabel)
                                            }
                                        }
                                    }
                                }

                                state.groups.forEach { group ->
                                    stickyHeader(key = "hdr_${group.section.id}") {
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            color = MaterialTheme.colorScheme.surface,
                                        ) {
                                            Text(
                                                text = group.section.displayTitle,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp),
                                            )
                                        }
                                    }

                                    items(group.hits, key = { hit -> "hit_${hit.entry.id}" }) { hit ->
                                        Column(
                                            modifier = Modifier
                                                .animateItem()
                                                .enterStaggerOrdered(entrance)
                                        ) {
                                            val segments = remember(hit.entry.headingPath) {
                                                hit.entry.headingPath
                                                    .split(HEADING_PATH_SEPARATOR)
                                                    .filter { it.isNotBlank() }
                                            }
                                            val headingSegments = if (segments.size > 1) segments.drop(1) else emptyList()
                                            val breadcrumb = remember(headingSegments) {
                                                headingSegments.joinToString(" › ") { CrossLinks.splitLinkTitle(it).first }
                                            }
                                            val showInSection: () -> Unit = {
                                                hideKeyboard()
                                                scope.launch {
                                                    val anchor = try {
                                                        hit.entry.headingId?.let { hid ->
                                                            container.datasetStore.headings(hit.entry.sectionId).firstOrNull { it.id == hid }?.anchor
                                                        }
                                                    } catch (_: Exception) { null }
                                                    nav.select(Tab.BROWSE)
                                                    nav.push(SectionNavKey(hit.entry.sectionId, anchor = anchor, focusEntryId = hit.entry.id))
                                                }
                                            }

                                            if (breadcrumb.isNotEmpty()) {
                                                PathStrip(
                                                    breadcrumb = breadcrumb,
                                                    onClick = showInSection,
                                                )
                                            }

                                            SwipeToSave(entry = hit.entry) {
                                                EntryRow(
                                                    entry = hit.entry,
                                                    nameHl = hit.nameHl,
                                                    descHl = hit.descriptionHl,
                                                    newAddedOn = state.newBadges[hit.entry.id],
                                                    onShowInSection = showInSection,
                                                    siteAction = if (LocalGesturePrefs.current.searchTapOpensSection) RowAction.SHOW_IN_SECTION else RowAction.OPEN_SITE,
                                                    onOpenUrl = { linkOpener.openUrl(it) },
                                                    onShowSnackbar = onShowSnackbar,
                                                    markSaved = true,
                                                    related = hit.related,
                                                    footer = if (hit.extraLabel != null && hit.extraHl != null) {
                                                        { MatchLine(hit) }
                                                    } else {
                                                        null
                                                    },
                                                )
                                            }

                                            HorizontalDivider(
                                                modifier = Modifier.padding(start = 16.dp),
                                                thickness = 0.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            SuggestionPanel(
                suggestions = if (fieldFocused) suggestions else emptyList(),
                onPick = { pickSuggestion(it) },
                modifier = Modifier.align(Alignment.TopCenter),
            )
            }
        }
    }
    }

    if (showFiltersSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = { showFiltersSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Filters",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (activeFilterCount > 0) {
                        TextButton(onClick = { viewModel.clearAllFilters() }) {
                            Text("Clear all")
                        }
                    }
                }

                // Show only group
                Text(
                    text = "Show only",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Starred by FMHY") },
                    trailingContent = {
                        Switch(
                            checked = state.starredOnly,
                            onCheckedChange = { viewModel.toggleStarredOnly() },
                        )
                    },
                    modifier = Modifier.clickable { viewModel.toggleStarredOnly() },
                )
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    headlineContent = { Text("Hidden (base64) links") },
                    trailingContent = {
                        Switch(
                            checked = state.b64Only,
                            onCheckedChange = { viewModel.toggleB64Only() },
                        )
                    },
                    modifier = Modifier.clickable { viewModel.toggleB64Only() },
                )

                // Sections group
                Text(
                    text = "Sections",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                state.availableSections.forEach { sec ->
                    val isChecked = state.selectedSectionFilters.contains(sec.id)
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = {
                            Icon(
                                imageVector = sectionIcon(sec.id),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        headlineContent = { Text(sec.displayTitle) },
                        trailingContent = {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { viewModel.toggleSectionFilter(sec.id) },
                            )
                        },
                        modifier = Modifier.clickable { viewModel.toggleSectionFilter(sec.id) },
                    )
                }
            }
        }
    }

    UnsafeWarningDialog(linkOpener)
    CriticalNoteDialog(linkOpener)

    if (showSmartConfirmDialog) {
        val mobileWifiBlocked = dataUsagePrefs.appDataWifiOnly && networkKind == NetworkKind.MOBILE
        val sizeMb = formatDecimalMb(SmartSearchManager.SIZE_BYTES)
        AlertDialog(
            onDismissRequest = {
                showSmartConfirmDialog = false
                viewModel.setMode(MatchMode.FUZZY)
            },
            title = { Text("Smart search") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Smart search finds sites by meaning, not only by matching words. " +
                            "It downloads about $sizeMb MB once and runs on your phone. Download?"
                    )
                    if (mobileWifiBlocked) {
                        Text("Wi-Fi only is on and you are on mobile data.")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSmartConfirmDialog = false
                        viewModel.setMode(MatchMode.SMART)
                        viewModel.downloadSmartSearch(useMobileData = mobileWifiBlocked)
                    }
                ) {
                    Text(if (mobileWifiBlocked) "Use mobile data" else "Download")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSmartConfirmDialog = false
                        viewModel.setMode(MatchMode.FUZZY)
                    }
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

private fun formatDecimalMb(bytes: Long): String =
    String.format(Locale.US, "%.1f", bytes / 1_000_000.0)

@Composable
private fun SmartSearchStatusLine(
    smartState: SmartState,
    onRetry: () -> Unit,
) {
    when (smartState) {
        is SmartState.Downloading -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                if (smartState.total > 0) {
                    LinearProgressIndicator(
                        progress = { (smartState.bytes.toFloat() / smartState.total).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
                val downloadedMb = formatDecimalMb(smartState.bytes)
                val totalMb = formatDecimalMb(if (smartState.total > 0) smartState.total else SmartSearchManager.SIZE_BYTES)
                Text(
                    text = "Downloading smart search · $downloadedMb / $totalMb MB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        is SmartState.Indexing -> {
            val percent = if (smartState.total > 0) {
                ((smartState.done * 100L) / smartState.total).toInt().coerceIn(0, 100)
            } else {
                0
            }
            Text(
                text = "Preparing smart search · $percent %",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        is SmartState.Failed -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "Smart search download failed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRetry) {
                    Text("Retry")
                }
            }
        }
        SmartState.NotInstalled -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "Smart search not downloaded",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRetry) {
                    Text("Download")
                }
            }
        }
        is SmartState.Ready -> Unit
    }
}

/** Plain search words of [query]: operators (`in:`, `is:`, `site:`), excludes and quotes dropped. */
private fun plainQueryWords(query: String): List<String> =
    query.split(Regex("\\s+")).filter { it.isNotBlank() && !it.contains(':') && !it.startsWith("-") && !it.contains('"') }

/** [title] with the first occurrence of each query word wrapped in the highlight markers parseHighlight reads. */
private fun categoryHighlight(title: String, words: List<String>): String {
    val marked = BooleanArray(title.length)
    for (w in words) {
        val i = title.indexOf(w, ignoreCase = true)
        if (i >= 0) for (k in i until i + w.length) marked[k] = true
    }
    return buildString {
        var open = false
        for ((idx, ch) in title.withIndex()) {
            if (marked[idx] && !open) { append('\u0002'); open = true }
            if (!marked[idx] && open) { append('\u0003'); open = false }
            append(ch)
        }
        if (open) append('\u0003')
    }
}

@Composable
private fun CategoryRow(
    hit: CategoryHit,
    query: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = hit.heading?.title ?: hit.section.displayTitle
    val words = remember(query) { plainQueryWords(query) }
    val hlColor = MaterialTheme.colorScheme.onPrimaryContainer
    val hlBackground = MaterialTheme.colorScheme.primaryContainer
    val styled = remember(title, words, hlColor, hlBackground) { parseHighlight(categoryHighlight(title, words), hlColor, hlBackground) }
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            Icon(
                imageVector = sectionIcon(hit.section.id),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        headlineContent = {
            Text(text = styled, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = if (hit.path.isNotEmpty()) {
            {
                val displayPath = remember(hit.path, hit.section) {
                    if (hit.path.isNotEmpty() && (hit.path[0] == hit.section.title || hit.path[0] == hit.section.id)) {
                        listOf(hit.section.displayTitle) + hit.path.drop(1)
                    } else {
                        hit.path
                    }
                }
                Text(
                    text = displayPath.joinToString(" › "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else null,
        trailingContent = {
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        modifier = modifier.clickable(onClick = onClick),
    )
}

/** One example of the search syntax in the RECENT mode: the query, and what it does. */
@Composable
private fun TryRow(example: String, meaning: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Text(
                text = example,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = meaning,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Dropdown under the search bar with what can complete the `in:` / `is:` / `site:` being typed. */
@Composable
private fun SuggestionPanel(
    suggestions: List<QuerySuggestion>,
    onPick: (QuerySuggestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Keep the last non-empty list around while the panel animates out.
    var shown by remember { mutableStateOf(suggestions) }
    if (suggestions.isNotEmpty()) shown = suggestions
    AnimatedVisibility(
        visible = suggestions.isNotEmpty(),
        enter = fadeIn(Motion.enter(Motion.SHORT)) + expandVertically(Motion.enter(Motion.MEDIUM)),
        exit = fadeOut(Motion.exit()) + shrinkVertically(Motion.exit()),
        modifier = modifier,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
            shadowElevation = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 312.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
            ) {
                shown.forEach { sug ->
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = { Icon(suggestionIcon(sug), contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        headlineContent = {
                            val secId = sug.sectionId
                            val labelText = if (sug.kind == SuggestionKind.SECTION && secId != null) {
                                sectionDisplayTitle(secId, sug.label)
                            } else {
                                sug.label
                            }
                            Text(
                                text = labelText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = if (sug.kind == SuggestionKind.OPERATOR || sug.kind == SuggestionKind.SITE)
                                    MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace)
                                else MaterialTheme.typography.bodyLarge,
                            )
                        },
                        supportingContent = sug.detail?.let { d ->
                            { Text(d, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        },
                        modifier = Modifier.clickable { onPick(sug) },
                    )
                }
            }
        }
    }
}

private fun suggestionIcon(s: QuerySuggestion) = when (s.kind) {
    SuggestionKind.SECTION -> sectionIcon(s.sectionId ?: "")
    SuggestionKind.SITE -> Icons.Outlined.Language
    SuggestionKind.OPERATOR -> Icons.Outlined.TuneIcon
    SuggestionKind.IS -> when {
        s.insert.endsWith("starred") -> Icons.Filled.Star
        s.insert.endsWith("top") -> Icons.Outlined.WorkspacePremium
        else -> Icons.Outlined.VisibilityOff
    }
}

/** Clickable breadcrumb strip above a search result that jumps to its section. */
@Composable
private fun PathStrip(breadcrumb: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .semantics { contentDescription = "Show in section" }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = breadcrumb,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(
            text = " ›",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** "in link: github.com/..." under a result whose match is in a column the row does not show. */
@Composable
private fun MatchLine(hit: SearchHit) {
    val label = hit.extraLabel ?: return
    val hl = hit.extraHl ?: return
    val hlColor = MaterialTheme.colorScheme.onPrimaryContainer
    val hlBackground = MaterialTheme.colorScheme.primaryContainer
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val text = remember(label, hl, hlColor, hlBackground, muted) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = muted, fontWeight = FontWeight.Medium)) { append("in $label: ") }
            append(parseHighlight(hl, hlColor, hlBackground))
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
    )
}
