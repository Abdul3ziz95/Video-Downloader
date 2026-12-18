package com.abdul3ziz.downloader

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import com.abdul3ziz.downloader.engine.Engine
import com.abdul3ziz.downloader.ui.AppRoot
import com.abdul3ziz.downloader.ui.AppTheme
import com.abdul3ziz.downloader.ui.MainVM

class MainActivity : AppCompatActivity() {
    private val vm: MainVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleShare(intent)
        setContent {
            val settings by vm.settings.collectAsState()
            // Apply the saved language (per-app locale, RTL handled by the system).
            LaunchedEffect(settings.language) {
                val wanted = LocaleListCompat.forLanguageTags(settings.language)
                if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != wanted.toLanguageTags()) {
                    AppCompatDelegate.setApplicationLocales(wanted)
                }
            }
            NotificationPermission()
            AppTheme(settings.theme) { AppRoot(vm) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** Link arrives only from an explicit Share action; the clipboard is never read in the background. */
    private fun handleShare(i: Intent?) {
        if (i?.action != Intent.ACTION_SEND) return
        val text = i.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val link = Engine.extractUrl(text) ?: return
        vm.url = link
        vm.analyze()
    }

    @Composable
    private fun NotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        LaunchedEffect(Unit) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
}
