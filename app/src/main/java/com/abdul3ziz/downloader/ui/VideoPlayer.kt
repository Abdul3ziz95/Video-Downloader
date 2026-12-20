package com.abdul3ziz.downloader.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

/** In-app player (Media3/ExoPlayer) for a remote preview URL or a saved local file. */
@Composable
fun VideoPlayer(
    uri: String, headers: Map<String, String> = emptyMap(), modifier: Modifier = Modifier,
    autoPlay: Boolean = true, onReady: (ExoPlayer) -> Unit = {}, onError: (String) -> Unit = {}
) {
    val ctx = LocalContext.current
    val player = remember(uri) {
        val http = DefaultHttpDataSource.Factory().setDefaultRequestProperties(headers).setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(DefaultMediaSourceFactory(androidx.media3.datasource.DefaultDataSource.Factory(ctx, http)))
            .build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
                prepare()
                playWhenReady = autoPlay
            }
    }
    DisposableEffect(player) {
        val l = object : androidx.media3.common.Player.Listener {
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) { onError(error.errorCodeName) }
        }
        player.addListener(l)
        onReady(player)
        onDispose { player.removeListener(l); player.release() }
    }
    AndroidView(
        modifier = modifier,
        factory = { c -> PlayerView(c).apply { this.player = player; useController = true } }
    )
}

@Composable
fun PlayerDialog(uri: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize()) { VideoPlayer(uri, modifier = Modifier.fillMaxSize()) }
    }
}
