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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

private val Night = Color(0xFF090B12)
private val Panel = Color(0xFF141824)
private val Violet = Color(0xFF9B7BFF)
private val Muted = Color(0xFF9AA2B5)

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "SYMPHONY",
        state = WindowState(width = 1280.dp, height = 820.dp),
    ) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                background = Night,
                surface = Panel,
                primary = Violet,
                secondary = Color(0xFFE7B8BD),
                onBackground = Color(0xFFF5F4FA),
                onSurface = Color(0xFFF5F4FA),
            ),
        ) {
            SymphonyDesktop()
        }
    }
}

@Composable
private fun SymphonyDesktop() {
    var selectedPage by remember { mutableStateOf("Flow") }
    var tracks by remember { mutableStateOf(emptyList<File>()) }

    Row(
        modifier = Modifier.fillMaxSize().background(Night),
    ) {
        Column(
            modifier = Modifier.width(228.dp).fillMaxSize()
                .background(Color(0xFF0D1019)).padding(22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Violet,
                ) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Text("S", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("SYMPHONY", fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("DESKTOP", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                }
            }
            Spacer(Modifier.height(48.dp))
            listOf("Flow", "Home", "Statistics", "Library").forEach { page ->
                val active = selectedPage == page
                Button(
                    onClick = { selectedPage = page },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active) Color(0xFF29233F) else Color.Transparent,
                        contentColor = if (active) Color(0xFFD9CCFF) else Muted,
                    ),
                ) {
                    Text(page, modifier = Modifier.fillMaxWidth(), fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
            Spacer(Modifier.weight(1f))
            Text("PREVIEW BUILD  ·  0.1.0", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 38.dp, vertical = 30.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(selectedPage.uppercase(), color = Violet, fontSize = 11.sp, letterSpacing = 2.sp)
                    Text("Your music. In motion.", fontSize = 29.sp, fontWeight = FontWeight.Bold)
                }
                Text("SYMPHONY  •  DESKTOP", color = Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(28.dp))

            Card(
                modifier = Modifier.fillMaxWidth().height(250.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Panel),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF292044), Color(0xFF171B2A), Color(0xFF20283A)),
                            ),
                        )
                        .padding(30.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("A NEW WAY TO LISTEN", color = Color(0xFFC7B7FF), fontSize = 11.sp, letterSpacing = 2.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("Music, in your
own rhythm.", fontSize = 36.sp, fontWeight = FontWeight.Bold, lineHeight = 42.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("A desktop home for the SYMPHONY listening experience.", color = Color(0xFFD0CDDC))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                val chooser = JFileChooser().apply {
                                    isMultiSelectionEnabled = true
                                    fileFilter = FileNameExtensionFilter(
                                        "Audio files", "mp3", "wav", "flac", "ogg", "m4a", "aac", "aiff",
                                    )
                                }
                                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                    tracks = (tracks + chooser.selectedFiles).distinctBy { it.absolutePath }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Import music")
                        }
                        Spacer(Modifier.width(14.dp))
                        Text("Add tracks from this computer", color = Color(0xFFB8B4C7), fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(26.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (selectedPage == "Library") "Your library" else "Recently added", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("${tracks.size} TRACKS", color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
            }
            Spacer(Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Panel),
            ) {
                if (tracks.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("Your library starts here", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text("Import audio files to see them in your SYMPHONY library.", color = Muted)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        items(tracks) { file ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    modifier = Modifier.size(42.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF30294A),
                                ) {
                                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                        Text("♫", color = Color(0xFFD9CCFF), fontSize = 22.sp)
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.name, fontWeight = FontWeight.Medium, maxLines = 1)
                                    Text(file.parent ?: "Local file", color = Muted, fontSize = 11.sp, maxLines = 1)
                                }
                                Text("LOCAL", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
