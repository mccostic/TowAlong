package com.towalong.app

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongSkeletonField
import com.towalong.app.designsystem.components.TowAlongSkeletonCircle
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TextRole
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.patterns.AppErrorAlert
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.theme.TowAlongTheme
import com.towalong.app.feature.account.AccountScreen
import com.towalong.app.feature.auth.AuthScreen
import com.towalong.app.maps.rememberMapboxToken
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun App() {
    initKoin(rememberFirebaseStarted(), rememberMapboxToken(), rememberIsDebugBuild())
    TowAlongTheme {
        Box(Modifier.fillMaxSize().background(TowAlong.colors.background).safeDrawingPadding()) {
            Root()
        }
    }
}

@Composable
private fun Root(viewModel: RootViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        RootState.Loading -> StartSkeleton()
        RootState.SignedOut -> FreshViewModels("signed-out") { AuthScreen(demoMode) }
        is RootState.NeedsProfile -> FreshViewModels("setup-${current.userId}") { AccountScreen(isSetUp = false) }
        is RootState.Ready -> FreshViewModels("home-${current.userId}-${current.isCompany}") {
            if (!demoMode) AskForNotifications()
            MainScaffold(current.isCompany)
        }
        is RootState.Unavailable -> TowAlongScreen {
            AppErrorAlert(current.error)
            // Never strand someone signed in to an account the app cannot load.
            TowAlongButton("Sign out", viewModel::signOut, variant = ButtonVariant.Outline)
        }
    }
}

/** The outline of a home screen, while the session and profile are read: a title, a form, the tab bar. */
@Composable
private fun StartSkeleton() {
    TowAlongScaffold(
        topBar = {
            TowAlongLoading(Modifier.padding(TowAlong.spacing.lg)) { TowAlongSkeletonText(0.4f, TextRole.Title) }
            TowAlongDivider()
        },
        bottomBar = {
            TowAlongDivider()
            Row(Modifier.fillMaxWidth().padding(TowAlong.spacing.md), Arrangement.SpaceEvenly) {
                repeat(3) { TowAlongSkeletonCircle(32.dp) }
            }
        },
    ) {
        TowAlongScreen {
            TowAlongLoading {
                TowAlongSkeletonField()
                TowAlongSkeletonField()
                TowAlongSkeletonText(0.3f, TextRole.Subtitle)
                TowAlongSkeletonField()
                TowAlongSkeletonButton()
            }
        }
    }
}

/** Screen state belongs to one account: it is thrown away on sign-out, but survives rotation. */
@Composable
private fun FreshViewModels(id: String, content: @Composable () -> Unit) {
    key(id) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner(), content)
    }
}

/** Starts Firebase if the app is configured for it, and says whether it is. */
@Composable
internal expect fun rememberFirebaseStarted(): Boolean

/** Whether this build may log its network traffic. */
@Composable
internal expect fun rememberIsDebugBuild(): Boolean

/** Asks once, after sign-in, when there is something to be told about. */
@Composable
internal expect fun AskForNotifications()
