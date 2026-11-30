package com.symphony.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import com.symphony.desktop.playback.DesktopPlaybackEngine
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlinx.coroutines.delay

private val Night = Color(0xFF090B12)
private val Panel = Color(0xFF141824)
private val Violet = Color(0xFF9B7BFF)
private val Muted = Color(0xFF9AA2B5)

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "SYMPHONY", state = WindowState(width = 1360.dp, height = 900.dp)) {
        MaterialTheme(colorScheme = darkColorScheme(
            background = Night, surface = Panel, primary = Violet,
            secondary = Color(0xFFE7B8BD), onBackground = Color(0xFFF5F4FA), onSurface = Color(0xFFF5F4FA),
        )) { SymphonyDesktop() }
    }
}

@Composable
private fun SymphonyDesktop() {
    val store = remember { DesktopSettingsStore() }
    var selectedPage by remember { mutableStateOf("Flow") }
    var tracks by remember { mutableStateOf(store.libraryPaths.map(::File).filter { it.isFile }) }
    var favorites by remember { mutableStateOf(store.favoritePaths) }
    var shuffle by remember { mutableStateOf(store.shuffle) }
    var repeatMode by remember { mutableStateOf(store.repeatMode) }
    var totalPlays by remember { mutableIntStateOf(store.totalPlays) }
    val player = remember { DesktopPlaybackEngine() }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(1f) }
    var audioLevel by remember { mutableFloatStateOf(0f) }
    var volume by remember { mutableFloatStateOf(store.volume) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var flowArtworkStyle by remember { mutableStateOf(store.flowArtworkStyle) }
    var flowHeartfallEnabled by remember { mutableStateOf(store.flowHeartfallEnabled) }
    var flowAuraEnabled by remember { mutableStateOf(store.flowAuraEnabled) }
    val flowTracks = remember(tracks) { tracks.map(DesktopTrackMetadata::read) }

    DisposableEffect(player) { onDispose { player.close() } }
    LaunchedEffect(player, repeatMode, shuffle, tracks, currentIndex) {
        var wasPlaying = false
        while (true) {
            val nowPlaying = player.isPlaying()
            val nowPosition = player.positionMs().toFloat()
            val nowDuration = player.durationMs().toFloat().coerceAtLeast(1f)
            audioLevel = if (nowPlaying) player.audioLevel() else 0f
            playing = nowPlaying
            position = nowPosition
            duration = nowDuration
            if (wasPlaying && !nowPlaying && currentIndex >= 0 && nowDuration > 1f && nowPosition >= nowDuration - 350f) {
                nextTrack()
            }
            wasPlaying = nowPlaying
            delay(250)
        }
    }

    fun playTrack(index: Int) {
        if (index !in tracks.indices) return
        try {
            player.load(tracks[index])
            player.setVolume(volume)
            player.play()
            currentIndex = index
            playing = true
            store.incrementPlayCount(tracks[index].absolutePath)
            totalPlays = store.totalPlays
            errorMessage = null
        } catch (error: Exception) {
            errorMessage = error.message ?: "Unable to play this audio file"
            playing = false
        }
    }

    fun nextTrack() {
        if (tracks.isEmpty()) return
        val next = when {
            repeatMode == "one" && currentIndex >= 0 -> currentIndex
            shuffle && tracks.size > 1 -> tracks.indices.filter { it != currentIndex }.random()
            currentIndex < tracks.lastIndex -> currentIndex + 1
            repeatMode == "all" -> 0
            else -> -1
        }
        if (next >= 0) playTrack(next)
    }

    fun previousTrack() {
        if (tracks.isEmpty()) return
        if (position > 3_000f) {
            player.seekTo(0)
            position = 0f
        } else {
            val previous = if (currentIndex > 0) currentIndex - 1 else if (repeatMode == "all") tracks.lastIndex else 0
            playTrack(previous)
        }
    }

    fun importTracks() {
        val chooser = JFileChooser().apply {
            isMultiSelectionEnabled = true
            fileFilter = FileNameExtensionFilter("Supported audio files", "mp3", "wav", "aiff", "aif")
        }
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            tracks = (tracks + chooser.selectedFiles).distinctBy { it.absolutePath }
            store.libraryPaths = tracks.map { it.absolutePath }
        }
    }

    Row(Modifier.fillMaxSize().background(Night).onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.Spacebar -> {
                if (currentIndex >= 0) { player.toggle(); playing = player.isPlaying() }
                true
            }
            Key.DirectionLeft -> { player.seekTo((position.toLong() - 5_000).coerceAtLeast(0)); true }
            Key.DirectionRight -> { player.seekTo((position.toLong() + 5_000).coerceAtMost(duration.toLong())); true }
            Key.DirectionUp -> { volume = (volume + 0.05f).coerceAtMost(1f); store.volume = volume; player.setVolume(volume); true }
            Key.DirectionDown -> { volume = (volume - 0.05f).coerceAtLeast(0f); store.volume = volume; player.setVolume(volume); true }
            else -> false
        }
    }) {
        Column(Modifier.width(232.dp).fillMaxHeight().background(Color(0xFF0D1019)).padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(44.dp), RoundedCornerShape(14.dp), color = Violet) {
                    Box(contentAlignment = Alignment.Center) { Text("S", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black) }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("SYMPHONY", fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("DESKTOP", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                }
            }
            Spacer(Modifier.height(42.dp))
            listOf("Flow", "Home", "Statistics", "Library", "Favorites", "Sound Lab", "Settings").forEach { page ->
                val active = selectedPage == page
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .background(if (active) Color(0xFF29233F) else Color.Transparent, RoundedCornerShape(13.dp))
                        .clickable { selectedPage = page }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(when (page) { "Flow" -> "◉"; "Home" -> "⌂"; "Statistics" -> "▥"; else -> "♫" },
                        color = if (active) Violet else Muted, fontSize = 18.sp)
                    Spacer(Modifier.width(14.dp))
                    Text(page, color = if (active) Color.White else Muted,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
            Spacer(Modifier.weight(1f))
            Text("YOUR SOUND. YOUR SPACE.", color = Muted, fontSize = 9.sp, letterSpacing = 1.4.sp)
            Text("WINDOWS EDITION  •  PREVIEW", color = Muted, fontSize = 9.sp)
        }

        Column(Modifier.weight(1f).fillMaxHeight().padding(
            horizontal = if (selectedPage == "Flow") 14.dp else 34.dp,
            vertical = if (selectedPage == "Flow") 14.dp else 26.dp,
        )) {
            if (selectedPage == "Flow") {
                DesktopFlowScreen(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    tracks = flowTracks,
                    currentIndex = currentIndex,
                    isPlaying = playing,
                    audioLevel = audioLevel,
                    favorites = favorites,
                    artworkStyle = flowArtworkStyle,
                    heartfallEnabled = flowHeartfallEnabled,
                    auraEnabled = flowAuraEnabled,
                    onPlayTrack = ::playTrack,
                    onTogglePlayback = { index ->
                        try {
                            if (currentIndex == index) {
                                player.toggle()
                                playing = player.isPlaying()
                            } else playTrack(index)
                        } catch (error: Exception) {
                            errorMessage = error.message ?: "Unable to control playback"
                        }
                    },
                    onToggleFavorite = { track ->
                        favorites = if (track.stableId in favorites) favorites - track.stableId else favorites + track.stableId
                        store.favoritePaths = favorites
                    },
                    onOpenLibrary = { selectedPage = "Library" },
                    onOpenSettings = { selectedPage = "Settings" },
                    onToggleAura = {
                        flowAuraEnabled = !flowAuraEnabled
                        store.flowAuraEnabled = flowAuraEnabled
                    },
                )
            } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(selectedPage.uppercase(), color = Violet, fontSize = 11.sp, letterSpacing = 2.sp)
                    Text(when (selectedPage) {
                        "Flow" -> "Feel every moment."
                        "Home" -> "Your music universe."
                        "Statistics" -> "Your listening story."
                        "Favorites" -> "Your saved tracks."
                        "Sound Lab" -> "Playback controls."
                        "Settings" -> "Desktop preferences."
                        else -> "Your collection."
                    }, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tracks.size.toString() + " TRACKS", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
                    Spacer(Modifier.width(14.dp))
                    Button(onClick = ::importTracks, shape = RoundedCornerShape(12.dp)) { Text("＋  Import music") }
                }
            }
            Spacer(Modifier.height(22.dp))

            if (selectedPage == "Flow") {
                Card(Modifier.fillMaxWidth().height(250.dp), shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = Panel)) {
                    Row(Modifier.fillMaxSize().background(
                        Brush.linearGradient(listOf(Color(0xFF33234E), Color(0xFF171B2A), Color(0xFF253044))),
                    ).padding(28.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text("SYMPHONY FLOW", color = Color(0xFFC7B7FF), fontSize = 11.sp, letterSpacing = 2.sp)
                            Spacer(Modifier.height(12.dp))
                            Text("Let the music\nmove with you.", fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            Text("A focused listening space for your desktop.", color = Color(0xFFD0CDDC))
                            Spacer(Modifier.height(18.dp))
                            Button(onClick = ::importTracks, shape = RoundedCornerShape(12.dp)) { Text("＋  Add your music") }
                        }
                        Box(Modifier.size(190.dp).background(
                            Brush.radialGradient(listOf(Color(0xFFB69AFF), Color(0xFF6949A4), Color(0xFF24203A))),
                            RoundedCornerShape(38.dp)), contentAlignment = Alignment.Center) {
                            Text("♫", fontSize = 96.sp, color = Color.White)
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (selectedPage == "Statistics") "Listening overview" else if (selectedPage == "Home") "Recently added" else "Your library",
                    fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("LOCAL COLLECTION", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp)
            }
            Spacer(Modifier.height(12.dp))
            Card(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Panel)) {
                if (selectedPage == "Statistics") {
                    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Your listening overview", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SummaryTile("TOTAL PLAYS", totalPlays.toString(), Modifier.weight(1f))
                            SummaryTile("TRACKS", tracks.size.toString(), Modifier.weight(1f))
                            SummaryTile("FAVORITES", favorites.size.toString(), Modifier.weight(1f))
                        }
                        Text("Statistics are stored locally on this Windows profile.", color = Muted, fontSize = 12.sp)
                    }
                } else if (selectedPage == "Sound Lab") {
                    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                        Text("Playback controls", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Master volume", color = Muted, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Slider(value = volume, onValueChange = { volume = it; store.volume = it; player.setVolume(it) }, modifier = Modifier.weight(1f))
                            Text((volume * 100).toInt().toString() + "%", modifier = Modifier.width(48.dp), color = Muted)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Shuffle", modifier = Modifier.weight(1f))
                            Switch(checked = shuffle, onCheckedChange = { shuffle = it; store.shuffle = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Repeat mode: " + when (repeatMode) { "all" -> "All"; "one" -> "One"; else -> "Off" }, modifier = Modifier.weight(1f))
                            Button(onClick = {
                                repeatMode = when (repeatMode) { "off" -> "all"; "all" -> "one"; else -> "off" }
                                store.repeatMode = repeatMode
                            }) { Text("Change") }
                        }
                        HorizontalDivider(color = Muted.copy(alpha = 0.22f))
                        Text("EQ, crossfade, normalization and AutoMix need the Windows DSP engine before they can be enabled. Android controls are not shown as working until their desktop audio path is connected.", color = Muted, fontSize = 12.sp)
                    }
                } else if (selectedPage == "Settings") {
                    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        Text("Desktop settings", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Your imported library, favorites, playback mode and volume are saved locally and restored when SYMPHONY opens.", color = Muted, fontSize = 12.sp)
                        HorizontalDivider(color = Muted.copy(alpha = 0.22f))
                        Text("Flow artwork frame", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("titanium", "crystal", "aurora", "obsidian", "prism", "none").forEach { style ->
                                FilterChip(
                                    selected = flowArtworkStyle == style,
                                    onClick = { flowArtworkStyle = style; store.flowArtworkStyle = style },
                                    label = { Text(style.replaceFirstChar { it.uppercase() }) },
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Heartfall", modifier = Modifier.weight(1f))
                            Switch(checked = flowHeartfallEnabled, onCheckedChange = {
                                flowHeartfallEnabled = it
                                store.flowHeartfallEnabled = it
                            })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Audio-reactive aura", modifier = Modifier.weight(1f))
                            Switch(checked = flowAuraEnabled, onCheckedChange = {
                                flowAuraEnabled = it
                                store.flowAuraEnabled = it
                            })
                        }
                        HorizontalDivider(color = Muted.copy(alpha = 0.22f))
                        Text("Keyboard shortcuts", fontWeight = FontWeight.SemiBold)
                        Text("Space  —  Play / pause", color = Muted, fontSize = 12.sp)
                        Text("Left / Right  —  Seek 5 seconds", color = Muted, fontSize = 12.sp)
                        Text("Up / Down  —  Volume", color = Muted, fontSize = 12.sp)
                        Text("Supported local formats in this preview: MP3, WAV and AIFF.", color = Muted, fontSize = 12.sp)
                    }
                } else if (tracks.isEmpty() || (selectedPage == "Favorites" && favorites.isEmpty())) {
                    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Text(if (selectedPage == "Favorites") "No favorites yet" else "Your library starts here", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text(if (selectedPage == "Favorites") "Tap the heart beside a track to save it here." else "Import MP3, WAV or AIFF files to start listening.", color = Muted)
                        Spacer(Modifier.height(18.dp))
                        Button(onClick = ::importTracks) { Text("Import audio files") }
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize().padding(10.dp)) {
                        val listToShow = if (selectedPage == "Favorites") tracks.filter { it.absolutePath in favorites } else tracks
                        itemsIndexed(listToShow) { _, file ->
                            val trackIndex = tracks.indexOf(file)
                            val active = trackIndex == currentIndex
                            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                                .background(if (active) Color(0xFF27213B) else Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable { playTrack(trackIndex) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(Modifier.size(46.dp), RoundedCornerShape(12.dp), color = Color(0xFF30294A)) {
                                    Box(contentAlignment = Alignment.Center) { Text("♫", color = Color(0xFFD9CCFF), fontSize = 24.sp) }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(file.nameWithoutExtension, fontWeight = FontWeight.Medium, maxLines = 1,
                                        color = if (active) Color(0xFFD9CCFF) else Color.White)
                                    Text(file.parent ?: "Local file", color = Muted, fontSize = 11.sp, maxLines = 1)
                                }
                                Text(if (active && playing) "PLAYING" else "▶", color = if (active) Violet else Muted, fontSize = 11.sp)
                                Text(
                                    if (file.absolutePath in favorites) "♥" else "♡",
                                    modifier = Modifier.clickable {
                                        favorites = if (file.absolutePath in favorites) favorites - file.absolutePath else favorites + file.absolutePath
                                        store.favoritePaths = favorites
                                    }.padding(start = 12.dp, end = 8.dp),
                                    color = if (file.absolutePath in favorites) Color(0xFFFF6B81) else Muted,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                }
            }
            }
            errorMessage?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Color(0xFFFF9292), fontSize = 12.sp) }
            Spacer(Modifier.height(12.dp))
            Card(Modifier.fillMaxWidth().height(94.dp), shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF191D2B))) {
                Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(Modifier.size(54.dp), RoundedCornerShape(12.dp), color = Color(0xFF30294A)) {
                        Box(contentAlignment = Alignment.Center) { Text("♫", color = Color(0xFFD9CCFF), fontSize = 28.sp) }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.width(170.dp)) {
                        Text(tracks.getOrNull(currentIndex)?.nameWithoutExtension ?: "Nothing playing", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(if (currentIndex >= 0) "Local audio" else "Choose a track", color = Muted, fontSize = 11.sp)
                    }
                    Text("⤨", Modifier.clickable { shuffle = !shuffle; store.shuffle = shuffle }.padding(7.dp),
                        color = if (shuffle) Violet else Muted, fontSize = 18.sp)
                    Text("‹", Modifier.clickable { previousTrack() }.padding(8.dp), color = Color.White, fontSize = 26.sp)
                    Text(if (playing) "Ⅱ" else "▶", Modifier.clickable {
                        try { if (currentIndex >= 0) { player.toggle(); playing = player.isPlaying() } }
                        catch (error: Exception) { errorMessage = error.message }
                    }.padding(10.dp), color = Violet, fontSize = 24.sp)
                    Text("›", Modifier.clickable { nextTrack() }.padding(8.dp), color = Color.White, fontSize = 26.sp)
                    Text(
                        when (repeatMode) { "all" -> "↻"; "one" -> "↻¹"; else -> "↻" },
                        Modifier.clickable {
                            repeatMode = when (repeatMode) { "off" -> "all"; "all" -> "one"; else -> "off" }
                            store.repeatMode = repeatMode
                        }.padding(6.dp),
                        color = if (repeatMode == "off") Muted else Violet, fontSize = 16.sp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Slider(value = position.coerceIn(0f, duration), onValueChange = {
                            position = it; player.seekTo(it.toLong())
                        }, valueRange = 0f..duration, enabled = currentIndex >= 0)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(formatTime(position), color = Muted, fontSize = 10.sp)
                            Text(formatTime(duration), color = Muted, fontSize = 10.sp)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Text("VOL", color = Muted, fontSize = 9.sp)
                    Slider(value = volume, onValueChange = { volume = it; store.volume = it; player.setVolume(it) }, modifier = Modifier.width(96.dp))
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier.height(112.dp), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF202638))) {
        Column(Modifier.fillMaxSize().padding(15.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
            Text(value, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun formatTime(milliseconds: Float): String {
    val seconds = (milliseconds / 1000).toInt().coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
