package com.symphony.desktop

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class DesktopBackupSnapshot(
    val schemaVersion: Int = 1,
    val createdAtEpochMs: Long,
    val profileDisplayName: String = "",
    val profileEmail: String = "",
    val profileAvatarPath: String = "",
    val jamDisplayName: String = "",
    val jamServerUrl: String = "",
    val jamRoomMode: String = "collaborative",
    val theme: String = "dark",
    val flowArtworkStyle: String = "titanium",
    val flowHeartfallEnabled: Boolean = true,
    val flowAuraEnabled: Boolean = true,
    val volume: Float = 0.85f,
    val shuffle: Boolean = false,
    val repeatMode: String = "off",
    val equalizerEnabled: Boolean = false,
    val equalizerGainsDb: List<Float> = List(15) { 0f },
    val bassEnhancementEnabled: Boolean = false,
    val normalizationEnabled: Boolean = false,
    val peakProtectionEnabled: Boolean = true,
    val studioClarityEnabled: Boolean = false,
    val crossfadeSeconds: Int = 5,
    val autoMixEnabled: Boolean = false,
    val recentlyPlayed: List<DesktopRecentItem> = emptyList(),
    val libraryPaths: List<String> = emptyList(),
    val favoritePaths: List<String> = emptyList(),
    val totalPlays: Int = 0,
    val lastPlayedPath: String? = null,
    val lastPlayedAt: Long = 0L,
)

@Serializable
private data class DesktopBackupEnvelope(
    val type: String = "symphony-desktop-backup",
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val snapshot: DesktopBackupSnapshot,
)

/**
 * Portable settings/library-index backup for the Windows edition.
 *
 * Audio files and third-party credentials are deliberately not embedded:
 * library entries are absolute file references, while sign-in secrets are
 * kept outside the preferences store and must never be exported in plaintext.
 */
class DesktopBackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = false
        explicitNulls = true
    }

    fun export(store: DesktopSettingsStore, destination: File): File {
        val parent = destination.absoluteFile.parentFile ?: File(".").absoluteFile
        if (!parent.exists() && !parent.mkdirs()) throw IOException("Unable to create backup folder")
        val envelope = DesktopBackupEnvelope(
            exportedAtEpochMs = System.currentTimeMillis(),
            snapshot = store.exportBackupSnapshot(),
        )
        validate(envelope.snapshot)
        val payload = json.encodeToString(envelope).toByteArray(Charsets.UTF_8)
        if (payload.size > MAX_BACKUP_BYTES) throw IOException("Backup is larger than the supported size")
        val temporary = File(parent, destination.name + ".tmp")
        try {
            ZipOutputStream(temporary.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(BACKUP_ENTRY))
                zip.write(payload)
                zip.closeEntry()
            }
            try {
                Files.move(
                    temporary.toPath(),
                    destination.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (failure: Exception) {
            temporary.delete()
            throw failure
        }
        return destination
    }

    fun restore(source: File): DesktopBackupSnapshot {
        if (!source.isFile) throw IOException("Backup file does not exist")
        if (source.length() > MAX_BACKUP_BYTES) throw IOException("Backup file exceeds the supported size")
        var payload: ByteArray? = null
        ZipInputStream(source.inputStream().buffered()).use { zip ->
            var entries = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > 4) throw IOException("Backup contains too many entries")
                if (entry.isDirectory || entry.name != BACKUP_ENTRY) {
                    throw IOException("Backup contains an unexpected archive entry")
                }
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0
                while (true) {
                    val count = zip.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_BACKUP_BYTES) throw IOException("Backup content exceeds the supported size")
                    out.write(buffer, 0, count)
                }
                payload = out.toByteArray()
                zip.closeEntry()
            }
        }
        val bytes = payload ?: throw IOException("Backup archive is empty")
        val envelope = try {
            json.decodeFromString<DesktopBackupEnvelope>(bytes.toString(Charsets.UTF_8))
        } catch (failure: Exception) {
            throw IOException("Backup format is invalid or unsupported", failure)
        }
        if (envelope.type != "symphony-desktop-backup" || envelope.schemaVersion != SUPPORTED_SCHEMA) {
            throw IOException("This backup was created by an unsupported SYMPHONY Desktop version")
        }
        validate(envelope.snapshot)
        return envelope.snapshot
    }

    private fun validate(snapshot: DesktopBackupSnapshot) {
        if (snapshot.schemaVersion != SUPPORTED_SCHEMA) throw IOException("Unsupported backup schema")
        if (snapshot.profileDisplayName.length > 64 || snapshot.profileEmail.length > 254 ||
            snapshot.profileAvatarPath.length > MAX_PATH_LENGTH || snapshot.jamDisplayName.length > 48 ||
            snapshot.jamServerUrl.length > 2_048
        ) throw IOException("Backup contains an invalid profile or service setting")
        if (snapshot.jamServerUrl.isNotBlank() &&
            !(snapshot.jamServerUrl.startsWith("wss://") || snapshot.jamServerUrl.startsWith("ws://"))
        ) throw IOException("Backup contains an invalid Jam server URL")
        if (snapshot.jamRoomMode !in setOf("collaborative", "host_only")) throw IOException("Invalid Jam room mode")
        if (snapshot.theme !in setOf("dark", "light", "system")) throw IOException("Invalid appearance setting")
        if (snapshot.repeatMode !in setOf("off", "all", "one")) throw IOException("Invalid repeat mode")
        if (snapshot.flowArtworkStyle !in setOf("titanium", "crystal", "aurora", "obsidian", "prism", "none")) {
            throw IOException("Invalid Flow artwork style")
        }
        if (!snapshot.volume.isFinite() || snapshot.volume !in 0f..1f ||
            snapshot.crossfadeSeconds !in 0..12 || snapshot.totalPlays < 0 ||
            snapshot.equalizerGainsDb.size != 15 ||
            snapshot.equalizerGainsDb.any { !it.isFinite() || it !in -12f..12f }
        ) throw IOException("Backup contains invalid audio settings")
        if (snapshot.recentlyPlayed.size > 15) throw IOException("Backup contains too many recent tracks")
        if (snapshot.recentlyPlayed.any { it.id.length > MAX_PATH_LENGTH || it.title.length > 512 || it.artist.length > 512 }) {
            throw IOException("Backup contains invalid recent track metadata")
        }
        if (snapshot.libraryPaths.size > MAX_PATHS || snapshot.favoritePaths.size > MAX_PATHS) {
            throw IOException("Backup contains too many library entries")
        }
        if ((snapshot.libraryPaths + snapshot.favoritePaths).any { it.length > MAX_PATH_LENGTH || '\u0000' in it }) {
            throw IOException("Backup contains an invalid file path")
        }
        if (snapshot.lastPlayedPath?.let { it.length > MAX_PATH_LENGTH || '\u0000' in it } == true) {
            throw IOException("Backup contains an invalid last-played path")
        }
    }

    companion object {
        private const val BACKUP_ENTRY = "backup.json"
        private const val SUPPORTED_SCHEMA = 1
        private const val MAX_BACKUP_BYTES = 4 * 1024 * 1024
        private const val MAX_PATHS = 20_000
        private const val MAX_PATH_LENGTH = 4_096
    }
}
