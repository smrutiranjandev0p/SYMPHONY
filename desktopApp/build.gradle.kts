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
