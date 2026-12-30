package com.towalong.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.towalong.app.designsystem.components.BottomBarItem
import com.towalong.app.designsystem.components.TowAlongBottomBar
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.gallery.DesignSystemGallery
import com.towalong.app.feature.account.AccountScreen
import com.towalong.app.feature.settings.SettingsScreen
import com.towalong.app.feature.drive.DriveScreen
import com.towalong.app.feature.jobs.JobDetailScreen
import com.towalong.app.feature.jobs.JobsScreen
import com.towalong.app.feature.request.RequestScreen
import kotlinx.serialization.Serializable

@Serializable internal data object RequestRoute
@Serializable internal data object JobsRoute
@Serializable internal data object DriveRoute
@Serializable internal data object SettingsRoute
@Serializable internal data object AccountRoute
@Serializable internal data object GalleryRoute
@Serializable internal data class JobRoute(val jobId: String)

private class Tab(val route: Any, val item: BottomBarItem)

private val jobs = Tab(JobsRoute, BottomBarItem("Jobs", TowAlongIcons.List))
private val account = Tab(AccountRoute, BottomBarItem("Account", TowAlongIcons.Person))
private val customerTabs = listOf(Tab(RequestRoute, BottomBarItem("Request", TowAlongIcons.Pin)), jobs, account)
private val companyTabs = listOf(
    Tab(DriveRoute, BottomBarItem("Drive", TowAlongIcons.Truck)),
    jobs,
    Tab(SettingsRoute, BottomBarItem("Settings", TowAlongIcons.Settings)),
    account,
)

@Composable
internal fun MainScaffold(isCompany: Boolean) {
    val tabs = if (isCompany) companyTabs else customerTabs
    val navigation = rememberNavController()
    val current by navigation.currentBackStackEntryAsState()
    val openJob: (String) -> Unit = { navigation.navigate(JobRoute(it)) }

    TowAlongScaffold(
        bottomBar = {
            TowAlongBottomBar(
                items = tabs.map { it.item },
                selectedIndex = tabs.indexOfFirst { current?.destination?.hasRoute(it.route::class) == true },
                onSelect = { index ->
                    navigation.navigate(tabs[index].route) {
                        popUpTo(navigation.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        },
    ) {
        NavHost(navigation, startDestination = tabs.first().route) {
            composable<RequestRoute> { RequestScreen(onOpenJob = openJob) }
            composable<JobsRoute> { JobsScreen(isCompany, onOpenJob = openJob) }
            composable<DriveRoute> { DriveScreen() }
            composable<SettingsRoute> { SettingsScreen() }
            composable<AccountRoute> {
                // The component gallery is a development aid, so only demo builds link to it.
                AccountScreen(
                    onOpenGallery = if (demoMode) ({ navigation.navigate(GalleryRoute) }) else null,
                )
            }
            composable<JobRoute> { entry ->
                JobDetailScreen(entry.toRoute<JobRoute>().jobId, onBack = { navigation.popBackStack() })
            }
            composable<GalleryRoute> { DesignSystemGallery(onBack = { navigation.popBackStack() }) }
        }
    }
}
