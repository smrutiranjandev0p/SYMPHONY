# Minimal Play-only rules; APK extractor retention rules are not inherited.
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
# The LGPL Media3 FFmpeg renderer is loaded reflectively; keep it in the minified AAB.
-keep class androidx.media3.decoder.ffmpeg.** { *; }

-keep class com.symphony.app.playback.NativeAudioEngine { *; }
-keep class com.symphony.app.data.lossless.NativeSecrets { *; }

-keepclassmembers class com.symphony.app.** { *** Companion; }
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

-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class *
-keep class dagger.hilt.internal.aggregatedroot.codegen.** { *; }
-keep class hilt_aggregated_deps.** { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { *; }
-keep class * extends androidx.glance.appwidget.action.ActionCallback { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class com.symphony.app.widget.** { *; }
-keep class com.kyant.backdrop.** { *; }
-keep class com.kyant.shapes.** { *; }

-dontwarn org.schabi.newpipe.extractor.**
-dontwarn org.mozilla.javascript.**
-dontwarn com.metrolist.innertubex.**
-dontwarn io.ktor.**
-dontwarn kotlin.**
-dontwarn kotlinx.io.**
-dontwarn kotlinx.coroutines.**
-dontwarn kotlinx.serialization.**
-dontwarn java.beans.**
-dontwarn javax.script.**

-checkdiscard class org.schabi.newpipe.extractor.**
-checkdiscard class com.metrolist.innertubex.**
-checkdiscard class org.mozilla.javascript.**
-checkdiscard class com.symphony.app.data.music.ApkOnlyYouTubeStreamExtractor
-checkdiscard class com.symphony.app.data.music.InnerTubeXStreamExtractor
-dontobfuscate
