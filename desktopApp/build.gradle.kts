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
    implementation("org.json:json:20250517")
    implementation("org.jsoup:jsoup:1.18.3")

    // InnerTubeX has a Kotlin Multiplatform JVM target. Runtime-only keeps the
    // reflective adapter compatible with the Android compiler metadata boundary.
    runtimeOnly("com.github.MetrolistGroup.innertubex:innertubex:v0.13.2")
    implementation("io.ktor:ktor-client-core:3.6.0")
    implementation("io.ktor:ktor-client-cio:3.6.0")

    // FFmpeg-backed Windows decoding for Opus/WebM/AAC and streamed HTTPS sources.
    implementation("org.bytedeco:javacv:1.5.14")
    implementation("org.bytedeco:ffmpeg:8.1.2-1.5.14")
    runtimeOnly("org.bytedeco:javacpp:1.5.14:windows-x86_64")
    runtimeOnly("org.bytedeco:ffmpeg:8.1.2-1.5.14:windows-x86_64")

    // Global Windows media-key handling (Play/Pause, Next, Previous).
    implementation("com.github.kwhat:jnativehook:2.2.2")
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

 
// Runs offline integration checks against the packaged JVM runtime classpath.
tasks.register<JavaExec>("verifyDesktopRuntime") {
    group = "verification"
    description = "Verifies InnerTubeX/NewPipe runtime wiring, resolver fallback, and desktop DSP."
    dependsOn(tasks.named("classes"))
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.symphony.desktop.playback.DesktopRuntimeVerificationKt")
}
