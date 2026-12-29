package com.towalong.app.feature.account

import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonField
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongLoading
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
import com.towalong.app.designsystem.components.TowAlongSegmentedControl
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongBadge
import com.towalong.app.designsystem.patterns.AppErrorAlert
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.model.Role
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AccountScreen(
    /** False the first time, when the account type is chosen. */
    isSetUp: Boolean = true,
    onOpenGallery: (() -> Unit)? = null,
    viewModel: AccountViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AccountContent(state, isSetUp, onOpenGallery, viewModel::onIntent)
}

@Composable
internal fun AccountContent(
    state: AccountState,
    isSetUp: Boolean,
    onOpenGallery: (() -> Unit)?,
    onIntent: (AccountIntent) -> Unit,
) {
    val isCompany = state.role == Role.TOWING_COMPANY
    TowAlongScaffold(topBar = { TowAlongTopBar(if (isSetUp) "Your details" else "Set up your account") }) {
        TowAlongScreen {
            if (state.loading && isSetUp) {
                AccountSkeleton()
                return@TowAlongScreen
            }
            if (isSetUp) {
                TowAlongBadge(if (isCompany) "Towing company" else "Customer", tone = Tone.Info)
            } else {
                TowAlongText("How will you use TowAlong? This can't be changed later.", role = TextRole.Subtitle)
                TowAlongSegmentedControl(
                    Role.entries, state.role,
                    { if (it == Role.TOWING_COMPANY) "Towing company" else "I need tows" },
                    { onIntent(AccountIntent.RoleChanged(it)) },
                )
            }
            TowAlongText(
                if (isCompany) {
                    "Your phone number is shared with a customer only once you accept their job."
                } else {
                    "Your phone number is shared only once a truck accepts a job, and only with that truck."
                },
                muted = true,
            )
            TowAlongTextField(state.name, { onIntent(AccountIntent.NameChanged(it)) }, "Name", leadingIcon = TowAlongIcons.Person)
            TowAlongTextField(
                state.phone, { onIntent(AccountIntent.PhoneChanged(it)) }, "Phone",
                leadingIcon = TowAlongIcons.Phone, keyboardType = KeyboardType.Phone,
            )
            TowAlongButton(
                if (isSetUp) "Save" else "Continue", { onIntent(AccountIntent.Save) }, Modifier.fillMaxWidth(),
                loading = state.busy, enabled = state.canSave,
            )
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

/** The role badge, the note about the phone number, the two fields and the button. */
@Composable
private fun AccountSkeleton() {
    TowAlongLoading {
        TowAlongSkeletonText(0.25f, TextRole.Label)
        TowAlongSkeletonText(0.9f)
        TowAlongSkeletonField()
        TowAlongSkeletonField()
        TowAlongSkeletonButton()
    }
}
