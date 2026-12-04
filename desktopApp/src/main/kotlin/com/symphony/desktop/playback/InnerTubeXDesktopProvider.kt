package com.symphony.desktop.playback

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.util.UUID
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Real JVM InnerTubeX adapter. InnerTubeX is loaded reflectively because its
 * release metadata can be newer than the app compiler; extraction itself is
 * the published InnerTubeX JVM implementation (not a local endpoint stub).
 *
 * This Windows host requests direct audio only. SABR/HLS stay disabled until
 * the Windows transport implements their segmented protocols.
 */
class InnerTubeXDesktopProvider : AudioSourceProvider, AutoCloseable {
    override val id: String = "innertubex"

    private val http = HttpClient(CIO)
    private val logger: Any
    private val innerTube: Any
    private val extractor: Any

    init {
        val loggerType = load("com.metrolist.innertubex.InnerTubeLogger")
        logger = Proxy.newProxyInstance(loggerType.classLoader, arrayOf(loggerType)) { _, _, _ -> null }

        val repoType = load("com.metrolist.innertubex.cipher.PlayerConfigRepository")
        val repoCompanion = repoType.getField("Companion").get(null)
        val repository = repoCompanion.javaClass.methods
            .first { it.name == "disabled" && it.parameterCount == 0 }
            .invoke(repoCompanion)

        val remoteType = load("com.metrolist.innertubex.cipher.RemotePlayerConfigStore")
        val remote = remoteType.constructors.firstOrNull {
            it.parameterCount == 3 &&
                it.parameterTypes[0].isInstance(http) &&
                it.parameterTypes[1].isInstance(repository) &&
                it.parameterTypes[2].isInstance(logger)
        }?.newInstance(http, repository, logger)
            ?: error("InnerTubeX RemotePlayerConfigStore constructor not found")

        val tubeType = load("com.metrolist.innertubex.InnerTube")
        val tubeConstructor = tubeType.constructors.firstOrNull {
            it.parameterCount == 5 &&
                it.parameterTypes[0].isInstance(http) &&
                it.parameterTypes.last().name == "kotlin.jvm.internal.DefaultConstructorMarker"
        } ?: error("InnerTubeX InnerTube JVM constructor not found")
        innerTube = tubeConstructor.newInstance(http, null, logger, 2, null)

        val cipherType = load("com.metrolist.innertubex.cipher.YouTubeCipherService")
        val cipher = cipherType.constructors.firstOrNull {
            it.parameterCount == 3 &&
                it.parameterTypes[0].isInstance(http) &&
                it.parameterTypes[1].isInstance(remote) &&
                it.parameterTypes[2].isInstance(logger)
        }?.newInstance(http, remote, logger)
            ?: error("InnerTubeX YouTubeCipherService constructor not found")

        val parserType = load("com.metrolist.innertubex.extraction.YtConfigParserImpl")
        val parser = parserType.constructors.firstOrNull {
            it.parameterCount == 5 &&
                it.parameterTypes[0].isInstance(http) &&
                it.parameterTypes[1].isInstance(innerTube) &&
                it.parameterTypes[2].isInstance(remote) &&
                it.parameterTypes[3].isInstance(logger) &&
                it.parameterTypes[4].isInstance(cipher)
        }?.newInstance(http, innerTube, remote, logger, cipher)
            ?: error("InnerTubeX YtConfigParserImpl constructor not found")

        val extractorType = load("com.metrolist.innertubex.extraction.InnerTubeExtractor")
        // Mirror Android's constructWithDefaults boundary: the public
        // constructor keeps the first three required arguments and defaults
        // fallback strategy, health monitor and logger via mask 120.
        val extractorConstructor = extractorType.declaredConstructors.firstOrNull { candidate ->
            candidate.parameterCount >= 5 &&
                candidate.parameterTypes[candidate.parameterCount - 2] == Int::class.javaPrimitiveType &&
                candidate.parameterTypes.last().name == "kotlin.jvm.internal.DefaultConstructorMarker" &&
                candidate.parameterTypes[0].isInstance(parser) &&
                candidate.parameterTypes[1].isInstance(cipher) &&
                candidate.parameterTypes[2].isInstance(innerTube)
        } ?: error("InnerTubeX InnerTubeExtractor JVM constructor not found")
        extractorConstructor.isAccessible = true
        val extractorArgs = arrayOfNulls<Any?>(extractorConstructor.parameterCount)
        extractorArgs[0] = parser
        extractorArgs[1] = cipher
        extractorArgs[2] = innerTube
        extractorArgs[extractorConstructor.parameterCount - 2] = 120
        extractor = extractorConstructor.newInstance(*extractorArgs)
    }

