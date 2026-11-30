package com.symphony.desktop

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

/**
 * Windows adaptation of Android FlowScreen:
 * full-bleed artwork, vertical track paging, central transport, like/menu/lyrics
 * actions, cinematic gradient and configurable artwork edge. Android's camera
 * torch is represented by a desktop audio-reactive aura because PCs have no
 * consistent flashlight API.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopFlowScreen(
    modifier: Modifier = Modifier,
    tracks: List<DesktopTrack>,
    currentIndex: Int,
    isPlaying: Boolean,
    audioLevel: Float,
    favorites: Set<String>,
    artworkStyle: String,
    heartfallEnabled: Boolean,
    auraEnabled: Boolean,
    onPlayTrack: (Int) -> Unit,
    onTogglePlayback: (Int) -> Unit,
    onToggleFavorite: (DesktopTrack) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLyrics: () -> Unit,
    onToggleAura: () -> Unit,
) {
    if (tracks.isEmpty()) {
        FlowDesktopEmptyState(modifier, onOpenLibrary, onOpenSettings)
        return
    }

    val initialPage = currentIndex.coerceIn(0, tracks.lastIndex)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { tracks.size })

    // Keep the artwork page aligned with track changes from the shared player.
    LaunchedEffect(currentIndex, tracks.size) {
        if (currentIndex in tracks.indices && pagerState.currentPage != currentIndex) {
            pagerState.animateScrollToPage(currentIndex)
        }
    }
    // A settled user swipe is a playback command; the initial page is only
    // restored UI state and must not unexpectedly replace an existing song.
    LaunchedEffect(pagerState, tracks) {
        var first = true
        snapshotFlow { pagerState.settledPage }.distinctUntilChanged().drop(1).collect { page ->
            if (first) first = false
            if (page in tracks.indices && page != currentIndex) onPlayTrack(page)
        }
    }

    Box(modifier.fillMaxSize().background(Color(0xFF080A11))) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val track = tracks[page]
            val selected = page == currentIndex
            val active = selected && isPlaying
            FlowDesktopPage(
                track = track,
                isPlaying = active,
                audioLevel = if (selected) audioLevel else 0f,
                isLiked = track.stableId in favorites,
                artworkStyle = artworkStyle,
                heartfallEnabled = heartfallEnabled,
                auraEnabled = auraEnabled && active,
                onTogglePlayback = { onTogglePlayback(page) },
                onToggleLike = { onToggleFavorite(track) },
                onOpenMore = onOpenLibrary,
                onOpenLyrics = onOpenLyrics,
                onToggleAura = onToggleAura,
            )
        }
    }
}

@Composable
private fun FlowDesktopPage(
    track: DesktopTrack,
    isPlaying: Boolean,
    audioLevel: Float,
    isLiked: Boolean,
    artworkStyle: String,
    heartfallEnabled: Boolean,
    auraEnabled: Boolean,
    onTogglePlayback: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenLyrics: () -> Unit,
    onToggleAura: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        if (track.artwork != null) {
            Image(
                bitmap = track.artwork,
                contentDescription = "Artwork for ${track.title}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(
                        listOf(Color(0xFF322347), Color(0xFF171A2A), Color(0xFF273448)),
                    ),
                ),
            )
            Box(
                Modifier.align(Alignment.Center).size(330.dp).background(
                    Brush.radialGradient(
                        listOf(Color(0xFFB69AFF).copy(alpha = 0.88f), Color(0xFF6949A4).copy(alpha = 0.5f), Color.Transparent),
                    ),
                    CircleShape,
                ),
            )
            Text("♫", Modifier.align(Alignment.Center), color = Color.White.copy(alpha = 0.92f), fontSize = 170.sp)
        }

        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.48f),
                    0.38f to Color.Black.copy(alpha = 0.08f),
                    0.62f to Color.Black.copy(alpha = 0.20f),
                    1f to Color.Black.copy(alpha = 0.84f),
                ),
            ),
        )
        if (auraEnabled) FlowDesktopAura(audioLevel)
        if (heartfallEnabled) FlowDesktopHeartfall()
        FlowDesktopArtworkBorder(artworkStyle)

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("FLOW", Modifier.weight(1f), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.40f)) {
                IconButton(onClick = onOpenMore, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.Search, "Search music", tint = Color.White)
                }
            }
            Spacer(Modifier.width(10.dp))
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.40f)) {
                IconButton(onClick = onOpenMore, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.MoreVert, "More options", tint = Color.White)
                }
            }
            Spacer(Modifier.width(10.dp))
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.40f)) {
                IconButton(onClick = onToggleAura, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.AutoAwesome, "Toggle audio aura", tint = if (auraEnabled) Color(0xFFD7C7FF) else Color.White)
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = Color(0xFF9B7BFF).copy(alpha = 0.96f),
            shadowElevation = 22.dp,
            modifier = Modifier.align(Alignment.Center).size(86.dp).clickable(onClick = onTogglePlayback),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp),
                )
            }
        }

        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 26.dp, end = 24.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                track.title,
                color = Color.White,
                fontSize = 29.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artist,
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (track.album.isNotBlank()) {
                Text(track.album, color = Color.White.copy(alpha = 0.80f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(15.dp), verticalAlignment = Alignment.CenterVertically) {
                FlowActionButton(onClick = onToggleLike) {
                    Icon(
                        if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        if (isLiked) "Unlike" else "Like",
                        tint = if (isLiked) Color(0xFFFF6B81) else Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
                FlowActionButton(onClick = onOpenMore) {
                    Icon(Icons.Default.MoreVert, "More options", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                FlowActionButton(onClick = onOpenLyrics) {
                    Icon(Icons.Default.FormatQuote, "Lyrics", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                FlowActionButton(onClick = onToggleAura) {
                    Icon(Icons.Default.AutoAwesome, "Audio aura", tint = if (auraEnabled) Color(0xFFD7C7FF) else Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun FlowActionButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.42f),
        modifier = Modifier.size(52.dp).clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun FlowDesktopArtworkBorder(style: String) {
    if (style == "none") return
    val colors = when (style) {
        "crystal" -> listOf(Color(0xFFB9F2FF), Color(0xFF6AC8F2), Color(0xFFE4D9FF))
        "aurora" -> listOf(Color(0xFF9C75FF), Color(0xFF54DDF2), Color(0xFFE0B7FF))
        "obsidian" -> listOf(Color(0xFF151922), Color(0xFF8D98AA), Color(0xFF303846))
        "prism" -> listOf(Color(0xFF67E8F9), Color(0xFFB58AFF), Color(0xFFFFA6C9))
        else -> listOf(Color(0xFFE7EDF5), Color(0xFF778397), Color(0xFFF8FAFC))
    }
    Box(Modifier.fillMaxSize().padding(2.dp)) {
        Box(
            Modifier.fillMaxSize()
                .border(1.5.dp, Brush.linearGradient(colors), RoundedCornerShape(29.dp))
                .padding(2.dp)
                .border(0.7.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(25.dp)),
        )
    }
}

@Composable
private fun FlowDesktopAura(audioLevel: Float) {
    val transition = rememberInfiniteTransition(label = "flow-aura")
    val idlePulse by transition.animateFloat(
        initialValue = 0.055f,
        targetValue = 0.10f,
        animationSpec = infiniteRepeatable(tween(1800), repeatMode = RepeatMode.Reverse),
        label = "flow-aura-idle",
    )
    // The active intensity comes from the Windows mixer meter; idle animation
    // remains subtle when a driver does not expose level data.
    val alpha = (idlePulse + audioLevel.coerceIn(0f, 1f) * 0.34f).coerceIn(0.04f, 0.42f)
    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(
                listOf(Color(0xFF9B7BFF).copy(alpha = alpha), Color(0xFF48DDF2).copy(alpha = alpha * 0.45f), Color.Transparent),
            ),
        ),
    )
}

@Composable
private fun FlowDesktopHeartfall() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val transition = rememberInfiniteTransition(label = "flow-heartfall")
        repeat(8) { index ->
            val progress by transition.animateFloat(
                initialValue = -0.25f - index * 0.12f,
                targetValue = 1.15f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 9000 + index * 850, delayMillis = index * 390),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "heart-$index",
            )
            Text(
                "♥",
                modifier = Modifier.offset(
                    x = maxWidth * (0.08f + (index * 0.117f)),
                    y = maxHeight * progress,
                ).alpha(0.22f),
                color = Color(0xFFFF637D),
                fontSize = (13 + index % 4 * 4).sp,
            )
        }
    }
}

@Composable
private fun FlowDesktopEmptyState(
    modifier: Modifier,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(modifier.fillMaxSize().background(Color(0xFF080A11)), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(28.dp),
        ) {
            Text("FLOW", color = Color(0xFFBCA8FF), fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
            Text("Your Flow is ready for music.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("Import audio to start an artwork-first listening session.", color = Color(0xFF9AA2B5), fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF9B7BFF), onClick = onOpenLibrary) {
                    Text("Open library", Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF202638), onClick = onOpenSettings) {
                    Text("Settings", Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
