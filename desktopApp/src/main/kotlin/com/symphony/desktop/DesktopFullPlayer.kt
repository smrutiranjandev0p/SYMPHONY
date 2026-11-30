package com.symphony.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DesktopFullPlayer(
    modifier: Modifier = Modifier,
    track: DesktopTrack?,
    playing: Boolean,
    position: Float,
    duration: Float,
    lyrics: DesktopLyrics?,
    lyricsLoading: Boolean,
    isFavorite: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onFavorite: () -> Unit,
    onOpenLyrics: () -> Unit,
) {
    Card(modifier.fillMaxSize(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF141824))) {
        Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(26.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.weight(1f).aspectRatio(1f), shape = RoundedCornerShape(22.dp), color = Color(0xFF30294A)) {
                Box(contentAlignment = Alignment.Center) {
                    if (track?.artwork != null) Image(track.artwork, track.title, Modifier.fillMaxSize())
                    else Text("♫", color = Color(0xFFD9CCFF), fontSize = 140.sp)
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NOW PLAYING", color = Color(0xFFBCA8FF), fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(15.dp))
                Text(track?.title ?: "Nothing playing", fontSize = 27.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(track?.artist ?: "Choose a track from your library", color = Color(0xFF9AA2B5), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track?.album.orEmpty(), color = Color(0xFF9AA2B5), fontSize = 12.sp)
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    IconButton(onClick = onPrevious) { Text("‹", fontSize = 32.sp, color = Color.White) }
                    FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(64.dp)) {
                        Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "Pause" else "Play", modifier = Modifier.size(34.dp))
                    }
                    IconButton(onClick = onNext) { Text("›", fontSize = 32.sp, color = Color.White) }
                    IconButton(onClick = onFavorite) {
                        Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorite", tint = if (isFavorite) Color(0xFFFF6B81) else Color.White)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Slider(value = position.coerceIn(0f, duration.coerceAtLeast(1f)), onValueChange = onSeek, valueRange = 0f..duration.coerceAtLeast(1f), enabled = track != null)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTrackTime(position), color = Color(0xFF9AA2B5), fontSize = 10.sp)
                    Text(formatTrackTime(duration), color = Color(0xFF9AA2B5), fontSize = 10.sp)
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("LYRICS", color = Color(0xFFBCA8FF), fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onOpenLyrics) { Text("Open full lyrics") }
                }
                when {
                    lyricsLoading -> CircularProgressIndicator(Modifier.size(22.dp))
                    lyrics == null -> Text("No lyrics found for this track.", color = Color(0xFF9AA2B5), fontSize = 12.sp)
                    else -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 190.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        itemsIndexed(lyrics.lines.take(6)) { _, line ->
                            Text(line, color = Color(0xFFEAE6F7), fontSize = 14.sp, modifier = Modifier.padding(vertical = 4.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

private fun formatTrackTime(milliseconds: Float): String {
    val seconds = (milliseconds / 1_000f).toInt().coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
