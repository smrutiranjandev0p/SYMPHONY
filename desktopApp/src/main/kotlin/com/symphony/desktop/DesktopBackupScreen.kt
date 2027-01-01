package com.symphony.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.filechooser.FileNameExtensionFilter

@Composable
fun DesktopBackupScreen(
    store: DesktopSettingsStore,
    modifier: Modifier = Modifier,
    onRestored: () -> Unit,
) {
    val manager = remember { DesktopBackupManager() }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("PORTABLE BACKUP", color = Color(0xFF9B7BFF), fontSize = 11.sp, letterSpacing = 2.sp)
        Text("Protect your SYMPHONY setup", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF141824))) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Included in the backup", fontWeight = FontWeight.SemiBold)
                Text(
                    "Profile details, Flow and appearance preferences, equalizer and audio settings, Jam connection settings, library file references, favourites and local play counters.",
                    color = Color(0xFF9AA2B5),
                    fontSize = 12.sp,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        enabled = !working,
                        onClick = {
                            val chooser = JFileChooser().apply {
                                dialogTitle = "Save SYMPHONY Desktop backup"
                                dialogType = JFileChooser.SAVE_DIALOG
                                fileFilter = FileNameExtensionFilter("SYMPHONY backup (*.symphony-backup)", "symphony-backup")
                                selectedFile = File(System.getProperty("user.home"), "Documents/SYMPHONY-backup.symphony-backup")
                            }
                            if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                                working = true
                                status = null
                                error = null
                                runCatching {
                                    val target = chooser.selectedFile.let { file ->
                                        if (file.name.endsWith(".symphony-backup")) file
                                        else File(file.parentFile, file.name + ".symphony-backup")
                                    }
                                    manager.export(store, target)
                                }.onSuccess { saved -> status = "Backup saved: " + saved.absolutePath }
                                    .onFailure { failure -> error = failure.message ?: "Backup export failed" }
                                working = false
                            }
                        },
                    ) { Text(if (working) "Working…" else "Export backup") }
                    TextButton(
                        enabled = !working,
                        onClick = {
                            val chooser = JFileChooser().apply {
                                dialogTitle = "Restore SYMPHONY Desktop backup"
                                fileFilter = FileNameExtensionFilter("SYMPHONY backup (*.symphony-backup)", "symphony-backup")
                            }
                            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                val source = chooser.selectedFile
                                val confirmed = JOptionPane.showConfirmDialog(
                                    null,
                                    "Restore SYMPHONY settings from this backup? Current Desktop settings will be replaced. Audio files are not copied by the backup.",
                                    "Restore SYMPHONY backup",
                                    JOptionPane.YES_NO_OPTION,
                                    JOptionPane.WARNING_MESSAGE,
                                ) == JOptionPane.YES_OPTION
                                if (confirmed) {
                                    working = true
                                    status = null
                                    error = null
                                    runCatching { manager.restore(source) }
                                        .onSuccess { snapshot ->
                                            store.restoreBackupSnapshot(snapshot)
                                            status = "Backup restored. Missing files can be re-linked from Library."
                                            onRestored()
                                        }
                                        .onFailure { failure -> error = failure.message ?: "Backup restore failed" }
                                    working = false
                                }
                            }
                        },
                    ) { Text("Restore backup") }
                }
            }
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF141824))) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Privacy and portability", fontWeight = FontWeight.SemiBold)
                Text(
                    "Audio files are not embedded; the backup stores their file paths. Move files separately and re-import them on another PC. Passwords, OAuth refresh tokens and service credentials are deliberately excluded. A profile avatar is restored as its original local path, so re-select the image if it has moved.",
                    color = Color(0xFF9AA2B5),
                    fontSize = 12.sp,
                )
            }
        }
        status?.let { Text(it, color = Color(0xFF9BD6B2), fontSize = 12.sp) }
        error?.let { Text(it, color = Color(0xFFFF9B9B), fontSize = 12.sp) }
        Spacer(Modifier.height(2.dp))
    }
}
