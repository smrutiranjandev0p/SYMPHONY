# Retrofit/OkHttp ship their own consumer rules; these silence R8 warnings
# on optional dependencies they reference reflectively but this app doesn't use.
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Media3 FFmpeg is an optional runtime dependency, loaded by class name from
# MusicPlayer. Preserve its class names and constructor when present in API 26+ builds.
-keep class androidx.media3.decoder.ffmpeg.** { *; }

# JNI exports use the Kotlin class and method names verbatim.
-keep class com.symphony.app.playback.NativeAudioEngine { *; }
-keep class com.symphony.app.data.lossless.NativeSecrets { *; }

# kotlinx.serialization: keep generated serializers and Serializable models
-keepclassmembers class com.symphony.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.symphony.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.symphony.app.**$$serializer { *; }
-keepclassmembers @kotlinx.serialization.Serializable class * {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses @kotlinx.serialization.Serializable class * { *; }
-keep,includedescriptorclasses class * implements kotlinx.serialization.KSerializer { *; }

# Room: entities/DAOs are referenced by generated code via reflection-free
# codegen already, but keep annotations so schema export keeps working.
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class *

# Hilt/Dagger generated components
-keep class dagger.hilt.internal.aggregatedroot.codegen.** { *; }
-keep class hilt_aggregated_deps.** { *; }

# Glance app widgets and action callbacks
-keep class * implements androidx.glance.appwidget.action.ActionCallback { *; }
-keep class * extends androidx.glance.appwidget.action.ActionCallback { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class com.symphony.app.widget.** { *; }

# NewPipe's YouTube extractor loads service implementations and its
# JavaScript deobfuscation engine dynamically.
-keep class org.schabi.newpipe.extractor.** { *; }
-dontwarn org.schabi.newpipe.extractor.**
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**
-dontwarn java.beans.**
# NewPipe's JS engine (Rhino) resolves classes by name at runtime
# (Context.getRegExpProxy() → org.mozilla.javascript.regexp.RegExpImpl,
#  Context.createInterpreter, script compilation) and the jar bundles no
# consumer R8 rules. Under shrinking the release path silently loses the
# player-JS deobfuscation (the unminified rawRelease hides this). Keep the
# whole engine plus ClassFileWriter, which is instantiated reflectively for
# compiled scripts.
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**
-dontwarn javax.script.**

# InnerTubeX is reached through the Kotlin-compatibility reflection boundary;
# retain its public constructors/models and the selected Ktor engine in release
# variants so extraction cannot be removed as unreachable code.
-keep class com.metrolist.innertubex.** { *; }
-keep class io.ktor.client.HttpClientJvmKt { *; }
-keep class io.ktor.client.HttpClientKt { *; }
-keep class io.ktor.client.engine.cio.** { *; }

# Kyant Backdrop (AndroidLiquidGlass): AGSL RuntimeShader strings and
# RenderEffect bridges are reached via Compose runtime — keep in release builds.
-keep class com.kyant.backdrop.** { *; }
-keep class com.kyant.shapes.** { *; }

# Silence R8 missing-class warnings for Kotlin 2.x standard library and IO additions
# referenced by the InnerTubeX runtime jar.
-dontwarn kotlin.**
-dontwarn kotlinx.io.**
-dontwarn kotlinx.coroutines.**
-dontwarn kotlinx.serialization.**
-dontwarn com.metrolist.innertubex.**
-dontwarn io.ktor.**

# Keep all InnerTube Search, Browse, and Music JSON data models
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers @androidx.annotation.Keep class * { *; }
-keep class com.symphony.app.data.music.** { *; }
-keepclassmembers class com.symphony.app.data.music.** { *; }
-keep class com.symphony.app.data.podcast.** { *; }
-keepclassmembers class com.symphony.app.data.podcast.** { *; }


# Play Store release optimization policy:
# - Keep application package namespaces stable to avoid repackaging into short a.b.c namespaces.
# - Allow R8 to obfuscate eligible class/member names so Play's DEX obfuscation metric is non-zero.
# - Preserve JNI entry points; the optimized Android default rules also protect native methods.
-keeppackagenames com.symphony.app.**
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Loaded reflectively by the Play Store variant; the standard APK does not include this class.
-keep class com.symphony.app.ui.profile.PlayStoreMembershipUiProvider { public <init>(); *; }
