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
    val player = remember { DesktopPlaybackEngine() }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(1f) }
    var volume by remember { mutableFloatStateOf(store.volume) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(player) { onDispose { player.close() } }
    LaunchedEffect(player) {
        while (true) {
            playing = player.isPlaying()
            position = player.positionMs().toFloat()
            duration = player.durationMs().toFloat().coerceAtLeast(1f)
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
            errorMessage = null
        } catch (error: Exception) {
            errorMessage = error.message ?: "Unable to play this audio file"
            playing = false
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

    Row(Modifier.fillMaxSize().background(Night)) {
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

        Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 34.dp, vertical = 26.dp)) {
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
                    Text("\${tracks.size} TRACKS", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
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
                if (tracks.isEmpty()) {
                    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Text("Your library starts here", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text("Import MP3, WAV or AIFF files to start listening.", color = Muted)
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
                    Text("‹", Modifier.clickable {
                        if (position > 3000f) { player.seekTo(0); position = 0f }
                        else if (currentIndex > 0) playTrack(currentIndex - 1)
                    }.padding(8.dp), color = Color.White, fontSize = 26.sp)
                    Text(if (playing) "Ⅱ" else "▶", Modifier.clickable {
                        try { if (currentIndex >= 0) { player.toggle(); playing = player.isPlaying() } }
                        catch (error: Exception) { errorMessage = error.message }
                    }.padding(10.dp), color = Violet, fontSize = 24.sp)
                    Text("›", Modifier.clickable {
                        val next = when {
                            repeatMode == "one" && currentIndex >= 0 -> currentIndex
                            shuffle && tracks.size > 1 -> tracks.indices.filter { it != currentIndex }.random()
                            currentIndex + 1 < tracks.size -> currentIndex + 1
                            repeatMode == "all" -> 0
                            else -> -1
                        }
                        if (next >= 0) playTrack(next)
                    }.padding(8.dp), color = Color.White, fontSize = 26.sp)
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

private fun formatTime(milliseconds: Float): String {
    val seconds = (milliseconds / 1000).toInt().coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
