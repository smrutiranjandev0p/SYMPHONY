plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(libs.compose.desktop.jvm)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    // Java Sound MP3 decoder SPI; WAV and AIFF are supported by the JDK.
    implementation(libs.mp3spi)
    implementation(libs.okhttp.core)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.newpipe.extractor)
    // Embedded tag and cover-art reader used by the Windows Flow/library views.
    implementation(libs.jaudiotagger)
    implementation(libs.json)
    implementation(libs.jsoup)

    // InnerTubeX has a Kotlin Multiplatform JVM target. Runtime-only keeps the
    // reflective adapter compatible with the Android compiler metadata boundary.
    runtimeOnly(libs.innertubex)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)

    // FFmpeg-backed Windows decoding for Opus/WebM/AAC and streamed HTTPS sources.
    implementation(libs.javacv)
    implementation(libs.ffmpeg)
    runtimeOnly("org.bytedeco:javacpp:1.5.14:windows-x86_64")
    runtimeOnly("org.bytedeco:ffmpeg:8.1.2-1.5.14:windows-x86_64")

    // Global Windows media-key handling (Play/Pause, Next, Previous).
    implementation(libs.jnativehook)
    // Windows DPAPI for per-user encrypted Firebase refresh-token storage.
    implementation(libs.jna.platform)
}

compose.desktop {
    application {
        mainClass = "com.symphony.desktop.MainKt"
        nativeDistributions {
            packageName = "SYMPHONY"
            packageVersion = providers.gradleProperty("desktopVersion").orElse("0.1.0").get()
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
