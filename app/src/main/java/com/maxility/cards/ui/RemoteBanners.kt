package com.maxility.cards.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maxility.cards.BuildConfig
import com.maxility.cards.R
import com.maxility.cards.util.RemoteSettings

/**
 * Home screen notices set by the owner in Remote Config: a message (`banner_message`) and
 * "New version available" with a download button when `latest_version_code` is above this version.
 */
@Composable
fun RemoteBanners(remote: RemoteSettings) {
    val context = LocalContext.current
    val message = remote.bannerMessage
    val url = remote.updateUrl
    val newer = remote.latestVersionCode > BuildConfig.VERSION_CODE && url.startsWith("https://")
    if (message.isEmpty() && !newer) return
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        if (newer) Notice(Icons.Filled.SystemUpdate, stringResource(R.string.update_available)) {
            TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) {
                Text(stringResource(R.string.update_download))
            }
        }
        if (message.isNotEmpty()) {
            if (newer) Spacer(Modifier.height(8.dp))
            Notice(Icons.Filled.Campaign, message) {}
        }
    }
}

@Composable
private fun Notice(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, action: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(10.dp))
            Text(text, Modifier.weight(1f).padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSecondaryContainer)
            action()
        }
    }
}
