package com.towalong.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.towalong.app.feature.drive.DriveScreen
import com.towalong.app.feature.jobs.JobDetailScreen
import com.towalong.app.feature.jobs.JobsScreen
import com.towalong.app.feature.request.RequestScreen
import kotlinx.serialization.Serializable

@Serializable internal data object RequestRoute
@Serializable internal data object JobsRoute
@Serializable internal data object DriveRoute
@Serializable internal data object AccountRoute
@Serializable internal data object GalleryRoute
@Serializable internal data object RegisterRoute
@Serializable internal data class JobRoute(val jobId: String)

private class Tab(val route: Any, val item: BottomBarItem)

private val jobs = Tab(JobsRoute, BottomBarItem("Jobs", TowAlongIcons.List))
private val account = Tab(AccountRoute, BottomBarItem("Account", TowAlongIcons.Person))
private val customerTabs = listOf(Tab(RequestRoute, BottomBarItem("Request", TowAlongIcons.Pin)), jobs, account)
private val companyTabs = listOf(Tab(DriveRoute, BottomBarItem("Drive", TowAlongIcons.Truck)), jobs, account)

@Composable
internal fun MainScaffold(isCompany: Boolean, startRegistration: Boolean) {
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
            composable<DriveRoute> { DriveScreen(onOpenJob = openJob) }
            composable<AccountRoute> {
                // The component gallery is a development aid, so only demo builds link to it.
                AccountScreen(
                    isCompany = isCompany,
                    onRegisterCompany = if (isCompany) null else ({ navigation.navigate(RegisterRoute) }),
                    onOpenGallery = if (demoMode) ({ navigation.navigate(GalleryRoute) }) else null,
                )
            }
            composable<JobRoute> { entry ->
                JobDetailScreen(entry.toRoute<JobRoute>().jobId, onBack = { navigation.popBackStack() })
            }
            // The same screen as Drive: it shows the application until the company exists.
            composable<RegisterRoute> { DriveScreen(onOpenJob = openJob, onBack = { navigation.popBackStack() }) }
            composable<GalleryRoute> { DesignSystemGallery(onBack = { navigation.popBackStack() }) }
        }
    }

    // After the NavHost, so the graph exists. Saved, so it happens once.
    var registrationShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (startRegistration && !isCompany && !registrationShown) {
            registrationShown = true
            navigation.navigate(RegisterRoute)
        }
    }
}
