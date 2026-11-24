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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as MaxilityApp).repository
        setContent {
            AppTheme {
                val nav = rememberNavController()
                // Opens straight on the camera: the fastest path when someone is handing you a card.
                NavHost(navController = nav, startDestination = "scan") {
                    composable("scan") {
                        ScanScreen(
                            repo = repo,
                            onOpenList = { nav.navigate("list") { launchSingleTop = true } },
                            onSaved = { id -> nav.navigate("card/$id") },
                        )
                    }
                    composable("list") {
                        CardListScreen(
                            repo = repo,
                            onScan = { nav.popBackStack("scan", inclusive = false) },
                            onOpen = { id -> nav.navigate("card/$id") },
                        )
                    }
                    composable("card/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                        CardDetailScreen(
                            repo = repo,
                            id = it.arguments!!.getLong("id"),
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
