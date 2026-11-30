package com.symphony.desktop

import com.symphony.desktop.playback.DesktopAudioSourcePipeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Downloads a currently resolved stream to a user-selected file. It never
 * publishes signed media URLs to logs or preferences.
 */
class DesktopDownloadManager(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build(),
) {
    suspend fun download(track: DesktopTrack, pipeline: DesktopAudioSourcePipeline, destination: File): File =
        withContext(Dispatchers.IO) {
            val source = pipeline.resolve(track)
            val builder = Request.Builder().url(source.streamUrl).get()
            source.headers.forEach { (name, value) -> builder.header(name, value) }
            http.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Download failed with HTTP ${response.code}")
                val body = response.body ?: throw IOException("Download response was empty")
                destination.parentFile?.mkdirs()
                val temporary = File(destination.parentFile ?: File("."), destination.name + ".part")
                try {
                    temporary.outputStream().use { output -> body.byteStream().use { input -> input.copyTo(output) } }
                    if (destination.exists() && !destination.delete()) throw IOException("Unable to replace existing download")
                    if (!temporary.renameTo(destination)) throw IOException("Unable to finalize downloaded file")
                } catch (error: Exception) {
                    temporary.delete()
                    throw error
                }
            }
            destination
        }
}
