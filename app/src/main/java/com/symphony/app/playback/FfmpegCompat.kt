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
