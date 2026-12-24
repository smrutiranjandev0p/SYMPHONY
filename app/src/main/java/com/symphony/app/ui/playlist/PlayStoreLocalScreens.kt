package com.symphony.app.ui.playlist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.symphony.app.data.generate.GeneratedTrack
import com.symphony.app.data.local.FlowArtworkStyle
import com.symphony.app.data.local.FlowAtmosphereEffect
import com.symphony.app.data.local.FlowAtmosphereSettings
import com.symphony.app.data.playlist.LOCAL_SONGS_MODE
import com.symphony.app.data.playlist.PlaylistRepository
import com.symphony.app.data.playlist.isLikedIn
import com.symphony.app.playback.rhythm.FluidRhythmEngine
import com.symphony.app.playback.toPlayableTrack
import com.symphony.app.ui.feed.FlowAtmosphereOverlay
import com.symphony.app.ui.feed.FlowPartyTorch
import com.symphony.app.ui.feed.flowCinematicMotion
import com.symphony.app.ui.player.LocalMusicPlayer
import com.symphony.app.ui.player.PlayerViewModel
import com.symphony.app.ui.settings.SettingsViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.runtime.snapshotFlow
import javax.inject.Inject

@HiltViewModel
class PlayStoreLocalLibraryViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {
    val localTracks = playlistRepository.playlists
        .map { playlists -> playlists.firstOrNull { it.mode == LOCAL_SONGS_MODE }?.tracks.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val ensureStarted = java.util.concurrent.atomic.AtomicBoolean(false)

    fun ensureLocalPlaylist() {
        if (!ensureStarted.compareAndSet(false, true)) return
        viewModelScope.launch {
            runCatching { playlistRepository.ensureLocalSongs() }
                .onFailure { ensureStarted.set(false) }
        }
    }
}

/**
 * Play Store edition Flow: keeps the immersive, queue-first surface but uses
 * only audio files the listener has imported into the device library. No
 * online music catalogue or stream extraction is used by this edition.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PlayStoreLocalFlowScreen(
    onOpenSettings: () -> Unit,
    viewModel: PlayStoreLocalLibraryViewModel = hiltViewModel(),
) {
    val tracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val musicPlayer = LocalMusicPlayer.current
    val playback by musicPlayer.stateWithoutProgress.collectAsStateWithLifecycle()
    val playerViewModel: PlayerViewModel = hiltViewModel()
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val appearanceTheme by settingsViewModel.theme.collectAsStateWithLifecycle()
    val artworkStyle = appearanceTheme?.flowArtworkStyle ?: FlowArtworkStyle.TITANIUM
    val atmosphereSettings = appearanceTheme?.flowAtmosphere ?: FlowAtmosphereSettings.DEFAULT
    val likedKeys by playerViewModel.likedTrackKeys.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var isForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var partyTorchEnabled by rememberSaveable { mutableStateOf(false) }
    var showLibraryTools by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.ensureLocalPlaylist() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isForeground = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val flowAudioAuraActive = isForeground &&
        atmosphereSettings.enabled &&
        FlowAtmosphereEffect.AUDIO_REACTIVE_AURA in atmosphereSettings.effects
    DisposableEffect(flowAudioAuraActive) {
        val previousEnabled = FluidRhythmEngine.isEnabled
        if (flowAudioAuraActive) FluidRhythmEngine.isEnabled = true
        onDispose {
            if (flowAudioAuraActive) {
                FluidRhythmEngine.isEnabled = previousEnabled
                if (!previousEnabled) FluidRhythmEngine.tick(0.016f, false)
            }
        }
    }

    if (tracks.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(top = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("FLOW", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Your music, in motion.", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.MusicNote, contentDescription = "Settings")
                }
            }
            Text(
                "Start with music on your device. Choose a folder below to import your audio library.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LocalSongsPanel(trackCount = 0)
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { tracks.size })
    var autoAdvanceTarget by remember { mutableStateOf<Int?>(null) }
    val currentPlayback by rememberUpdatedState(playback.current)

    LaunchedEffect(tracks, playback.current) {
        val active = playback.current ?: return@LaunchedEffect
        val index = tracks.indexOfFirst { track ->
            sameFlowPlaybackItem(active, track.toPlayableTrack())
        }
        if (index >= 0 && index != pagerState.currentPage) {
            autoAdvanceTarget = index
            pagerState.animateScrollToPage(index)
        }
    }

    LaunchedEffect(pagerState, tracks) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { page ->
                if (autoAdvanceTarget == page) {
                    autoAdvanceTarget = null
                } else {
                    val track = tracks.getOrNull(page) ?: return@collect
                    if (!sameFlowPlaybackItem(currentPlayback, track.toPlayableTrack())) {
                        musicPlayer.playQueue(
                            tracks = tracks.map(GeneratedTrack::toPlayableTrack),
                            startIndex = page,
                            sourceLabel = "Flow",
                            enableRadioContinuation = false,
                        )
                    }
                }
            }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val track = tracks[page]
            val isCurrentPage = page == pagerState.currentPage
            val playable = track.toPlayableTrack()
            val isCurrentTrack = sameFlowPlaybackItem(playback.current, playable)
            val isPlaying = isCurrentTrack && (playback.isPlaying || playback.isBuffering)
            val isLiked = track.isLikedIn(likedKeys)

            Box(Modifier.fillMaxSize()) {
                if (!track.artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = track.artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .flowCinematicMotion(
                                enabled = atmosphereSettings.enabled &&
                                    FlowAtmosphereEffect.CINEMATIC_MOTION in atmosphereSettings.effects,
                                isCurrentPage = isCurrentPage,
                            )
                            .alpha(0.94f),
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                    Icon(
                        Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                        modifier = Modifier.align(Alignment.Center).size(116.dp),
                    )
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.48f),
                            0.38f to Color.Black.copy(alpha = 0.08f),
                            0.62f to Color.Black.copy(alpha = 0.20f),
                            1f to Color.Black.copy(alpha = 0.82f),
                        ),
                    ),
                )
                PlayStoreFlowArtworkBorder(style = artworkStyle)
                FlowAtmosphereOverlay(
                    settings = atmosphereSettings,
                    isPlaying = isPlaying,
                    isCurrentPage = isCurrentPage,
                    isForeground = isForeground,
                    primaryColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.fillMaxSize(),
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("FLOW", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.86f), fontWeight = FontWeight.Bold)
                        Text("${page + 1} / ${tracks.size}", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                    }
                    Row {
                        IconButton(onClick = { showLibraryTools = true }) {
                            Icon(Icons.Filled.Folder, contentDescription = "Manage local library", tint = Color.White)
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Filled.MusicNote, contentDescription = "Settings", tint = Color.White)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 18.dp, bottom = 132.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        track.name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        track.artist.ifBlank { "Unknown artist" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!track.album.isNullOrBlank()) {
                        Text(track.album.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.84f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.48f),
                            onClick = { playerViewModel.toggleLiked(playable) },
                            modifier = Modifier.size(54.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = if (isLiked) "Unlike" else "Like",
                                    tint = if (isLiked) Color(0xFFFF6B81) else Color.White,
                                    modifier = Modifier.size(27.dp),
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.34f),
                            onClick = { showLibraryTools = true },
                            modifier = Modifier.size(54.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Folder, contentDescription = "Manage local library", tint = Color.White, modifier = Modifier.size(25.dp))
                            }
                        }
                    }
                    FlowPartyTorch(
                        enabled = partyTorchEnabled,
                        isPlaying = isPlaying,
                        audioSessionId = musicPlayer.activePlayer?.audioSessionId ?: 0,
                        isCurrentPage = isCurrentPage,
                        isForeground = isForeground,
                        onEnabledChange = { partyTorchEnabled = it },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.96f),
                    shadowElevation = 20.dp,
                    onClick = {
                        if (isCurrentTrack) {
                            musicPlayer.togglePlayPause()
                        } else {
                            musicPlayer.playQueue(
                                tracks = tracks.map(GeneratedTrack::toPlayableTrack),
                                startIndex = page,
                                sourceLabel = "Flow",
                                enableRadioContinuation = false,
                            )
                        }
                    },
                    modifier = Modifier.align(Alignment.Center).size(88.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(42.dp),
                        )
                    }
                }
            }
        }
    }

    if (showLibraryTools) {
        ModalBottomSheet(onDismissRequest = { showLibraryTools = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Local music library", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                LocalSongsPanel(trackCount = tracks.size)
            }
        }
    }
}

@Composable
private fun PlayStoreFlowArtworkBorder(style: FlowArtworkStyle) {
    if (style == FlowArtworkStyle.NONE) return
    val colors = when (style) {
        FlowArtworkStyle.NONE -> emptyList()
        FlowArtworkStyle.TITANIUM -> listOf(Color(0xFFE7EDF5), Color(0xFF778397), Color(0xFFF8FAFC))
        FlowArtworkStyle.CRYSTAL -> listOf(Color(0xFFB9F2FF), Color(0xFF6AC8F2), Color(0xFFE4D9FF))
        FlowArtworkStyle.AURORA -> listOf(Color(0xFF9C75FF), Color(0xFF54DDF2), Color(0xFFE0B7FF))
        FlowArtworkStyle.OBSIDIAN -> listOf(Color(0xFF151922), Color(0xFF8D98AA), Color(0xFF303846))
        FlowArtworkStyle.PRISM -> listOf(Color(0xFF67E8F9), Color(0xFFB58AFF), Color(0xFFFFA6C9))
    }
    Box(Modifier.fillMaxSize().padding(2.dp)) {
        Box(
            Modifier.fillMaxSize()
                .border(1.35.dp, Brush.linearGradient(colors), RoundedCornerShape(29.dp))
                .padding(2.dp)
                .border(0.65.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(25.dp)),
        )
    }
}


@Composable
fun PlayStoreLocalSearchScreen(
    onBack: () -> Unit,
    viewModel: PlayStoreLocalLibraryViewModel = hiltViewModel(),
) {
    val tracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val musicPlayer = LocalMusicPlayer.current
    var query by rememberSaveable { mutableStateOf("") }
    val results = tracks.filter {
        query.isBlank() ||
            it.name.contains(query, ignoreCase = true) ||
            it.artist.contains(query, ignoreCase = true) ||
            it.album.orEmpty().contains(query, ignoreCase = true)
    }

    LaunchedEffect(Unit) { viewModel.ensureLocalPlaylist() }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Search your library", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Song, artist or album") },
        )
        if (results.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (tracks.isEmpty()) "Import music from your device to search your library." else "No local matches found.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
                itemsIndexed(results, key = { index, track -> "${track.url}:$index" }) { index, track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .clickable {
                                musicPlayer.playQueue(
                                    tracks = results.map(GeneratedTrack::toPlayableTrack),
                                    startIndex = index,
                                    sourceLabel = "Local Search",
                                    enableRadioContinuation = false,
                                )
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
                    }
                }
            }
        }
    }
}


@Composable
fun PlayStoreLocalOnlyNotice(
    title: String,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Text(
            "This online catalogue feature is not part of the SYMPHONY Google Play edition. Your local music library, playback and audio controls remain available.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
