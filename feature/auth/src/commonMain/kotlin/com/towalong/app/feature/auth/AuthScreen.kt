package com.towalong.app.feature.auth

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongCodeField
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.patterns.AppErrorAlert
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.theme.TowAlong
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AuthScreen(demoMode: Boolean, viewModel: AuthViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AuthContent(state, demoMode, viewModel::onIntent)
}

@Composable
internal fun AuthContent(state: AuthState, demoMode: Boolean, onIntent: (AuthIntent) -> Unit) {
    TowAlongScaffold {
        TowAlongScreen {
            TowAlongText("TowAlong", role = TextRole.Display, color = TowAlong.colors.primary)
            TowAlongText("Tows from trucks already heading your way.", muted = true)
            if (demoMode) TowAlongAlert("Any email and any 6 digits will sign you in. Nothing is saved.", title = "Demo mode")
            if (!state.codeSent) {
                TowAlongTextField(state.email, { onIntent(AuthIntent.EmailChanged(it)) }, "Email", keyboardType = KeyboardType.Email)
                TowAlongButton("Email me a code", { onIntent(AuthIntent.Submit) }, Modifier.fillMaxWidth(), loading = state.busy)
            } else {
                TowAlongText("Enter the code sent to ${state.email}.", muted = true)
                TowAlongCodeField(state.code, { onIntent(AuthIntent.CodeChanged(it)) }, "Code")
                TowAlongButton("Sign in", { onIntent(AuthIntent.Submit) }, Modifier.fillMaxWidth(), loading = state.busy)
                TowAlongButton("Use a different email", { onIntent(AuthIntent.ChangeEmail) }, variant = ButtonVariant.Ghost)
            }
            AppErrorAlert(state.error)
        }
    }
}
