package com.towalong.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.towalong.app.data.LanguageSettings
import com.towalong.app.designsystem.ProvideAppLanguage
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongEmptyState
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonCircle
import com.towalong.app.designsystem.components.TowAlongSkeletonField
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.patterns.message
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.theme.TowAlongTheme
import com.towalong.app.feature.account.AccountScreen
import com.towalong.app.feature.auth.AuthScreen
import com.towalong.app.feature.auth.OnboardingScreen
import com.towalong.app.maps.rememberMapsConfig
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

@Composable
fun App() {
    initKoin(rememberFirebaseStarted(), rememberMapsConfig(), rememberIsDebugBuild(), rememberDeviceStore())
    val language by koinInject<LanguageSettings>().language.collectAsStateWithLifecycle()
    ProvideAppLanguage(language?.tag) {
        TowAlongTheme {
            // Not inset here: the onboarding draws behind the system bars.
            Box(Modifier.fillMaxSize().background(TowAlong.colors.background)) {
                Root()
                // Once per launch: turning the phone doesn't bring it back.
                var splashed by rememberSaveable { mutableStateOf(false) }
                if (!splashed) SplashScreen { splashed = true }
            }
        }
    }
}

@Composable
private fun Root(viewModel: RootViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val welcome = rememberWelcome()
    val current = state
    if (current != RootState.Loading && current != RootState.SignedOut) {
        LaunchedEffect(Unit) { welcome.isOver = true }
    }
    if (current == RootState.SignedOut) {
        FreshViewModels("signed-out") { SignedOut(welcome) }
    } else {
        Inset { SignedInOrStarting(current, viewModel) }
    }
}

@Composable
private fun Inset(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding()) { content() }
}

/** The onboarding first, for someone new to this device; after that, straight to sign-in. */
@Composable
private fun SignedOut(welcome: Welcome) {
    if (remember { welcome.isOver }) {
        Inset { AuthScreen(demoMode) }
        return
    }
    val navigation = rememberNavController()
    NavHost(navigation, startDestination = "welcome") {
        composable("welcome") {
            val signIn = { navigation.navigate("auth") { launchSingleTop = true } }
            OnboardingScreen(onJoin = signIn, onSignIn = signIn)
        }
        composable("auth") { Inset { AuthScreen(demoMode) } }
    }
}

@Composable
private fun SignedInOrStarting(current: RootState, viewModel: RootViewModel) {
    when (current) {
        RootState.Loading -> StartSkeleton()

        RootState.SignedOut -> Unit

        is RootState.NeedsProfile -> FreshViewModels("setup-${current.userId}") { AccountScreen(isSetUp = false) }

        is RootState.Ready -> FreshViewModels("home-${current.userId}-${current.isCompany}") {
            if (!demoMode) AskForNotifications()
            MainScaffold(current.isCompany)
        }

        is RootState.Suspended -> TowAlongScreen(
            actions = {
                TowAlongButton(stringResource(Res.string.sign_out), viewModel::signOut, Modifier.fillMaxWidth(), size = ButtonSize.Large)
            },
        ) {
            TowAlongEmptyState(
                TowAlongIcons.Info,
                stringResource(Res.string.suspended_title),
                stringResource(Res.string.suspended_body),
            )
        }

        is RootState.Unavailable -> TowAlongScreen {
            // All there is to show, so it stays on the page.
            TowAlongAlert(current.error.message(), tone = Tone.Danger)
            // Never strand someone signed in to an account the app cannot load.
            TowAlongButton(stringResource(Res.string.sign_out), viewModel::signOut, variant = ButtonVariant.Outline)
        }
    }
}

/** How long to wait on the account before saying that something may be wrong. */
private val SLOW_START = 8.seconds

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
            // Loading carries on underneath, and finishes by itself once there is a connection.
            var slow by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(SLOW_START)
                slow = true
            }
            if (slow) TowAlongAlert(stringResource(Res.string.slow_start), tone = Tone.Warning)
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
