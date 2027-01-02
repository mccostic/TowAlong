package com.towalong.app

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.towalong.app.feature.jobs.BookingRequests
import com.towalong.app.feature.jobs.HistoryScreen
import com.towalong.app.feature.jobs.JobDetailScreen
import com.towalong.app.feature.jobs.JobsScreen
import com.towalong.app.feature.jobs.RatePrompt
import com.towalong.app.feature.request.RequestScreen
import com.towalong.app.feature.settings.SettingsScreen
import com.towalong.app.inspector.NetworkInspector
import com.towalong.app.maps.ShareTruckLocation
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

@Serializable internal data object RequestRoute

@Serializable internal data object JobsRoute

@Serializable internal data object DriveRoute

@Serializable internal data object SettingsRoute

@Serializable internal data object AccountRoute

@Serializable internal data object GalleryRoute

@Serializable internal data object HistoryRoute

@Serializable internal data class JobRoute(val jobId: String)

@Serializable internal data class RequestAgainRoute(val jobId: String)

private class Tab(val route: Any, val label: StringResource, val icon: @Composable () -> ImageVector)

private val jobs = Tab(JobsRoute, Res.string.tab_jobs, { TowAlongIcons.List })
private val settings = Tab(SettingsRoute, Res.string.tab_settings, { TowAlongIcons.Settings })
private val account = Tab(AccountRoute, Res.string.tab_account, { TowAlongIcons.Person })
private val customerTabs = listOf(Tab(RequestRoute, Res.string.tab_request, { TowAlongIcons.Pin }), jobs, settings, account)
private val companyTabs = listOf(Tab(DriveRoute, Res.string.tab_drive, { TowAlongIcons.Truck }), jobs, settings, account)

@Composable
internal fun MainScaffold(isCompany: Boolean) {
    val tabs = if (isCompany) companyTabs else customerTabs
    val navigation = rememberNavController()
    val current by navigation.currentBackStackEntryAsState()
    val openJob: (String) -> Unit = { navigation.navigate(JobRoute(it)) }

    // Wherever the driver is in the app, the customer of a job under way can follow the truck.
    if (isCompany) ShareTruckLocation()

    TowAlongScaffold(
        bottomBar = {
            TowAlongBottomBar(
                items = tabs.map { BottomBarItem(stringResource(it.label), it.icon()) },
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
        // Screens swap at once. A native map can't be faded with the rest of a screen, so a fade showed it through.
        NavHost(
            navigation,
            startDestination = tabs.first().route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
        ) {
            composable<RequestRoute> { RequestScreen(onOpenJob = openJob) }
            composable<JobsRoute> { JobsScreen(isCompany, onOpenJob = openJob) }
            composable<DriveRoute> { DriveScreen(bookings = { BookingRequests(openJob) }) }
            composable<SettingsRoute> {
                // Debug builds only: see core:inspector.
                val inspector: (@Composable () -> Unit)? = if (rememberIsDebugBuild()) ({ NetworkInspector() }) else null
                SettingsScreen(isCompany, rememberBuildLabel(), inspector)
            }
            composable<AccountRoute> {
                // The component gallery is a development aid, so only demo builds link to it.
                AccountScreen(
                    onOpenGallery = if (demoMode) ({ navigation.navigate(GalleryRoute) }) else null,
                    onOpenHistory = { navigation.navigate(HistoryRoute) },
                )
            }
            composable<HistoryRoute> { HistoryScreen(isCompany, onBack = { navigation.popBackStack() }, onOpenJob = openJob) }
            composable<JobRoute> { entry ->
                JobDetailScreen(
                    entry.toRoute<JobRoute>().jobId,
                    onBack = { navigation.popBackStack() },
                    onRequestAgain = { navigation.navigate(RequestAgainRoute(it)) },
                    onOpenJob = openJob,
                    // All the way back to the Request tab, leaving the old jobs behind.
                    onNewRequest = {
                        navigation.navigate(RequestRoute) {
                            popUpTo(navigation.graph.findStartDestination().id)
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable<RequestAgainRoute> { entry ->
                RequestScreen(
                    // The new job takes this form's place, so that back doesn't return to it emptied.
                    onOpenJob = { navigation.navigate(JobRoute(it)) { popUpTo<RequestAgainRoute> { inclusive = true } } },
                    repeatJobId = entry.toRoute<RequestAgainRoute>().jobId,
                    onLeave = { navigation.popBackStack() },
                )
            }
            composable<GalleryRoute> { DesignSystemGallery(onBack = { navigation.popBackStack() }) }
        }
    }

    // Asked wherever the customer is when their vehicle is dropped off.
    if (!isCompany) RatePrompt(openJob)

    // Below the NavHost, which has by now given the controller its graph.
    val pressed by NotificationTaps.jobId.collectAsStateWithLifecycle()
    LaunchedEffect(pressed) {
        pressed?.let {
            navigation.navigate(JobRoute(it)) { launchSingleTop = true }
            NotificationTaps.done()
        }
    }
}
