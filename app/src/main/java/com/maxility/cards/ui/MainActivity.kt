package com.maxility.cards.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.maxility.cards.MaxilityApp

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        // Purchases may have changed (bought, expired, refunded) and a new month may have started.
        (application as MaxilityApp).monetization.apply { billing?.refresh(); quota.refresh() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MaxilityApp
        val repo = app.repository
        setContent {
            AppTheme {
                val nav = rememberNavController()
                // Opens straight on the camera: the fastest path when someone is handing you a card.
                NavHost(navController = nav, startDestination = "scan") {
                    composable("scan") {
                        ScanScreen(
                            repo = repo,
                            settings = app.settings,
                            monetization = app.monetization,
                            onOpenList = { nav.navigate("list") { launchSingleTop = true } },
                            onSaved = { id -> nav.navigate("card/$id") },
                        )
                    }
                    composable("list") {
                        DashboardScreen(
                            repo = repo,
                            columns = app.columns,
                            settings = app.settings,
                            monetization = app.monetization,
                            onSettings = { nav.navigate("settings") },
                            onScan = { nav.popBackStack("scan", inclusive = false) },
                            onOpen = { id -> nav.navigate("card/$id") },
                            onColumns = { nav.navigate("columns") },
                        )
                    }
                    composable("settings") {
                        SettingsScreen(settings = app.settings, onBack = { nav.popBackStack() })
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
                            onBack = { nav.popBackStack() },
                            onScanNext = { nav.popBackStack("scan", inclusive = false) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val brand = Color(0xFF1E5BD8)
    val scheme = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFF9DB7FF), secondary = Color(0xFF9DB7FF))
    } else {
        lightColorScheme(primary = brand, secondary = brand)
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
