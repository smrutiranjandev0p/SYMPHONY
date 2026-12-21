package com.symphony.app.playback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FfmpegCompatTest {
    @Test
    fun supportsCommonFourAndSixteenKbAndroidPageSizes() {
        assertThat(FfmpegCompat.isPageSizeSupported(4_096L)).isTrue()
        assertThat(FfmpegCompat.isPageSizeSupported(8_192L)).isTrue()
        assertThat(FfmpegCompat.isPageSizeSupported(16_384L)).isTrue()
    }

    @Test
    fun rejectsUnknownOrUnsupportedPageSizes() {
        assertThat(FfmpegCompat.isPageSizeSupported(0L)).isFalse()
        assertThat(FfmpegCompat.isPageSizeSupported(2_048L)).isFalse()
        assertThat(FfmpegCompat.isPageSizeSupported(32_768L)).isFalse()
    }
}
