package com.abdul3ziz.downloader.ui

import android.webkit.CookieManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.abdul3ziz.downloader.App
import com.abdul3ziz.downloader.R
import com.abdul3ziz.downloader.data.DownloadEntity
import com.abdul3ziz.downloader.data.Settings
import com.abdul3ziz.downloader.data.Status
import com.abdul3ziz.downloader.engine.CookieStore
import com.abdul3ziz.downloader.engine.DownloadService
import com.abdul3ziz.downloader.engine.Engine
import com.abdul3ziz.downloader.engine.EngineException
import com.abdul3ziz.downloader.engine.ErrorKind
import com.abdul3ziz.downloader.engine.FileStore
import com.abdul3ziz.downloader.engine.MediaInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface AnalyzeState {
    data object Idle : AnalyzeState
    data class Loading(val updatingEngine: Boolean = false, val afterLogin: Boolean = false) : AnalyzeState
    data class Error(val res: Int, val detail: String? = null, val kind: ErrorKind = ErrorKind.GENERIC) : AnalyzeState
    data class Result(val info: MediaInfo) : AnalyzeState
    data class Playlist(val info: com.abdul3ziz.downloader.engine.PlaylistInfo) : AnalyzeState
}

sealed interface EngineUi {
    data object Idle : EngineUi
    data object Updating : EngineUi
    data class Done(val newVersion: String?) : EngineUi
    data object Failed : EngineUi
}

data class LoginRequest(val domain: String, val startUrl: String)

class MainVM : ViewModel() {
    private val ctx get() = App.instance
    private val dao get() = App.db.downloads()

    var url by mutableStateOf("")
    var state by mutableStateOf<AnalyzeState>(AnalyzeState.Idle)
    var engineUi by mutableStateOf<EngineUi>(EngineUi.Idle)
    var engineVersion by mutableStateOf("-")
    var loginRequest by mutableStateOf<LoginRequest?>(null)

    val downloads = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settings = App.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    init { refreshVersion() }

