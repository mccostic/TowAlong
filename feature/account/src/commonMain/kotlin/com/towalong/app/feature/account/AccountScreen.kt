package com.towalong.app.feature.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.ErrorText
import com.towalong.app.designsystem.Field
import com.towalong.app.designsystem.Hint
import com.towalong.app.designsystem.PrimaryButton
import com.towalong.app.designsystem.Screen
import com.towalong.app.designsystem.SecondaryButton
import com.towalong.app.designsystem.Title
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AccountScreen(viewModel: AccountViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AccountContent(state, viewModel::onIntent)
}

@Composable
internal fun AccountContent(state: AccountState, onIntent: (AccountIntent) -> Unit) {
    Screen {
        Title("Your details")
        Hint("Your phone number is shared only once a truck accepts a job, and only with that truck.")
        Field(state.name, { onIntent(AccountIntent.NameChanged(it)) }, "Name")
        Field(state.phone, { onIntent(AccountIntent.PhoneChanged(it)) }, "Phone", keyboard = KeyboardType.Phone)
        PrimaryButton(
            if (state.saved) "Saved" else "Save",
            { onIntent(AccountIntent.Save) },
            busy = state.busy,
            enabled = state.canSave,
        )
        ErrorText(state.error)
        SecondaryButton("Sign out", { onIntent(AccountIntent.SignOut) })
    }
}
