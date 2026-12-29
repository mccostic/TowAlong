package com.towalong.app

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.WindowInsets
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.towalong.app.feature.account.AccountScreen
import com.towalong.app.feature.drive.DriveScreen
import com.towalong.app.feature.jobs.JobDetailScreen
import com.towalong.app.feature.jobs.JobsScreen
import com.towalong.app.feature.request.RequestScreen
import kotlinx.serialization.Serializable

@Serializable internal data object RequestRoute
@Serializable internal data object JobsRoute
@Serializable internal data object DriveRoute
@Serializable internal data object AccountRoute
@Serializable internal data class JobRoute(val jobId: String)

private class Tab(val route: Any, val label: String, val icon: String)

private val tabs = listOf(
    Tab(RequestRoute, "Request", "📍"),
    Tab(JobsRoute, "Jobs", "📋"),
    Tab(DriveRoute, "Drive", "🚚"),
    Tab(AccountRoute, "Account", "👤"),
)

@Composable
internal fun MainScaffold() {
    val navigation = rememberNavController()
    val current by navigation.currentBackStackEntryAsState()
    val openJob: (String) -> Unit = { navigation.navigate(JobRoute(it)) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current?.destination?.hasRoute(tab.route::class) == true,
                        onClick = {
                            navigation.navigate(tab.route) {
                                popUpTo(navigation.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Text(tab.icon) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navigation, startDestination = RequestRoute, modifier = Modifier.padding(padding)) {
            composable<RequestRoute> { RequestScreen(onOpenJob = openJob) }
            composable<JobsRoute> { JobsScreen(onOpenJob = openJob) }
            composable<DriveRoute> { DriveScreen(onOpenJob = openJob) }
            composable<AccountRoute> { AccountScreen() }
            composable<JobRoute> { entry ->
                JobDetailScreen(entry.toRoute<JobRoute>().jobId, onBack = { navigation.popBackStack() })
            }
        }
    }
}
