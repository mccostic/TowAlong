package com.towalong.app.feature.account

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.components.TowAlongAvatar
import com.towalong.app.designsystem.components.TowAlongBadge
import com.towalong.app.designsystem.components.TowAlongBanner
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongCard
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongIcon
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongRatingSummary
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongSegmentedChoice
import com.towalong.app.designsystem.components.TowAlongSegmentedControl
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonField
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Rating
import com.towalong.app.model.Role
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

@Composable
fun AccountScreen(
    /** False the first time, when the account type is chosen. */
    isSetUp: Boolean = true,
    onOpenGallery: (() -> Unit)? = null,
    onOpenHistory: () -> Unit = {},
    viewModel: AccountViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AccountContent(state, isSetUp, onOpenGallery, onOpenHistory, viewModel::onIntent)
}

@Composable
internal fun AccountContent(
    state: AccountState,
    isSetUp: Boolean,
    onOpenGallery: (() -> Unit)?,
    onOpenHistory: () -> Unit,
    onIntent: (AccountIntent) -> Unit,
) {
    val isCompany = state.role == Role.TOWING_COMPANY
    val title = when {
        !isSetUp -> stringResource(Res.string.setup_title)
        isCompany -> stringResource(Res.string.your_company)
        else -> stringResource(Res.string.your_details)
    }
    TowAlongScaffold(topBar = { TowAlongTopBar(title) }) {
        val loading = state.loading && isSetUp
        val save: @Composable ColumnScope.() -> Unit = {
            TowAlongBanner(stringResource(Res.string.details_saved).takeIf { state.saved }, {}, tone = Tone.Success)
            AppErrorBanner(state.error)
            TowAlongButton(
                if (isSetUp) stringResource(Res.string.save) else stringResource(Res.string.continue_action),
                {
                    onIntent(AccountIntent.Save)
                },
                Modifier.fillMaxWidth(),
                size = ButtonSize.Large,
                loading = state.busy,
                enabled = state.canSave,
            )
        }
        TowAlongScreen(actions = save.takeUnless { loading }) {
            if (loading) {
                AccountSkeleton()
                return@TowAlongScreen
            }
            if (!isSetUp) {
                TowAlongText(stringResource(Res.string.how_use), role = TextRole.Subtitle)
                TowAlongSegmentedControl(
                    Role.entries,
                    state.role,
                    {
                        if (it ==
                            Role.TOWING_COMPANY
                        ) {
                            stringResource(Res.string.role_company)
                        } else {
                            stringResource(Res.string.role_customer)
                        }
                    },
                    { onIntent(AccountIntent.RoleChanged(it)) },
                )
            } else if (isCompany) {
                Company(state.company, state.rating)
            } else {
                TowAlongBadge(stringResource(Res.string.customer), tone = Tone.Info)
            }
            TowAlongText(
                if (isCompany) {
                    stringResource(Res.string.phone_shared_company)
                } else {
                    stringResource(Res.string.phone_shared_customer)
                },
                muted = true,
            )
            // A company goes by its business name, so there is no person to edit once it is set up.
            if (!isSetUp || !isCompany) {
                TowAlongTextField(state.name, {
                    onIntent(AccountIntent.NameChanged(it))
                }, stringResource(Res.string.name), leadingIcon = TowAlongIcons.Person)
            }
            TowAlongTextField(
                state.phone,
                { onIntent(AccountIntent.PhoneChanged(it)) },
                if (isSetUp &&
                    isCompany
                ) {
                    stringResource(Res.string.company_phone)
                } else {
                    stringResource(Res.string.phone)
                },
                leadingIcon = TowAlongIcons.Phone,
                keyboardType = KeyboardType.Phone,
            )
            TowAlongDivider()
            if (isSetUp && isCompany) {
                TowAlongText(stringResource(Res.string.stops_view), role = TextRole.Subtitle)
                val map = stringResource(Res.string.map)
                val list = stringResource(Res.string.list_view)
                TowAlongSegmentedChoice(
                    listOf(true, false),
                    state.stopsOnMap,
                    { if (it) map else list },
                    { onIntent(AccountIntent.ShowStopsOnMap(it)) },
                )
                TowAlongDivider()
            }
            if (isSetUp) {
                TowAlongListItem(
                    stringResource(Res.string.job_history),
                    supporting = stringResource(Res.string.job_history_help),
                    onClick = onOpenHistory,
                    trailing = { TowAlongIcon(TowAlongIcons.ChevronRight, null) },
                )
                TowAlongDivider()
            }
            if (onOpenGallery != null) {
                TowAlongListItem(
                    stringResource(Res.string.design_system),
                    supporting = stringResource(Res.string.design_system_help),
                    onClick = onOpenGallery,
                )
            }
            TowAlongButton(stringResource(Res.string.sign_out), {
                onIntent(AccountIntent.SignOut)
            }, Modifier.fillMaxWidth(), variant = ButtonVariant.Outline)
        }
    }
}

/** What the company registered. What it can change about its work is on the Settings tab. */
@Composable
private fun Company(company: ProviderDetails?, rating: Rating?) {
    if (company == null) {
        TowAlongAlert(stringResource(Res.string.register_company_alert))
        return
    }
    TowAlongCard {
        TowAlongListItem(
            company.businessName,
            supporting = stringResource(Res.string.up_to_kg, company.truck.type.label, company.truck.maxWeightKg),
            leading = { TowAlongAvatar(company.businessName) },
        )
        rating?.let { TowAlongRatingSummary(it.tenths, it.count) }
        when (company.status) {
            ProviderStatus.APPROVED -> TowAlongBadge(stringResource(Res.string.approved), tone = Tone.Success)
            ProviderStatus.REJECTED -> TowAlongBadge(stringResource(Res.string.not_approved), tone = Tone.Danger)
            ProviderStatus.SUSPENDED -> TowAlongBadge(stringResource(Res.string.suspended), tone = Tone.Danger)
            else -> TowAlongBadge(stringResource(Res.string.in_review), tone = Tone.Warning)
        }
    }
    TowAlongText(stringResource(Res.string.documents), role = TextRole.Subtitle)
    DocumentKind.entries.forEach { kind ->
        val onFile = kind in company.documents
        TowAlongListItem(
            kind.label,
            supporting = if (onFile) stringResource(Res.string.on_file) else stringResource(Res.string.not_provided),
            trailing = { if (onFile) TowAlongIcon(TowAlongIcons.Check, null) },
        )
    }
    TowAlongDivider()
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
