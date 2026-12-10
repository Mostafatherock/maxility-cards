package com.maxility.cards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.billing.Monetization
import com.maxility.cards.data.AppSettings
import com.maxility.cards.data.CardEntity
import com.maxility.cards.data.CardRepository
import com.maxility.cards.data.ProjectFilter
import kotlinx.coroutines.launch
import java.util.Calendar

/** Home: totals, a big Scan button, the active project, projects and recent scans. */
@Composable
fun HomeScreen(
    repo: CardRepository,
    settings: AppSettings,
    monetization: Monetization,
    onScan: () -> Unit,
    onOpen: (Long) -> Unit,
    onOpenCards: (favoritesOnly: Boolean) -> Unit,
    onSettings: () -> Unit,
    onPlans: () -> Unit = {},
    onMyCard: () -> Unit,
    onDashboard: () -> Unit = {},
    contentPadding: PaddingValues,
) {
    val scope = rememberCoroutineScope()
    val cards by remember { repo.observeAll() }.collectAsState(initial = emptyList())
    val projects by remember { repo.observeProjects() }.collectAsState(initial = emptyList())
    val monthStart = remember {
        Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0) }.timeInMillis
    }
    val activeProject = projects.firstOrNull { it.project.id == settings.activeProjectId }?.project

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = contentPadding) {
        // Coloured header with the app name and the stat tiles overlapping it.
        item {
            Box {
                Column(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow).statusBarsPadding()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 56.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.app_name), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineMedium)
                            Text(stringResource(R.string.home_tagline), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onMyCard) { Icon(Icons.Filled.QrCode2, stringResource(R.string.my_card)) }
                        if (monetization.storeEdition) ProButton(monetization, onPlans)
                        IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, stringResource(R.string.settings)) }
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().offset(y = (-40).dp).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatTile(cards.size.toString(), stringResource(R.string.stat_total), Modifier.weight(1f)) { onOpenCards(false) }
                StatTile(cards.count { it.createdAt >= monthStart }.toString(), stringResource(R.string.stat_month), Modifier.weight(1f)) { onOpenCards(false) }
                StatTile(cards.count { it.favorite }.toString(), stringResource(R.string.stat_favorites), Modifier.weight(1f)) { onOpenCards(true) }
            }
            TextButton(onClick = onDashboard, modifier = Modifier.offset(y = (-36).dp).padding(start = 8.dp)) {
                Icon(Icons.Filled.Dashboard, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.stats_show))
            }
        }
        item {
            Column(Modifier.offset(y = (-24).dp).padding(horizontal = 16.dp)) {
                RemoteBanners(com.maxility.cards.MaxilityApp.instance.remote)
                Button(
                    onClick = onScan,
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Icon(Icons.Filled.PhotoCamera, null); Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.scan_business_card), style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.saving_into, activeProject?.name ?: stringResource(R.string.no_project)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Spacer(Modifier.height(10.dp))
                // My digital card: show my QR so people can save my contact.
                OutlinedButton(
                    onClick = onMyCard,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.Filled.QrCode2, null); Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.my_card_show_qr))
                }
                if (!monetization.unlimited) {
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.align(Alignment.CenterHorizontally)) { CardCounter(monetization) {} }
                }
            }
        }

        if (projects.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.projects)) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(projects, key = { it.project.id }) { p ->
                        Card(
                            onClick = {
                                settings.updateDashboardFilter(ProjectFilter.In(p.project.id))
                                onOpenCards(false)
                            },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        ) {
                            Column(Modifier.padding(14.dp).width(130.dp)) {
                                Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(6.dp))
                                Text(p.project.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    stringResource(R.string.n_cards, p.cardCount),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            val followUps by remember { repo.observeReminders() }.collectAsState(initial = emptyList())
            Column(Modifier.padding(horizontal = 16.dp)) { FollowUpsList(followUps, onOpen) }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.recent_scans), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (cards.isNotEmpty()) TextButton(onClick = { onOpenCards(false) }) { Text(stringResource(R.string.see_all)) }
            }
        }
        if (cards.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.no_cards_yet),
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        items(cards.take(3), key = { it.id }) { card ->
            ContactRow(card, onClick = { onOpen(card.id) }, onToggleFavorite = {
                scope.launch { repo.setFavorite(card.id, !card.favorite) }
            }, cardPhoto = settings.listCardPhoto, large = monetization.unlimited)
        }
        // Only the 3 latest here; the full list is one tap away.
        if (cards.size > 3) item {
            OutlinedButton(onClick = { onOpenCards(false) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.show_all))
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier,
        // Flat tiles: separated by tone, not shadow (shadows are reserved for card photos).
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline, maxLines = 1)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp))
}

/** A contact line used on Home: avatar, name, company · title, star. */
@Composable
fun ContactRow(card: CardEntity, onClick: () -> Unit, onToggleFavorite: () -> Unit, cardPhoto: Boolean = true, large: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ListPicture(card, cardPhoto, large)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                card.name.ifEmpty { card.company.ifEmpty { stringResource(R.string.unnamed_card) } },
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (card.title.isNotEmpty()) Text(card.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (card.company.isNotEmpty() && card.company != card.name) {
                Text(card.company, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // A third line with the email or first phone when there's room.
            (card.emails.firstOrNull() ?: card.phones.firstOrNull { it.number.isNotBlank() }?.number)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                if (card.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                stringResource(R.string.favorite),
                tint = if (card.favorite) Brand.Accent else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
