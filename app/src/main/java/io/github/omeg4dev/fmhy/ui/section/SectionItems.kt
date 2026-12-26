package io.github.omeg4dev.fmhy.ui.section

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WarningAmber
import io.github.omeg4dev.fmhy.ui.common.EmptyState
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import io.github.omeg4dev.fmhy.ui.common.rememberHaptics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.omeg4dev.fmhy.R
import io.github.omeg4dev.fmhy.browser.BoundsHolder
import io.github.omeg4dev.fmhy.browser.OriginBounds
import io.github.omeg4dev.fmhy.data.link.CrossLinks
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.model.Heading
import io.github.omeg4dev.fmhy.data.model.Note
import io.github.omeg4dev.fmhy.data.model.SectionItem
import io.github.omeg4dev.fmhy.ui.common.CalloutBox
import io.github.omeg4dev.fmhy.ui.common.MarkdownText
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import io.github.omeg4dev.fmhy.FmhyApp
import io.github.omeg4dev.fmhy.ui.common.UnsafeWarningDialog
import io.github.omeg4dev.fmhy.ui.common.CriticalNoteDialog
import io.github.omeg4dev.fmhy.ui.common.LocalCrossLinks
import io.github.omeg4dev.fmhy.ui.common.SectionNamePrefs
import io.github.omeg4dev.fmhy.ui.common.rememberLinkOpener as rememberAppContainerLinkOpener

