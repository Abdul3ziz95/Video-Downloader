package com.abdul3ziz.downloader.ui

import android.app.DownloadManager
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.abdul3ziz.downloader.R
import com.abdul3ziz.downloader.data.DownloadEntity
import com.abdul3ziz.downloader.data.Status
import com.abdul3ziz.downloader.engine.FileStore
import com.abdul3ziz.downloader.engine.MediaInfo
import java.io.File

private enum class Tab(val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: Int) {
    Home(Icons.Filled.Home, R.string.home),
    Downloads(Icons.Filled.Download, R.string.downloads),
    Files(Icons.Filled.Folder, R.string.my_files),
    Settings(Icons.Filled.Settings, R.string.settings)
}

@Composable
fun AppRoot(vm: MainVM) {
    var tab by remember { mutableStateOf(Tab.Home) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it, onClick = { tab = it },
                        icon = { Icon(it.icon, null) }, label = { Text(stringResource(it.label)) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                Tab.Home -> HomeScreen(vm, { tab = Tab.Files }, { tab = Tab.Downloads })
                Tab.Downloads -> DownloadsScreen(vm)
                Tab.Files -> FilesScreen(vm)
                Tab.Settings -> SettingsScreen(vm)
            }
        }
    }
}

@Composable
fun errorText(key: String?): String {
    val ctx = LocalContext.current
    val id = key?.let { ctx.resources.getIdentifier(it, "string", ctx.packageName) } ?: 0
    return if (id != 0) stringResource(id) else stringResource(R.string.err_unknown)
}

// ───────────────────────── Home ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MainVM, openFiles: () -> Unit, openHistory: () -> Unit) {
    val ctx = LocalContext.current
    val downloads by vm.downloads.collectAsState()
    val state = vm.state

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyMedium)

        OutlinedTextField(
            value = vm.url, onValueChange = { vm.url = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.url_hint)) },
            leadingIcon = { Icon(Icons.Filled.Link, null) },
            trailingIcon = {
                TextButton(onClick = {
                    // Clipboard is read only on this explicit tap.
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    vm.url = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                }) { Text(stringResource(R.string.paste)) }
            },
            shape = RoundedCornerShape(16.dp), maxLines = 3
        )
        Button(
            onClick = vm::analyze, modifier = Modifier.fillMaxWidth().height(52.dp),
            enabled = vm.url.isNotBlank() && state !is AnalyzeState.Loading
        ) { Text(stringResource(R.string.analyze)) }

        when (state) {
            is AnalyzeState.Loading -> Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(Modifier.size(24.dp)); Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.analyzing))
            }
            is AnalyzeState.Error -> ElevatedCard(
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.ErrorOutline, null); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(state.res))
                        if (!state.detail.isNullOrBlank()) {
                            Text(state.detail, style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 6.dp), maxLines = 8)
                        }
                    }
                    TextButton(onClick = vm::analyze) { Text(stringResource(R.string.retry)) }
                }
            }
            else -> {}
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = openFiles, Modifier.weight(1f)) {
                Icon(Icons.Filled.Folder, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.my_files))
            }
            OutlinedButton(onClick = openHistory, Modifier.weight(1f)) {
                Icon(Icons.Filled.History, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.history))
            }
        }

        Text(stringResource(R.string.recent), style = MaterialTheme.typography.titleMedium)
        val recent = downloads.take(3)
        if (recent.isEmpty()) {
            Text(stringResource(R.string.empty_recent), color = MaterialTheme.colorScheme.outline)
        } else recent.forEach { DownloadRow(it, vm) }
    }

    if (state is AnalyzeState.Result) {
        ModalBottomSheet(onDismissRequest = vm::dismissResult) {
            PreviewSheet(state.info, vm)
        }
    }
}

private fun qualityLabel(h: Int) = when {
    h >= 2160 -> "4K"; h >= 1440 -> "2K"; h >= 1080 -> "1080p Full HD"; h >= 720 -> "720p HD"; else -> "${h}p"
}

