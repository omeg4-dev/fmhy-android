package io.github.omeg4dev.fmhy.ui.whatsnew

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.omeg4dev.fmhy.FollowingNavKey
import io.github.omeg4dev.fmhy.LocalBottomBarController
import io.github.omeg4dev.fmhy.SectionNavKey
import io.github.omeg4dev.fmhy.data.NotificationPrefs
import io.github.omeg4dev.fmhy.data.model.ChangeItem
import io.github.omeg4dev.fmhy.data.model.ChangeKind
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.user.Follow
import io.github.omeg4dev.fmhy.di.AppContainer
import io.github.omeg4dev.fmhy.nav.LocalAppNav
import io.github.omeg4dev.fmhy.nav.LocalBottomBarPadding
import io.github.omeg4dev.fmhy.ui.common.CrossfadeContent
import io.github.omeg4dev.fmhy.ui.common.EmptyState
import io.github.omeg4dev.fmhy.ui.common.EntryDetailBottomSheet
import io.github.omeg4dev.fmhy.ui.common.FollowNotifyPrompt
import io.github.omeg4dev.fmhy.ui.common.FollowTree
import io.github.omeg4dev.fmhy.ui.common.LocalPasteDecoder
import io.github.omeg4dev.fmhy.ui.common.LocalSnackbarHost
import io.github.omeg4dev.fmhy.ui.common.PasteAction
import io.github.omeg4dev.fmhy.ui.common.SkeletonRows
import io.github.omeg4dev.fmhy.ui.common.UnsafeWarningDialog
import io.github.omeg4dev.fmhy.ui.common.CriticalNoteDialog
import io.github.omeg4dev.fmhy.ui.common.enterStagger
import io.github.omeg4dev.fmhy.ui.common.displayTitle
import io.github.omeg4dev.fmhy.ui.common.linkText
import io.github.omeg4dev.fmhy.ui.common.pinItem
import io.github.omeg4dev.fmhy.ui.common.rememberFollowNotifyPromptState
import io.github.omeg4dev.fmhy.ui.common.rememberHaptics
import io.github.omeg4dev.fmhy.ui.common.rememberIsPinned
import io.github.omeg4dev.fmhy.ui.common.rememberLinkOpener
import io.github.omeg4dev.fmhy.ui.common.showFollowing
import io.github.omeg4dev.fmhy.ui.common.showUndo
import io.github.omeg4dev.fmhy.ui.common.unpinItem
import io.github.omeg4dev.fmhy.ui.section.SubsectionActionsMenu
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun WhatsNewScreen(
    viewModel: WhatsNewViewModel,
    container: AppContainer,
    onBack: () -> Unit,
    onShowSnackbar: (String) -> Unit = {},
    /** Open on the hub (All changes + one tile per kind) instead of the feed. */
    startInHub: Boolean = false,
    onNavigateToFollowing: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val nav = LocalAppNav.current
    val actualOnNavigateToFollowing = onNavigateToFollowing ?: { nav.push(FollowingNavKey) }
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val linkOpener = rememberLinkOpener(container, onShowSnackbar)
    val pasteDecoder = LocalPasteDecoder.current
    val snackbarHostState = remember { SnackbarHostState() }
    val followPromptShown by container.settingsRepository.followNotifyPromptShown.collectAsStateWithLifecycle(initialValue = false)
    val notificationPrefs by container.settingsRepository.notificationPrefs.collectAsStateWithLifecycle(initialValue = NotificationPrefs())
    val promptState = rememberFollowNotifyPromptState(followPromptShown, notificationPrefs)
    var actionsMenuTarget by remember { mutableStateOf<WhatsNewSubsectionTarget?>(null) }

    val userChanges by container.userStore.changes.collectAsStateWithLifecycle(initialValue = 0L)
    val follows by produceState(initialValue = emptyList<Follow>(), userChanges) {
        value = try {
            container.userStore.follows()
        } catch (_: Exception) {
            emptyList()
        }
    }

    // Hub -> feed is internal state so the system back from the feed lands on the hub again.
    var inFeed by rememberSaveable { mutableStateOf(!startInHub) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var preDrillTypeNames by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val showFeed = inFeed || searchText.isNotBlank()
    val bottomBarController = LocalBottomBarController.current
    DisposableEffect(showFeed, bottomBarController) {
        if (!showFeed) {
            bottomBarController.show()
            bottomBarController.setAutoHideEnabled(false)
        } else {
            bottomBarController.setAutoHideEnabled(true)
        }
        onDispose {
            bottomBarController.setAutoHideEnabled(true)
        }
    }
    fun backToHub() {
        inFeed = false
        searchText = ""
        viewModel.setQuery("")
        preDrillTypeNames?.let { names ->
            val restored = names.mapNotNull { n -> ChangeKind.entries.firstOrNull { it.name == n } }.toSet()
            viewModel.setTypes(restored)
            preDrillTypeNames = null
        }
    }
    BackHandler(enabled = startInHub && showFeed) { backToHub() }

    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showLegendSheet by remember { mutableStateOf(false) }
    var showSectionsSheet by remember { mutableStateOf(false) }
    var selectedRemovedCard by remember { mutableStateOf<ChangeCard?>(null) }
    var selectedDetailEntry by remember { mutableStateOf<Entry?>(null) }
    var detailHistory by remember { mutableStateOf<List<ChangeItem>?>(null) }
    var expandedFolds by rememberSaveable(
        stateSaver = listSaver(
            save = { it.toList() },
            restore = { it.toSet() },
        ),
    ) { mutableStateOf(emptySet<String>()) }

    fun openCard(card: ChangeCard) {
        if (card.primaryKind == ChangeKind.REMOVED || card.entry == null) {
            selectedRemovedCard = card
        } else {
            selectedDetailEntry = card.entry
        }
    }

    val sectionTitles = remember(state.availableSections) {
        state.availableSections.associate { it.id to it.displayTitle }
    }

    LaunchedEffect(selectedDetailEntry?.id) {
        val entry = selectedDetailEntry
        detailHistory = if (entry != null) {
            viewModel.getEntryHistory(entry.id)
        } else null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val topBarTitle = if (!showFeed) {
                        "What's new"
                    } else when {
                        state.types.isEmpty() || state.types == ChangeKind.entries.toSet() -> "All changes"
                        state.types == WhatsNewGrouping.DEFAULT_TYPES -> "All but edits"
                        state.types.size == 1 -> state.types.first().label()
                        else -> "What's new"
                    }
                    val nowSec = System.currentTimeMillis() / 1000
                    val periodSubtitle = if (state.period == WhatsNewPeriod.SINCE_LAST_VISIT) {
                        sinceLastVisitLabel(state.cutoffTs, nowSec).lowercase()
                    } else {
                        state.period.label.lowercase()
                    }
                    val note = historyNote(state.period, state.historyStartTs, nowSec)
                    val topBarSubtitle = if (!showFeed) {
                        "fmhy/edit · $periodSubtitle" + (note?.let { " · $it" } ?: "")
                    } else {
                        val feedPeriod = periodSubtitle.replaceFirstChar { it.uppercaseChar() }
                        "$feedPeriod · ${state.activeCards} shown" + (note?.let { " · $it" } ?: "")
                    }
                    Column {
                        Text(
                            text = topBarTitle,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = topBarSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (startInHub && showFeed) backToHub() else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (showFeed) {
                        IconButton(onClick = { showFilterSheet = true }) {
                            BadgedBox(
                                badge = {
                                    if (filtersAreCustom(state.period, state.types, state.scope)) {
                                        Badge()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FilterList,
                                    contentDescription = "Filters",
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            showLegendSheet = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "What do the colours mean?",
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.refresh()
                        }
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        CompositionLocalProvider(LocalSnackbarHost provides snackbarHostState) {
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
            // One search field for hub and feed, so typing keeps its focus when the hub turns into the feed.
            Column(modifier = Modifier.fillMaxSize()) {
            WhatsNewSearchField(
                text = searchText,
                onChange = { next ->
                    // A search from the hub looks through every kind, including edits.
                    if (!inFeed && searchText.isBlank() && next.isNotBlank()) {
                        preDrillTypeNames = state.types.map { it.name }
                        viewModel.setTypes(emptySet())
                    } else if (!inFeed && searchText.isNotBlank() && next.isBlank()) {
                        preDrillTypeNames?.let { names ->
                            val restored = names.mapNotNull { n -> ChangeKind.entries.firstOrNull { it.name == n } }.toSet()
                            viewModel.setTypes(restored)
                            preDrillTypeNames = null
                        }
                    }
                    searchText = next
                    viewModel.setQuery(next)
                },
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 6.dp),
                trailingBadge = if (showFeed) feedFilterBadge(state.period, state.scope) else null,
                onTrailingBadgeClick = { showFilterSheet = true },
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!showFeed) {
                WhatsNewHub(
                    state = state,
                    onSetPeriod = {
                        haptics.tick()
                        viewModel.setPeriod(it)
                        viewModel.commitFilters()
                    },
                    onSetScope = {
                        haptics.tick()
                        viewModel.setScope(it)
                        viewModel.commitFilters()
                    },
                    onChooseSections = { showSectionsSheet = true },
                    onOpenAll = {
                        preDrillTypeNames = null
                        inFeed = true
                    },
                    onOpenKind = { kind ->
                        preDrillTypeNames = state.types.map { it.name }
                        viewModel.setTypes(setOf(kind))
                        inFeed = true
                    },
                    onToggleEdits = { included ->
                        haptics.toggle(included)
                        viewModel.setEditsIncluded(included)
                    },
                    onSetRemember = { enabled ->
                        haptics.toggle(enabled)
                        viewModel.setRememberFilters(enabled)
                    },
                    onResetFilters = {
                        haptics.tick()
                        viewModel.resetToDefaults()
                    },
                    onManageFollowing = actualOnNavigateToFollowing,
                )
            } else
            Column(modifier = Modifier.fillMaxSize()) {
                val editsIncluded = state.types.isEmpty() || ChangeKind.EDITED in state.types
                val allChipCount = if (editsIncluded) state.totalCards else state.nonEditCards
                KindFilterChips(
                    counts = state.counts,
                    allCount = allChipCount,
                    selectedTypes = state.types,
                    onSelectAll = {
                        haptics.tick()
                        val target = if (editsIncluded) emptySet() else WhatsNewGrouping.DEFAULT_TYPES
                        viewModel.setTypes(target)
                        viewModel.commitFilters()
                    },
                    onSelectKind = { kind ->
                        haptics.tick()
                        if (state.types == setOf(kind)) {
                            viewModel.setTypes(WhatsNewGrouping.DEFAULT_TYPES)
                        } else {
                            viewModel.setTypes(setOf(kind))
                        }
                        viewModel.commitFilters()
                    },
                    onToggleEdits = {
                        haptics.tick()
                        if (state.types == setOf(ChangeKind.EDITED)) {
                            viewModel.setTypes(WhatsNewGrouping.DEFAULT_TYPES)
                            viewModel.commitFilters()
                        } else {
                            viewModel.setEditsIncluded(!editsIncluded)
                        }
                    },
                )

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                // Content area
                CrossfadeContent(
                    targetState = state.isLoading to state.dayGroups.isEmpty(),
                ) { (loading, empty) ->
                    when {
                        loading -> {
                            SkeletonRows(count = 6)
                        }
                        empty -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.period == WhatsNewPeriod.SINCE_LAST_VISIT) {
                                    EmptyState(
                                        icon = Icons.Rounded.CheckCircle,
                                        title = "Nothing new since your last visit",
                                        body = "You are up to date.",
                                        actionLabel = "Show this week",
                                        onAction = {
                                            viewModel.setPeriod(WhatsNewPeriod.WEEK)
                                        },
                                    )
                                } else if (state.scope is WhatsNewScope.Following && !state.hasFollows) {
                                    EmptyState(
                                        icon = Icons.Outlined.HistoryToggleOff,
                                        title = "No followed sections",
                                        body = "Follow sections or subsections to see their updates here.",
                                        actionLabel = "Follow sections",
                                        onAction = actualOnNavigateToFollowing,
                                    )
                                } else {
                                    EmptyState(
                                        icon = Icons.Outlined.HistoryToggleOff,
                                        title = "Nothing here for these filters",
                                        body = "Try a longer period or all types.",
                                        actionLabel = "Show everything",
                                        onAction = {
                                            viewModel.resetFilters()
                                        },
                                    )
                                }
                            }
                        }
                        else -> {
                            val foldedDayGroups = remember(state.dayGroups) {
                                state.dayGroups.map { dayGroup ->
                                    dayGroup to WhatsNewGrouping.foldEdits(dayGroup.cards)
                                }
                            }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = LocalBottomBarPadding.current + 16.dp),
                            ) {
                                foldedDayGroups.forEach { (dayGroup, feedItems) ->
                                    stickyHeader(key = "day_${dayGroup.dayHeader}") {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = dayGroup.dayHeader.uppercase(),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.8.sp,
                                                ),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                            )
                                        }
                                    }

                                    feedItems.forEachIndexed { index, feedItem ->
                                        val staggerModifier = if (index < 8) Modifier.enterStagger(index) else Modifier
                                        when (feedItem) {
                                            is FeedItem.Single -> {
                                                val card = feedItem.card
                                                item(key = card.key) {
                                                    FeedCardRow(
                                                        card = card,
                                                        sectionTitles = sectionTitles,
                                                        onOpenCard = ::openCard,
                                                        onLongClickUrl = {
                                                            haptics.longPress()
                                                            linkOpener.openUrl(card.url)
                                                        },
                                                        onLongClickSection = { target ->
                                                            haptics.longPress()
                                                            actionsMenuTarget = target
                                                        },
                                                        modifier = Modifier
                                                            .animateItem()
                                                            .then(staggerModifier),
                                                    )
                                                }
                                            }
                                            is FeedItem.EditFold -> {
                                                val foldKey = "${dayGroup.dayHeader}_${feedItem.key}"
                                                if (foldKey in expandedFolds) {
                                                    feedItem.cards.forEach { card ->
                                                        item(key = card.key) {
                                                            FeedCardRow(
                                                                card = card,
                                                                sectionTitles = sectionTitles,
                                                                onOpenCard = ::openCard,
                                                                onLongClickUrl = {
                                                                    haptics.longPress()
                                                                    linkOpener.openUrl(card.url)
                                                                },
                                                                onLongClickSection = { target ->
                                                                    haptics.longPress()
                                                                    actionsMenuTarget = target
                                                                },
                                                                modifier = Modifier
                                                                    .animateItem()
                                                                    .then(staggerModifier),
                                                            )
                                                        }
                                                    }
                                                    item(key = "${foldKey}_less") {
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .animateItem(),
                                                        ) {
                                                            TextButton(
                                                                onClick = { expandedFolds = expandedFolds - foldKey },
                                                                modifier = Modifier.padding(horizontal = 8.dp),
                                                            ) {
                                                                Text("Show less")
                                                            }
                                                            HorizontalDivider(
                                                                modifier = Modifier.padding(start = 16.dp),
                                                                thickness = 0.5.dp,
                                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    item(key = foldKey) {
                                                        val subtitle = remember(feedItem.cards, sectionTitles) {
                                                            cardSubsectionTitle(feedItem.cards.first(), sectionTitles)
                                                        }
                                                        EditFoldRow(
                                                            count = feedItem.cards.size,
                                                            subtitle = subtitle,
                                                            onClick = { expandedFolds = expandedFolds + foldKey },
                                                            modifier = Modifier
                                                                .animateItem()
                                                                .then(staggerModifier),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
            }
        }
        }
    }

    if (showFilterSheet) {
        FiltersBottomSheet(
            state = state,
            onDismiss = { showFilterSheet = false },
            onSetPeriod = { p ->
                haptics.tick()
                viewModel.setPeriod(p)
                viewModel.commitFilters()
            },
            onClearTypes = {
                haptics.remove()
                viewModel.clearTypes()
                viewModel.commitFilters()
            },
            onSetDefaultTypes = {
                haptics.tick()
                viewModel.setTypes(WhatsNewGrouping.DEFAULT_TYPES)
                viewModel.commitFilters()
            },
            onToggleType = { kind ->
                haptics.tick()
                viewModel.toggleType(kind)
                viewModel.commitFilters()
            },
            onSetScope = { s ->
                haptics.tick()
                viewModel.setScope(s)
                viewModel.commitFilters()
            },
            onChooseSections = {
                showFilterSheet = false
                showSectionsSheet = true
            },
            onManageFollowing = {
                showFilterSheet = false
                actualOnNavigateToFollowing()
            },
            onReset = {
                haptics.tick()
                viewModel.resetToDefaults()
            },
            onSetRemember = { newValue ->
                haptics.toggle(newValue)
                viewModel.setRememberFilters(newValue)
            },
        )
    }

    if (showLegendSheet) {
        LegendBottomSheet(onDismiss = { showLegendSheet = false })
    }

    if (showSectionsSheet) {
        val selectedSectionIds = when (val s = state.scope) {
            is WhatsNewScope.Sections -> s.sections
            else -> emptySet()
        }
        ChooseSectionsBottomSheet(
            availableSections = state.availableSections,
            selectedSections = selectedSectionIds,
            countsBySection = state.sectionCounts,
            onToggleSection = { sectionId ->
                haptics.toggle(sectionId !in selectedSectionIds)
                viewModel.toggleSectionScope(sectionId)
                viewModel.commitFilters()
            },
            onDismiss = { showSectionsSheet = false },
        )
    }

    selectedRemovedCard?.let { card ->
        ReplacementsBottomSheet(
            card = card,
            viewModel = viewModel,
            onOpenUrl = { linkOpener.openUrl(it) },
            onShowSnackbar = onShowSnackbar,
            onDismiss = { selectedRemovedCard = null },
        )
    }

    selectedDetailEntry?.let { entry ->
        EntryDetailBottomSheet(
            entry = entry,
            history = detailHistory,
            onShowInSection = {
                scope.launch {
                    val anchor = try {
                        entry.headingId?.let { hid ->
                            container.datasetStore.headings(entry.sectionId).firstOrNull { it.id == hid }?.anchor
                        }
                    } catch (_: Exception) { null }
                    nav.push(
                        SectionNavKey(
                            sectionId = entry.sectionId,
                            anchor = anchor,
                            focusEntryId = entry.id,
                        )
                    )
                }
            },
            onDismiss = {
                selectedDetailEntry = null
                detailHistory = null
            },
            onOpenUrl = { linkOpener.openUrl(it) },
            onCopyLink = { url ->
                selectedDetailEntry = null
                pasteDecoder.linkText(url, PasteAction.COPY) { text ->
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("URL", text))
                    onShowSnackbar(if ('\n' in text) "Links copied to clipboard" else "Link copied to clipboard")
                }
            },
            onShareLink = { url ->
                selectedDetailEntry = null
                pasteDecoder.linkText(url, PasteAction.SHARE) { text ->
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share ${entry.name}"))
                }
            },
            onShowSnackbar = onShowSnackbar,
        )
    }

    UnsafeWarningDialog(linkOpener)
    CriticalNoteDialog(linkOpener)

    actionsMenuTarget?.let { target ->
        val tree = FollowTree(follows)
        val isCatFollowed = tree.isSubsectionFollowed(target.sectionId, target.headingId)
        val isCatPinned = rememberIsPinned(container, target.sectionId, target.headingId)
        val fullTitle = "${target.sectionTitle} › ${target.subTitle}"

        SubsectionActionsMenu(
            title = target.subTitle,
            isFollowed = isCatFollowed,
            isPinned = isCatPinned,
            showPinAction = true,
            onToggleFollow = {
                val nextFollowed = !isCatFollowed
                scope.launch {
                    if (!nextFollowed) {
                        val snapshot = follows.firstOrNull { it.sectionId == target.sectionId && it.headingId == target.headingId }
                            ?: Follow(target.sectionId, target.headingId, fullTitle, System.currentTimeMillis())
                        container.userStore.unfollow(target.sectionId, target.headingId)
                        haptics.remove()
                        val undone = snackbarHostState.showUndo("Unfollowed $fullTitle")
                        if (undone) {
                            container.userStore.setSubsectionFollowed(target.sectionId, target.headingId, fullTitle, true)
                        }
                    } else {
                        container.userStore.setSubsectionFollowed(target.sectionId, target.headingId, fullTitle, true)
                        showFollowing(
                            snackbarHostState = snackbarHostState,
                            title = fullTitle,
                            isPinned = isCatPinned,
                        ) {
                            pinItem(
                                container = container,
                                snackbarHostState = snackbarHostState,
                                sectionId = target.sectionId,
                                headingId = target.headingId,
                                title = target.subTitle,
                            )
                        }
                        promptState.checkAndTrigger()
                    }
                }
            },
            onTogglePin = {
                scope.launch {
                    if (isCatPinned) {
                        unpinItem(
                            container = container,
                            snackbarHostState = snackbarHostState,
                            haptics = haptics,
                            sectionId = target.sectionId,
                            headingId = target.headingId,
                            title = target.subTitle,
                        )
                    } else {
                        pinItem(
                            container = container,
                            snackbarHostState = snackbarHostState,
                            sectionId = target.sectionId,
                            headingId = target.headingId,
                            title = target.subTitle,
                        )
                    }
                }
            },
            onDismiss = { actionsMenuTarget = null },
        )
    }

    if (promptState.showPrompt) {
        FollowNotifyPrompt(
            settingsRepository = container.settingsRepository,
            onDismiss = { promptState.showPrompt = false },
        )
    }
}

private fun feedFilterBadge(period: WhatsNewPeriod, scope: WhatsNewScope): String {
    val scopeLabel = when (scope) {
        is WhatsNewScope.All -> "All"
        is WhatsNewScope.Following -> "Following"
        is WhatsNewScope.Saved -> "Saved"
        is WhatsNewScope.Sections -> "${scope.sections.size} sec"
    }
    return "${periodCompactLabel(period)} · $scopeLabel"
}

@Composable
private fun FeedCardRow(
    card: ChangeCard,
    sectionTitles: Map<String, String>,
    onOpenCard: (ChangeCard) -> Unit,
    onLongClickUrl: () -> Unit,
    onLongClickSection: (WhatsNewSubsectionTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val target = remember(card, sectionTitles) {
        extractSubsectionTarget(card, sectionTitles)
    }
    Column(modifier = modifier.fillMaxWidth()) {
        ChangeCardRow(
            card = card,
            sectionTitles = sectionTitles,
            onClick = { onOpenCard(card) },
            onLongClick = onLongClickUrl,
            onLongClickSection = target?.let { t -> { onLongClickSection(t) } },
        )
        HorizontalDivider(
            modifier = Modifier.padding(start = 16.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        )
    }
}