@Composable
private fun rememberLinkOpener(): (String) -> Unit {
    val context = LocalContext.current
    val container = (context.applicationContext as? FmhyApp)?.container
    if (container != null) {
        val opener = rememberAppContainerLinkOpener(container, onShowSnackbar = {})
        UnsafeWarningDialog(opener)
        CriticalNoteDialog(opener)
        val lambda: (String) -> Unit = { url -> opener.openUrl(url) }
        return lambda
    } else {
        return { url: String ->
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (_: Exception) {}
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeadingHeader(
    heading: Heading,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    isFirstItem: Boolean = false,
    entryCount: Int? = null,
    onOpenUrl: (String) -> Unit = {},
    flag: String? = null,
    sectionId: String? = null,
    onLongClick: (() -> Unit)? = null,
    redirectLabel: String? = null,
) {
    val (splitTitle, url) = remember(heading.title) { CrossLinks.splitLinkTitle(heading.title) }
    val effectiveFlag = flag ?: if (heading.level == 1) flagFor(sectionId, heading.title) else null
    val displayTitle = if (effectiveFlag != null && heading.level == 1) "$effectiveFlag $splitTitle" else splitTitle

    val clickModifier = when {
        url != null && onLongClick != null -> Modifier.combinedClickable(
            onClick = { onOpenUrl(url) },
            onLongClick = onLongClick,
        )
        url != null -> Modifier.clickable { onOpenUrl(url) }
        onLongClick != null -> Modifier.combinedClickable(
            onClick = {},
            onLongClick = onLongClick,
        )
        else -> Modifier
    }

    when (heading.level) {
        1 -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = if (isFirstItem) 12.dp else 32.dp,
                        bottom = 8.dp,
                    )
            ) {
                // Stronger than the subcategory banner (10 % tint, no border): 18 % primary wash plus a hairline primary border.
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(clickModifier),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .jumpHighlight(active = isHighlighted, shape = RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (url != null) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            val pillText = redirectLabel ?: entryCount?.let { "$it sites" }
                            if (pillText != null) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    shape = CircleShape,
                                ) {
                                    Text(
                                        text = pillText,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        2 -> {
            val bannerShape = RoundedCornerShape(12.dp)
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = if (isFirstItem) 12.dp else 32.dp,
                        bottom = 8.dp,
                    )
                    .clip(bannerShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                    .jumpHighlight(active = isHighlighted, shape = bannerShape)
                    .then(clickModifier)
                    .semantics { heading() },
            ) {
                // Accent bar: 4 dp wide, inset 8 dp from top/bottom of banner, 10 dp from start edge
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(start = 10.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(4.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(2.dp),
                            )
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = splitTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (url != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        else -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .jumpHighlight(active = isHighlighted)
                    .then(if (url != null) Modifier.clickable { onOpenUrl(url) } else Modifier)
                    .padding(
                        start = 28.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = 4.dp,
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = splitTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (url != null) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NoteCallout(
    note: Note,
    modifier: Modifier = Modifier,
    onOpenUrl: ((String) -> Unit)? = null,
) {
    val defaultOpenUrl = rememberLinkOpener()
    val openUrl = onOpenUrl ?: defaultOpenUrl
    var expanded by remember { mutableStateOf(false) }
    var hasOverflow by remember { mutableStateOf(false) }

    val isWarning = remember(note.textMd) {
        note.textMd.trim().trimStart('*').trimStart().startsWith("warning", ignoreCase = true)
    }
    val type = if (isWarning) "WARNING" else "TIP"

    CalloutBox(
        type = type,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .then(if (hasOverflow) Modifier.clickable { expanded = !expanded } else Modifier),
    ) {
        MarkdownText(
            markdown = note.textMd,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = if (expanded) TextOverflow.Clip else TextOverflow.Ellipsis,
            onOpenUrl = { openUrl(it) },
            onTextLayout = { layoutResult ->
                if (!expanded && layoutResult.hasVisualOverflow) {
                    hasOverflow = true
                }
            },
        )
        if (hasOverflow) {
            Text(
                text = if (expanded) "Show less" else "Show more",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoreGroupRow(
    entries: List<Entry>,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "more_icon_rotation",
    )

    val rowBoundsHolder = remember { BoundsHolder() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInWindow()
                rowBoundsHolder.bounds = OriginBounds(
                    left = rect.left.toInt(),
                    top = rect.top.toInt(),
                    right = rect.right.toInt(),
                    bottom = rect.bottom.toInt(),
                )
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { expanded = !expanded }
        ) {
            Text(
                text = "More · ${entries.size}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rotation },
            )
        }

        if (!expanded) {
            val previewText = remember(entries) {
                entries.joinToString(" · ") { it.name }
            }
            Text(
                text = previewText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clickable { expanded = true }
            )
        } else {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                entries.forEach { entry ->
                    AssistChip(
                        onClick = { onOpenUrl(entry.url) },
                        label = { Text(entry.name, style = MaterialTheme.typography.labelLarge) },
                        border = null,
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun SubsectionBell(
    isFollowed: Boolean,
    subsectionTitle: String,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onToggleFollow,
        modifier = modifier.size(40.dp),
    ) {
        Icon(
            imageVector = if (isFollowed) Icons.Filled.Notifications else Icons.Outlined.Notifications,
            contentDescription = if (isFollowed) "Unfollow $subsectionTitle" else "Follow $subsectionTitle",
            modifier = Modifier.size(20.dp),
            tint = if (isFollowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
    }
}

@Composable
fun WebsiteSectionRow(
    onOpenMenu: () -> Unit,
    onOpenOnThisPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(8.dp))
                .semantics { contentDescription = "Menu" }
                .clickable(
                    role = Role.Button,
                    onClick = onOpenMenu,
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Menu,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Menu",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Spacer(Modifier.weight(1f))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(8.dp))
                .semantics { contentDescription = "On this page" }
                .clickable(
                    role = Role.Button,
                    onClick = onOpenOnThisPage,
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = "On this page",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SubsectionLine(
    categories: List<Category>,
    sectionId: String?,
    selectedIndex: Int,
    isFollowed: Boolean,
    onToggleFollow: () -> Unit,
    onSelectCategory: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onLongClickCategory: ((Int) -> Unit)? = null,
    showFollowBell: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val crossLinks = LocalCrossLinks.current
    val activeIndex = if (selectedIndex in categories.indices) selectedIndex else 0
    val currentCategory = categories.getOrNull(activeIndex)
    val currentCleanTitle = currentCategory?.let { CrossLinks.splitLinkTitle(it.heading.title).first }.orEmpty()
    val currentTitle = currentCategory?.let { cat ->
        val raw = CrossLinks.splitLinkTitle(cat.heading.title).first
        flagFor(sectionId, cat.heading.title)?.let { flag -> "$flag $raw" } ?: raw
    }.orEmpty()

    Box(
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .semantics {
                        contentDescription = "Choose subsection"
                    }
                    .clickable(
                        role = Role.Button,
                        onClick = { expanded = true },
                    )
                    .padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = currentTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (showFollowBell) {
                SubsectionBell(
                    isFollowed = isFollowed,
                    subsectionTitle = currentCleanTitle,
                    onToggleFollow = onToggleFollow,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
        ) {
            categories.forEachIndexed { index, category ->
                val isSelected = index == activeIndex
                val rawTitle = CrossLinks.splitLinkTitle(category.heading.title).first
                val titleWithFlag = flagFor(sectionId, category.heading.title)?.let { "$it $rawTitle" } ?: rawTitle
                val titleColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                val clickModifier = if (onLongClickCategory != null) {
                    Modifier.combinedClickable(
                        onClick = {
                            expanded = false
                            onSelectCategory(index)
                        },
                        onLongClick = {
                            expanded = false
                            onLongClickCategory(index)
                        },
                    )
                } else {
                    Modifier.clickable {
                        expanded = false
                        onSelectCategory(index)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .then(clickModifier)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .size(20.dp),
                        )
                    } else {
                        Spacer(modifier = Modifier.width(32.dp))
                    }

                    Text(
                        text = titleWithFlag,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    val redirect = remember(category, crossLinks, SectionNamePrefs.websiteNames) {
                        categoryRedirect(category, crossLinks)
                    }
                    Text(
                        text = redirect?.shortLabel ?: "${category.entryCount} sites",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 160.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CategoryChipRail(
    chips: List<String>,
    selectedIndex: Int,
    onSelectChip: (Int) -> Unit,
    modifier: Modifier = Modifier,
    railState: LazyListState = rememberLazyListState(),
    onLongClickChip: ((Int) -> Unit)? = null,
) {
    val haptics = rememberHaptics()

    LaunchedEffect(selectedIndex) {
        if (selectedIndex in chips.indices) {
            railState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
        }
    }

    LazyRow(
        state = railState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        itemsIndexed(chips) { index, title ->
            val isSelected = index == selectedIndex
            val containerColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    Color.Transparent
                },
                animationSpec = tween(180),
                label = "chip_bg",
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = tween(180),
                label = "chip_fg",
            )
            val border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

            val chipModifier = Modifier
                .minimumInteractiveComponentSize()
                .height(32.dp)
                .clip(CircleShape)
                .then(
                    if (onLongClickChip != null) {
                        Modifier.combinedClickable(
                            onClick = {
                                onSelectChip(index)
                            },
                            onLongClick = {
                                haptics.longPress()
                                onLongClickChip(index)
                            },
                        )
                    } else {
                        Modifier.clickable {
                            onSelectChip(index)
                        }
                    }
                )

            Surface(
                shape = CircleShape,
                color = containerColor,
                border = border,
                modifier = chipModifier,
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = textColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

sealed interface OutlineItem {
    data object ReturnToTop : OutlineItem
    data class CategoryItem(val category: Category) : OutlineItem
    data class SubHeadingItem(val heading: Heading, val relativeLevel: Int) : OutlineItem
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun JumpToHeadingBottomSheet(
    categories: List<Category>,
    currentCategoryId: String?,
    onDismiss: () -> Unit,
    onSelectHeading: (Heading) -> Unit,
    onReturnToTop: () -> Unit = {},
    headings: List<Heading> = emptyList(),
    sectionId: String? = null,
    title: String = "Outline",
    onLongClickCategory: ((Category) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val crossLinks = LocalCrossLinks.current

    val outlineItems = remember(categories) {
        buildList {
            add(OutlineItem.ReturnToTop)
            val hasLevel1 = categories.any { it.heading.level == 1 }
            val baseLevel = if (hasLevel1) 1 else 2
            for (category in categories) {
                add(OutlineItem.CategoryItem(category))
                for (sub in category.subHeadings) {
                    val relLevel = (sub.level - baseLevel).coerceAtLeast(1)
                    add(OutlineItem.SubHeadingItem(sub, relLevel))
                }
            }
        }
    }

    val currentCategoryIndex = remember(outlineItems, currentCategoryId) {
        if (currentCategoryId == null) 0
        else {
            val idx = outlineItems.indexOfFirst {
                it is OutlineItem.CategoryItem && it.category.heading.id == currentCategoryId
            }
            if (idx != -1) idx else 0
        }
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentCategoryIndex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            ) {
                items(
                    count = outlineItems.size,
                    key = { idx ->
                        when (val item = outlineItems[idx]) {
                            is OutlineItem.ReturnToTop -> "return_to_top"
                            is OutlineItem.CategoryItem -> "cat_${item.category.heading.id}"
                            is OutlineItem.SubHeadingItem -> "sub_${item.heading.id}"
                        }
                    }
                ) { idx ->
                    when (val item = outlineItems[idx]) {
                        is OutlineItem.ReturnToTop -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onReturnToTop() }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerticalAlignTop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Return to top",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        is OutlineItem.CategoryItem -> {
                            val category = item.category
                            val isCurrentCategory = category.heading.id == currentCategoryId
                            val (splitTitle, _) = remember(category.heading.title) {
                                CrossLinks.splitLinkTitle(category.heading.title)
                            }
                            val flag = remember(category.heading.title, sectionId) {
                                flagFor(sectionId, category.heading.title)
                            }
                            val titleWithFlag = if (flag != null) "$flag $splitTitle" else splitTitle
                            val rowBg = if (isCurrentCategory) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                Color.Transparent
                            }
                            val textColor = if (isCurrentCategory) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                            val countColor = if (isCurrentCategory) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            val categoryClickModifier = if (onLongClickCategory != null) {
                                Modifier.combinedClickable(
                                    onClick = { onSelectHeading(category.heading) },
                                    onLongClick = { onLongClickCategory(category) },
                                )
                            } else {
                                Modifier.clickable { onSelectHeading(category.heading) }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(color = rowBg, shape = MaterialTheme.shapes.small)
                                    .then(categoryClickModifier)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = titleWithFlag,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                val redirect = remember(category, crossLinks, SectionNamePrefs.websiteNames) {
                                    categoryRedirect(category, crossLinks)
                                }
                                Text(
                                    text = redirect?.shortLabel ?: "${category.entryCount} sites",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = countColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .padding(start = 8.dp)
                                        .widthIn(max = 160.dp),
                                )
                            }
                        }
                        is OutlineItem.SubHeadingItem -> {
                            val heading = item.heading
                            val (splitTitle, _) = remember(heading.title) {
                                CrossLinks.splitLinkTitle(heading.title)
                            }
                            val isLevel3 = item.relativeLevel >= 2
                            val indentDp = if (isLevel3) 32.dp else 16.dp
                            val textStyle = if (isLevel3) {
                                MaterialTheme.typography.bodySmall
                            } else {
                                MaterialTheme.typography.bodyMedium
                            }
                            val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawBehind {
                                        val strokeWidth = 1.dp.toPx()
                                        val x1 = 12.dp.toPx()
                                        drawLine(
                                            color = outlineVariantColor,
                                            start = Offset(x1, 0f),
                                            end = Offset(x1, size.height),
                                            strokeWidth = strokeWidth,
                                        )
                                        if (isLevel3) {
                                            val x2 = 28.dp.toPx()
                                            drawLine(
                                                color = outlineVariantColor,
                                                start = Offset(x2, 0f),
                                                end = Offset(x2, size.height),
                                                strokeWidth = strokeWidth,
                                            )
                                        }
                                    }
                                    .clickable { onSelectHeading(heading) }
                                    .padding(
                                        start = 12.dp + indentDp,
                                        end = 12.dp,
                                        top = 8.dp,
                                        bottom = 8.dp,
                                    ),
                            ) {
                                Text(
                                    text = splitTitle,
                                    style = textStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegendBottomSheet(
    starredOnly: Boolean,
    showIndexes: Boolean,
    onToggleStarredOnly: (Boolean) -> Unit,
    onToggleShowIndexes: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onOpenFullLegend: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Legend",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )

            val legendItems = listOf(
                R.drawable.ic_marker_index to "Indexes — sites that list other sites",
                R.drawable.ic_marker_section_link to "Section links — opens another part of FMHY",
                R.drawable.ic_marker_star to "Recommended",
                R.drawable.ic_marker_top to "Top pick",
            )

            legendItems.forEach { (drawableRes, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                ) {
                    Image(
                        painter = painterResource(drawableRes),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            TextButton(
                onClick = onOpenFullLegend,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Text("All icons…")
            }

            Text(
                text = "Options",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
            )

            ListItem(
                headlineContent = {
                    Text("Starred only")
                },
                supportingContent = {
                    Text("Show only sites FMHY recommends (⭐ / 🌟)")
                },
                trailingContent = {
                    Switch(
                        checked = starredOnly,
                        onCheckedChange = null,
                    )
                },
                modifier = Modifier.toggleable(
                    value = starredOnly,
                    role = Role.Switch,
                    onValueChange = onToggleStarredOnly,
                ),
            )

            ListItem(
                headlineContent = {
                    Text("Show indexes")
                },
                supportingContent = {
                    Text("Include 🌐 index sites that list other sites")
                },
                trailingContent = {
                    Switch(
                        checked = showIndexes,
                        onCheckedChange = null,
                    )
                },
                modifier = Modifier.toggleable(
                    value = showIndexes,
                    role = Role.Switch,
                    onValueChange = onToggleShowIndexes,
                ),
            )
        }
    }
}

@Composable
fun FilterEmptyState(
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmptyState(
        icon = Icons.Outlined.StarBorder,
        title = "No starred sites here",
        actionLabel = "Show all sites",
        onAction = onShowAll,
        modifier = modifier,
    )
}

@Composable
fun NsfwStatusMessage(
    status: NsfwScreenStatus,
    onRetry: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onUseMobileData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (status) {
                NsfwScreenStatus.DISABLED -> {
                    Text(
                        text = "Turn on \"Show NSFW link\" in Settings > Home",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                NsfwScreenStatus.WAITING_FOR_WIFI -> {
                    Text(
                        text = "Waiting for Wi-Fi",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = onUseMobileData) {
                        Text("Use mobile data this time")
                    }
                }
                NsfwScreenStatus.FAILED -> {
                    Text(
                        text = "Couldn't load the NSFW list",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = onRetry) {
                            Text("Retry")
                        }
                        TextButton(onClick = onOpenInBrowser) {
                            Text("Open in browser")
                        }
                    }
                }
                NsfwScreenStatus.NONE -> Unit
            }
        }
    }
}

@Composable
fun NsfwQuittingFooter(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = "Need help quitting porn?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


/** First row of the NSFW section: says which categories the mandatory filter leaves out, links FMHY's full list. */
@Composable
fun NsfwLeakNote(
    onOpenFullList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Leak, rip and cam-recording sites are left out here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onOpenFullList)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = "Full list on FMHY",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        )
    }
}
