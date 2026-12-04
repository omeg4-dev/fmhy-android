package io.github.omeg4dev.fmhy.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.indication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RemoveModerator
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.omeg4dev.fmhy.R
import io.github.omeg4dev.fmhy.browser.download.ActiveSummary
import io.github.omeg4dev.fmhy.browser.download.CheckChipTone
import io.github.omeg4dev.fmhy.browser.download.chipColors
import io.github.omeg4dev.fmhy.data.BookmarksRepository
import io.github.omeg4dev.fmhy.data.ToolbarPosition
import io.github.omeg4dev.fmhy.ui.common.Motion
import io.github.omeg4dev.fmhy.ui.common.rememberHaptics
import io.github.omeg4dev.fmhy.ui.vpn.ConnectionLevel
import io.github.omeg4dev.fmhy.ui.vpn.ConnectionSafety
import io.github.omeg4dev.fmhy.ui.vpn.connectionColor
import io.github.omeg4dev.fmhy.work.VpnState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private object ToolbarDimens {
    val barHeight = 64.dp
    val barPaddingH = 4.dp
    val barPaddingV = 4.dp
    val findBarStartPadding = 8.dp
    val findBarEndPadding = 4.dp
    val findBarVerticalPadding = 8.dp
    val touchTarget = 48.dp
    val logoSize = 28.dp
    // Half pill behind the logo: starts at the screen edge (bleeds through the row padding) and ends 6 dp
    // before the address pill.
    val logoTabWidth = 46.dp
    val logoTabShape = RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 22.dp, bottomEnd = 22.dp)
    // The play triangle sits right of its circle's centre; this moves it back to the half pill's centre.
    val logoTabNudge = (-2).dp
    val outerGlyph = 24.dp
    val pillGlyph = 20.dp
    val pillHeight = 44.dp
    val pillCorner = 22.dp
    val pillBadgeStartPadding = 4.dp
    val pillBlankStartPadding = 12.dp
    val pillEndPadding = 4.dp
    val pillTextGap = 8.dp
    val tabsSpacer = 4.dp
    val badgeSize = 32.dp
    val badgeRingSize = 28.dp
    val badgeRingStroke = 2.dp
    val badgeDotSize = 13.dp
    // Inside the ring (inner diameter 24 dp): a 16 dp square favicon fits whole, so nothing is cropped.
    val badgeFavicon = 16.dp
    val badgeFaviconCorner = 3.dp
    val badgeGlyph = 18.dp
    val badgeDotOutset = 2.dp
    val badgeDotBorder = 2.dp
    val badgeDotGlyphSize = 9.dp
    val smartSlotWidth = 40.dp
    val downloadRingSize = 18.dp
    val downloadRingStroke = 2.dp
    val downloadArrowSize = 12.dp
    val shieldBadgeMinWidth = 16.dp
    val shieldBadgeMinHeight = 13.dp
    val shieldBadgeCorner = 6.5.dp
    val shieldBadgeOffsetX = 7.dp
    val shieldBadgeOffsetY = (-6).dp
    val shieldBadgePaddingH = 3.dp
    val shieldBadgeTextSize = 9.5.sp
    val shieldBadgeLineHeight = 10.sp
    val tabsBoxSize = 20.dp
    val tabsBoxCorner = 6.dp
    val tabsBoxStroke = 2.dp
    val progressHeight = 2.dp
    val hairlineThickness = 1.dp
}

