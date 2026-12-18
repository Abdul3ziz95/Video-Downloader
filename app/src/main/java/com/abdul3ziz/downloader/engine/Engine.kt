package com.abdul3ziz.downloader.engine

import android.content.Context
import com.abdul3ziz.downloader.R
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URI

data class FormatOption(
    val height: Int,           // 0 = audio only
    val label: String,         // "1080p"
    val ext: String,
    val fps: Int,
    val vcodec: String,
    val approxBytes: Long
)

data class MediaInfo(
    val url: String,
    val title: String,
    val thumbnail: String?,
    val uploader: String,
    val platform: String,
    val durationSeconds: Long,
    val uploadDate: String?,
    val formats: List<FormatOption>,
    val hasAudio: Boolean,
    val audioBytes: Long
)

class EngineException(val messageRes: Int, detail: String? = null) : Exception(detail)

object Engine {
    private val initMutex = Mutex()
    @Volatile private var ready = false

    suspend fun init(context: Context) = initMutex.withLock {
        if (ready) return@withLock
        withContext(Dispatchers.IO) {
            try {
                YoutubeDL.getInstance().init(context.applicationContext)
                FFmpeg.getInstance().init(context.applicationContext)
                ready = true
            } catch (e: Exception) {
                throw EngineException(R.string.err_engine_init, e.message)
            }
        }
    }

    fun version(context: Context): String =
        runCatching { YoutubeDL.version(context.applicationContext) }.getOrNull() ?: "-"

    /** Updates yt-dlp from its official release channel. Returns the new version or null if unchanged. */
    suspend fun update(context: Context): String? = withContext(Dispatchers.IO) {
        init(context)
        try {
            val before = version(context)
            YoutubeDL.getInstance().updateYoutubeDL(
                context.applicationContext, YoutubeDL.UpdateChannel.STABLE
            )
            val after = version(context)
            if (after != before) after else null
        } catch (e: Exception) {
            throw EngineException(R.string.err_update, e.message)
        }
    }

    fun isValidUrl(raw: String): Boolean = runCatching {
        val u = URI(raw.trim())
        (u.scheme == "http" || u.scheme == "https") && !u.host.isNullOrBlank()
    }.getOrDefault(false)

    /** Extracts the first http(s) URL from arbitrary shared text. */
    fun extractUrl(text: String): String? =
        Regex("https?://[^\\s]+").find(text)?.value?.trimEnd('.', ',', ')', '،')

    suspend fun analyze(context: Context, url: String): MediaInfo = withContext(Dispatchers.IO) {
        if (!isValidUrl(url)) throw EngineException(R.string.err_invalid_url)
        init(context)
        val json = try {
            val req = YoutubeDLRequest(url).apply {
                addOption("--dump-single-json")
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--socket-timeout", "20")
            }
            val resp = YoutubeDL.getInstance().execute(req)
            JSONObject(resp.out)
        } catch (e: YoutubeDLException) {
            throw mapError(e.message ?: "")
        } catch (e: Exception) {
            throw mapError(e.message ?: "")
        }
        parse(url, json)
    }

    private fun parse(url: String, j: JSONObject): MediaInfo {
        val arr = j.optJSONArray("formats") ?: throw EngineException(R.string.err_no_formats)
        val byHeight = sortedMapOf<Int, FormatOption>(compareByDescending { it })
        var audioBytes = 0L
        var hasAudio = false
        for (i in 0 until arr.length()) {
            val f = arr.getJSONObject(i)
            val vcodec = f.optString("vcodec", "none")
            val acodec = f.optString("acodec", "none")
            val size = f.optLong("filesize", 0).takeIf { it > 0 } ?: f.optLong("filesize_approx", 0)
            // Skip DRM-flagged formats: we never try to bypass protection.
            if (f.optBoolean("has_drm", false)) continue
            if (acodec != "none") {
                hasAudio = true
                if (vcodec == "none" && size > audioBytes) audioBytes = size
            }
            val height = f.optInt("height", 0)
            if (vcodec != "none" && height > 0) {
                val cur = byHeight[height]
                val fps = f.optInt("fps", 0)
                val better = cur == null || size > cur.approxBytes
                if (better) byHeight[height] = FormatOption(
                    height, "${height}p", f.optString("ext", ""), fps,
                    vcodec.substringBefore('.'), size
                )
            }
        }
        if (byHeight.isEmpty() && !hasAudio) throw EngineException(R.string.err_no_formats)
        val upload = j.optString("upload_date", "").takeIf { it.length == 8 }
            ?.let { "${it.substring(0, 4)}-${it.substring(4, 6)}-${it.substring(6)}" }
        return MediaInfo(
            url = url,
            title = j.optString("title", url),
            thumbnail = j.optString("thumbnail", "").takeIf { it.isNotBlank() },
            uploader = j.optString("uploader", j.optString("channel", "")),
            platform = j.optString("extractor_key", j.optString("extractor", "")),
            durationSeconds = j.optLong("duration", 0),
            uploadDate = upload,
            formats = byHeight.values.toList(),
            hasAudio = hasAudio,
            audioBytes = audioBytes
        )
    }

    /** Builds the yt-dlp format selector for a max height (0 = best). */
    fun selector(maxHeight: Int): String =
        if (maxHeight <= 0) "bv*+ba/b" else "bv*[height<=$maxHeight]+ba/b[height<=$maxHeight]"

    /** Keeps only the useful "ERROR: ..." part of yt-dlp's output. */
    fun cleanDetail(raw: String): String {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
        val err = lines.lastOrNull { it.contains("ERROR", ignoreCase = true) } ?: lines.lastOrNull() ?: ""
        return err.take(400)
    }

    fun mapError(raw: String): EngineException {
        val m = raw.lowercase()
        val res = when {
            "unsupported url" in m -> R.string.err_unsupported
            "drm" in m -> R.string.err_drm
            "private video" in m || "video is private" in m || "login required" in m ||
                "requires login" in m || "sign in to confirm" in m || "members-only" in m ||
                "this content is only available for registered" in m -> R.string.err_private
            "unable to extract" in m || "failed to parse" in m || "extractorerror" in m ||
                "unable to download webpage" in m && "http error 4" !in m -> R.string.err_extract
            "http error 403" in m || "http error 429" in m || "blocked" in m ||
                "ip address" in m || "rate-limit" in m || "too many requests" in m -> R.string.err_blocked
            "http error 404" in m || "video unavailable" in m || "has been removed" in m ||
                "been deleted" in m || "does not exist" in m -> R.string.err_not_found
            "timed out" in m || "timeout" in m -> R.string.err_timeout
            "unable to resolve" in m || "network is unreachable" in m ||
                "no address associated" in m || "failed to resolve" in m ||
                "name or service not known" in m -> R.string.err_offline
            "no space left" in m -> R.string.err_storage
            "ffmpeg" in m || "postprocessing" in m -> R.string.err_merge
            else -> R.string.err_analyze
        }
        return EngineException(res, cleanDetail(raw))
    }
}
