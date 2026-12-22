package com.symphony.app.playback

import android.system.Os
import android.system.OsConstants
import com.symphony.app.BuildConfig

/**
 * Whether the bundled FFmpeg decoder may be loaded on this device.
 *
 * The io.put Media3 1.11.1+2 decoder is built with 16 KB ELF alignment, so it
 * supports both common 4 KB devices and Android devices using 16 KB memory pages.
 * Unknown or out-of-range page sizes fail closed and use the platform decoder.
 */
object FfmpegCompat {
    private const val MIN_SUPPORTED_PAGE_SIZE = 4_096L
    private const val MAX_SUPPORTED_PAGE_SIZE = 16_384L

    internal fun isPageSizeSupported(pageSize: Long): Boolean =
        pageSize in MIN_SUPPORTED_PAGE_SIZE..MAX_SUPPORTED_PAGE_SIZE

    /**
     * Check whether the optional FFmpeg decoder supports a MIME type without
     * introducing a hard class reference into the API 24/25 legacy APK.
     */
    internal fun supportsFormat(mimeType: String): Boolean {
        if (!isUsable) return false
        return runCatching {
            val library = Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary")
            val available = library.getMethod("isAvailable").invoke(null) as? Boolean ?: false
            available && (library.getMethod("supportsFormat", String::class.java)
                .invoke(null, mimeType) as? Boolean == true)
        }.getOrDefault(false)
    }

    val isUsable: Boolean by lazy {
        // Legacy API 24/25 builds exclude the FFmpeg AAR entirely because it
        // requires API 26. On those builds, use the platform MediaCodec path.
        if (!BuildConfig.FFMPEG_DECODER_AVAILABLE) {
            false
        } else {
            val pageSize = runCatching { Os.sysconf(OsConstants._SC_PAGESIZE) }.getOrDefault(0L)
            isPageSizeSupported(pageSize)
        }
    }
}
