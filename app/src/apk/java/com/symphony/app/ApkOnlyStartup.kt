package com.symphony.app

import android.app.Application
import android.content.Context
import androidx.annotation.Keep
import com.symphony.app.data.music.InnerTubeMusicApi
import com.symphony.app.data.music.InnerTubeXStreamExtractor
import com.symphony.app.data.music.ApkOnlyYouTubeStreamExtractor
import com.symphony.app.data.music.YouTubeStreamResolver
import com.symphony.app.data.music.potoken.BotGuardTokenGenerator
import com.symphony.app.data.ytmusic.YtMusicHistorySyncManager
import com.symphony.app.data.ytmusic.YtMusicSyncManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ApkOnlyRuntimeEntryPoint {
    fun youTubeStreamExtractor(): ApkOnlyYouTubeStreamExtractor
    fun innerTubeXStreamExtractor(): InnerTubeXStreamExtractor
    fun innerTubeMusicApi(): InnerTubeMusicApi
    fun ytMusicSyncManager(): YtMusicSyncManager
    fun ytMusicHistorySyncManager(): YtMusicHistorySyncManager
    fun applicationScope(): CoroutineScope
}

/** APK-only Hilt roots and startup hooks; not compiled in playStore. */
@Keep
object ApkOnlyStartup {
    private fun entryPoint(context: Context): ApkOnlyRuntimeEntryPoint =
        EntryPointAccessors.fromApplication(context, ApkOnlyRuntimeEntryPoint::class.java)

    @JvmStatic @Keep
    fun onApplicationCreate(application: Application, scope: CoroutineScope) {
        val entry = entryPoint(application)
        runCatching { BotGuardTokenGenerator.initialize(application) }
        scope.launch(Dispatchers.IO) {
            runCatching { entry.youTubeStreamExtractor().preWarm() }
            runCatching { entry.innerTubeMusicApi().preWarmPlayback() }
        }
        scope.launch {
            delay(2_500L)
            runCatching { entry.ytMusicSyncManager().start() }
        }
        scope.launch {
            delay(2_500L)
            runCatching { entry.ytMusicHistorySyncManager().start() }
        }
    }

    @JvmStatic @Keep
    fun onTrimMemory(application: Application) {
        runCatching {
            entryPoint(application).applicationScope().launch(Dispatchers.IO) {
                runCatching { BotGuardTokenGenerator.releaseForMemoryPressure() }
            }
        }
    }

    @JvmStatic @Keep
    internal fun youTubeStreamExtractor(context: Context): YouTubeStreamResolver =
        entryPoint(context).youTubeStreamExtractor()

    @JvmStatic @Keep
    fun innerTubeXStreamExtractor(context: Context): InnerTubeXStreamExtractor =
        entryPoint(context).innerTubeXStreamExtractor()
}
