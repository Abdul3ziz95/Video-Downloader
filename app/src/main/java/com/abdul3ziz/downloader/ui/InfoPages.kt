package com.abdul3ziz.downloader.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.abdul3ziz.downloader.BuildConfig
import com.abdul3ziz.downloader.R

private const val CONTACT_URL = "https://linktr.ee/abdul3ziz95"

@Composable
private fun PageTopBar(title: String, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(48.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).size(44.dp).shadow(4.dp, CircleShape).clip(CircleShape)
                .background(cs.surfaceContainerLowest).clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = cs.onSurface) }
        Text(
            title, Modifier.align(Alignment.Center),
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize()) {
        PageTopBar(stringResource(R.string.about), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SoftCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppLogo(Modifier.size(112.dp))
                    Text(
                        stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelLarge, color = cs.primary,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(cs.primaryContainer)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                    Text(
                        stringResource(R.string.about_intro), style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center, color = cs.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AboutChip(Icons.Filled.Download, R.string.about_chip1, Modifier.weight(1f))
                AboutChip(Icons.Filled.PersonOff, R.string.about_chip2, Modifier.weight(1f))
                AboutChip(Icons.Filled.VisibilityOff, R.string.about_chip3, Modifier.weight(1f))
            }

            SoftCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.about_dev_label), style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                            Text(
                                stringResource(R.string.developer), style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    GradientButton(
                        stringResource(R.string.contact), Icons.AutoMirrored.Filled.OpenInNew,
                        { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CONTACT_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                        Modifier.fillMaxWidth(), height = 52.dp
                    )
                }
            }

            Text(
                stringResource(R.string.about_engines), style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurface, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            )
            Text(
                stringResource(R.string.about_notice), style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun AboutChip(icon: ImageVector, label: Int, modifier: Modifier) {
    SoftCard(modifier) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

private data class PrivacyItem(val icon: ImageVector, val title: Int, val body: Int)

private val privacyItems = listOf(
    PrivacyItem(Icons.Filled.PersonOff, R.string.p1_title, R.string.p1_body),
    PrivacyItem(Icons.Filled.Link, R.string.p2_title, R.string.p2_body),
    PrivacyItem(Icons.Filled.ContentPaste, R.string.p3_title, R.string.p3_body),
    PrivacyItem(Icons.Filled.Lock, R.string.p4_title, R.string.p4_body),
    PrivacyItem(Icons.Filled.VisibilityOff, R.string.p5_title, R.string.p5_body),
    PrivacyItem(Icons.Filled.Notifications, R.string.p6_title, R.string.p6_body),
    PrivacyItem(Icons.Filled.Folder, R.string.p7_title, R.string.p7_body),
    PrivacyItem(Icons.Filled.Update, R.string.p8_title, R.string.p8_body)
)

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize()) {
        PageTopBar(stringResource(R.string.privacy), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SoftCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        Modifier.size(76.dp).clip(CircleShape).background(cs.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.VerifiedUser, null, tint = cs.primary, modifier = Modifier.size(40.dp)) }
                    Text(
                        stringResource(R.string.privacy_headline), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(R.string.privacy_sub), style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center, color = cs.onSurfaceVariant
                    )
                }
            }

            privacyItems.forEach { item ->
                SoftCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(cs.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) { Icon(item.icon, null, tint = cs.primary, modifier = Modifier.size(22.dp)) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(item.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(stringResource(item.body), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