    override suspend fun resolve(track: SourceTrack): ResolvedAudioSource? {
        val videoId = track.id.takeIf { VIDEO_ID.matches(it) }
            ?: extractVideoId(track.sourceUrl ?: track.id)
            ?: return null
        return try {
            val hintsType = load("com.metrolist.innertubex.extraction.ContentHints")
            val hints = hintsType.getDeclaredConstructor().newInstance()
            val constrainedHints = hintsType.methods.first {
                it.name == "withStreamCapabilities" && it.parameterCount == 4
            }.invoke(hints, false, false, true, false)

            val qualityType = load("com.metrolist.innertubex.extraction.AudioQuality")
            val quality = qualityType.enumConstants.firstOrNull { (it as Enum<*>).name == "HIGH" }
                ?: qualityType.enumConstants.first { (it as Enum<*>).name == "AUTO" }

            val method = extractor.javaClass.methods.first {
                it.name == "extract" &&
                    it.parameterCount == 6 &&
                    it.parameterTypes.last().name == "kotlin.coroutines.Continuation"
            }
            val result = invokeSuspend(
                extractor,
                method,
                arrayOf(videoId, constrainedHints, emptySet<String>(), quality, UUID.randomUUID().toString().replace("-", "").take(16)),
            ) ?: return null

            val resolvedId = stringProperty(result, "videoId") ?: return null
            val url = stringProperty(result, "audioUrl") ?: return null
            if (resolvedId != videoId || !url.startsWith("https://")) return null
            val rawHeaders = property(result, "headers") as? Map<*, *> ?: emptyMap<Any?, Any?>()
            val headers = rawHeaders.entries.mapNotNull { entry ->
                val name = entry.key as? String
                val value = entry.value as? String
                if (name.isNullOrBlank() || value.isNullOrBlank()) null else name to value
            }.toMap()
            val metadata = property(result, "mediaMetadata")
            val seconds = metadata?.let { numberProperty(it, "durationSeconds") }
            val expires = url.substringAfter("expire=", "").substringBefore('&').toLongOrNull()?.times(1_000L)

            ResolvedAudioSource(
                trackId = track.id,
                title = metadata?.let { stringProperty(it, "title") } ?: track.title,
                streamUrl = url,
                mimeType = stringProperty(result, "mimeType"),
                bitrateBps = numberProperty(result, "bitrate")?.toInt(),
                durationMs = seconds?.times(1_000L) ?: track.durationMs,
                headers = headers,
                expiresAtEpochMs = expires,
                provider = id,
                loudnessDb = decimalProperty(result, "loudnessDb"),
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            val cause = (error as? InvocationTargetException)?.targetException ?: error
            throw SourceResolutionException("InnerTubeX could not resolve this track (${cause.javaClass.simpleName})", cause)
        }
    }

    private suspend fun invokeSuspend(receiver: Any, method: java.lang.reflect.Method, args: Array<Any?>): Any? =
        suspendCancellableCoroutine { continuation ->
            val callback = object : Continuation<Any?> {
                override val context: CoroutineContext = continuation.context
                override fun resumeWith(result: Result<Any?>) {
                    result.fold(
                        onSuccess = { value -> if (continuation.isActive) continuation.resume(value) },
                        onFailure = { failure -> if (continuation.isActive) continuation.resumeWithException(failure) },
                    )
                }
            }
            try {
                val response = method.invoke(receiver, *(args + callback))
                if (response !== COROUTINE_SUSPENDED && continuation.isActive) continuation.resume(response)
            } catch (error: InvocationTargetException) {
                if (continuation.isActive) continuation.resumeWithException(error.targetException)
            } catch (error: Exception) {
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }

    private fun stringProperty(receiver: Any, name: String): String? = property(receiver, name) as? String

    private fun numberProperty(receiver: Any, name: String): Long? =
        (property(receiver, name) as? Number)?.toLong()

    private fun decimalProperty(receiver: Any, name: String): Double? =
        (property(receiver, name) as? Number)?.toDouble()

    private fun property(receiver: Any, name: String): Any? {
        val suffix = name.replaceFirstChar { it.uppercase() }
        val getter = receiver.javaClass.methods.firstOrNull {
            it.parameterCount == 0 && (it.name == "get$suffix" || it.name == "is$suffix")
        } ?: return null
        return runCatching { getter.invoke(receiver) }.getOrNull()
    }

    private fun extractVideoId(value: String): String? {
        val uri = runCatching { java.net.URI(value) }.getOrNull() ?: return value.takeIf { VIDEO_ID.matches(it) }
        val id = when {
            uri.host?.contains("youtu.be", true) == true -> uri.path.trim('/')
            uri.rawQuery != null -> uri.rawQuery.split('&').firstOrNull { it.startsWith("v=") }?.substringAfter('=')
            else -> null
        }
        return id?.takeIf { VIDEO_ID.matches(it) }
    }

    private fun load(name: String): Class<*> = Class.forName(name)

    override fun close() {
        runCatching { innerTube.javaClass.getMethod("close").invoke(innerTube) }
        runCatching { http.close() }
    }

    private companion object {
        val VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
    }
}