@Composable
private fun PreviewSheet(info: MediaInfo, vm: MainVM) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsState()
    var audioOnly by remember { mutableStateOf(false) }
    // 0 = best, otherwise a height that actually exists
    var height by remember(info) {
        mutableIntStateOf(
            if (settings.defaultQuality > 0)
                info.formats.map { it.height }.filter { it <= settings.defaultQuality }.maxOrNull() ?: 0
            else 0
        )
    }
    var vfmt by remember { mutableStateOf(settings.videoFormat) }
    var afmt by remember { mutableStateOf(settings.audioFormat) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        info.thumbnail?.let {
            AsyncImage(it, null, Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Crop)
        }
        Text(info.title, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Text(
            "${stringResource(R.string.platform)}: ${info.platform}\n" +
                "${stringResource(R.string.uploader)}: ${info.uploader}\n" +
                "${stringResource(R.string.duration)}: ${fmtDuration(info.durationSeconds)}" +
                (info.uploadDate?.let { "\n$it" } ?: ""),
            style = MaterialTheme.typography.bodySmall
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!audioOnly, { audioOnly = false }, { Text(stringResource(R.string.video)) })
            if (info.hasAudio) FilterChip(audioOnly, { audioOnly = true }, { Text(stringResource(R.string.audio_only)) })
        }

        if (!audioOnly) {
            Text(stringResource(R.string.quality), style = MaterialTheme.typography.labelLarge)
            QualityRow(stringResource(R.string.best_auto), "", height == 0) { height = 0 }
            info.formats.forEach { f ->
                val detail = buildList {
                    add(f.ext)
                    if (f.fps > 0) add("${f.fps}fps")
                    if (f.vcodec.isNotBlank() && f.vcodec != "none") add(f.vcodec)
                    if (f.approxBytes > 0) add("~" + Formatter.formatShortFileSize(ctx, f.approxBytes + info.audioBytes))
                }.joinToString(" · ")
                QualityRow(qualityLabel(f.height), detail, height == f.height) { height = f.height }
            }
            Text(stringResource(R.string.format), style = MaterialTheme.typography.labelLarge)
            ChipRow(listOf("mp4", "mkv", "webm"), vfmt) { vfmt = it }
            Text(stringResource(R.string.watermark_note), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline)
        } else {
            Text(stringResource(R.string.format), style = MaterialTheme.typography.labelLarge)
            ChipRow(listOf("mp3", "m4a", "opus", "wav", "flac"), afmt) { afmt = it }
            Text(stringResource(R.string.reencode_note), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline)
        }

        Button(
            onClick = { vm.startDownload(info, height, audioOnly, if (audioOnly) afmt else vfmt) },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Icon(Icons.Filled.Download, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.download)) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun QualityRow(title: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, border = CardDefaults.outlinedCardBorder().let {
        if (selected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else it
    }) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected, onClick = null)
            Spacer(Modifier.width(12.dp))
            Column { Text(title); if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(items: List<String>, selected: String, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { FilterChip(selected == it, { onPick(it) }, { Text(it.uppercase()) }) }
    }
}

private fun fmtDuration(s: Long): String {
    val h = s / 3600; val m = s % 3600 / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

// ───────────────────────── Downloads (manager + history) ─────────────────────────

@Composable
fun DownloadRow(d: DownloadEntity, vm: MainVM) {
    val ctx = LocalContext.current
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                d.thumbnail?.let {
                    AsyncImage(it, null, Modifier.size(56.dp), contentScale = ContentScale.Crop)
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(d.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        when (d.status) {
                            Status.QUEUED -> stringResource(R.string.queued)
                            Status.RUNNING -> stringResource(R.string.running)
                            Status.PAUSED -> stringResource(R.string.paused)
                            Status.COMPLETED -> stringResource(R.string.completed)
                            Status.CANCELED -> stringResource(R.string.canceled)
                            else -> stringResource(R.string.failed) + ": " + errorText(d.errorKey)
                        } + " · " + d.platform,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (d.status == Status.RUNNING || d.status == Status.PAUSED) {
                LinearProgressIndicator(progress = { d.progress / 100f }, Modifier.fillMaxWidth())
                Text(
                    "%.0f%%".format(d.progress) +
                        (if (d.totalBytes > 0) " · ${Formatter.formatShortFileSize(ctx, d.downloadedBytes)} / ${Formatter.formatShortFileSize(ctx, d.totalBytes)}" else "") +
                        (if (d.speedText.isNotBlank() && d.status == Status.RUNNING) " · ${d.speedText}" else "") +
                        (if (d.etaSeconds >= 0 && d.status == Status.RUNNING) " · ${fmtDuration(d.etaSeconds)}" else ""),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                when (d.status) {
                    Status.RUNNING, Status.QUEUED -> {
                        TextButton({ vm.pause(d.id) }) { Text(stringResource(R.string.pause)) }
                        TextButton({ vm.cancel(d.id) }) { Text(stringResource(R.string.cancel)) }
                    }
                    Status.PAUSED -> {
                        TextButton({ vm.resume(d.id) }) { Text(stringResource(R.string.resume)) }
                        TextButton({ vm.cancel(d.id) }) { Text(stringResource(R.string.cancel)) }
                    }
                    Status.FAILED, Status.CANCELED -> {
                        TextButton({ vm.retry(d.id) }) { Text(stringResource(R.string.retry)) }
                        TextButton({ vm.remove(d.id) }) { Text(stringResource(R.string.delete)) }
                    }
                    Status.COMPLETED -> TextButton({ openFile(ctx, d) }) { Text(stringResource(R.string.open)) }
                }
            }
        }
    }
}

@Composable
fun DownloadsScreen(vm: MainVM) {
    val list by vm.downloads.collectAsState()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(stringResource(R.string.downloads), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        if (list.isEmpty()) Text(stringResource(R.string.empty_recent), color = MaterialTheme.colorScheme.outline)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.id }) { DownloadRow(it, vm) }
        }
    }
}

