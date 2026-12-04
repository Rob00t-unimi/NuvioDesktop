package com.nuvio.app.features.streams

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.nuvioFocusBorder
import com.nuvio.app.core.ui.secondaryClickAt
import com.nuvio.app.core.ui.nuvioDesktopDragScroll
import com.nuvio.app.core.ui.SkeletonBlock
import com.nuvio.app.core.ui.nuvioFocusBorder
import com.nuvio.app.features.debrid.DebridProviders
import com.nuvio.app.isDesktop
import com.nuvio.app.features.usenet.isLabelBadge

internal val LocalStreamHighlight = staticCompositionLocalOf<(StreamItem) -> String?> { { null } }

internal data class SharedStream(
    val label: String,
    val stream: StreamItem,
)

internal val LocalSharedStream = staticCompositionLocalOf<SharedStream?> { null }

private fun pluginBadgeIconVector(badge: com.nuvio.app.features.plugins.PluginStreamBadge): androidx.compose.ui.graphics.vector.ImageVector? {
    val labelUpper = badge.label.uppercase()
    return when {
        "4K" in labelUpper || "2160" in labelUpper -> Icons.Rounded.HighQuality
        "1080" in labelUpper || "720" in labelUpper || "HD" in labelUpper -> Icons.Rounded.Hd
        "DV" == labelUpper || "DOLBY" in labelUpper || "HDR" in labelUpper -> Icons.Rounded.Movie
        "ATMOS" in labelUpper || "DD+" in labelUpper || "DTS" in labelUpper -> Icons.Rounded.SurroundSound
        "ITA" in labelUpper || "ENG" in labelUpper -> Icons.Rounded.Translate
        else -> when (badge.icon) {
            com.nuvio.app.features.plugins.PluginStreamBadgeIcon.FOUR_K -> Icons.Rounded.HighQuality
            com.nuvio.app.features.plugins.PluginStreamBadgeIcon.HD -> Icons.Rounded.Hd
            com.nuvio.app.features.plugins.PluginStreamBadgeIcon.HDR -> Icons.Rounded.Movie
            com.nuvio.app.features.plugins.PluginStreamBadgeIcon.AUDIO -> Icons.Rounded.SurroundSound
            com.nuvio.app.features.plugins.PluginStreamBadgeIcon.SUBTITLES -> Icons.Rounded.Subtitles
            com.nuvio.app.features.plugins.PluginStreamBadgeIcon.FAST -> Icons.Rounded.Star
            com.nuvio.app.features.plugins.PluginStreamBadgeIcon.VERIFIED -> Icons.Rounded.Verified
            com.nuvio.app.features.plugins.PluginStreamBadgeIcon.TORRENT -> Icons.Rounded.Bolt
            com.nuvio.app.features.plugins.PluginStreamBadgeIcon.DIRECT -> Icons.Rounded.Public
            com.nuvio.app.features.plugins.PluginStreamBadgeIcon.NONE -> Icons.Rounded.Label
        }
    }
}

private fun parseSanitizedPluginHexColor(raw: String?): Color? {
    val hex = com.nuvio.app.features.plugins.PluginStreamPresentationSanitizer.sanitizeHexColor(raw) ?: return null
    val rawDigits = hex.removePrefix("#")
    val parsed = rawDigits.toLongOrNull(16) ?: return null
    val argb = if (rawDigits.length == 6) (0xFF000000L or parsed) else parsed
    return Color(argb)
}

