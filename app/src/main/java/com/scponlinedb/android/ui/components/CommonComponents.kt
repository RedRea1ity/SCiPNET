package com.scponlinedb.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scponlinedb.android.data.model.OriginBranch
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.ui.theme.LocalScpPalette

/**
 * Displays the Reading Wiki Site badge (e.g. 中文站, EN主站, JP原站, RU原站, DE原站).
 */
@Composable
fun SiteBadge(
    siteId: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalScpPalette.current
    val site = SiteRegistry.get(siteId)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(palette.crimsonSoft)
            .border(1.dp, palette.crimson.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = site.shortBadge,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = palette.crimson
        )
    }
}

/**
 * Displays the Origin Branch badge (e.g. 主站, 中分原创, 日分, 俄分, 德分)
 * cleanly separated from which language wiki is hosting the translation.
 */
@Composable
fun OriginBranchBadge(
    origin: OriginBranch,
    modifier: Modifier = Modifier
) {
    val palette = LocalScpPalette.current
    val accent = when (origin) {
        OriginBranch.CN -> palette.clearanceAmber
        OriginBranch.MAIN -> palette.inkSecondary
        else -> palette.statusGreen
    }
    val bg = when (origin) {
        OriginBranch.CN -> palette.clearanceAmberSoft
        OriginBranch.MAIN -> palette.bgElevated
        else -> palette.statusGreenSoft
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(bg)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = origin.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent
        )
    }
}

@Composable
fun RatingBadge(
    rating: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalScpPalette.current
    val color = if (rating >= 0) palette.statusGreen else palette.statusRed
    val bg = if (rating >= 0) palette.statusGreenSoft else palette.crimsonSoft
    val formatted = if (rating >= 0) "+$rating" else rating.toString()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(bg)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(3.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = formatted,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
fun StatusChip(
    label: String,
    color: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(backgroundColor)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(3.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}

@Composable
fun SectionRuleHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalScpPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(14.dp)
                        .background(palette.crimson)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary
                )
            }
            trailing?.invoke()
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.border)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DossierItemRow(
    site: String,
    slug: String,
    title: String,
    subtitle: String = "",
    rating: Int? = null,
    tags: List<String> = emptyList(),
    metaLine: String? = null,
    dimmed: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalScpPalette.current
    val origin = OriginBranch.detectFromSlug(slug, site)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = palette.bgSurface,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SiteBadge(siteId = site)
                OriginBranchBadge(origin = origin)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (dimmed) palette.inkMuted else palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (rating != null) {
                    RatingBadge(rating = rating)
                }
                trailing?.invoke()
            }

            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = metaLine ?: "/$slug",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tags.take(3).forEach { tag ->
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(palette.bgElevated)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DossierMessageBox(
    title: String,
    message: String,
    primaryLabel: String? = null,
    onPrimaryClick: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalScpPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.bgSurface,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
            if (primaryLabel != null || secondaryLabel != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    if (primaryLabel != null && onPrimaryClick != null) {
                        Button(
                            onClick = onPrimaryClick,
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.crimson)
                        ) {
                            Text(primaryLabel, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (secondaryLabel != null && onSecondaryClick != null) {
                        OutlinedButton(
                            onClick = onSecondaryClick,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, palette.borderStrong)
                        ) {
                            Text(secondaryLabel, color = palette.inkPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format("%.2f MB", mb)
}
