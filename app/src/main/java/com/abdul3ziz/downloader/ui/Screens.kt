package com.abdul3ziz.downloader.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.abdul3ziz.downloader.R
import com.abdul3ziz.downloader.data.DownloadEntity
import com.abdul3ziz.downloader.engine.FileStore
import java.io.File

private enum class Tab(val icon: ImageVector, val label: Int) {
    Home(Icons.Filled.Home, R.string.home),
    Downloads(Icons.Filled.Download, R.string.downloads),
    Files(Icons.Filled.Folder, R.string.my_files),
    Settings(Icons.Filled.Settings, R.string.settings)
}

@Composable
fun AppRoot(vm: MainVM) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val state = vm.state
    val login = vm.loginRequest
    var sub by rememberSaveable { mutableIntStateOf(0) } // 0 none, 1 about, 2 privacy
    val fullScreen = login != null || state is AnalyzeState.Result || state is AnalyzeState.Playlist || sub != 0

    // A shared link or an analysis error must always be visible: go to Home.
    LaunchedEffect(state) {
        if (state is AnalyzeState.Loading || state is AnalyzeState.Error) tab = 0
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { if (!fullScreen) BottomBar(tab) { tab = it } }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when {
                sub == 1 -> AboutScreen { sub = 0 }
                sub == 2 -> PrivacyScreen { sub = 0 }
                login != null -> LoginScreen(login, vm)
                state is AnalyzeState.Result -> DetailsScreen(state.info, vm)
                state is AnalyzeState.Playlist -> PlaylistScreen(state.info, vm)
                else -> when (Tab.entries[tab]) {
                    Tab.Home -> HomeScreen(vm, openFiles = { tab = 2 }, openHistory = { tab = 1 })
                    Tab.Downloads -> DownloadsScreen(vm)
                    Tab.Files -> FilesScreen(vm)
                    Tab.Settings -> SettingsScreen(vm, onAbout = { sub = 1 }, onPrivacy = { sub = 2 })
                }
            }
        }
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = cs.surfaceContainerLowest, shadowElevation = 16.dp
    ) {
        NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
            Tab.entries.forEachIndexed { i, t ->
                NavigationBarItem(
                    selected = selected == i, onClick = { onSelect(i) },
                    icon = { Icon(t.icon, null) }, label = { Text(stringResource(t.label)) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = cs.primaryContainer,
                        selectedIconColor = cs.primary, selectedTextColor = cs.primary
                    )
                )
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

fun fmtDuration(s: Long): String {
    val h = s / 3600; val m = s % 3600 / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

internal fun uriFor(ctx: Context, d: DownloadEntity) = d.outputUri?.let {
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

fun shareFile(ctx: Context, d: DownloadEntity) {
    val uri = uriFor(ctx, d) ?: return
    val i = Intent(Intent.ACTION_SEND).setType(FileStore.mimeOf(d.fileName ?: ""))
        .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
