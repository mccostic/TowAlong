package com.towalong.app.feature.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.patterns.AppErrorAlert
import com.towalong.app.designsystem.styles.ButtonVariant
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AccountScreen(onOpenGallery: (() -> Unit)? = null, viewModel: AccountViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AccountContent(state, onOpenGallery, viewModel::onIntent)
}

@Composable
internal fun AccountContent(state: AccountState, onOpenGallery: (() -> Unit)?, onIntent: (AccountIntent) -> Unit) {
    TowAlongScaffold(topBar = { TowAlongTopBar("Your details") }) {
        TowAlongScreen {
            TowAlongText("Your phone number is shared only once a truck accepts a job, and only with that truck.", muted = true)
            TowAlongTextField(state.name, { onIntent(AccountIntent.NameChanged(it)) }, "Name", leadingIcon = TowAlongIcons.Person)
            TowAlongTextField(
                state.phone, { onIntent(AccountIntent.PhoneChanged(it)) }, "Phone",
                leadingIcon = TowAlongIcons.Phone, keyboardType = KeyboardType.Phone,
            )
            TowAlongButton("Save", { onIntent(AccountIntent.Save) }, Modifier.fillMaxWidth(), loading = state.busy, enabled = state.canSave)
            if (state.saved) TowAlongAlert("Your details are saved.", tone = Tone.Success)
            AppErrorAlert(state.error)
            TowAlongDivider()
            if (onOpenGallery != null) {
                TowAlongListItem("Design system", supporting = "Every component, for development", onClick = onOpenGallery)
            }
            TowAlongButton("Sign out", { onIntent(AccountIntent.SignOut) }, Modifier.fillMaxWidth(), variant = ButtonVariant.Outline)
        }
    }
}