@Composable
fun BrowserToolbar(
    tab: TabState?,
    tabs: List<TabState> = emptyList(),
    tabCount: Int = tabs.size,
    tabPulseKey: Int = 0,
    toolbarPosition: ToolbarPosition = ToolbarPosition.TOP,
    isFindMode: Boolean = false,
    findQuery: String = "",
    findActiveIndex: Int = 0,
    findTotalMatches: Int = 0,
    showBlockedCount: Boolean = true,
    isSaved: Boolean = false,
    connectionVpn: VpnState? = null,
    orbotProxy: Boolean = false,
    onConnectionClick: () -> Unit = {},
    onShieldClick: () -> Unit = {},
    onAddressClick: () -> Unit = {},
    onTabsClick: () -> Unit = {},
    onReloadClick: () -> Unit = {},
    onStopClick: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onForwardClick: () -> Unit = {},
    onBackToFmhyClick: () -> Unit = {},
    onNewTabClick: (isPrivate: Boolean) -> Unit = {},
    onFindInPageClick: () -> Unit = {},
    onSavePictureClick: () -> Unit = {},
    onFindQueryChange: (String) -> Unit = {},
    onFindNext: () -> Unit = {},
    onFindPrevious: () -> Unit = {},
    onFindClose: () -> Unit = {},
    onToggleDesktop: () -> Unit = {},
    onSetZoom: (Float) -> Unit = {},
    onSetPlaybackSpeed: (Float) -> Unit = {},
    onToggleBookmark: () -> Unit = {},
    onSelectTab: (Long) -> Unit = {},
    onCopyLink: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onOpenInBrowserClick: () -> Unit = {},
    onReportProblem: () -> Unit = {},
    onDownloadsClick: () -> Unit = {},
    downloadSummary: ActiveSummary? = null,
    onDownloadsRingClick: () -> Unit = {},
    showVideoButton: Boolean = false,
    onVideoClick: () -> Unit = {},
    /** Unified site badge host (owns FMHY status popup, VT lookup, and click handling). */
    siteBadge: @Composable (
        tab: TabState,
        onConnectionClick: () -> Unit,
        badge: @Composable (statusDot: SiteStatusDot?) -> Unit,
    ) -> Unit = { _, _, badge -> badge(null) },
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    var showMenuSheet by remember { mutableStateOf(false) }

    val pulseScale = remember { Animatable(1f) }
    LaunchedEffect(tabPulseKey) {
        if (tabPulseKey == 0) return@LaunchedEffect
        pulseScale.snapTo(1f)
        pulseScale.animateTo(
            targetValue = 1.3f,
            animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        )
        pulseScale.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        )
    }

    val animatedProgress by animateFloatAsState(
        targetValue = if (tab?.isLoading == true) tab.progress.coerceIn(0.05f, 1f) else 0f,
        animationSpec = Motion.standard(),
        label = "toolbarProgress",
    )

    // The toolbar is a plain background, not a Surface, and the activity's root Surface is transparent,
    // so untinted icons would resolve LocalContentColor to black. Pin it to the theme.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        // Inner edge hairline / loading line for BOTTOM position (at the top of the toolbar)
        if (toolbarPosition == ToolbarPosition.BOTTOM) {
            ToolbarEdgeLine(isLoading = tab?.isLoading == true, progress = animatedProgress)
        }

        if (isFindMode) {
            FindInPageBar(
                query = findQuery,
                activeIndex = findActiveIndex,
                totalMatches = findTotalMatches,
                onQueryChange = onFindQueryChange,
                onNext = onFindNext,
                onPrevious = onFindPrevious,
                onClose = onFindClose,
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ToolbarDimens.barHeight)
                    .padding(horizontal = ToolbarDimens.barPaddingH, vertical = ToolbarDimens.barPaddingV),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Back to FMHY: a black half pill that grows out of the screen edge (flat start, round end,
                // pill height), with the vector logo on it. The 48 dp box is the touch target; the press
                // ripple is drawn on the half pill itself so the feedback follows its shape.
                val logoInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(ToolbarDimens.touchTarget)
                        .clickable(
                            interactionSource = logoInteraction,
                            indication = null,
                            onClick = onBackToFmhyClick,
                            role = Role.Button,
                        )
                        .semantics { contentDescription = "Back to FMHY" },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .offset(x = -ToolbarDimens.barPaddingH)
                            .width(ToolbarDimens.logoTabWidth)
                            .height(ToolbarDimens.pillHeight)
                            .clip(ToolbarDimens.logoTabShape)
                            .background(Color.Black)
                            .indication(logoInteraction, ripple(color = Color.White)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_fmhy_logo),
                            contentDescription = null, // description is on the outer Box
                            // Shifted so the play triangle (not its invisible black circle) is centred in the half pill.
                            modifier = Modifier
                                .offset(x = ToolbarDimens.logoTabNudge)
                                .size(ToolbarDimens.logoSize),
                        )
                    }
                }

                // Forward: only when there is a page to go forward to; slides/fades so the address pill resizes smoothly.
                AnimatedVisibility(
                    visible = tab?.canGoForward == true,
                    enter = fadeIn(Motion.standard()) + expandHorizontally(Motion.standard()),
                    exit = fadeOut(Motion.standard()) + shrinkHorizontally(Motion.standard()),
                ) {
                    IconButton(onClick = onForwardClick, modifier = Modifier.size(ToolbarDimens.touchTarget)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Forward",
                            modifier = Modifier.size(ToolbarDimens.outerGlyph),
                        )
                    }
                }

                // Address pill (weight 1, swipe tabs)
                AddressPill(
                    tab = tab,
                    tabs = tabs,
                    showBlockedCount = showBlockedCount,
                    downloadSummary = downloadSummary,
                    onDownloadsRingClick = onDownloadsRingClick,
                    showVideoButton = showVideoButton,
                    onVideoClick = onVideoClick,
                    onStopClick = onStopClick,
                    onAddressClick = onAddressClick,
                    onShieldClick = onShieldClick,
                    onSelectTab = onSelectTab,
                    // Swiping on the last tab opens a new tab; it stays private when the current tab is private.
                    onNewTabSwipe = { onNewTabClick(tab?.isPrivate == true) },
                    siteBadge = siteBadge,
                    connectionVpn = connectionVpn,
                    orbotProxy = orbotProxy,
                    onConnectionClick = onConnectionClick,
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(ToolbarDimens.tabsSpacer))

                // Tabs counter: 48 dp clickable box with 20 dp rounded square (6 dp corner) outline 2 dp onSurface
                var showNewTabMenu by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .size(ToolbarDimens.touchTarget)
                        .combinedClickable(
                            role = Role.Button,
                            onClick = { onTabsClick() },
                            onLongClick = {
                                haptics.tick()
                                showNewTabMenu = true
                            },
                        )
                        .semantics { contentDescription = "Tabs, $tabCount open" },
                    contentAlignment = Alignment.Center,
                ) {
                    DropdownMenu(expanded = showNewTabMenu, onDismissRequest = { showNewTabMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("New tab") },
                            onClick = {
                                showNewTabMenu = false
                                onNewTabClick(false)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("New private tab") },
                            onClick = {
                                showNewTabMenu = false
                                onNewTabClick(true)
                            },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = pulseScale.value
                                scaleY = pulseScale.value
                            }
                            .size(ToolbarDimens.tabsBoxSize)
                            .border(
                                BorderStroke(ToolbarDimens.tabsBoxStroke, MaterialTheme.colorScheme.onSurface),
                                RoundedCornerShape(ToolbarDimens.tabsBoxCorner),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tabCountLabel(tabCount),
                            style = if (tabCount > 99) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                // Menu button (48 dp target)
                IconButton(
                    onClick = {
                        showMenuSheet = true
                    },
                    modifier = Modifier.size(ToolbarDimens.touchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Menu",
                        modifier = Modifier.size(ToolbarDimens.outerGlyph),
                    )
                }
            }
        }

        // Inner edge hairline / loading line for TOP position (at the bottom of the toolbar)
        if (toolbarPosition == ToolbarPosition.TOP) {
            ToolbarEdgeLine(isLoading = tab?.isLoading == true, progress = animatedProgress)
        }
    }
    }

    if (showMenuSheet) {
        val isBlank = tab == null || tab.url.isEmpty() || tab.url == "about:blank"
        BrowserMenuSheet(
            tab = tab,
            isSaved = isSaved,
            hasPage = !isBlank,
            hasWebAddress = tab?.hasWebAddress() == true,
            onDismiss = { showMenuSheet = false },
            onDownloads = {
                showMenuSheet = false
                onDownloadsClick()
            },
            onBackToFmhy = {
                showMenuSheet = false
                onBackToFmhyClick()
            },
            onBack = {
                showMenuSheet = false
                onBackClick()
            },
            onForward = {
                showMenuSheet = false
                onForwardClick()
            },
            onReload = {
                showMenuSheet = false
                onReloadClick()
            },
            onStop = {
                showMenuSheet = false
                onStopClick()
            },
            onShare = {
                showMenuSheet = false
                onShareClick()
            },
            onSave = {
                showMenuSheet = false
                onToggleBookmark()
            },
            onNewTab = {
                showMenuSheet = false
                onNewTabClick(false)
            },
            onNewPrivateTab = {
                showMenuSheet = false
                onNewTabClick(true)
            },
            onFindInPage = {
                showMenuSheet = false
                onFindInPageClick()
            },
            onSavePicture = {
                showMenuSheet = false
                onSavePictureClick()
            },
            onToggleDesktop = {
                showMenuSheet = false
                onToggleDesktop()
            },
            onSetZoom = onSetZoom,
            onSetPlaybackSpeed = { speed ->
                showMenuSheet = false
                onSetPlaybackSpeed(speed)
            },
            onCopyLink = {
                showMenuSheet = false
                onCopyLink()
            },
            onOpenInBrowser = {
                showMenuSheet = false
                onOpenInBrowserClick()
            },
            onSiteSettings = {
                showMenuSheet = false
                onShieldClick()
            },
            onReportProblem = {
                showMenuSheet = false
                onReportProblem()
            },
        )
    }
}

