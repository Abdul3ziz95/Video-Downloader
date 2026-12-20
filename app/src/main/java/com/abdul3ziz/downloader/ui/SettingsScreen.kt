package com.abdul3ziz.downloader.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abdul3ziz.downloader.BuildConfig
import com.abdul3ziz.downloader.R
import com.abdul3ziz.downloader.data.Status
import android.text.format.Formatter

@Composable
fun SettingsScreen(vm: MainVM, onAbout: () -> Unit, onPrivacy: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val s by vm.settings.collectAsState()
    val downloads by vm.downloads.collectAsState()
    val used = downloads.filter { it.status == Status.COMPLETED }.sumOf { it.totalBytes }
    val cleared = stringResource(R.string.sessions_cleared)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            Icon(Icons.Filled.Settings, null, tint = cs.primary, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        SectionCard(Icons.Filled.Language, stringResource(R.string.language)) {
            SegmentRow(
                listOf("ar" to stringResource(R.string.lang_ar), "en" to stringResource(R.string.lang_en)),
                s.language
            ) { vm.setLanguage(it) }
        }

        SectionCard(Icons.Filled.Palette, stringResource(R.string.theme)) {
            SegmentRow(
                listOf(
                    "system" to stringResource(R.string.theme_system),
                    "light" to stringResource(R.string.theme_light),
                    "dark" to stringResource(R.string.theme_dark)
                ),
                s.theme
            ) { vm.setTheme(it) }
        }

        SectionCard(Icons.Filled.HighQuality, stringResource(R.string.default_quality)) {
            val best = stringResource(R.string.best_auto)
            ChipFlow(
                listOf(0, 2160, 1440, 1080, 720, 480, 360, 240).map { it to (if (it == 0) best else "${it}p") },
                s.defaultQuality
            ) { vm.setQuality(it) }
        }

        SectionCard(Icons.Filled.Videocam, stringResource(R.string.default_video_format)) {
            SegmentRow(listOf("mp4", "mkv", "webm").map { it to it.uppercase() }, s.videoFormat) { vm.setVideoFormat(it) }
        }

        SectionCard(Icons.Filled.MusicNote, stringResource(R.string.default_audio_format)) {
            SegmentRow(listOf("mp3", "m4a", "opus", "wav", "flac").map { it to it.uppercase() }, s.audioFormat) { vm.setAudioFormat(it) }
        }

        SectionCard(Icons.Filled.Download, stringResource(R.string.concurrent)) {
            SegmentRow((1..4).map { it to "$it" }, s.concurrent) { vm.setConcurrent(it) }
        }

        SoftCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.embed_meta), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.embed_meta_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Switch(
                    s.embedMeta, { vm.setEmbedMeta(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = cs.primary, checkedThumbColor = androidx.compose.ui.graphics.Color.White)
                )
            }
        }

        SoftCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.wifi_only), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.wifi_only_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Switch(
                    s.wifiOnly, { vm.setWifiOnly(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = cs.primary, checkedThumbColor = androidx.compose.ui.graphics.Color.White)
                )
            }
        }

        SectionCard(Icons.Filled.Language, stringResource(R.string.subtitles_title)) {
            SegmentRow(
                listOf("" to stringResource(R.string.sub_off), "ar" to stringResource(R.string.sub_ar),
                    "en" to stringResource(R.string.sub_en), "ar,en" to stringResource(R.string.sub_both)),
                s.subLang
            ) { vm.setSubLang(it) }
            Text(stringResource(R.string.subtitles_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }

        SoftCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Notifications, null, tint = cs.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.notifications), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Switch(
                    s.notifications, { vm.setNotifications(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = cs.primary, checkedThumbColor = androidx.compose.ui.graphics.Color.White)
                )
            }
        }

        SectionCard(Icons.Filled.Folder, stringResource(R.string.storage)) {
            Text(stringResource(R.string.storage_used, Formatter.formatShortFileSize(ctx, used)), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.save_location), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            OutlineButton(stringResource(R.string.clear_history), Icons.Filled.DeleteSweep, { vm.clearHistory() }, Modifier.fillMaxWidth())
            OutlineButton(
                stringResource(R.string.clear_sessions), Icons.Filled.Lock,
                { vm.clearSessions(); Toast.makeText(ctx, cleared, Toast.LENGTH_SHORT).show() },
                Modifier.fillMaxWidth()
            )
        }

        SectionCard(Icons.Filled.RocketLaunch, stringResource(R.string.engine)) {
            Text(stringResource(R.string.engine_version, vm.engineVersion), style = MaterialTheme.typography.bodyMedium)
            GradientButton(
                stringResource(R.string.update_engine), Icons.Filled.CloudDownload,
                { vm.updateEngine() }, Modifier.fillMaxWidth(),
                enabled = vm.engineUi != EngineUi.Updating, height = 50.dp
            )
            when (val e = vm.engineUi) {
                EngineUi.Updating -> Text(stringResource(R.string.engine_updating), style = MaterialTheme.typography.bodySmall)
                is EngineUi.Done -> Text(
                    if (e.newVersion != null) stringResource(R.string.engine_updated, e.newVersion)
                    else stringResource(R.string.engine_up_to_date),
                    style = MaterialTheme.typography.bodySmall, color = Semantic.success
                )
                EngineUi.Failed -> Text(stringResource(R.string.err_update), style = MaterialTheme.typography.bodySmall, color = cs.error)
                else -> {}
            }
        }

        SoftCard(Modifier.fillMaxWidth()) {
            LinkRow(Icons.Filled.Shield, stringResource(R.string.privacy), onPrivacy)
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = cs.outlineVariant)
            LinkRow(Icons.Filled.Info, stringResource(R.string.about), onAbout)
        }

        SoftCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.developer), color = cs.onSurfaceVariant)
                    Text("  •  ", color = cs.onSurfaceVariant)
                    Text(
                        "v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = cs.primary,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(cs.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LinkRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
    }
}
