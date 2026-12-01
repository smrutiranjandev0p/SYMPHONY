package com.symphony.app.ui.playlist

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.symphony.app.data.generate.GeneratedTrack
import com.symphony.app.data.playlist.LOCAL_SONGS_MODE
import com.symphony.app.data.playlist.PlaylistRepository
import com.symphony.app.playback.toPlayableTrack
import com.symphony.app.ui.player.LocalMusicPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
@Composable
fun PlayStoreLocalFlowScreen(
    onOpenSettings: () -> Unit,
    viewModel: PlayStoreLocalLibraryViewModel = hiltViewModel(),
) {
    val tracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val musicPlayer = LocalMusicPlayer.current
    val playback by musicPlayer.stateWithoutProgress.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.ensureLocalPlaylist() }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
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

        if (tracks.isEmpty()) {
            Text(
                "Start with music on your device. Choose a folder below to import your audio library.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LocalSongsPanel(trackCount = 0)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${tracks.size} local tracks", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "PLAY ALL",
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            musicPlayer.playQueue(
                                tracks = tracks.map(GeneratedTrack::toPlayableTrack),
                                startIndex = 0,
                                sourceLabel = "Flow",
                                enableRadioContinuation = false,
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 126.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(tracks, key = { index, track -> "${track.url}:$index" }) { index, track ->
                    val active = playback.current?.playbackUrl == track.url
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .clickable {
                                musicPlayer.playQueue(
                                    tracks = tracks.map(GeneratedTrack::toPlayableTrack),
                                    startIndex = index,
                                    sourceLabel = "Flow",
                                    enableRadioContinuation = false,
                                )
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                if (active) Icons.Filled.PlayArrow else Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(track.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (active && playback.isPlaying) {
                                Text("PLAYING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                item { LocalSongsPanel(trackCount = tracks.size) }
            }
        }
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
