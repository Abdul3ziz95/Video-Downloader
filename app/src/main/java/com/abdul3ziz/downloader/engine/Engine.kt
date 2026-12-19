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
import java.io.File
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
    val audioBytes: Long,
    val tags: List<String> = emptyList(),
    /** Direct progressive stream (video+audio) used only for the in-app preview; null if none. */
    val previewUrl: String? = null,
    val previewHeaders: Map<String, String> = emptyMap()
)

enum class ErrorKind { GENERIC, LOGIN, UPDATE, NOT_ALLOWED, EXPIRED, INCOMPLETE }

class EngineException(
    val messageRes: Int,
    detail: String? = null,
    val kind: ErrorKind = ErrorKind.GENERIC
) : Exception(detail)

/**
 * Optional per-site login sessions. The user signs in on the site's own page inside a WebView;
 * the app never sees the password. Only the resulting cookies are kept, in app-private storage,
 * and are passed to yt-dlp via --cookies for that site only.
 */
object CookieStore {
    private val aliases = mapOf("fb.watch" to "facebook.com", "youtu.be" to "youtube.com", "twitter.com" to "x.com")

    fun registrable(host: String): String {
        val p = host.lowercase().split('.').filter { it.isNotEmpty() }
        if (p.size <= 2) return p.joinToString(".")
        val secondLevel = setOf("co", "com", "org", "net", "gov", "edu", "ac")
        val n = if (p.last().length == 2 && p[p.size - 2] in secondLevel) 3 else 2
        return p.takeLast(n).joinToString(".")
    }

    fun domainOf(url: String): String? = Platforms.detect(url)?.cookieDomain ?: runCatching {
        val d = registrable(URI(url.trim()).host ?: return null)
        aliases[d] ?: d
    }.getOrNull()

    fun loginUrl(url: String): String = Platforms.detect(url)?.loginUrl
        ?: domainOf(url)?.let { "https://www.$it/" } ?: "https://www.google.com/"

    private fun dir(ctx: Context) = File(ctx.filesDir, "cookies").apply { mkdirs() }

    fun fileFor(ctx: Context, url: String): File? {
        val d = domainOf(url) ?: return null
        return File(dir(ctx), "$d.txt").takeIf { it.exists() }
    }

    fun has(ctx: Context, url: String) = fileFor(ctx, url) != null

    /** header = "name=value; name2=value2" as returned by CookieManager. Returns false if empty. */
    fun save(ctx: Context, domain: String, header: String): Boolean {
        val clean = Regex("[\\t\\r\\n]")
        val pairs = header.split(";").mapNotNull {
            val t = it.trim(); val i = t.indexOf('=')
            if (i > 0) t.substring(0, i).replace(clean, "") to t.substring(i + 1).replace(clean, "") else null
        }
        if (pairs.isEmpty()) return false
        val sb = StringBuilder("# Netscape HTTP Cookie File\n")
        for ((n, v) in pairs) sb.append(".$domain\tTRUE\t/\tTRUE\t2147483647\t$n\t$v\n")
        File(dir(ctx), "$domain.txt").writeText(sb.toString())
        return true
    }

    private fun names(header: String) = header.split(";").mapNotNull {
        val t = it.trim(); val i = t.indexOf('=')
        if (i > 0) t.substring(0, i) else null
    }.toSet()

    /** True only if the cookies contain a real signed-in session (not just anonymous visitor cookies). */
    fun hasSession(domain: String, header: String): Boolean {
        val groups = Platforms.byDomain(domain)?.session ?: return true
        if (groups.isEmpty()) return true
        val n = names(header)
        return groups.any { n.containsAll(it) }
    }

    /** Cookie NAMES only (never values) for the technical details box. */
    fun describe(ctx: Context, url: String): String {
        val f = fileFor(ctx, url) ?: return "cookies: none"
        val n = f.readLines().filter { it.isNotBlank() && !it.startsWith("#") }
            .mapNotNull { it.split("\t").getOrNull(5) }.toSet()
        val d = domainOf(url) ?: ""
        return "cookies: ${n.size} sent, signed-in session: ${if (hasSession(d, n.joinToString("; ") { "$it=1" })) "yes" else "NO"}"
    }

    data class ImportResult(val imported: List<String>, val rejected: List<String>)

