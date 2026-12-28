package com.symphony.desktop

import java.util.prefs.Preferences

/**
 * Small, per-user Windows/JVM preference store. No account or cloud service is
 * required; settings remain local to this Windows user profile.
 */
class DesktopSettingsStore(
    private val prefs: Preferences = Preferences.userRoot().node("com/symphony/desktop"),
)

    var profileDisplayName: String
        get() = prefs.get("profileDisplayName", "")
        set(value) = prefs.put("profileDisplayName", value.trim().take(64))

    var profileEmail: String
        get() = prefs.get("profileEmail", "")
        set(value) = prefs.put("profileEmail", value.trim().take(254))

    var profileAvatarPath: String
        get() = prefs.get("profileAvatarPath", "")
        set(value) = prefs.put("profileAvatarPath", value.trim())

    var jamDisplayName: String
        get() = prefs.get("jamDisplayName", "")
        set(value) = prefs.put("jamDisplayName", value.trim().take(48))

    var jamServerUrl: String
        get() = prefs.get("jamServerUrl", "wss://symphony-jam-pyqf.onrender.com/ws")
        set(value) = prefs.put("jamServerUrl", value.trim())

    var jamRoomMode: String
        get() = prefs.get("jamRoomMode", "collaborative")
        set(value) = prefs.put("jamRoomMode", value)

    var theme: String
        get() = prefs.get("theme", "dark")
        set(value) = prefs.put("theme", value)

    var flowArtworkStyle: String
        get() = prefs.get("flowArtworkStyle", "titanium")
        set(value) = prefs.put("flowArtworkStyle", value)

    var flowHeartfallEnabled: Boolean
        get() = prefs.getBoolean("flowHeartfallEnabled", true)
        set(value) = prefs.putBoolean("flowHeartfallEnabled", value)

    var flowAuraEnabled: Boolean
        get() = prefs.getBoolean("flowAuraEnabled", true)
        set(value) = prefs.putBoolean("flowAuraEnabled", value)

    var volume: Float
        get() = prefs.getFloat("volume", 0.85f).coerceIn(0f, 1f)
        set(value) = prefs.putFloat("volume", value.coerceIn(0f, 1f))

    var shuffle: Boolean
        get() = prefs.getBoolean("shuffle", false)
        set(value) = prefs.putBoolean("shuffle", value)

    var repeatMode: String
        get() = prefs.get("repeatMode", "off")
        set(value) = prefs.put("repeatMode", value)

    var equalizerEnabled: Boolean
        get() = prefs.getBoolean("equalizerEnabled", false)
        set(value) = prefs.putBoolean("equalizerEnabled", value)

    var equalizerGainsDb: FloatArray
        get() = prefs.get("equalizerGainsDb", "").split(',').mapNotNull(String::toFloatOrNull)
            .let { values -> FloatArray(15) { values.getOrElse(it) { 0f }.coerceIn(-12f, 12f) } }
        set(value) = prefs.put("equalizerGainsDb", FloatArray(15) { value.getOrElse(it) { 0f } }.joinToString(","))

    var bassEnhancementEnabled: Boolean
        get() = prefs.getBoolean("bassEnhancementEnabled", false)
        set(value) = prefs.putBoolean("bassEnhancementEnabled", value)

    var normalizationEnabled: Boolean
        get() = prefs.getBoolean("normalizationEnabled", false)
        set(value) = prefs.putBoolean("normalizationEnabled", value)

    var peakProtectionEnabled: Boolean
        get() = prefs.getBoolean("peakProtectionEnabled", true)
        set(value) = prefs.putBoolean("peakProtectionEnabled", value)

    var studioClarityEnabled: Boolean
        get() = prefs.getBoolean("studioClarityEnabled", false)
        set(value) = prefs.putBoolean("studioClarityEnabled", value)

    var crossfadeSeconds: Int
        get() = prefs.getInt("crossfadeSeconds", 5).coerceIn(0, 12)
        set(value) = prefs.putInt("crossfadeSeconds", value.coerceIn(0, 12))

    var autoMixEnabled: Boolean
        get() = prefs.getBoolean("autoMixEnabled", false)
        set(value) = prefs.putBoolean("autoMixEnabled", value)

    var libraryPaths: List<String>
        get() = prefs.get("libraryPaths", "").split('\n').filter(String::isNotBlank)
        set(value) = prefs.put("libraryPaths", value.distinct().joinToString("\n"))

    var favoritePaths: Set<String>
        get() = prefs.get("favoritePaths", "").split('\n').filter(String::isNotBlank).toSet()
        set(value) = prefs.put("favoritePaths", value.joinToString("\n"))

    fun exportBackupSnapshot(): DesktopBackupSnapshot = DesktopBackupSnapshot(
        createdAtEpochMs = System.currentTimeMillis(),
        profileDisplayName = profileDisplayName,
        profileEmail = profileEmail,
        profileAvatarPath = profileAvatarPath,
        jamDisplayName = jamDisplayName,
        jamServerUrl = jamServerUrl,
        jamRoomMode = jamRoomMode,
        theme = theme,
        flowArtworkStyle = flowArtworkStyle,
        flowHeartfallEnabled = flowHeartfallEnabled,
        flowAuraEnabled = flowAuraEnabled,
        volume = volume,
        shuffle = shuffle,
        repeatMode = repeatMode,
        equalizerEnabled = equalizerEnabled,
        equalizerGainsDb = equalizerGainsDb.toList(),
        bassEnhancementEnabled = bassEnhancementEnabled,
        normalizationEnabled = normalizationEnabled,
        peakProtectionEnabled = peakProtectionEnabled,
        studioClarityEnabled = studioClarityEnabled,
        crossfadeSeconds = crossfadeSeconds,
        autoMixEnabled = autoMixEnabled,
        libraryPaths = libraryPaths,
        favoritePaths = favoritePaths.toList(),
        totalPlays = totalPlays,
        lastPlayedPath = lastPlayedPath,
        lastPlayedAt = lastPlayedAt,
    )

    fun restoreBackupSnapshot(snapshot: DesktopBackupSnapshot) {
        profileDisplayName = snapshot.profileDisplayName
        profileEmail = snapshot.profileEmail
        profileAvatarPath = snapshot.profileAvatarPath
        jamDisplayName = snapshot.jamDisplayName
        jamServerUrl = snapshot.jamServerUrl
        jamRoomMode = snapshot.jamRoomMode
        theme = snapshot.theme
        flowArtworkStyle = snapshot.flowArtworkStyle
        flowHeartfallEnabled = snapshot.flowHeartfallEnabled
        flowAuraEnabled = snapshot.flowAuraEnabled
        volume = snapshot.volume
        shuffle = snapshot.shuffle
        repeatMode = snapshot.repeatMode
        equalizerEnabled = snapshot.equalizerEnabled
        equalizerGainsDb = snapshot.equalizerGainsDb.toFloatArray()
        bassEnhancementEnabled = snapshot.bassEnhancementEnabled
        normalizationEnabled = snapshot.normalizationEnabled
        peakProtectionEnabled = snapshot.peakProtectionEnabled
        studioClarityEnabled = snapshot.studioClarityEnabled
        crossfadeSeconds = snapshot.crossfadeSeconds
        autoMixEnabled = snapshot.autoMixEnabled
        libraryPaths = snapshot.libraryPaths
        favoritePaths = snapshot.favoritePaths.toSet()
        prefs.putInt("totalPlays", snapshot.totalPlays.coerceAtLeast(0))
        snapshot.lastPlayedPath?.let { prefs.put("lastPlayed", it) } ?: prefs.remove("lastPlayed")
        prefs.putLong("lastPlayedAt", snapshot.lastPlayedAt.coerceAtLeast(0L))
        prefs.flush()
    }

    fun incrementPlayCount(path: String) {
        val key = "plays." + path.hashCode().toUInt().toString(16)
        prefs.putInt(key, prefs.getInt(key, 0) + 1)
        prefs.put("lastPlayed", path)
        prefs.putLong("lastPlayedAt", System.currentTimeMillis())
        prefs.putInt("totalPlays", prefs.getInt("totalPlays", 0) + 1)
    }

    val totalPlays: Int get() = prefs.getInt("totalPlays", 0)
    val lastPlayedPath: String? get() = prefs.get("lastPlayed", null)
    val lastPlayedAt: Long get() = prefs.getLong("lastPlayedAt", 0L)

    fun playCount(path: String): Int {
        val key = "plays." + path.hashCode().toUInt().toString(16)
        return prefs.getInt(key, 0)
    }
}
