package com.towalong.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.compose.runtime.CompositionLocalProvider
import com.towalong.app.designsystem.Screen
import com.towalong.app.designsystem.TowAlongTheme
import com.towalong.app.designsystem.ErrorText
import com.towalong.app.feature.account.AccountScreen
import com.towalong.app.feature.auth.AuthScreen
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun App() {
    initKoin()
    TowAlongTheme {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding()) {
                Root()
            }
        }
    }
}

@Composable
private fun Root(viewModel: RootViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        RootState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        RootState.SignedOut -> FreshViewModels("signed-out") { AuthScreen(demoMode) }
        is RootState.NeedsContact -> FreshViewModels("contact-${current.userId}") { AccountScreen() }
        is RootState.Ready -> FreshViewModels("home-${current.userId}") { MainScaffold() }
        is RootState.Unavailable -> Screen { ErrorText(current.error) }
    }
}

/** Screen state belongs to one account: it is thrown away on sign-out, but survives rotation. */
@Composable
private fun FreshViewModels(id: String, content: @Composable () -> Unit) {
    key(id) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner(), content)
    }
}
