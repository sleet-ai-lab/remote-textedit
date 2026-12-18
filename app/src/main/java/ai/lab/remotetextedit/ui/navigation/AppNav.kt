package ai.lab.remotetextedit.ui.navigation

import ai.lab.remotetextedit.screens.browser.BrowserScreen
import ai.lab.remotetextedit.screens.connections.ConnectionEditScreen
import ai.lab.remotetextedit.screens.editor.EditorScreen
import ai.lab.remotetextedit.screens.keys.KeyDetailScreen
import ai.lab.remotetextedit.screens.keys.KeysScreen
import ai.lab.remotetextedit.screens.servers.ServersScreen
import ai.lab.remotetextedit.screens.stars.StarsScreen
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

/**
 * The app's navigation.
 *
 * Three tabs sit along the bottom and every other screen is pushed on top
 * of them.
 */
@Composable
fun AppNav(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val topLevel = TopLevelDestination.entries.firstOrNull { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (topLevel != null) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = destination == topLevel,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon(selected = destination == topLevel),
                                    contentDescription = null,
                                )
                            },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.SERVERS,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            composable(Routes.SERVERS) { ServersScreen(navController) }
            composable(Routes.KEYS) { KeysScreen(navController) }
            composable(Routes.STARS) { StarsScreen(navController) }

            composable(Routes.CONNECTION_NEW) {
                ConnectionEditScreen(navController = navController, profileId = null)
            }
            composable(Routes.CONNECTION_EDIT) { entry ->
                ConnectionEditScreen(
                    navController = navController,
                    profileId = entry.arguments?.getString("profileId"),
                )
            }
            composable(Routes.KEY_DETAIL) { entry ->
                KeyDetailScreen(
                    keyId = entry.arguments?.getString("keyId").orEmpty(),
                    navController = navController,
                )
            }
            composable(Routes.BROWSER) { entry ->
                BrowserScreen(
                    profileId = entry.arguments?.getString("profileId").orEmpty(),
                    path = entry.arguments?.getString("path") ?: "~",
                    navController = navController,
                )
            }
            composable(Routes.EDITOR) { entry ->
                EditorScreen(
                    profileId = entry.arguments?.getString("profileId").orEmpty(),
                    path = entry.arguments?.getString("path").orEmpty(),
                    navController = navController,
                )
            }
        }
    }
}

/** The glyph for a tab, which changes when the tab is the one being shown. */
private fun TopLevelDestination.icon(selected: Boolean): ImageVector = when (this) {
    TopLevelDestination.SERVERS -> if (selected) Icons.Filled.Dns else Icons.Outlined.Dns
    TopLevelDestination.KEYS -> if (selected) Icons.Filled.Key else Icons.Outlined.Key
    TopLevelDestination.STARS -> if (selected) Icons.Filled.Star else Icons.Outlined.StarOutline
}
