plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.compose.compiler)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.10.3")
    implementation("org.jetbrains.compose.material:material-icons-extended:1.10.3")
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