    fun refreshVersion() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { Engine.init(ctx) }
            engineVersion = Engine.version(ctx)
        }
    }

    fun analyze(afterLogin: Boolean = false) {
        val link = Engine.extractUrl(url) ?: url.trim()
        url = link
        if (!Engine.isValidUrl(link)) { state = AnalyzeState.Error(R.string.err_invalid_url); return }
        state = AnalyzeState.Loading(afterLogin = afterLogin)
        viewModelScope.launch {
            state = try {
                if (Engine.isPlaylistUrl(link)) AnalyzeState.Playlist(Engine.analyzePlaylist(ctx, link))
                else AnalyzeState.Result(Engine.analyze(ctx, link))
            } catch (e: EngineException) {
                classify(link, e, afterLogin)
            } catch (e: Exception) {
                AnalyzeState.Error(R.string.err_unknown, e.message)
            }
        }
    }

    /** A login error with an existing session means: just signed in -> not allowed; older session -> expired. */
    private fun classify(link: String, e: EngineException, afterLogin: Boolean): AnalyzeState.Error {
        if (e.kind == ErrorKind.LOGIN && CookieStore.has(ctx, link)) {
            val kind = if (afterLogin) ErrorKind.NOT_ALLOWED else ErrorKind.EXPIRED
            val detail = (e.message ?: "") + "\n\n[app] " + CookieStore.describe(ctx, link)
            return AnalyzeState.Error(e.messageRes, detail, kind)
        }
        return AnalyzeState.Error(e.messageRes, e.message, e.kind)
    }

    /** Update the engine, then retry the same link automatically. */
    fun updateAndRetry() {
        state = AnalyzeState.Loading(updatingEngine = true)
        viewModelScope.launch {
            try {
                Engine.update(ctx)
                engineVersion = Engine.version(ctx)
            } catch (e: Exception) {
                state = AnalyzeState.Error(R.string.err_update, e.message)
                return@launch
            }
            analyze()
        }
    }

    fun startLogin() {
        val d = CookieStore.domainOf(url) ?: return
        loginRequest = LoginRequest(d, CookieStore.loginUrl(url))
    }

    fun cancelLogin() { loginRequest = null }

    fun finishLogin(cookieHeader: String) {
        val req = loginRequest ?: return
        loginRequest = null
        // Only a real signed-in session counts; anonymous visitor cookies do not.
        if (!CookieStore.hasSession(req.domain, cookieHeader)) {
            state = AnalyzeState.Error(R.string.login_incomplete_body, null, ErrorKind.INCOMPLETE)
            return
        }
        if (CookieStore.save(ctx, req.domain, cookieHeader)) analyze(afterLogin = true)
        else state = AnalyzeState.Error(R.string.login_no_session)
    }

    fun clearSessions() {
        CookieStore.clearAll(ctx)
        runCatching { CookieManager.getInstance().removeAllCookies(null) }
    }

    fun dismissResult() { state = AnalyzeState.Idle }

    /** maxHeight: 0 = best available. */
    fun startDownload(info: MediaInfo, maxHeight: Int, audioOnly: Boolean, container: String, section: Pair<String, String>? = null) {
        viewModelScope.launch {
            dao.insert(
                DownloadEntity(
                    url = info.url, title = info.title, platform = info.platform,
                    thumbnail = info.thumbnail, formatSelector = Engine.selector(maxHeight),
                    audioOnly = audioOnly, container = container,
                    extra = section?.let { org.json.JSONObject().put("s", it.first).put("e", it.second).toString() }
                )
            )
            DownloadService.kick(ctx)
            state = AnalyzeState.Idle
            url = ""
        }
    }

    /** Queues the chosen playlist entries with one quality/format. maxHeight 0 = best. */
    fun startPlaylist(info: com.abdul3ziz.downloader.engine.PlaylistInfo, picked: List<com.abdul3ziz.downloader.engine.PlaylistEntry>,
                      maxHeight: Int, audioOnly: Boolean, container: String) {
        viewModelScope.launch {
            picked.forEach { e ->
                dao.insert(
                    DownloadEntity(
                        url = e.url, title = e.title, platform = info.platform, thumbnail = null,
                        formatSelector = Engine.selector(maxHeight), audioOnly = audioOnly, container = container
                    )
                )
            }
            DownloadService.kick(ctx)
            state = AnalyzeState.Idle
            url = ""
        }
    }

    fun setEmbedMeta(v: Boolean) = viewModelScope.launch { App.settings.setEmbedMeta(v) }
    fun setWifiOnly(v: Boolean) = viewModelScope.launch { App.settings.setWifiOnly(v) }
    fun setSubLang(v: String) = viewModelScope.launch { App.settings.setSubLang(v) }

    fun pause(id: Long) = DownloadService.pause(ctx, id)
    fun cancel(id: Long) = DownloadService.cancel(ctx, id)
    fun resume(id: Long) = viewModelScope.launch {
        dao.setStatus(id, Status.QUEUED); DownloadService.kick(ctx)
    }
    fun retry(id: Long) = resume(id)
    fun remove(id: Long) = viewModelScope.launch { dao.delete(id) }
    fun clearHistory() = viewModelScope.launch { dao.clearFinished() }

    fun deleteFile(item: DownloadEntity) = viewModelScope.launch(Dispatchers.IO) {
        item.outputUri?.let {
            runCatching {
                if (it.startsWith("content://")) ctx.contentResolver.delete(FileStore.toUri(it), null, null)
                else File(it).delete()
            }
        }
        dao.delete(item.id)
    }

    fun renameFile(item: DownloadEntity, newName: String) = viewModelScope.launch(Dispatchers.IO) {
        val ref = item.outputUri ?: return@launch
        val clean = newName.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        if (clean.isBlank()) return@launch
        val ext = item.fileName?.substringAfterLast('.', "") ?: ""
        val full = if (ext.isNotEmpty() && !clean.endsWith(".$ext")) "$clean.$ext" else clean
        runCatching {
            if (ref.startsWith("content://")) {
                val v = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Downloads.DISPLAY_NAME, full)
                }
                ctx.contentResolver.update(FileStore.toUri(ref), v, null, null)
                dao.insert(item.copy(fileName = full))
            } else {
                val f = File(ref); val dest = File(f.parentFile, full)
                if (f.renameTo(dest)) dao.insert(item.copy(fileName = full, outputUri = dest.absolutePath))
            }
        }
    }

    fun updateEngine() {
        engineUi = EngineUi.Updating
        viewModelScope.launch {
            engineUi = try {
                val v = Engine.update(ctx)
                engineVersion = Engine.version(ctx)
                EngineUi.Done(v)
            } catch (e: Exception) {
                EngineUi.Failed
            }
        }
    }

    fun setLanguage(v: String) = viewModelScope.launch { App.settings.setLanguage(v) }
    fun setTheme(v: String) = viewModelScope.launch { App.settings.setTheme(v) }
    fun setQuality(v: Int) = viewModelScope.launch { App.settings.setQuality(v) }
    fun setVideoFormat(v: String) = viewModelScope.launch { App.settings.setVideoFormat(v) }
    fun setAudioFormat(v: String) = viewModelScope.launch { App.settings.setAudioFormat(v) }
    fun setConcurrent(v: Int) = viewModelScope.launch { App.settings.setConcurrent(v) }
    fun setNotifications(v: Boolean) = viewModelScope.launch { App.settings.setNotifications(v) }
}
