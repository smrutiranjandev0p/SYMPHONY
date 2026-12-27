package com.symphony.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.symphony.desktop.jam.DesktopJamRepository
import com.symphony.desktop.jam.JamSessionState
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@Composable
fun DesktopJamScreen(
    repository: DesktopJamRepository,
    store: DesktopSettingsStore,
    modifier: Modifier = Modifier,
) {
    val session by repository.sessionState.collectAsState()
    val messages by repository.chatMessages.collectAsState()
    val notice by repository.notice.collectAsState()
    var displayName by remember { mutableStateOf(store.jamDisplayName) }
    var roomCode by remember { mutableStateOf("") }
    var chatText by remember { mutableStateOf("") }
    var roomMode by remember { mutableStateOf(store.jamRoomMode) }
    var serverUrl by remember { mutableStateOf(store.jamServerUrl) }
    var serverUrl by remember { mutableStateOf(store.jamServerUrl) }
    var roomCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var info by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val cardColor = Color(0xFF141824)
    val accent = Color(0xFF9B7BFF)
    val muted = Color(0xFF9AA2B5)

    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("SYMPHONY JAM", color = accent, fontSize = 11.sp, letterSpacing = 2.sp)
                Text("Listen together, wherever you are.", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = {
                scope.launch {
                    roomCounts = repository.fetchRoomCounts()
                    info = "Room list refreshed."
                }
            }) { Text("Refresh rooms") }
        }

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cardColor)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Join or create a room", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { next -> displayName = next.take(48); store.jamDisplayName = next.trim().take(48) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Your display name") },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Jam WebSocket server") },
                    )
                    TextButton(onClick = {
                        val normalized = serverUrl.trim()
                        if (normalized.startsWith("wss://") || normalized.startsWith("ws://")) {
                            store.jamServerUrl = normalized
                            repository.serverUrl = normalized
                            info = "Jam server saved."
                        } else {
                            info = "Use a secure wss:// server URL."
                        }
                    }) { Text("Save server") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = roomMode == "collaborative",
                        onClick = { roomMode = "collaborative"; store.jamRoomMode = "collaborative" },
                        label = { Text("Collaborative") },
                    )
                    FilterChip(
                        selected = roomMode == "host_only",
                        onClick = { roomMode = "host_only"; store.jamRoomMode = "host_only" },
                        label = { Text("Host controls") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { repository.createRoom(displayName, roomMode) },
                        enabled = displayName.isNotBlank() && session !is JamSessionState.Connecting,
                    ) { Text("Create room") }
                    OutlinedTextField(
                        value = roomCode,
                        onValueChange = { roomCode = it.uppercase().filter(Char::isLetterOrDigit).take(8) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Room code") },
                    )
                    Button(
                        onClick = { repository.joinRoom(roomCode, displayName) },
                        enabled = roomCode.isNotBlank() && displayName.isNotBlank() && session !is JamSessionState.Connecting,
                    ) { Text("Join") }
                }
                if (roomCounts.isNotEmpty()) {
                    Text(
                        roomCounts.entries.joinToString("   ") { (code, count) -> "$code · $count listeners" },
                        color = muted,
                        fontSize = 12.sp,
                    )
                }
                info?.let { Text(it, color = muted, fontSize = 12.sp) }
            }
        }

        notice?.let { n ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF332B22))) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(n.message, color = Color(0xFFFFD6A5))
                        if (n.retryAtMs > 0L) Text("Cooldown active", color = muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = repository::clearNotice) { Text("Dismiss") }
                }
            }
        }

        when (val state = session) {
            JamSessionState.Disconnected -> Text("Not connected", color = muted)
            is JamSessionState.Connecting -> Text(
                if (state.roomCode.isNullOrBlank()) "Connecting to SYMPHONY Jam…" else "Joining room ${state.roomCode}…",
                color = accent,
            )
            is JamSessionState.Error -> Text(state.message, color = Color(0xFFFF9B9B))
            is JamSessionState.Active -> {
                Card(Modifier.fillMaxWidth().weight(1f), colors = CardDefaults.cardColors(containerColor = cardColor)) {
                    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(state.roomName.ifBlank { "Room ${state.roomCode}" }, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${state.participants.size} listeners · ${if (state.isHost) "Host" else "Listener"} · ${state.roomMode}",
                                    color = muted,
                                    fontSize = 12.sp,
                                )
                            }
                            Button(onClick = repository::leaveRoom) { Text("Leave room") }
                        }
                        state.currentTrack?.let { track ->
                            Text("Now playing: ${track.title} — ${track.artist}", color = accent)
                            Text(if (state.isPlaying) "Playing" else "Paused", color = muted, fontSize = 12.sp)
                        } ?: Text("Nothing is playing in this room yet.", color = muted)
                        Text("Participants", fontWeight = FontWeight.SemiBold)
                        Text(
                            state.participants.joinToString("  •  ") {
                                it.name + when { it.isCoHost -> " (Co-host)"; it.isHost -> " (Host)"; else -> "" }
                            },
                            color = muted,
                            fontSize = 12.sp,
                        )
                        HorizontalDivider(color = muted.copy(alpha = 0.2f))
                        Text("Room chat", fontWeight = FontWeight.SemiBold)
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(messages, key = { it.id }) { message ->
                                Column(Modifier.fillMaxWidth().background(Color(0xFF0D1019), RoundedCornerShape(10.dp)).padding(9.dp)) {
                                    Text(message.userName + if (message.isHost) " · Host" else "", color = accent, fontSize = 11.sp)
                                    Text(message.text, fontSize = 13.sp)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = chatText,
                                onValueChange = { chatText = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                label = { Text("Message the room") },
                            )
                            Button(onClick = {
                                repository.sendChat(chatText)
                                chatText = ""
                            }, enabled = chatText.isNotBlank()) { Text("Send") }
                        }
                        if (state.isHost) {
                            Text("You're hosting. Playback changes are shared with the room when you use SYMPHONY controls.", color = muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
