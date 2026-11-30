plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    // Java Sound MP3 decoder SPI; WAV and AIFF are supported by the JDK.
    implementation("com.googlecode.soundlibs:mp3spi:1.9.5.4")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.26.5")
    // Embedded tag and cover-art reader used by the Windows Flow/library views.
    implementation("net.jthink:jaudiotagger:3.0.1")
}

compose.desktop {
    application {
        mainClass = "com.symphony.desktop.MainKt"
        nativeDistributions {
            packageName = "SYMPHONY"
            packageVersion = "0.1.0"
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
            )
        }
    }
}