@Composable
private fun ToolbarEdgeLine(
    isLoading: Boolean,
    progress: Float,
) {
    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ToolbarDimens.progressHeight),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    } else {
        HorizontalDivider(
            thickness = ToolbarDimens.hairlineThickness,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun AddressPill(
    tab: TabState?,
    tabs: List<TabState>,
    showBlockedCount: Boolean,
    downloadSummary: ActiveSummary? = null,
    onDownloadsRingClick: () -> Unit = {},
    showVideoButton: Boolean = false,
    onVideoClick: () -> Unit = {},
    onStopClick: () -> Unit = {},
    onAddressClick: () -> Unit,
    onShieldClick: () -> Unit,
    onSelectTab: (Long) -> Unit,
    onNewTabSwipe: () -> Unit = {},
    siteBadge: @Composable (
        tab: TabState,
        onConnectionClick: () -> Unit,
        badge: @Composable (statusDot: SiteStatusDot?) -> Unit,
    ) -> Unit,
    connectionVpn: VpnState? = null,
    orbotProxy: Boolean = false,
    onConnectionClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val url = tab?.url.orEmpty()
    val isBlank = tab == null || url.isEmpty() || url == "about:blank"
    val isPrivate = tab?.isPrivate == true
    val isHttp = url.startsWith("http://", ignoreCase = true)
    // Ring around the site icon: colour = connection level; null when the setting is off or the page is not a web page
    val connection = if (!isBlank && tab?.interstitialState == null && tab?.showsBlockPage != true) {
        val proxyFailed = tab.rescueState?.kind == LoadFailureKind.PROXY
        connectionVpn?.let { ConnectionSafety.levelOf(url, it, orbotProxy, proxyFailed) }
    } else {
        null
    }

    val host = try {
        when {
            isBlank && isPrivate -> "Search privately"
            isBlank -> "Search or type link"
            else -> Uri.parse(url).host ?: url
        }
    } catch (_: Exception) {
        url
    }

    val pillBg = if (isPrivate) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val textColor = when {
        isPrivate -> MaterialTheme.colorScheme.onTertiaryContainer
        isBlank -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryTint = if (isPrivate) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    var pillWidthPx by remember { mutableFloatStateOf(0f) }
    val dragOffset = remember { Animatable(0f) }

    val currentIndex = tabs.indexOfFirst { it.id == tab?.id }
    val prevTab = if (currentIndex > 0) tabs[currentIndex - 1] else null
    val nextTab = if (currentIndex in 0 until tabs.size - 1) tabs[currentIndex + 1] else null

    val pillShape = RoundedCornerShape(ToolbarDimens.pillCorner)
    val activeSmartSlot = smartSlot(
        isBlank = isBlank,
        isLoading = tab?.isLoading == true,
        hasDownload = downloadSummary != null,
        showVideo = showVideoButton,
    )

    Box(
        modifier = modifier
            .height(ToolbarDimens.pillHeight)
            .clip(pillShape)
            .background(pillBg)
            .onSizeChanged { pillWidthPx = it.width.toFloat() }
            .pointerInput(tab?.id, tabs) {
                detectTapGestures(onTap = { onAddressClick() })
            }
            .pointerInput(tab?.id, tabs) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        scope.launch {
                            dragOffset.snapTo(dragOffset.value + dragAmount)
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            val threshold = pillWidthPx * 0.3f
                            when (TabsLogic.tabSwipeAction(dragOffset.value, threshold, prevTab != null, nextTab != null)) {
                                TabSwipe.PREVIOUS -> prevTab?.let { onSelectTab(it.id) }
                                TabSwipe.NEXT -> nextTab?.let { onSelectTab(it.id) }
                                TabSwipe.NEW_TAB -> if (tab != null) {
                                    haptics.tick()
                                    onNewTabSwipe()
                                }
                                TabSwipe.NONE -> Unit
                            }
                            dragOffset.animateTo(0f, Motion.standard())
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            dragOffset.animateTo(0f, Motion.standard())
                        }
                    },
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (!isBlank) ToolbarDimens.pillBadgeStartPadding else ToolbarDimens.pillBlankStartPadding,
                    end = ToolbarDimens.pillEndPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isBlank) {
                if (isPrivate) {
                    Icon(
                        imageVector = Icons.Outlined.PrivacyTip,
                        contentDescription = null,
                        modifier = Modifier.size(ToolbarDimens.pillGlyph),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(ToolbarDimens.pillGlyph),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                siteBadge(tab, onConnectionClick) { statusDot ->
                    SiteBadgeVisual(
                        tab = tab,
                        connection = connection,
                        isHttp = isHttp,
                        pillBg = pillBg,
                        statusDot = statusDot,
                    )
                }
            }

            Spacer(modifier = Modifier.width(ToolbarDimens.pillTextGap))

            // Host text with horizontal swipe translation
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds(),
            ) {
                Text(
                    text = host,
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(dragOffset.value.roundToInt(), 0) },
                )

                // Neighbor tab host sliding in during drag
                val neighborColor = if (isPrivate) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                if (dragOffset.value > 0 && prevTab != null && pillWidthPx > 0) {
                    val prevHost = try {
                        if (prevTab.url == "about:blank" || prevTab.url.isEmpty()) "New tab"
                        else Uri.parse(prevTab.url).host ?: prevTab.url
                    } catch (_: Exception) {
                        prevTab.url
                    }
                    Text(
                        text = prevHost,
                        style = MaterialTheme.typography.bodyLarge,
                        color = neighborColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset((dragOffset.value - pillWidthPx).roundToInt(), 0) },
                    )
                } else if (dragOffset.value < 0 && nextTab == null && tab != null && pillWidthPx > 0) {
                    // Last tab: the swipe opens a new tab, so say so while dragging.
                    Text(
                        text = if (tab.isPrivate) "New private tab" else "New tab",
                        style = MaterialTheme.typography.bodyLarge,
                        color = neighborColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset((dragOffset.value + pillWidthPx).roundToInt(), 0) },
                    )
                } else if (dragOffset.value < 0 && nextTab != null && pillWidthPx > 0) {
                    val nextHost = try {
                        if (nextTab.url == "about:blank" || nextTab.url.isEmpty()) "New tab"
                        else Uri.parse(nextTab.url).host ?: nextTab.url
                    } catch (_: Exception) {
                        nextTab.url
                    }
                    Text(
                        text = nextHost,
                        style = MaterialTheme.typography.bodyLarge,
                        color = neighborColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset((dragOffset.value + pillWidthPx).roundToInt(), 0) },
                    )
                }
            }

            SmartSlotAction(
                slot = activeSmartSlot,
                downloadFraction = downloadSummary?.fraction,
                stopTint = if (isPrivate) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface,
                videoTint = secondaryTint,
                onStopClick = onStopClick,
                onDownloadsRingClick = onDownloadsRingClick,
                onVideoClick = onVideoClick,
            )

            // Shield with optional blocked count pill (not shown on blank tabs)
            if (!isBlank) {
                val isBlockingOn = tab.sitePrefs?.adblock != false && tab.sitePrefs?.fixSite != true
                val badgeCount = shieldBadgeCount(
                    showBlockedCount = showBlockedCount,
                    blocked = tab.blocked,
                    isLoading = tab.isLoading,
                )
                ShieldPillButton(
                    isBlockingOn = isBlockingOn,
                    badgeCount = badgeCount,
                    onTint = secondaryTint,
                    onClick = onShieldClick,
                )
            }
        }
    }
}

