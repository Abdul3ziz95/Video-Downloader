package com.abdul3ziz.downloader.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdul3ziz.downloader.R
import com.abdul3ziz.downloader.engine.PlaylistInfo

/** Pick which items of a playlist to download, with one quality/format for all. */
@Composable
fun PlaylistScreen(info: PlaylistInfo, vm: MainVM) {
    val settings by vm.settings.collectAsState()
    BackHandler { vm.dismissResult() }
    val checked = remember(info) { info.entries.map { true }.toMutableStateList() }
    var audioOnly by remember(info) { mutableStateOf(false) }
    var height by remember(info) { mutableIntStateOf(settings.defaultQuality) }
    val count = checked.count { it }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(info.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(stringResource(R.string.playlist_count, info.entries.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SegmentRow(
            listOf(false to stringResource(R.string.video), true to stringResource(R.string.audio_only)), audioOnly
        ) { audioOnly = it }
        if (!audioOnly) {
            val best = stringResource(R.string.best_auto)
            ChipFlow(listOf(0, 1080, 720, 480, 360).map { it to (if (it == 0) best else "${it}p") }, height) { height = it }
        }
        Row(
            Modifier.fillMaxWidth().clickable { val all = count != info.entries.size; for (i in checked.indices) checked[i] = all },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(count == info.entries.size, { all -> for (i in checked.indices) checked[i] = all })
            Text(stringResource(R.string.select_all))
        }
        LazyColumn(Modifier.weight(1f)) {
            items(info.entries.indices.toList()) { i ->
                val e = info.entries[i]
                Row(Modifier.fillMaxWidth().clickable { checked[i] = !checked[i] }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked[i], { checked[i] = it })
                    Spacer(Modifier.width(4.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (e.durationSeconds > 0) Text(fmtDuration(e.durationSeconds), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        GradientButton(
            stringResource(R.string.save_n, count), Icons.Filled.Download,
            onClick = {
                val picked = info.entries.filterIndexed { i, _ -> checked[i] }
                vm.startPlaylist(info, picked, if (audioOnly) 0 else height, audioOnly, if (audioOnly) settings.audioFormat else settings.videoFormat)
            },
            enabled = count > 0, modifier = Modifier.fillMaxWidth()
        )
    }
}
