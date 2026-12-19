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
            Engine.ensureFresh(this)
            val dir = workDir(item.id).apply { mkdirs() }
            fun buildReq(cookies: File?) = YoutubeDLRequest(item.url).apply {
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--continue")
                addOption("--socket-timeout", "30")
                addOption("--retries", "5")
                addOption("--windows-filenames")
                cookies?.let { addOption("--cookies", it.absolutePath) }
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
            notifyDone(item.title, true)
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
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setProgress(100, progress, progress == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
    }

    private suspend fun notifyDone(title: String, ok: Boolean) {
        if (!App.settings.flow.first().notifications) return
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(if (ok) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error)
            .setContentTitle(getString(if (ok) R.string.notif_done else R.string.notif_failed))
            .setContentText(title)
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), n)
    }

    companion object {
        const val CHANNEL = "downloads"
        const val NOTIF_ID = 1001
        const val EXTRA_ID = "id"
        const val ACTION_PAUSE = "pause"
        const val ACTION_CANCEL = "cancel"

        fun createChannel(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, ctx.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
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
