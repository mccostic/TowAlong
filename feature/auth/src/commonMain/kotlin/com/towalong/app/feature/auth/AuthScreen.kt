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
import com.towalong.app.designsystem.components.TowAlongPasswordField
import com.towalong.app.designsystem.components.TowAlongSegmentedControl
import com.towalong.app.designsystem.components.Tone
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
    val creating = state.mode == AuthMode.CREATE_ACCOUNT
    TowAlongScaffold {
        TowAlongScreen {
            TowAlongText("TowAlong", role = TextRole.Display, color = TowAlong.colors.primary)
            TowAlongText("Tows from trucks already heading your way.", muted = true)
            if (demoMode) {
                TowAlongAlert("Any email and a 6-character password will sign you in. Nothing is saved.", title = "Demo mode")
            }
            TowAlongSegmentedControl(
                AuthMode.entries, state.mode,
                { if (it == AuthMode.SIGN_IN) "Sign in" else "Create account" },
                { onIntent(AuthIntent.ModeChanged(it)) },
            )
            TowAlongTextField(state.email, { onIntent(AuthIntent.EmailChanged(it)) }, "Email", keyboardType = KeyboardType.Email)
            TowAlongPasswordField(state.password, { onIntent(AuthIntent.PasswordChanged(it)) }, "Password")
            if (creating) TowAlongText("At least 6 characters.", role = TextRole.BodySmall, muted = true)
            TowAlongButton(
                if (creating) "Create my account" else "Log in", { onIntent(AuthIntent.Submit) }, Modifier.fillMaxWidth(),
                loading = state.busy, enabled = state.canSubmit,
            )
            if (!creating) {
                TowAlongButton("Forgot password?", { onIntent(AuthIntent.ResetPassword) }, variant = ButtonVariant.Ghost)
            }
            if (state.resetSent) {
                TowAlongAlert("If that email has an account, a reset link is on its way.", tone = Tone.Success)
            }
            AppErrorAlert(state.error)
        }
    }
}
