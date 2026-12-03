package io.github.omeg4dev.fmhy.ui.check

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.omeg4dev.fmhy.data.model.Entry
import io.github.omeg4dev.fmhy.data.model.Tier
import io.github.omeg4dev.fmhy.data.safety.SafeGuard
import io.github.omeg4dev.fmhy.data.safety.SafetyStatus
import io.github.omeg4dev.fmhy.data.safety.Verdict
import io.github.omeg4dev.fmhy.ui.common.EntryRow

private val AmberStarredColor = Color(0xFFFFC14D)
internal val WarningOrange = Color(0xFFF57C00)

@Composable
@ReadOnlyComposable
internal fun verdictIconAndTint(status: SafetyStatus): Pair<ImageVector, Color> = when (status) {
    SafetyStatus.FMHY_SITE -> Icons.Default.Verified to MaterialTheme.colorScheme.primary
    SafetyStatus.STARRED -> Icons.Default.Star to AmberStarredColor
    SafetyStatus.LISTED -> Icons.Default.CheckCircle to MaterialTheme.colorScheme.secondary
    SafetyStatus.DOMAIN_LISTED -> Icons.Default.Domain to MaterialTheme.colorScheme.secondary
    SafetyStatus.POTENTIALLY_UNSAFE -> Icons.Default.Warning to WarningOrange
    SafetyStatus.UNSAFE -> Icons.Default.Dangerous to MaterialTheme.colorScheme.error
    SafetyStatus.SEARCH_ENGINE -> Icons.Default.Search to MaterialTheme.colorScheme.outline
    SafetyStatus.NO_DATA -> Icons.AutoMirrored.Filled.HelpOutline to MaterialTheme.colorScheme.outline
    SafetyStatus.INVALID -> Icons.Default.LinkOff to MaterialTheme.colorScheme.outline
}

@Composable
internal fun VerdictHero(
    verdict: Verdict,
    modifier: Modifier = Modifier,
) {
    val (iconVector, iconTint) = verdictIconAndTint(verdict.status)
    val title = verdictTitle(verdict.status)
    val body = verdictBody(verdict)
    val checkedHost = verdict.host ?: verdict.input

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(iconTint.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(targetState = iconVector to iconTint, label = "verdictIcon") { (v, t) ->
                    Icon(
                        imageVector = v,
                        contentDescription = null,
                        tint = t,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (checkedHost.isNotBlank()) {
                    Text(
                        text = checkedHost,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun LookalikeBlock(
    verdict: Verdict,
    onOpenUrl: (String) -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (verdict.lookalikes.isEmpty()) return
    val firstLookalike = verdict.lookalikes.first()
    val firstHost = SafeGuard.extractHostFromUrl(firstLookalike.url) ?: firstLookalike.url
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Similar names on FMHY \u2014 ${firstLookalike.name} ($firstHost). Fake copies of popular sites are common; use the listed address.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
            Spacer(Modifier.height(8.dp))
            verdict.lookalikes.forEach { lookalikeEntry ->
                EntryRow(
                    entry = lookalikeEntry,
                    onOpenUrl = onOpenUrl,
                    onShowSnackbar = onShowSnackbar,
                )
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.2f),
                )
            }
        }
    }
}

@Composable
internal fun MatchRow(
    entry: Entry,
    sectionTitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val crumbs = remember(entry.id, sectionTitle) { matchBreadcrumb(sectionTitle, entry.headingPath) }
    val host = remember(entry.url) { SafeGuard.extractHostFromUrl(entry.url) ?: entry.url }
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (entry.tier != Tier.NORMAL) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Starred",
                        tint = AmberStarredColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = host,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (crumbs.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    crumbs.forEachIndexed { i, part ->
                        if (i > 0) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = part,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (i == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
        }
    }
}
