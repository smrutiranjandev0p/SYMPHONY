package com.symphony.desktop

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

@Composable
fun DesktopProfileScreen(
    store: DesktopSettingsStore,
    modifier: Modifier = Modifier,
) {
    var displayName by remember { mutableStateOf(store.profileDisplayName) }
    var email by remember { mutableStateOf(store.profileEmail) }
    var avatarPath by remember { mutableStateOf(store.profileAvatarPath) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val avatar = remember(avatarPath) {
        runCatching {
            val file = File(avatarPath)
            if (file.isFile) org.jetbrains.skia.Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap() else null
        }.getOrNull()
    }

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("MY PROFILE", color = Color(0xFF9B7BFF), fontSize = 11.sp, letterSpacing = 2.sp)
        Text("Your SYMPHONY identity", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF141824))) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (avatar != null) {
                    Image(
                        bitmap = avatar,
                        contentDescription = "Profile photo",
                        modifier = Modifier.size(112.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    androidx.compose.foundation.layout.Box(
                        Modifier.size(112.dp).clip(CircleShape).background(Color(0xFF30284B)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(displayName.firstOrNull()?.uppercase() ?: "S", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(onClick = {
                    val chooser = JFileChooser().apply {
                        dialogTitle = "Choose profile photo"
                        fileFilter = FileNameExtensionFilter("Images", "png", "jpg", "jpeg", "webp", "bmp")
                    }
                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                        avatarPath = chooser.selectedFile.absolutePath
                        saveMessage = null
                    }
                }) { Text("Change photo") }
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(64); saveMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Public name") },
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(254); saveMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Contact email") },
                )
                Text("This is a local profile contact field, not a verified sign-in email.", color = Color(0xFF9AA2B5), fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = {
                        store.profileDisplayName = displayName
                        store.profileEmail = email
                        store.profileAvatarPath = avatarPath
                        saveMessage = "Profile saved on this Windows device."
                        errorMessage = null
                    }) { Text("Save profile") }
                }
                saveMessage?.let { Text(it, color = Color(0xFF9BD6B2), fontSize = 12.sp) }
                errorMessage?.let { Text(it, color = Color(0xFFFF9B9B), fontSize = 12.sp) }
            }
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF141824))) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ACCOUNT & CLOUD SYNC", fontWeight = FontWeight.SemiBold)
                Text(
                    "This preview stores profile details locally. SYMPHONY account sign-in, Google/Facebook OAuth and cloud profile sync are still being ported and are not active in this Windows build.",
                    color = Color(0xFF9AA2B5),
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}