@Composable
private fun SiteBadgeVisual(
    tab: TabState,
    connection: ConnectionLevel?,
    isHttp: Boolean,
    pillBg: Color,
    statusDot: SiteStatusDot?,
) {
    val isInterstitialOrBlock = tab.interstitialState != null || tab.showsBlockPage
    val ringColor = when {
        isInterstitialOrBlock -> null
        connection != null -> connectionColor(connection)
        isHttp -> MaterialTheme.colorScheme.error
        else -> null
    }
    Box(
        modifier = Modifier.size(ToolbarDimens.badgeSize),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(ToolbarDimens.badgeRingSize)
                .then(
                    if (ringColor != null) {
                        Modifier.border(ToolbarDimens.badgeRingStroke, ringColor, CircleShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            SiteBadgeGlyph(tab = tab, isInterstitialOrBlock = isInterstitialOrBlock)
        }
        Crossfade(
            targetState = statusDot,
            animationSpec = Motion.standard(),
            label = "siteStatusDot",
            // Pushed onto the ring so it never covers the site icon.
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = ToolbarDimens.badgeDotOutset, y = ToolbarDimens.badgeDotOutset),
        ) { dot ->
            if (dot != null) {
                SiteStatusDotBadge(dot = dot, borderColor = pillBg)
            }
        }
    }
}

@Composable
private fun SiteBadgeGlyph(
    tab: TabState,
    isInterstitialOrBlock: Boolean,
) {
    val glyphModifier = Modifier.size(ToolbarDimens.badgeGlyph)
    when {
        isInterstitialOrBlock -> Icon(
            imageVector = Icons.Outlined.WarningAmber,
            contentDescription = null,
            modifier = glyphModifier,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        tab.favicon != null && !tab.isPrivate -> Image(
            bitmap = tab.favicon.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .size(ToolbarDimens.badgeFavicon)
                .clip(RoundedCornerShape(ToolbarDimens.badgeFaviconCorner)),
        )
        tab.isPrivate -> Icon(
            imageVector = Icons.Outlined.PrivacyTip,
            contentDescription = null,
            modifier = glyphModifier,
            tint = MaterialTheme.colorScheme.primary,
        )
        else -> Icon(
            imageVector = Icons.Outlined.Public,
            contentDescription = null,
            modifier = glyphModifier,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SiteStatusDotBadge(
    dot: SiteStatusDot,
    borderColor: Color,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val fillColor = when (dot) {
        SiteStatusDot.STAR -> MaterialTheme.colorScheme.tertiary
        SiteStatusDot.CHECK -> MaterialTheme.colorScheme.primary
        SiteStatusDot.ALERT -> MaterialTheme.colorScheme.error
        SiteStatusDot.VT_CHECK -> chipColors(CheckChipTone.OK, isDark, MaterialTheme.colorScheme).second
    }
    val icon = when (dot) {
        SiteStatusDot.STAR -> Icons.Outlined.Star
        SiteStatusDot.CHECK, SiteStatusDot.VT_CHECK -> Icons.Outlined.Check
        SiteStatusDot.ALERT -> Icons.Outlined.PriorityHigh
    }
    Box(
        modifier = Modifier
            .size(ToolbarDimens.badgeDotSize)
            .background(fillColor, CircleShape)
            .border(ToolbarDimens.badgeDotBorder, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(ToolbarDimens.badgeDotGlyphSize),
            tint = MaterialTheme.colorScheme.surface,
        )
    }
}

@Composable
private fun SmartSlotAction(
    slot: SmartSlot?,
    downloadFraction: Float?,
    stopTint: Color,
    videoTint: Color,
    onStopClick: () -> Unit,
    onDownloadsRingClick: () -> Unit,
    onVideoClick: () -> Unit,
) {
    AnimatedVisibility(
        visible = slot != null,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val shownSlot = remember { mutableStateOf(slot) }
        if (slot != null) shownSlot.value = slot
        val current = shownSlot.value ?: return@AnimatedVisibility
        val description = when (current) {
            SmartSlot.STOP -> "Stop"
            SmartSlot.DOWNLOAD -> "Downloads"
            SmartSlot.VIDEO -> "Download video"
        }
        val onClick = when (current) {
            SmartSlot.STOP -> onStopClick
            SmartSlot.DOWNLOAD -> onDownloadsRingClick
            SmartSlot.VIDEO -> onVideoClick
        }
        Box(
            modifier = Modifier
                .width(ToolbarDimens.smartSlotWidth)
                .height(ToolbarDimens.touchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(targetState = current, label = "smartSlot") { active ->
                when (active) {
                    SmartSlot.STOP -> Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = null,
                        modifier = Modifier.size(ToolbarDimens.pillGlyph),
                        tint = stopTint,
                    )
                    SmartSlot.DOWNLOAD -> Box(contentAlignment = Alignment.Center) {
                        if (downloadFraction != null) {
                            CircularProgressIndicator(
                                progress = { downloadFraction },
                                modifier = Modifier.size(ToolbarDimens.downloadRingSize),
                                strokeWidth = ToolbarDimens.downloadRingStroke,
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(ToolbarDimens.downloadRingSize),
                                strokeWidth = ToolbarDimens.downloadRingStroke,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ArrowDownward,
                            contentDescription = null,
                            modifier = Modifier.size(ToolbarDimens.downloadArrowSize),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    SmartSlot.VIDEO -> Icon(
                        imageVector = Icons.Outlined.VideoFile,
                        contentDescription = null,
                        modifier = Modifier.size(ToolbarDimens.pillGlyph),
                        tint = videoTint,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShieldPillButton(
    isBlockingOn: Boolean,
    badgeCount: Int?,
    onTint: Color,
    onClick: () -> Unit,
) {
    val shieldIcon = if (isBlockingOn) Icons.Outlined.Shield else Icons.Outlined.RemoveModerator
    val shieldTint = if (isBlockingOn) onTint else MaterialTheme.colorScheme.error
    val description = if (badgeCount != null) "Shield, $badgeCount blocked" else "Shield"
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = shieldIcon,
                contentDescription = null,
                modifier = Modifier.size(ToolbarDimens.pillGlyph),
                tint = shieldTint,
            )
            if (badgeCount != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(
                            x = ToolbarDimens.shieldBadgeOffsetX,
                            y = ToolbarDimens.shieldBadgeOffsetY,
                        )
                        .defaultMinSize(
                            minWidth = ToolbarDimens.shieldBadgeMinWidth,
                            minHeight = ToolbarDimens.shieldBadgeMinHeight,
                        )
                        .clip(RoundedCornerShape(ToolbarDimens.shieldBadgeCorner))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = ToolbarDimens.shieldBadgePaddingH),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeCount.toString(),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = ToolbarDimens.shieldBadgeTextSize,
                        lineHeight = ToolbarDimens.shieldBadgeLineHeight,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun FindInPageBar(
    query: String,
    activeIndex: Int,
    totalMatches: Int,
    onQueryChange: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ToolbarDimens.barHeight)
            .padding(
                start = ToolbarDimens.findBarStartPadding,
                end = ToolbarDimens.findBarEndPadding,
                top = ToolbarDimens.findBarVerticalPadding,
                bottom = ToolbarDimens.findBarVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Pill shaped search input
        Row(
            modifier = Modifier
                .weight(1f)
                .height(ToolbarDimens.pillHeight)
                .clip(RoundedCornerShape(ToolbarDimens.pillCorner))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = ToolbarDimens.pillBlankStartPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                modifier = Modifier.size(ToolbarDimens.pillGlyph),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.width(ToolbarDimens.pillTextGap))

            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onNext() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                decorationBox = { innerTextField ->
                    if (query.isEmpty()) {
                        Text(
                            text = "Find in page",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    innerTextField()
                },
            )

            if (query.isNotEmpty()) {
                val matchText = if (totalMatches > 0) {
                    "${activeIndex + 1} / $totalMatches"
                } else {
                    "No matches"
                }
                val matchColor = if (totalMatches > 0) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                }
                Text(
                    text = matchText,
                    style = MaterialTheme.typography.bodySmall,
                    color = matchColor,
                )
            }
        }

        IconButton(onClick = onPrevious, modifier = Modifier.size(ToolbarDimens.touchTarget)) {
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowUp,
                contentDescription = "Previous",
                modifier = Modifier.size(ToolbarDimens.outerGlyph),
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(ToolbarDimens.touchTarget)) {
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = "Next",
                modifier = Modifier.size(ToolbarDimens.outerGlyph),
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.size(ToolbarDimens.touchTarget)) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close",
                modifier = Modifier.size(ToolbarDimens.outerGlyph),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    tab: TabState?,
    isSaved: Boolean,
    hasPage: Boolean = true,
    /** The tab shows a real web page: Share and Open in another browser need one. */
    hasWebAddress: Boolean = hasPage,
    onDismiss: () -> Unit,
    onDownloads: () -> Unit,
    onBackToFmhy: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onFindInPage: () -> Unit,
    onSavePicture: () -> Unit = {},
    onToggleDesktop: () -> Unit,
    onSetZoom: (Float) -> Unit = {},
    onSetPlaybackSpeed: (Float) -> Unit,
    onCopyLink: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onSiteSettings: () -> Unit,
    onReportProblem: () -> Unit = {},
) {
    val haptics = rememberHaptics()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            MenuActionRow(
                title = "Back to FMHY",
                onClick = onBackToFmhy,
                leading = {
                    Image(
                        painter = painterResource(R.drawable.fmhy_logo),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp).clip(CircleShape),
                    )
                },
            )

            // Top row: 5 icon buttons (Back, Forward, Reload/Stop, Share, Save/Saved)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Back
                MenuIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    label = "Back",
                    enabled = tab?.canGoBack == true,
                    onClick = {
                        onBack()
                    },
                )

                // Forward
                MenuIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    label = "Forward",
                    enabled = tab?.canGoForward == true,
                    onClick = {
                        onForward()
                    },
                )

                // Reload or Stop
                if (tab?.isLoading == true) {
                    MenuIconButton(
                        icon = Icons.Default.Close,
                        label = "Stop",
                        enabled = hasPage,
                        onClick = {
                            onStop()
                        },
                    )
                } else {
                    MenuIconButton(
                        icon = Icons.Default.Refresh,
                        label = "Reload",
                        enabled = hasPage,
                        onClick = {
                            onReload()
                        },
                    )
                }

                // Share
                MenuIconButton(
                    icon = Icons.Default.Share,
                    label = "Share",
                    enabled = hasWebAddress,
                    onClick = {
                        onShare()
                    },
                )

                // Save / Saved
                MenuIconButton(
                    icon = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    label = if (isSaved) "Saved" else "Save",
                    enabled = hasPage,
                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    onClick = {
                        if (isSaved) haptics.remove() else haptics.success()
                        onSave()
                    },
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Action rows (icon + text)
            MenuActionRow(
                icon = Icons.Default.Add,
                title = "New tab",
                onClick = {
                    onNewTab()
                },
            )

            MenuActionRow(
                icon = Icons.Default.Security,
                title = "New private tab",
                onClick = {
                    onNewPrivateTab()
                },
            )

            MenuActionRow(
                icon = Icons.Default.Search,
                title = "Find in page",
                enabled = hasPage,
                onClick = {
                    onFindInPage()
                },
            )

            MenuActionRow(
                icon = Icons.Default.Screenshot,
                title = "Save picture of page",
                enabled = hasPage,
                onClick = {
                    onSavePicture()
                },
            )

            MenuActionRow(
                icon = Icons.Default.Download,
                title = "Downloads",
                onClick = {
                    onDownloads()
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(enabled = hasPage) {
                        haptics.toggle(tab?.desktopSite != true)
                        onToggleDesktop()
                    }
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DesktopWindows,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = if (hasPage) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = "Desktop site",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (hasPage) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    )
                }

                Switch(
                    checked = tab?.desktopSite == true,
                    enabled = hasPage,
                    onCheckedChange = {
                        haptics.toggle(!it)
                        onToggleDesktop()
                    },
                )
            }

            if (hasPage) {
                val zoomLevel = tab?.zoomLevel ?: 1f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = "Zoom",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (ZoomLogic.showReset(zoomLevel)) {
                            TextButton(
                                onClick = {
                                    haptics.tick()
                                    onSetZoom(1.0f)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Text(text = "Reset", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        IconButton(
                            onClick = {
                                haptics.tick()
                                onSetZoom(ZoomLogic.stepDown(zoomLevel))
                            },
                            enabled = zoomLevel > ZoomLogic.MIN,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Text(
                                text = "−",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (zoomLevel > ZoomLogic.MIN) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                            )
                        }
                        Text(
                            text = ZoomLogic.label(zoomLevel),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        IconButton(
                            onClick = {
                                haptics.tick()
                                onSetZoom(ZoomLogic.stepUp(zoomLevel))
                            },
                            enabled = zoomLevel < ZoomLogic.MAX,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (zoomLevel < ZoomLogic.MAX) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                            )
                        }
                    }
                }
            }

            if (tab?.hasMedia == true) {
                PlaybackSpeedRow(
                    current = tab.playbackSpeed,
                    onSelect = { speed ->
                        onSetPlaybackSpeed(speed)
                    },
                )
            }

            MenuActionRow(
                icon = Icons.Default.ContentCopy,
                title = "Copy link",
                enabled = hasPage,
                onClick = {
                    onCopyLink()
                },
            )

            MenuActionRow(
                icon = Icons.Default.OpenInBrowser,
                title = "Open in another browser",
                enabled = hasWebAddress,
                onClick = {
                    onOpenInBrowser()
                },
            )

            MenuActionRow(
                icon = Icons.Default.Shield,
                title = "Site settings",
                enabled = hasPage,
                onClick = {
                    onSiteSettings()
                },
            )

            if (hasPage) {
                MenuActionRow(
                    icon = Icons.Default.BugReport,
                    title = "Report a problem with this page",
                    enabled = true,
                    onClick = {
                        onReportProblem()
                    },
                )
            }
        }
    }
}

@Composable
private fun MenuIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean = true,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(56.dp)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) tint else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlaybackSpeedRow(
    current: Float,
    onSelect: (Float) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable { open = true }
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Speed,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = "Playback speed",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = speedLabel(current),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            PLAYBACK_SPEEDS.forEach { speed ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = speedLabel(speed),
                            color = if (speed == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = {
                        open = false
                        onSelect(speed)
                    },
                )
            }
        }
    }
}

@Composable
private fun MenuActionRow(
    title: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        )
    }
}

@Composable
private fun MenuActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    MenuActionRow(
        title = title,
        enabled = enabled,
        onClick = onClick,
        leading = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
            )
        },
    )
}