// ───────────────────────── Files ─────────────────────────

private fun uriFor(ctx: Context, d: DownloadEntity) = d.outputUri?.let {
    if (it.startsWith("content://")) FileStore.toUri(it)
    else FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", File(it))
}

fun openFile(ctx: Context, d: DownloadEntity) {
    val uri = uriFor(ctx, d) ?: return
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, FileStore.mimeOf(d.fileName ?: ""))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(i) }.onFailure {
        Toast.makeText(ctx, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
    }
}

private fun shareFile(ctx: Context, d: DownloadEntity) {
    val uri = uriFor(ctx, d) ?: return
    val i = Intent(Intent.ACTION_SEND).setType(FileStore.mimeOf(d.fileName ?: ""))
        .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilesScreen(vm: MainVM) {
    val ctx = LocalContext.current
    val all by vm.downloads.collectAsState()
    var query by remember { mutableStateOf("") }
    var sortBySize by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(0) } // 0 all, 1 video, 2 audio
    var renaming by remember { mutableStateOf<DownloadEntity?>(null) }
    var deleting by remember { mutableStateOf<DownloadEntity?>(null) }

    val files = all.filter { it.status == Status.COMPLETED && it.outputUri != null }
        .filter { filter == 0 || (filter == 2) == it.audioOnly }
        .filter { query.isBlank() || (it.fileName ?: it.title).contains(query, ignoreCase = true) }
        .let { if (sortBySize) it.sortedByDescending { f -> f.totalBytes } else it.sortedByDescending { f -> f.createdAt } }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.my_files), style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(stringResource(R.string.search)) }, leadingIcon = { Icon(Icons.Filled.Search, null) })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(filter == 0, { filter = 0 }, { Text(stringResource(R.string.all)) })
            FilterChip(filter == 1, { filter = 1 }, { Text(stringResource(R.string.video)) })
            FilterChip(filter == 2, { filter = 2 }, { Text(stringResource(R.string.audio_only)) })
            FilterChip(!sortBySize, { sortBySize = false }, { Text(stringResource(R.string.sort_date)) })
            FilterChip(sortBySize, { sortBySize = true }, { Text(stringResource(R.string.sort_size)) })
        }
        Text(stringResource(R.string.save_location), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline)
        if (files.isEmpty()) Text(stringResource(R.string.empty_files), color = MaterialTheme.colorScheme.outline)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(files, key = { it.id }) { f ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (f.audioOnly) Icons.Filled.MusicNote else Icons.Filled.Movie, null)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(f.fileName ?: f.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(Formatter.formatShortFileSize(ctx, f.totalBytes), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row {
                            IconButton({ openFile(ctx, f) }) { Icon(Icons.Filled.PlayArrow, stringResource(R.string.open)) }
                            IconButton({ shareFile(ctx, f) }) { Icon(Icons.Filled.Share, stringResource(R.string.share)) }
                            IconButton({ renaming = f }) { Icon(Icons.Filled.Edit, stringResource(R.string.rename)) }
                            IconButton({
                                runCatching { ctx.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            }) { Icon(Icons.Filled.FolderOpen, null) }
                            IconButton({ deleting = f }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
                        }
                    }
                }
            }
        }
    }

    renaming?.let { f ->
        var name by remember(f.id) { mutableStateOf((f.fileName ?: f.title).substringBeforeLast('.')) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.rename_title)) },
            text = { OutlinedTextField(name, { name = it }, singleLine = true) },
            confirmButton = { TextButton({ vm.renameFile(f, name); renaming = null }) { Text(stringResource(R.string.ok)) } },
            dismissButton = { TextButton({ renaming = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    deleting?.let { f ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            text = { Text(stringResource(R.string.confirm_delete)) },
            confirmButton = { TextButton({ vm.deleteFile(f); deleting = null }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton({ deleting = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

// ───────────────────────── Settings ─────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainVM) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsState()
    val downloads by vm.downloads.collectAsState()
    var dialog by remember { mutableStateOf<Int?>(null) }
    val used = downloads.filter { it.status == Status.COMPLETED }.sumOf { it.totalBytes }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall)

        Section(R.string.language)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(s.language == "ar", { vm.setLanguage("ar") }, { Text(stringResource(R.string.lang_ar)) })
            FilterChip(s.language == "en", { vm.setLanguage("en") }, { Text(stringResource(R.string.lang_en)) })
        }
        Section(R.string.theme)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(s.theme == "system", { vm.setTheme("system") }, { Text(stringResource(R.string.theme_system)) })
            FilterChip(s.theme == "light", { vm.setTheme("light") }, { Text(stringResource(R.string.theme_light)) })
            FilterChip(s.theme == "dark", { vm.setTheme("dark") }, { Text(stringResource(R.string.theme_dark)) })
        }
        Section(R.string.default_quality)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 2160, 1440, 1080, 720, 480, 360, 240).forEach {
                FilterChip(s.defaultQuality == it, { vm.setQuality(it) },
                    { Text(if (it == 0) stringResource(R.string.best_auto) else "${it}p") })
            }
        }
        Section(R.string.default_video_format)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("mp4", "mkv", "webm").forEach { FilterChip(s.videoFormat == it, { vm.setVideoFormat(it) }, { Text(it.uppercase()) }) }
        }
        Section(R.string.default_audio_format)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("mp3", "m4a", "opus", "wav", "flac").forEach { FilterChip(s.audioFormat == it, { vm.setAudioFormat(it) }, { Text(it.uppercase()) }) }
        }
        Section(R.string.concurrent)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..4).forEach { FilterChip(s.concurrent == it, { vm.setConcurrent(it) }, { Text("$it") }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.notifications), Modifier.weight(1f))
            Switch(s.notifications, vm::setNotifications)
        }

        Section(R.string.storage)
        Text(stringResource(R.string.storage_used, Formatter.formatShortFileSize(ctx, used)))
        Text(stringResource(R.string.save_location), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(vm::clearHistory) { Text(stringResource(R.string.clear_history)) }

        Section(R.string.engine)
        Text(stringResource(R.string.engine_version, vm.engineVersion))
        Button(onClick = vm::updateEngine, enabled = vm.engineUi != EngineUi.Updating) {
            Text(stringResource(R.string.update_engine))
        }
        when (val e = vm.engineUi) {
            EngineUi.Updating -> Text(stringResource(R.string.engine_updating))
            is EngineUi.Done -> Text(
                if (e.newVersion != null) stringResource(R.string.engine_updated, e.newVersion)
                else stringResource(R.string.engine_up_to_date)
            )
            EngineUi.Failed -> Text(stringResource(R.string.err_update), color = MaterialTheme.colorScheme.error)
            else -> {}
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        TextButton({ dialog = R.string.privacy }) { Text(stringResource(R.string.privacy)) }
        TextButton({ dialog = R.string.about }) { Text(stringResource(R.string.about)) }
        Text("${stringResource(R.string.app_name)} · Abdul3ziz95", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline)
    }

    dialog?.let { d ->
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(d)) },
            text = { Text(stringResource(if (d == R.string.privacy) R.string.privacy_text else R.string.about_text)) },
            confirmButton = { TextButton({ dialog = null }) { Text(stringResource(R.string.close)) } }
        )
    }
}

@Composable
private fun Section(res: Int) {
    Spacer(Modifier.height(6.dp))
    Text(stringResource(res), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}
