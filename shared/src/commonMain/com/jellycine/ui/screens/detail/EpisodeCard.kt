package com.jellycine.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.*
import com.jellycine.util.image.JellyfinPosterImage
import com.jellycine.util.image.getBackdrop
import com.jellycine.ui.components.common.AnimatedCard
import com.jellycine.ui.components.common.ShimmerEffect
import com.jellycine.data.model.BaseItemDto
import com.jellycine.data.repository.MediaRepository
import com.jellycine.detail.CodecUtils
import com.jellycine.ui.components.common.playbackFraction
import com.jellycine.ui.theme.AppColors
import com.jellycine.ui.theme.JellyShapes
import com.jellycine.ui.theme.JellyTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpisodeCard(
    episode: BaseItemDto,
    mediaRepository: MediaRepository,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    var episodeImageUrl by remember(episode.id) { mutableStateOf<String?>(null) }
    var hasImageLoadError by remember(episode.id) { mutableStateOf(false) }

    LaunchedEffect(episode.id) {
        episodeImageUrl = getBackdrop(
            episode = episode,
            mediaRepository = mediaRepository,
            width = 960,
            height = 540,
            quality = 95
        )
    }

    val resumeProgress = episode.playbackFraction()

    AnimatedCard(
        onClick = onClick,
        // Border lives on the content Row below, not here: AnimatedCard
        // scales/rotates its Card internally, so an outer-modifier border
        // stayed unscaled and detached from the card on press.
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = JellyTokens.GlassFillSoft
        ),
        shape = JellyShapes.LandscapeCard
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = JellyTokens.GlassStrokeWidth,
                    color = JellyTokens.GlassStroke,
                    shape = JellyShapes.LandscapeCard
                )
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Episode thumbnail
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                if (episodeImageUrl != null && !hasImageLoadError) {
                    JellyfinPosterImage(
                        imageUrl = episodeImageUrl!!,
                        contentDescription = episode.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onErrorStateChange = { hasError ->
                            hasImageLoadError = hasError
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AppColors.SurfaceRaised),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Episode",
                            tint = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Play button overlay
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.size(32.dp),
                        shape = JellyShapes.Pill,
                        color = JellyTokens.PrimaryButtonFill
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                tint = JellyTokens.PrimaryButtonText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Watched indicator
                episode.userData?.played?.let { isPlayed ->
                    if (isPlayed) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(20.dp),
                                shape = JellyShapes.Pill,
                                color = JellyTokens.PrimaryButtonFill
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Watched",
                                        tint = JellyTokens.PrimaryButtonText,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Slim resume progress along the thumbnail's bottom edge
                if (resumeProgress > 0f && resumeProgress < 1f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(resumeProgress)
                                .fillMaxHeight()
                                .background(JellyTokens.Accent)
                        )
                    }
                }
            }

            // Episode info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Episode number and title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    episode.indexNumber?.let { episodeNumber ->
                        Text(
                            text = "$episodeNumber.",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = JellyTokens.TextSecondary
                        )
                    }

                    Text(
                        text = episode.name ?: "Unknown Episode",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Episode metadata
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    episode.runTimeTicks?.let { ticks ->
                        Text(
                            text = CodecUtils.formatRuntime(ticks),
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }

                    episode.premiereDate?.let { date ->
                        val year = date.substring(0, 4)
                        Text(
                            text = "• $year",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }

                // Episode overview
                episode.overview?.let { overview ->
                    Text(
                        text = overview,
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
fun EpisodeCardSkeleton(
    modifier: Modifier = Modifier
) {
    AnimatedCard(
        // Border on the content Row (see EpisodeCard): the disabled card
        // is scaled internally, which detached an outer-modifier border.
        modifier = modifier.fillMaxWidth(),
        enabled = false,
        colors = CardDefaults.cardColors(
            containerColor = JellyTokens.GlassFillSoft
        ),
        shape = JellyShapes.LandscapeCard
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = JellyTokens.GlassStrokeWidth,
                    color = JellyTokens.GlassStroke,
                    shape = JellyShapes.LandscapeCard
                )
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail skeleton using polished ShimmerEffect
            ShimmerEffect(
                modifier = Modifier
                    .width(120.dp)
                    .height(68.dp),
                cornerRadius = 12f
            )

            // Content skeleton
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Title skeleton
                ShimmerEffect(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(16.dp),
                    cornerRadius = 4f
                )

                // Metadata skeleton
                ShimmerEffect(
                    modifier = Modifier
                        .fillMaxWidth(0.4f)
                        .height(12.dp),
                    cornerRadius = 4f
                )

                // Description skeleton
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ShimmerEffect(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp),
                        cornerRadius = 4f
                    )
                    ShimmerEffect(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(12.dp),
                        cornerRadius = 4f
                    )
                }
            }
        }
    }
}
