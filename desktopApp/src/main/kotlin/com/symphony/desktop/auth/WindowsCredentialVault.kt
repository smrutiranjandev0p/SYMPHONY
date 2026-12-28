package com.symphony.desktop.auth

import com.sun.jna.platform.win32.Crypt32Util
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

/**
 * Per-Windows-user DPAPI vault. Data is encrypted by Windows and bound to the
 * current user profile. It deliberately refuses to fall back to plaintext.
 */
class WindowsCredentialVault(
    private val file: File = defaultFile(),
) {
    fun save(plaintext: ByteArray) {
        require(isWindows()) { "Secure account storage is available on Windows only." }
        require(plaintext.isNotEmpty() && plaintext.size <= MAX_SECRET_BYTES) {
            "Credential payload is empty or too large."
        }
        val protected = Crypt32Util.cryptProtectData(plaintext)
        val parent = file.absoluteFile.parentFile ?: File(".").absoluteFile
        if (!parent.exists() && !parent.mkdirs()) error("Unable to create the SYMPHONY secure-storage folder.")
        val temporary = File(parent, file.name + ".tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(protected)
                output.fd.sync()
            }
            try {
                Files.move(
                    temporary.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (failure: Exception) {
            temporary.delete()
            throw failure
        } finally {
            protected.fill(0)
        }
    }

    fun load(): ByteArray? {
        require(isWindows()) { "Secure account storage is available on Windows only." }
        if (!file.isFile) return null
        if (file.length() !in 1..MAX_SECRET_BYTES.toLong() * 2L) {
            error("Stored credential data has an invalid size.")
        }
        val ciphertext = file.readBytes()
        return try {
            Crypt32Util.cryptUnprotectData(ciphertext).also {
                if (it.size > MAX_SECRET_BYTES) {
                    it.fill(0)
                    error("Decrypted credential data exceeds the supported size.")
                }
            }
        } finally {
            ciphertext.fill(0)
        }
    }

    fun clear() {
        if (file.exists() && !file.delete()) error("Unable to remove the saved Windows credential.")
    }

    companion object {
        private const val MAX_SECRET_BYTES = 64 * 1024

        fun isWindows(): Boolean =
            System.getProperty("os.name").lowercase(Locale.ROOT).startsWith("windows")

        private fun defaultFile(): File {
            val root = System.getenv("APPDATA")
                ?.takeIf(String::isNotBlank)
                ?.let(::File)
                ?: File(System.getProperty("user.home"), "AppData/Roaming")
            return File(root, "SYMPHONY/auth/session.dpapi")
        }
    }
}
