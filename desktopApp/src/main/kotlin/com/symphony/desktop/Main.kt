package com.symphony.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.application
import com.symphony.desktop.playback.DesktopAudioSourcePipeline
import com.symphony.desktop.playback.DesktopDualDeckEngine
import com.symphony.desktop.automix.DesktopAutoMixPlanner
import com.symphony.desktop.auth.DesktopFirebaseAuthRepository
import com.symphony.desktop.jam.DesktopJamRepository
import com.symphony.desktop.jam.JamSessionState
import com.symphony.desktop.jam.RemotePlaybackEvent
import com.symphony.desktop.jam.TrackInfoPayload
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.SystemTray
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

private val Night = Color(0xFF090B12)
private val Panel = Color(0xFF141824)
private val Violet = Color(0xFF9B7BFF)
private val Muted = Color(0xFF9AA2B5)
private object DesktopTrayActions {
    @Volatile var togglePlayback: () -> Unit = {}
    @Volatile var nextTrack: () -> Unit = {}
    @Volatile var notify: (String, String) -> Unit = { _, _ -> }
}

private object SymphonyTrayIcon : Painter() {
    override val intrinsicSize = Size(128f, 128f)
    override fun DrawScope.onDraw() {
        drawCircle(Color(0xFF9B7BFF), radius = size.minDimension * 0.48f)
        val barColor = Color(0xFF090B12)
        drawRoundRect(barColor, Offset(size.width * 0.22f, size.height * 0.38f), Size(size.width * 0.11f, size.height * 0.35f), CornerRadius(8f, 8f))
        drawRoundRect(barColor, Offset(size.width * 0.40f, size.height * 0.22f), Size(size.width * 0.11f, size.height * 0.56f), CornerRadius(8f, 8f))
        drawRoundRect(barColor, Offset(size.width * 0.58f, size.height * 0.29f), Size(size.width * 0.11f, size.height * 0.49f), CornerRadius(8f, 8f))
        drawRoundRect(barColor, Offset(size.width * 0.76f, size.height * 0.40f), Size(size.width * 0.08f, size.height * 0.30f), CornerRadius(8f, 8f))
    }
}

private val EqLabels = listOf("25","40","63","100","160","250","400","630","1k","1.6k","2.5k","4k","6.3k","10k","16k")

private fun DesktopTrack.toJamTrack(): TrackInfoPayload = TrackInfoPayload(
    id = videoId ?: stableId,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    source = if (isOnline) "youtube_music" else "local",
)

private fun TrackInfoPayload.toDesktopTrack(): DesktopTrack? {
    if (id.isBlank()) return null
    if (source == "local") return java.io.File(id).takeIf { it.isFile }?.let(DesktopTrackMetadata::read)
    return DesktopTrack(
        file = null,
        title = title,
        artist = artist,
        album = album.orEmpty(),
        artwork = null,
        videoId = id,
        durationMs = durationMs,
    )
}

fun main() = application {
    var windowVisible by remember { mutableStateOf(true) }
    val traySupported = remember { SystemTray.isSupported() }
    val trayState = rememberTrayState()
    var pendingNotification by remember { mutableStateOf<Pair<String, String>?>(null) }
    val notification = rememberNotification(
        pendingNotification?.first ?: "SYMPHONY",
        pendingNotification?.second ?: "Ready",
    )
    SideEffect {
        DesktopTrayActions.notify = { title, message -> pendingNotification = title to message }
    }
    LaunchedEffect(pendingNotification) {
        if (traySupported && pendingNotification != null) {
            trayState.sendNotification(notification)
            pendingNotification = null
        }
    }

    if (traySupported) {
        Tray(
            state = trayState,
            icon = SymphonyTrayIcon,
            tooltip = "SYMPHONY — Your music. In motion.",
            onAction = { windowVisible = true },
            menu = {
                Item("Open SYMPHONY", onClick = { windowVisible = true })
                Item("Play / Pause", onClick = { DesktopTrayActions.togglePlayback() })
                Item("Next track", onClick = { DesktopTrayActions.nextTrack() })
                Item("Exit", onClick = ::exitApplication)
            },
        )
    }

    Window(
        onCloseRequest = { if (traySupported) windowVisible = false else exitApplication() },
        visible = windowVisible,
        title = "SYMPHONY",
        state = WindowState(width = 1440.dp, height = 940.dp),
    ) {
        MaterialTheme(colorScheme = darkColorScheme(
            background = Night, surface = Panel, primary = Violet,
            secondary = Color(0xFFE7B8BD), onBackground = Color(0xFFF5F4FA), onSurface = Color(0xFFF5F4FA),
        )) { SymphonyDesktop() }
    }
}

