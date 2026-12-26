package io.github.omeg4dev.fmhy.ui.section

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberDrawerState
import io.github.omeg4dev.fmhy.data.HomePrefs
import io.github.omeg4dev.fmhy.data.nsfw.NSFW_CHECKPOINT_URL
import io.github.omeg4dev.fmhy.data.nsfw.NSFW_QUITTING_URL
import io.github.omeg4dev.fmhy.data.nsfw.NSFW_SECTION_ID
import io.github.omeg4dev.fmhy.data.nsfw.NSFW_SECTION_TITLE
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.omeg4dev.fmhy.CategoryNavKey
import io.github.omeg4dev.fmhy.LegendNavKey
import io.github.omeg4dev.fmhy.LocalBottomBarController
import io.github.omeg4dev.fmhy.SectionNavKey
import io.github.omeg4dev.fmhy.browser.BoundsHolder
import io.github.omeg4dev.fmhy.browser.OriginBounds
import io.github.omeg4dev.fmhy.data.SectionLayout
import io.github.omeg4dev.fmhy.data.link.CrossLinks
import io.github.omeg4dev.fmhy.data.model.Heading
import io.github.omeg4dev.fmhy.data.model.Section
import io.github.omeg4dev.fmhy.data.model.SectionItem
import io.github.omeg4dev.fmhy.di.AppContainer
import io.github.omeg4dev.fmhy.nav.LocalAppNav
import io.github.omeg4dev.fmhy.nav.LocalBottomBarPadding
import io.github.omeg4dev.fmhy.ui.common.CrossfadeContent
import io.github.omeg4dev.fmhy.ui.common.EntryRow
import io.github.omeg4dev.fmhy.ui.common.LocalCrossLinks
import io.github.omeg4dev.fmhy.ui.common.LocalSnackbarHost
import io.github.omeg4dev.fmhy.ui.common.LocalWebsiteStyle
import io.github.omeg4dev.fmhy.ui.common.SectionNamePrefs
import io.github.omeg4dev.fmhy.ui.common.displayTitle
import io.github.omeg4dev.fmhy.ui.common.sectionDisplayTitle
import io.github.omeg4dev.fmhy.ui.common.SkeletonRows
import io.github.omeg4dev.fmhy.ui.common.SwipeToSave
import io.github.omeg4dev.fmhy.ui.common.UnsafeWarningDialog
import io.github.omeg4dev.fmhy.ui.common.CriticalNoteDialog
import io.github.omeg4dev.fmhy.ui.common.enterStaggerOrdered
import io.github.omeg4dev.fmhy.ui.common.rememberListEntrance
import io.github.omeg4dev.fmhy.ui.common.rememberHaptics
import io.github.omeg4dev.fmhy.ui.common.rememberLinkOpener
import io.github.omeg4dev.fmhy.ui.common.showUndo
import io.github.omeg4dev.fmhy.ui.common.pinItem
import io.github.omeg4dev.fmhy.ui.common.unpinItem
import io.github.omeg4dev.fmhy.ui.common.showFollowing
import io.github.omeg4dev.fmhy.ui.common.rememberIsPinned
import io.github.omeg4dev.fmhy.ui.common.subsectionPinMenuLabel
import io.github.omeg4dev.fmhy.ui.common.FollowNotifyPrompt
import io.github.omeg4dev.fmhy.ui.common.FollowTree
import io.github.omeg4dev.fmhy.ui.common.rememberFollowNotifyPromptState
import io.github.omeg4dev.fmhy.data.NotificationPrefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SectionScreen(
    viewModel: SectionViewModel,
    key: SectionNavKey? = null,
    container: AppContainer,
    onBack: () -> Unit,
    onShowSnackbar: (String) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val nav = LocalAppNav.current
    val haptics = rememberHaptics()
    val snackbarHostState = remember { SnackbarHostState() }
    val bottomBarPadding = LocalBottomBarPadding.current
    val linkOpener = rememberLinkOpener(container, onShowSnackbar)
    val crossLinks = LocalCrossLinks.current

    val listState = rememberLazyListState()
    val bottomBarController = LocalBottomBarController.current
    val websiteStyle = LocalWebsiteStyle.current
    var showJumpBottomSheet by remember { mutableStateOf(false) }
    var showOnThisPage by remember { mutableStateOf(false) }
    var showLegendBottomSheet by remember { mutableStateOf(false) }
    var highlightedHeadingId by remember { mutableStateOf<String?>(null) }
    var highlightedEntryId by remember { mutableStateOf<String?>(null) }
    var pendingSelection by remember { mutableStateOf<Int?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerListState = rememberLazyListState()
    var allSections by remember { mutableStateOf<List<Section>>(emptyList()) }
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    val userChanges by container.userStore.changes.collectAsStateWithLifecycle()
    var follows by remember { mutableStateOf<List<io.github.omeg4dev.fmhy.data.user.Follow>>(emptyList()) }
    val isNsfw = viewModel.sectionId == NSFW_SECTION_ID
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(userChanges, isNsfw) {
        if (!isNsfw) {
            follows = container.userStore.follows()
        }
    }
    val currentSectionId = state.section?.id ?: viewModel.sectionId
    val entrance = rememberListEntrance(currentSectionId)
    val currentSectionTitle = if (isNsfw) {
        NSFW_SECTION_TITLE
    } else {
        state.section?.displayTitle ?: sectionDisplayTitle(viewModel.sectionId, "Section")
    }
    val isSectionFollowed = remember(isNsfw, follows, currentSectionId) {
        if (isNsfw) false else FollowTree(follows).isSectionFollowed(currentSectionId)
    }

    // Website-style Menu drawer: prepare the list before the first tap so opening only animates.
    LaunchedEffect(websiteStyle) {
        if (websiteStyle && allSections.isEmpty()) {
            allSections = runCatching { container.datasetStore.sections() }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(allSections, currentSectionId) {
        val index = allSections.indexOfFirst { it.id == currentSectionId }
        if (index >= 0) {
            drawerListState.scrollToItem(index)
        }
    }

    val followPromptShown by container.settingsRepository.followNotifyPromptShown.collectAsStateWithLifecycle(initialValue = false)
    val notificationPrefs by container.settingsRepository.notificationPrefs.collectAsStateWithLifecycle(initialValue = NotificationPrefs())
    val promptState = rememberFollowNotifyPromptState(followPromptShown, notificationPrefs)

    val toggleSubsectionFollow: (String, String) -> Unit = { headingId, subTitle ->
        val tree = FollowTree(follows)
        val isCurrentlyFollowed = tree.isSubsectionFollowed(currentSectionId, headingId)
        val nextFollowed = !isCurrentlyFollowed
        val fullTitle = "$currentSectionTitle › $subTitle"
        scope.launch {
            container.userStore.setSubsectionFollowed(currentSectionId, headingId, fullTitle, nextFollowed)
            if (!nextFollowed) {
                haptics.remove()
                val undone = snackbarHostState.showUndo("Unfollowed $subTitle")
                if (undone) {
                    container.userStore.setSubsectionFollowed(currentSectionId, headingId, fullTitle, true)
                }
            } else {
                val isSubPinned = container.userStore.pins().any { it.sectionId == currentSectionId && it.headingId == headingId }
                showFollowing(
                    snackbarHostState = snackbarHostState,
                    title = subTitle,
                    isPinned = isSubPinned,
                ) {
                    pinItem(
                        container = container,
                        snackbarHostState = snackbarHostState,
                        sectionId = currentSectionId,
                        headingId = headingId,
                        title = subTitle,
                    )
                }
                promptState.checkAndTrigger()
            }
        }
    }

    val isFilterActive = state.starredOnly || !state.showIndexes

    val homePrefs by container.settingsRepository.homePrefs.collectAsStateWithLifecycle(initialValue = HomePrefs())
    val showQuittingFooter = isNsfw && state.nsfwStatus != NsfwScreenStatus.DISABLED
    val secId = state.section?.id ?: viewModel.sectionId
    val secTitle = if (isNsfw) NSFW_SECTION_TITLE else (state.section?.displayTitle ?: sectionDisplayTitle(secId, secId))
    val isSectionPinned = if (isNsfw) false else rememberIsPinned(container, secId, "")
    var isSectionHidden by remember { mutableStateOf(false) }
    var actionsMenuCategoryIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(userChanges, secId, isNsfw) {
        if (!isNsfw) {
            val hidden = container.userStore.hiddenSections()
            isSectionHidden = secId in hidden
        }
    }

    // In CATEGORIES mode: handle anchor or focusEntryId navigation by opening CategoryNavKey
    // The anchor comes from the nav key: the ViewModel is shared per section and keeps the anchor it was
    // first created with, so reading it there sent pins and search hits to a stale place.
    val navAnchor = if (key != null) key.anchor else viewModel.anchor
    var hasPushedAnchorByCategory by rememberSaveable(key) { mutableStateOf(false) }
    LaunchedEffect(state.items, state.headings, state.layout, navAnchor, key?.focusEntryId) {
        val anchor = navAnchor
        val focusEntryId = key?.focusEntryId
        if (state.layout == SectionLayout.CATEGORIES && !hasPushedAnchorByCategory && anchor == OVERVIEW_CATEGORY_ID && state.items.isNotEmpty()) {
            hasPushedAnchorByCategory = true
            nav.push(
                CategoryNavKey(
                    sectionId = state.section?.id ?: viewModel.sectionId,
                    categoryHeadingId = OVERVIEW_CATEGORY_ID,
                )
            )
            return@LaunchedEffect
        }
        if (state.layout == SectionLayout.CATEGORIES && !hasPushedAnchorByCategory && (!anchor.isNullOrEmpty() || !focusEntryId.isNullOrEmpty()) && state.items.isNotEmpty()) {
            val anchorHeading = findAnchorHeading(state.headings, anchor)
            val targetHeadingId = anchorHeading?.id ?: if (!focusEntryId.isNullOrEmpty()) {
                val entry = state.items.filterIsInstance<SectionItem.EntryItem>().firstOrNull { it.entry.id == focusEntryId || it.alternatives.any { a -> a.id == focusEntryId } }?.entry
                entry?.headingId
            } else null

            if (targetHeadingId != null) {
                val categoryHeadingId = findCategoryHeadingId(state.structure, targetHeadingId)
                if (categoryHeadingId != null) {
                    hasPushedAnchorByCategory = true
                    nav.push(
                        CategoryNavKey(
                            sectionId = state.section?.id ?: viewModel.sectionId,
                            categoryHeadingId = categoryHeadingId,
                            focusHeadingId = anchorHeading?.id ?: targetHeadingId,
                            focusEntryId = focusEntryId,
                        )
                    )
                }
            }
        }
    }

    // In CONTINUOUS mode: handle initial scroll to focusEntryId or anchor
    var hasScrolledToFocus by rememberSaveable(key, key?.focusEntryId, navAnchor) { mutableStateOf(false) }
    LaunchedEffect(state.items, state.headings, state.layout, navAnchor, key?.focusEntryId) {
        if (state.layout == SectionLayout.CONTINUOUS && !hasScrolledToFocus && state.items.isNotEmpty()) {
            val anchorHeading = findAnchorHeading(state.headings, navAnchor)
            val focusHeadingId = anchorHeading?.id
            val target = resolveScrollTarget(state.items, key?.focusEntryId, focusHeadingId)
            when (target) {
                is ScrollTarget.Found -> {
                    hasScrolledToFocus = true
                    entrance.close()
                    listState.jumpTo(target.index, viewportFraction = if (target.isHeading) HEADING_VIEWPORT_FRACTION else ENTRY_VIEWPORT_FRACTION)
                    if (target.isHeading) {
                        highlightedHeadingId = target.id
                    } else {
                        highlightedEntryId = target.id
                    }
                }
                is ScrollTarget.MissingEntry -> {
                    hasScrolledToFocus = true
                    onShowSnackbar("This entry was moved or removed")
                    if (target.fallbackHeadingIndex != null && target.fallbackHeadingId != null) {
                        entrance.close()
                        listState.jumpTo(target.fallbackHeadingIndex, viewportFraction = HEADING_VIEWPORT_FRACTION)
                        highlightedHeadingId = target.fallbackHeadingId
                    }
                }
                ScrollTarget.None -> {
                    if (!key?.focusEntryId.isNullOrEmpty() || !navAnchor.isNullOrEmpty()) {
                        hasScrolledToFocus = true
                    }
                }
            }
        }
    }

    LaunchedEffect(highlightedEntryId, highlightedHeadingId) {
        if (highlightedEntryId != null || highlightedHeadingId != null) {
            withTimeoutOrNull(20_000L) {
                snapshotFlow { listState.isScrollInProgress }.first { !it }
                snapshotFlow { listState.isScrollInProgress }.first { it }
            }
            highlightedHeadingId = null
            highlightedEntryId = null
        }
    }

    val derivedSelectedCategoryIndex by remember {
        derivedStateOf {
            val idx = listState.firstVisibleItemIndex
            val map = state.structure.categoryIndexOfItem
            if (map.isNotEmpty() && idx in map.indices) {
                map[idx]
            } else {
                -1
            }
        }
    }

    val currentCategoryHeadingId = remember(state.structure.categories, pendingSelection, derivedSelectedCategoryIndex) {
        val sel = pendingSelection ?: derivedSelectedCategoryIndex
        if (sel in state.structure.categories.indices) {
            state.structure.categories[sel].heading.id
        } else {
            null
        }
    }

    val openRedirect: (Category) -> Boolean = { category ->
        val redirect = categoryRedirect(category, crossLinks)
        if (redirect == null) {
            false
        } else {
            redirect.navKey(state.layout)?.let { nav.push(it) } ?: linkOpener.openUrl(redirect.url)
            true
        }
    }

    val selectCategory: (Int) -> Unit = { index ->
        bottomBarController.show()
        val category = state.structure.categories.getOrNull(index)
        if (category != null && !openRedirect(category)) {
            val targetIdx = state.items.indexOfFirst {
                it is SectionItem.HeadingItem && it.heading.id == category.heading.id
            }
            if (targetIdx != -1) {
                scope.launch {
                    pendingSelection = index
                    listState.jumpTo(targetIdx, viewportFraction = HEADING_VIEWPORT_FRACTION)
                    pendingSelection = null
                }
            }
        }
    }

    val screen: @Composable () -> Unit = {
        val showSubsection = websiteStyle && state.layout == SectionLayout.CONTINUOUS && state.structure.categories.isNotEmpty()
        val currentCategory = if (showSubsection) {
            val activeIndex = pendingSelection ?: derivedSelectedCategoryIndex
            state.structure.categories.getOrNull(if (activeIndex in state.structure.categories.indices) activeIndex else 0)
        } else null
        val currentCleanTitle = if (websiteStyle) {
            currentCategory?.let { CrossLinks.splitLinkTitle(it.heading.title).first }
        } else null
        val currentTitle = currentCategory?.let { cat ->
            val currentSecId = state.section?.id ?: viewModel.sectionId
            val raw = CrossLinks.splitLinkTitle(cat.heading.title).first
            flagFor(currentSecId, cat.heading.title)?.let { flag -> "$flag $raw" } ?: raw
        }
        val isCurrentFollowed = if (!isNsfw && websiteStyle && currentCategory != null) {
            FollowTree(follows).isSubsectionFollowed(currentSectionId, currentCategory.heading.id)
        } else false
        val isCurrentCatPinned = if (isNsfw) false else rememberIsPinned(container, secId, currentCategory?.heading?.id ?: "")

        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = bottomBarPadding),
                )
            },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = if (isNsfw) NSFW_SECTION_TITLE else (state.section?.displayTitle ?: sectionDisplayTitle(viewModel.sectionId, "Section")),
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (currentTitle != null) {
                                    Text(
                                        text = currentTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = {
                            if (!isNsfw || state.nsfwStatus != NsfwScreenStatus.DISABLED) {
                            if (!websiteStyle) {
                                IconButton(onClick = { showLegendBottomSheet = true }) {
                                    BadgedBox(
                                        badge = {
                                            if (isFilterActive) {
                                                Badge()
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Outlined.FilterList, contentDescription = "Legend and options")
                                    }
                                }
                                if (state.layout == SectionLayout.CONTINUOUS) {
                                    IconButton(onClick = { showJumpBottomSheet = true }) {
                                        Icon(Icons.AutoMirrored.Outlined.List, contentDescription = "Outline")
                                    }
                                }
                            }
                            Box {
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                ) {
                                    if (websiteStyle) {
                                        DropdownMenuItem(
                                            text = { Text("Legend and options") },
                                            leadingIcon = { BadgedBox(badge = { if (isFilterActive) Badge() }) { Icon(Icons.Outlined.FilterList, null) } },
                                            onClick = { showOverflowMenu = false; showLegendBottomSheet = true },
                                        )
                                        if (state.layout == SectionLayout.CONTINUOUS) {
                                            DropdownMenuItem(
                                                text = { Text("Outline") },
                                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.List, null) },
                                                onClick = { showOverflowMenu = false; showJumpBottomSheet = true },
                                            )
                                        }
                                    }
                                    if (isNsfw) {
                                        DropdownMenuItem(
                                            text = { Text("Refresh") },
                                            onClick = {
                                                showOverflowMenu = false
                                                viewModel.refresh()
                                            },
                                        )
                                    } else {
                                    DropdownMenuItem(
                                        text = { Text(if (isSectionFollowed) "Unfollow this section" else "Follow this section") },
                                        onClick = {
                                            showOverflowMenu = false
                                            scope.launch {
                                                if (isSectionFollowed) {
                                                    unfollowSectionWithUndo(
                                                        container = container,
                                                        snackbarHostState = snackbarHostState,
                                                        haptics = haptics,
                                                        sectionId = currentSectionId,
                                                        sectionTitle = currentSectionTitle,
                                                        followsSnapshot = follows.filter { it.sectionId == currentSectionId },
                                                    )
                                                } else {
                                                    container.userStore.followSection(currentSectionId, currentSectionTitle)
                                                    showFollowing(
                                                        snackbarHostState = snackbarHostState,
                                                        title = currentSectionTitle,
                                                        isPinned = isSectionPinned,
                                                    ) {
                                                        pinItem(container, snackbarHostState, secId, "", currentSectionTitle)
                                                    }
                                                    promptState.checkAndTrigger()
                                                }
                                            }
                                        },
                                    )
                                    if (websiteStyle && currentCategory != null && currentCleanTitle != null) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = subsectionFollowMenuLabel(currentCleanTitle, isCurrentFollowed),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                toggleSubsectionFollow(currentCategory.heading.id, currentCleanTitle)
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = subsectionPinMenuLabel(currentCleanTitle, isCurrentCatPinned),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                scope.launch {
                                                    if (isCurrentCatPinned) {
                                                        unpinItem(
                                                            container = container,
                                                            snackbarHostState = snackbarHostState,
                                                            haptics = haptics,
                                                            sectionId = secId,
                                                            headingId = currentCategory.heading.id,
                                                            title = currentCleanTitle,
                                                        )
                                                    } else {
                                                        pinItem(
                                                            container = container,
                                                            snackbarHostState = snackbarHostState,
                                                            sectionId = secId,
                                                            headingId = currentCategory.heading.id,
                                                            title = currentCleanTitle,
                                                        )
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    if (isSectionPinned) {
                                        DropdownMenuItem(
                                            text = { Text("Unpin") },
                                            onClick = {
                                                showOverflowMenu = false
                                                scope.launch {
                                                    unpinItem(
                                                        container = container,
                                                        snackbarHostState = snackbarHostState,
                                                        haptics = haptics,
                                                        sectionId = secId,
                                                        headingId = "",
                                                        title = secTitle,
                                                    )
                                                }
                                            },
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text("Pin to Home") },
                                            onClick = {
                                                showOverflowMenu = false
                                                scope.launch {
                                                    pinItem(
                                                        container = container,
                                                        snackbarHostState = snackbarHostState,
                                                        sectionId = secId,
                                                        headingId = "",
                                                        title = secTitle,
                                                    )
                                                }
                                            },
                                        )
                                    }
                                    if (homePrefs.personalHome) {
                                        DropdownMenuItem(
                                            text = { Text(sectionHideOnHomeLabel(isSectionHidden)) },
                                            onClick = {
                                                showOverflowMenu = false
                                                scope.launch {
                                                    val nextHidden = !isSectionHidden
                                                    container.userStore.setSectionHidden(secId, nextHidden)
                                                    onShowSnackbar(sectionHideOnHomeSnackbar(nextHidden))
                                                }
                                            },
                                        )
                                    }
                                    }
                                }
                            }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            scrolledContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                    )

                    if (websiteStyle) {
                        WebsiteSectionRow(
                            onOpenMenu = {
                                scope.launch { drawerState.open() }
                            },
                            onOpenOnThisPage = {
                                showOnThisPage = true
                            },
                        )

                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    } else if (state.layout == SectionLayout.CONTINUOUS && state.structure.categories.size >= 2) {
                        val activeIndex = pendingSelection ?: derivedSelectedCategoryIndex
                        val currentCategory = state.structure.categories.getOrNull(if (activeIndex in state.structure.categories.indices) activeIndex else 0)
                        val tree = FollowTree(follows)
                        val isCurrentFollowed = currentCategory != null && tree.isSubsectionFollowed(currentSectionId, currentCategory.heading.id)

                        val isAtTop by remember {
                            derivedStateOf {
                                listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                            }
                        }
                        val dividerAlpha by animateFloatAsState(
                            targetValue = if (isAtTop) 0f else 1f,
                            label = "rail_divider_alpha",
                        )

                        SubsectionLine(
                            categories = state.structure.categories,
                            sectionId = state.section?.id ?: viewModel.sectionId,
                            selectedIndex = pendingSelection ?: derivedSelectedCategoryIndex,
                            isFollowed = isCurrentFollowed,
                            onToggleFollow = {
                                val cat = currentCategory ?: return@SubsectionLine
                                val catTitle = CrossLinks.splitLinkTitle(cat.heading.title).first
                                toggleSubsectionFollow(cat.heading.id, catTitle)
                            },
                            onSelectCategory = selectCategory,
                            onLongClickCategory = if (isNsfw) {
                                null
                            } else {
                                { index -> actionsMenuCategoryIndex = index }
                            },
                            showFollowBell = !isNsfw,
                        )

                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = dividerAlpha),
                        )
                    }
                }
            }
        ) { innerPadding ->
            CompositionLocalProvider(LocalSnackbarHost provides snackbarHostState) {
                val sectionContent: @Composable () -> Unit = {
                    CrossfadeContent(
                        targetState = state.isLoading to state.nsfwStatus,
                        modifier = Modifier.fillMaxSize(),
                    ) { (loading, nsfwStatus) ->
                        if (loading) {
                            if (showQuittingFooter) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = innerPadding.calculateTopPadding(), bottom = bottomBarPadding),
                                ) {
                                    SkeletonRows(
                                        count = 8,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                    )
                                    NsfwQuittingFooter(
                                        onClick = { linkOpener.openUrl(NSFW_QUITTING_URL) },
                                    )
                                }
                            } else {
                                SkeletonRows(
                                    count = 8,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = innerPadding.calculateTopPadding()),
                                )
                            }
                        } else if (isNsfw && nsfwStatus != NsfwScreenStatus.NONE) {
                            if (nsfwStatus == NsfwScreenStatus.DISABLED) {
                                NsfwStatusMessage(
                                    status = NsfwScreenStatus.DISABLED,
                                    onRetry = {},
                                    onOpenInBrowser = {},
                                    onUseMobileData = {},
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding),
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = innerPadding.calculateTopPadding(), bottom = bottomBarPadding),
                                ) {
                                    NsfwStatusMessage(
                                        status = nsfwStatus,
                                        onRetry = { viewModel.retry() },
                                        onOpenInBrowser = { linkOpener.openUrl(NSFW_CHECKPOINT_URL) },
                                        onUseMobileData = { viewModel.useMobileDataThisTime() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                    )
                                    NsfwQuittingFooter(
                                        onClick = { linkOpener.openUrl(NSFW_QUITTING_URL) },
                                    )
                                }
                            }
                        } else if (state.items.isEmpty() && isFilterActive) {
                            if (showQuittingFooter) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = innerPadding.calculateTopPadding(), bottom = bottomBarPadding),
                                ) {
                                    FilterEmptyState(
                                        onShowAll = {
                                            viewModel.setStarredOnly(false)
                                            viewModel.setShowIndexes(true)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                    )
                                    NsfwQuittingFooter(
                                        onClick = { linkOpener.openUrl(NSFW_QUITTING_URL) },
                                    )
                                }
                            } else {
                                FilterEmptyState(
                                    onShowAll = {
                                        viewModel.setStarredOnly(false)
                                        viewModel.setShowIndexes(true)
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding),
                                )
                            }
                        } else if (state.layout == SectionLayout.CATEGORIES) {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                top = innerPadding.calculateTopPadding(),
                                bottom = bottomBarPadding + 16.dp,
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface),
                        ) {
                            if (isNsfw) {
                                item(key = "nsfw_leak_note") {
                                    NsfwLeakNote(onOpenFullList = { linkOpener.openUrl(NSFW_CHECKPOINT_URL) })
                                }
                            }
                            if (state.structure.overview.isNotEmpty()) {
                                item(key = "cat_overview") {
                                    ListItem(
                                        headlineContent = {
                                            Text(
                                                text = "Overview",
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                        },
                                        trailingContent = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem()
                                            .enterStaggerOrdered(entrance)
                                            .clickable {
                                                nav.push(
                                                    CategoryNavKey(
                                                        sectionId = state.section?.id ?: viewModel.sectionId,
                                                        categoryHeadingId = "__overview",
                                                    )
                                                )
                                            },
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 16.dp),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    )
                                }
                            }

                            itemsIndexed(
                                state.structure.categories,
                                key = { _, category -> "cat_${category.heading.id}" }
                            ) { index, category ->
                                val (splitTitle, _) = remember(category.heading.title) {
                                    CrossLinks.splitLinkTitle(category.heading.title)
                                }
                                val flag = remember(category.heading.title, state.section?.id) {
                                    flagFor(state.section?.id ?: viewModel.sectionId, category.heading.title)
                                }
                                val titleWithFlag = if (flag != null) "$flag $splitTitle" else splitTitle
                                val redirect = remember(category, crossLinks, SectionNamePrefs.websiteNames) {
                                    categoryRedirect(category, crossLinks)
                                }
                                val supportingText = remember(category, redirect) {
                                    if (redirect != null) {
                                        redirect.longLabel
                                    } else {
                                        val subNames = category.subHeadings.take(3).map { CrossLinks.splitLinkTitle(it.title).first }
                                        if (subNames.isNotEmpty()) {
                                            "${category.entryCount} sites · " + subNames.joinToString(", ")
                                        } else {
                                            "${category.entryCount} sites"
                                        }
                                    }
                                }

                                ListItem(
                                    headlineContent = {
                                        Text(
                                            text = titleWithFlag,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    },
                                    supportingContent = {
                                        Text(
                                            text = supportingText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    trailingContent = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                        .enterStaggerOrdered(entrance)
                                        .combinedClickable(
                                            onClick = {
                                                if (!openRedirect(category)) {
                                                    nav.push(
                                                        CategoryNavKey(
                                                            sectionId = state.section?.id ?: viewModel.sectionId,
                                                            categoryHeadingId = category.heading.id,
                                                        )
                                                    )
                                                }
                                            },
                                            onLongClick = if (isNsfw) {
                                                null
                                            } else {
                                                { actionsMenuCategoryIndex = index }
                                            },
                                        ),
                                )

                                if (index < state.structure.categories.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 16.dp),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    )
                                }
                            }
                            if (showQuittingFooter) {
                                item(key = "nsfw_quitting_footer") {
                                    NsfwQuittingFooter(
                                        onClick = { linkOpener.openUrl(NSFW_QUITTING_URL) },
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                top = innerPadding.calculateTopPadding(),
                                bottom = bottomBarPadding + 16.dp,
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .pointerInput(highlightedHeadingId, highlightedEntryId) {
                                    if (highlightedHeadingId != null || highlightedEntryId != null) {
                                        awaitPointerEventScope {
                                            awaitFirstDown(requireUnconsumed = false)
                                            highlightedHeadingId = null
                                            highlightedEntryId = null
                                        }
                                    }
                                },
                        ) {
                            itemsIndexed(
                                state.items,
                                key = { _, item ->
                                    when (item) {
                                        is SectionItem.HeadingItem -> "h_${item.heading.id}"
                                        is SectionItem.EntryItem -> "e_${item.entry.id}"
                                        is SectionItem.NoteItem -> "n_${item.note.id}"
                                        is SectionItem.MoreGroup -> "mg_${item.entries.first().id}"
                                    }
                                }
                            ) { index, item ->
                                // Column, not a separate item: list indexes must stay equal to state.items indexes
                                // (category tracking and jump-to-heading scroll by them).
                                Column(
                                    modifier = Modifier
                                        .animateItem()
                                        .enterStaggerOrdered(entrance)
                                ) {
                                    if (isNsfw && index == 0) {
                                        NsfwLeakNote(onOpenFullList = { linkOpener.openUrl(NSFW_CHECKPOINT_URL) })
                                    }
                                    when (item) {
                                        is SectionItem.HeadingItem -> {
                                            val catIndex = remember(state.structure.categories, item.heading.id) {
                                                state.structure.categories.indexOfFirst { it.heading.id == item.heading.id }.takeIf { it >= 0 }
                                            }
                                            val category = catIndex?.let { state.structure.categories[it] }
                                            val redirect = remember(category, crossLinks, SectionNamePrefs.websiteNames) {
                                                category?.let { categoryRedirect(it, crossLinks) }
                                            }
                                             HeadingHeader(
                                                 heading = item.heading,
                                                 isHighlighted = item.heading.id == highlightedHeadingId,
                                                 isFirstItem = index == 0,
                                                 entryCount = category?.entryCount,
                                                onOpenUrl = { linkOpener.openUrl(it) },
                                                 sectionId = state.section?.id ?: viewModel.sectionId,
                                                onLongClick = if (!isNsfw && catIndex != null) {
                                                     { actionsMenuCategoryIndex = catIndex }
                                                 } else null,
                                                redirectLabel = redirect?.longLabel,
                                             )
                                        }
                                        is SectionItem.EntryItem -> {
                                            val isEntryHighlighted = item.entry.id == highlightedEntryId || item.alternatives.any { it.id == highlightedEntryId }
                                            val boundsHolder = remember { BoundsHolder() }
                                            Column(
                                                modifier = Modifier
                                                    .jumpHighlight(active = isEntryHighlighted)
                                                    .onGloballyPositioned { coords ->
                                                        val rect = coords.boundsInWindow()
                                                        boundsHolder.bounds = OriginBounds(
                                                            left = rect.left.toInt(),
                                                            top = rect.top.toInt(),
                                                            right = rect.right.toInt(),
                                                            bottom = rect.bottom.toInt(),
                                                        )
                                                    }
                                            ) {
                                                SwipeToSave(entry = item.entry) {
                                                    EntryRow(
                                                        entry = item.entry,
                                                        alternatives = item.alternatives,
                                                        newAddedOn = state.newBadges[item.entry.id],
                                                        onOpenUrl = { linkOpener.openUrl(it, item.entry.id, boundsHolder.bounds) },
                                                        onShowSnackbar = onShowSnackbar,
                                                        markSaved = true,
                                                    )
                                                }
                                                val nextItem = state.items.getOrNull(index + 1)
                                                if (!websiteStyle && nextItem is SectionItem.EntryItem) {
                                                    HorizontalDivider(
                                                        modifier = Modifier.padding(start = 16.dp),
                                                        thickness = 0.5.dp,
                                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                                    )
                                                }
                                            }
                                        }
                                        is SectionItem.NoteItem -> {
                                            NoteCallout(note = item.note)
                                        }
                                        is SectionItem.MoreGroup -> {
                                            val boundsHolder = remember { BoundsHolder() }
                                            MoreGroupRow(
                                                entries = item.entries,
                                                onOpenUrl = { linkOpener.openUrl(it, originBounds = boundsHolder.bounds) },
                                                modifier = Modifier.onGloballyPositioned { coords ->
                                                    val rect = coords.boundsInWindow()
                                                    boundsHolder.bounds = OriginBounds(
                                                        left = rect.left.toInt(),
                                                        top = rect.top.toInt(),
                                                        right = rect.right.toInt(),
                                                        bottom = rect.bottom.toInt(),
                                                    )
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            if (showQuittingFooter) {
                                item(key = "nsfw_quitting_footer") {
                                    NsfwQuittingFooter(
                                        onClick = { linkOpener.openUrl(NSFW_QUITTING_URL) },
                                    )
                                }
                            }
                        }
                    }
                }
                }
                if (isNsfw && state.nsfwStatus != NsfwScreenStatus.DISABLED) {
                    val pullRefreshState = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.refresh() },
                        state = pullRefreshState,
                        indicator = {
                            PullToRefreshDefaults.Indicator(
                                state = pullRefreshState,
                                isRefreshing = state.isRefreshing,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = innerPadding.calculateTopPadding()),
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        sectionContent()
                    }
                } else {
                    sectionContent()
                }
            }
        }
    }

    if (websiteStyle) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = drawerState.isOpen,
            drawerContent = {
                ModalDrawerSheet(modifier = Modifier.widthIn(max = 320.dp)) {
                    Text(
                        text = "Sections",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
                    )
                    LazyColumn(
                        state = drawerListState,
                        contentPadding = PaddingValues(bottom = bottomBarPadding + 16.dp),
                    ) {
                        items(allSections, key = { it.id }) { section ->
                            NavigationDrawerItem(
                                label = { Text(section.displayTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = section.id == currentSectionId,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    if (section.id != currentSectionId) {
                                        nav.push(SectionNavKey(section.id))
                                    }
                                },
                                modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                            )
                        }
                    }
                }
            },
        ) {
            screen()
        }
    } else {
        screen()
    }

    val onOutlineSelect: (Heading) -> Unit = outlineSelect@{ heading ->
        showJumpBottomSheet = false
        showOnThisPage = false
        bottomBarController.show()
        val redirectCat = state.structure.categories.firstOrNull { it.heading.id == heading.id }
        if (redirectCat != null && openRedirect(redirectCat)) return@outlineSelect
        if (state.layout == SectionLayout.CATEGORIES) {
            val categoryHeadingId = findCategoryHeadingId(state.structure, heading.id)
            if (categoryHeadingId != null) {
                nav.push(
                    CategoryNavKey(
                        sectionId = state.section?.id ?: viewModel.sectionId,
                        categoryHeadingId = categoryHeadingId,
                        focusHeadingId = heading.id,
                    )
                )
            }
        } else {
            val targetIdx = state.items.indexOfFirst {
                it is SectionItem.HeadingItem && it.heading.id == heading.id
            }
            if (targetIdx != -1) {
                scope.launch {
                    listState.animateScrollToItem(targetIdx)
                }
            }
        }
    }

    if (showJumpBottomSheet) {
        JumpToHeadingBottomSheet(
            categories = state.structure.categories,
            currentCategoryId = currentCategoryHeadingId,
            onDismiss = { showJumpBottomSheet = false },
            onReturnToTop = {
                showJumpBottomSheet = false
                bottomBarController.show()
                scope.launch {
                    listState.animateScrollToItem(0)
                }
            },
            onSelectHeading = onOutlineSelect,
            headings = state.headings,
            sectionId = state.section?.id ?: viewModel.sectionId,
        )
    }

    if (showOnThisPage) {
        JumpToHeadingBottomSheet(
            categories = state.structure.categories,
            currentCategoryId = currentCategoryHeadingId,
            onDismiss = { showOnThisPage = false },
            onReturnToTop = {
                showOnThisPage = false
                bottomBarController.show()
                scope.launch {
                    listState.animateScrollToItem(0)
                }
            },
            onSelectHeading = onOutlineSelect,
            headings = state.headings,
            sectionId = state.section?.id ?: viewModel.sectionId,
            title = "On this page",
            onLongClickCategory = if (isNsfw) {
                null
            } else {
                { cat ->
                    showOnThisPage = false
                    actionsMenuCategoryIndex = state.structure.categories.indexOfFirst { it.heading.id == cat.heading.id }.takeIf { it >= 0 }
                }
            },
        )
    }

    if (showLegendBottomSheet) {
        LegendBottomSheet(
            starredOnly = state.starredOnly,
            showIndexes = state.showIndexes,
            onToggleStarredOnly = { viewModel.setStarredOnly(it) },
            onToggleShowIndexes = { viewModel.setShowIndexes(it) },
            onOpenFullLegend = {
                showLegendBottomSheet = false
                nav.push(LegendNavKey)
            },
            onDismiss = { showLegendBottomSheet = false },
        )
    }

    if (!isNsfw) {
    actionsMenuCategoryIndex?.let { index ->
        val category = state.structure.categories.getOrNull(index)
        if (category != null) {
            val catTitle = CrossLinks.splitLinkTitle(category.heading.title).first
            val tree = FollowTree(follows)
            val isCatFollowed = tree.isSubsectionFollowed(secId, category.heading.id)
            val isCatPinned = rememberIsPinned(container, secId, category.heading.id)

            SubsectionActionsMenu(
                title = catTitle,
                isFollowed = isCatFollowed,
                isPinned = isCatPinned,
                showPinAction = true,
                onToggleFollow = {
                    toggleSubsectionFollow(category.heading.id, catTitle)
                },
                onTogglePin = {
                    scope.launch {
                        if (isCatPinned) {
                            unpinItem(
                                container = container,
                                snackbarHostState = snackbarHostState,
                                haptics = haptics,
                                sectionId = secId,
                                headingId = category.heading.id,
                                title = catTitle,
                            )
                        } else {
                            pinItem(
                                container = container,
                                snackbarHostState = snackbarHostState,
                                sectionId = secId,
                                headingId = category.heading.id,
                                title = catTitle,
                            )
                        }
                    }
                },
                onDismiss = { actionsMenuCategoryIndex = null },
            )
        }
    }
    }

    if (promptState.showPrompt) {
        FollowNotifyPrompt(
            settingsRepository = container.settingsRepository,
            onDismiss = { promptState.showPrompt = false },
        )
    }

    UnsafeWarningDialog(linkOpener)
    CriticalNoteDialog(linkOpener)
}

internal fun sectionHideOnHomeLabel(isSectionHidden: Boolean): String =
    if (isSectionHidden) "Show on Home" else "Hide on Home"

internal fun sectionHideOnHomeSnackbar(nextHidden: Boolean): String =
    if (nextHidden) "Section hidden on Home" else "Section shown on Home"