    /**
     * Imports a Netscape-format cookies.txt (exported from a browser where the user is signed in).
     * Cookies are grouped per platform; a platform is only saved if the file holds a real signed-in
     * session for it. Nothing is sent anywhere.
     */
    fun importNetscape(ctx: Context, text: String): ImportResult {
        val groups = linkedMapOf<String, MutableList<String>>() // cookie domain -> lines
        for (raw in text.lines()) {
            var line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#HttpOnly_")) line = line.removePrefix("#HttpOnly_")
            else if (line.startsWith("#")) continue
            val f = line.split("\t")
            if (f.size < 7) continue
            val host = f[0].trimStart('.').lowercase()
            val key = Platforms.detect("https://$host/")?.cookieDomain ?: registrable(host)
            val exp = f[4].toLongOrNull()?.takeIf { it > 0 } ?: 2147483647L
            groups.getOrPut(key) { mutableListOf() } +=
                listOf(f[0], f[1], f[2], f[3], exp.toString(), f[5], f[6]).joinToString("\t")
        }
        val ok = mutableListOf<String>(); val bad = mutableListOf<String>()
        for ((domain, lines) in groups) {
            val header = lines.joinToString("; ") { it.split("\t")[5] + "=1" }
            val label = Platforms.byDomain(domain)?.nameEn ?: domain
            if (Platforms.byDomain(domain) != null && hasSession(domain, header)) {
                File(dir(ctx), "$domain.txt").writeText("# Netscape HTTP Cookie File\n" + lines.joinToString("\n") + "\n")
                ok += label
            } else if (Platforms.byDomain(domain) != null) bad += label
        }
        return ImportResult(ok, bad)
    }

    /** Removes cookie files that hold no real signed-in session (left over from older versions). */
    fun purgeAnonymous(ctx: Context) {
        dir(ctx).listFiles()?.forEach { f ->
            val names = f.readLines().filter { it.isNotBlank() && !it.startsWith("#") }
                .mapNotNull { it.split("\t").getOrNull(5) }.joinToString("; ") { "$it=1" }
            if (!hasSession(f.nameWithoutExtension, names)) f.delete()
        }
    }

