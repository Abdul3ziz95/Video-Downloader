package com.abdul3ziz.downloader.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abdul3ziz.downloader.R
import com.abdul3ziz.downloader.engine.Engine
import com.abdul3ziz.downloader.engine.ErrorKind

@Composable
fun HomeScreen(vm: MainVM, openFiles: () -> Unit, openHistory: () -> Unit) {
    val state = vm.state
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppLogo(Modifier.size(104.dp))
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    stringResource(R.string.home_tagline), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        UrlField(vm)

        GradientButton(
            text = stringResource(R.string.analyze), icon = Icons.Filled.Download,
            onClick = { vm.analyze() }, modifier = Modifier.fillMaxWidth(),
            enabled = vm.url.isNotBlank() && state !is AnalyzeState.Loading
        )

        when (state) {
            is AnalyzeState.Loading -> LoadingArea(state)
            is AnalyzeState.Error -> ErrorArea(vm, state)
            else -> {}
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ShortcutCard(Icons.Filled.Folder, stringResource(R.string.my_files), stringResource(R.string.files_sub), openFiles, Modifier.weight(1f))
            ShortcutCard(Icons.Filled.History, stringResource(R.string.history), stringResource(R.string.history_sub), openHistory, Modifier.weight(1f))
        }

        FeaturesCard()
    }
}

@Composable
private fun UrlField(vm: MainVM) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    OutlinedTextField(
        value = vm.url, onValueChange = { vm.url = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.url_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Filled.Link, null, tint = cs.primary) },
        trailingIcon = {
            Box(
                Modifier.padding(end = 8.dp).clip(RoundedCornerShape(14.dp))
                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(14.dp))
                    .clickable {
                        // The clipboard is read only on this explicit tap.
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        vm.url = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(stringResource(R.string.paste), color = cs.primary, fontWeight = FontWeight.Bold)
            }
        },
        shape = RoundedCornerShape(24.dp), maxLines = 3,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = cs.primary, unfocusedBorderColor = cs.primary.copy(alpha = 0.7f),
            focusedContainerColor = cs.surfaceContainerLowest, unfocusedContainerColor = cs.surfaceContainerLowest
        )
    )
}

@Composable
private fun LoadingArea(s: AnalyzeState.Loading) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (s.afterLogin) {
            NoticeBox(
                Icons.Filled.CheckCircle, Semantic.success,
                stringResource(R.string.login_success), stringResource(R.string.login_retrying)
            )
        }
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(if (s.updatingEngine) R.string.updating_and_retrying else R.string.analyzing))
        }
    }
}

@Composable
private fun ErrorArea(vm: MainVM, e: AnalyzeState.Error) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (e.kind) {
            ErrorKind.LOGIN -> {
                LoginCard(vm)
                NoticeBox(Icons.Filled.Info, Semantic.info, null, stringResource(R.string.login_privacy))
            }
            ErrorKind.EXPIRED -> NoticeBox(
                Icons.Filled.Schedule, Semantic.warning,
                stringResource(R.string.session_expired_title), stringResource(R.string.session_expired_body)
            ) { OutlineButton(stringResource(R.string.login_again), null, { vm.startLogin() }) }
            ErrorKind.INCOMPLETE -> NoticeBox(
                Icons.Filled.Schedule, Semantic.warning,
                stringResource(R.string.login_incomplete_title), stringResource(R.string.login_incomplete_body)
            ) { OutlineButton(stringResource(R.string.login_again), null, { vm.startLogin() }) }
            ErrorKind.NOT_ALLOWED -> NoticeBox(
                Icons.Filled.Person, Semantic.danger,
                stringResource(R.string.not_allowed_title), stringResource(R.string.not_allowed_body)
            )
            ErrorKind.UPDATE -> NoticeBox(
                Icons.Filled.ErrorOutline, Semantic.danger, null, stringResource(e.res)
            ) {
                GradientButton(
                    stringResource(R.string.update_engine_retry), Icons.Filled.RocketLaunch,
                    { vm.updateAndRetry() }, Modifier.fillMaxWidth(), height = 48.dp
                )
            }
            ErrorKind.GENERIC -> NoticeBox(
                Icons.Filled.ErrorOutline, Semantic.danger, null, stringResource(e.res)
            ) { OutlineButton(stringResource(R.string.retry), null, { vm.analyze() }) }
        }
        if (!e.detail.isNullOrBlank()) TechDetails(e.detail)
    }
}

@Composable
private fun LoginCard(vm: MainVM) {
    SoftCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp)) }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.login_required_title), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        stringResource(R.string.login_required_body), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        stringResource(R.string.login_optional), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        stringResource(R.string.login_skip_note), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val platform = com.abdul3ziz.downloader.engine.Platforms.detect(com.abdul3ziz.downloader.engine.Engine.extractUrl(vm.url) ?: vm.url)
            val isAr = java.util.Locale.getDefault().language == "ar"
            GradientButton(
                if (platform != null) stringResource(R.string.login_to, platform.name(isAr)) else stringResource(R.string.login),
                Icons.AutoMirrored.Filled.Login,
                { vm.startLogin() }, Modifier.fillMaxWidth(), height = 50.dp
            )
            val picker = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
            ) { uri -> if (uri != null) vm.importCookies(uri) }
            OutlineButton(
                stringResource(R.string.cookies_import), null,
                { picker.launch(arrayOf("text/plain", "text/*", "application/octet-stream")) }, Modifier.fillMaxWidth()
            )
            Text(
                stringResource(R.string.cookies_import_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlineButton(stringResource(R.string.not_now), null, { vm.dismissResult() }, Modifier.fillMaxWidth())
        }
    }
}

/** Collapsed by default: the raw engine text is only for people who want it. */
@Composable
private fun TechDetails(detail: String) {
    var open by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    SoftCard(Modifier.fillMaxWidth(), onClick = { open = !open }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.tech_details), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = MaterialTheme.colorScheme.primary)
            }
            if (open) {
                Text(
                    detail, fontFamily = FontFamily.Monospace, fontSize = 12.sp, textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp)
                )
                OutlineButton(
                    stringResource(R.string.copy_error), Icons.Filled.ContentCopy,
                    { clipboard.setText(AnnotatedString(detail)) }
                )
            }
        }
    }
}

@Composable
private fun ShortcutCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier) {
    SoftCard(modifier, onClick = onClick) {
        Row(
            Modifier.padding(10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    subtitle, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(6.dp))
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
        }
    }
}

@Composable
private fun FeaturesCard() {
    SoftCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(vertical = 18.dp).height(104.dp), verticalAlignment = Alignment.CenterVertically) {
            Feature(Icons.Filled.Link, R.string.feat1_title, R.string.feat1_sub, Modifier.weight(1f))
            VDivider()
            Feature(Icons.Filled.RocketLaunch, R.string.feat2_title, R.string.feat2_sub, Modifier.weight(1f))
            VDivider()
            Feature(Icons.Filled.VerifiedUser, R.string.feat3_title, R.string.feat3_sub, Modifier.weight(1f))
        }
    }
}

@Composable
private fun VDivider() {
    Box(Modifier.width(1.dp).fillMaxHeight(0.7f).background(MaterialTheme.colorScheme.outlineVariant))
}

@Composable
private fun Feature(icon: ImageVector, title: Int, sub: Int, modifier: Modifier) {
    Column(
        modifier.padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f), modifier = Modifier.size(30.dp))
        Text(
            stringResource(title), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, lineHeight = 16.sp
        )
        Text(
            stringResource(sub), fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
