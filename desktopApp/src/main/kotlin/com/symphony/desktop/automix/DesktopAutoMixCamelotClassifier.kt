package com.symphony.desktop.automix

/** Pure JVM Camelot mapping reused by the Desktop AutoMix analyser. */
object DesktopAutoMixCamelotClassifier {
    private val major = mapOf(
        11 to "1B", 6 to "2B", 1 to "3B", 8 to "4B", 3 to "5B", 10 to "6B",
        5 to "7B", 0 to "8B", 7 to "9B", 2 to "10B", 9 to "11B", 4 to "12B",
    )
    private val minor = mapOf(
        8 to "1A", 3 to "2A", 10 to "3A", 5 to "4A", 0 to "5A", 7 to "6A",
        2 to "7A", 9 to "8A", 4 to "9A", 11 to "10A", 6 to "11A", 1 to "12A",
    )
    fun camelotFor(pitchClass: Int, isMinor: Boolean): String? = (if (isMinor) minor else major)[pitchClass]
}
