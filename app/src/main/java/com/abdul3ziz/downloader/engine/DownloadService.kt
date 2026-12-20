package com.abdul3ziz.downloader.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.abdul3ziz.downloader.App
import com.abdul3ziz.downloader.MainActivity
import com.abdul3ziz.downloader.R
import com.abdul3ziz.downloader.data.DownloadEntity
import com.abdul3ziz.downloader.data.Status
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Foreground service that runs the download queue. State lives in Room, so the queue
 * survives process death: interrupted items come back as PAUSED and can be resumed
 * (yt-dlp continues from its .part files).
 */
class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<Long, Job>()
    private val intentionalStop = ConcurrentHashMap.newKeySet<Long>()
    private lateinit var nm: NotificationManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(NotificationManager::class.java)
        createChannel(this)
        startInForeground(getString(R.string.notif_downloading), 0)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getLongExtra(EXTRA_ID, -1) ?: -1
        when (intent?.action) {
            ACTION_PAUSE -> scope.launch { stop(id, Status.PAUSED) }
            ACTION_CANCEL -> scope.launch { stop(id, Status.CANCELED) }
        }
        scope.launch { pump() }
        return START_STICKY
    }

    override fun onDestroy() {
        jobs.keys.forEach { YoutubeDL.getInstance().destroyProcessById(procId(it)) }
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun pump() {
        val dao = App.db.downloads()
        val limit = App.settings.flow.first().concurrent
        val queued = dao.byStatus(Status.QUEUED)
        for (item in queued) {
            if (jobs.size >= limit) break
            if (jobs.containsKey(item.id)) continue
            dao.setStatus(item.id, Status.RUNNING)
            jobs[item.id] = scope.launch { run(item) }
        }
        if (jobs.isEmpty() && dao.byStatus(Status.QUEUED).isEmpty()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private suspend fun stop(id: Long, newStatus: String) {
        val dao = App.db.downloads()
        intentionalStop.add(id)
        YoutubeDL.getInstance().destroyProcessById(procId(id))
        jobs.remove(id)?.cancel()
        dao.setStatus(id, newStatus)
        if (newStatus == Status.CANCELED) workDir(id).deleteRecursively()
        intentionalStop.remove(id)
        pump()
    }

    private suspend fun run(item: DownloadEntity) {
        val dao = App.db.downloads()
        try {
            if (App.settings.flow.first().wifiOnly &&
                getSystemService(android.net.ConnectivityManager::class.java).isActiveNetworkMetered) {
                dao.setStatus(item.id, Status.FAILED, "err_wifi_only")
                return
            }
            Engine.ensureFresh(this)
            val dir = workDir(item.id).apply { mkdirs() }
            val st = App.settings.flow.first()
            val sec = runCatching { org.json.JSONObject(item.extra ?: "{}") }.getOrNull()
            val secS = sec?.optString("s", "").orEmpty(); val secE = sec?.optString("e", "").orEmpty()
            fun buildReq(cookies: File?) = YoutubeDLRequest(item.url).apply {
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--continue")
                addOption("--socket-timeout", "30")
                addOption("--retries", "5")
                addOption("-N", "8") // parallel fragments: much faster HLS/DASH downloads
                addOption("--buffer-size", "64K")
                addOption("--windows-filenames")
                cookies?.let { addOption("--cookies", it.absolutePath) }
                if (Engine.validSection(secS, secE)) addOption("--download-sections", "*$secS-$secE")
                if (st.embedMeta) {
                    addOption("--embed-metadata")
                    // Cover art can only be embedded in these containers.
                    if (item.container in setOf("mp4", "mkv", "mp3", "m4a", "opus", "flac")) {
                        addOption("--embed-thumbnail"); addOption("--convert-thumbnails", "jpg")
                    }
                }
                if (st.subLang.isNotBlank() && !item.audioOnly) {
                    addOption("--write-subs")
                    addOption("--sub-langs", st.subLang.split(",").joinToString(",") { "$it.*" })
                    addOption("--embed-subs")
                }
                addOption("-o", dir.absolutePath + "/%(title).80s.%(ext)s")
                if (item.audioOnly) {
                    addOption("-f", "ba/b")
                    addOption("-x")
                    addOption("--audio-format", item.container)
                    addOption("--audio-quality", "0")
                } else {
                    addOption("-f", item.formatSelector)
                    addOption("--merge-output-format", item.container)
                }
            }
            var lastUpdate = 0L
            fun go(req: YoutubeDLRequest) {
                YoutubeDL.getInstance().execute(req, procId(item.id)) { progress, eta, line ->
                    val now = System.currentTimeMillis()
                    if (now - lastUpdate < 500) return@execute
                    lastUpdate = now
                    val (done, total, speed) = parseLine(line)
                    scope.launch {
                        dao.setProgress(item.id, progress.coerceAtLeast(0f), speed, eta, done, total)
                        updateForeground(item.title, progress.toInt())
                    }
                }
            }
            // Public videos first WITHOUT cookies; cookies only as a retry after a login error.
            try {
                go(buildReq(null))
            } catch (e: Exception) {
                val cookies = CookieStore.fileFor(this, item.url)
                if (intentionalStop.contains(item.id) || cookies == null ||
                    Engine.mapError(e.message ?: "").kind != ErrorKind.LOGIN) throw e
                go(buildReq(cookies))
            }
            val out = dir.listFiles()
                ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
                ?.maxByOrNull { it.length() }
                ?: error("no output")
            val ref = FileStore.save(this, out)
            dao.complete(item.id, ref, out.name, out.length())
            dir.deleteRecursively()
            notifyDone(item.title, true, ref, out.name, out.length())
        } catch (e: Exception) {
            if (intentionalStop.contains(item.id)) return
            val ex = Engine.mapError(e.message ?: "")
            val key = if (e is java.io.IOException && (e.message ?: "").contains("ENOSPC"))
                "err_storage" else resName(ex.messageRes)
            dao.setStatus(item.id, Status.FAILED, key, ex.message)
            notifyDone(item.title, false)
        } finally {
            jobs.remove(item.id)
            pump()
        }
    }

    // "[download]  42.0% of 10.00MiB at 1.2MiB/s ETA 00:05" -> (done, total, speed)
    private fun parseLine(line: String): Triple<Long, Long, String> {
        val total = Regex("of\\s+~?\\s*([\\d.]+)([KMG]i?B)").find(line)?.let { toBytes(it.groupValues[1], it.groupValues[2]) } ?: 0L
        val pct = Regex("([\\d.]+)%").find(line)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
        val speed = Regex("at\\s+([\\d.]+[KMG]i?B/s)").find(line)?.groupValues?.get(1) ?: ""
        return Triple((total * pct / 100f).toLong(), total, speed)
    }

    private fun toBytes(n: String, unit: String): Long {
        val v = n.toDoubleOrNull() ?: return 0
        val mul = when (unit.first()) { 'K' -> 1024.0; 'M' -> 1024.0 * 1024; 'G' -> 1024.0 * 1024 * 1024; else -> 1.0 }
        return (v * mul).toLong()
    }

    private fun resName(res: Int): String = resources.getResourceEntryName(res)

    private fun workDir(id: Long) = File(cacheDir, "dl/$id")
    private fun procId(id: Long) = "dl-$id"

    private fun startInForeground(text: String, progress: Int) {
        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification(text, progress),
            if (android.os.Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        )
    }

    private suspend fun updateForeground(title: String, progress: Int) {
        if (!App.settings.flow.first().notifications) return
        nm.notify(NOTIF_ID, buildNotification(title, progress))
    }

    private fun buildNotification(text: String, progress: Int): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setColor(0xFF1A8A9A.toInt())
            .setLargeIcon(appIcon())
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setProgress(100, progress, progress == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
    }

    /** The launcher icon as a bitmap, shown on the left of the notification. */
    private fun appIcon(): android.graphics.Bitmap? = runCatching {
        val d = ContextCompat.getDrawable(this, R.mipmap.ic_launcher) ?: return null
        val size = (64 * resources.displayMetrics.density).toInt()
        val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        d.setBounds(0, 0, size, size); d.draw(c)
        bmp
    }.getOrNull()

    private suspend fun notifyDone(title: String, ok: Boolean, ref: String? = null, fileName: String? = null, size: Long = 0) {
        if (!App.settings.flow.first().notifications) return
        val open = if (ok && ref != null) {
            val uri = if (ref.startsWith("content://")) FileStore.toUri(ref)
            else androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fileprovider", File(ref))
            val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, FileStore.mimeOf(fileName ?: ""))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            PendingIntent.getActivity(
                this, (System.currentTimeMillis() % 100000).toInt(), view,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        } else null
        val fallback = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val sizeText = if (size > 0) android.text.format.Formatter.formatShortFileSize(this, size) else ""
        val line = listOf(title, sizeText).filter { it.isNotBlank() }.joinToString(" · ")
        val b = NotificationCompat.Builder(this, CHANNEL_DONE)
            .setSmallIcon(if (ok) R.drawable.ic_stat_download else android.R.drawable.stat_notify_error)
            .setColor(0xFF1A8A9A.toInt())
            .setLargeIcon(appIcon())
            .setContentTitle(getString(if (ok) R.string.notif_done else R.string.notif_failed))
            .setContentText(line)
            .setStyle(NotificationCompat.BigTextStyle().bigText(line))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open ?: fallback)
            .setAutoCancel(true)
        if (ok && open != null) b.addAction(0, getString(R.string.open), open)
        nm.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), b.build())
    }

    companion object {
        const val CHANNEL = "downloads"
        const val CHANNEL_DONE = "downloads_done"
        const val NOTIF_ID = 1001
        const val EXTRA_ID = "id"
        const val ACTION_PAUSE = "pause"
        const val ACTION_CANCEL = "cancel"

        fun createChannel(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, ctx.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_DONE, ctx.getString(R.string.notif_channel_done), NotificationManager.IMPORTANCE_HIGH)
            )
        }

        fun kick(ctx: Context) =
            ContextCompat.startForegroundService(ctx, Intent(ctx, DownloadService::class.java))

        fun pause(ctx: Context, id: Long) = ContextCompat.startForegroundService(
            ctx, Intent(ctx, DownloadService::class.java).setAction(ACTION_PAUSE).putExtra(EXTRA_ID, id)
        )

        fun cancel(ctx: Context, id: Long) = ContextCompat.startForegroundService(
            ctx, Intent(ctx, DownloadService::class.java).setAction(ACTION_CANCEL).putExtra(EXTRA_ID, id)
        )
    }
}
