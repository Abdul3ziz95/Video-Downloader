package com.abdul3ziz.downloader.ui

import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.material.icons.filled.PlayArrow
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.abdul3ziz.downloader.R
import com.abdul3ziz.downloader.engine.MediaInfo

private fun qualityLabel(h: Int) = when {
    h >= 2160 -> "4K"; h >= 1440 -> "2K"; h >= 1080 -> "1080p Full HD"; h >= 720 -> "720p HD"; else -> "${h}p"
}

@Composable
fun DetailsScreen(info: MediaInfo, vm: MainVM) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val settings by vm.settings.collectAsState()
    BackHandler { vm.dismissResult() }

    var audioOnly by remember(info) { mutableStateOf(false) }
    // 0 = best available, otherwise a height that actually exists
    var height by remember(info) {
        mutableIntStateOf(
            if (settings.defaultQuality > 0)
                info.formats.map { it.height }.filter { it <= settings.defaultQuality }.maxOrNull() ?: 0
            else 0
        )
    }
    var vfmt by remember(info) { mutableStateOf(settings.videoFormat) }
    var afmt by remember(info) { mutableStateOf(settings.audioFormat) }
    val started = stringResource(R.string.download_started)
    val dur = info.durationSeconds.coerceAtLeast(1).toFloat()
    var range by remember(info) { mutableStateOf(0f..dur) }
    var exo by remember(info) { mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null) }
    var previewError by remember(info) { mutableStateOf(false) }
    // The clip is trimmed only when a handle was moved away from the ends.
    val trim = range.start > 0.5f || range.endInclusive < dur - 0.5f
    val tStart = com.abdul3ziz.downloader.engine.Engine.fmtTime(range.start.toLong())
    val tEnd = com.abdul3ziz.downloader.engine.Engine.fmtTime(range.endInclusive.toLong())
    val trimOk = !trim || com.abdul3ziz.downloader.engine.Engine.validSection(tStart, tEnd)

    Column(Modifier.fillMaxSize()) {
        // Top bar
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(48.dp)) {
            Box(
                Modifier.align(Alignment.CenterStart).size(44.dp).shadow(4.dp, CircleShape).clip(CircleShape)
                    .background(cs.surfaceContainerLowest).clickable { vm.dismissResult() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = cs.onSurface) }
            Text(
                stringResource(R.string.details_title), Modifier.align(Alignment.Center),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold
            )
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Preview
            var playing by remember(info) { mutableStateOf(info.previewUrl != null) }
            Box(Modifier.fillMaxWidth().height(220.dp).shadow(6.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainer)) {
                if (playing && info.previewUrl != null) {
                    VideoPlayer(
                        info.previewUrl, info.previewHeaders, Modifier.fillMaxSize(), autoPlay = false,
                        onReady = { exo = it }, onError = { previewError = true }
                    )
                    if (previewError) Text(
                        stringResource(R.string.preview_failed), Modifier.align(Alignment.Center).padding(24.dp),
                        color = Color.White, style = MaterialTheme.typography.bodyMedium
                    )
                    return@Box
                }
                if (info.thumbnail != null) {
                    AsyncImage(info.thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))
                    )
                )
                if (info.previewUrl != null) {
                    Box(
                        Modifier.align(Alignment.Center).size(64.dp).clip(CircleShape)
                            .background(Color(0xB3000000)).clickable { playing = true },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.PlayArrow, stringResource(R.string.play), tint = Color.White, modifier = Modifier.size(36.dp)) }
                }
                if (info.durationSeconds > 0) {
                    Text(
                        fmtDuration(info.durationSeconds),
                        Modifier.align(Alignment.BottomStart).padding(12.dp).clip(RoundedCornerShape(10.dp))
                            .background(Color(0x99000000)).padding(horizontal = 10.dp, vertical = 4.dp),
                        color = Color.White, style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (info.durationSeconds > 1) {
                SoftCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.trim_title), fontWeight = FontWeight.SemiBold)
                            Text(
                                if (trim) stringResource(R.string.trim_length, fmtDuration((range.endInclusive - range.start).toLong()))
                                else stringResource(R.string.trim_full),
                                style = MaterialTheme.typography.bodySmall, color = cs.primary
                            )
                        }
                        androidx.compose.material3.RangeSlider(
                            value = range,
                            onValueChange = { r ->
                                val movedStart = r.start != range.start
                                val st = r.start.coerceAtMost(r.endInclusive - 1f).coerceAtLeast(0f)
                                val en = r.endInclusive.coerceAtLeast(st + 1f).coerceAtMost(dur)
                                range = st..en
                                exo?.seekTo(((if (movedStart) st else en) * 1000).toLong())
                            },
                            valueRange = 0f..dur
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(fmtDuration(range.start.toLong()), fontWeight = FontWeight.Bold, color = cs.primary)
                            Text(fmtDuration(range.endInclusive.toLong()), fontWeight = FontWeight.Bold, color = cs.primary)
                        }
                        if (exo != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlineButton(stringResource(R.string.set_start), null, {
                                    val p = ((exo?.currentPosition ?: 0L) / 1000f).coerceIn(0f, range.endInclusive - 1f)
                                    range = p..range.endInclusive
                                }, Modifier.weight(1f))
                                OutlineButton(stringResource(R.string.set_end), null, {
                                    val p = ((exo?.currentPosition ?: 0L) / 1000f).coerceIn(range.start + 1f, dur)
                                    range = range.start..p
                                }, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Text(
                info.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 3, overflow = TextOverflow.Ellipsis
            )

            if (info.tags.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    info.tags.forEach { t ->
                        Text(
                            "#$t", maxLines = 1, style = MaterialTheme.typography.labelLarge,
                            color = cs.primary,
                            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(cs.primaryContainer)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Source info
            SoftCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    InfoRow(R.string.platform, info.platform, Icons.Filled.Info)
                    HorizontalDivider(color = cs.outlineVariant)
                    InfoRow(R.string.uploader, info.uploader.ifBlank { "-" }, Icons.Filled.Person)
                    HorizontalDivider(color = cs.outlineVariant)
                    InfoRow(R.string.duration, fmtDuration(info.durationSeconds), Icons.Filled.Schedule)
                    if (info.uploadDate != null) {
                        HorizontalDivider(color = cs.outlineVariant)
                        InfoRow(R.string.date, info.uploadDate, Icons.Filled.CalendarMonth)
                    }
                }
            }

            if (info.hasAudio) {
                SegmentRow(
                    listOf(false to stringResource(R.string.video), true to stringResource(R.string.audio_only)),
                    audioOnly
                ) { audioOnly = it }
            }

            if (!audioOnly) {
                SectionTitle(stringResource(R.string.quality))
                QualityOption(stringResource(R.string.best_auto), stringResource(R.string.recommended), height == 0, true) { height = 0 }
                info.formats.forEach { f ->
                    val detail = buildList {
                        add(f.ext)
                        if (f.fps > 0) add("${f.fps}fps")
                        if (f.vcodec.isNotBlank() && f.vcodec != "none") add(f.vcodec)
                        if (f.approxBytes > 0) add("~" + Formatter.formatShortFileSize(ctx, f.approxBytes + info.audioBytes))
                    }.joinToString(" · ")
                    QualityOption(qualityLabel(f.height), detail, height == f.height, false) { height = f.height }
                }
                SectionTitle(stringResource(R.string.format))
                SegmentRow(listOf("mp4", "mkv", "webm").map { it to it.uppercase() }, vfmt) { vfmt = it }
                Note(stringResource(R.string.watermark_note))
            } else {
                SectionTitle(stringResource(R.string.format))
                SegmentRow(listOf("mp3", "m4a", "opus", "wav", "flac").map { it to it.uppercase() }, afmt) { afmt = it }
                Note(stringResource(R.string.reencode_note))
            }
            Spacer(Modifier.height(4.dp))
        }

        GradientButton(
            text = stringResource(R.string.save), icon = Icons.Filled.Download,
            onClick = {
                vm.startDownload(info, height, audioOnly, if (audioOnly) afmt else vfmt, if (trim) tStart to tEnd else null)
                Toast.makeText(ctx, started, Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.primary))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Note(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoRow(label: Int, value: String, icon: ImageVector) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(
            value, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.4f),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

@Composable
private fun QualityOption(title: String, subtitle: String, selected: Boolean, recommended: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape, color = cs.surfaceContainerLowest, shadowElevation = 3.dp,
        border = if (selected) BorderStroke(2.dp, cs.primary) else BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.clip(shape).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(28.dp).clip(CircleShape)
                    .then(if (selected) Modifier.background(cs.primary) else Modifier.border(2.dp, cs.outline, CircleShape)),
                contentAlignment = Alignment.Center
            ) { if (selected) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
            if (recommended) Icon(Icons.Filled.Star, null, tint = cs.tertiary, modifier = Modifier.size(22.dp))
        }
    }
}
