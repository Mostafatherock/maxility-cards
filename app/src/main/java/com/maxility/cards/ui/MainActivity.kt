package com.maxility.cards.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.maxility.cards.ai.AiCompleteSignIn
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.LaunchedEffect
import com.maxility.cards.ai.AiPackScreen
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.maxility.cards.R
import com.maxility.cards.util.CrashReporter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.maxility.cards.MaxilityApp

// AppCompatActivity (not plain ComponentActivity) so the in-app language choice also works before Android 13.
class MainActivity : AppCompatActivity() {
    /** A sign-in link from the email that opened the app (AI account). */
    private var signInLink by mutableStateOf<Uri?>(null)

    /** A card to open (tapped reminder notification). */
    private var openCard by mutableStateOf<Long?>(null)

    private fun takeLink(intent: Intent?) {
        intent?.getLongExtra(com.maxility.cards.notify.Notifications.EXTRA_CARD, 0L)?.takeIf { it > 0 }?.let { openCard = it }
        val uri = intent?.data ?: return
        if ((application as MaxilityApp).ai.isSignInLink(uri)) signInLink = uri
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeLink(intent)
    }

    override fun onResume() {
        super.onResume()
        // Purchases may have changed (bought, expired, refunded) and a new month may have started.
        (application as MaxilityApp).monetization.apply { billing?.refresh(); quota.refresh() }
        (application as MaxilityApp).cloudSync.syncNow() // uploads anything changed (only when sync is on)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MaxilityApp
        val repo = app.repository
        takeLink(intent)
        setContent {
            AppTheme(app.settings.themeMode, app.settings.appColor) {
                if (!app.settings.onboarded) {
                    OnboardingScreen(onDone = app.settings::finishOnboarding)
                    return@AppTheme
                }
                // Crashed last time? Ask before sending anything.
                val context = LocalContext.current
                var crash by remember { mutableStateOf(CrashReporter.pending(context)) }
                crash?.let { report ->
                    AlertDialog(
                        onDismissRequest = { CrashReporter.discard(context); crash = null },
                        title = { Text(stringResource(R.string.crash_title)) },
                        text = { Text(stringResource(R.string.crash_text)) },
                        confirmButton = {
                            TextButton(onClick = { CrashReporter.send(context, report); crash = null }) { Text(stringResource(R.string.crash_send)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { CrashReporter.discard(context); crash = null }) { Text(stringResource(R.string.not_now)) }
                        },
                    )
                }
                signInLink?.let { link -> AiCompleteSignIn(app.ai, link) { signInLink = null } }
                val nav = rememberNavController()
                openCard?.let { id -> LaunchedEffect(id) { nav.navigate("card/$id"); openCard = null } }
                fun goScan() { if (!nav.popBackStack("scan", inclusive = false)) nav.navigate("scan") }
                fun goTab(route: String) {
                    nav.navigate(route) { popUpTo(nav.graph.startDestinationId) { saveState = true }; launchSingleTop = true; restoreState = true }
                }
                // Opens on the camera by default: the fastest path when someone is handing you a card.
                NavHost(navController = nav, startDestination = if (app.settings.startOnCamera) "scan" else "home") {
                    composable("home") {
                        // Gentle reminder while cloud sync is off: after 10 cards, then about monthly.
                        var remind by remember { mutableStateOf(0) }
                        LaunchedEffect(Unit) { val n = repo.getAll().size; if (app.cloudSync.shouldRemind(n)) remind = n }
                        if (remind > 0) AlertDialog(
                            onDismissRequest = { app.cloudSync.reminded(false); remind = 0 },
                            text = { Text(stringResource(R.string.sync_reminder, remind)) },
                            confirmButton = { TextButton(onClick = { app.cloudSync.reminded(false); remind = 0; nav.navigate("settings") }) { Text(stringResource(R.string.sync_turn_on)) } },
                            dismissButton = {
                                Row {
                                    TextButton(onClick = { app.cloudSync.reminded(true); remind = 0 }) { Text(stringResource(R.string.sync_dont_ask)) }
                                    TextButton(onClick = { app.cloudSync.reminded(false); remind = 0 }) { Text(stringResource(R.string.not_now)) }
                                }
                            },
                        )
                        WithBottomBar("home", onHome = { goTab("home") }, onScan = ::goScan, onCards = { goTab("list") }) { pad ->
                            HomeScreen(
                                repo = repo, settings = app.settings, monetization = app.monetization,
                                onScan = ::goScan,
                                onOpen = { id -> nav.navigate("card/$id") },
                                onOpenCards = { favs ->
                                    app.settings.updateListFilter(app.settings.listFilter.copy(favoritesOnly = favs))
                                    goTab("list")
                                },
                                onSettings = { nav.navigate("settings") },
                                onPlans = { nav.navigate("plans") },
                                onMyCard = { nav.navigate("mycard") },
                                contentPadding = pad,
                            )
                        }
                    }
                    composable("scan") {
                        ScanScreen(
                            repo = repo,
                            settings = app.settings,
                            monetization = app.monetization,
                            onOpenList = { goTab("home") },
                            onSaved = { id -> nav.navigate("card/$id") },
                            onCardLanguages = { nav.navigate("settings/scripts") },
                            onPlans = { nav.navigate("plans") },
                        )
                    }
                    composable("list") {
                        WithBottomBar("list", onHome = { goTab("home") }, onScan = ::goScan, onCards = { goTab("list") }) { pad ->
                            DashboardScreen(
                                repo = repo,
                                columns = app.columns,
                                settings = app.settings,
                                monetization = app.monetization,
                                onSettings = { nav.navigate("settings") },
                                onPlans = { nav.navigate("plans") },
                                onScan = ::goScan,
                                onOpen = { id -> nav.navigate("card/$id") },
                                onColumns = { nav.navigate("columns") },
                                bottomPadding = pad,
                            )
                        }
                    }
                    composable("mycard") {
                        MyCardScreen(store = app.myCard, onBack = { if (!nav.popBackStack()) goTab("home") })
                    }
                    composable("settings/scripts") {
                        SettingsScreen(
                            settings = app.settings, myCard = app.myCard, monetization = app.monetization,
                            onPlans = { nav.navigate("plans") },
                            onInfo = { page -> nav.navigate("info/${page.name}") },
                            onBack = { nav.popBackStack() },
                            onPricing = { nav.navigate("pricing") },
                            repo = repo, columns = app.columns, cloudSync = app.cloudSync,
                            openDialog = "scripts",
                        )
                    }
                    composable("settings") {
                        SettingsScreen(
                            settings = app.settings, myCard = app.myCard, monetization = app.monetization,
                            onPlans = { nav.navigate("plans") },
                            onInfo = { page -> nav.navigate("info/${page.name}") },
                            onBack = { nav.popBackStack() },
                            onPricing = { nav.navigate("pricing") },
                            ai = app.ai,
                            onAiPack = { nav.navigate("aipack") },
                            repo = repo,
                            columns = app.columns,
                            cloudSync = app.cloudSync,
                        )
                    }
                    composable("plans") {
                        PlansScreen(
                            monetization = app.monetization, onBack = { nav.popBackStack() },
                            onAiPack = if (app.ai.available) ({ nav.navigate("aipack") }) else null,
                        )
                    }
                    composable("pricing") {
                        PricingScreen(monetization = app.monetization, onBack = { nav.popBackStack() }, onPlans = { nav.navigate("plans") })
                    }
                    composable("aipack") {
                        AiPackScreen(ai = app.ai, billing = app.monetization.billing, onBack = { nav.popBackStack() })
                    }
                    composable("info/{page}") {
                        val page = InfoPage.entries.firstOrNull { p -> p.name == it.arguments?.getString("page") } ?: InfoPage.About
                        InfoScreen(page = page, onBack = { nav.popBackStack() })
                    }
                    composable("columns") {
                        ColumnsScreen(prefs = app.columns, repo = repo, onBack = { nav.popBackStack() })
                    }
                    composable("card/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                        CardDetailScreen(
                            repo = repo,
                            id = it.arguments!!.getLong("id"),
                            phoneRegion = app.settings.phoneRegion,
                            fullShare = app.monetization.unlimited,
                            onBack = { if (!nav.popBackStack()) goTab("home") },
                            onScanNext = ::goScan,
                            ai = app.ai,
                            userBusiness = app.settings.userBusiness,
                            onAiPack = { nav.navigate("aipack") },
                        )
                    }
                }
            }
        }
    }
}

/** Bottom bar: Home · big camera button · Cards. */
@Composable
fun WithBottomBar(
    current: String,
    onHome: () -> Unit,
    onScan: () -> Unit,
    onCards: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        bottomBar = {
            Box {
                NavigationBar(tonalElevation = 6.dp) {
                    NavigationBarItem(
                        selected = current == "home", onClick = onHome,
                        icon = { Icon(Icons.Filled.Home, null) }, label = { Text(stringResource(R.string.nav_home)) },
                    )
                    Spacer(Modifier.weight(1f))
                    NavigationBarItem(
                        selected = current == "list", onClick = onCards,
                        icon = { Icon(Icons.Filled.Contacts, null) }, label = { Text(stringResource(R.string.nav_cards)) },
                    )
                }
                FloatingActionButton(
                    onClick = onScan,
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = (-22).dp).size(68.dp),
                ) { Icon(Icons.Filled.PhotoCamera, stringResource(R.string.scan), Modifier.size(30.dp)) }
            }
        },
    ) { pad -> content(pad) }
}

