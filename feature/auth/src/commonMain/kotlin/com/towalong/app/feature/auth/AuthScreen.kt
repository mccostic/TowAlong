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
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.theme.TowAlong
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

@Composable
fun AuthScreen(demoMode: Boolean, viewModel: AuthViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AuthContent(state, demoMode, viewModel::onIntent)
}

@Composable
internal fun AuthContent(state: AuthState, demoMode: Boolean, onIntent: (AuthIntent) -> Unit) {
    val sentTo = state.sentTo
    TowAlongScaffold {
        TowAlongScreen(
            actions = {
                AppErrorBanner(state.error)
                if (sentTo == null) PhoneActions(state, onIntent) else CodeActions(state, onIntent)
            },
        ) {
            TowAlongText("TowAlong", role = TextRole.Display, color = TowAlong.colors.primary)
            TowAlongText(stringResource(Res.string.app_tagline), muted = true)
            if (demoMode) {
                TowAlongAlert(stringResource(Res.string.demo_body), title = stringResource(Res.string.demo_title))
            }
            if (sentTo == null) PhoneStep(state, onIntent) else CodeStep(state, sentTo, onIntent)
        }
    }
}

@Composable
private fun PhoneStep(state: AuthState, onIntent: (AuthIntent) -> Unit) {
    TowAlongTextField(
        state.phone,
        { onIntent(AuthIntent.PhoneChanged(it)) },
        stringResource(Res.string.phone_number),
        leadingIcon = TowAlongIcons.Phone,
        keyboardType = KeyboardType.Phone,
        helper = stringResource(Res.string.phone_helper),
    )
}

@Composable
private fun PhoneActions(state: AuthState, onIntent: (AuthIntent) -> Unit) {
    TowAlongButton(
        stringResource(Res.string.text_me_code),
        { onIntent(AuthIntent.SendCode) },
        Modifier.fillMaxWidth(),
        size = ButtonSize.Large,
        loading = state.busy == AuthWork.PHONE,
        enabled = state.canSend,
    )
    TowAlongButton(
        stringResource(Res.string.continue_google),
        { onIntent(AuthIntent.Google) },
        Modifier.fillMaxWidth(),
        variant = ButtonVariant.Outline,
        size = ButtonSize.Large,
        loading = state.busy == AuthWork.GOOGLE,
        enabled = state.busy == null,
    )
}

@Composable
private fun CodeStep(state: AuthState, sentTo: String, onIntent: (AuthIntent) -> Unit) {
    TowAlongText(stringResource(Res.string.enter_code), role = TextRole.Subtitle)
    TowAlongText(stringResource(Res.string.code_sent_to, sentTo), muted = true)
    TowAlongCodeField(state.code, { onIntent(AuthIntent.CodeChanged(it)) }, stringResource(Res.string.code), length = CODE_LENGTH)
}

@Composable
private fun CodeActions(state: AuthState, onIntent: (AuthIntent) -> Unit) {
    TowAlongButton(
        stringResource(Res.string.sign_in),
        { onIntent(AuthIntent.Confirm) },
        Modifier.fillMaxWidth(),
        size = ButtonSize.Large,
        loading = state.busy == AuthWork.PHONE,
        enabled = state.canConfirm,
    )
    TowAlongButton(
        if (state.resendIn > 0) stringResource(Res.string.send_again_in, state.resendIn) else stringResource(Res.string.send_again),
        { onIntent(AuthIntent.Resend) },
        Modifier.fillMaxWidth(),
        variant = ButtonVariant.Ghost,
        enabled = state.resendIn == 0 && state.busy == null,
    )
    TowAlongButton(
        stringResource(Res.string.other_number),
        { onIntent(AuthIntent.ChangeNumber) },
        Modifier.fillMaxWidth(),
        variant = ButtonVariant.Ghost,
    )
}
