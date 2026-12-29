package com.towalong.app.feature.auth

import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.ErrorText
import com.towalong.app.designsystem.Field
import com.towalong.app.designsystem.Hint
import com.towalong.app.designsystem.PrimaryButton
import com.towalong.app.designsystem.Screen
import com.towalong.app.designsystem.Title
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AuthScreen(demoMode: Boolean, viewModel: AuthViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AuthContent(state, demoMode, viewModel::onIntent)
}

@Composable
internal fun AuthContent(state: AuthState, demoMode: Boolean, onIntent: (AuthIntent) -> Unit) {
    Screen {
        Title("TowAlong")
        Hint("Tows from trucks already heading your way.")
        if (demoMode) Hint("Demo mode: any email and any 6 digits will sign you in. Nothing is saved.")
        if (!state.codeSent) {
            Field(state.email, { onIntent(AuthIntent.EmailChanged(it)) }, "Email", keyboard = KeyboardType.Email)
            PrimaryButton("Email me a code", { onIntent(AuthIntent.Submit) }, busy = state.busy)
        } else {
            Hint("Enter the code sent to ${state.email}.")
            Field(state.code, { onIntent(AuthIntent.CodeChanged(it)) }, "Code", keyboard = KeyboardType.Number)
            PrimaryButton("Sign in", { onIntent(AuthIntent.Submit) }, busy = state.busy)
            TextButton({ onIntent(AuthIntent.ChangeEmail) }) { Text("Use a different email") }
        }
        ErrorText(state.error)
    }
}
