package com.abdul3ziz.downloader.ui

import android.app.DownloadManager
import android.content.Intent
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.abdul3ziz.downloader.R
import com.abdul3ziz.downloader.data.DownloadEntity
import com.abdul3ziz.downloader.data.Status

@Composable
fun DownloadRow(d: DownloadEntity, vm: MainVM) {
    val ctx = LocalContext.current
    SoftCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                d.thumbnail?.let {
                    AsyncImage(
                        it, null, Modifier.size(60.dp).clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(d.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(
                        when (d.status) {
                            Status.QUEUED -> stringResource(R.string.queued)
                            Status.RUNNING -> stringResource(R.string.running)
                            Status.PAUSED -> stringResource(R.string.paused)
                            Status.COMPLETED -> stringResource(R.string.completed)
                            Status.CANCELED -> stringResource(R.string.canceled)
                            else -> stringResource(R.string.failed) + ": " + errorText(d.errorKey)
                        } + " · " + d.platform,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (d.status == Status.FAILED && !d.errorDetail.isNullOrBlank()) {
                        Text(
                            d.errorDetail, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }
            }
            if (d.status == Status.RUNNING || d.status == Status.PAUSED) {
                LinearProgressIndicator(
                    progress = { d.progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadsScreen(vm: MainVM) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val all by vm.downloads.collectAsState()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) } // 0 all, 1 video, 2 audio
    var renaming by remember { mutableStateOf<DownloadEntity?>(null) }
    var deleting by remember { mutableStateOf<DownloadEntity?>(null) }
    var playingUri by remember { mutableStateOf<String?>(null) }
    playingUri?.let { PlayerDialog(it) { playingUri = null } }

    val active = all.filter { it.status != Status.COMPLETED }
    val files = all.filter { it.status == Status.COMPLETED && it.outputUri != null }
        .filter { filter == 0 || (filter == 2) == it.audioOnly }
        .filter { query.isBlank() || (it.fileName ?: it.title).contains(query, ignoreCase = true) }
        .sortedByDescending { it.createdAt }
    val full = androidx.compose.foundation.lazy.grid.GridItemSpan(2)

    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { full }) {
            Text(stringResource(R.string.downloads), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        if (active.isNotEmpty()) {
            item(span = { full }) {
                Text(stringResource(R.string.in_progress), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = cs.primary)
            }
            items(active, key = { "a" + it.id }, span = { full }) { DownloadRow(it, vm) }
        }
        item(span = { full }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(20.dp),
                    placeholder = { Text(stringResource(R.string.search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = cs.primary) }
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillOption(stringResource(R.string.all), filter == 0, { filter = 0 })
                    PillOption(stringResource(R.string.video), filter == 1, { filter = 1 })
                    PillOption(stringResource(R.string.audio_only), filter == 2, { filter = 2 })
                }
            }
        }
        if (files.isEmpty()) {
            item(span = { full }) { Text(stringResource(R.string.empty_files), color = cs.outline) }
        }
        items(files, key = { it.id }) { f ->
            var menu by remember { mutableStateOf(false) }
            SoftCard(Modifier.fillMaxWidth()) {
                Column {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1.25f)
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .background(if (f.audioOnly) TealGradient else androidx.compose.ui.graphics.SolidColor(cs.surfaceContainer))
                            .clickable { playingUri = uriFor(ctx, f)?.toString() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (f.thumbnail != null) {
                            AsyncImage(f.thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        if (f.audioOnly && f.thumbnail == null) {
                            Icon(Icons.Filled.MusicNote, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(56.dp))
                        }
                        Box(
                            Modifier.size(46.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                .background(androidx.compose.ui.graphics.Color(0xB3000000)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.PlayArrow, stringResource(R.string.play), tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(28.dp)) }
                        Text(
                            (f.fileName?.substringAfterLast('.', "") ?: f.container).uppercase(),
                            Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(8.dp))
                                .background(androidx.compose.ui.graphics.Color(0x99000000)).padding(horizontal = 8.dp, vertical = 2.dp),
                            color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.fileName ?: f.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text(Formatter.formatShortFileSize(ctx, f.totalBytes), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        Box {
                            IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, null, tint = cs.onSurfaceVariant) }
                            androidx.compose.material3.DropdownMenu(menu, { menu = false }) {
                                androidx.compose.material3.DropdownMenuItem({ Text(stringResource(R.string.share)) }, { menu = false; shareFile(ctx, f) })
                                androidx.compose.material3.DropdownMenuItem({ Text(stringResource(R.string.rename)) }, { menu = false; renaming = f })
                                androidx.compose.material3.DropdownMenuItem({ Text(stringResource(R.string.delete), color = Semantic.danger) }, { menu = false; deleting = f })
                            }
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