@Composable
private fun SymphonyDesktop() {
    val scope = rememberCoroutineScope()
    val store = remember { DesktopSettingsStore() }
    val player = remember { DesktopDualDeckEngine() }
    val sources = remember { DesktopAudioSourcePipeline() }
    val musicSearch = remember { DesktopMusicRepository() }
    val lyricsSearch = remember { DesktopLyricsRepository() }
    val downloads = remember { DesktopDownloadManager() }
    val autoMixPlanner = remember { DesktopAutoMixPlanner() }
    val firebaseAuth = remember { DesktopFirebaseAuthRepository() }
    val jam = remember { DesktopJamRepository(store) }
    var downloadRecords by remember { mutableStateOf(downloads.records()) }

    var page by remember { mutableStateOf("Flow") }
    var files by remember { mutableStateOf(store.libraryPaths.map(::File).filter { it.isFile }) }
    var online by remember { mutableStateOf<List<DesktopTrack>>(emptyList()) }
    var recentTracks by remember { mutableStateOf(store.recentlyPlayed.mapNotNull(DesktopRecentItem::toDesktopTrack)) }
    var queueIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var hiddenIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var favorites by remember { mutableStateOf(store.favoritePaths) }
    var currentId by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(1f) }
    var level by remember { mutableFloatStateOf(0f) }
    var volume by remember { mutableFloatStateOf(store.volume) }
    var shuffle by remember { mutableStateOf(store.shuffle) }
    var repeatMode by remember { mutableStateOf(store.repeatMode) }
    var playCount by remember { mutableIntStateOf(store.totalPlays) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var infoText by remember { mutableStateOf<String?>(null) }

    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var chartTracks by remember { mutableStateOf<List<DesktopTrack>>(emptyList()) }
    var chartLoading by remember { mutableStateOf(false) }
    var chartError by remember { mutableStateOf<String?>(null) }
    var lyrics by remember { mutableStateOf<DesktopLyrics?>(null) }
    var lyricsLoading by remember { mutableStateOf(false) }

    var artworkStyle by remember { mutableStateOf(store.flowArtworkStyle) }
    var heartfall by remember { mutableStateOf(store.flowHeartfallEnabled) }
    var aura by remember { mutableStateOf(store.flowAuraEnabled) }

    var eqEnabled by remember { mutableStateOf(store.equalizerEnabled) }
    var eqGains by remember { mutableStateOf(store.equalizerGainsDb) }
    var bassEnabled by remember { mutableStateOf(store.bassEnhancementEnabled) }
    var normalization by remember { mutableStateOf(store.normalizationEnabled) }
    var peakProtection by remember { mutableStateOf(store.peakProtectionEnabled) }
    var clarity by remember { mutableStateOf(store.studioClarityEnabled) }
    var crossfadeSeconds by remember { mutableIntStateOf(store.crossfadeSeconds) }
    var autoMix by remember { mutableStateOf(store.autoMixEnabled) }
    var autoMixStatus by remember { mutableStateOf("AutoMix is ready for local-track analysis.") }

    val localTracks = remember(files) { files.map(DesktopTrackMetadata::read) }
    val pool = remember(localTracks, online) { (localTracks + online).distinctBy(DesktopTrack::stableId) }
    val tracks = remember(pool, queueIds, hiddenIds) {
        val visible = pool.filterNot { it.stableId in hiddenIds }
        val map = visible.associateBy(DesktopTrack::stableId)
        queueIds.mapNotNull(map::get) + visible.filterNot { it.stableId in queueIds }
    }
    val currentIndex = tracks.indexOfFirst { it.stableId == currentId }
    val currentTrack = tracks.getOrNull(currentIndex)
    var playbackRequestId by remember { mutableStateOf(0L) }
    val activeLyricIndex = lyrics?.timestampsMs?.indexOfLast { it <= position.toLong() } ?: -1

    fun applyDsp() {
        store.equalizerEnabled = eqEnabled
        store.equalizerGainsDb = eqGains
        store.bassEnhancementEnabled = bassEnabled
        store.normalizationEnabled = normalization
        store.peakProtectionEnabled = peakProtection
        store.studioClarityEnabled = clarity
        player.setEqualizer(eqGains, eqEnabled)
        player.setEffects(bassEnabled, normalization, peakProtection, clarity)
    }

    fun enqueue(track: DesktopTrack) {
        hiddenIds = hiddenIds - track.stableId
        if (track.stableId !in queueIds) queueIds = queueIds + track.stableId
    }

    fun playTrack(track: DesktopTrack, withTransition: Boolean = true, broadcastJam: Boolean = true, afterLoad: (() -> Unit)? = null) {
        val previous = currentId
        val previousTrack = tracks.firstOrNull { it.stableId == previous }
        val requestId = playbackRequestId + 1L
        playbackRequestId = requestId
        val shouldFade = withTransition && player.isPlaying() && previous != null &&
            (crossfadeSeconds > 0 || autoMix)
        errorText = null
        scope.launch {
            try {
                player.setVolume(volume)
                player.setEqualizer(eqGains, eqEnabled)
                player.setEffects(bassEnabled, normalization, peakProtection, clarity)

                val mixPlan = if (shouldFade && autoMix && previousTrack != null) {
                    withContext(Dispatchers.IO) {
                        autoMixPlanner.plan(previousTrack, track, player.positionMs())
                    }
                } else null
                if (mixPlan != null) {
                    autoMixStatus = mixPlan.summary
                    if (mixPlan.waitForOutgoingBeatMs > 0L) delay(mixPlan.waitForOutgoingBeatMs)
                }
                if (requestId != playbackRequestId) return@launch
                currentId = track.stableId
                val overlapMs = mixPlan?.overlapMs
                    ?: (maxOf(crossfadeSeconds, if (autoMix) 5 else 3) * 1_000L)
                val incomingCueMs = mixPlan?.incomingCueMs ?: 0L

                if (track.isOnline) {
                    val source = sources.resolve(track)
                    if (requestId != playbackRequestId) return@launch
                    if (shouldFade) player.crossfadeTo(source, overlapMs, incomingCueMs)
                    else { player.load(source); player.play() }
                } else {
                    val mediaFile = track.file ?: error("Local media path is missing")
                    if (requestId != playbackRequestId) return@launch
                    if (shouldFade) player.crossfadeTo(mediaFile, overlapMs, incomingCueMs)
                    else { player.load(mediaFile); player.play() }
                }
                if (requestId != playbackRequestId) return@launch
                afterLoad?.invoke()
                if (broadcastJam && jam.sessionState.value is JamSessionState.Active) {
                    jam.broadcastChangeTrack(track.toJamTrack(), positionMs = 0L, isPlaying = true)
                }
                store.incrementPlayCount(track.stableId)
                store.recordRecent(track)
                recentTracks = store.recentlyPlayed.mapNotNull(DesktopRecentItem::toDesktopTrack)
                DesktopTrayActions.notify("Now playing", track.title + " — " + track.artist)
                playCount = store.totalPlays
            } catch (failure: Exception) {
                if (requestId == playbackRequestId) {
                    currentId = previous
                    errorText = failure.message ?: "Playback could not start"
                }
            }
        }
    }

    fun playAt(index: Int) { tracks.getOrNull(index)?.let(::playTrack) }

    fun togglePlayback() {
        if (player.currentTitle() == null) return
        val wasPlaying = player.isPlaying()
        runCatching { player.toggle() }
            .onSuccess {
                if (jam.sessionState.value is JamSessionState.Active) {
                    if (wasPlaying) jam.broadcastPause(position.toLong())
                    else jam.broadcastPlay(position.toLong())
                }
            }
            .onFailure { failure -> errorText = failure.message ?: "Playback control failed" }
    }

    fun nextTrack() {
        if (tracks.isEmpty()) return
        val target = when {
            repeatMode == "one" && currentIndex >= 0 -> currentIndex
            shuffle && tracks.size > 1 -> tracks.indices.filter { it != currentIndex }.random()
            currentIndex in 0 until tracks.lastIndex -> currentIndex + 1
            repeatMode == "all" -> 0
            currentIndex < 0 -> 0
            else -> -1
        }
        if (target >= 0) playAt(target)
    }

    fun previousTrack() {
        if (tracks.isEmpty()) return
        if (position > 3_000f) { player.seekTo(0); position = 0f }
        else playAt(if (currentIndex > 0) currentIndex - 1 else if (repeatMode == "all") tracks.lastIndex else 0)
    }

    fun applyRemoteJamTrack(track: TrackInfoPayload, positionMs: Long, isPlaying: Boolean) {
        val remoteTrack = track.toDesktopTrack() ?: return
        val existing = tracks.firstOrNull { it.stableId == remoteTrack.stableId } ?: remoteTrack
        if (tracks.none { it.stableId == remoteTrack.stableId }) {
            online = (online + remoteTrack).distinctBy(DesktopTrack::stableId)
            enqueue(remoteTrack)
        }
        playTrack(existing, withTransition = false, broadcastJam = false) {
            player.seekTo(positionMs.coerceAtLeast(0L))
            if (isPlaying) player.play() else player.pause()
        }
    }

    fun toggleFavorite(track: DesktopTrack) {
        favorites = if (track.stableId in favorites) favorites - track.stableId else favorites + track.stableId
        store.favoritePaths = favorites
    }

    fun importMusic() {
        val chooser = JFileChooser().apply {
            isMultiSelectionEnabled = true
            fileFilter = FileNameExtensionFilter("Audio files", "mp3","wav","aiff","aif","flac","m4a","aac","ogg","opus","wma")
        }
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            files = (files + chooser.selectedFiles).distinctBy(File::getAbsolutePath)
            store.libraryPaths = files.map(File::getAbsolutePath)
        }
    }

    fun searchTracks() {
        if (query.isBlank() || searching) return
        scope.launch {
            searching = true
            searchError = null
            try {
                val found = withContext(Dispatchers.IO) { musicSearch.search(query, 40) }
                online = (online + found).distinctBy(DesktopTrack::stableId)
                found.forEach(::enqueue)
                if (found.isEmpty()) searchError = "No tracks found. Try another title or artist."
            } catch (failure: Exception) {
                searchError = failure.message ?: "Search failed"
            } finally { searching = false }
        }
    }

    fun loadRegionalCharts() {
        if (chartLoading) return
        chartLoading = true
        chartError = null
        scope.launch {
            try {
                val found = withContext(Dispatchers.IO) { musicSearch.searchRegionalCharts(preferredMarket = "IN") }
                chartTracks = found
                online = (online + found).distinctBy(DesktopTrack::stableId)
                if (found.isEmpty()) chartError = "No public chart tracks were returned. Refresh later or try Discover search."
            } catch (failure: Exception) {
                chartError = failure.message ?: "Regional charts could not be loaded."
            } finally {
                chartLoading = false
            }
        }
    }

    LaunchedEffect(page) {
        if ((page == "Home" || page == "Flow") && chartTracks.isEmpty() && !chartLoading) loadRegionalCharts()
    }

    LaunchedEffect(jam) {
        jam.remotePlaybackEvents.collect { event ->
            val activeUser = (jam.sessionState.value as? JamSessionState.Active)?.userId
            if (event.fromUserId != null && event.fromUserId == activeUser) return@collect
            when (event) {
                is RemotePlaybackEvent.Play -> {
                    if (player.currentTitle() != null) {
                        player.seekTo(event.positionMs.coerceAtLeast(0L))
                        player.play()
                    }
                }
                is RemotePlaybackEvent.Pause -> {
                    if (player.currentTitle() != null) {
                        player.seekTo(event.positionMs.coerceAtLeast(0L))
                        player.pause()
                    }
                }
                is RemotePlaybackEvent.Seek -> {
                    if (player.currentTitle() != null) player.seekTo(event.positionMs.coerceAtLeast(0L))
                }
                is RemotePlaybackEvent.ChangeTrack -> {
                    applyRemoteJamTrack(event.track, event.positionMs, event.isPlaying)
                }
                is RemotePlaybackEvent.FullSync -> {
                    val playback = event.playback
                    if (playback.currentTrack != null) {
                        applyRemoteJamTrack(playback.currentTrack, playback.positionMs, playback.isPlaying)
                    } else if (!playback.isPlaying) {
                        player.pause()
                    }
                }
            }
        }
    }

    fun reorder(track: DesktopTrack, offset: Int) {
        val ids = tracks.map(DesktopTrack::stableId).toMutableList()
        val start = ids.indexOf(track.stableId)
        val end = start + offset
        if (start !in ids.indices || end !in ids.indices) return
        val value = ids[start]; ids[start] = ids[end]; ids[end] = value
        queueIds = ids
    }

    fun downloadTrack(track: DesktopTrack) {
        if (!track.isOnline) { infoText = "This track is already local."; return }
        val safeName = track.title.replace(Regex("[^a-zA-Z0-9._ -]"), "_") + ".audio"
        val chooser = JFileChooser().apply {
            dialogTitle = "Save audio"
            selectedFile = File(System.getProperty("user.home"), "Downloads/" + safeName)
        }
        if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
            val target = chooser.selectedFile
            scope.launch {
                infoText = "Downloading " + track.title + "…"
                try {
                    val saved = downloads.download(track, sources, target) {
                        scope.launch { downloadRecords = downloads.records() }
                    }
                    files = (files + saved).distinctBy(File::getAbsolutePath)
                    store.libraryPaths = files.map(File::getAbsolutePath)
                    downloadRecords = downloads.records()
                    infoText = "Saved " + saved.name
                    DesktopTrayActions.notify("Download complete", saved.name)
                } catch (failure: Exception) {
                    downloadRecords = downloads.records()
                    infoText = failure.message ?: "Download failed"
                }
            }
        }
    }

    fun resumeDownload(record: DesktopDownloadRecord) {
        scope.launch {
            infoText = "Resuming " + record.title + "…"
            try {
                val saved = downloads.resume(record.id, sources) {
                    scope.launch { downloadRecords = downloads.records() }
                }
                files = (files + saved).distinctBy(File::getAbsolutePath)
                store.libraryPaths = files.map(File::getAbsolutePath)
                downloadRecords = downloads.records()
                infoText = "Saved " + saved.name
            } catch (failure: Exception) {
                downloadRecords = downloads.records()
                infoText = failure.message ?: "Resume failed"
            }
        }
    }

    DisposableEffect(player, sources, jam) {
        DesktopTrayActions.togglePlayback = { togglePlayback() }
        DesktopTrayActions.nextTrack = { nextTrack() }
        onDispose {
            DesktopTrayActions.togglePlayback = {}
            DesktopTrayActions.nextTrack = {}
            DesktopMediaKeyService.stop()
            jam.close()
            player.close()
            sources.close()
        }
    }

    SideEffect {
        DesktopMediaKeyService.setHandlers(
            onPlayPause = { scope.launch { if (player.currentTitle() != null) togglePlayback() else if (currentId == null) tracks.firstOrNull()?.let(::playTrack) } },
            onNext = { scope.launch { nextTrack() } },
            onPrevious = { scope.launch { previousTrack() } },
        )
        DesktopMediaKeyService.start()
    }

    LaunchedEffect(player, currentId, tracks, repeatMode, shuffle, autoMix, crossfadeSeconds) {
        var wasPlaying = false
        var fadingTrack: String? = null
        while (true) {
            val active = player.isPlaying()
            position = player.positionMs().toFloat()
            duration = player.durationMs().toFloat().coerceAtLeast(1f)
            level = if (active) player.audioLevel() else 0f
            playing = active
            val fadeWindow = (if (autoMix) maxOf(crossfadeSeconds, 8) else crossfadeSeconds) * 1_000L
            val remaining = (duration - position).toLong()
            if (active && fadeWindow > 0 && remaining in 1..fadeWindow &&
                currentId != null && fadingTrack != currentId && !player.isCrossfading()
            ) {
                fadingTrack = currentId
                nextTrack()
            }
            if (wasPlaying && !active && currentIndex >= 0 &&
                duration > 1f && position >= duration - 350f && fadingTrack != currentId
            ) nextTrack()
            if (!player.isCrossfading() && fadingTrack != currentId) fadingTrack = null
            wasPlaying = active
            delay(180)
        }
    }

    LaunchedEffect(currentTrack?.stableId) {
        val selected = currentTrack
        lyrics = null
        if (selected == null) { lyricsLoading = false; return@LaunchedEffect }
        lyricsLoading = true
        try { lyrics = withContext(Dispatchers.IO) { lyricsSearch.find(selected.artist, selected.title, selected.album, selected.durationMs) } }
        catch (_: Exception) { lyrics = null }
        finally { lyricsLoading = false }
    }

    Row(Modifier.fillMaxSize().background(Night).onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.Spacebar -> { if (player.currentTitle() != null) togglePlayback() else if (currentId == null) tracks.firstOrNull()?.let(::playTrack); true }
            Key.DirectionLeft -> { player.seekTo((position.toLong() - 5_000).coerceAtLeast(0)); true }
            Key.DirectionRight -> { player.seekTo((position.toLong() + 5_000).coerceAtMost(duration.toLong())); true }
            Key.DirectionUp -> { volume = (volume + 0.05f).coerceAtMost(1f); store.volume = volume; player.setVolume(volume); true }
            Key.DirectionDown -> { volume = (volume - 0.05f).coerceAtLeast(0f); store.volume = volume; player.setVolume(volume); true }
            else -> false
        }
    }) {
        Column(Modifier.width(238.dp).fillMaxHeight().background(Color(0xFF0D1019)).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(44.dp), RoundedCornerShape(14.dp), color = Violet) {
                    Box(contentAlignment = Alignment.Center) { Text("S", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black) }
                }
                Spacer(Modifier.width(12.dp))
                Column { Text("SYMPHONY", fontWeight = FontWeight.Bold, letterSpacing = 2.sp); Text("WINDOWS", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp) }
            }
            Spacer(Modifier.height(25.dp))
            listOf("Flow","Now Playing","Home","Discover","Queue","Jam","Lyrics","Downloads","Statistics","Library","Favorites","Sound Lab","Profile","Account","Backup & Restore","Settings").forEach { item ->
                val selected = page == item
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        .background(if (selected) Color(0xFF29233F) else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { page = item }.padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(when(item) { "Flow" -> "◉"; "Home" -> "⌂"; "Discover" -> "⌕"; "Queue" -> "≡"; "Jam" -> "♬"; "Profile" -> "♙"; "Account" -> "◎"; "Lyrics" -> "♪"; "Downloads" -> "↓"; "Statistics" -> "▥"; "Favorites" -> "♥"; else -> "♫" }, color = if (selected) Violet else Muted)
                    Spacer(Modifier.width(12.dp))
                    Text(item, color = if (selected) Color.White else Muted, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
            Spacer(Modifier.weight(1f))
            Text("YOUR SOUND. YOUR SPACE.", color = Muted, fontSize = 9.sp, letterSpacing = 1.1.sp)
            Text("DESKTOP EDITION", color = Muted, fontSize = 9.sp)
        }

        Column(Modifier.weight(1f).fillMaxHeight().padding(
            horizontal = if (page == "Flow") 12.dp else 28.dp,
            vertical = if (page == "Flow") 12.dp else 22.dp,
        )) {
            if (page == "Flow") {
                DesktopFlowScreen(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    tracks = tracks,
                    currentIndex = currentIndex,
                    isPlaying = playing,
                    audioLevel = level,
                    favorites = favorites,
                    artworkStyle = artworkStyle,
                    heartfallEnabled = heartfall,
                    auraEnabled = aura,
                    onPlayTrack = ::playAt,
                    onTogglePlayback = { index ->
                        val target = tracks.getOrNull(index)
                        if (target != null && target.stableId != currentId) playTrack(target)
                        else togglePlayback()
                    },
                    onToggleFavorite = ::toggleFavorite,
                    onOpenLibrary = { page = "Library" },
                    onOpenSettings = { page = "Settings" },
                    onOpenLyrics = { page = "Lyrics" },
                    onToggleAura = { aura = !aura; store.flowAuraEnabled = aura },
                )
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(page.uppercase(), color = Violet, fontSize = 11.sp, letterSpacing = 2.sp)
                        Text(when(page) { "Discover" -> "Find your next favourite."; "Queue" -> "Your listening journey."; "Lyrics" -> "Every word, in time."; "Downloads" -> "Your offline collection."; "Sound Lab" -> "Shape the sound."; "Settings" -> "Make SYMPHONY yours."; "Statistics" -> "Your listening story."; "Now Playing" -> "All the details, one player."; "Jam" -> "Listen together, in sync."; "Profile" -> "Your local listening identity."; "Account" -> "Sign in and sync your settings."; else -> "Your music universe." }, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tracks.size.toString() + " TRACKS", color = Muted, fontSize = 11.sp)
                        Spacer(Modifier.width(10.dp))
                        Button(onClick = ::importMusic) { Text("＋ Import music") }
                    }
                }
                Spacer(Modifier.height(16.dp))
                when (page) {
                    "Home" -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("DISCOVERY MIX", color = Violet, fontSize = 11.sp, letterSpacing = 2.sp)
                                Text("Charts from across music markets", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Button(onClick = ::loadRegionalCharts, enabled = !chartLoading) {
                                Text(if (chartLoading) "Refreshing…" else "Refresh charts")
                            }
                        }
                        chartError?.let { Text(it, color = Color(0xFFFF9B9B), fontSize = 12.sp) }
                        if (chartTracks.isEmpty() && chartLoading) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        } else if (chartTracks.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("Loading global charts…", color = Muted)
                            }
                        } else {
                            Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
                                    itemsIndexed(chartTracks, key = { _, track -> track.stableId }) { _, track ->
                                        TrackRow(
                                            track,
                                            track.stableId == currentId,
                                            track.stableId in favorites,
                                            { enqueue(track); playTrack(track) },
                                            { toggleFavorite(track) },
                                        ) {
                                            Text("＋", Modifier.clickable { enqueue(track) }.padding(8.dp), color = Violet)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "Discover" -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("YouTube Music") }, placeholder = { Text("Songs, artists or albums") })
                            Spacer(Modifier.width(10.dp))
                            Button(onClick = ::searchTracks, enabled = !searching && query.isNotBlank()) { Text(if (searching) "Searching…" else "Search") }
                        }
                        searchError?.let { Text(it, color = Color(0xFFFF9B9B), modifier = Modifier.padding(top = 7.dp)) }
                        Spacer(Modifier.height(12.dp))
                        Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            LazyColumn(Modifier.fillMaxSize().padding(7.dp)) {
                                itemsIndexed(online, key = { _, track -> track.stableId }) { _, track ->
                                    TrackRow(track, track.stableId == currentId, track.stableId in favorites, { enqueue(track); playTrack(track) }, { toggleFavorite(track) }) {
                                        Text("＋", Modifier.clickable { enqueue(track) }.padding(8.dp), color = Violet)
                                    }
                                }
                            }
                        }
                    }
                    "Queue" -> {
                        Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
                                itemsIndexed(tracks, key = { _, track -> track.stableId }) { _, track ->
                                    TrackRow(track, track.stableId == currentId, track.stableId in favorites, { playTrack(track) }, { toggleFavorite(track) }) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("↑", Modifier.clickable { reorder(track, -1) }.padding(5.dp), color = Muted)
                                            Text("↓", Modifier.clickable { reorder(track, 1) }.padding(5.dp), color = Muted)
                                            Text("×", Modifier.clickable { hiddenIds = hiddenIds + track.stableId; queueIds = queueIds.filterNot { it == track.stableId } }.padding(5.dp), color = Muted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "Now Playing" -> DesktopFullPlayer(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        track = currentTrack,
                        playing = playing,
                        position = position,
                        duration = duration,
                        lyrics = lyrics,
                        lyricsLoading = lyricsLoading,
                        isFavorite = currentTrack?.stableId?.let { it in favorites } == true,
                        onPlayPause = { if (player.currentTitle() != null) togglePlayback() else if (currentId == null) tracks.firstOrNull()?.let(::playTrack) },
                        onPrevious = ::previousTrack,
                        onNext = ::nextTrack,
                        onSeek = { value -> position = value; player.seekTo(value.toLong()); if (jam.sessionState.value is JamSessionState.Active) jam.broadcastSeek(value.toLong()) },
                        onFavorite = { currentTrack?.let(::toggleFavorite) },
                        onOpenLyrics = { page = "Lyrics" },
                    )
                    "Lyrics" -> {
                        Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(currentTrack?.title ?: "Nothing playing", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                Text(currentTrack?.artist ?: "Choose a track", color = Muted)
                                lyrics?.let { Text("Source · " + it.source + if (it.wordTimings.isNotEmpty()) " · Word-synced" else if (it.synced) " · Line-synced" else " · Plain", color = Violet, fontSize = 10.sp) }
                                Spacer(Modifier.height(18.dp))
                                when {
                                    lyricsLoading -> CircularProgressIndicator()
                                    lyrics == null -> Text("No lyrics found for this track.", color = Muted)
                                    else -> LazyColumn(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        itemsIndexed(lyrics!!.lines) { index, line ->
                                            val active = lyrics!!.synced && index == activeLyricIndex
                                            Text(
                                                line,
                                                fontSize = if (active) 22.sp else 19.sp,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                color = if (active) Color(0xFFCBB8FF) else Color(0xFFEAE6F7),
                                                modifier = Modifier.padding(vertical = 7.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "Downloads" -> {
                        Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("OFFLINE DOWNLOADS", color = Violet, fontSize = 11.sp, letterSpacing = 2.sp)
                                        Text("Resumable download queue", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Button(onClick = { currentTrack?.let(::downloadTrack) }, enabled = currentTrack?.isOnline == true) {
                                        Text("＋ Download current")
                                    }
                                }
                                infoText?.let { Text(it, color = Muted, fontSize = 12.sp) }
                                if (downloadRecords.isEmpty()) {
                                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text("Your offline queue is empty.", color = Muted)
                                    }
                                } else {
                                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        itemsIndexed(downloadRecords, key = { _, record -> record.id }) { _, record ->
                                            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2231))) {
                                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        Text(record.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(record.artist, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(
                                                            record.progress?.let { value ->
                                                                record.status.uppercase() + " · " + (value * 100f).toInt() + "% · " + record.bytesDownloaded + " bytes"
                                                            } ?: (record.status.uppercase() + " · " + record.bytesDownloaded + " bytes"),
                                                            color = Muted,
                                                            fontSize = 10.sp,
                                                        )
                                                        record.errorMessage?.let { Text(it, color = Color(0xFFFFB4AB), fontSize = 10.sp) }
                                                    }
                                                    if (record.status != DesktopDownloadRecord.STATUS_COMPLETED) {
                                                        TextButton(onClick = { resumeDownload(record) }) { Text("Resume") }
                                                    } else {
                                                        Text("✓", color = Color(0xFF9BD6B2), modifier = Modifier.padding(horizontal = 10.dp))
                                                    }
                                                    TextButton(onClick = {
                                                        downloads.remove(record.id, deletePartial = true)
                                                        downloadRecords = downloads.records()
                                                    }) { Text("Remove") }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "Sound Lab" -> {
                        Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Column(Modifier.fillMaxSize().padding(20.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("15-band equalizer", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    Switch(checked = eqEnabled, onCheckedChange = { eqEnabled = it; applyDsp() })
                                }
                                Text("Bands process PCM before Windows audio output.", color = Muted, fontSize = 11.sp)
                                (0..2).forEach { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        (row * 5 until row * 5 + 5).forEach { index ->
                                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(EqLabels[index], color = Muted, fontSize = 9.sp)
                                                Text(eqGains[index].toInt().toString() + "dB", color = Color(0xFFD9CCFF), fontSize = 10.sp)
                                                Slider(value = eqGains[index], onValueChange = { value -> eqGains = eqGains.copyOf().also { it[index] = value }; applyDsp() }, valueRange = -12f..12f, modifier = Modifier.height(104.dp))
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = Muted.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 7.dp))
                                DspOption("Bass enhancement", bassEnabled) { bassEnabled = it; applyDsp() }
                                DspOption("Loudness normalization", normalization) { normalization = it; applyDsp() }
                                DspOption("Peak protection", peakProtection) { peakProtection = it; applyDsp() }
                                DspOption("Studio Master Clarity", clarity) { clarity = it; applyDsp() }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Crossfade: " + crossfadeSeconds + "s", Modifier.width(130.dp), color = Muted)
                                    Slider(value = crossfadeSeconds.toFloat(), onValueChange = { crossfadeSeconds = it.toInt(); store.crossfadeSeconds = crossfadeSeconds }, valueRange = 0f..12f, steps = 11)
                                }
                                DspOption("AutoMix (automatic crossfade)", autoMix) { autoMix = it; store.autoMixEnabled = it }
                                Text(autoMixStatus, color = Violet, fontSize = 10.sp)
                                Text("Local tracks are analysed from FFmpeg-decoded PCM. High-confidence phrase and Camelot compatibility guides cue points; online streams use a safe crossfade fallback. Tempo-stretch, bass-swap automation and cloud analysis remain platform gaps.", color = Muted, fontSize = 10.sp)
                            }
                        }
                    }
                    "Jam" -> DesktopJamScreen(
                        repository = jam,
                        store = store,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    "Profile" -> DesktopProfileScreen(
                        store = store,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    "Account" -> DesktopAccountScreen(
                        store = store,
                        auth = firebaseAuth,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        onRestored = {
                            files = store.libraryPaths.map(::File).filter { it.isFile }
                            recentTracks = store.recentlyPlayed.mapNotNull(DesktopRecentItem::toDesktopTrack)
                            favorites = store.favoritePaths
                            volume = store.volume
                            shuffle = store.shuffle
                            repeatMode = store.repeatMode
                            artworkStyle = store.flowArtworkStyle
                            heartfall = store.flowHeartfallEnabled
                            aura = store.flowAuraEnabled
                            eqEnabled = store.equalizerEnabled
                            eqGains = store.equalizerGainsDb
                            bassEnabled = store.bassEnhancementEnabled
                            normalization = store.normalizationEnabled
                            peakProtection = store.peakProtectionEnabled
                            clarity = store.studioClarityEnabled
                            crossfadeSeconds = store.crossfadeSeconds
                            autoMix = store.autoMixEnabled
                            player.setVolume(volume)
                            player.setEqualizer(eqGains, eqEnabled)
                            player.setEffects(bassEnabled, normalization, peakProtection, clarity)
                        },
                    )
                    "Backup & Restore" -> DesktopBackupScreen(
                        store = store,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        onRestored = {
                            files = store.libraryPaths.map(::File).filter { it.isFile }
                            favorites = store.favoritePaths
                            volume = store.volume
                            shuffle = store.shuffle
                            repeatMode = store.repeatMode
                            eqEnabled = store.equalizerEnabled
                            eqGains = store.equalizerGainsDb
                            bassEnabled = store.bassEnhancementEnabled
                            normalization = store.normalizationEnabled
                            peakProtection = store.peakProtectionEnabled
                            clarity = store.studioClarityEnabled
                            crossfadeSeconds = store.crossfadeSeconds
                            autoMix = store.autoMixEnabled
                            artworkStyle = store.flowArtworkStyle
                            heartfall = store.flowHeartfallEnabled
                            aura = store.flowAuraEnabled
                            player.setVolume(volume)
                            player.setEqualizer(eqGains, eqEnabled)
                            player.setEffects(bassEnabled, normalization, peakProtection, clarity)
                        },
                    )
                    "Settings" -> {
                        Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Column(Modifier.fillMaxSize().padding(25.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Flow appearance", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    listOf("titanium","crystal","aurora","obsidian","prism","none").forEach { style ->
                                        FilterChip(selected = artworkStyle == style, onClick = { artworkStyle = style; store.flowArtworkStyle = style }, label = { Text(style.replaceFirstChar { it.uppercase() }) })
                                    }
                                }
                                DspOption("Heartfall", heartfall) { heartfall = it; store.flowHeartfallEnabled = it }
                                DspOption("Audio-reactive aura", aura) { aura = it; store.flowAuraEnabled = it }
                                HorizontalDivider(color = Muted.copy(alpha = 0.2f))
                                Text("Space: play/pause    Left/Right: seek    Up/Down: volume", color = Muted)
                                Text("Windows media keys: Play/Pause, Previous, Next", color = Muted)
                            }
                        }
                    }
                    "Statistics" -> {
                        Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                StatTile("PLAYS", playCount.toString(), Modifier.weight(1f))
                                StatTile("TRACKS", tracks.size.toString(), Modifier.weight(1f))
                                StatTile("FAVORITES", favorites.size.toString(), Modifier.weight(1f))
                            }
                        }
                    }
                    else -> {
                        val visible = when(page) {
                            "Favorites" -> tracks.filter { it.stableId in favorites }
                            "Library" -> localTracks + online
                            else -> tracks.take(16)
                        }
                        Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            if (visible.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(if (page == "Favorites") "No favorites yet" else "Your music starts here", fontWeight = FontWeight.SemiBold)
                                        Spacer(Modifier.height(8.dp))
                                        Button(onClick = { if (page == "Favorites") page = "Discover" else importMusic() }) { Text(if (page == "Favorites") "Discover music" else "Import audio") }
                                    }
                                }
                            } else {
                                LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
                                    itemsIndexed(visible, key = { _, track -> track.stableId }) { _, track ->
                                        TrackRow(track, track.stableId == currentId, track.stableId in favorites, { enqueue(track); playTrack(track) }, { toggleFavorite(track) }) {
                                            if (track.isOnline) Text("↓", Modifier.clickable { downloadTrack(track) }.padding(7.dp), color = Muted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                errorText?.let { Text(it, color = Color(0xFFFF9B9B), fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp)) }
            }

            Spacer(Modifier.height(9.dp))
            NowPlayingBar(
                track = currentTrack, playing = playing, position = position, duration = duration,
                volume = volume, shuffle = shuffle, repeatMode = repeatMode,
                onPrevious = ::previousTrack, onToggle = { if (player.currentTitle() != null) togglePlayback() else if (currentId == null) tracks.firstOrNull()?.let(::playTrack) },
                onNext = ::nextTrack, onSeek = { value -> position = value; player.seekTo(value.toLong()) },
                onVolume = { value -> volume = value; store.volume = value; player.setVolume(value) },
                onShuffle = { shuffle = !shuffle; store.shuffle = shuffle },
                onRepeat = { repeatMode = when(repeatMode) { "off" -> "all"; "all" -> "one"; else -> "off" }; store.repeatMode = repeatMode },
                onQueue = { page = "Queue" },
                onOpenPlayer = { page = "Now Playing" },
            )
        }
    }
}

@Composable
private fun TrackRow(track: DesktopTrack, active: Boolean, favorite: Boolean, onPlay: () -> Unit, onFavorite: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 3.dp)
        .background(if (active) Color(0xFF29233F) else Color.Transparent, RoundedCornerShape(12.dp))
        .clickable(onClick = onPlay).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(Modifier.size(46.dp), RoundedCornerShape(10.dp), color = Color(0xFF30294A)) {
            Box(contentAlignment = Alignment.Center) {
                if (track.artwork != null) Image(track.artwork, track.title, Modifier.fillMaxSize())
                else Text("♫", color = Color(0xFFD9CCFF), fontSize = 23.sp)
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, fontWeight = FontWeight.SemiBold, color = if (active) Color(0xFFD9CCFF) else Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOf(track.artist, track.album.takeIf(String::isNotBlank)).filterNotNull().joinToString(" • "), color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(if (track.isOnline) "ONLINE" else "LOCAL", color = Muted, fontSize = 8.sp)
        Text(if (favorite) "♥" else "♡", Modifier.clickable(onClick = onFavorite).padding(horizontal = 8.dp), color = if (favorite) Color(0xFFFF6B81) else Muted)
        trailing()
    }
}

@Composable
private fun NowPlayingBar(
    track: DesktopTrack?, playing: Boolean, position: Float, duration: Float, volume: Float,
    shuffle: Boolean, repeatMode: String, onPrevious: () -> Unit, onToggle: () -> Unit,
    onNext: () -> Unit, onSeek: (Float) -> Unit, onVolume: (Float) -> Unit,
    onShuffle: () -> Unit, onRepeat: () -> Unit, onQueue: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    Card(Modifier.fillMaxWidth().height(94.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF191D2B))) {
        Row(Modifier.fillMaxSize().padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(50.dp), RoundedCornerShape(10.dp), color = Color(0xFF30294A)) {
                Box(contentAlignment = Alignment.Center) {
                    if (track?.artwork != null) Image(track.artwork, track.title, Modifier.fillMaxSize())
                    else Text("♫", color = Color(0xFFD9CCFF), fontSize = 26.sp)
                }
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.width(150.dp).clickable(onClick = onOpenPlayer)) {
                Text(track?.title ?: "Nothing playing", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track?.artist ?: "Choose music", color = Muted, fontSize = 10.sp, maxLines = 1)
            }
            Text("⤨", Modifier.clickable(onClick = onShuffle).padding(6.dp), color = if (shuffle) Violet else Muted)
            Text("‹", Modifier.clickable(onClick = onPrevious).padding(6.dp), color = Color.White, fontSize = 24.sp)
            Text(if (playing) "Ⅱ" else "▶", Modifier.clickable(onClick = onToggle).padding(8.dp), color = Violet, fontSize = 21.sp)
            Text("›", Modifier.clickable(onClick = onNext).padding(6.dp), color = Color.White, fontSize = 24.sp)
            Text(when(repeatMode) { "all" -> "↻"; "one" -> "↻¹"; else -> "↻" }, Modifier.clickable(onClick = onRepeat).padding(6.dp), color = if (repeatMode == "off") Muted else Violet)
            Text("☷", Modifier.clickable(onClick = onQueue).padding(6.dp), color = Muted)
            Column(Modifier.weight(1f)) {
                Slider(value = position.coerceIn(0f, duration), onValueChange = onSeek, valueRange = 0f..duration, enabled = track != null)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatTime(position), color = Muted, fontSize = 9.sp)
                    Text(formatTime(duration), color = Muted, fontSize = 9.sp)
                }
            }
            Spacer(Modifier.width(9.dp))
            Text("VOL", color = Muted, fontSize = 9.sp)
            Slider(value = volume, onValueChange = onVolume, modifier = Modifier.width(90.dp))
        }
    }
}

@Composable
private fun DspOption(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier.height(108.dp), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF202638))) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            Text(value, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun formatTime(ms: Float): String {
    val seconds = (ms / 1_000f).toInt().coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
