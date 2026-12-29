package com.vibegram.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ThemeMode
import com.example.ui.VeloViewModel
import com.vibegram.app.ui.navigation.VibeGramNavHost
import com.vibegram.app.ui.navigation.VibeGramRoute
import com.vibegram.app.ui.theme.VibeGramTheme

/**
 * Alternative `com.vibegram.app` Activity hosting `VibeGramNavHost` and triggering an initial
 * non-blocking hybrid Supabase -> Room sync when credentials are configured.
 *
 * The repository's existing launcher activity (`com.example.MainActivity`) remains registered
 * in `AndroidManifest.xml` so all existing screens (Stories, Messages, Notifications, Admin,
 * Auth) and tests continue to operate unchanged.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: VeloViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route ?: VibeGramRoute.HOME.route

            val useDarkTheme = when (state.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            // Perform non-blocking remote sync into Room if Supabase keys are configured.
            LaunchedEffect(Unit) {
                val app = application as? VibeGramApp ?: return@LaunchedEffect
                if (app.isSupabaseConfigured) {
                    app.feedAndReelsRepository.syncAll()
                }
            }

            VibeGramTheme(darkTheme = useDarkTheme) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar {
                            VibeGramRoute.entries.forEach { tab ->
                                val icon = when (tab) {
                                    VibeGramRoute.HOME -> Icons.Outlined.Home
                                    VibeGramRoute.EXPLORE -> Icons.Outlined.Explore
                                    VibeGramRoute.CREATE -> Icons.Outlined.AddBox
                                    VibeGramRoute.REELS -> Icons.Outlined.Movie
                                    VibeGramRoute.PROFILE -> Icons.Outlined.Person
                                }
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(VibeGramRoute.HOME.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    VibeGramNavHost(
                        state = state,
                        viewModel = viewModel,
                        isBusy = isBusy,
                        navController = navController,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}