    fun clearAll(ctx: Context) {
        dir(ctx).listFiles()?.forEach { it.delete() }
    }
}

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

    /** yt-dlp release date from a version like "2025.11.12"; null if unparsable. */
    internal fun versionAgeDays(v: String, now: java.time.LocalDate = java.time.LocalDate.now()): Long? {
        val m = Regex("^(\\d{4})\\.(\\d{2})\\.(\\d{2})").find(v.trim()) ?: return null
        val d = runCatching {
            java.time.LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }.getOrNull() ?: return null
        return java.time.temporal.ChronoUnit.DAYS.between(d, now)
    }

    /**
     * The bundled yt-dlp ages quickly and the library refuses to run one older than ~90 days.
     * Refresh it automatically (best effort) so downloads keep working without a new APK.
     */
    suspend fun ensureFresh(context: Context) = withContext(Dispatchers.IO) {
        init(context)
        val age = versionAgeDays(version(context)) ?: return@withContext
        if (age > 30) runCatching {
            YoutubeDL.getInstance().updateYoutubeDL(context.applicationContext, YoutubeDL.UpdateChannel.STABLE)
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
        ensureFresh(context)
        val cookies = CookieStore.fileFor(context, url)
        val json = try {
            runDump(url, null)
        } catch (e: EngineException) {
            if (e.kind == ErrorKind.LOGIN && cookies != null) runDumpMapped(url, cookies)
            // "No address for hostname" while the phone IS online means the link itself is wrong.
            else if (e.messageRes == R.string.err_offline && isOnline(context))
                throw EngineException(R.string.err_bad_host, e.message, ErrorKind.GENERIC)
            else throw e
        }
        parse(url, json)
    }

    private fun isOnline(ctx: Context): Boolean = runCatching {
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }.getOrDefault(false)

    private fun runDumpMapped(url: String, cookies: File?): JSONObject = runDump(url, cookies)

    /** Public videos are always tried WITHOUT cookies first; cookies are only a retry for login errors. */
    private fun runDump(url: String, cookies: File?): JSONObject = try {
        val req = YoutubeDLRequest(url).apply {
            addOption("--dump-single-json")
            addOption("--no-playlist")
            addOption("--no-warnings")
            addOption("--socket-timeout", "20")
            cookies?.let { addOption("--cookies", it.absolutePath) }
        }
        JSONObject(YoutubeDL.getInstance().execute(req).out)
    } catch (e: EngineException) {
        throw e
    } catch (e: Exception) {
        throw mapError(e.message ?: "")
    }

    internal fun parse(url: String, j: JSONObject): MediaInfo {
        val arr = j.optJSONArray("formats") ?: org.json.JSONArray().also {
            // Direct links may report no format list; treat the top-level object as one format.
            if (j.optString("url", "").isNotBlank()) it.put(j)
        }
        var unknownVideo = false
        val byHeight = sortedMapOf<Int, FormatOption>(compareByDescending { it })
        var audioBytes = 0L
        var hasAudio = false
        for (i in 0 until arr.length()) {
            val f = arr.getJSONObject(i)
            val rawV = f.optString("vcodec", "")
            val rawA = f.optString("acodec", "")
            val extn = f.optString("ext", "").lowercase()
            val audioExt = extn in setOf("mp3", "m4a", "aac", "opus", "ogg", "wav", "flac")
            // Missing codec info (common for direct links): guess from the extension.
            val vcodec = if (rawV.isNotBlank() && rawV != "null") rawV else if (audioExt) "none" else "unknown"
            val acodec = if (rawA.isNotBlank() && rawA != "null") rawA else if (vcodec == "none") "unknown" else "none"
            val size = f.optLong("filesize", 0).takeIf { it > 0 } ?: f.optLong("filesize_approx", 0)
            // Skip DRM-flagged formats: we never try to bypass protection.
            if (f.optBoolean("has_drm", false)) continue
            if (acodec != "none") {
                hasAudio = true
                if (vcodec == "none" && size > audioBytes) audioBytes = size
            }
            val height = f.optInt("height", 0)
            if (vcodec != "none" && height <= 0) unknownVideo = true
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
        if (byHeight.isEmpty() && !hasAudio && !unknownVideo) throw EngineException(R.string.err_no_formats)
        val upload = j.optString("upload_date", "").takeIf { it.length == 8 }
            ?.let { "${it.substring(0, 4)}-${it.substring(4, 6)}-${it.substring(6)}" }
        val tags = linkedSetOf<String>()
        j.optJSONArray("tags")?.let { a ->
            for (i in 0 until a.length()) tags += a.optString(i).trim().trimStart('#')
        }
        Regex("#([\\p{L}\\p{N}_]+)").findAll(j.optString("description", "") + " " + j.optString("title", ""))
            .forEach { tags += it.groupValues[1] }
        // Pick a progressive (non-HLS/DASH) format that has both video and audio, preferring <=720p.
        var previewUrl: String? = null
        var previewHeaders: Map<String, String> = emptyMap()
        var bestH = -1
        for (i in 0 until arr.length()) {
            val f = arr.getJSONObject(i)
            val u = f.optString("url", "")
            val proto = f.optString("protocol", "https")
            val v = f.optString("vcodec", ""); val a = f.optString("acodec", "")
            if (u.isBlank() || !proto.startsWith("http") || proto.contains("m3u8") || proto.contains("dash")) continue
            if (f.optBoolean("has_drm", false) || v == "none" || a == "none") continue
            val h = f.optInt("height", 0)
            val score = if (h in 1..720) h else if (h > 720) 1 else 0
            if (score > bestH) {
                bestH = score; previewUrl = u
                val hs = f.optJSONObject("http_headers")
                previewHeaders = hs?.keys()?.asSequence()?.associateWith { hs.optString(it) } ?: emptyMap()
            }
        }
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
            audioBytes = audioBytes,
            tags = tags.filter { it.isNotBlank() }.take(8),
            previewUrl = previewUrl, previewHeaders = previewHeaders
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

    private val loginHints = listOf(
        "log in for access", "--cookies", "login required", "requires login", "you need to log in",
        "sign in to confirm", "sign in if you", "private video", "members-only", "registered users",
        "age-restricted", "age restricted", "logged-in", "log in to"
    )
    private val updateHints = listOf("latest version", "yt-dlp -u", "update yt-dlp", "unable to extract", "failed to parse")

    fun mapError(raw: String): EngineException {
        val m = raw.lowercase()
        val detail = cleanDetail(raw)
        fun ex(res: Int, kind: ErrorKind = ErrorKind.GENERIC) = EngineException(res, detail, kind)
        return when {
            "unsupported url" in m -> ex(R.string.err_unsupported, ErrorKind.UPDATE)
            "drm" in m -> ex(R.string.err_drm)
            loginHints.any { it in m } -> ex(R.string.err_private, ErrorKind.LOGIN)
            "http error 403" in m || "http error 429" in m || "blocked" in m ||
                "ip address" in m || "rate-limit" in m || "too many requests" in m -> ex(R.string.err_blocked, ErrorKind.UPDATE)
            updateHints.any { it in m } || "extractorerror" in m -> ex(R.string.err_extract, ErrorKind.UPDATE)
            "http error 404" in m || "video unavailable" in m || "has been removed" in m ||
                "been deleted" in m || "does not exist" in m -> ex(R.string.err_not_found)
            "timed out" in m || "timeout" in m -> ex(R.string.err_timeout)
            "unable to resolve" in m || "network is unreachable" in m ||
                "no address associated" in m || "failed to resolve" in m ||
                "name or service not known" in m -> ex(R.string.err_offline)
            "no space left" in m -> ex(R.string.err_storage)
            "ffmpeg" in m || "postprocessing" in m -> ex(R.string.err_merge)
            else -> ex(R.string.err_analyze, ErrorKind.UPDATE)
        }
    }
}