@Composable
internal fun StreamCard(
    stream: StreamItem,
    enabled: Boolean,
    appendInstantServiceToDefaultName: Boolean,
    showFileSizeBadges: Boolean,
    showAddonLogo: Boolean,
    badgePlacement: StreamBadgePlacement,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onSecondaryClick: ((Offset) -> Unit)? = null,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    currentLabel: String? = null,
    outlined: Boolean = false,
) {
    val partyLabel = if (isCurrent) null else LocalStreamHighlight.current(stream)
    val cardMeta = stream.pluginCardMeta
    val isRichMediaCard = cardMeta != null
    val cardShape = RoundedCornerShape(if (isRichMediaCard) 14.dp else 12.dp)
    val badgeImages = stream.badges.filter { it.imageURL.isNotBlank() }
    val labelBadges = stream.badges.filter { it.isLabelBadge() }
    val hasBadges = badgeImages.isNotEmpty() || labelBadges.isNotEmpty() ||
        (showFileSizeBadges && stream.behaviorHints.videoSize != null)
    val pluginAccentColor = remember(
        stream.pluginPresentation,
        stream.pluginSectionId,
        stream.pluginBadges,
    ) {
        val sectionColor = stream.pluginPresentation?.sections
            ?.firstOrNull { it.id == stream.pluginSectionId }
            ?.accentColor
        parseSanitizedPluginHexColor(sectionColor)
            ?: stream.pluginBadges.firstNotNullOfOrNull { parseSanitizedPluginHexColor(it.color) }
            ?: parseSanitizedPluginHexColor(stream.pluginPresentation?.accentColor)
    }
    val isCompactCard = stream.pluginPresentation?.cardStyle == com.nuvio.app.features.plugins.PluginStreamCardStyle.COMPACT
    var cardPositionInRoot by remember { mutableStateOf(Offset.Zero) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (isCompactCard && !isRichMediaCard) 54.dp else 68.dp)
            .shadow(
                elevation = 2.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = 0.04f),
                spotColor = Color.Black.copy(alpha = 0.04f),
            )
            .clip(cardShape)
            .background(
                when {
                    isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    isRichMediaCard -> Color.White.copy(alpha = 0.045f)
                    pluginAccentColor != null -> pluginAccentColor.copy(alpha = 0.08f)
                    else -> Color.White.copy(alpha = 0.05f)
                },
            )
            .then(
                when {
                    isCurrent || outlined -> Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.52f),
                        shape = cardShape,
                    )
                    isRichMediaCard -> Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.14f),
                        shape = cardShape,
                    )
                    pluginAccentColor != null -> Modifier.border(
                        width = 1.dp,
                        color = pluginAccentColor.copy(alpha = 0.42f),
                        shape = cardShape,
                    )
                    else -> Modifier
                },
            )
            .nuvioFocusBorder(cardShape)
            .then(
                if (isDesktop) {
                    Modifier.onGloballyPositioned { coordinates ->
                        cardPositionInRoot = coordinates.positionInRoot()
                    }
                } else {
                    Modifier
                },
            )
            .nuvioFocusBorder(cardShape)
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = if (isDesktop) null else onLongClick,
            )
            .secondaryClickAt(
                if (isDesktop && enabled && onSecondaryClick != null) {
                    { localPosition -> onSecondaryClick(cardPositionInRoot + localPosition) }
                } else {
                    null
                },
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cardMeta != null) {
            RichPluginStreamCardContent(
                stream = stream,
                cardMeta = cardMeta,
                isCurrent = isCurrent,
                currentLabel = currentLabel,
                partyLabel = partyLabel,
            )
            return@Row
        }
        Column(modifier = Modifier.weight(1f)) {
            if (hasBadges && badgePlacement == StreamBadgePlacement.TOP) {
                StreamCardBadgeRow(
                    badgeImages = badgeImages,
                    labelBadges = labelBadges,
                    stream = stream,
                    showFileSizeBadges = showFileSizeBadges,
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            StreamNameWithInstantService(
                stream = stream,
                appendInstantServiceToDefaultName = appendInstantServiceToDefaultName,
            ) {
                if (isCurrent && !currentLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    CurrentStreamBadge(label = currentLabel)
                }
                if (partyLabel != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = partyLabel,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val subtitle = stream.streamSubtitle
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (hasBadges && badgePlacement == StreamBadgePlacement.BOTTOM) {
                Spacer(modifier = Modifier.height(5.dp))
                StreamCardBadgeRow(
                    badgeImages = badgeImages,
                    labelBadges = labelBadges,
                    stream = stream,
                    showFileSizeBadges = showFileSizeBadges,
                )
            }
            if (stream.pluginBadges.isNotEmpty()) {
                Spacer(modifier = Modifier.height(5.dp))
                val accentColor = remember(stream.pluginPresentation?.accentColor) {
                    parseSanitizedPluginHexColor(stream.pluginPresentation?.accentColor)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    stream.pluginBadges.forEach { badge ->
                        val bg = remember(badge.color, accentColor) {
                            parseSanitizedPluginHexColor(badge.color) ?: accentColor
                        } ?: MaterialTheme.colorScheme.primary
                        val iconVector = remember(badge) { pluginBadgeIconVector(badge) }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(bg.copy(alpha = 0.16f))
                                .border(width = 0.75.dp, color = bg.copy(alpha = 0.55f), shape = RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (iconVector != null) {
                                Icon(
                                    imageVector = iconVector,
                                    contentDescription = null,
                                    tint = bg,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            Text(
                                text = badge.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        if (showAddonLogo) {
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!stream.addonLogo.isNullOrBlank()) {
                    AsyncImage(
                        model = stream.addonLogo,
                        contentDescription = stream.addonName,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        contentScale = ContentScale.Fit,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stream.addonName,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun StreamCardSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.55f), height = 14.dp, cornerRadius = 4.dp)
        SkeletonBlock(modifier = Modifier.fillMaxWidth(0.85f), height = 10.dp, cornerRadius = 4.dp)
    }
}

@Composable
private fun StreamCardBadgeRow(
    badgeImages: List<StreamBadge>,
    labelBadges: List<StreamBadge>,
    stream: StreamItem,
    showFileSizeBadges: Boolean,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .nuvioDesktopDragScroll(scrollState)
            .horizontalScroll(scrollState),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labelBadges.forEach { badge ->
            StreamLabelBadge(badge = badge)
        }
        badgeImages.forEach { badge ->
            StreamBadgeImage(badge = badge)
        }
        if (showFileSizeBadges) {
            StreamFileSizeBadge(stream = stream)
        }
    }
}

@Composable
private fun StreamNameWithInstantService(
    stream: StreamItem,
    appendInstantServiceToDefaultName: Boolean,
    trailingContent: @Composable RowScope.() -> Unit = {},
) {
    val nameStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )
    val instantLabel = if (appendInstantServiceToDefaultName) {
        stream.instantServiceLabel()
    } else {
        null
    }
    val showInstantLabel = instantLabel != null
    val visibleState = remember(stream.streamLabel) {
        MutableTransitionState(showInstantLabel)
    }
    visibleState.targetState = showInstantLabel

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stream.streamLabel,
            modifier = Modifier.weight(1f, fill = false),
            style = nameStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(animationSpec = tween(durationMillis = 260)) +
                expandHorizontally(
                    animationSpec = tween(durationMillis = 260),
                    expandFrom = Alignment.Start,
                ),
            exit = fadeOut(animationSpec = tween(durationMillis = 120)) +
                shrinkHorizontally(
                    animationSpec = tween(durationMillis = 120),
                    shrinkTowards = Alignment.Start,
                ),
            label = "streamNameInstantService",
        ) {
            Text(
                text = " ${instantLabel.orEmpty()}",
                style = nameStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        trailingContent()
    }
}

@Composable
private fun CurrentStreamBadge(label: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun StreamItem.instantServiceLabel(): String? {
    val status = debridCacheStatus ?: return null
    if (status.state != StreamDebridCacheState.CACHED) return null
    val providerLabel = DebridProviders.shortName(status.providerId)
        .ifBlank { status.providerName.trim() }
        .ifBlank { DebridProviders.displayName(status.providerId) }
    return "- $providerLabel Instant"
}

@Composable
private fun RowScope.RichPluginStreamCardContent(
    stream: StreamItem,
    cardMeta: com.nuvio.app.features.plugins.PluginStreamCardMeta,
    isCurrent: Boolean,
    currentLabel: String?,
    partyLabel: String?,
) {
    val resText = cardMeta.resolution.orEmpty()
    val resUpper = resText.uppercase()
    val tileColors = remember(resUpper) {
        when {
            "4K" in resUpper || "2160" in resUpper -> listOf(Color(0xFF28466E), Color(0xFF15253B))
            "1080" in resUpper || "1440" in resUpper -> listOf(Color(0xFF24495C), Color(0xFF142834))
            "720" in resUpper -> listOf(Color(0xFF3E5966), Color(0xFF22333B))
            else -> listOf(Color(0xFF2D333B), Color(0xFF1C2026))
        }
    }

    if (resText.isNotBlank()) {
        val tileShape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(tileShape)
                .background(Brush.verticalGradient(tileColors))
                .border(width = 1.dp, color = Color.White.copy(alpha = 0.16f), shape = tileShape),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = resText,
                    color = Color.White,
                    fontSize = if (resText.length <= 2) 20.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                val tag = cardMeta.resolutionTag
                if (!tag.isNullOrBlank()) {
                    Text(
                        text = tag,
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
    }

    Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stream.streamLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val langTag = cardMeta.languageTag
                if (!langTag.isNullOrBlank()) {
                    val langShape = RoundedCornerShape(5.dp)
                    Box(
                        modifier = Modifier
                            .clip(langShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(width = 0.75.dp, color = Color.White.copy(alpha = 0.20f), shape = langShape)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = langTag,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
                if (isCurrent && !currentLabel.isNullOrBlank()) {
                    CurrentStreamBadge(label = currentLabel)
                }
                if (partyLabel != null) {
                    Text(
                        text = partyLabel,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val sizeText = cardMeta.sizeText
                if (!sizeText.isNullOrBlank()) {
                    Text(
                        text = sizeText,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                val bitrateText = cardMeta.bitrateText
                if (!bitrateText.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.70f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = bitrateText,
                            color = Color.White.copy(alpha = 0.80f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
                val seeders = cardMeta.seeders
                if (seeders != null && seeders > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = seeders.toString(),
                            color = Color(0xFF34D399),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        val subtitle = stream.streamSubtitle
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (stream.pluginBadges.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                stream.pluginBadges.forEach { badge ->
                    val labelUpper = badge.label.uppercase()
                    val techIcon = remember(badge) {
                        when {
                            "DOLBY" in labelUpper || "ATMOS" in labelUpper -> Icons.Rounded.SurroundSound
                            "DTS" in labelUpper -> Icons.Rounded.GraphicEq
                            "SUB" in labelUpper -> Icons.Rounded.Subtitles
                            else -> null
                        }
                    }
                    val pillShape = RoundedCornerShape(6.dp)
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(width = 0.75.dp, color = Color.White.copy(alpha = 0.14f), shape = pillShape)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (techIcon != null) {
                            Icon(
                                imageVector = techIcon,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        Text(
                            text = badge.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
