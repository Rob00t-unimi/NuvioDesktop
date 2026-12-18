package com.nuvio.app.features.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.watching.application.WatchingState

@Composable
internal fun MovieCollectionModal(
    collection: GroupedMetaCollection,
    watchedKeys: Set<String>,
    fullyWatchedSeriesKeys: Set<String>,
    onMovieClick: (MetaPreview) -> Unit,
    onDismiss: () -> Unit,
) {
    val surfaceBg = Color(0xFF0E1015)
    val cardBg = Color(0xFF171A22)
    val accent = MaterialTheme.colorScheme.primary

    val watchedCount = remember(collection.items, watchedKeys, fullyWatchedSeriesKeys) {
        collection.items.count { movie ->
            WatchingState.isPosterWatched(
                watchedKeys = watchedKeys,
                item = movie,
                fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
            )
        }
    }
    val yearRange = remember(collection.items) {
        val years = collection.items.mapNotNull { it.releaseInfo?.trim()?.take(4)?.toIntOrNull() }
        when {
            years.isEmpty() -> null
            years.min() == years.max() -> years.min().toString()
            else -> "${years.min()} – ${years.max()}"
        }
    }
    val avgRating = remember(collection.items) {
        val ratings = collection.items.mapNotNull {
            it.imdbRating?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf(Double::isFinite)
        }
        if (ratings.isEmpty()) null else ((ratings.average() * 10.0).toInt() / 10.0).toString()
    }
    val backdropUrl = collection.backdropUrl
        ?: collection.items.firstOrNull { !it.banner.isNullOrBlank() }?.banner
        ?: collection.posterUrl
    val progress = if (collection.items.isNotEmpty()) watchedCount.toFloat() / collection.items.size else 0f

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 920.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            shadowElevation = 24.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Cinematic Hero Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp),
                ) {
                    if (!backdropUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = backdropUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.35f),
                                        surfaceBg.copy(alpha = 0.80f),
                                        surfaceBg,
                                    ),
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        surfaceBg.copy(alpha = 0.88f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )

                    // Close Button
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Chiudi",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    // Poster + Title + Metadata
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(114.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp)),
                        ) {
                            if (!collection.posterUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = collection.posterUrl,
                                    contentDescription = collection.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accent.copy(alpha = 0.20f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                            ) {
                                Text(
                                    text = "COFANETTO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.2.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }

                            Text(
                                text = collection.name,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${collection.items.size} film",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                                if (yearRange != null) {
                                    Text("•", color = Color.White.copy(alpha = 0.4f))
                                    Text(
                                        text = yearRange,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.78f),
                                    )
                                }
                                if (avgRating != null) {
                                    Text("•", color = Color.White.copy(alpha = 0.4f))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFF5C518),
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = avgRating,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White.copy(alpha = 0.9f),
                                        )
                                    }
                                }
                                Text("•", color = Color.White.copy(alpha = 0.4f))
                                Text(
                                    text = "$watchedCount/${collection.items.size} visti",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (watchedCount == collection.items.size) accent else Color.White.copy(alpha = 0.78f),
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = accent,
                                trackColor = Color.White.copy(alpha = 0.14f),
                            )
                        }
                    }
                }

                // Movie Poster Grid
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 148.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 460.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    itemsIndexed(collection.items, key = { _, item -> item.id }) { index, movie ->
                        val watched = WatchingState.isPosterWatched(
                            watchedKeys = watchedKeys,
                            item = movie,
                            fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                        )
                        val year = movie.releaseInfo?.trim()?.take(4)?.takeIf { it.isNotBlank() }
                        val rating = movie.imdbRating?.trim()?.replace(',', '.')?.toDoubleOrNull()
                            ?.takeIf(Double::isFinite)?.let { ((it * 10.0).toInt() / 10.0).toString() }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onMovieClick(movie) },
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cardBg)
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp)),
                            ) {
                                if (!movie.poster.isNullOrBlank()) {
                                    AsyncImage(
                                        model = movie.poster,
                                        contentDescription = movie.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        text = movie.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.6f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(12.dp),
                                    )
                                }

                                // Order pill
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black.copy(alpha = 0.68f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                    )
                                }

                                if (watched) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Visto",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = movie.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.nuvio.colors.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (year != null) {
                                        Text(
                                            text = year,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.nuvio.colors.textSecondary,
                                        )
                                    }
                                    if (rating != null) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = Color(0xFFF5C518),
                                                modifier = Modifier.size(12.dp),
                                            )
                                            Text(
                                                text = rating,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.nuvio.colors.textSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}
