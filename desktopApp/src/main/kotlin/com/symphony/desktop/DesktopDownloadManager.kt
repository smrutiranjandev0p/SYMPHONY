package com.symphony.desktop

import com.symphony.desktop.playback.DesktopAudioSourcePipeline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import kotlin.math.max

@Serializable
data class DesktopDownloadRecord(
    val id: String,
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long? = null,
    val destinationPath: String,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long? = null,
    val status: String = STATUS_QUEUED,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val errorMessage: String? = null,
) {
    val progress: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { (bytesDownloaded.toFloat() / it).coerceIn(0f, 1f) }

    companion object {
        const val STATUS_QUEUED = "queued"
        const val STATUS_DOWNLOADING = "downloading"
        const val STATUS_PAUSED = "paused"
        const val STATUS_FAILED = "failed"
        const val STATUS_COMPLETED = "completed"
    }
}

/**
 * Persistent, resumable Windows download queue.
 *
 * The queue stores track metadata and destination paths only. Stream URLs,
 * cookies and request headers are intentionally re-resolved on each attempt,
 * because those values can be short-lived credentials.
 */
class DesktopDownloadManager(
    private val queueFile: File = File(
        System.getProperty("user.home"),
        ".symphony/downloads.json",
    ),
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build(),
) {
    private val lock = Any()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Volatile
    private var queue: List<DesktopDownloadRecord> = loadQueue()

    fun records(): List<DesktopDownloadRecord> = synchronized(lock) { queue.toList() }

    fun record(id: String): DesktopDownloadRecord? =
        synchronized(lock) { queue.firstOrNull { it.id == id } }

    fun remove(id: String, deletePartial: Boolean = false) {
        val removed = synchronized(lock) {
            val value = queue.firstOrNull { it.id == id }
            queue = queue.filterNot { it.id == id }
            persistLocked()
            value
        }
        if (deletePartial && removed != null) {
            partialFile(File(removed.destinationPath)).delete()
        }
    }

    suspend fun resume(
        id: String,
        pipeline: DesktopAudioSourcePipeline,
        onProgress: (DesktopDownloadRecord) -> Unit = {},
    ): File {
        val record = record(id) ?: throw IOException("Download queue item no longer exists")
        if (record.status == DesktopDownloadRecord.STATUS_COMPLETED && File(record.destinationPath).isFile) {
            return File(record.destinationPath)
        }
        val track = DesktopTrack(
            file = null,
            title = record.title,
            artist = record.artist,
            album = record.album,
            artwork = null,
            videoId = record.videoId,
            durationMs = record.durationMs,
        )
        return download(track, pipeline, File(record.destinationPath), onProgress)
    }

    suspend fun download(
        track: DesktopTrack,
        pipeline: DesktopAudioSourcePipeline,
        destination: File,
        onProgress: (DesktopDownloadRecord) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        require(track.isOnline && !track.videoId.isNullOrBlank()) {
            "Only online tracks can be downloaded by this queue."
        }
        val target = destination.absoluteFile
        val part = partialFile(target)
        target.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs()) throw IOException("Unable to create the download folder")
        }
        val id = track.videoId!!
        val initial = updateRecord(
            id = id,
            track = track,
            destination = target,
            bytes = part.length(),
            total = null,
            status = DesktopDownloadRecord.STATUS_QUEUED,
            error = null,
        )
        onProgress(initial)

        try {
            // Re-resolve every time: a cached media URL may have expired since
            // the last attempt, while the partial byte range remains reusable.
            val source = pipeline.resolve(track)
            val offset = part.length()
            val request = Request.Builder().url(source.streamUrl).get().apply {
                source.headers.forEach { (name, value) -> header(name, value) }
                if (offset > 0L) header("Range", "bytes=$offset-")
            }.build()

            http.newCall(request).execute().use { response ->
                if (response.code == 416 && offset > 0L) {
                    val total = parseUnsatisfiedContentRange(response.header("Content-Range"))
                    if (total == offset) {
                        finalizeDownload(part, target)
                        val completed = updateRecord(id, track, target, total, total, DesktopDownloadRecord.STATUS_COMPLETED, null)
                        onProgress(completed)
                        return@withContext target
                    }
                }
                if (!response.isSuccessful) {
                    throw IOException("Download failed with HTTP \${response.code}; partial data was kept for retry.")
                }

                val append = offset > 0L && response.code == 206
                val responseStart = parseContentRangeStart(response.header("Content-Range"))
                if (append && responseStart != offset) {
                    throw IOException("The server returned an unexpected byte range; partial data was kept.")
                }
                // A server that ignores Range and responds 200 must restart
                // from byte zero, never append a full stream to an old partial.
                val startingBytes = if (append) offset else 0L
                val responseLength = response.body?.contentLength() ?: -1L
                val totalBytes = when {
                    append -> parseContentRangeTotal(response.header("Content-Range"))
                    responseLength >= 0L -> startingBytes + responseLength
                    else -> null
                }
                if (!append) part.delete()

                val downloading = updateRecord(
                    id, track, target, startingBytes, totalBytes,
                    DesktopDownloadRecord.STATUS_DOWNLOADING, null,
                )
                onProgress(downloading)

                val body = response.body ?: throw IOException("Download response was empty")
                var written = startingBytes
                var lastPublish = System.currentTimeMillis()
                BufferedInputStream(body.byteStream()).use { input ->
                    BufferedOutputStream(FileOutputStream(part, append)).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 4)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            written += count
                            val now = System.currentTimeMillis()
                            if (now - lastPublish >= PROGRESS_INTERVAL_MS) {
                                val updated = updateRecord(
                                    id, track, target, written, totalBytes,
                                    DesktopDownloadRecord.STATUS_DOWNLOADING, null,
                                )
                                onProgress(updated)
                                lastPublish = now
                            }
                        }
                    }
                }
                if (totalBytes != null && written != totalBytes) {
                    throw IOException("Download ended before all bytes arrived; partial data was kept for resume.")
                }
                finalizeDownload(part, target)
                val completed = updateRecord(
                    id, track, target, written, totalBytes ?: written,
                    DesktopDownloadRecord.STATUS_COMPLETED, null,
                )
                onProgress(completed)
            }
            target
        } catch (cancelled: CancellationException) {
            val paused = updateRecord(
                id, track, target, part.length(), currentTotal(id),
                DesktopDownloadRecord.STATUS_PAUSED, "Paused. Resume to continue from the last saved byte.",
            )
            onProgress(paused)
            throw cancelled
        } catch (failure: Exception) {
            val failed = updateRecord(
                id, track, target, part.length(), currentTotal(id),
                DesktopDownloadRecord.STATUS_FAILED,
                failure.message?.take(240) ?: "Download failed; partial data was preserved.",
            )
            onProgress(failed)
            throw failure
        }
        target
    }

    private fun updateRecord(
        id: String,
        track: DesktopTrack,
        destination: File,
        bytes: Long,
        total: Long?,
        status: String,
        error: String?,
    ): DesktopDownloadRecord = synchronized(lock) {
        val updated = DesktopDownloadRecord(
            id = id,
            videoId = id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs,
            destinationPath = destination.absolutePath,
            bytesDownloaded = max(0L, bytes),
            totalBytes = total?.takeIf { it >= 0L },
            status = status,
            updatedAtEpochMs = System.currentTimeMillis(),
            errorMessage = error,
        )
        queue = (queue.filterNot { it.id == id } + updated)
            .sortedByDescending { it.updatedAtEpochMs }
            .take(MAX_QUEUE_ITEMS)
        persistLocked()
        updated
    }

    private fun currentTotal(id: String): Long? = record(id)?.totalBytes

    private fun loadQueue(): List<DesktopDownloadRecord> = runCatching {
        if (!queueFile.isFile || queueFile.length() > MAX_QUEUE_BYTES) return@runCatching emptyList()
        json.decodeFromString<List<DesktopDownloadRecord>>(queueFile.readText())
            .filter { it.id.isNotBlank() && it.destinationPath.isNotBlank() }
            .take(MAX_QUEUE_ITEMS)
    }.getOrDefault(emptyList())

    private fun persistLocked() {
        runCatching {
            queueFile.parentFile?.mkdirs()
            val temporary = File(queueFile.parentFile ?: File("."), queueFile.name + ".tmp")
            temporary.writeText(json.encodeToString(queue))
            try {
                Files.move(
                    temporary.toPath(),
                    queueFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), queueFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }.onFailure {
            java.util.logging.Logger.getLogger("SYMPHONYDownloads")
                .warning("Could not persist download queue: \${it.message}")
        }
    }

    private fun finalizeDownload(part: File, target: File) {
        try {
            Files.move(
                part.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun partialFile(destination: File): File =
        File(destination.parentFile ?: File("."), destination.name + ".part")

    companion object {
        private const val PROGRESS_INTERVAL_MS = 300L
        private const val MAX_QUEUE_ITEMS = 500
        private const val MAX_QUEUE_BYTES = 2 * 1024 * 1024

        internal fun parseContentRangeStart(value: String?): Long? =
            value?.let { CONTENT_RANGE.find(it)?.groupValues?.get(1)?.toLongOrNull() }

        internal fun parseContentRangeTotal(value: String?): Long? =
            value?.let { CONTENT_RANGE.find(it)?.groupValues?.get(3)?.takeUnless { total -> total == "*" }?.toLongOrNull() }

        internal fun parseUnsatisfiedContentRange(value: String?): Long? =
            value?.let { UNSATISFIED_RANGE.find(it)?.groupValues?.get(1)?.toLongOrNull() }

        private val CONTENT_RANGE = Regex("""bytes\s+(\d+)-(\d+)/(\d+|\*)""", RegexOption.IGNORE_CASE)
        private val UNSATISFIED_RANGE = Regex("""bytes\s+\*/(\d+)""", RegexOption.IGNORE_CASE)
    }
}
